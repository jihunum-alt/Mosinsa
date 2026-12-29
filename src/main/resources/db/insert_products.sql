-- =====================================================================
-- 상품 17개 (사진 + 설명)
--   사진 위치: src/main/resources/static/images/products/ (Unsplash 무료 사진, 출처는 README)
--   브랜드와 상품 정보(가격, 소재 등)는 연습용으로 지어낸 값
--
-- 실행: mosinsa 계정으로 접속해서 이 파일 전체 실행 (DBeaver: Alt+X)
-- 이미 AI 이미지 상품을 넣은 DB 라면 이 파일 대신 update_product_photos.sql 을 실행
-- =====================================================================

INSERT INTO PRODUCTS (NAME, BRAND, CATEGORY, DESCRIPTION, PRICE, SALE_PRICE, STOCK_QTY, THUMBNAIL_URL, STATUS)
VALUES ('오버핏 코튼 반팔 티셔츠 화이트', 'DAILY NOTE', 'SHORT_SLEEVE',
'매일 손이 가는 기본 반팔 티셔츠입니다. 단독으로도, 셔츠나 자켓 이너로도 잘 어울립니다.
[소재] 면 100% (20수 싱글 저지)
[핏] 오버핏 · 어깨선이 살짝 내려오는 드롭 숄더
[디테일] 늘어남을 줄인 2cm 립 넥라인
[세탁] 찬물 단독 손세탁 권장, 건조기 사용 시 수축될 수 있습니다',
        19900, NULL, 150, '/images/products/p01-white-cotton-tee.jpg', 'ON_SALE');

INSERT INTO PRODUCTS (NAME, BRAND, CATEGORY, DESCRIPTION, PRICE, SALE_PRICE, STOCK_QTY, THUMBNAIL_URL, STATUS)
VALUES ('브이넥 반팔 티셔츠 화이트', 'DAILY NOTE', 'SHORT_SLEEVE',
'목선이 답답하지 않은 브이넥 반팔 티셔츠입니다. 데님과 가장 잘 어울립니다.
[소재] 면 95%, 스판덱스 5%
[핏] 레귤러핏 · 신축성이 있어 활동이 편합니다
[디테일] 얕은 브이넥, 짧은 소매 기장
[세탁] 30도 이하 미온수 세탁, 뒤집어서 세탁망 사용 권장',
        17900, 14900, 120, '/images/products/p12-white-vneck-tee.jpg', 'ON_SALE');

INSERT INTO PRODUCTS (NAME, BRAND, CATEGORY, DESCRIPTION, PRICE, SALE_PRICE, STOCK_QTY, THUMBNAIL_URL, STATUS)
VALUES ('베이직 긴팔 티셔츠 블랙', 'LUNE ATELIER', 'LONG_SLEEVE',
'어디에나 받쳐 입기 좋은 기본 긴팔 티셔츠입니다. 가슴에 작은 프린트가 있습니다.
[소재] 면 100%
[핏] 레귤러핏 · 엉덩이를 살짝 덮는 기장
[디테일] 소매와 밑단 립 처리, 가슴 스몰 프린트
[세탁] 찬물 단독 세탁, 뒤집어서 세탁',
        24900, NULL, 80, '/images/products/p02-black-longsleeve.jpg', 'ON_SALE');

INSERT INTO PRODUCTS (NAME, BRAND, CATEGORY, DESCRIPTION, PRICE, SALE_PRICE, STOCK_QTY, THUMBNAIL_URL, STATUS)
VALUES ('크루넥 스웨트셔츠 라이트 핑크', 'DAILY NOTE', 'LONG_SLEEVE',
'은은한 핑크빛이 도는 기본 스웨트셔츠입니다. 청바지에 편하게 입기 좋습니다.
[소재] 면 80%, 폴리에스터 20%
[핏] 세미 오버핏
[디테일] 넥라인, 소매, 밑단 립 처리
[세탁] 30도 이하 단독 세탁, 표백제 사용 금지',
        22900, NULL, 90, '/images/products/p11-light-pink-sweatshirt.jpg', 'ON_SALE');

INSERT INTO PRODUCTS (NAME, BRAND, CATEGORY, DESCRIPTION, PRICE, SALE_PRICE, STOCK_QTY, THUMBNAIL_URL, STATUS)
VALUES ('코튼 셔츠 화이트', 'LUNE ATELIER', 'LONG_SLEEVE',
'출근할 때도 주말에도 입기 좋은 기본 화이트 셔츠입니다.
[소재] 면 100%
[핏] 레귤러핏
[디테일] 탄탄한 레귤러 카라, 앞 단추 여밈
[세탁] 30도 이하 세탁 후 바로 널어 주세요. 중간 온도로 다림질',
        39000, 31200, 40, '/images/products/p09-white-cotton-shirt.jpg', 'ON_SALE');

