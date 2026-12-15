package com.animeartshop.service.payment;

import com.animeartshop.model.Design;
import com.animeartshop.model.ShopOrder;

import java.util.Optional;

/**
 * Everything the shop needs from a payment provider. Two versions:
 *  - MockPaymentGateway: fake checkout for testing (used while PAYMONGO_SECRET_KEY is empty)
 *  - PaymongoPaymentGateway: real GCash / Maya / card checkout
 * The rest of the code only talks to this interface, so switching needs no code changes.
 */
public interface PaymentGateway {

    record Checkout(String id, String redirectUrl) {}

    record PaymentInfo(boolean paid, String method, String providerRef) {
        public static PaymentInfo unpaid() { return new PaymentInfo(false, null, null); }
    }

    /** A verified "payment succeeded" notification from the provider. */
    record PaidEvent(String orderRef, String checkoutId, String method, String providerRef) {}

    boolean isMock();

    String providerName();

    Checkout createCheckout(ShopOrder order, Design design);

    /** Asks the provider directly whether a checkout was paid (backup for a missed webhook). */
    PaymentInfo getPayment(String checkoutId);

    /** Checks the webhook signature; returns the paid event, or empty if invalid / not a payment event. */
    Optional<PaidEvent> parseWebhook(String rawBody, String signatureHeader);
}
