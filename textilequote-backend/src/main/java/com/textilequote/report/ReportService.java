package com.textilequote.report;

import com.textilequote.common.api.PageResponse;
import com.textilequote.common.exception.BusinessException;
import com.textilequote.common.security.CurrentUser;
import com.textilequote.common.security.PermissionCodes;
import com.textilequote.common.security.SecurityUtils;
import com.textilequote.quotation.QuotationStatus;
import com.textilequote.report.ReportDtos.Amount;
import com.textilequote.report.ReportDtos.CustomerRow;
import com.textilequote.report.ReportDtos.Dashboard;
import com.textilequote.report.ReportDtos.Filter;
import com.textilequote.report.ReportDtos.Kpis;
import com.textilequote.report.ReportDtos.MachineRow;
import com.textilequote.report.ReportDtos.QuotationLine;
import com.textilequote.report.ReportDtos.RegisterRow;
import com.textilequote.report.ReportDtos.SalesRow;
import com.textilequote.report.ReportDtos.StatusCount;
import com.textilequote.report.ReportDtos.TaxRow;
import com.textilequote.report.ReportDtos.TopCustomer;
import com.textilequote.report.ReportDtos.TopMachine;
import com.textilequote.report.ReportDtos.TrendPoint;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.sql.Date;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Clock;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Read-only aggregates over quotations. All queries are scoped to the caller's company; users without
 * VIEW_ALL_QUOTATIONS only ever see their own quotations. Amounts are never summed across currencies.
 */
@Service
@Transactional(readOnly = true)
public class ReportService {

    public static final String PRIMARY_CURRENCY = "INR";
    static final Set<QuotationStatus> QUOTED = QuotationStatus.ISSUED_STATES;
    private static final int MAX_RANGE_DAYS = 3 * 366;
    private static final int MAX_EXPORT_ROWS = 50_000;

    private final NamedParameterJdbcTemplate jdbc;
    private final Clock clock;

    public ReportService(NamedParameterJdbcTemplate jdbc, Clock clock) {
        this.jdbc = jdbc;
        this.clock = clock;
    }

    /** Resolves defaults (last 30 days) and enforces own-only scope for users without VIEW_ALL. */
    public Filter scope(LocalDate from, LocalDate to, Long createdBy, Long customerId, Set<QuotationStatus> statuses) {
        CurrentUser user = SecurityUtils.current();
        LocalDate today = LocalDate.now(clock);
        LocalDate t = to == null ? today : to;
        LocalDate f = from == null ? t.minusDays(29) : from;
        if (f.isAfter(t)) {
            throw BusinessException.field("from", "The start date must be on or before the end date");
        }
        if (f.plusDays(MAX_RANGE_DAYS).isBefore(t)) {
            throw BusinessException.field("from", "Choose a period of at most three years");
        }
        Long creator = user.has(PermissionCodes.VIEW_ALL_QUOTATIONS) ? createdBy : user.userId();
        return new Filter(f, t, creator, customerId,
                statuses == null || statuses.isEmpty() ? EnumSet.allOf(QuotationStatus.class) : EnumSet.copyOf(statuses));
    }

    private MapSqlParameterSource params(Filter f) {
        return new MapSqlParameterSource()
                .addValue("companyId", SecurityUtils.companyId())
                .addValue("from", Date.valueOf(f.from()))
                .addValue("to", Date.valueOf(f.to()))
                .addValue("createdBy", f.createdBy())
                .addValue("customerId", f.customerId())
                .addValue("statuses", f.statuses().stream().map(Enum::name).toList())
                .addValue("quoted", QUOTED.stream().map(Enum::name).toList());
    }

    private static final String WHERE = """
             q.company_id = :companyId
              and q.quotation_date between :from and :to
              and (:createdBy is null or q.created_by = :createdBy)
              and (:customerId is null or q.customer_id = :customerId)
              and q.status in (:statuses)
            """;

    private static final String CURRENT_VERSION =
            " join quotation_versions v on v.quotation_id = q.id and v.version_no = q.current_version_no ";

    // ---- dashboard -----------------------------------------------------------------------------

