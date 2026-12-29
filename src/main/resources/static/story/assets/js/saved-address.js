/*
 * 주문서에서 저장한 배송지 고르기 (로그인한 회원, 저장한 배송지가 있을 때만)
 *   - 배송지를 고르면 아래 칸에 자동으로 채움
 *   - "직접 입력"을 고르면 칸을 비움
 *   - 칸을 직접 고치거나 "주소 찾기"를 누르면 선택을 "직접 입력"으로 바꿈 (내용은 그대로)
 *   배송지 값은 각 라디오 버튼의 data-... 에 들어 있음 (checkout.html)
 */
$(function () {
    var $choices = $("input[name='savedAddress']");
    if ($choices.length === 0) return;

    var $fields = $("#receiverName, #receiverPhone, #zipCode, #address, #addressDetail");

    function fill() {
        var $selected = $choices.filter(":checked");
        $fields.each(function () {
            // attr 을 쓰는 이유: data() 는 "04524" 같은 값을 숫자로 바꿀 수 있음
            $(this).val($selected.attr("data-" + this.id.toLowerCase()) || "");
        });
    }

    $choices.on("change", fill);

    $fields.on("input", chooseDirect);
    $("#search").on("click", chooseDirect);

    function chooseDirect() {
        $("#saved-direct").prop("checked", true);
    }

    fill();   // 처음에는 첫 번째 배송지가 골라져 있음
});
