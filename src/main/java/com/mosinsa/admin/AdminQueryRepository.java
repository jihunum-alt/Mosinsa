package com.mosinsa.admin;

import com.mosinsa.admin.AdminRows.InquiryDetail;
import com.mosinsa.admin.AdminRows.InquiryRow;
import com.mosinsa.admin.AdminRows.InquirySummary;
import com.mosinsa.admin.AdminRows.LockedUserRow;
import com.mosinsa.admin.AdminRows.LoginHistoryRow;
import com.mosinsa.admin.AdminRows.LoginSummary;
import com.mosinsa.admin.AdminRows.PaymentRow;
import com.mosinsa.admin.AdminRows.PaymentSummary;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.sql.Types;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

/**
 * 관리자 화면 조회용 SQL
 *
 * 여러 테이블을 JOIN 해서 화면에 보여주기만 하는 조회라 JPA 엔티티 대신 SQL 을 직접 씀
 * (ORDERS, PAYMENTS, INQUIRIES 는 아직 엔티티가 없음)
 *   - NamedParameterJdbcTemplate : SQL 의 :이름 자리에 값을 넣어 실행 (SQL 인젝션 방지)
 *   - 검색 조건이 없을 때는 null 을 넘기고 SQL 에서 (:값 IS NULL OR ...) 로 조건을 건너뜀
 *     (null 은 자료형을 알 수 없어서 Types.VARCHAR 로 알려줌)
 *   - 목록은 최신순 최대 MAX_ROWS 건만 가져옴 (페이지 나누기는 나중에 필요하면 추가)
 *     건수도 :maxRows 로 넘김. String.formatted() 로 SQL 에 끼워 넣으면
 *     LIKE '%' 의 % 를 서식 문자로 착각해서 오류가 남
 */
@Repository
public class AdminQueryRepository {

    static final int MAX_ROWS = 200;

    private final NamedParameterJdbcTemplate jdbc;

