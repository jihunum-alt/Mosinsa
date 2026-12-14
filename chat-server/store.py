"""
상담 메시지 저장소 (Oracle CHAT_MESSAGES 테이블)
  자바 JdbcChatMessageStore 와 같은 테이블, 같은 SQL 규칙을 씀
  → 자바 서버로 돌리다가 파이썬 서버로 바꿔도 대화 기록이 그대로 이어짐

  python-oracledb 의 async(비동기) 방식을 씀
  → DB 응답을 기다리는 동안에도 다른 사람의 채팅을 처리할 수 있음 (서버가 멈추지 않음)
"""
from dataclasses import dataclass
from datetime import datetime
from typing import Protocol

import oracledb

CUSTOMER = "CUSTOMER"
ADMIN = "ADMIN"


@dataclass(frozen=True)
class ChatMessage:
    user_id: int  # 대화방 = 고객 회원 번호
    sender: str  # CUSTOMER / ADMIN
    name: str  # 보낸 사람 이름
    text: str
    sent_at: datetime


@dataclass(frozen=True)
class ConversationSummary:
    user_id: int
    login_id: str
    name: str
    last_text: str
    last_at: datetime
    unread: int


class MessageStore(Protocol):
    """테스트에서는 메모리 저장소로 바꿔 끼울 수 있게 모양만 정의"""

    async def save(self, message: ChatMessage, sender_id: int) -> None: ...
    async def find_recent(self, user_id: int, limit: int) -> list[ChatMessage]: ...
    async def find_conversations(self, limit: int) -> list[ConversationSummary]: ...
    async def has_messages(self, user_id: int) -> bool: ...
    async def find_customer_name(self, user_id: int) -> str | None: ...
    async def mark_read(self, user_id: int) -> None: ...
    async def is_active_user(self, user_id: int, admin: bool) -> bool: ...


class OracleMessageStore:
    def __init__(self, user: str, password: str, dsn: str):
        self._pool = oracledb.create_pool_async(user=user, password=password, dsn=dsn, min=1, max=4, increment=1)

    async def close(self) -> None:
        await self._pool.close()

    async def _execute(self, sql: str, params: dict, commit: bool = False):
        async with self._pool.acquire() as conn:
            with conn.cursor() as cur:
                await cur.execute(sql, params)
                rows = await cur.fetchall() if cur.description else None
            if commit:
                await conn.commit()
            return rows

    async def save(self, message: ChatMessage, sender_id: int) -> None:
        await self._execute(
            """
            INSERT INTO CHAT_MESSAGES (USER_ID, SENDER, SENDER_ID, CONTENT, READ_YN, SENT_AT)
            VALUES (:user_id, :sender, :sender_id, :content, :read_yn, :sent_at)
            """,
            {
                "user_id": message.user_id,
                "sender": message.sender,
                "sender_id": sender_id,
                "content": message.text,
                "read_yn": "Y" if message.sender == ADMIN else "N",  # 상담원 메시지는 처음부터 읽음
                "sent_at": message.sent_at,
            },
            commit=True,
        )

    async def find_recent(self, user_id: int, limit: int) -> list[ChatMessage]:
        rows = await self._execute(
            """
            SELECT USER_ID, SENDER, SENDER_NAME, CONTENT, SENT_AT
              FROM (SELECT m.MESSAGE_ID, m.USER_ID, m.SENDER, s.NAME AS SENDER_NAME, m.CONTENT, m.SENT_AT
                      FROM CHAT_MESSAGES m
                      LEFT JOIN USERS s ON s.USER_ID = m.SENDER_ID
                     WHERE m.USER_ID = :user_id
                     ORDER BY m.SENT_AT DESC, m.MESSAGE_ID DESC
                     FETCH FIRST :lim ROWS ONLY)
             ORDER BY SENT_AT, MESSAGE_ID
            """,
            {"user_id": user_id, "lim": limit},
        )
        return [
            ChatMessage(
                user_id=r[0],
                sender=r[1],
                name=r[2] or ("상담원" if r[1] == ADMIN else "고객"),
                text=r[3],
                sent_at=r[4],
            )
            for r in rows
        ]

    async def find_conversations(self, limit: int) -> list[ConversationSummary]:
        rows = await self._execute(
            """
            SELECT u.USER_ID, u.LOGIN_ID, u.NAME, m.CONTENT, m.SENT_AT,
                   (SELECT COUNT(*) FROM CHAT_MESSAGES r
                     WHERE r.USER_ID = u.USER_ID AND r.SENDER = 'CUSTOMER' AND r.READ_YN = 'N') AS UNREAD
              FROM (SELECT USER_ID, CONTENT, SENT_AT,
                           ROW_NUMBER() OVER (PARTITION BY USER_ID ORDER BY SENT_AT DESC, MESSAGE_ID DESC) AS RN
                      FROM CHAT_MESSAGES) m
              JOIN USERS u ON u.USER_ID = m.USER_ID
             WHERE m.RN = 1
             ORDER BY m.SENT_AT DESC
             FETCH FIRST :lim ROWS ONLY
            """,
            {"lim": limit},
        )
        return [ConversationSummary(r[0], r[1], r[2], r[3], r[4], r[5]) for r in rows]

    async def has_messages(self, user_id: int) -> bool:
        rows = await self._execute(
            "SELECT COUNT(*) FROM CHAT_MESSAGES WHERE USER_ID = :user_id AND ROWNUM = 1", {"user_id": user_id}
        )
        return rows[0][0] > 0

    async def find_customer_name(self, user_id: int) -> str | None:
        rows = await self._execute("SELECT NAME FROM USERS WHERE USER_ID = :user_id", {"user_id": user_id})
        return rows[0][0] if rows else None

    async def mark_read(self, user_id: int) -> None:
        await self._execute(
            """
            UPDATE CHAT_MESSAGES SET READ_YN = 'Y'
             WHERE USER_ID = :user_id AND SENDER = 'CUSTOMER' AND READ_YN = 'N'
            """,
            {"user_id": user_id},
            commit=True,
        )

    async def is_active_user(self, user_id: int, admin: bool) -> bool:
        """토큰을 받은 뒤 계정이 잠기거나 권한이 바뀌었을 수 있어서 연결할 때 DB 로 한 번 더 확인"""
        rows = await self._execute("SELECT STATUS, ROLE FROM USERS WHERE USER_ID = :user_id", {"user_id": user_id})
        if not rows:
            return False
        status, role = rows[0]
        return status == "ACTIVE" and (role == "ADMIN") == admin
