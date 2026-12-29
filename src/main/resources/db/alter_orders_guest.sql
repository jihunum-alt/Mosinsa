-- =====================================================================
-- 비회원 주문을 위해 ORDERS 테이블 바꾸기 (데이터는 그대로)
--   예전 create_tables.sql 로 ORDERS 를 만든 DB 에서 한 번만 실행
--   (지금의 create_tables.sql 로 새로 만들었다면 이미 반영돼 있어서 실행하지 않음)
--
-- 실행: mosinsa 계정으로 접속해서 이 파일 전체 실행 (DBeaver: Alt+X)
-- =====================================================================

-- 1. 비회원 주문은 회원 번호가 없음 → NULL 허용
ALTER TABLE ORDERS MODIFY (USER_ID NULL);

-- 2. 길이를 바이트가 아니라 글자 수로 (한글은 한 글자가 3바이트라 200바이트면 66자만 들어감)
ALTER TABLE ORDERS MODIFY (
    RECEIVER_NAME  VARCHAR2(50 CHAR),
    ADDRESS        VARCHAR2(200 CHAR),
    ADDRESS_DETAIL VARCHAR2(200 CHAR),
    DELIVERY_MEMO  VARCHAR2(200 CHAR)
);

COMMENT ON COLUMN ORDERS.USER_ID IS '주문한 회원 번호 (비회원 주문이면 NULL)';