    public Dashboard dashboard(Filter f) {
        CurrentUser user = SecurityUtils.current();
        MapSqlParameterSource p = params(f);
        LocalDate today = LocalDate.now(clock);

        List<StatusCount> byStatus = jdbc.query("select q.status, count(*) c from quotations q where " + WHERE
                + " group by q.status", p, (rs, i) -> new StatusCount(QuotationStatus.valueOf(rs.getString(1)), rs.getLong(2)));
        Map<QuotationStatus, Long> counts = new LinkedHashMap<>();
        byStatus.forEach(s -> counts.put(s.status(), s.count()));
        long created = counts.values().stream().mapToLong(Long::longValue).sum();
        long quoted = QUOTED.stream().mapToLong(s -> counts.getOrDefault(s, 0L)).sum();
        long accepted = counts.getOrDefault(QuotationStatus.ACCEPTED, 0L);
        long rejected = counts.getOrDefault(QuotationStatus.REJECTED, 0L);
        long expired = counts.getOrDefault(QuotationStatus.EXPIRED, 0L);

        List<Amount> quotedValue = amounts("q.status in (:quoted)", p);
        List<Amount> acceptedValue = amounts("q.status = 'ACCEPTED'", p);
        // open pipeline is the current state, independent of the period
        MapSqlParameterSource open = new MapSqlParameterSource().addValue("companyId", user.companyId())
                .addValue("createdBy", f.createdBy())
                .addValue("open", QuotationStatus.OPEN_WITH_CUSTOMER.stream().map(Enum::name).toList());
        List<Amount> pipeline = jdbc.query("""
                select q.currency, sum(q.grand_total) from quotations q
                where q.company_id = :companyId and q.status in (:open)
                  and (:createdBy is null or q.created_by = :createdBy)
                group by q.currency order by q.currency""", open, (rs, i) -> new Amount(rs.getString(1), rs.getBigDecimal(2)));

        long pendingApprovals = pendingApprovals(user);
        Kpis kpis = new Kpis(created, quoted, accepted, rejected, expired, winRate(accepted, accepted + rejected + expired),
                quotedValue, acceptedValue, pipeline, pendingApprovals);

        open.addValue("today", Date.valueOf(today)).addValue("soon", Date.valueOf(today.plusDays(7)));
        List<QuotationLine> expiring = jdbc.query(LINE_SELECT + """
                where q.company_id = :companyId and q.status in (:open)
                  and (:createdBy is null or q.created_by = :createdBy)
                  and q.valid_until between :today and :soon
                order by q.valid_until, q.id limit 10""", open, ReportService::line);
        List<QuotationLine> recent = jdbc.query(LINE_SELECT + """
                where q.company_id = :companyId and (:createdBy is null or q.created_by = :createdBy)
                order by q.updated_at desc, q.id desc limit 8""", open, ReportService::line);

        List<TopCustomer> topCustomers = jdbc.query("""
                select q.customer_id, max(q.customer_name), count(*), sum(q.grand_total) from quotations q
                where""" + WHERE + """
                  and q.status in (:quoted) and q.currency = :primary
                group by q.customer_id order by sum(q.grand_total) desc limit 5""",
                p.addValue("primary", PRIMARY_CURRENCY),
                (rs, i) -> new TopCustomer(rs.getLong(1), rs.getString(2), rs.getLong(3), rs.getBigDecimal(4)));
        List<TopMachine> topMachines = jdbc.query("""
                select i.machine_id, max(i.name), sum(i.quantity), count(distinct q.id) from quotations q
                """ + CURRENT_VERSION + """
                join quotation_items i on i.version_id = v.id
                where""" + WHERE + """
                  and q.status in (:quoted) and i.item_type = 'MACHINE' and i.machine_id is not null
                group by i.machine_id order by sum(i.quantity) desc, count(distinct q.id) desc limit 5""", p,
                (rs, i) -> new TopMachine(rs.getLong(1), rs.getString(2), rs.getBigDecimal(3).stripTrailingZeros(), rs.getLong(4)));

        return new Dashboard(f.from(), f.to(), PRIMARY_CURRENCY, f.createdBy() == null, kpis, byStatus,
                trend(f.createdBy(), today), expiring, recent, topCustomers, topMachines);
    }

    private long pendingApprovals(CurrentUser user) {
        MapSqlParameterSource p = new MapSqlParameterSource().addValue("companyId", user.companyId())
                .addValue("userId", user.userId());
        if (user.has(PermissionCodes.APPROVE_QUOTATIONS)) {
            // requests this user may decide: not their own, unassigned or assigned to them
            Long n = jdbc.queryForObject("""
                    select count(*) from quotation_approvals a join quotations q on q.id = a.quotation_id
                    where a.company_id = :companyId and a.status = 'PENDING' and q.created_by <> :userId
                      and (a.approver_id is null or a.approver_id = :userId)""", p, Long.class);
            return n == null ? 0 : n;
        }
        Long n = jdbc.queryForObject("""
                select count(*) from quotations q where q.company_id = :companyId and q.status = 'PENDING_APPROVAL'
                  and q.created_by = :userId""", p, Long.class);
        return n == null ? 0 : n;
    }

