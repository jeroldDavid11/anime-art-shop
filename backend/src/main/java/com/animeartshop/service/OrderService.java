package com.animeartshop.service;

import com.animeartshop.config.AppProperties;
import com.animeartshop.config.RateLimiter;
import com.animeartshop.dto.AdminDtos.AdminOrder;
import com.animeartshop.dto.AdminDtos.Message;
import com.animeartshop.dto.ShopDtos.*;
import com.animeartshop.exception.ApiException;
import com.animeartshop.model.*;
import com.animeartshop.repository.*;
import com.animeartshop.service.mail.EmailTemplates;
import com.animeartshop.service.mail.MailService;
import com.animeartshop.service.payment.PaymentGateway;
import com.animeartshop.service.payment.PaymentGateways;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

import java.security.SecureRandom;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Locale;
import java.util.Set;

@Service
public class OrderService {
    private static final Logger log = LoggerFactory.getLogger(OrderService.class);
    private static final String CODE_CHARS = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789";
    private static final SecureRandom RANDOM = new SecureRandom();

    private final OrderRepository orders;
    private final DesignRepository designs;
    private final PaymentRepository payments;
    private final EmailLogRepository emailLogs;
    private final PaymentGateways gateways;
    private final MailService mail;
    private final DesignService designService;
    private final AppProperties props;
    private final TransactionTemplate tx;
    private final JdbcTemplate jdbc;
    private final RateLimiter findLimiter = new RateLimiter(8, Duration.ofMinutes(15));

    public OrderService(OrderRepository orders, DesignRepository designs, PaymentRepository payments,
                        EmailLogRepository emailLogs, PaymentGateways gateways, MailService mail,
                        DesignService designService, AppProperties props, PlatformTransactionManager txManager,
                        JdbcTemplate jdbc) {
        this.orders = orders; this.designs = designs; this.payments = payments; this.emailLogs = emailLogs;
        this.gateways = gateways; this.mail = mail; this.designService = designService; this.props = props;
        this.tx = new TransactionTemplate(txManager); this.jdbc = jdbc;
    }

    // ---------------- checkout ----------------

    public CheckoutResponse checkout(CheckoutRequest req, String country) {
        Design design = designs.findBySlugAndActiveTrue(req.slug()).orElseThrow(() -> ApiException.notFound("Design not found."));
        boolean withPsd = req.withPsd();
        if (withPsd && design.getPricePsd() == null)
            throw ApiException.badRequest("The editable PSD isn't available for this design.");

        ShopOrder order = new ShopOrder();
        order.setRef(newRef());
        order.setDesignId(design.getId());
        order.setTier(Tier.PERSONAL);
        order.setWithPsd(withPsd);
        order.setAmount(design.getPrice() + (withPsd ? design.getPricePsd() : 0));
        order.setEmail(req.email().trim().toLowerCase(Locale.ROOT));
        String provider = PaymentGateways.PAYPAL.equals(req.provider()) ? PaymentGateways.PAYPAL : PaymentGateways.PAYMONGO;
        PaymentGateway gateway = gateways.get(provider); // throws if PayPal isn't available
        order.setProvider(provider);
        order.setInternational(req.international());
        order.setCountry(country);
        orders.save(order);

        try {
            PaymentGateway.Checkout checkout = gateway.createCheckout(order, design);
            if (checkout.id() != null) {
                order.setCheckoutId(checkout.id());
                orders.save(order);
            }
            return new CheckoutResponse(order.getRef(), checkout.redirectUrl());
        } catch (IllegalStateException e) {
            throw new ApiException(HttpStatus.BAD_GATEWAY, "Payment could not be started. Please try again in a moment.");
        }
    }

    @Transactional(readOnly = true)
    public MockCheckoutInfo mockCheckoutInfo(String ref) {
        ShopOrder o = mockOrder(ref);
        Design d = designs.findById(o.getDesignId()).orElseThrow();
        return new MockCheckoutInfo(o.getRef(), d.getTitle(), o.isWithPsd(), o.getAmount(), o.getStatus(),
                                    o.getProvider(), o.isInternational());
    }

    public OrderStatus mockPay(String ref, String method) {
        ShopOrder o = mockOrder(ref);
        String m;
        if (PaymentGateways.PAYPAL.equals(o.getProvider())) m = "paypal";
        else if (o.isInternational()) m = "card"; // GCash/Maya are for Philippine buyers only
        else m = Set.of("gcash", "maya", "card").contains(method) ? method : "gcash";
        markPaid(o, "mock", m, "MOCK-" + randomCode(8));
        return status(ref);
    }

