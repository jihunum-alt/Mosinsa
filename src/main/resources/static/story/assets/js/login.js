(function($) {
    $("#submitlogin").on("click", function (e) {
        e.preventDefault();                       // 폼 기본 제출(새로고침) 막기

        var username = $.trim($("#username").val());
        var password = $("#password").val();
        var $status  = $("#login-status");

        // 1. 입력값 확인
        if (!username || !password) {
            $status.text("아이디와 비밀번호를 입력하세요.");
            return;
        }

        // 2. 중복 클릭 막기
        var $btn = $(this).prop("disabled", true).text("로그인 중...");

        // 3. 서버(LoginCon의 POST /login.do)로 전송
        $.post("/login.do", { username: username, password: password })
            .done(function (res) {
                if (res.success) {
                    location.href = res.redirect;      // 성공하면 /portal/portal.do로 이동
                } else {
                    $status.text(res.message);         // 실패 메시지 표시
                    $("#password").val("").focus();
                }
            })
            .fail(function () {
                $status.text("서버와 통신 중 오류가 발생했습니다. 잠시 후 다시 시도해 주세요.");
            })
            .always(function () {
                $btn.prop("disabled", false).text("로그인");
            });
    });

    // 비밀번호 칸에서 Enter를 눌러도 로그인
    $("#password").on("keydown", function (e) {
        if (e.key === "Enter") $("#submitlogin").click();
    });








})(jQuery);