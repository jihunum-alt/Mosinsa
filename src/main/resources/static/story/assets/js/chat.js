/*
 * 실시간 상담 위젯 (고객용)
 *   - 오른쪽 아래 버튼을 누르면 상담 창이 열림
 *   - 로그인한 고객이면 웹소켓으로 연결해서 상담원과 실시간 대화
 *     (자바 /ws/chat 또는 파이썬 채팅 서버, 연결 방법은 chat-connect.js)
 *   - 운영 시간(09:00~18:00) 여부와 상담원 접속 여부는 서버가 알려 줌
 *
 * 화면에 글자를 넣을 때는 항상 textContent 를 씀 (innerHTML 금지)
 *   → 메시지에 <script> 같은 걸 넣어도 글자로만 보이고 실행되지 않음 (XSS 방지)
 */
(function () {
    var widget = document.getElementById("chat-widget");
    if (!widget) return;

    var fab = document.getElementById("chat-fab");
    var badge = document.getElementById("chat-fab-badge");
    var panel = document.getElementById("chat-panel");
    var closeBtn = document.getElementById("chat-close");
    var stateText = document.getElementById("chat-state");
    var log = document.getElementById("chat-log");
    var form = document.getElementById("chat-form");
    var input = document.getElementById("chat-input");
    var sendBtn = document.getElementById("chat-send");

    var loggedIn = widget.getAttribute("data-logged-in") === "true";
    var isAdmin = widget.getAttribute("data-admin") === "true";
    var canChat = loggedIn && !isAdmin && log && form;

    var socket = null;
    var unread = 0;
    var retry = 0;
    var status = { open: false, adminOnline: false };

    // ===== 창 열기 / 닫기 =====

    function isOpen() {
        return !panel.hidden;
    }

    function openPanel() {
        panel.hidden = false;
        widget.classList.add("is-open");
        fab.setAttribute("aria-expanded", "true");
        fab.setAttribute("aria-label", "실시간 상담 닫기");
        setUnread(0);
        if (canChat) {
            connect();
            if (!input.disabled) input.focus();
        } else {
            stateText.textContent = loggedIn ? "상담원 화면에서 답변할 수 있어요" : "로그인이 필요해요";
        }
    }

    function closePanel() {
        panel.hidden = true;
        widget.classList.remove("is-open");
        fab.setAttribute("aria-expanded", "false");
        fab.setAttribute("aria-label", "실시간 상담 열기");
        fab.focus();
    }

    fab.addEventListener("click", function () {
        if (isOpen()) closePanel();
        else openPanel();
    });
    closeBtn.addEventListener("click", closePanel);
    document.addEventListener("keydown", function (e) {
        if (e.key === "Escape" && isOpen()) closePanel();
    });

    function setUnread(n) {
        unread = n;
        badge.textContent = n > 9 ? "9+" : String(n);
        badge.hidden = n === 0;
    }

    if (!canChat) return;   // 아래는 로그인한 고객만

    // ===== 웹소켓 =====

    var connecting = false;

    function connect() {
        if (connecting) return;
        if (socket && (socket.readyState === WebSocket.OPEN || socket.readyState === WebSocket.CONNECTING)) return;
        connecting = true;
        stateText.textContent = "연결하는 중...";

        // 설정에 따라 자바 /ws/chat 또는 파이썬 채팅 서버로 연결 (chat-connect.js)
        MosinsaChat.open(widget, { onopen: onOpen, onmessage: onMessage, onclose: onClose })
            .then(function (s) {
                socket = s;
            })
            .catch(function (err) {
                // 토큰을 못 받음: 로그인이 풀렸거나(401) 사용할 수 없는 계정(403)이면 다시 시도하지 않음
                stateText.textContent = err.message;
                if (err.status !== 401 && err.status !== 403) retryLater();
            })
            .finally(function () {
                connecting = false;
            });
    }

    function onOpen() {
        retry = 0;
    }

    function retryLater() {
        retry++;
        if (retry <= 5) {
            setTimeout(connect, Math.min(1000 * retry, 5000));
        } else {
            stateText.textContent = "연결할 수 없어요. 새로고침 후 다시 시도해 주세요.";
        }
    }

    function onMessage(event) {
        var data;
        try {
            data = JSON.parse(event.data);
        } catch (e) {
            return;
        }
        if (data.type === "status") {
            status = data;
            renderStatus();
        } else if (data.type === "history") {
            log.textContent = "";
            if (data.messages.length === 0) {
                addSystem("안녕하세요! 무엇을 도와드릴까요? 상담원이 확인 후 답변드려요.");
            }
            data.messages.forEach(addMessage);
        } else if (data.type === "message") {
            addMessage(data);
            if (!isOpen() && data.sender === "ADMIN") setUnread(unread + 1);
        } else if (data.type === "error") {
            addSystem(data.message);
        }
    }

    function onClose(event) {
        setInputEnabled(false);
        // 1008(정책 위반) 등 서버가 거절한 경우 또는 로그인 세션이 없으면 다시 연결하지 않음
        if (event.code === 1008 || event.code === 1003) {
            stateText.textContent = "연결할 수 없어요. 다시 로그인해 주세요.";
            return;
        }
        stateText.textContent = "연결이 끊겼어요. 다시 연결하는 중...";
        retryLater();
    }

    function renderStatus() {
        if (!status.open) {
            stateText.textContent = "지금은 상담 시간이 아니에요";
            setInputEnabled(false);
            input.placeholder = "상담 시간(" + status.hours + ")에 다시 찾아 주세요";
        } else {
            stateText.textContent = status.adminOnline ? "● 상담원 연결 가능" : "상담원이 곧 확인할 거예요";
            stateText.classList.toggle("is-online", !!status.adminOnline);
            setInputEnabled(true);
            input.placeholder = "메시지를 입력하세요";
        }
    }

    function setInputEnabled(enabled) {
        input.disabled = !enabled;
        sendBtn.disabled = !enabled;
    }

    // ===== 메시지 표시 =====

    function addMessage(m) {
        var li = document.createElement("li");
        li.className = "chat-msg " + (m.sender === "ADMIN" ? "is-admin" : "is-me");

        if (m.sender === "ADMIN") {
            var who = document.createElement("span");
            who.className = "chat-msg-name";
            who.textContent = "상담원 " + m.name;
            li.appendChild(who);
        }
        var bubble = document.createElement("p");
        bubble.className = "chat-bubble";
        bubble.textContent = m.text;

        var time = document.createElement("time");
        time.textContent = m.time;

        li.appendChild(bubble);
        li.appendChild(time);
        log.appendChild(li);
        log.scrollTop = log.scrollHeight;
    }

    function addSystem(text) {
        var li = document.createElement("li");
        li.className = "chat-msg is-system";
        li.textContent = text;
        log.appendChild(li);
        log.scrollTop = log.scrollHeight;
    }

    // ===== 보내기 =====

    form.addEventListener("submit", function (e) {
        e.preventDefault();
        var text = input.value.trim();
        if (!text || !socket || socket.readyState !== WebSocket.OPEN) return;
        socket.send(JSON.stringify({ type: "message", text: text }));
        input.value = "";
        input.focus();
    });

    // Enter: 보내기, Shift+Enter: 줄바꿈 (한글 입력 중 Enter 는 무시)
    input.addEventListener("keydown", function (e) {
        if (e.key === "Enter" && !e.shiftKey && !e.isComposing) {
            e.preventDefault();
            form.requestSubmit();
        }
    });
})();
