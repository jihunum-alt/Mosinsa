/*
 * 주문서 → 토스페이먼츠 결제창 (templates/order/checkout.html)
 *
 *   1) "결제하기" → 서버에 주문 만들기 (POST /order/create.do)
 *        금액은 서버가 DB 가격으로 계산해서 돌려줌 (화면의 금액을 보내지 않음)
 *   2) 그 주문번호와 금액으로 토스 결제창 열기 (카드 결제만)
 *   3) 결제창이 끝나면 토스가 successUrl / failUrl 로 이동시킴
 *        → 서버(PaymentCon)가 금액 확인 후 승인 API 를 불러야 결제가 확정됨
 */
(function () {
    var form = document.getElementById("order-form");
    var payBtn = document.getElementById("order-pay");
    var messageEl = document.getElementById("order-message");
    if (!form || !payBtn) return;

    /** 결제창 준비. 실패하면(SDK 를 못 불러옴, 키가 잘못됨) 예외 → 화면에 이유를 보여줌 */
    function preparePayment() {
        if (typeof TossPayments === "undefined") {
            throw new Error("결제 모듈을 불러오지 못했어요. 새로고침 후 다시 시도해 주세요.");
        }
        // ANONYMOUS: 비회원 결제 (카드 정보를 토스에 저장하지 않음)
        return TossPayments(form.dataset.clientKey).payment({ customerKey: TossPayments.ANONYMOUS });
    }

    function showMessage(text) {
        messageEl.textContent = text;
        messageEl.classList.toggle("is-error", !!text);
    }

    function setBusy(busy) {
        payBtn.disabled = busy;
        payBtn.classList.toggle("is-busy", busy);
    }

    /** 브라우저에서 먼저 간단히 확인 (서버에서도 다시 확인함) */
    function check() {
        var required = [["receiverName", "받는 분"], ["receiverPhone", "연락처"], ["zipCode", "우편번호"], ["address", "주소"]];
        for (var i = 0; i < required.length; i++) {
            var input = form.elements[required[i][0]];
            if (!input.value.trim()) {
                input.focus();
                return required[i][1] + "을(를) 입력해 주세요.";
            }
        }
        if (!/^\d{5}$/.test(form.elements.zipCode.value.trim())) {
            form.elements.zipCode.focus();
            return "우편번호 5자리를 입력해 주세요.";
        }
        return null;
    }

    form.addEventListener("submit", function (e) {
        e.preventDefault();
        var problem = check();
        if (problem) {
            showMessage(problem);
            return;
        }
        var payment;
        try {
            payment = preparePayment();   // 주문을 만들기 전에 먼저 확인 → 결제 못 할 주문이 쌓이지 않음
        } catch (err) {
            showMessage(err.message || "결제를 시작하지 못했어요.");
            return;
        }
        showMessage("");
        setBusy(true);

        var body = new URLSearchParams(new FormData(form));
        body.append("productId", form.dataset.productId);
        body.append("size", form.dataset.size);
        body.append("qty", form.dataset.qty);

        fetch("/order/create.do", { method: "POST", body: body, credentials: "same-origin" })
            .then(function (res) {
                if (res.redirected) {              // 이용 시간이 끝나 서버가 로그인 화면으로 보냄
                    location.href = res.url;
                    return new Promise(function () {});
                }
                return res.json().then(function (data) {
                    if (!res.ok) throw new Error(data.message || "주문을 만들지 못했어요.");
                    return data;
                });
            })
            .then(function (order) {
                window.mosinsaPaying = true;       // 결제창이 떠 있는 동안 guest.js 가 화면을 끝내지 않게
                return payment.requestPayment({
                    method: "CARD",
                    amount: { currency: "KRW", value: order.amount },
                    orderId: order.orderNo,
                    orderName: order.orderName,
                    successUrl: location.origin + "/payment/success.do",
                    failUrl: location.origin + "/payment/fail.do",
                    customerName: order.customerName || undefined,
                    customerEmail: order.customerEmail || undefined,
                    card: { useEscrow: false, flowMode: "DEFAULT", useCardPoint: false, useAppCardOnly: false }
                });
            })
            .catch(function (err) {
                // PC 에서 결제창을 닫으면 여기로 옴 (모바일은 failUrl 로 이동)
                showMessage(err && err.code === "USER_CANCEL" ? "결제를 취소했어요." : (err.message || "결제를 시작하지 못했어요."));
                window.mosinsaPaying = false;
                setBusy(false);
            });
    });
})();
