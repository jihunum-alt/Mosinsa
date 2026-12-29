-- =====================================================================
-- 9. USER_ADDRESSES (회원 배송지, 한 회원당 최대 3개)
--   create_tables.sql 을 이미 실행한 DB 에 추가로 실행하는 파일 (USERS 테이블이 먼저 있어야 함)
--
--   3개 제한: SLOT_NO 가 1~3 만 되고 (USER_ID, SLOT_NO) 가 겹칠 수 없음
--            → 동시에 여러 번 등록해도 DB 가 4번째를 막아 줌
--   주문할 때는 이 값을 ORDERS 에 복사함 → 배송지를 지워도 예전 주문 내역은 그대로
--
-- 실행: mosinsa 계정으로 접속해서 이 파일 전체 실행 (DBeaver: Alt+X)
-- =====================================================================

-- 다시 만들 때만 주석 해제 (저장한 배송지가 모두 지워짐)
-- DROP TABLE IF EXISTS USER_ADDRESSES PURGE;

CREATE TABLE USER_ADDRESSES (
    ADDRESS_ID      NUMBER GENERATED ALWAYS AS IDENTITY,
    USER_ID         NUMBER              NOT NULL,
    SLOT_NO         NUMBER(1)           NOT NULL,
    LABEL           VARCHAR2(20 CHAR)   NOT NULL,
    RECEIVER_NAME   VARCHAR2(50 CHAR)   NOT NULL,
    RECEIVER_PHONE  VARCHAR2(20)        NOT NULL,
    ZIP_CODE        VARCHAR2(10)        NOT NULL,
    ADDRESS         VARCHAR2(200 CHAR)  NOT NULL,
    ADDRESS_DETAIL  VARCHAR2(200 CHAR),
    CREATED_AT      TIMESTAMP           DEFAULT SYSTIMESTAMP NOT NULL,
    CONSTRAINT PK_USER_ADDRESSES      PRIMARY KEY (ADDRESS_ID),
    CONSTRAINT UK_USER_ADDRESSES_SLOT UNIQUE (USER_ID, SLOT_NO),
    CONSTRAINT FK_USER_ADDRESSES_USER FOREIGN KEY (USER_ID) REFERENCES USERS (USER_ID) ON DELETE CASCADE,
    CONSTRAINT CK_USER_ADDRESSES_SLOT CHECK (SLOT_NO BETWEEN 1 AND 3)
);

COMMENT ON TABLE  USER_ADDRESSES                IS '회원 배송지 (회원당 최대 3개)';
COMMENT ON COLUMN USER_ADDRESSES.ADDRESS_ID     IS '배송지 번호 (자동 증가)';
COMMENT ON COLUMN USER_ADDRESSES.USER_ID        IS '회원 번호 (회원이 삭제되면 배송지도 삭제)';
COMMENT ON COLUMN USER_ADDRESSES.SLOT_NO        IS '배송지 자리 (1~3)';
COMMENT ON COLUMN USER_ADDRESSES.LABEL          IS '배송지 이름 (예: 집, 회사)';
COMMENT ON COLUMN USER_ADDRESSES.RECEIVER_NAME  IS '받는 사람';
COMMENT ON COLUMN USER_ADDRESSES.RECEIVER_PHONE IS '받는 사람 연락처';
COMMENT ON COLUMN USER_ADDRESSES.ZIP_CODE       IS '우편번호';
COMMENT ON COLUMN USER_ADDRESSES.ADDRESS        IS '기본 주소';
COMMENT ON COLUMN USER_ADDRESSES.ADDRESS_DETAIL IS '상세 주소';
COMMENT ON COLUMN USER_ADDRESSES.CREATED_AT     IS '등록 일시';
