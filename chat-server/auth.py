"""
채팅 토큰(JWT) 검사
  이 서버는 쇼핑몰의 로그인 세션을 볼 수 없어서, "서명된 토큰"으로 누구인지 확인함
  (자바 쇼핑몰과 연동할 때: 자바가 로그인한 사람에게 60초짜리 토큰을 발급 → 브라우저가 연결 직후
   첫 메시지로 그 토큰을 보냄 → 여기서 검사. 토큰 모양은 아래 verify 의 claims 참고)

  - 서명: 자바와 같은 비밀 키(CHAT_JWT_SECRET)로 HS256 서명 → 위조하면 검사에서 걸림
  - 만료: 60초가 지나면 사용 불가
  - 한 번만 사용: 같은 토큰(jti)으로 두 번 연결할 수 없음 (토큰을 훔쳐 다시 쓰는 것 방지)
"""
import time
from dataclasses import dataclass

import jwt

ISSUER = "mosinsa-shop"
AUDIENCE = "mosinsa-chat"


@dataclass(frozen=True)
class ChatUser:
    user_id: int
    login_id: str
    name: str
    admin: bool


class TokenVerifier:
    def __init__(self, secret: str):
        self._secret = secret
        self._used: dict[str, float] = {}  # jti → 만료 시각 (이미 쓴 토큰)

    def verify(self, token: str) -> ChatUser | None:
        """
        올바른 토큰이면 ChatUser, 아니면 None
        필요한 내용(claims): iss=mosinsa-shop, aud=mosinsa-chat, sub=회원번호, jti=고유번호,
                             loginId, name, admin(true/false), iat, exp
        """
        try:
            claims = jwt.decode(
                token,
                self._secret,
                algorithms=["HS256"],  # 이 알고리즘만 허용 (alg 바꿔치기 공격 방지)
                issuer=ISSUER,
                audience=AUDIENCE,
                options={"require": ["exp", "iat", "sub", "jti"]},
                leeway=5,  # 서버 간 시계 차이 5초까지 허용
            )
        except jwt.PyJWTError:
            return None

        self._forget_expired()
        jti = claims["jti"]
        if jti in self._used:
            return None  # 이미 한 번 쓴 토큰
        self._used[jti] = claims["exp"]

        try:
            return ChatUser(
                user_id=int(claims["sub"]),
                login_id=str(claims["loginId"]),
                name=str(claims["name"]),
                admin=bool(claims["admin"]),
            )
        except (KeyError, ValueError):
            return None

    def _forget_expired(self) -> None:
        now = time.time()
        for jti in [j for j, exp in self._used.items() if exp + 10 < now]:
            del self._used[jti]
