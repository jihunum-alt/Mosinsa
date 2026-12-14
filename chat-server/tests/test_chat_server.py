"""
파이썬 채팅 서버 테스트 (DB 대신 메모리 저장소, 실제 웹소켓으로 연결해서 확인)
  실행: cd chat-server && .venv/bin/pytest -q
"""
import time
import uuid
from contextlib import contextmanager
from datetime import datetime, time as dtime

import jwt
import pytest
from fastapi.testclient import TestClient
from starlette.websockets import WebSocketDisconnect

from app import create_app
from config import Settings
from store import ADMIN, CUSTOMER, ChatMessage, ConversationSummary

SECRET = "test-secret-test-secret-test-secret-1234"
SHOP = "http://localhost:8080"

USERS = {  # user_id: (login_id, name, admin, status)
    1: ("user01", "김민준", False, "ACTIVE"),
    2: ("user02", "이서연", False, "ACTIVE"),
    3: ("user03", "박도윤", False, "LOCKED"),
    7: ("admin", "관리자", True, "ACTIVE"),
}


class MemoryStore:
    """OracleMessageStore 와 같은 규칙을 메모리로"""

    def __init__(self):
        self.rows: list[tuple[ChatMessage, int, bool]] = []  # (메시지, 보낸 사람 번호, 읽음)

    async def save(self, m, sender_id):
        self.rows.append((m, sender_id, m.sender == ADMIN))

    async def find_recent(self, user_id, limit):
        return [m for m, _, _ in self.rows if m.user_id == user_id][-limit:]

    async def find_conversations(self, limit):
        last = {}
        for m, _, _ in self.rows:
            unread = sum(1 for x, _, r in self.rows if x.user_id == m.user_id and x.sender == CUSTOMER and not r)
            login_id, name, _, _ = USERS[m.user_id]
            last[m.user_id] = ConversationSummary(m.user_id, login_id, name, m.text, m.sent_at, unread)
        return sorted(last.values(), key=lambda c: c.last_at, reverse=True)[:limit]

    async def has_messages(self, user_id):
        return any(m.user_id == user_id for m, _, _ in self.rows)

    async def find_customer_name(self, user_id):
        return USERS[user_id][1] if user_id in USERS else None

    async def mark_read(self, user_id):
        self.rows = [(m, s, r or (m.user_id == user_id and m.sender == CUSTOMER)) for m, s, r in self.rows]

    async def is_active_user(self, user_id, admin):
        u = USERS.get(user_id)
        return u is not None and u[3] == "ACTIVE" and u[2] == admin


def settings(open_time="09:00", close_time="18:00"):
    h1, m1 = map(int, open_time.split(":"))
    h2, m2 = map(int, close_time.split(":"))
    return Settings(SECRET, (SHOP,), "u", "p", "dsn", dtime(h1, m1), dtime(h2, m2))


def token(user_id, secret=SECRET, exp_in=60, **override):
    """자바 ChatTokenIssuer 와 같은 모양의 토큰"""
    login_id, name, admin, _ = USERS[user_id]
    now = int(time.time())
    claims = {"iss": "mosinsa-shop", "aud": ["mosinsa-chat"], "sub": str(user_id), "jti": str(uuid.uuid4()),
              "loginId": login_id, "name": name, "admin": admin, "iat": now, "exp": now + exp_in}
    claims.update(override)
    return jwt.encode(claims, secret, algorithm="HS256")


@pytest.fixture
def store():
    return MemoryStore()


@contextmanager
def running(app):
    """
    테스트용 서버 실행 (포트를 열지 않고 메모리 안에서)
    끝날 때 열어 둔 웹소켓을 모두 닫음
      → 안 닫으면 서버가 다음 메시지를 계속 기다려서(receive_text) 테스트가 끝나지 않음
    """
    with TestClient(app) as c:
        c.opened = []
        try:
            yield c
        finally:
            for ws in c.opened:
                try:
                    ws.__exit__(None, None, None)
                except Exception:
                    pass   # 서버가 이미 끊은 연결(인증 실패 등)은 무시


@pytest.fixture
def client(store):
    app = create_app(settings(), store=store, now=lambda: datetime(2026, 12, 5, 10, 0))  # 상담 시간 안
    with running(app) as c:
        yield c


def connect(client, user_id=None, raw_token=None, origin=SHOP):
    ws = client.websocket_connect("/ws/chat", headers={"origin": origin}).__enter__()
    client.opened.append(ws)
    ws.send_json({"type": "auth", "token": raw_token if raw_token is not None else token(user_id)})
    return ws


def until(ws, kind):
    """kind 타입 메시지가 올 때까지 받기"""
    while True:
        data = ws.receive_json()
        if data.get("type") == kind:
            return data


def rejected(ws):
    """인증 실패: 오류 메시지를 받고 1008 로 끊김"""
    assert ws.receive_json()["type"] == "error"
    with pytest.raises(WebSocketDisconnect) as e:
        ws.receive_json()
    return e.value.code


# ================= 연결 / 인증 =================

def test_health(client):
    assert client.get("/health").json() == {"status": "ok"}


def test_valid_token_connects(client):
    ws = connect(client, 1)
    assert until(ws, "status")["open"] is True
    assert until(ws, "history")["messages"] == []


