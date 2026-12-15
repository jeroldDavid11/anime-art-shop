package com.animeartshop.controller;

import com.animeartshop.config.AppProperties;
import com.animeartshop.dto.ShopDtos.*;
import com.animeartshop.service.DesignService;
import com.animeartshop.service.OrderService;
import com.animeartshop.service.mail.MailService;
import com.animeartshop.service.payment.PaymentGateways;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/** Public shop API: designs, checkout, order status, find my order, PayMongo webhook. */
@RestController
@RequestMapping("/api")
public class ShopController {
    private final DesignService designs;
    private final OrderService orders;
    private final PaymentGateways gateways;
    private final MailService mail;
    private final AppProperties props;

    public ShopController(DesignService designs, OrderService orders, PaymentGateways gateways, MailService mail,
                          AppProperties props) {
        this.designs = designs; this.orders = orders; this.gateways = gateways; this.mail = mail; this.props = props;
    }

    @GetMapping("/config")
    public ShopConfig config(HttpServletRequest http) {
        return new ShopConfig(props.shopName(), props.artistName(), gateways.anyMock(), props.linkDays(),
                              props.timezone(), mail.isSmtpEnabled(), country(http), gateways.paypalAvailable(),
                              gateways.mockStatus(), props.contactEmail() == null ? "" : props.contactEmail());
    }

    /**
     * Visitor's country from the header your proxy adds (Cloudflare: CF-IPCountry).
     * Unknown (e.g. running on your own computer) = DEFAULT_COUNTRY. Buyers can always switch on the page.
     */
    private String country(HttpServletRequest http) {
        String c = http.getHeader(props.countryHeader());
        if (c == null || !c.matches("[A-Za-z]{2}") || "XX".equalsIgnoreCase(c) || "T1".equalsIgnoreCase(c)) {
            c = props.defaultCountry();
        }
        return c.toUpperCase(java.util.Locale.ROOT);
    }

    @GetMapping("/designs")
    public List<DesignSummary> designs() { return designs.listActive(); }

    @GetMapping("/designs/{slug}")
    public DesignDetail design(@PathVariable String slug) { return designs.getActive(slug); }

    @PostMapping("/checkout")
    public CheckoutResponse checkout(@Valid @RequestBody CheckoutRequest req, HttpServletRequest http) {
        return orders.checkout(req, country(http));
    }

    @GetMapping("/mock-checkout/{ref}")
    public MockCheckoutInfo mockCheckout(@PathVariable String ref) { return orders.mockCheckoutInfo(ref); }

    @PostMapping("/mock-checkout/{ref}/pay")
    public OrderStatus mockPay(@PathVariable String ref, @RequestBody(required = false) MockPayRequest req) {
        return orders.mockPay(ref, req == null ? null : req.method());
    }

    @GetMapping("/orders/{ref}")
    public OrderStatus orderStatus(@PathVariable String ref) { return orders.status(ref); }

    @PostMapping("/orders/lookup")
    public LookupResponse lookup(@Valid @RequestBody LookupRequest req, HttpServletRequest http) {
        return orders.lookup(req, http.getRemoteAddr());
    }

    /** PayMongo calls this after a payment. The raw body is needed to check the signature. */
    @PostMapping("/webhooks/paymongo")
    public ResponseEntity<Void> paymongoWebhook(@RequestBody String rawBody,
                                                @RequestHeader(value = "Paymongo-Signature", required = false) String signature) {
        orders.handleWebhook(rawBody, signature);
        return ResponseEntity.ok().build();
    }
}
