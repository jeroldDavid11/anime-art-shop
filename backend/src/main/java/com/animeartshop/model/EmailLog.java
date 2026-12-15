package com.animeartshop.model;

import jakarta.persistence.*;

import java.time.Instant;

/** Every email the shop sends, or saves to the test outbox. */
@Entity
@Table(name = "emails")
public class EmailLog {
    public static final String SENT = "sent";
    public static final String OUTBOX = "outbox";
    public static final String FAILED = "failed";

    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @Column(name = "order_id") private Long orderId;
    @Column(name = "to_email", nullable = false) private String toEmail;
    @Column(nullable = false) private String subject;
    @Column(nullable = false) private String kind;
    @Column(nullable = false) private String status;
    @Column(columnDefinition = "text") private String error;
    @Column(columnDefinition = "text") private String html;
    @Column(name = "created_at", nullable = false, updatable = false) private Instant createdAt = Instant.now();

    public EmailLog() {}
    public EmailLog(Long orderId, String toEmail, String subject, String kind, String status, String error, String html) {
        this.orderId = orderId; this.toEmail = toEmail; this.subject = subject;
        this.kind = kind; this.status = status; this.error = error; this.html = html;
    }

    public Long getId() { return id; }
    public Long getOrderId() { return orderId; }
    public String getToEmail() { return toEmail; }
    public String getSubject() { return subject; }
    public String getKind() { return kind; }
    public String getStatus() { return status; }
    public String getError() { return error; }
    public String getHtml() { return html; }
    public Instant getCreatedAt() { return createdAt; }
}