    private List<Amount> amounts(String condition, MapSqlParameterSource p) {
        return jdbc.query("select q.currency, sum(q.grand_total) from quotations q where " + WHERE + " and " + condition
                + " group by q.currency order by q.currency", p, (rs, i) -> new Amount(rs.getString(1), rs.getBigDecimal(2)));
    }

    /** Last 12 calendar months by quotation date; values in the primary currency. */
    private List<TrendPoint> trend(Long createdBy, LocalDate today) {
        YearMonth last = YearMonth.from(today);
        YearMonth first = last.minusMonths(11);
        MapSqlParameterSource p = new MapSqlParameterSource().addValue("companyId", SecurityUtils.companyId())
                .addValue("createdBy", createdBy).addValue("from", Date.valueOf(first.atDay(1)))
                .addValue("to", Date.valueOf(last.atEndOfMonth())).addValue("primary", PRIMARY_CURRENCY)
                .addValue("quoted", QUOTED.stream().map(Enum::name).toList());
        Map<String, TrendPoint> points = new LinkedHashMap<>();
        for (YearMonth m = first; !m.isAfter(last); m = m.plusMonths(1)) {
            points.put(m.toString(), new TrendPoint(m.toString(), 0, 0, BigDecimal.ZERO, BigDecimal.ZERO));
        }
        jdbc.query("""
                select date_format(q.quotation_date, '%Y-%m') m, count(*),
                       sum(case when q.status = 'ACCEPTED' then 1 else 0 end),
                       sum(case when q.status in (:quoted) and q.currency = :primary then q.grand_total else 0 end),
                       sum(case when q.status = 'ACCEPTED' and q.currency = :primary then q.grand_total else 0 end)
                from quotations q
                where q.company_id = :companyId and q.quotation_date between :from and :to
                  and (:createdBy is null or q.created_by = :createdBy) and q.status <> 'CANCELLED'
                group by m""", p, rs -> {
            points.put(rs.getString(1), new TrendPoint(rs.getString(1), rs.getLong(2), rs.getLong(3),
                    rs.getBigDecimal(4), rs.getBigDecimal(5)));
        });
        return new ArrayList<>(points.values());
    }

    private static final String LINE_SELECT = """
            select q.id, q.quotation_number, q.quotation_date, q.valid_until, q.customer_name, q.status, q.currency,
                   q.grand_total, u.full_name from quotations q left join users u on u.id = q.created_by
            """;

    private static QuotationLine line(ResultSet rs, int i) throws SQLException {
        return new QuotationLine(rs.getLong(1), rs.getString(2), date(rs, 3), date(rs, 4), rs.getString(5),
                QuotationStatus.valueOf(rs.getString(6)), rs.getString(7), rs.getBigDecimal(8), rs.getString(9));
    }

    private static LocalDate date(ResultSet rs, int col) throws SQLException {
        Date d = rs.getDate(col);
        return d == null ? null : d.toLocalDate();
    }

    static BigDecimal winRate(long won, long decided) {
        return decided == 0 ? null : BigDecimal.valueOf(won * 100L).divide(BigDecimal.valueOf(decided), 1, RoundingMode.HALF_UP);
    }

    // ---- reports -------------------------------------------------------------------------------

    private static final String REGISTER_SELECT = """
            select q.id, q.quotation_number, q.current_version_no, q.quotation_date, q.valid_until, q.customer_name,
                   u.full_name, q.status, q.currency, v.taxable_amount, v.total_tax, v.grand_total
            from quotations q""" + CURRENT_VERSION + " left join users u on u.id = q.created_by where" + WHERE;

    private static RegisterRow registerRow(ResultSet rs, int i) throws SQLException {
        return new RegisterRow(rs.getLong(1), rs.getString(2), rs.getInt(3), date(rs, 4), date(rs, 5), rs.getString(6),
                rs.getString(7), QuotationStatus.valueOf(rs.getString(8)), rs.getString(9), rs.getBigDecimal(10),
                rs.getBigDecimal(11), rs.getBigDecimal(12));
    }

    public PageResponse<RegisterRow> register(Filter f, int page, int size) {
        int s = Math.min(Math.max(size, 1), 200);
        int pg = Math.max(page, 0);
        MapSqlParameterSource p = params(f).addValue("limit", s).addValue("offset", (long) pg * s);
        Long total = jdbc.queryForObject("select count(*) from quotations q where " + WHERE, p, Long.class);
        List<RegisterRow> rows = jdbc.query(REGISTER_SELECT + " order by q.quotation_date desc, q.id desc limit :limit offset :offset",
                p, ReportService::registerRow);
        long t = total == null ? 0 : total;
        return new PageResponse<>(rows, pg, s, t, (int) ((t + s - 1) / s));
    }

