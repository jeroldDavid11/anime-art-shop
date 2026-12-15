package com.animeartshop.service.payment;

import com.animeartshop.exception.ApiException;

import java.util.Map;

/** All payment providers the shop can use, by name ("paymongo", "paypal"). */
public class PaymentGateways {
    public static final String PAYMONGO = "paymongo";
    public static final String PAYPAL = "paypal";

    private final PaymentGateway paymongo;
    private final PaymentGateway paypal; // null when PayPal isn't available

    public PaymentGateways(PaymentGateway paymongo, PaymentGateway paypal) {
        this.paymongo = paymongo;
        this.paypal = paypal;
    }

    public PaymentGateway paymongo() { return paymongo; }

    public boolean paypalAvailable() { return paypal != null; }

    public PaymentGateway get(String provider) {
        if (PAYPAL.equals(provider)) {
            if (paypal == null) throw ApiException.badRequest("PayPal is not available right now.");
            return paypal;
        }
        return paymongo;
    }

    /** Like get(), but empty instead of an error when the provider is switched off (e.g. old PayPal orders). */
    public java.util.Optional<PaymentGateway> find(String provider) {
        return PAYPAL.equals(provider) ? java.util.Optional.ofNullable(paypal) : java.util.Optional.of(paymongo);
    }

    /** True when any available provider is a mock (shows the "Demo mode" bar). */
    public boolean anyMock() { return paymongo.isMock() || (paypal != null && paypal.isMock()); }

    public Map<String, Boolean> mockStatus() {
        return paypal == null ? Map.of(PAYMONGO, paymongo.isMock())
                              : Map.of(PAYMONGO, paymongo.isMock(), PAYPAL, paypal.isMock());
    }
}
