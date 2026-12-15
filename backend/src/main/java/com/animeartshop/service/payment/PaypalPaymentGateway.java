package com.animeartshop.service.payment;

import com.animeartshop.config.AppProperties;
import com.animeartshop.model.Design;
import com.animeartshop.model.ShopOrder;
import com.animeartshop.model.Tier;
import com.fasterxml.jackson.databind.JsonNode;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.MediaType;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientResponseException;

import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Real PayPal checkout (Orders API v2), mainly for international buyers.
 * Flow: create order -> buyer approves on PayPal -> PayPal sends them back to /order/{ref}
 * -> the shop "captures" the payment (this is when money actually moves) -> download unlocks.
 * Docs: https://developer.paypal.com/docs/api/orders/v2/
 */
public class PaypalPaymentGateway implements PaymentGateway {
    private static final Logger log = LoggerFactory.getLogger(PaypalPaymentGateway.class);

    private final AppProperties props;
    private final RestClient http;
    private String accessToken;
    private Instant tokenExpires = Instant.EPOCH;

    public PaypalPaymentGateway(AppProperties props) {
        this.props = props;
        this.http = RestClient.builder().baseUrl(props.paypal().apiBase()).build();
    }

    @Override public boolean isMock() { return false; }
    @Override public String providerName() { return "paypal"; }

    @Override
    public Checkout createCheckout(ShopOrder order, Design design) {
        String base = props.cleanBaseUrl();
        Map<String, Object> experience = new LinkedHashMap<>();
        experience.put("brand_name", trim(props.shopName(), 127));
        experience.put("user_action", "PAY_NOW");          // amount is final: show "Pay Now"
        experience.put("shipping_preference", "NO_SHIPPING"); // digital download, no address needed
        experience.put("return_url", base + "/order/" + order.getRef());
        experience.put("cancel_url", base + "/design/" + design.getSlug());

        Map<String, Object> body = Map.of(
            "intent", "CAPTURE",
            "purchase_units", List.of(Map.of(
                "reference_id", order.getRef(),
                "custom_id", order.getRef(),
                "description", trim(design.getTitle() + " – " + Tier.packLabel(order.isWithPsd()), 127),
                "amount", Map.of("currency_code", "PHP", "value", order.getAmount() + ".00"))),
            "payment_source", Map.of("paypal", Map.of("experience_context", experience)));
        try {
            JsonNode res = http.post().uri("/v2/checkout/orders")
                .headers(h -> {
                    h.setBearerAuth(token());
                    h.set("PayPal-Request-Id", "create-" + order.getRef()); // safe to retry, no duplicate orders
                })
                .contentType(MediaType.APPLICATION_JSON)
                .body(body)
                .retrieve().body(JsonNode.class);
            String url = link(res, "payer-action");
            if (url == null) url = link(res, "approve");
            if (url == null) throw new IllegalStateException("No PayPal approval link");
            return new Checkout(res.path("id").asText(), url);
        } catch (RestClientResponseException e) {
            log.error("PayPal create order failed: {} {}", e.getStatusCode(), e.getResponseBodyAsString());
            throw new IllegalStateException("Payment could not be started.");
        }
    }

    /**
     * Called when the buyer comes back from PayPal. Captures the approved order (moves the money).
     * If it was already captured, just reads the order to confirm it is completed.
     */
    @Override
    public PaymentInfo getPayment(String paypalOrderId) {
        try {
            JsonNode res = http.post().uri("/v2/checkout/orders/{id}/capture", paypalOrderId)
                .headers(h -> h.setBearerAuth(token()))
                .contentType(MediaType.APPLICATION_JSON)
                .body("{}")
                .retrieve().body(JsonNode.class);
            return completed(res);
        } catch (RestClientResponseException e) {
            // Not approved yet (buyer still on PayPal), or already captured: check the order's status instead.
            try {
                JsonNode order = http.get().uri("/v2/checkout/orders/{id}", paypalOrderId)
                    .headers(h -> h.setBearerAuth(token()))
                    .retrieve().body(JsonNode.class);
                return completed(order);
            } catch (RestClientResponseException e2) {
                log.warn("PayPal lookup failed for {}: {}", paypalOrderId, e2.getStatusCode());
                return PaymentInfo.unpaid();
            }
        }
    }

    /** This shop confirms PayPal payments by capturing on return, so it doesn't need PayPal webhooks. */
    @Override
    public Optional<PaidEvent> parseWebhook(String rawBody, String signatureHeader) { return Optional.empty(); }

    private PaymentInfo completed(JsonNode order) {
        if (!"COMPLETED".equals(order.path("status").asText())) return PaymentInfo.unpaid();
        JsonNode capture = order.at("/purchase_units/0/payments/captures/0");
        if (!capture.isMissingNode() && !"COMPLETED".equals(capture.path("status").asText())) {
            return PaymentInfo.unpaid(); // e.g. PENDING review by PayPal
        }
        String ref = capture.isMissingNode() ? order.path("id").asText(null) : capture.path("id").asText(null);
        return new PaymentInfo(true, "paypal", ref);
    }

    /** PayPal API access token (cached until shortly before it expires). */
    private synchronized String token() {
        if (accessToken != null && Instant.now().isBefore(tokenExpires)) return accessToken;
        var form = new LinkedMultiValueMap<String, String>();
        form.add("grant_type", "client_credentials");
        JsonNode res = http.post().uri("/v1/oauth2/token")
            .headers(h -> h.setBasicAuth(props.paypal().clientId(), props.paypal().clientSecret()))
            .contentType(MediaType.APPLICATION_FORM_URLENCODED)
            .body(form)
            .retrieve().body(JsonNode.class);
        accessToken = res.path("access_token").asText();
        tokenExpires = Instant.now().plusSeconds(Math.max(60, res.path("expires_in").asLong(3600) - 120));
        return accessToken;
    }

    private static String link(JsonNode res, String rel) {
        for (JsonNode l : res.path("links")) if (rel.equals(l.path("rel").asText())) return l.path("href").asText();
        return null;
    }

    private static String trim(String s, int max) { return s.length() > max ? s.substring(0, max) : s; }
}
