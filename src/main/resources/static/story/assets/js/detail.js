/*
 * 상품 상세 페이지
 *   - 수량 + / - (1~10개), 총 상품 금액 계산
 *   - 바로 구매: 사이즈를 골랐는지 확인 → 주문서(/order/checkout.do)로 이동
 *   - 장바구니: 아직 준비 중
 */
(function () {
    var form = document.getElementById("buy-form");
    if (!form) return;

    var unitPrice = Number(form.dataset.price) || 0;
    var qtyInput = document.getElementById("qty");
    var totalEl = document.getElementById("total-price");
    var messageEl = document.getElementById("buy-message");

    var MIN_QTY = 1;
    var MAX_QTY = 10;

    function formatWon(n) {
        return n.toLocaleString("ko-KR") + "원";
    }

    function clampQty(value) {
        var n = parseInt(value, 10);
        if (isNaN(n)) n = MIN_QTY;
        return Math.min(MAX_QTY, Math.max(MIN_QTY, n));
    }

    function updateTotal() {
        if (!qtyInput || !totalEl) return;
        var qty = clampQty(qtyInput.value);
        qtyInput.value = qty;
        totalEl.textContent = formatWon(unitPrice * qty);
    }

    function showMessage(text, isError) {
        messageEl.textContent = text;
        messageEl.classList.toggle("is-error", !!isError);
    }

    // 수량 버튼
    form.querySelectorAll(".qty-btn").forEach(function (btn) {
        btn.addEventListener("click", function () {
            qtyInput.value = clampQty(qtyInput.value) + Number(btn.dataset.qty);
            updateTotal();
        });
    });
    if (qtyInput) qtyInput.addEventListener("change", updateTotal);

    // 사이즈를 고르면 안내 문구 지우기
    form.querySelectorAll('input[name="size"]').forEach(function (radio) {
        radio.addEventListener("change", function () { showMessage(""); });
    });

    // 장바구니 / 바로 구매
    form.querySelectorAll("[data-action]").forEach(function (btn) {
        btn.addEventListener("click", function () {
            var size = form.querySelector('input[name="size"]:checked');
            if (!size) {
                showMessage("사이즈를 선택해 주세요.", true);
                form.querySelector('input[name="size"]').focus();
                return;
            }
            if (btn.dataset.action === "buy") {
                // 금액은 주문서에서 서버가 다시 계산함 (여기서는 상품/사이즈/수량만 넘김)
                location.href = "/order/checkout.do?productId=" + encodeURIComponent(form.dataset.productId)
                        + "&size=" + encodeURIComponent(size.value)
                        + "&qty=" + clampQty(qtyInput.value);
                return;
            }
            showMessage(size.value + " 사이즈 " + clampQty(qtyInput.value) + "개 · 장바구니 기능은 준비 중입니다.", false);
        });
    });

    updateTotal();
})();
