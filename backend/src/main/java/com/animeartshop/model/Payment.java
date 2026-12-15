package com.animeartshop.model;

import jakarta.persistence.*;

import java.time.Instant;

/** A successful payment (the shop's transaction record). */
@Entity
@Table(name = "payments")
public class Payment {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @Column(name = "order_id", nullable = false, unique = true) private Long orderId;
    @Column(nullable = false) private String provider;
    private String method;
    @Column(nullable = false) private int amount;
    @Column(nullable = false) private String currency = "PHP";
    @Column(name = "provider_ref") private String providerRef;
    @Column(nullable = false) private String status = "paid";
    @Column(name = "created_at", nullable = false, updatable = false) private Instant createdAt = Instant.now();

    public Payment() {}
    public Payment(Long orderId, String provider, String method, int amount, String providerRef) {
        this.orderId = orderId; this.provider = provider; this.method = method;
        this.amount = amount; this.providerRef = providerRef;
    }

    public Long getId() { return id; }
    public Long getOrderId() { return orderId; }
    public String getProvider() { return provider; }
    public String getMethod() { return method; }
    public int getAmount() { return amount; }
    public String getCurrency() { return currency; }
    public String getProviderRef() { return providerRef; }
    public String getStatus() { return status; }
    public Instant getCreatedAt() { return createdAt; }
    public void setCreatedAt(Instant createdAt) { this.createdAt = createdAt; }
}
