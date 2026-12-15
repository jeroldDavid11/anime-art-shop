package com.animeartshop.config;

import com.animeartshop.service.payment.*;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Picks the payment providers:
 *  - PayMongo: real when PAYMONGO_SECRET_KEY is set, otherwise mock.
 *  - PayPal:   real when PAYPAL_CLIENT_ID + PAYPAL_CLIENT_SECRET are set.
 *              Without them, a mock PayPal is offered ONLY while PayMongo is also in mock mode,
 *              so a live shop can never hand out free downloads through a fake PayPal.
 */
@Configuration
public class PaymentConfig {
    private static final Logger log = LoggerFactory.getLogger(PaymentConfig.class);

    @Bean
    public PaymentGateways paymentGateways(AppProperties props, ObjectMapper json) {
        PaymentGateway paymongo;
        if (props.paymongo().enabled()) {
            log.info("Payments: PayMongo checkout enabled.");
            paymongo = new PaymongoPaymentGateway(props, json);
        } else {
            log.info("Payments: PayMongo in MOCK mode (no real money). Set PAYMONGO_SECRET_KEY for real payments.");
            paymongo = new MockPaymentGateway(PaymentGateways.PAYMONGO, props.cleanBaseUrl());
        }

        PaymentGateway paypal = null;
        if (props.paypal().enabled()) {
            log.info("Payments: PayPal checkout enabled ({} mode).", props.paypal().mode());
            paypal = new PaypalPaymentGateway(props);
        } else if (paymongo.isMock()) {
            log.info("Payments: PayPal in MOCK mode. Set PAYPAL_CLIENT_ID and PAYPAL_CLIENT_SECRET for real PayPal.");
            paypal = new MockPaymentGateway(PaymentGateways.PAYPAL, props.cleanBaseUrl());
        } else {
            log.info("Payments: PayPal off (no PayPal keys).");
        }
        return new PaymentGateways(paymongo, paypal);
    }
}
