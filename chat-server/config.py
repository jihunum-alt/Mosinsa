"""
설정 읽기
  chat-server/.env 파일(없으면 환경변수)에서 읽음
  항목 설명은 .env.example 참고
"""
import os
from dataclasses import dataclass
from datetime import time
from pathlib import Path

from dotenv import load_dotenv

# chat-server/.env (이 파일과 같은 폴더)
load_dotenv(Path(__file__).with_name(".env"))


def _time(value: str) -> time:
    hour, minute = value.split(":")
    return time(int(hour), int(minute))


@dataclass(frozen=True)
class Settings:
    jwt_secret: str
    allowed_origins: tuple[str, ...]
    db_user: str
    db_password: str
    db_dsn: str
    open_time: time
    close_time: time

    @staticmethod
    def load() -> "Settings":
        secret = os.getenv("CHAT_JWT_SECRET", "")
        if len(secret.encode()) < 32:
            raise RuntimeError("CHAT_JWT_SECRET 가 없거나 너무 짧습니다 (32바이트 이상). chat-server/.env 를 확인하세요.")
        origins = tuple(o.strip() for o in os.getenv("CHAT_ALLOWED_ORIGINS", "http://localhost:8080").split(",") if o.strip())
        return Settings(
            jwt_secret=secret,
            allowed_origins=origins,
            db_user=os.getenv("DB_USER", "MOSINSA"),
            db_password=os.getenv("DB_PASSWORD", ""),
            db_dsn=os.getenv("DB_DSN", "localhost:1521/FREEPDB1"),
            open_time=_time(os.getenv("CHAT_OPEN_TIME", "09:00")),
            close_time=_time(os.getenv("CHAT_CLOSE_TIME", "18:00")),
        )
