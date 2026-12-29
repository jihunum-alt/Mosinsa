# MOSINSA

옷을 고르고, 카드로 결제하고, 상담원과 채팅까지 할 수 있는 쇼핑몰입니다.

화면만 있는 쇼핑몰은 만들고 싶지 않았습니다. 그래서 이런 상황을 하나씩 붙잡고 만들었습니다.

- 마지막 한 벌을 두 사람이 동시에 결제하면?
- 결제 금액을 주소창에서 100원으로 바꿔치기하면?
- 관리자 권한을 뺏었는데 그 사람이 이미 로그인해 있으면?

![상품 목록](docs/images/product-list.jpg)

## 할 수 있는 것

**손님**
- 비회원도 30분 동안 둘러보고 결제할 수 있습니다. 10분마다 계속 볼지 물어봅니다.
- 카카오 주소 찾기로 주소를 넣고, 회원은 배송지를 3개까지 저장해 두고 골라 씁니다.
- 토스페이먼츠 카드 결제 (테스트 모드)
- 평일·주말 구분 없이 9시부터 18시까지 실시간 상담

![주문서](docs/images/checkout.jpg)

**관리자**
- 상품 가격, 재고, 배송비 수정
- 결제 내역 조회, 전체 취소와 부분 취소
- 로그인 이력 확인, 잠긴 계정 풀기
- 문의글 조회, 실시간 상담 답변

![관리자 상품 화면](docs/images/admin-product.jpg)

## 신경 써서 만든 부분

### 마지막 한 벌은 한 사람에게만

재고를 먼저 조회하고 나서 줄이면 그 사이에 다른 주문이 끼어들 수 있습니다. 그래서 확인과 차감을 UPDATE 한 문장으로 합쳤습니다.

```sql
update Product p set p.stockQty = p.stockQty - :qty
 where p.id = :id and p.stockQty >= :qty
```

수정된 행이 0이면 품절입니다. 카드 승인은 났는데 재고가 없는 경우에는 바로 승인을 취소해서 돈을 돌려줍니다.
→ [PaymentService.java](src/main/java/com/mosinsa/payment/PaymentService.java), [ProductRepository.java](src/main/java/com/mosinsa/product/ProductRepository.java)

### 브라우저가 보낸 금액은 믿지 않기

결제창에서 돌아올 때 금액이 주소에 붙어서 옵니다. 누구나 고칠 수 있는 값이라 DB의 주문 금액과 비교하고, 다르면 승인 요청 자체를 보내지 않습니다. 이런 시도는 보안 로그에 남습니다.

새로고침으로 승인이 두 번 되거나, 취소 버튼을 연달아 눌러 두 번 환불되는 것도 막았습니다.

### 관리자 권한은 매번 DB에서 확인

로그인할 때 세션에 넣어 둔 권한만 보면, 권한을 뺏어도 로그아웃하기 전까지는 관리자로 남습니다. 그래서 관리자 주소로 들어오는 요청마다 DB를 다시 봅니다. 조회가 한 번 늘어나지만 관리자 페이지에서는 그게 맞다고 생각했습니다.
→ [AdminInterceptor.java](src/main/java/com/mosinsa/admin/AdminInterceptor.java)

### 상담 서버는 자바와 파이썬, 두 가지로

처음에는 자바 웹소켓으로 만들었고, 같은 기능을 FastAPI로도 만들어 봤습니다. 설정값 하나(`CHAT_SERVER`)로 바꿔 끼울 수 있고 화면 코드는 같습니다.

문제는 파이썬 서버가 쇼핑몰의 로그인 세션을 모른다는 것이었습니다. 쇼핑몰이 60초짜리 일회용 JWT를 발급하고, 파이썬 서버가 그 서명을 확인하는 방식으로 풀었습니다.
→ [ChatTokenIssuer.java](src/main/java/com/mosinsa/chat/ChatTokenIssuer.java), [auth.py](chat-server/auth.py)

```mermaid
flowchart LR
    B[브라우저] --> S[Spring Boot 쇼핑몰]
    S --> D[(Oracle)]
    S -->|승인 · 취소| T[토스페이먼츠]
    S -.->|채팅 토큰 발급| B
    B <-->|웹소켓| P[FastAPI 상담 서버]
    P --> D
```

## 만들면서 막혔던 것들

**결제창이 안 열림.** 토스 키가 다 같은 키인 줄 알았는데 결제위젯용(`test_gck_`)과 API 개별 연동용(`test_ck_`)이 따로 있었습니다. 같은 실수를 또 할 것 같아서, 키 종류가 틀리면 주문서에 이유가 바로 나오게 했습니다.

**"무료배송"이라면서 3,000원을 받고 있었음.** 상품 화면 문구와 실제 계산이 각각 소스에 박혀 있어서 생긴 일입니다. 배송비를 DB로 옮기고 문구도 같은 값에서 만들어지게 바꿨습니다.