    /** Where the buyer lands after paying. Double-checks with PayMongo in case the webhook hasn't arrived yet. */
    public OrderStatus status(String ref) {
        ShopOrder o = orders.findByRef(ref).orElseThrow(() -> ApiException.notFound("Order not found."));
        PaymentGateway gateway = gateways.find(o.getProvider()).orElse(null);
        if (!o.isPaid() && gateway != null && !gateway.isMock() && o.getCheckoutId() != null) {
            // PayMongo: asks if the checkout was paid. PayPal: captures the approved payment.
            PaymentGateway.PaymentInfo info = gateway.getPayment(o.getCheckoutId());
            if (info.paid()) o = markPaid(o, gateway.providerName(), info.method(), info.providerRef());
        }
        Design d = designs.findById(o.getDesignId()).orElseThrow();
        return new OrderStatus(o.getRef(), o.getStatus(), d.getTitle(), d.getSlug(), o.isPaid() ? o.getDownloadToken() : null);
    }

    /** PayMongo webhook: signature is checked inside the gateway. */
    public void handleWebhook(String rawBody, String signature) {
        PaymentGateway gateway = gateways.paymongo();
        gateway.parseWebhook(rawBody, signature).ifPresentOrElse(event -> {
            var order = event.orderRef() != null ? orders.findByRef(event.orderRef())
                      : orders.findByCheckoutId(event.checkoutId() == null ? "" : event.checkoutId());
            order.ifPresent(o -> markPaid(o, gateway.providerName(), event.method(), event.providerRef()));
        }, () -> { throw ApiException.unauthorized("Bad signature."); });
    }

    /**
     * Marks paid + creates the download link + saves the payment, all in one database transaction.
     * Only the first caller (webhook or the buyer's return) wins, so the email goes out exactly once.
     */
    public ShopOrder markPaid(ShopOrder order, String provider, String method, String providerRef) {
        if (order.isPaid()) return order;
        Boolean changed = tx.execute(status -> {
            String token = StorageService.randomHex(24);
            Instant now = Instant.now();
            int updated = orders.markPaidIfPending(order.getId(), token, now.plus(Duration.ofDays(props.linkDays())), now);
            if (updated == 1 && !payments.existsByOrderId(order.getId())) {
                payments.save(new Payment(order.getId(), provider, method, order.getAmount(),
                                          providerRef != null ? providerRef : order.getCheckoutId()));
            }
            return updated == 1;
        });
        if (Boolean.TRUE.equals(changed)) {
            log.info("Order {} paid ({} / {})", order.getRef(), provider, method);
            mail.sendDownloadEmailAsync(order.getId()); // after commit, in the background
        }
        return orders.findById(order.getId()).orElseThrow();
    }

    // ---------------- find my order ----------------

    public LookupResponse lookup(LookupRequest req, String ip) {
        if (!findLimiter.tryAcquire(ip)) throw ApiException.tooMany("Too many tries. Please wait 15 minutes and try again.");
        String email = req.email().trim().toLowerCase(Locale.ROOT);
        String code = req.code() == null ? "" : req.code().trim().toUpperCase(Locale.ROOT).replaceAll("\\s+", "");

        if (!code.isEmpty()) {
            if (!code.startsWith("ORD-")) code = "ORD-" + code;
            ShopOrder o = orders.findByRefAndEmail(code, email).orElseThrow(() -> ApiException.notFound(
                "We couldn't find an order with that email and order code. Check both and try again."));
            if (!o.isPaid()) return new LookupResponse(null, o.getRef(), false);
            return new LookupResponse(refreshIfExpired(o).getDownloadToken(), null, false);
        }

        // Email only: send every paid order's link to that inbox. Same answer whether or not orders exist,
        // so nobody can use this page to check someone else's email.
        List<ShopOrder> paid = orders.findPaidByEmail(email).stream().limit(50).map(this::refreshIfExpired).toList();
        if (!paid.isEmpty()) {
            List<EmailTemplates.LinkLine> links = paid.stream().map(o -> new EmailTemplates.LinkLine(
                designs.findById(o.getDesignId()).map(Design::getTitle).orElse("Design"), o.getRef(),
                Tier.packLabel(o.isWithPsd()), mail.downloadUrl(o), mail.formatDate(o.getTokenExpires()))).toList();
            mail.send(email, EmailTemplates.lookup(props.shopName(), links, mail.findOrderUrl()), "lookup", paid.get(0).getId());
        }
        return new LookupResponse(null, null, true);
    }

