/*
 * 햄버거 버튼 → 카테고리 메뉴 열기 / 닫기
 *   - 햄버거 버튼 클릭: 열기
 *   - X 버튼, 바깥 어두운 영역 클릭, Esc 키: 닫기
 */
(function () {
    var toggle = document.querySelector(".menu-toggle");
    var menu = document.getElementById("category-menu");
    if (!toggle || !menu) return;

    var closeButton = menu.querySelector(".menu-close");

    function openMenu() {
        document.body.classList.add("is-menu-open");
        menu.setAttribute("aria-hidden", "false");
        toggle.setAttribute("aria-expanded", "true");
        closeButton.focus();                       // 키보드 사용자를 위해 메뉴 안으로 이동
    }

    function closeMenu() {
        if (!document.body.classList.contains("is-menu-open")) return;
        document.body.classList.remove("is-menu-open");
        menu.setAttribute("aria-hidden", "true");
        toggle.setAttribute("aria-expanded", "false");
        toggle.focus();                            // 닫으면 햄버거 버튼으로 돌아감
    }

    toggle.addEventListener("click", function () {
        if (document.body.classList.contains("is-menu-open")) closeMenu();
        else openMenu();
    });

    // data-menu-close 가 붙은 요소(X 버튼, 바깥 영역)를 누르면 닫기
    document.querySelectorAll("[data-menu-close]").forEach(function (el) {
        el.addEventListener("click", closeMenu);
    });

    document.addEventListener("keydown", function (e) {
        if (e.key === "Escape") closeMenu();
    });
})();
