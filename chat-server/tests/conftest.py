"""테스트 공통 준비: app.py 를 불러오기 전에 테스트용 비밀 키를 넣어 둠 (.env 가 없어도 테스트 가능)"""
import os
import sys
from pathlib import Path

os.environ.setdefault("CHAT_JWT_SECRET", "test-secret-test-secret-test-secret-1234")
sys.path.insert(0, str(Path(__file__).resolve().parent.parent))
