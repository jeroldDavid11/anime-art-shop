package com.animeartshop.dto;

import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import java.time.Instant;
import java.util.List;

/** Data shapes for the public shop API. Mirrored in frontend/src/types/api.ts. */
public final class ShopDtos {
    private ShopDtos() {}

    /**
     * country: visitor's country code detected by the server (e.g. "PH", "US"), or the default.
     * paypalAvailable: show PayPal to international buyers. mockProviders: which providers are fake checkouts.
     */
    public record ShopConfig(String shopName, String artistName, boolean mockPayments, int linkDays,
                             String timezone, boolean mailEnabled, String country, boolean paypalAvailable,
                             java.util.Map<String, Boolean> mockProviders, String contactEmail) {}

    public record PackFileInfo(Long id, String label, String tier) {}

    /** price = character pack, pricePsd = editable PSD add-on (null = not offered). */
    public record DesignSummary(Long id, String slug, String title, int price, Integer pricePsd,
                                String previewUrl, String characterName) {}

    public record CharacterProfile(String name, String role, String personality, String story) {}

    public record DesignDetail(Long id, String slug, String title, String description, int price,
                               Integer pricePsd, String previewUrl, List<PackFileInfo> files,
                               CharacterProfile character) {}

    // ---- checkout ----
    public record CheckoutRequest(
            @NotBlank(message = "Please choose a design.") String slug,
            boolean withPsd,          // add the editable PSD add-on
            @NotBlank(message = "Please enter a valid email address.")
            @Email(message = "Please enter a valid email address.")
            @Size(max = 254, message = "That email is too long.") String email,
            @AssertTrue(message = "Please agree to the license terms.") boolean agree,
            String provider,          // "paymongo" (default) or "paypal"
            boolean international) {} // buyer is paying from outside the Philippines

    public record CheckoutResponse(String ref, String redirectUrl) {}

    public record MockCheckoutInfo(String ref, String title, boolean withPsd, int amount, String status,
                                   String provider, boolean international) {}

    public record MockPayRequest(String method) {}

    public record OrderStatus(String ref, String status, String title, String slug, String downloadToken) {}

    // ---- downloads ----
    public record DownloadFile(Long id, String label, String originalName, long size, String tier) {}

    public record DownloadInfo(String ref, String email, boolean withPsd, String title, int amount,
                               Instant expiresAt, boolean emailed, List<DownloadFile> files) {}

    // ---- find my order ----
    public record LookupRequest(
            @NotBlank(message = "Please enter the email you used when buying.")
            @Email(message = "Please enter the email you used when buying.") String email,
            String code) {}

    /** Either downloadToken, pendingRef, or sent=true (email-only lookup). */
    public record LookupResponse(String downloadToken, String pendingRef, boolean sent) {}
}