@pytest.mark.parametrize("bad", [
    "not-a-jwt",
    token(1, secret="wrong-secret-wrong-secret-wrong-secret!"),   # 다른 키로 서명 (위조)
    token(1, exp_in=-60),                                          # 만료
    token(1, aud=["other-service"]),                               # 다른 용도로 발급된 토큰
], ids=["not_jwt", "forged_with_other_key", "expired", "wrong_audience"])
def test_bad_tokens_are_rejected(client, bad):
    assert rejected(connect(client, raw_token=bad)) == 1008


def test_admin_flag_cannot_be_forged_without_secret(client):
    # 고객이 토큰 내용을 admin=true 로 고치면 서명이 깨짐
    header, payload, sig = token(1).split(".")
    import base64, json
    claims = json.loads(base64.urlsafe_b64decode(payload + "=="))
    claims["admin"] = True
    forged = base64.urlsafe_b64encode(json.dumps(claims).encode()).decode().rstrip("=")
    assert rejected(connect(client, raw_token=f"{header}.{forged}.{sig}")) == 1008


def test_token_cannot_be_reused(client):
    t = token(1)
    connect(client, raw_token=t)
    assert rejected(connect(client, raw_token=t)) == 1008


def test_locked_user_is_rejected_even_with_valid_token(client):
    assert rejected(connect(client, 3)) == 1008


def test_no_auth_message_is_rejected(client):
    ws = client.websocket_connect("/ws/chat", headers={"origin": SHOP}).__enter__()
    client.opened.append(ws)
    ws.send_json({"type": "message", "text": "토큰 없이 보내기"})
    assert rejected(ws) == 1008


def test_other_site_origin_is_rejected(client):
    with pytest.raises(WebSocketDisconnect):
        with client.websocket_connect("/ws/chat", headers={"origin": "http://evil.example"}):
            pass


# ================= 대화 =================

def test_customer_and_admin_talk_and_others_do_not_see(client, store):
    admin = connect(client, 7)
    c1 = connect(client, 1)
    c2 = connect(client, 2)
    until(c2, "history")

    c1.send_json({"type": "message", "to": 2, "text": "L 사이즈 있나요? <script>x</script>"})
    got = until(admin, "message")
    assert got["userId"] == 1 and got["sender"] == "CUSTOMER" and got["name"] == "김민준"
    assert got["text"] == "L 사이즈 있나요? <script>x</script>"   # 글자 그대로 (화면에서 textContent 로 표시)

    admin.send_json({"type": "message", "to": 1, "text": "네, 있어요!"})
    until(c1, "message")                                   # 자기 메시지
    reply = until(c1, "message")
    assert reply["sender"] == "ADMIN" and reply["text"] == "네, 있어요!"

    c2.send_json({"type": "message", "text": "저는 user02"})   # c2 가 받은 첫 message 는 자기 것이어야 함
    assert until(c2, "message")["text"] == "저는 user02"
    assert [m.sender for m, _, _ in store.rows] == ["CUSTOMER", "ADMIN", "CUSTOMER"]


def test_customer_cannot_pretend_or_open_other_rooms(client):
    admin = connect(client, 7)
    c1 = connect(client, 1)
    c1.send_json({"type": "message", "sender": "ADMIN", "name": "관리자", "text": "가짜 공지"})
    got = until(admin, "message")
    assert got["sender"] == "CUSTOMER" and got["name"] == "김민준"

    c1.send_json({"type": "open", "userId": 2})
    assert until(c1, "error")["message"] == "잘못된 요청입니다."


def test_outside_hours_is_blocked(store):
    app = create_app(settings(), store=store, now=lambda: datetime(2026, 12, 5, 20, 0))  # 20시
    with running(app) as c:
        ws = connect(c, 1)
        assert until(ws, "status")["open"] is False
        ws.send_json({"type": "message", "text": "늦은 문의"})
        assert "상담 시간이 아닙니다" in until(ws, "error")["message"]
        assert store.rows == []


def test_rate_limit_and_length(client):
    c1 = connect(client, 1)
    c1.send_json({"type": "message", "text": "가" * 501})
    assert until(c1, "error")["message"] == "메시지는 500자까지 보낼 수 있습니다."
    for i in range(7):
        c1.send_json({"type": "message", "text": f"도배 {i}"})
    assert "너무 빠르게" in until(c1, "error")["message"]


def test_history_and_unread_survive_restart(store):
    now = lambda: datetime(2026, 12, 5, 10, 0)
    with running(create_app(settings(), store=store, now=now)) as c:
        c1 = connect(c, 1)
        until(c1, "history")
        c1.send_json({"type": "message", "text": "재시작 전 문의"})
        until(c1, "message")

    # 서버 재시작 = 앱을 새로 만듦 (저장소는 그대로 = DB)
    with running(create_app(settings(), store=store, now=now)) as c:
        admin = connect(c, 7)
        item = until(admin, "conversations")["items"][0]
        assert item["loginId"] == "user01" and item["unread"] == 1 and item["online"] is False

        admin.send_json({"type": "open", "userId": 1})
        history = until(admin, "history")
        assert [m["text"] for m in history["messages"]] == ["재시작 전 문의"]
        assert until(admin, "conversations")["items"][0]["unread"] == 0   # 열면 읽음 처리
