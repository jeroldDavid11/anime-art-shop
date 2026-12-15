package com.animeartshop.service.payment;

import com.animeartshop.config.AppProperties;
import com.animeartshop.model.Design;
import com.animeartshop.model.ShopOrder;
import com.animeartshop.model.Tier;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.MediaType;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientResponseException;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.*;

/** Real PayMongo Checkout (GCash, Maya, card). Docs: https://developers.paymongo.com */
public class PaymongoPaymentGateway implements PaymentGateway {
    private static final Logger log = LoggerFactory.getLogger(PaymongoPaymentGateway.class);

    private final AppProperties props;
    private final RestClient http;
    private final ObjectMapper json;

    public PaymongoPaymentGateway(AppProperties props, ObjectMapper json) {
        this.props = props;
        this.json = json;
        this.http = RestClient.builder()
            .baseUrl("https://api.paymongo.com/v1")
            .defaultHeaders(h -> h.setBasicAuth(props.paymongo().secretKey(), ""))
            .build();
    }

    @Override public boolean isMock() { return false; }
    @Override public String providerName() { return "paymongo"; }

    @Override
    public Checkout createCheckout(ShopOrder order, Design design) {
        String base = props.cleanBaseUrl();
        Map<String, Object> attributes = new LinkedHashMap<>();
        attributes.put("line_items", List.of(Map.of(
            "name", design.getTitle() + " – " + Tier.packLabel(order.isWithPsd()),
            "amount", order.getAmount() * 100, // centavos
            "currency", "PHP",
            "quantity", 1)));
        // International buyers can't use GCash/Maya (Philippine accounts), so they only get card.
        attributes.put("payment_method_types", order.isInternational() ? List.of("card") : props.paymongo().methodList());
        attributes.put("success_url", base + "/order/" + order.getRef());
        attributes.put("cancel_url", base + "/design/" + design.getSlug());
        attributes.put("reference_number", order.getRef());
        attributes.put("description", "Order " + order.getRef());
        attributes.put("send_email_receipt", true);
        attributes.put("metadata", Map.of("order_ref", order.getRef()));
        try {
            JsonNode res = http.post().uri("/checkout_sessions")
                .contentType(MediaType.APPLICATION_JSON)
                .body(Map.of("data", Map.of("attributes", attributes)))
                .retrieve().body(JsonNode.class);
            return new Checkout(res.at("/data/id").asText(), res.at("/data/attributes/checkout_url").asText());
        } catch (RestClientResponseException e) {
            log.error("PayMongo checkout failed: {} {}", e.getStatusCode(), e.getResponseBodyAsString());
            throw new IllegalStateException("Payment could not be started.");
        }
    }

    @Override
    public PaymentInfo getPayment(String checkoutId) {
        try {
            JsonNode res = http.get().uri("/checkout_sessions/{id}", checkoutId).retrieve().body(JsonNode.class);
            return paymentInfo(res.path("data"));
        } catch (RestClientResponseException e) {
            log.warn("PayMongo lookup failed for {}: {}", checkoutId, e.getStatusCode());
            return PaymentInfo.unpaid();
        }
    }

    @Override
    public Optional<PaidEvent> parseWebhook(String rawBody, String signatureHeader) {
        if (!validSignature(rawBody, signatureHeader)) return Optional.empty();
        try {
            JsonNode attrs = json.readTree(rawBody).path("data").path("attributes");
            if (!"checkout_session.payment.paid".equals(attrs.path("type").asText())) return Optional.empty();
            JsonNode session = attrs.path("data");
            PaymentInfo info = paymentInfo(session);
            String ref = session.at("/attributes/reference_number").asText(null);
            if (ref == null || ref.isBlank()) ref = session.at("/attributes/metadata/order_ref").asText(null);
            return Optional.of(new PaidEvent(ref, session.path("id").asText(null), info.method(), info.providerRef()));
        } catch (Exception e) {
            log.warn("Bad PayMongo webhook body", e);
            return Optional.empty();
        }
    }

    /** Reads paid status + method from a checkout_session object. */
    private PaymentInfo paymentInfo(JsonNode session) {
        JsonNode a = session.path("attributes");
        JsonNode paidPayment = null;
        for (JsonNode p : a.path("payments")) {
            if ("paid".equals(p.at("/attributes/status").asText())) { paidPayment = p; break; }
        }
        boolean intentDone = "succeeded".equals(a.at("/payment_intent/attributes/status").asText());
        String method = a.path("payment_method_used").asText(null);
        if ((method == null || method.isBlank()) && paidPayment != null) method = paidPayment.at("/attributes/source/type").asText(null);
        String ref = paidPayment != null ? paidPayment.path("id").asText(null) : session.path("id").asText(null);
        return new PaymentInfo(paidPayment != null || intentDone, method, ref);
    }

    /** Header looks like: t=1496734173,te=<test signature>,li=<live signature>. HMAC-SHA256 of "t.rawBody". */
    private boolean validSignature(String rawBody, String header) {
        String secret = props.paymongo().webhookSecret();
        if (secret == null || secret.isBlank() || header == null || rawBody == null) return false;
        Map<String, String> parts = new HashMap<>();
        for (String part : header.split(",")) {
            int i = part.indexOf('=');
            if (i > 0) parts.put(part.substring(0, i).trim(), part.substring(i + 1).trim());
        }
        String t = parts.get("t");
        if (t == null) return false;
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(secret.getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
            byte[] expected = HexFormat.of().formatHex(mac.doFinal((t + "." + rawBody).getBytes(StandardCharsets.UTF_8)))
                                       .getBytes(StandardCharsets.UTF_8);
            for (String key : List.of("te", "li")) {
                String sig = parts.get(key);
                if (sig != null && MessageDigest.isEqual(expected, sig.getBytes(StandardCharsets.UTF_8))) return true;
            }
            return false;
        } catch (Exception e) {
            return false;
        }
    }
}
