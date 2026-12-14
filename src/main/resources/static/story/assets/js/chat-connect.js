/*
 * 상담 웹소켓 연결 (chat.js, admin-chat.js 가 같이 씀)
 *
 *   자바 서버 설정 : 같은 사이트의 /ws/chat 에 연결 (로그인 세션 쿠키로 확인)
 *   파이썬 서버 설정:
 *     1) 쇼핑몰(자바)에서 채팅 토큰을 받음  GET /chat/token.do
 *     2) 파이썬 서버 주소로 웹소켓 연결
 *     3) 연결되자마자 첫 메시지로 {"type":"auth","token":...} 전송
 *     (토큰을 주소에 넣지 않아서 서버 접속 기록에 토큰이 남지 않음)
 *
 * 사용법: MosinsaChat.open(element, handlers) → Promise<WebSocket>
 *   element 의 data-socket-url / data-token-url 을 보고 어느 서버인지 판단
 */
window.MosinsaChat = (function () {
    function sameSiteUrl() {
        return (location.protocol === "https:" ? "wss://" : "ws://") + location.host + "/ws/chat";
    }

    /** 토큰 받기. 실패하면 이유가 담긴 Error (status 401/403 이면 다시 시도해도 소용없음) */
    function fetchToken(tokenUrl) {
        return fetch(tokenUrl, { credentials: "same-origin", cache: "no-store" }).then(function (res) {
            return res.json().catch(function () { return {}; }).then(function (body) {
                if (!res.ok || !body.token) {
                    var err = new Error(body.message || "상담 연결 준비에 실패했어요.");
                    err.status = res.status;
                    throw err;
                }
                return body.token;
            });
        });
    }

    function open(element, handlers) {
        var socketUrl = element.getAttribute("data-socket-url");
        var tokenUrl = element.getAttribute("data-token-url");

        // 자바 서버: 바로 연결
        if (!socketUrl || !tokenUrl) {
            var socket = new WebSocket(sameSiteUrl());
            attach(socket, handlers, null);
            return Promise.resolve(socket);
        }

        // 파이썬 서버: 토큰 → 연결 → 첫 메시지로 토큰
        return fetchToken(tokenUrl).then(function (token) {
            var socket = new WebSocket(socketUrl);
            attach(socket, handlers, token);
            return socket;
        });
    }

    function attach(socket, handlers, token) {
        socket.onopen = function () {
            if (token) socket.send(JSON.stringify({ type: "auth", token: token }));
            if (handlers.onopen) handlers.onopen();
        };
        socket.onmessage = handlers.onmessage;
        socket.onclose = handlers.onclose;
    }

    return { open: open };
})();
