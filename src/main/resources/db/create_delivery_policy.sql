-- =====================================================================
-- 10. DELIVERY_POLICY (배송비 설정, 항상 한 줄만 있음)
--   create_tables.sql 을 이미 실행한 DB 에 추가로 한 번 실행하는 파일
--   값은 관리자 화면(상품 관리 → 배송비)에서 바꿈. 이미 한 주문의 배송비는 바뀌지 않음
--
-- 실행: mosinsa 계정으로 접속해서 이 파일 전체 실행 (DBeaver: Alt+X)
-- =====================================================================

CREATE TABLE DELIVERY_POLICY (
    POLICY_ID    NUMBER(1)   DEFAULT 1 NOT NULL,
    FEE          NUMBER(12)  NOT NULL,
    FREE_OVER    NUMBER(12)  NOT NULL,
    RETURN_FEE   NUMBER(12)  NOT NULL,
    UPDATED_AT   TIMESTAMP   DEFAULT SYSTIMESTAMP NOT NULL,
    CONSTRAINT PK_DELIVERY_POLICY     PRIMARY KEY (POLICY_ID),
    CONSTRAINT CK_DELIVERY_POLICY_ONE CHECK (POLICY_ID = 1),
    CONSTRAINT CK_DELIVERY_POLICY_FEE CHECK (FEE >= 0 AND FREE_OVER >= 0 AND RETURN_FEE >= 0)
);

COMMENT ON TABLE  DELIVERY_POLICY            IS '배송비 설정 (한 줄)';
COMMENT ON COLUMN DELIVERY_POLICY.FEE        IS '배송비 (원)';
COMMENT ON COLUMN DELIVERY_POLICY.FREE_OVER  IS '이 금액 이상이면 무료배송 (원, 0 이면 항상 무료)';
COMMENT ON COLUMN DELIVERY_POLICY.RETURN_FEE IS '단순 변심 교환·반품 왕복 배송비 (원)';
COMMENT ON COLUMN DELIVERY_POLICY.UPDATED_AT IS '수정 일시';

INSERT INTO DELIVERY_POLICY (POLICY_ID, FEE, FREE_OVER, RETURN_FEE) VALUES (1, 3000, 50000, 6000);

COMMIT;
