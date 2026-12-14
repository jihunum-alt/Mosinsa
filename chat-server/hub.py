"""
실시간 상담의 중심 (자바 ChatHub.java 와 같은 규칙)
  누가 접속해 있는지 기억하고, 메시지를 알맞은 사람에게 보냄

  고객  → 자기 대화방(자기 회원 번호)에만 보낼 수 있고, 자기 대화만 받음
  상담원 → 모든 대화방 목록을 보고, 고른 고객에게 답장

  브라우저와 주고받는 JSON 모양도 자바와 똑같음 → chat.js / admin-chat.js 를 그대로 씀
  파이썬 asyncio 는 한 스레드에서 돌아가서 자바처럼 잠금(lock)이 필요 없음
"""
import asyncio
import logging
import time as clock
from collections import deque
from datetime import datetime, time
from typing import Any, Protocol
from zoneinfo import ZoneInfo

from auth import ChatUser
from store import ADMIN, CUSTOMER, ChatMessage, MessageStore

log = logging.getLogger("chat")

ZONE = ZoneInfo("Asia/Seoul")
MAX_HISTORY = 100  # 대화방을 열 때 불러오는 최근 메시지 수
MAX_CONVERSATIONS = 50  # 상담원 목록에 보여줄 대화방 수
MAX_TEXT = 500  # 메시지 최대 글자 수
RATE_LIMIT = 5  # 도배 방지: RATE_WINDOW 초 동안 RATE_LIMIT 개까지
RATE_WINDOW = 5.0


class Connection(Protocol):
    """웹소켓 연결 (FastAPI WebSocket, 테스트에서는 가짜 연결)"""

    async def send_json(self, data: Any) -> None: ...


class ChatHours:
    def __init__(self, open_time: time, close_time: time, now=None):
        if open_time >= close_time:
            raise ValueError("상담 시작 시간은 종료 시간보다 빨라야 합니다")
        self.open_time = open_time
        self.close_time = close_time
        self._now = now or (lambda: datetime.now(ZONE))

    def is_open(self) -> bool:
        t = self._now().time()
        return self.open_time <= t < self.close_time

    def label(self) -> str:
        return f"매일 {self.open_time:%H:%M} ~ {self.close_time:%H:%M}"