    /** Gives a paid order a fresh download period if its link already expired. */
    @Transactional
    public ShopOrder refreshIfExpired(ShopOrder o) {
        if (!o.isPaid() || !o.isLinkExpired()) return o;
        o.setTokenExpires(Instant.now().plus(Duration.ofDays(props.linkDays())));
        return orders.save(o);
    }

    // ---------------- admin ----------------

    @Transactional(readOnly = true)
    public List<AdminOrder> adminList() {
        Instant now = Instant.now();
        return jdbc.query("""
            SELECT o.*, d.title, p.method,
                   (SELECT e.status FROM emails e WHERE e.order_id = o.id AND e.kind = 'download' ORDER BY e.id DESC LIMIT 1) AS email_status
            FROM orders o JOIN designs d ON d.id = o.design_id
            LEFT JOIN payments p ON p.order_id = o.id
            ORDER BY o.id DESC LIMIT 500""", (rs, i) -> {
            boolean paid = ShopOrder.PAID.equals(rs.getString("status"));
            var exp = rs.getTimestamp("token_expires");
            Instant expires = exp == null ? null : exp.toInstant();
            boolean expired = paid && (expires == null || expires.isBefore(now));
            Long daysLeft = paid && expires != null && !expired
                ? (long) Math.ceil(Duration.between(now, expires).toMillis() / 86_400_000.0) : null;
            var paidAt = rs.getTimestamp("paid_at");
            return new AdminOrder(rs.getLong("id"), rs.getString("ref"), rs.getString("title"), rs.getBoolean("with_psd"),
                rs.getInt("amount"), rs.getString("email"), rs.getString("status"), rs.getString("method"),
                rs.getTimestamp("created_at").toInstant(), paidAt == null ? null : paidAt.toInstant(), expires, expired,
                daysLeft, rs.getInt("downloads"),
                paid ? props.cleanBaseUrl() + "/download/" + rs.getString("download_token") : null,
                rs.getString("email_status"), rs.getString("provider"), rs.getBoolean("international"),
                rs.getString("country"));
        });
    }

    @Transactional
    public Message extend(Long id) {
        ShopOrder o = orders.findById(id).filter(ShopOrder::isPaid)
            .orElseThrow(() -> ApiException.notFound("Paid order not found."));
        o.setTokenExpires(Instant.now().plus(Duration.ofDays(props.linkDays())));
        orders.save(o);
        return new Message(o.getRef() + ": link now works until " + mail.formatDate(o.getTokenExpires()) + ".");
    }

    public Message resend(Long id) {
        ShopOrder o = orders.findById(id).filter(ShopOrder::isPaid)
            .orElseThrow(() -> ApiException.notFound("Paid order not found."));
        o = refreshIfExpired(o);
        String status = mail.sendDownloadEmail(o);
        return new Message(switch (status) {
            case EmailLog.SENT -> "Email sent to " + o.getEmail() + ".";
            case EmailLog.OUTBOX -> "Saved to the test outbox for " + o.getEmail() + " (see Emails).";
            default -> "Email to " + o.getEmail() + " failed. See Emails for the reason.";
        });
    }

    // ---------------- helpers ----------------

    /** The order, but only if its provider is a mock checkout (never for real payments). */
    private ShopOrder mockOrder(String ref) {
        ShopOrder o = orders.findByRef(ref).orElseThrow(() -> ApiException.notFound("Order not found."));
        if (!gateways.get(o.getProvider()).isMock()) throw ApiException.notFound("Not found.");
        return o;
    }

    private String newRef() {
        String ref;
        do { ref = "ORD-" + randomCode(10); } while (orders.findByRef(ref).isPresent());
        return ref;
    }

    static String randomCode(int len) {
        StringBuilder sb = new StringBuilder(len);
        for (int i = 0; i < len; i++) sb.append(CODE_CHARS.charAt(RANDOM.nextInt(CODE_CHARS.length())));
        return sb.toString();
    }

    /** Used by emails/designs lookups in other services. */
    public boolean emailedDownload(Long orderId) {
        return emailLogs.existsByOrderIdAndKindAndStatusIn(orderId, "download", List.of(EmailLog.SENT, EmailLog.OUTBOX));
    }
}
