package com.animeartshop.dto;

import java.time.Instant;
import java.util.List;

/** Data shapes for the admin API. Mirrored in frontend/src/types/api.ts. */
public final class AdminDtos {
    private AdminDtos() {}

    public record LoginRequest(String password) {}

    /** passwordSource: "env" (ADMIN_PASSWORD from .env) or "database" (changed in Settings). */
    public record AccountInfo(String passwordSource, Instant passwordChangedAt, int minPasswordLength) {}

    public record PasswordChangeRequest(String currentPassword, String newPassword) {}

    public record AuthStatus(boolean authenticated) {}

    public record Message(String message) {}

    /** packOnly = sold without PSD, withPsd = sold with the PSD add-on. */
    public record TopSeller(Long id, String title, String slug, String previewUrl, boolean active,
                            long sales, long packOnly, long withPsd, long revenue) {}

    public record Stats(long uploads, long live, long hidden, long files, long uploads30,
                        long sales, long revenue, long revenue30, long pending, long activeLinks,
                        List<TopSeller> topSellers) {}

    public record AdminDesign(Long id, String slug, String title, String description, int price,
                              Integer pricePsd, String previewUrl, boolean active, Instant createdAt,
                              long fileCount, long sales, String characterName, String characterRole,
                              String characterPersonality, String characterStory) {}

    public record AdminFile(Long id, String label, String tier, String originalName, long size) {}

    public record AdminDesignDetail(AdminDesign design, List<AdminFile> files) {}

    public record DeleteResult(boolean deleted, String message) {}

    public record AdminOrder(Long id, String ref, String title, boolean withPsd, int amount, String email,
                             String status, String method, Instant createdAt, Instant paidAt,
                             Instant tokenExpires, boolean expired, Long daysLeft, int downloads,
                             String downloadUrl, String emailStatus, String provider, boolean international,
                             String country) {}

    public record PaymentRow(Long id, Instant createdAt, String ref, String title, boolean withPsd, String email,
                             String method, int amount, String provider, String providerRef) {}

    public record MethodTotal(String method, long count, long amount) {}

    public record PaymentsReport(long total, List<MethodTotal> byMethod, List<PaymentRow> items) {}

    public record EmailRow(Long id, Long orderId, String ref, String toEmail, String subject, String kind,
                           String status, String error, Instant createdAt) {}
}