class ChatHub:
    def __init__(self, hours: ChatHours, store: MessageStore):
        self.hours = hours
        self.store = store
        self.customer_conns: dict[int, set[Connection]] = {}  # 고객 번호 → 연결들 (탭 여러 개 가능)
        self.online_customers: dict[int, ChatUser] = {}
        self.admin_conns: set[Connection] = set()
        self._sent_times: dict[int, deque] = {}  # 연결별 최근 보낸 시각 (도배 방지)

    # ================= 접속 / 종료 =================

    async def connected(self, conn: Connection, user: ChatUser) -> None:
        if user.admin:
            self.admin_conns.add(conn)
            await self._send(conn, self._status())
            await self._send(conn, await self._conversation_list())
            await self._broadcast_customers(self._status())  # 고객 화면에 "상담원 접속 중"
        else:
            self.customer_conns.setdefault(user.user_id, set()).add(conn)
            self.online_customers[user.user_id] = user
            await self._send(conn, self._status())
            await self._send(conn, await self._history(user.user_id, user.name))
            await self._broadcast_admins(await self._conversation_list())

    async def disconnected(self, conn: Connection, user: ChatUser) -> None:
        self._sent_times.pop(id(conn), None)
        if user.admin:
            self.admin_conns.discard(conn)
            if not self.admin_conns:
                await self._broadcast_customers(self._status())
        else:
            conns = self.customer_conns.get(user.user_id, set())
            conns.discard(conn)
            if not conns:  # 마지막 탭이 닫혔을 때만 "접속 안 함"
                self.customer_conns.pop(user.user_id, None)
                self.online_customers.pop(user.user_id, None)
            await self._broadcast_admins(await self._conversation_list())

    # ================= 받은 메시지 처리 =================

    async def handle(self, conn: Connection, user: ChatUser, data: Any) -> None:
        """브라우저가 보낸 JSON 한 개 처리 (누가 보냈는지는 data 가 아니라 user 로 판단)"""
        if not isinstance(data, dict):
            await self._send(conn, _error("잘못된 요청입니다."))
            return
        kind = data.get("type")

        if kind == "open" and user.admin:
            await self._admin_opened(conn, _to_int(data.get("userId")))
            return
        if kind != "message":
            await self._send(conn, _error("잘못된 요청입니다."))
            return

        text = str(data.get("text", "")).strip()
        if not text:
            return
        if len(text) > MAX_TEXT:
            await self._send(conn, _error(f"메시지는 {MAX_TEXT}자까지 보낼 수 있습니다."))
            return
        if self._too_fast(conn):
            await self._send(conn, _error("메시지를 너무 빠르게 보내고 있습니다. 잠시 후 다시 보내 주세요."))
            return

        if user.admin:
            await self._from_admin(conn, user, _to_int(data.get("to")), text)
        else:
            await self._from_customer(conn, user, text)  # 고객이 "to" 를 넣어도 무시

    async def _from_customer(self, conn: Connection, user: ChatUser, text: str) -> None:
        if not self.hours.is_open():
            await self._send(conn, _error(f"지금은 상담 시간이 아닙니다. ({self.hours.label()})"))
            await self._send(conn, self._status())
            return
        message = ChatMessage(user.user_id, CUSTOMER, user.name, text, _now())
        if not await self._save(conn, message, user.user_id):
            return
        payload = _message_payload(message)
        await self._send_to_customer(user.user_id, payload)
        await self._broadcast_admins(payload)
        await self._broadcast_admins(await self._conversation_list())

    async def _from_admin(self, conn: Connection, admin: ChatUser, to_user_id: int, text: str) -> None:
        if not await self._room_exists(to_user_id):
            await self._send(conn, _error("없는 대화방입니다."))
            return
        message = ChatMessage(to_user_id, ADMIN, admin.name, text, _now())
        if not await self._save(conn, message, admin.user_id):
            return
        await self._mark_read(to_user_id)  # 답장했으면 읽은 것으로
        payload = _message_payload(message)
        await self._send_to_customer(to_user_id, payload)
        await self._broadcast_admins(payload)
        await self._broadcast_admins(await self._conversation_list())

    async def _admin_opened(self, conn: Connection, user_id: int) -> None:
        if not await self._room_exists(user_id):
            await self._send(conn, _error("없는 대화방입니다."))
            return
        await self._mark_read(user_id)
        name = await self._customer_name(user_id)
        await self._send(conn, await self._history(user_id, name))
        await self._broadcast_admins(await self._conversation_list())

    # ================= DB =================

    async def _room_exists(self, user_id: int) -> bool:
        if user_id in self.online_customers:
            return True
        try:
            return await self.store.has_messages(user_id)
        except Exception:
            log.exception("상담 대화방 조회 실패")
            return False

    async def _save(self, conn: Connection, message: ChatMessage, sender_id: int) -> bool:
        try:
            await self.store.save(message, sender_id)
            return True
        except Exception:
            log.exception("상담 메시지 저장 실패 (user_id=%s)", message.user_id)
            await self._send(conn, _error("메시지를 저장하지 못했습니다. 잠시 후 다시 보내 주세요."))
            return False

    async def _mark_read(self, user_id: int) -> None:
        try:
            await self.store.mark_read(user_id)
        except Exception:
            log.exception("상담 읽음 처리 실패 (user_id=%s)", user_id)

    async def _customer_name(self, user_id: int) -> str:
        if user_id in self.online_customers:
            return self.online_customers[user_id].name
        try:
            return await self.store.find_customer_name(user_id) or "고객"
        except Exception:
            return "고객"

    # ================= 보낼 데이터 =================

    def _status(self) -> dict:
        return {
            "type": "status",
            "open": self.hours.is_open(),
            "hours": self.hours.label(),
            "adminOnline": bool(self.admin_conns),
        }

    async def _history(self, user_id: int, name: str) -> dict:
        try:
            messages = await self.store.find_recent(user_id, MAX_HISTORY)
        except Exception:
            log.exception("상담 기록 조회 실패 (user_id=%s)", user_id)
            return _error("지난 상담 기록을 불러오지 못했습니다.")
        return {"type": "history", "userId": user_id, "name": name, "messages": [_fields(m) for m in messages]}

    async def _conversation_list(self) -> dict | None:
        if not self.admin_conns:
            return None  # 받을 상담원이 없으면 DB 조회도 안 함
        try:
            rows = await self.store.find_conversations(MAX_CONVERSATIONS)
        except Exception:
            log.exception("상담 목록 조회 실패")
            return _error("상담 목록을 불러오지 못했습니다.")

        listed = {r.user_id for r in rows}
        items = [
            _item(u.user_id, u.login_id, u.name, "", None, 0, True)
            for u in self.online_customers.values()
            if u.user_id not in listed  # 접속했지만 아직 메시지를 안 보낸 고객은 맨 위에
        ]
        items += [
            _item(r.user_id, r.login_id, r.name, r.last_text, r.last_at, r.unread, r.user_id in self.online_customers)
            for r in rows
        ]
        return {"type": "conversations", "items": items}

    # ================= 보내기 =================

    async def _send_to_customer(self, user_id: int, payload: dict) -> None:
        for c in list(self.customer_conns.get(user_id, ())):
            await self._send(c, payload)

    async def _broadcast_admins(self, payload: dict | None) -> None:
        for c in list(self.admin_conns):
            await self._send(c, payload)

    async def _broadcast_customers(self, payload: dict) -> None:
        for conns in list(self.customer_conns.values()):
            for c in list(conns):
                await self._send(c, payload)

    async def _send(self, conn: Connection, payload: dict | None) -> None:
        if payload is None:
            return
        try:
            # 느린 연결 하나 때문에 다른 사람 전송이 막히지 않도록 5초 제한
            await asyncio.wait_for(conn.send_json(payload), timeout=5)
        except Exception as e:
            log.debug("상담 메시지 전송 실패 (연결 끊김): %s", e)

    async def send_error(self, conn: Connection, message: str) -> None:
        await self._send(conn, _error(message))

    def _too_fast(self, conn: Connection) -> bool:
        now = clock.monotonic()
        times = self._sent_times.setdefault(id(conn), deque())
        while times and now - times[0] > RATE_WINDOW:
            times.popleft()
        if len(times) >= RATE_LIMIT:
            return True
        times.append(now)
        return False


# ================= 도우미 =================


def _now() -> datetime:
    # DB 에는 시간대 없는 한국 시간으로 저장 (자바 LocalDateTime 과 같음)
    return datetime.now(ZONE).replace(tzinfo=None)


def _to_int(value: Any) -> int:
    try:
        return int(value)
    except (TypeError, ValueError):
        return -1


def _fields(m: ChatMessage) -> dict:
    return {"userId": m.user_id, "sender": m.sender, "name": m.name, "text": m.text, "time": f"{m.sent_at:%H:%M}"}


def _message_payload(m: ChatMessage) -> dict:
    return {**_fields(m), "type": "message"}


def _item(user_id, login_id, name, last_text, last_at, unread, online) -> dict:
    if last_at is None:
        last_time = ""
    elif last_at.date() == _now().date():
        last_time = f"{last_at:%H:%M}"
    else:
        last_time = f"{last_at:%m/%d}"
    return {
        "userId": user_id,
        "loginId": login_id,
        "name": name,
        "online": online,
        "unread": unread,
        "lastText": last_text or "",
        "lastTime": last_time,
    }


def _error(message: str) -> dict:
    return {"type": "error", "message": message}
