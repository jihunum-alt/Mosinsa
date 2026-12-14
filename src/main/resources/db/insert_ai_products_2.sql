-- =====================================================================
-- AI 생성 이미지를 쓰는 상품 5개 (2차, p13 ~ p17)
--   원본 이미지: 프로젝트 image/ 폴더 (2026-11-28 추가분 5장)
--   상품 이미지: src/main/resources/static/images/products/ (4:5 비율로 잘라서 JPG 로 저장)
--   가격은 무신사 / 29CM / 코오롱몰의 비슷한 여성 상품 시세(2026-11 기준)를 참고한 값
--   브랜드는 가상의 이름 (1차와 같은 브랜드 사용)
--   설명은 쇼핑몰에서 흔히 쓰는 형식(소개 / 소재 / 핏 / 디테일 / 세탁)으로 작성
--   (빈 줄은 SQL*Plus 호환을 위해 넣지 않음)
--
-- 실행: mosinsa 계정으로 접속해서 이 파일 전체 실행 (DBeaver: Alt+X)
-- 다시 넣을 때: 아래 DELETE 주석 해제 후 실행
-- DELETE FROM PRODUCTS WHERE THUMBNAIL_URL IN (
--     '/images/products/p13-black-wide-sweatpants.jpg', '/images/products/p14-khaki-string-field-jacket.jpg',
--     '/images/products/p15-olive-hood-parka.jpg', '/images/products/p16-ivory-offshoulder-knit.jpg',
--     '/images/products/p17-denim-cutoff-shorts.jpg');
-- COMMIT;
-- =====================================================================

-- 바지 (시세: 와이드 스웨트팬츠 블랙 할인가 약 40,000~49,000원)
INSERT INTO PRODUCTS (NAME, BRAND, CATEGORY, DESCRIPTION, PRICE, SALE_PRICE, STOCK_QTY, THUMBNAIL_URL, STATUS)
VALUES ('원턱 와이드 스웨트 팬츠 블랙', 'DAILY NOTE', 'PANTS',
'편안함과 핏을 모두 잡은 원턱 와이드 스웨트 팬츠입니다. 크롭 탑이나 맨투맨과 매치해 꾸안꾸 데일리룩을 완성해 보세요.
[소재] 면 80%, 폴리에스터 20% (쭈리 원단)
[핏] 와이드핏 · 발등을 덮는 롱 기장
[디테일] 허리 밴딩 + 스트링으로 사이즈 조절, 앞 원턱으로 자연스러운 볼륨
[세탁] 찬물 단독 세탁, 뒤집어서 세탁망 사용 권장',
        45900, 39000, 70, '/images/products/p13-black-wide-sweatpants.jpg', 'ON_SALE');

-- 야상 (시세: 여성 카키 야상 할인가 약 45,000~62,000원, 정가 79,000~98,000원대)
INSERT INTO PRODUCTS (NAME, BRAND, CATEGORY, DESCRIPTION, PRICE, SALE_PRICE, STOCK_QTY, THUMBNAIL_URL, STATUS)
VALUES ('스트링 웨이스트 숏 야상 자켓 카키', 'MOSINSA STUDIO', 'FIELD_JACKET',
'허리 스트링으로 실루엣을 잡아주는 숏 기장 야상 자켓입니다. 간절기 아우터로 가볍게 걸치기 좋습니다.
[소재] 면 100% (워싱 코튼 트윌)
[핏] 레귤러핏 · 엉덩이를 살짝 덮는 숏 기장
[디테일] 허리 스트링, 일체형 후드, 앞 플랩 포켓 4개, 지퍼 + 스냅 단추 여밈
[세탁] 드라이클리닝 권장, 물세탁 시 찬물 단독 세탁'
        , 79000, 59000, 40, '/images/products/p14-khaki-string-field-jacket.jpg', 'ON_SALE');

INSERT INTO PRODUCTS (NAME, BRAND, CATEGORY, DESCRIPTION, PRICE, SALE_PRICE, STOCK_QTY, THUMBNAIL_URL, STATUS)
VALUES ('오버핏 후드 야상 파카 올리브', 'MOSINSA STUDIO', 'FIELD_JACKET',
'넉넉한 오버핏으로 레이어드하기 좋은 후드 야상 파카입니다. 숏팬츠부터 와이드 데님까지 두루 어울립니다.
[소재] 겉감 면 60%, 나일론 40% / 안감 폴리에스터 100%
[핏] 오버핏 · 드롭 숄더, 손등을 덮는 소매 기장
[디테일] 스트링 후드, 허리 스트링, 대형 아웃 포켓, 소매 스냅 조절
[세탁] 드라이클리닝 권장'
        , 89000, 62300, 30, '/images/products/p15-olive-hood-parka.jpg', 'ON_SALE');

-- 스웨터 (시세: 오프숄더 니트 아이보리 정가 45,000~56,000원, 할인가 약 30,000~51,000원)
INSERT INTO PRODUCTS (NAME, BRAND, CATEGORY, DESCRIPTION, PRICE, SALE_PRICE, STOCK_QTY, THUMBNAIL_URL, STATUS)
VALUES ('오프숄더 루즈핏 니트 아이보리', 'LUNE ATELIER', 'SWEATER',
'어깨 라인을 자연스럽게 드러내는 오프숄더 니트입니다. 미니 스커트나 슬랙스와 함께 여성스러운 무드를 연출해 보세요.
[소재] 아크릴 60%, 울 20%, 나일론 20%
[핏] 루즈핏 · 허리선에 떨어지는 기장, 넉넉한 벌룬 소매
[디테일] 넓은 보트넥으로 한쪽 어깨를 내려 입거나 바르게 입을 수 있음, 부드러운 골지 조직
[세탁] 울 코스 손세탁 또는 드라이클리닝, 뉘어서 건조'
        , 49000, 39200, 45, '/images/products/p16-ivory-offshoulder-knit.jpg', 'ON_SALE');

-- 청바지 (시세: 여성 미니 데님 쇼츠 할인가 약 33,000~34,000원)
INSERT INTO PRODUCTS (NAME, BRAND, CATEGORY, DESCRIPTION, PRICE, SALE_PRICE, STOCK_QTY, THUMBNAIL_URL, STATUS)
VALUES ('컷오프 데님 숏팬츠 미드블루', 'DAILY NOTE', 'JEANS',
'밑단을 자연스럽게 자른 컷오프 디테일의 데님 숏팬츠입니다. 오버핏 아우터와 매치하면 다리가 길어 보입니다.
[소재] 면 98%, 스판덱스 2%
[핏] 미드라이즈 · 마이크로 미니 기장
[디테일] 빈티지 미드블루 워싱, 컷오프 밑단, 5포켓
[세탁] 첫 세탁은 찬물 단독, 이염 주의, 뒤집어서 세탁'
        , 35900, NULL, 80, '/images/products/p17-denim-cutoff-shorts.jpg', 'ON_SALE');

COMMIT;

-- 확인
SELECT CATEGORY, NAME, PRICE, SALE_PRICE, STOCK_QTY, THUMBNAIL_URL
  FROM PRODUCTS
 WHERE THUMBNAIL_URL >= '/images/products/p13'
   AND THUMBNAIL_URL LIKE '/images/products/p1%'
 ORDER BY PRODUCT_ID;