    public AdminQueryRepository(NamedParameterJdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    // =================================================================
    // 결제
    // =================================================================

    /** status 가 null 이면 전체 */
    public List<PaymentRow> findPayments(String status) {
        String sql = """
                SELECT p.PAYMENT_ID, o.ORDER_NO, NVL(u.LOGIN_ID, '비회원') AS LOGIN_ID,
                       NVL(u.NAME, o.RECEIVER_NAME) AS USER_NAME, p.AMOUNT, p.STATUS, p.CARD_COMPANY, p.CARD_NUMBER_MASKED, p.INSTALLMENT_MONTHS,
                       p.APPROVAL_NO, p.APPROVED_AT, p.CANCELED_AMOUNT, p.FAIL_MESSAGE, p.CREATED_AT
                  FROM PAYMENTS p
                  JOIN ORDERS o ON o.ORDER_ID = p.ORDER_ID
                  LEFT JOIN USERS u ON u.USER_ID = o.USER_ID   -- 비회원 주문도 나오게 LEFT JOIN
                 WHERE (:status IS NULL OR p.STATUS = :status)
                 ORDER BY p.CREATED_AT DESC, p.PAYMENT_ID DESC
                 FETCH FIRST :maxRows ROWS ONLY
                """;

        return jdbc.query(sql, new MapSqlParameterSource().addValue("status", status, Types.VARCHAR).addValue("maxRows", MAX_ROWS), (rs, i) -> new PaymentRow(
                rs.getLong("PAYMENT_ID"),
                rs.getString("ORDER_NO"),
                rs.getString("LOGIN_ID"),
                rs.getString("USER_NAME"),
                rs.getLong("AMOUNT"),
                rs.getString("STATUS"),
                rs.getString("CARD_COMPANY"),
                rs.getString("CARD_NUMBER_MASKED"),
                rs.getInt("INSTALLMENT_MONTHS"),
                rs.getString("APPROVAL_NO"),
                toDateTime(rs, "APPROVED_AT"),
                rs.getLong("CANCELED_AMOUNT"),
                rs.getString("FAIL_MESSAGE"),
                toDateTime(rs, "CREATED_AT")));
    }

    public PaymentSummary paymentSummary() {
        String sql = """
                SELECT COUNT(CASE WHEN STATUS IN ('PAID', 'PARTIAL_CANCELED') THEN 1 END)               AS PAID_COUNT,
                       NVL(SUM(CASE WHEN STATUS IN ('PAID', 'PARTIAL_CANCELED')
                                    THEN AMOUNT - CANCELED_AMOUNT END), 0)                          AS NET_AMOUNT,
                       COUNT(CASE WHEN STATUS = 'CANCELED' THEN 1 END)                              AS CANCELED_COUNT,
                       COUNT(CASE WHEN STATUS = 'FAILED'   THEN 1 END)                              AS FAILED_COUNT
                  FROM PAYMENTS
                """;
        return jdbc.queryForObject(sql, new MapSqlParameterSource(), (rs, i) -> new PaymentSummary(
                rs.getLong("PAID_COUNT"), rs.getLong("NET_AMOUNT"),
                rs.getLong("CANCELED_COUNT"), rs.getLong("FAILED_COUNT")));
    }

    // =================================================================
    // 로그인 이력
    // =================================================================

    /**
     * @param loginId 아이디 검색어 (null 이면 전체, 일부만 입력해도 검색됨)
     * @param success true: 성공만, false: 실패만, null: 전체
     */
    public List<LoginHistoryRow> findLoginHistory(String loginId, Boolean success) {
        String sql = """
                SELECT h.HISTORY_ID, h.LOGIN_ID, u.NAME AS USER_NAME, h.SUCCESS_YN, h.FAIL_REASON,
                       h.IP_ADDRESS, h.USER_AGENT, h.LOGIN_AT
                  FROM LOGIN_HISTORY h
                  LEFT JOIN USERS u ON u.USER_ID = h.USER_ID
                 WHERE (:loginId IS NULL OR h.LOGIN_ID LIKE '%' || :loginId || '%')
                   AND (:successYn IS NULL OR h.SUCCESS_YN = :successYn)
                 ORDER BY h.LOGIN_AT DESC, h.HISTORY_ID DESC
                 FETCH FIRST :maxRows ROWS ONLY
                """;

        MapSqlParameterSource params = new MapSqlParameterSource()
                .addValue("loginId", loginId, Types.VARCHAR)
                .addValue("successYn", success == null ? null : (success ? "Y" : "N"), Types.VARCHAR)
                .addValue("maxRows", MAX_ROWS);

        return jdbc.query(sql, params, (rs, i) -> new LoginHistoryRow(
                rs.getLong("HISTORY_ID"),
                rs.getString("LOGIN_ID"),
                rs.getString("USER_NAME"),
                "Y".equals(rs.getString("SUCCESS_YN")),
                rs.getString("FAIL_REASON"),
                rs.getString("IP_ADDRESS"),
                rs.getString("USER_AGENT"),
                toDateTime(rs, "LOGIN_AT")));
    }

    /**
     * @param todayStart 오늘 0시. LOGIN_AT 은 자바(LocalDateTime.now())가 넣은 값이라
     *                   DB 서버 시간(SYSDATE, 컨테이너는 UTC) 대신 자바 기준 시각을 넘겨서 비교함
     */
    public LoginSummary loginSummary(LocalDateTime todayStart) {
        String sql = """
                SELECT (SELECT COUNT(*) FROM LOGIN_HISTORY WHERE LOGIN_AT >= :todayStart AND SUCCESS_YN = 'Y') AS TODAY_SUCCESS,
                       (SELECT COUNT(*) FROM LOGIN_HISTORY WHERE LOGIN_AT >= :todayStart AND SUCCESS_YN = 'N') AS TODAY_FAIL,
                       (SELECT COUNT(*) FROM USERS WHERE STATUS = 'LOCKED')                                    AS LOCKED_USERS
                  FROM DUAL
                """;
        return jdbc.queryForObject(sql, new MapSqlParameterSource("todayStart", Timestamp.valueOf(todayStart)),
                (rs, i) -> new LoginSummary(rs.getLong("TODAY_SUCCESS"), rs.getLong("TODAY_FAIL"),
                        rs.getLong("LOCKED_USERS")));
    }

    public List<LockedUserRow> findLockedUsers() {
        String sql = """
                SELECT USER_ID, LOGIN_ID, NAME, FAIL_COUNT, UPDATED_AT
                  FROM USERS
                 WHERE STATUS = 'LOCKED'
                 ORDER BY UPDATED_AT DESC
                """;
        return jdbc.query(sql, (rs, i) -> new LockedUserRow(
                rs.getLong("USER_ID"), rs.getString("LOGIN_ID"), rs.getString("NAME"),
                rs.getInt("FAIL_COUNT"), toDateTime(rs, "UPDATED_AT")));
    }

    // =================================================================
    // 문의글
    // =================================================================

    /** status 가 null 이면 전체 */
    public List<InquiryRow> findInquiries(String status) {
        String sql = """
                SELECT i.INQUIRY_ID, i.INQUIRY_TYPE, i.TITLE, u.LOGIN_ID, u.NAME AS USER_NAME,
                       p.NAME AS PRODUCT_NAME, o.ORDER_NO, i.STATUS, i.CREATED_AT, i.ANSWERED_AT
                  FROM INQUIRIES i
                  JOIN USERS u          ON u.USER_ID    = i.USER_ID
                  LEFT JOIN PRODUCTS p  ON p.PRODUCT_ID = i.PRODUCT_ID
                  LEFT JOIN ORDERS o    ON o.ORDER_ID   = i.ORDER_ID
                 WHERE (:status IS NULL OR i.STATUS = :status)
                 ORDER BY i.CREATED_AT DESC, i.INQUIRY_ID DESC
                 FETCH FIRST :maxRows ROWS ONLY
                """;

        return jdbc.query(sql, new MapSqlParameterSource().addValue("status", status, Types.VARCHAR).addValue("maxRows", MAX_ROWS), (rs, i) -> new InquiryRow(
                rs.getLong("INQUIRY_ID"),
                rs.getString("INQUIRY_TYPE"),
                rs.getString("TITLE"),
                rs.getString("LOGIN_ID"),
                rs.getString("USER_NAME"),
                rs.getString("PRODUCT_NAME"),
                rs.getString("ORDER_NO"),
                rs.getString("STATUS"),
                toDateTime(rs, "CREATED_AT"),
                toDateTime(rs, "ANSWERED_AT")));
    }

    public Optional<InquiryDetail> findInquiry(long inquiryId) {
        String sql = """
                SELECT i.INQUIRY_ID, i.INQUIRY_TYPE, i.TITLE, i.CONTENT,
                       u.LOGIN_ID, u.NAME AS USER_NAME, u.EMAIL,
                       p.PRODUCT_ID, p.NAME AS PRODUCT_NAME, o.ORDER_NO,
                       i.STATUS, i.ANSWER, a.NAME AS ANSWERED_BY_NAME, i.CREATED_AT, i.ANSWERED_AT
                  FROM INQUIRIES i
                  JOIN USERS u          ON u.USER_ID    = i.USER_ID
                  LEFT JOIN PRODUCTS p  ON p.PRODUCT_ID = i.PRODUCT_ID
                  LEFT JOIN ORDERS o    ON o.ORDER_ID   = i.ORDER_ID
                  LEFT JOIN USERS a     ON a.USER_ID    = i.ANSWERED_BY
                 WHERE i.INQUIRY_ID = :id
                """;
        List<InquiryDetail> found = jdbc.query(sql, new MapSqlParameterSource("id", inquiryId),
                (rs, i) -> new InquiryDetail(
                        rs.getLong("INQUIRY_ID"),
                        rs.getString("INQUIRY_TYPE"),
                        rs.getString("TITLE"),
                        rs.getString("CONTENT"),
                        rs.getString("LOGIN_ID"),
                        rs.getString("USER_NAME"),
                        rs.getString("EMAIL"),
                        rs.getObject("PRODUCT_ID") == null ? null : rs.getLong("PRODUCT_ID"),
                        rs.getString("PRODUCT_NAME"),
                        rs.getString("ORDER_NO"),
                        rs.getString("STATUS"),
                        rs.getString("ANSWER"),
                        rs.getString("ANSWERED_BY_NAME"),
                        toDateTime(rs, "CREATED_AT"),
                        toDateTime(rs, "ANSWERED_AT")));
        return found.stream().findFirst();
    }

    public InquirySummary inquirySummary() {
        String sql = """
                SELECT COUNT(CASE WHEN STATUS = 'WAITING'  THEN 1 END) AS WAITING,
                       COUNT(CASE WHEN STATUS = 'ANSWERED' THEN 1 END) AS ANSWERED
                  FROM INQUIRIES
                """;
        return jdbc.queryForObject(sql, new MapSqlParameterSource(),
                (rs, i) -> new InquirySummary(rs.getLong("WAITING"), rs.getLong("ANSWERED")));
    }

    // =================================================================

    /** TIMESTAMP 컬럼 → LocalDateTime (NULL 이면 null) */
    private static LocalDateTime toDateTime(ResultSet rs, String column) throws SQLException {
        Timestamp ts = rs.getTimestamp(column);
        return ts == null ? null : ts.toLocalDateTime();
    }
}