**잘 되던 DB가 갑자기 죽음.** Oracle 데이터를 외장 SSD에 두고 쓰는데, 맥북이 절전에서 깨어나며 SSD가 다시 연결되자 Docker가 예전 연결을 계속 붙잡고 있었습니다. 컨테이너만 재시작해서는 안 됐고 Docker를 통째로 다시 켜야 했습니다.

## 사용한 기술

| | |
|---|---|
| 백엔드 | Java 17, Spring Boot 3.5, Spring Data JPA, JdbcTemplate, WebSocket |
| 상담 서버 | Python, FastAPI |
| 화면 | Thymeleaf, JavaScript, jQuery |
| DB | Oracle Free (Docker) |
| 외부 API | 토스페이먼츠, 카카오 우편번호 |
| 테스트 | JUnit 5, Mockito, pytest |

## 실행해 보기

Java 17과 Docker가 필요합니다.

**1. DB 켜기**

```bash
docker run -d --name oracle -p 1521:1521 -e ORACLE_PASSWORD=원하는비밀번호 -e APP_USER=mosinsa -e APP_USER_PASSWORD=원하는비밀번호 gvenzl/oracle-free:23-slim
```

**2. 테이블과 데이터 넣기**

`mosinsa` 계정으로 `FREEPDB1`에 접속해서 [db 폴더](src/main/resources/db)의 파일을 순서대로 실행합니다.

1. `create_tables.sql`
2. `create_inquiries.sql`
3. `create_chat_messages.sql`
4. `create_user_addresses.sql`
5. `create_delivery_policy.sql`
6. `insert_test_users.sql`
7. `insert_products.sql`

**3. 쇼핑몰 켜기**

```bash
DB_PASSWORD=원하는비밀번호 ./gradlew bootRun
```

http://localhost:8080 으로 들어가면 됩니다. 테스트 계정은 `insert_test_users.sql`에 있습니다. 공개된 비밀번호라 외부에 열 때는 꼭 바꿔야 합니다.

결제까지 해 보려면 `.env.example`을 `.env`로 복사하고 토스페이먼츠 테스트 키를 넣으세요. 키가 없어도 나머지 기능은 동작합니다.

<details>
<summary>파이썬 상담 서버로 바꿔서 실행하기</summary>

`chat-server/.env.example`을 `chat-server/.env`로 복사해서 값을 채운 뒤 실행하고, 쇼핑몰을 다시 켭니다.

```bash
cd chat-server
python3 -m venv .venv
.venv/bin/pip install -r requirements.txt
.venv/bin/uvicorn app:app --port 9000
```

</details>

## 테스트

```bash
./gradlew test
```

자바 192개, 파이썬 16개입니다. 결제 금액 조작, 재고 부족 자동 취소, 다른 사람 주문 접근, 권한 없는 관리자 접근처럼 잘못되면 곤란한 경우를 주로 확인합니다.

`contextLoads`는 앱을 통째로 켜 보는 테스트라 DB와 `DB_PASSWORD`가 필요합니다. `loginCheckInfo`는 아직 만들지 않은 주소를 확인하는 테스트라 지금은 실패합니다.

## 아직 못 한 것

- 장바구니 (버튼만 있습니다)
- 회원가입
- 문의글에 답변 달기
- 비회원이 나중에 주문을 다시 조회하는 기능
- 결제창을 그냥 닫았을 때 남는 대기 주문 정리

---

브랜드와 상품 정보는 모두 지어낸 것입니다. 화면은 HTML5 UP의 Story 템플릿을 바탕으로 고쳤습니다. ([라이선스](src/main/resources/static/story/LICENSE.txt))

상품 사진은 [Unsplash](https://unsplash.com/license)에서 가져왔습니다. 사진: [mockupbee](https://unsplash.com/photos/4rUYuwJ2vGw), [Ryan Hoffman](https://unsplash.com/photos/A7f7XRKgUWc), [Priscilla Luna Riguera](https://unsplash.com/photos/PbzOBFz8Ulc), [la crafter](https://unsplash.com/photos/JgDbCod2gg4), [Mediamodifier](https://unsplash.com/photos/kJXGTOY1wLQ), [Victoria Priessnitz](https://unsplash.com/photos/VsCBt8j-qg4), [tian dayong](https://unsplash.com/photos/9Pspyy5lEMw), [Jason Leung](https://unsplash.com/photos/qrgGtv2jgrY), [Nimble Made](https://unsplash.com/photos/hMMXhKSZk7k), [Vetrivel Viswanathar](https://unsplash.com/photos/LkR6zTayf-o), [TuanAnh Blue](https://unsplash.com/photos/h6PKsr0wDH4), [Nelson Ndongala](https://unsplash.com/photos/kU8e2jfaocU), [Bulbul Ahmed](https://unsplash.com/photos/J3-4aCOLOdg), [Shelter](https://unsplash.com/photos/xEraWP_ZRGU), [engin akyurt](https://unsplash.com/photos/Hd4nlxLgIbA)
