package com.animeartshop.service.payment;

import com.animeartshop.model.Design;
import com.animeartshop.model.ShopOrder;

import java.util.Optional;

/**
 * Fake checkout for one provider (paymongo or paypal): sends the buyer to the shop's own
 * /mock-checkout page. No real money.
 */
public class MockPaymentGateway implements PaymentGateway {
    private final String provider;
    private final String baseUrl;

    public MockPaymentGateway(String provider, String baseUrl) {
        this.provider = provider;
        this.baseUrl = baseUrl;
    }

    @Override public boolean isMock() { return true; }
    @Override public String providerName() { return provider; }

    @Override
    public Checkout createCheckout(ShopOrder order, Design design) {
        return new Checkout(null, baseUrl + "/mock-checkout/" + order.getRef());
    }

    @Override public PaymentInfo getPayment(String checkoutId) { return PaymentInfo.unpaid(); }

    @Override public Optional<PaidEvent> parseWebhook(String rawBody, String signatureHeader) { return Optional.empty(); }
}