INSERT INTO PRODUCTS (NAME, BRAND, CATEGORY, DESCRIPTION, PRICE, SALE_PRICE, STOCK_QTY, THUMBNAIL_URL, STATUS)
VALUES ('코튼 후드 티셔츠 화이트', 'DAILY NOTE', 'LONG_SLEEVE',
'사계절 내내 활용하기 좋은 기본 후드 티셔츠입니다.
[소재] 면 80%, 폴리에스터 20%
[핏] 오버핏 · 엉덩이를 살짝 덮는 기장
[디테일] 조절 가능한 후드 스트링, 앞 캥거루 포켓
[세탁] 찬물 단독 세탁, 건조기 사용 금지',
        55000, NULL, 60, '/images/products/p05-white-hoodie.jpg', 'ON_SALE');

INSERT INTO PRODUCTS (NAME, BRAND, CATEGORY, DESCRIPTION, PRICE, SALE_PRICE, STOCK_QTY, THUMBNAIL_URL, STATUS)
VALUES ('브이넥 니트 가디건 베이지', 'MOSINSA STUDIO', 'SWEATER',
'가볍게 걸치기 좋은 브이넥 가디건입니다. 티셔츠 위에 레이어드해 보세요.
[소재] 아크릴 70%, 나일론 20%, 울 10%
[핏] 루즈핏 · 어깨가 넉넉한 실루엣
[디테일] 굵은 골지 조직, 앞 단추 여밈
[세탁] 울 코스 또는 드라이클리닝, 뉘어서 건조',
        45900, NULL, 50, '/images/products/p03-beige-cardigan.jpg', 'ON_SALE');

INSERT INTO PRODUCTS (NAME, BRAND, CATEGORY, DESCRIPTION, PRICE, SALE_PRICE, STOCK_QTY, THUMBNAIL_URL, STATUS)
VALUES ('케이블 니트 스웨터 그린', 'MOSINSA STUDIO', 'SWEATER',
'굵은 짜임이 포인트인 케이블 니트입니다. 짙은 그린 색이라 하나만 입어도 충분합니다.
[소재] 아크릴 60%, 폴리에스터 25%, 울 15%
[핏] 세미 오버핏 · 넉넉한 소매통
[디테일] 입체적인 케이블 패턴, 접어 입을 수 있는 소매
[세탁] 드라이클리닝 권장, 개어서 보관',
        59000, 47200, 35, '/images/products/p04-green-cable-knit.jpg', 'ON_SALE');

INSERT INTO PRODUCTS (NAME, BRAND, CATEGORY, DESCRIPTION, PRICE, SALE_PRICE, STOCK_QTY, THUMBNAIL_URL, STATUS)
VALUES ('라운드넥 골지 니트 화이트', 'LUNE ATELIER', 'SWEATER',
'촘촘한 골지 조직의 라운드넥 니트입니다. 슬랙스에도 데님에도 잘 어울립니다.
[소재] 아크릴 60%, 울 20%, 나일론 20%
[핏] 레귤러핏
[디테일] 도톰한 라운드넥, 부드러운 골지 조직
[세탁] 울 코스 손세탁 또는 드라이클리닝, 뉘어서 건조',
        49000, 39200, 45, '/images/products/p16-white-rib-knit.jpg', 'ON_SALE');

INSERT INTO PRODUCTS (NAME, BRAND, CATEGORY, DESCRIPTION, PRICE, SALE_PRICE, STOCK_QTY, THUMBNAIL_URL, STATUS)
VALUES ('싱글 테일러드 블레이저 블랙', 'MOSINSA STUDIO', 'JACKET',
'출근룩부터 데일리룩까지 두루 입기 좋은 싱글 테일러드 블레이저입니다.
[소재] 겉감 폴리에스터 70%, 레이온 26%, 스판덱스 4% / 안감 폴리에스터 100%
[핏] 레귤러핏 · 어깨 패드로 깔끔한 실루엣
[디테일] 싱글 여밈, 플랩 포켓
[세탁] 드라이클리닝',
        119000, 89000, 25, '/images/products/p06-black-blazer.jpg', 'ON_SALE');

INSERT INTO PRODUCTS (NAME, BRAND, CATEGORY, DESCRIPTION, PRICE, SALE_PRICE, STOCK_QTY, THUMBNAIL_URL, STATUS)
VALUES ('리넨 블레이저 베이지', 'LUNE ATELIER', 'JACKET',
'봄부터 초가을까지 시원하게 걸칠 수 있는 리넨 블레이저입니다.
[소재] 리넨 55%, 면 45%
[핏] 레귤러핏 · 어깨 패드 없이 자연스러운 실루엣
[디테일] 노치드 라펠, 앞 단추 여밈, 아웃 포켓
[세탁] 드라이클리닝, 리넨 특성상 자연스러운 구김이 생길 수 있습니다',
        129000, NULL, 15, '/images/products/p07-beige-linen-blazer.jpg', 'ON_SALE');

