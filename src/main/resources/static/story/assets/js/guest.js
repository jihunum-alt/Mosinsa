/*
 * 비로그인 이용 시간 관리 (fragments/header.html 의 확인 창)
 *
 *   - 10분마다 "계속 이용하시겠습니까?" 창을 띄움
 *       예     → 서버에 연장 요청 (POST /guest/extend.do)
 *       아니요 → 비로그인 종료 → 로그인 화면
 *       60초 동안 답 없음 → 종료 → 로그인 화면
 *   - 30분이 되면 자동으로 로그인 화면
 *
 * 시간 판단은 서버가 함 (GuestPolicy). 이 파일은 "언제 창을 띄울지"만 맞춰 줌
 *   → 창을 띄우기 전에 항상 서버에 지금 상태를 물어봄 (다른 탭에서 이미 "예"를 눌렀을 수 있음)
 */
(function () {
    var modal = document.getElementById("guest-modal");
    var endForm = document.getElementById("guest-end-form");
    if (!modal || !endForm) return;

    var yesBtn = document.getElementById("guest-yes");
    var noBtn = document.getElementById("guest-no");
    var answerLeft = document.getElementById("guest-answer-left");
    var headerRemaining = document.getElementById("guest-remaining");
    var modalRemaining = document.getElementById("guest-modal-remaining");

    var promptTimer = null;
    var answerTimer = null;
    var ending = false;   // 끝내기를 이미 보냈으면 다시 보내지 않음
    var endAt = Date.now() + Number(modal.getAttribute("data-ends-in")) * 1000;   // 30분 끝나는 시각 (이 브라우저 기준)

    // ===== 서버와 통신 =====

    function request(method, url) {
        return fetch(url, { method: method, credentials: "same-origin", cache: "no-store" })
            .then(function (res) {
                return res.json().then(function (body) {
                    if (!res.ok) {                       // 이미 끝난 세션 → 서버가 알려 준 로그인 화면으로
                        location.href = body.redirect || "/login.do";
                        throw new Error("guest ended");
                    }
                    return body;
                });
            });
    }

    /** 서버 상태에 맞춰 다음 일정 잡기 */
    function apply(status) {
        endAt = Date.now() + status.endsIn * 1000;
        clearTimeout(promptTimer);
        if (status.state === "ASKING") {
            showModal(status.answerIn);
        } else if (status.promptIn >= 0) {
            hideModal();
            promptTimer = setTimeout(checkAndAsk, status.promptIn * 1000);
        } else {
            hideModal();   // 남은 확인 없음 (30분에 자동 종료만 남음)
        }
    }

    function checkAndAsk() {
        request("GET", "/guest/status.do").then(apply).catch(function () {});
    }

    /** 끝내기: 폼으로 보내서 서버가 세션을 끊고 로그인 화면으로 보냄 */
    function end(reason) {
        if (ending || window.mosinsaPaying) return;   // 결제창이 떠 있으면 결제가 끝날 때까지 기다림 (order.js)
        ending = true;
        clearTimeout(promptTimer);
        clearInterval(answerTimer);
        endForm.elements.reason.value = reason;
        endForm.submit();
    }

    // ===== 확인 창 =====

    function showModal(seconds) {
        if (modal.hidden) {
            modal.hidden = false;
            document.body.classList.add("is-guest-modal-open");
            yesBtn.focus();
        }
        var left = Math.max(0, seconds);
        answerLeft.textContent = left;
        clearInterval(answerTimer);
        answerTimer = setInterval(function () {
            left--;
            answerLeft.textContent = Math.max(0, left);
            if (left <= 0) {
                clearInterval(answerTimer);
                // 답이 없으면 서버에 한 번 더 확인 (다른 탭에서 "예"를 눌렀으면 계속 이용)
                request("GET", "/guest/status.do").then(function (status) {
                    if (status.state === "ASKING") end("timeout");
                    else apply(status);
                }).catch(function () {});
            }
        }, 1000);
    }

    function hideModal() {
        clearInterval(answerTimer);
        if (!modal.hidden) {
            modal.hidden = true;
            document.body.classList.remove("is-guest-modal-open");
        }
    }

    yesBtn.addEventListener("click", function () {
        yesBtn.disabled = true;
        request("POST", "/guest/extend.do")
            .then(apply)
            .catch(function () {})
            .finally(function () { yesBtn.disabled = false; });
    });

    noBtn.addEventListener("click", function () {
        end("ended");
    });

    // 창이 떠 있을 때 Esc 는 닫기가 아니라 아무 일도 안 함 (꼭 예/아니요를 고르게)
    modal.addEventListener("keydown", function (e) {
        if (e.key === "Escape") e.preventDefault();
        if (e.key === "Tab") {   // 창 안에서만 Tab 이동
            if (document.activeElement === yesBtn && !e.shiftKey) { e.preventDefault(); noBtn.focus(); }
            else if (document.activeElement === noBtn && e.shiftKey) { e.preventDefault(); yesBtn.focus(); }
        }
    });

    // ===== 남은 시간 표시 + 30분 끝 =====

    function format(seconds) {
        var s = Math.max(0, Math.ceil(seconds));
        var m = Math.floor(s / 60);
        var r = s % 60;
        return m + ":" + (r < 10 ? "0" : "") + r;
    }

    setInterval(function () {
        var left = (endAt - Date.now()) / 1000;
        if (headerRemaining) headerRemaining.textContent = format(left);
        if (modalRemaining) modalRemaining.textContent = format(left);
        if (left <= 0) end("expired");
    }, 1000);

    // 처음: 화면에 실려 온 값으로 일정 잡기 (페이지를 열었을 때 이미 확인 중이면 바로 창)
    apply({
        state: Number(modal.getAttribute("data-prompt-in")) === 0 ? "ASKING" : "ACTIVE",
        promptIn: Number(modal.getAttribute("data-prompt-in")),
        endsIn: Number(modal.getAttribute("data-ends-in")),
        answerIn: 60
    });
    if (Number(modal.getAttribute("data-prompt-in")) === 0) checkAndAsk();   // 정확한 남은 답변 시간은 서버에 물어봄
})();
