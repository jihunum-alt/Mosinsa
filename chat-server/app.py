"""
Mosinsa 실시간 상담 서버 (파이썬 FastAPI)

  실행:  cd chat-server && .venv/bin/uvicorn app:app --port 9000
  주소:  ws://localhost:9000/ws/chat   (웹소켓)
         http://localhost:9000/health  (살아 있는지 확인)

  연결 순서
    1) 브라우저가 채팅 토큰을 받음 (자바 쇼핑몰과 연동할 때 자바가 발급할 예정, auth.py 참고)
    2) 이 서버에 웹소켓 연결
    3) 첫 메시지로 {"type":"auth","token":"..."} 를 5초 안에 보냄
    4) 토큰과 DB 확인이 끝나면 그때부터 자바 서버(ChatHub)와 똑같은 JSON 으로 대화
"""
import asyncio
import json
import logging
from contextlib import asynccontextmanager

from fastapi import FastAPI, WebSocket, WebSocketDisconnect
from starlette.websockets import WebSocketState

from auth import ChatUser, TokenVerifier
from config import Settings
from hub import ChatHours, ChatHub
from store import OracleMessageStore

logging.basicConfig(level=logging.INFO, format="%(asctime)s %(levelname)-5s [%(name)s] %(message)s")
security_log = logging.getLogger("SECURITY")

AUTH_TIMEOUT = 5  # 연결 후 토큰을 보내야 하는 시간(초)
MAX_MESSAGE_BYTES = 8 * 1024  # 메시지 한 개 최대 크기 (자바와 같음)
POLICY_VIOLATION = 1008  # 웹소켓 종료 코드: 규칙 위반 (chat.js 는 이 코드면 다시 연결하지 않음)


def create_app(settings: Settings, store=None, now=None) -> FastAPI:
    """store / now 를 넘기면 그걸 씀(테스트: 메모리 저장소, 고정 시각), 없으면 Oracle 과 현재 시각"""

    @asynccontextmanager
    async def lifespan(app: FastAPI):
        # 서버가 켜질 때 DB 연결 준비, 꺼질 때 정리
        app.state.store = store or OracleMessageStore(settings.db_user, settings.db_password, settings.db_dsn)
        app.state.hub = ChatHub(ChatHours(settings.open_time, settings.close_time, now), app.state.store)
        app.state.verifier = TokenVerifier(settings.jwt_secret)
        yield
        if store is None:
            await app.state.store.close()

    app = FastAPI(title="Mosinsa Chat Server", lifespan=lifespan)

    @app.get("/health")
    async def health():
        return {"status": "ok"}

    @app.websocket("/ws/chat")
    async def chat(ws: WebSocket):
        ip = ws.client.host if ws.client else "-"

        # 1) 허용한 사이트(쇼핑몰)에서 연 페이지만 연결 가능 → 다른 사이트가 몰래 연결하는 것 방지
        origin = ws.headers.get("origin")
        if origin is not None and origin not in settings.allowed_origins:
            security_log.warning("[상담 연결 차단] 허용 안 된 Origin | origin=%s | ip=%s", origin, ip)
            await ws.close(code=POLICY_VIOLATION)  # accept 전에 닫으면 브라우저에는 403
            return
        await ws.accept()

        # 2) 첫 메시지로 토큰 받기 (주소에 토큰을 넣지 않아서 접속 로그에 토큰이 남지 않음)
        user = await _authenticate(ws, ip)
        if user is None:
            return

        hub: ChatHub = app.state.hub
        await hub.connected(ws, user)
        try:
            # 연결이 살아 있는 동안 반복
            #   (다른 사람에게 보내다가 이 연결이 이미 끊긴 걸 먼저 알게 되면 상태가 바뀜 → 반복 종료)
            while ws.application_state == WebSocketState.CONNECTED:
                raw = await ws.receive_text()  # 자바: handleTextMessage
                if len(raw.encode()) > MAX_MESSAGE_BYTES:
                    await hub.send_error(ws, "메시지가 너무 큽니다.")
                    continue
                try:
                    data = json.loads(raw)
                except json.JSONDecodeError:
                    await hub.send_error(ws, "잘못된 요청입니다.")
                    continue
                await hub.handle(ws, user, data)
        except WebSocketDisconnect:
            pass
        finally:
            await hub.disconnected(ws, user)  # 자바: afterConnectionClosed

    async def _authenticate(ws: WebSocket, ip: str) -> ChatUser | None:
        try:
            first = json.loads(await asyncio.wait_for(ws.receive_text(), timeout=AUTH_TIMEOUT))
            token = first.get("token") if isinstance(first, dict) and first.get("type") == "auth" else None
        except (asyncio.TimeoutError, json.JSONDecodeError, WebSocketDisconnect):
            token = None

        user = app.state.verifier.verify(token) if isinstance(token, str) else None
        if user is not None:
            # 토큰 발급 뒤에 잠기거나 권한이 바뀌었을 수 있으니 DB 로 한 번 더 확인
            try:
                if not await app.state.store.is_active_user(user.user_id, user.admin):
                    user = None
            except Exception:
                logging.getLogger("chat").exception("회원 상태 확인 실패")
                user = None

        if user is None:
            security_log.warning("[상담 연결 차단] 토큰 없음/잘못됨/만료/재사용 또는 사용할 수 없는 계정 | ip=%s", ip)
            try:
                await ws.send_json({"type": "error", "message": "상담 연결 인증에 실패했습니다. 새로고침 후 다시 시도해 주세요."})
                await ws.close(code=POLICY_VIOLATION)
            except Exception:
                pass
            return None
        return user

    return app


# uvicorn app:app 으로 실행할 때 쓰는 앱 (테스트는 create_app 을 직접 부름)
try:
    app = create_app(Settings.load())
except RuntimeError as e:  # .env 가 없으면 이유를 보여 주고 종료
    logging.getLogger("chat").error(str(e))
    raise