INSERT INTO PRODUCTS (NAME, BRAND, CATEGORY, DESCRIPTION, PRICE, SALE_PRICE, STOCK_QTY, THUMBNAIL_URL, STATUS)
VALUES ('숄카라 턱시도 자켓 네이비', 'MOSINSA STUDIO', 'JACKET',
'중요한 자리에 입기 좋은 네이비 턱시도 자켓입니다.
[소재] 겉감 폴리에스터 72%, 레이온 24%, 스판덱스 4%
[핏] 슬림핏
[디테일] 배색 숄카라, 패턴 안감 (행커치프는 촬영용 소품으로 미포함)
[세탁] 드라이클리닝',
        139000, 111200, 0, '/images/products/p10-navy-tuxedo-jacket.jpg', 'SOLD_OUT');

INSERT INTO PRODUCTS (NAME, BRAND, CATEGORY, DESCRIPTION, PRICE, SALE_PRICE, STOCK_QTY, THUMBNAIL_URL, STATUS)
VALUES ('브이넥 롱 원피스 블랙', 'LUNE ATELIER', 'DRESS',
'허리선을 가볍게 잡아 주는 브이넥 롱 원피스입니다. 단독으로 입거나 자켓을 걸쳐도 좋습니다.
[소재] 레이온 95%, 스판덱스 5%
[핏] 레귤러핏 · 발목 근처까지 떨어지는 기장
[디테일] 브이넥, 짧은 소매, 허리 셔링
[세탁] 30도 이하 손세탁 또는 드라이클리닝',
        49900, NULL, 30, '/images/products/p08-black-long-dress.jpg', 'ON_SALE');

INSERT INTO PRODUCTS (NAME, BRAND, CATEGORY, DESCRIPTION, PRICE, SALE_PRICE, STOCK_QTY, THUMBNAIL_URL, STATUS)
VALUES ('슬림 데님 팬츠 블랙', 'DAILY NOTE', 'PANTS',
'셔츠에도 티셔츠에도 받쳐 입기 좋은 블랙 데님입니다.
[소재] 면 98%, 스판덱스 2%
[핏] 슬림핏 · 롤업해서 입기 좋은 기장
[디테일] 자연스러운 워싱, 지퍼 여밈
[세탁] 찬물 단독 세탁, 처음 몇 번은 물이 빠질 수 있습니다',
        45900, 39000, 70, '/images/products/p13-black-slim-denim.jpg', 'ON_SALE');

INSERT INTO PRODUCTS (NAME, BRAND, CATEGORY, DESCRIPTION, PRICE, SALE_PRICE, STOCK_QTY, THUMBNAIL_URL, STATUS)
VALUES ('백 패턴 필드 자켓 카키', 'MOSINSA STUDIO', 'FIELD_JACKET',
'등판의 체커보드 패턴이 포인트인 필드 자켓입니다. 간절기 아우터로 걸치기 좋습니다.
[소재] 면 100% (코튼 트윌)
[핏] 오버핏 · 엉덩이를 덮는 기장
[디테일] 등판 체커보드 패턴, 넉넉한 소매
[세탁] 드라이클리닝 권장, 물세탁 시 찬물 단독 세탁',
        79000, 59000, 40, '/images/products/p14-khaki-field-jacket.jpg', 'ON_SALE');

INSERT INTO PRODUCTS (NAME, BRAND, CATEGORY, DESCRIPTION, PRICE, SALE_PRICE, STOCK_QTY, THUMBNAIL_URL, STATUS)
VALUES ('후드 아웃도어 자켓 오렌지', 'MOSINSA STUDIO', 'FIELD_JACKET',
'쌀쌀한 날 야외에서 입기 좋은 후드 자켓입니다. 후드 안쪽은 부드러운 안감으로 되어 있습니다.
[소재] 겉감 폴리에스터 100% / 안감 폴리에스터 100%
[핏] 레귤러핏
[디테일] 후드, 이중 여밈, 가슴 포켓과 양옆 포켓
[세탁] 30도 이하 단독 세탁, 섬유유연제 사용 금지',
        89000, 62300, 30, '/images/products/p15-orange-hooded-jacket.jpg', 'ON_SALE');

INSERT INTO PRODUCTS (NAME, BRAND, CATEGORY, DESCRIPTION, PRICE, SALE_PRICE, STOCK_QTY, THUMBNAIL_URL, STATUS)
VALUES ('디스트로이드 데님 숏팬츠 라이트블루', 'DAILY NOTE', 'JEANS',
'밝은 워싱과 찢어진 디테일이 있는 데님 숏팬츠입니다. 흰 티셔츠 하나면 충분합니다.
[소재] 면 100%
[핏] 하이웨이스트 · 스트레이트핏
[디테일] 롤업 밑단, 디스트로이드 디테일
[세탁] 찬물 단독 세탁, 뒤집어서 세탁',
        35900, NULL, 80, '/images/products/p17-light-blue-denim-shorts.jpg', 'ON_SALE');

COMMIT;
