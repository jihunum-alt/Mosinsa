/*
 * 실시간 상담 - 상담원(관리자) 화면 (templates/admin/chat.html)
 *   왼쪽 목록에서 고객을 고르면 지난 대화를 불러오고, 답장을 보낼 수 있음
 *   글자는 항상 textContent 로 넣음 (고객이 보낸 HTML/스크립트가 실행되지 않게)
 *   연결은 chat-connect.js (설정에 따라 자바 /ws/chat 또는 파이썬 채팅 서버)
 */
(function () {
    var conn = document.getElementById("admin-chat-conn");
    var rooms = document.getElementById("admin-chat-rooms");
    var head = document.getElementById("admin-chat-room-head");
    var log = document.getElementById("admin-chat-log");
    var form = document.getElementById("admin-chat-form");
    var input = document.getElementById("admin-chat-input");
    var sendBtn = document.getElementById("admin-chat-send");

    var socket = null;
    var currentUserId = null;
    var retry = 0;
    var lastItems = [];

    var container = document.getElementById("admin-chat");

    function connect() {
        // 설정에 따라 자바 /ws/chat 또는 파이썬 채팅 서버로 연결 (chat-connect.js)
        MosinsaChat.open(container, { onopen: onOpen, onmessage: onMessage, onclose: onClose })
            .then(function (s) {
                socket = s;
            })
            .catch(function (err) {
                conn.textContent = err.message;
                conn.className = "admin-chat-conn is-offline";
                if (err.status !== 401 && err.status !== 403) retryLater();
            });
    }

    function onOpen() {
        retry = 0;
        conn.textContent = "● 연결됨";
        conn.className = "admin-chat-conn is-online";
        if (currentUserId !== null) {
            socket.send(JSON.stringify({ type: "open", userId: currentUserId }));
        }
    }

    function onMessage(event) {
        var data;
        try {
            data = JSON.parse(event.data);
        } catch (e) {
            return;
        }
        if (data.type === "conversations") {
            lastItems = data.items;
            renderRooms();
        } else if (data.type === "history") {
            if (data.userId !== currentUserId) return;
            log.textContent = "";
            data.messages.forEach(addMessage);
        } else if (data.type === "message") {
            if (data.userId === currentUserId) addMessage(data);
        } else if (data.type === "status") {
            if (!data.open) {
                conn.textContent = "● 연결됨 (상담 시간 외: 고객은 메시지를 보낼 수 없음)";
            }
        } else if (data.type === "error") {
            addSystem(data.message);
        }
    }

    function onClose(event) {
        conn.className = "admin-chat-conn is-offline";
        setInputEnabled(false);
        if (event.code === 1008) {   // 서버가 인증을 거절함 → 다시 시도해도 소용없음
            conn.textContent = "연결이 거절되었습니다. 다시 로그인해 주세요.";
            return;
        }
        conn.textContent = "연결이 끊겼습니다. 다시 연결하는 중...";
        retryLater();
    }

    function retryLater() {
        retry++;
        if (retry <= 10) {
            setTimeout(connect, Math.min(1000 * retry, 5000));
        } else {
            conn.textContent = "연결할 수 없습니다. 새로고침해 주세요.";
        }
    }

    // ===== 목록 =====

    function renderRooms() {
        rooms.textContent = "";
        if (lastItems.length === 0) {
            var empty = document.createElement("li");
            empty.className = "admin-chat-empty";
            empty.textContent = "아직 상담 요청이 없습니다.";
            rooms.appendChild(empty);
            return;
        }
        lastItems.forEach(function (item) {
            var li = document.createElement("li");
            var btn = document.createElement("button");
            btn.type = "button";
            btn.className = "admin-chat-room-btn" + (item.userId === currentUserId ? " is-active" : "");

            var top = document.createElement("span");
            top.className = "admin-chat-room-top";
            var dot = document.createElement("i");
            dot.className = "admin-chat-dot" + (item.online ? " is-online" : "");
            dot.setAttribute("aria-label", item.online ? "접속 중" : "접속 안 함");
            var name = document.createElement("b");
            name.textContent = item.name;
            var id = document.createElement("small");
            id.textContent = item.loginId;
            var time = document.createElement("time");
            time.textContent = item.lastTime;
            top.appendChild(dot);
            top.appendChild(name);
            top.appendChild(id);
            top.appendChild(time);

            var preview = document.createElement("span");
            preview.className = "admin-chat-preview";
            preview.textContent = item.lastText || "(대화 없음)";

            btn.appendChild(top);
            btn.appendChild(preview);
            if (item.unread > 0) {
                var badge = document.createElement("span");
                badge.className = "admin-chat-unread";
                badge.textContent = item.unread;
                btn.appendChild(badge);
            }
            btn.addEventListener("click", function () {
                openRoom(item);
            });
            li.appendChild(btn);
            rooms.appendChild(li);
        });
    }

    function openRoom(item) {
        currentUserId = item.userId;
        head.textContent = item.name + " (" + item.loginId + ")" + (item.online ? " · 접속 중" : " · 접속 안 함");
        log.textContent = "";
        setInputEnabled(true);
        socket.send(JSON.stringify({ type: "open", userId: item.userId }));
        renderRooms();
        input.focus();
    }

    // ===== 대화 =====

    function addMessage(m) {
        var li = document.createElement("li");
        li.className = "admin-chat-msg " + (m.sender === "ADMIN" ? "is-me" : "is-customer");
        var who = document.createElement("span");
        who.className = "admin-chat-msg-name";
        who.textContent = (m.sender === "ADMIN" ? "상담원 " : "") + m.name + " · " + m.time;
        var bubble = document.createElement("p");
        bubble.textContent = m.text;
        li.appendChild(who);
        li.appendChild(bubble);
        log.appendChild(li);
        log.scrollTop = log.scrollHeight;
    }

    function addSystem(text) {
        var li = document.createElement("li");
        li.className = "admin-chat-msg is-system";
        li.textContent = text;
        log.appendChild(li);
        log.scrollTop = log.scrollHeight;
    }

    function setInputEnabled(enabled) {
        input.disabled = !enabled || currentUserId === null;
        sendBtn.disabled = input.disabled;
    }

    form.addEventListener("submit", function (e) {
        e.preventDefault();
        var text = input.value.trim();
        if (!text || currentUserId === null || !socket || socket.readyState !== WebSocket.OPEN) return;
        socket.send(JSON.stringify({ type: "message", to: currentUserId, text: text }));
        input.value = "";
        input.focus();
    });

    input.addEventListener("keydown", function (e) {
        if (e.key === "Enter" && !e.shiftKey && !e.isComposing) {
            e.preventDefault();
            form.requestSubmit();
        }
    });

    connect();
})();
