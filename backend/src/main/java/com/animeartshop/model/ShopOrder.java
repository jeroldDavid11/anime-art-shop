package com.animeartshop.model;

import jakarta.persistence.*;

import java.time.Instant;

/** A purchase. Called ShopOrder because "Order" clashes with SQL/JPA keywords. */
@Entity
@Table(name = "orders")
public class ShopOrder {
    public static final String PENDING = "pending";
    public static final String PAID = "paid";

    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @Column(nullable = false, unique = true) private String ref;
    @Column(name = "design_id", nullable = false) private Long designId;
    /** Always "personal" now (one license for everyone); kept for older orders. */
    @Column(nullable = false) private String tier = "personal";
    @Column(nullable = false) private int amount;
    @Column(nullable = false) private String email;
    @Column(nullable = false) private String status = PENDING;
    @Column(name = "checkout_id") private String checkoutId;
    @Column(name = "download_token", unique = true) private String downloadToken;
    @Column(name = "token_expires") private Instant tokenExpires;
    @Column(nullable = false) private int downloads = 0;
    @Column(name = "created_at", nullable = false, updatable = false) private Instant createdAt = Instant.now();
    @Column(name = "paid_at") private Instant paidAt;
    @Column(name = "with_psd", nullable = false) private boolean withPsd = false; // bought the editable PSD add-on
    @Column(nullable = false) private String provider = "paymongo";   // paymongo | paypal
    @Column(nullable = false) private boolean international = false;  // bought from outside the Philippines
    private String country;                                           // e.g. PH, US (if known)

    public boolean isPaid() { return PAID.equals(status); }
    public boolean isLinkExpired() { return tokenExpires == null || tokenExpires.isBefore(Instant.now()); }

    public Long getId() { return id; }
    public String getRef() { return ref; }
    public void setRef(String ref) { this.ref = ref; }
    public Long getDesignId() { return designId; }
    public void setDesignId(Long designId) { this.designId = designId; }
    public String getTier() { return tier; }
    public void setTier(String tier) { this.tier = tier; }
    public int getAmount() { return amount; }
    public void setAmount(int amount) { this.amount = amount; }
    public String getEmail() { return email; }
    public void setEmail(String email) { this.email = email; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
    public String getCheckoutId() { return checkoutId; }
    public void setCheckoutId(String checkoutId) { this.checkoutId = checkoutId; }
    public String getDownloadToken() { return downloadToken; }
    public void setDownloadToken(String downloadToken) { this.downloadToken = downloadToken; }
    public Instant getTokenExpires() { return tokenExpires; }
    public void setTokenExpires(Instant tokenExpires) { this.tokenExpires = tokenExpires; }
    public int getDownloads() { return downloads; }
    public void setDownloads(int downloads) { this.downloads = downloads; }
    public Instant getCreatedAt() { return createdAt; }
    public void setCreatedAt(Instant createdAt) { this.createdAt = createdAt; }
    public Instant getPaidAt() { return paidAt; }
    public void setPaidAt(Instant paidAt) { this.paidAt = paidAt; }
    public boolean isWithPsd() { return withPsd; }
    public void setWithPsd(boolean withPsd) { this.withPsd = withPsd; }
    public String getProvider() { return provider; }
    public void setProvider(String provider) { this.provider = provider; }
    public boolean isInternational() { return international; }
    public void setInternational(boolean international) { this.international = international; }
    public String getCountry() { return country; }
    public void setCountry(String country) { this.country = country; }
}
