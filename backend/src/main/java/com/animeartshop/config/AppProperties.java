package com.animeartshop.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.nio.file.Path;
import java.time.ZoneId;
import java.util.Arrays;
import java.util.List;

/** Shop settings from application.yml (prefix "app"). */
@ConfigurationProperties(prefix = "app")
public record AppProperties(
        String shopName,
        String artistName,
        String baseUrl,
        String adminPassword,
        boolean resetAdminPassword, // true = forget the password set in Admin > Settings, use ADMIN_PASSWORD again
        String contactEmail,        // shown on policy pages and emails (e.g. hello@yourshop.com)
        int linkDays,
        String timezone,
        String storageDir,
        String mailFrom,
        boolean sampleData,      // true = add sample designs + orders automatically on startup
        String defaultCountry,   // used when the visitor's country is unknown (e.g. PH)
        String countryHeader,    // request header with the visitor's country (Cloudflare: CF-IPCountry)
        Paymongo paymongo,
        Paypal paypal
) {
    public record Paymongo(String secretKey, String webhookSecret, String methods) {
        public boolean enabled() { return secretKey != null && !secretKey.isBlank(); }
        public List<String> methodList() {
            return Arrays.stream(methods.split(",")).map(String::trim).filter(s -> !s.isEmpty()).toList();
        }
    }

    public record Paypal(String clientId, String clientSecret, String mode) {
        public boolean enabled() {
            return clientId != null && !clientId.isBlank() && clientSecret != null && !clientSecret.isBlank();
        }
        public String apiBase() {
            return "live".equalsIgnoreCase(mode) ? "https://api-m.paypal.com" : "https://api-m.sandbox.paypal.com";
        }
    }

    public String cleanBaseUrl() { return baseUrl.endsWith("/") ? baseUrl.substring(0, baseUrl.length() - 1) : baseUrl; }
    public ZoneId zone() { return ZoneId.of(timezone); }
    public Path privateDir() { return Path.of(storageDir, "private").toAbsolutePath(); }
    public Path previewDir() { return Path.of(storageDir, "previews").toAbsolutePath(); }
    public Path tmpDir() { return Path.of(storageDir, "tmp").toAbsolutePath(); }
}