    public List<RegisterRow> registerAll(Filter f) {
        return jdbc.query(REGISTER_SELECT + " order by q.quotation_date, q.id limit " + MAX_EXPORT_ROWS, params(f),
                ReportService::registerRow);
    }

    public List<SalesRow> salesByUser(Filter f) {
        return jdbc.query("""
                select q.created_by, max(u.full_name), q.currency, count(*),
                       sum(case when q.status in (:quoted) then 1 else 0 end),
                       sum(case when q.status = 'ACCEPTED' then 1 else 0 end),
                       sum(case when q.status = 'REJECTED' then 1 else 0 end),
                       sum(case when q.status = 'EXPIRED' then 1 else 0 end),
                       sum(case when q.status in (:quoted) then q.grand_total else 0 end),
                       sum(case when q.status = 'ACCEPTED' then q.grand_total else 0 end)
                from quotations q left join users u on u.id = q.created_by
                where""" + WHERE + """
                group by q.created_by, q.currency
                order by sum(case when q.status in (:quoted) then q.grand_total else 0 end) desc""", params(f),
                (rs, i) -> new SalesRow(rs.getLong(1), rs.getString(2), rs.getString(3), rs.getLong(4), rs.getLong(5),
                        rs.getLong(6), rs.getLong(7), rs.getBigDecimal(9), rs.getBigDecimal(10),
                        winRate(rs.getLong(6), rs.getLong(6) + rs.getLong(7) + rs.getLong(8))));
    }

    public List<CustomerRow> customers(Filter f) {
        return jdbc.query("""
                select q.customer_id, max(q.customer_name), q.currency, count(*),
                       sum(case when q.status in (:quoted) then 1 else 0 end),
                       sum(case when q.status = 'ACCEPTED' then 1 else 0 end),
                       sum(case when q.status in (:quoted) then q.grand_total else 0 end),
                       sum(case when q.status = 'ACCEPTED' then q.grand_total else 0 end),
                       max(q.quotation_date)
                from quotations q where""" + WHERE + """
                group by q.customer_id, q.currency
                order by sum(case when q.status in (:quoted) then q.grand_total else 0 end) desc, max(q.customer_name)""",
                params(f), (rs, i) -> new CustomerRow(rs.getLong(1), rs.getString(2), rs.getString(3), rs.getLong(4),
                        rs.getLong(5), rs.getLong(6), rs.getBigDecimal(7), rs.getBigDecimal(8), date(rs, 9)));
    }

    /** Machines on quoted (issued) quotations, from each quotation's current version. */
    public List<MachineRow> machines(Filter f) {
        return jdbc.query("""
                select i.machine_id, max(i.name), max(i.category_name), q.currency, count(distinct q.id), sum(i.quantity),
                       sum(case when q.status = 'ACCEPTED' then i.quantity else 0 end), sum(i.taxable_amount)
                from quotations q""" + CURRENT_VERSION + """
                join quotation_items i on i.version_id = v.id
                where""" + WHERE + """
                  and q.status in (:quoted) and i.item_type = 'MACHINE'
                group by i.machine_id, q.currency order by sum(i.quantity) desc, max(i.name)""", params(f),
                (rs, i) -> new MachineRow(rs.getObject(1) == null ? null : rs.getLong(1), rs.getString(2), rs.getString(3),
                        rs.getString(4), rs.getLong(5), rs.getBigDecimal(6).stripTrailingZeros(),
                        rs.getBigDecimal(7).stripTrailingZeros(), rs.getBigDecimal(8)));
    }

    /** GST by HSN and rate on quoted quotations (current versions). */
    public List<TaxRow> tax(Filter f) {
        return jdbc.query("""
                select coalesce(i.hsn_code, ''), i.gst_rate, q.currency, count(distinct q.id), sum(i.taxable_amount),
                       sum(i.cgst_amount), sum(i.sgst_amount), sum(i.igst_amount),
                       sum(i.cgst_amount + i.sgst_amount + i.igst_amount)
                from quotations q""" + CURRENT_VERSION + """
                join quotation_items i on i.version_id = v.id
                where""" + WHERE + """
                  and q.status in (:quoted)
                group by coalesce(i.hsn_code, ''), i.gst_rate, q.currency
                order by q.currency, coalesce(i.hsn_code, ''), i.gst_rate""", params(f),
                (rs, i) -> new TaxRow(rs.getString(1), rs.getBigDecimal(2).stripTrailingZeros(), rs.getString(3),
                        rs.getLong(4), rs.getBigDecimal(5), rs.getBigDecimal(6), rs.getBigDecimal(7), rs.getBigDecimal(8),
                        rs.getBigDecimal(9)));
    }
}
