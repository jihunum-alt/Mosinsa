-- =====================================================================
-- 테스트 회원 데이터 (일반 회원 6명 + 관리자 1명)
--   일반 회원 비밀번호 : test1234
--   관리자 비밀번호    : admin1234
--   (PASSWORD_HASH 는 BCrypt cost 10 해시)
--
-- 실행: mosinsa 계정으로 접속해서 이 파일 전체 실행 (DBeaver: Alt+X)
-- =====================================================================

-- 일반 회원 6명 (비밀번호: test1234)
INSERT INTO USERS (LOGIN_ID, PASSWORD_HASH, NAME, EMAIL, PHONE, BIRTH_DATE, GENDER, ROLE)
VALUES ('user01', '$2a$10$DJ7yStrDKc5KfQ0faQDCief3V4WhI/0Nq9Vj/OyLJ3qqt3jDU3c7W', '김민준', 'user01@test.com', '010-1111-0001', DATE '1995-03-12', 'M', 'USER');

INSERT INTO USERS (LOGIN_ID, PASSWORD_HASH, NAME, EMAIL, PHONE, BIRTH_DATE, GENDER, ROLE)
VALUES ('user02', '$2a$10$DJ7yStrDKc5KfQ0faQDCief3V4WhI/0Nq9Vj/OyLJ3qqt3jDU3c7W', '이서연', 'user02@test.com', '010-1111-0002', DATE '1998-07-25', 'F', 'USER');

INSERT INTO USERS (LOGIN_ID, PASSWORD_HASH, NAME, EMAIL, PHONE, BIRTH_DATE, GENDER, ROLE)
VALUES ('user03', '$2a$10$DJ7yStrDKc5KfQ0faQDCief3V4WhI/0Nq9Vj/OyLJ3qqt3jDU3c7W', '박도윤', 'user03@test.com', '010-1111-0003', DATE '1992-11-03', 'M', 'USER');

INSERT INTO USERS (LOGIN_ID, PASSWORD_HASH, NAME, EMAIL, PHONE, BIRTH_DATE, GENDER, ROLE)
VALUES ('user04', '$2a$10$DJ7yStrDKc5KfQ0faQDCief3V4WhI/0Nq9Vj/OyLJ3qqt3jDU3c7W', '최지우', 'user04@test.com', '010-1111-0004', DATE '2000-01-18', 'F', 'USER');

INSERT INTO USERS (LOGIN_ID, PASSWORD_HASH, NAME, EMAIL, PHONE, BIRTH_DATE, GENDER, ROLE)
VALUES ('user05', '$2a$10$DJ7yStrDKc5KfQ0faQDCief3V4WhI/0Nq9Vj/OyLJ3qqt3jDU3c7W', '정하준', 'user05@test.com', '010-1111-0005', DATE '1997-05-30', 'M', 'USER');

INSERT INTO USERS (LOGIN_ID, PASSWORD_HASH, NAME, EMAIL, PHONE, BIRTH_DATE, GENDER, ROLE)
VALUES ('user06', '$2a$10$DJ7yStrDKc5KfQ0faQDCief3V4WhI/0Nq9Vj/OyLJ3qqt3jDU3c7W', '강수아', 'user06@test.com', '010-1111-0006', DATE '2001-09-09', 'F', 'USER');

-- 관리자 1명 (비밀번호: admin1234)
INSERT INTO USERS (LOGIN_ID, PASSWORD_HASH, NAME, EMAIL, PHONE, BIRTH_DATE, GENDER, ROLE)
VALUES ('admin', '$2a$10$gFGmoPcXOgD4idhtNzPbgutZb4QYgVYD6KaDqqRCinuNsEprclSYy', '관리자', 'admin@test.com', '010-9999-0000', DATE '1990-01-01', 'M', 'ADMIN');

COMMIT;

-- 확인
SELECT USER_ID, LOGIN_ID, NAME, EMAIL, ROLE, STATUS FROM USERS ORDER BY USER_ID;
