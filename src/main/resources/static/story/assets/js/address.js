/*
 * 주소 찾기 (카카오 우편번호 서비스)
 *   주문서의 "주소 찾기" 버튼이 onclick="fn_adreessearch()" 로 실행함
 *   fragments/common.html 의 postcode 조각이 불러옴 (제이쿼리 필요)
 */
function fn_adreessearch() {
    new kakao.Postcode({
        // 검색 결과에서 주소를 고르면 실행됨. 고른 주소는 data 에 들어 있음
        oncomplete: function (data) {
            // 도로명(R)을 골랐으면 도로명 주소, 지번(J)을 골랐으면 지번 주소
            var address = data.userSelectedType === "R" ? data.roadAddress : data.jibunAddress;

            // 건물 이름이 있으면 뒤에 붙임. 예) 서울 중구 세종대로 110 (서울특별시청)
            if (data.buildingName) {
                address += " (" + data.buildingName + ")";
            }

            $("#zipCode").val(data.zonecode);       // 우편번호 5자리
            $("#address").val(address);
            $("#addressDetail").val("").focus();    // 이전 상세 주소는 지우고 바로 입력하게 함
        }
    }).open();
}
