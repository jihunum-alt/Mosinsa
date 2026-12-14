-- =====================================================================
-- 8. CHAT_MESSAGES (실시간 상담 메시지)
--   create_tables.sql 을 이미 실행한 DB 에 추가로 실행하는 파일 (USERS 테이블이 먼저 있어야 함)
--
--   대화방 = 고객 한 명 (USER_ID 가 같은 메시지끼리 한 대화)
--   SENDER_ID 는 실제로 보낸 사람 (고객이면 USER_ID 와 같고, 상담원이면 관리자 회원 번호)
--   READ_YN 은 "상담원이 고객 메시지를 읽었는지" (상담원 메시지는 항상 'Y')
--   SENT_AT 은 앱(한국 시간)이 넣음
--
-- 실행: mosinsa 계정으로 접속해서 이 파일 전체 실행 (DBeaver: Alt+X)
-- =====================================================================

-- 다시 만들 때만 주석 해제 (상담 기록이 모두 지워짐)
-- DROP TABLE IF EXISTS CHAT_MESSAGES PURGE;

CREATE TABLE CHAT_MESSAGES (
    MESSAGE_ID      NUMBER GENERATED ALWAYS AS IDENTITY,
    USER_ID         NUMBER              NOT NULL,
    SENDER          VARCHAR2(10)        NOT NULL,
    SENDER_ID       NUMBER,
    CONTENT         VARCHAR2(500 CHAR)  NOT NULL,
    READ_YN         CHAR(1)             DEFAULT 'N' NOT NULL,
    SENT_AT         TIMESTAMP           DEFAULT SYSTIMESTAMP NOT NULL,
    CONSTRAINT PK_CHAT_MESSAGES        PRIMARY KEY (MESSAGE_ID),
    CONSTRAINT FK_CHAT_MESSAGES_USER   FOREIGN KEY (USER_ID)   REFERENCES USERS (USER_ID) ON DELETE CASCADE,
    CONSTRAINT FK_CHAT_MESSAGES_SENDER FOREIGN KEY (SENDER_ID) REFERENCES USERS (USER_ID) ON DELETE SET NULL,
    CONSTRAINT CK_CHAT_MESSAGES_SENDER CHECK (SENDER IN ('CUSTOMER', 'ADMIN')),
    CONSTRAINT CK_CHAT_MESSAGES_READ   CHECK (READ_YN IN ('Y', 'N'))
);

-- 대화방별 최근 메시지 조회 / 안 읽은 메시지 수 계산용
CREATE INDEX IX_CHAT_MESSAGES_USER   ON CHAT_MESSAGES (USER_ID, SENT_AT);
CREATE INDEX IX_CHAT_MESSAGES_UNREAD ON CHAT_MESSAGES (USER_ID, READ_YN);

COMMENT ON TABLE  CHAT_MESSAGES            IS '실시간 상담 메시지';
COMMENT ON COLUMN CHAT_MESSAGES.MESSAGE_ID IS '메시지 번호 (자동 증가)';
COMMENT ON COLUMN CHAT_MESSAGES.USER_ID    IS '대화방 = 상담한 고객 회원 번호 (회원이 삭제되면 대화도 삭제)';
COMMENT ON COLUMN CHAT_MESSAGES.SENDER     IS '보낸 쪽 (CUSTOMER/ADMIN)';
COMMENT ON COLUMN CHAT_MESSAGES.SENDER_ID  IS '실제로 보낸 회원 번호 (상담원이면 관리자 번호, 그 회원이 삭제되면 NULL)';
COMMENT ON COLUMN CHAT_MESSAGES.CONTENT    IS '메시지 내용 (최대 500자)';
COMMENT ON COLUMN CHAT_MESSAGES.READ_YN    IS '상담원이 읽었는지 (Y/N)';
COMMENT ON COLUMN CHAT_MESSAGES.SENT_AT    IS '보낸 일시 (한국 시간)';
