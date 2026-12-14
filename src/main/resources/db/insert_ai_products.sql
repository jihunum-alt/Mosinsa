-- =====================================================================
-- AI 생성 이미지를 쓰는 상품 12개
--   이미지 위치: src/main/resources/static/images/products/
--   가격은 온라인 패션몰의 비슷한 상품 시세를 참고한 값
--   브랜드는 가상의 이름
--
-- 실행: mosinsa 계정으로 접속해서 이 파일 전체 실행 (DBeaver: Alt+X)
-- 다시 넣을 때: DELETE FROM PRODUCTS WHERE THUMBNAIL_URL LIKE '/images/products/%'; COMMIT; 후 실행
-- =====================================================================

-- 반팔
INSERT INTO PRODUCTS (NAME, BRAND, CATEGORY, PRICE, SALE_PRICE, STOCK_QTY, THUMBNAIL_URL, STATUS)
VALUES ('오버핏 코튼 반팔 티셔츠 화이트', 'DAILY NOTE', 'SHORT_SLEEVE', 19900, NULL, 150,
        '/images/products/p01-white-tee.jpg', 'ON_SALE');
INSERT INTO PRODUCTS (NAME, BRAND, CATEGORY, PRICE, SALE_PRICE, STOCK_QTY, THUMBNAIL_URL, STATUS)
VALUES ('슬림핏 크루넥 반팔 티셔츠 화이트', 'DAILY NOTE', 'SHORT_SLEEVE', 17900, 14900, 120,
        '/images/products/p12-white-slim-tee.jpg', 'ON_SALE');

-- 긴팔
INSERT INTO PRODUCTS (NAME, BRAND, CATEGORY, PRICE, SALE_PRICE, STOCK_QTY, THUMBNAIL_URL, STATUS)
VALUES ('슬림 크롭 긴팔 티셔츠 블랙', 'LUNE ATELIER', 'LONG_SLEEVE', 24900, NULL, 80,
        '/images/products/p02-black-longsleeve.jpg', 'ON_SALE');
INSERT INTO PRODUCTS (NAME, BRAND, CATEGORY, PRICE, SALE_PRICE, STOCK_QTY, THUMBNAIL_URL, STATUS)
VALUES ('슬림핏 긴팔 티셔츠 화이트', 'DAILY NOTE', 'LONG_SLEEVE', 22900, NULL, 90,
        '/images/products/p11-white-slim-longsleeve.jpg', 'ON_SALE');
INSERT INTO PRODUCTS (NAME, BRAND, CATEGORY, PRICE, SALE_PRICE, STOCK_QTY, THUMBNAIL_URL, STATUS)
VALUES ('셔링 스퀘어넥 블라우스 화이트', 'LUNE ATELIER', 'LONG_SLEEVE', 39000, 31200, 40,
        '/images/products/p09-white-shirring-blouse.jpg', 'ON_SALE');

-- 스웨터
INSERT INTO PRODUCTS (NAME, BRAND, CATEGORY, PRICE, SALE_PRICE, STOCK_QTY, THUMBNAIL_URL, STATUS)
VALUES ('루즈핏 니트 가디건 그레이', 'MOSINSA STUDIO', 'SWEATER', 45900, NULL, 50,
        '/images/products/p03-grey-cardigan.jpg', 'ON_SALE');
INSERT INTO PRODUCTS (NAME, BRAND, CATEGORY, PRICE, SALE_PRICE, STOCK_QTY, THUMBNAIL_URL, STATUS)
VALUES ('케이블 하이넥 스웨터 아이보리', 'MOSINSA STUDIO', 'SWEATER', 59000, 47200, 35,
        '/images/products/p04-cream-cable-knit.jpg', 'ON_SALE');

-- 자켓
INSERT INTO PRODUCTS (NAME, BRAND, CATEGORY, PRICE, SALE_PRICE, STOCK_QTY, THUMBNAIL_URL, STATUS)
VALUES ('오버핏 후드 집업 블랙', 'DAILY NOTE', 'JACKET', 55000, NULL, 60,
        '/images/products/p05-black-zip-hoodie.jpg', 'ON_SALE');
INSERT INTO PRODUCTS (NAME, BRAND, CATEGORY, PRICE, SALE_PRICE, STOCK_QTY, THUMBNAIL_URL, STATUS)
VALUES ('싱글 테일러드 블레이저 블랙', 'MOSINSA STUDIO', 'JACKET', 119000, 89000, 25,
        '/images/products/p06-black-blazer.jpg', 'ON_SALE');
INSERT INTO PRODUCTS (NAME, BRAND, CATEGORY, PRICE, SALE_PRICE, STOCK_QTY, THUMBNAIL_URL, STATUS)
VALUES ('크롭 블레이저 플리츠 스커트 셋업 그레이', 'LUNE ATELIER', 'JACKET', 129000, NULL, 15,
        '/images/products/p07-grey-crop-blazer.jpg', 'ON_SALE');
INSERT INTO PRODUCTS (NAME, BRAND, CATEGORY, PRICE, SALE_PRICE, STOCK_QTY, THUMBNAIL_URL, STATUS)
VALUES ('블레이저 H라인 스커트 셋업 블랙', 'MOSINSA STUDIO', 'JACKET', 139000, 111200, 0,
        '/images/products/p10-black-blazer-skirt-set.jpg', 'SOLD_OUT');

-- 원피스
INSERT INTO PRODUCTS (NAME, BRAND, CATEGORY, PRICE, SALE_PRICE, STOCK_QTY, THUMBNAIL_URL, STATUS)
VALUES ('퍼프 스퀘어넥 미니 원피스 블랙', 'LUNE ATELIER', 'DRESS', 49900, NULL, 30,
        '/images/products/p08-black-mini-dress.jpg', 'ON_SALE');

COMMIT;

-- 확인
SELECT CATEGORY, NAME, PRICE, SALE_PRICE, THUMBNAIL_URL
  FROM PRODUCTS
 WHERE THUMBNAIL_URL LIKE '/images/products/%'
 ORDER BY CATEGORY, PRODUCT_ID;
