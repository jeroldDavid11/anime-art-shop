package com.animeartshop.service;

import com.animeartshop.config.AppProperties;
import com.animeartshop.dto.AdminDtos.*;
import com.animeartshop.exception.ApiException;
import com.animeartshop.model.EmailLog;
import com.animeartshop.repository.EmailLogRepository;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.sql.Timestamp;
import java.time.Instant;
import java.time.format.DateTimeFormatter;
import java.util.*;

/** Dashboard numbers, transactions report + CSV, and the email log. Plain SQL for the totals. */
@Service
public class ReportService {
    private static final Map<String, String> METHOD_LABELS = Map.of(
        "gcash", "GCash", "paymaya", "Maya", "maya", "Maya", "card", "Card",
        "grab_pay", "GrabPay", "qrph", "QR Ph", "shopee_pay", "ShopeePay", "paypal", "PayPal");

    private final JdbcTemplate jdbc;
    private final EmailLogRepository emails;
    private final AppProperties props;

    public ReportService(JdbcTemplate jdbc, EmailLogRepository emails, AppProperties props) {
        this.jdbc = jdbc; this.emails = emails; this.props = props;
    }

    public static String methodLabel(String m) { return m == null ? "Not recorded" : METHOD_LABELS.getOrDefault(m, m); }

    @Transactional(readOnly = true)
    public Stats stats() {
        Timestamp now = Timestamp.from(Instant.now());
        Map<String, Object> r = jdbc.queryForMap("""
            SELECT
              (SELECT COUNT(*) FROM designs) AS uploads,
              (SELECT COUNT(*) FROM designs WHERE active) AS live,
              (SELECT COUNT(*) FROM designs WHERE NOT active) AS hidden,
              (SELECT COUNT(*) FROM design_files) AS files,
              (SELECT COUNT(*) FROM designs WHERE created_at >= now() - interval '30 days') AS uploads30,
              (SELECT COUNT(*) FROM orders WHERE status = 'paid') AS sales,
              (SELECT COALESCE(SUM(amount), 0) FROM orders WHERE status = 'paid') AS revenue,
              (SELECT COALESCE(SUM(amount), 0) FROM orders WHERE status = 'paid' AND paid_at >= now() - interval '30 days') AS revenue30,
              (SELECT COUNT(*) FROM orders WHERE status = 'pending') AS pending,
              (SELECT COUNT(*) FROM orders WHERE status = 'paid' AND token_expires > ?) AS active_links
            """, now);
        List<TopSeller> top = jdbc.query("""
            SELECT d.id, d.title, d.slug, d.preview_file, d.active,
                   COUNT(o.id) AS sales,
                   SUM(CASE WHEN o.with_psd THEN 0 ELSE 1 END) AS pack_only,
                   SUM(CASE WHEN o.with_psd THEN 1 ELSE 0 END) AS with_psd,
                   SUM(o.amount) AS revenue
            FROM orders o JOIN designs d ON d.id = o.design_id
            WHERE o.status = 'paid'
            GROUP BY d.id ORDER BY sales DESC, revenue DESC LIMIT 5""", (rs, i) -> new TopSeller(
                rs.getLong("id"), rs.getString("title"), rs.getString("slug"), "/previews/" + rs.getString("preview_file"),
                rs.getBoolean("active"), rs.getLong("sales"), rs.getLong("pack_only"), rs.getLong("with_psd"),
                rs.getLong("revenue")));
        return new Stats(num(r, "uploads"), num(r, "live"), num(r, "hidden"), num(r, "files"), num(r, "uploads30"),
                         num(r, "sales"), num(r, "revenue"), num(r, "revenue30"), num(r, "pending"),
                         num(r, "active_links"), top);
    }

    @Transactional(readOnly = true)
    public PaymentsReport payments() {
        List<PaymentRow> items = jdbc.query("""
            SELECT p.id, p.created_at, o.ref, d.title, o.with_psd, o.email, p.method, p.amount, p.provider, p.provider_ref
            FROM payments p JOIN orders o ON o.id = p.order_id JOIN designs d ON d.id = o.design_id
            ORDER BY p.created_at DESC, p.id DESC""", (rs, i) -> new PaymentRow(
                rs.getLong("id"), rs.getTimestamp("created_at").toInstant(), rs.getString("ref"), rs.getString("title"),
                rs.getBoolean("with_psd"), rs.getString("email"), rs.getString("method"), rs.getInt("amount"),
                rs.getString("provider"), rs.getString("provider_ref")));
        Map<String, long[]> byMethod = new LinkedHashMap<>();
        long total = 0;
        for (PaymentRow p : items) {
            long[] t = byMethod.computeIfAbsent(methodLabel(p.method()), k -> new long[2]);
            t[0]++; t[1] += p.amount(); total += p.amount();
        }
        List<MethodTotal> totals = byMethod.entrySet().stream()
            .map(e -> new MethodTotal(e.getKey(), e.getValue()[0], e.getValue()[1])).toList();
        return new PaymentsReport(total, totals, items);
    }

    /** CSV for Excel. Values starting with = + - @ get a ' so spreadsheets don't run them as formulas. */
    public String paymentsCsv() {
        DateTimeFormatter fmt = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm").withZone(props.zone());
        StringBuilder sb = new StringBuilder("﻿");
        sb.append(row("Date", "Order", "Design", "Bought", "Buyer email", "Method", "Amount (PHP)", "Provider", "Provider reference"));
        for (PaymentRow p : payments().items()) {
            sb.append(row(fmt.format(p.createdAt()), p.ref(), p.title(), p.withPsd() ? "Pack + PSD" : "Pack", p.email(), methodLabel(p.method()),
                          String.valueOf(p.amount()), p.provider(), p.providerRef()));
        }
        return sb.toString();
    }

    @Transactional(readOnly = true)
    public List<EmailRow> emails() {
        Map<Long, String> refs = new HashMap<>();
        jdbc.query("SELECT id, ref FROM orders", rs -> { refs.put(rs.getLong(1), rs.getString(2)); });
        return emails.findTop300ByOrderByIdDesc().stream().map(e -> new EmailRow(
            e.getId(), e.getOrderId(), e.getOrderId() == null ? null : refs.get(e.getOrderId()), e.getToEmail(),
            e.getSubject(), e.getKind(), e.getStatus(), e.getError(), e.getCreatedAt())).toList();
    }

    @Transactional(readOnly = true)
    public String emailHtml(Long id) {
        EmailLog e = emails.findById(id).orElseThrow(() -> ApiException.notFound("Email not found."));
        return e.getHtml() == null ? "<p>No copy saved.</p>" : e.getHtml();
    }

    private static long num(Map<String, Object> r, String key) {
        Object v = r.get(key);
        return v == null ? 0 : ((Number) v).longValue();
    }

    private static String row(String... values) {
        StringJoiner j = new StringJoiner(",", "", "\r\n");
        for (String v : values) {
            String s = v == null ? "" : v;
            if (!s.isEmpty() && "=+-@".indexOf(s.charAt(0)) >= 0) s = "'" + s;
            j.add("\"" + s.replace("\"", "\"\"") + "\"");
        }
        return j.toString();
    }
}
