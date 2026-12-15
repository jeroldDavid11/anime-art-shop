package com.animeartshop.service.mail;

import com.animeartshop.config.AppProperties;
import com.animeartshop.model.Design;
import com.animeartshop.model.DesignFile;
import com.animeartshop.model.EmailLog;
import com.animeartshop.model.ShopOrder;
import com.animeartshop.model.Tier;
import com.animeartshop.repository.DesignRepository;
import com.animeartshop.repository.EmailLogRepository;
import com.animeartshop.repository.OrderRepository;
import com.animeartshop.service.DesignService;
import jakarta.mail.internet.InternetAddress;
import jakarta.mail.internet.MimeMessage;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Locale;

/**
 * Sends emails and records every one in the "emails" table.
 * SMTP_HOST empty  -> TEST OUTBOX: saved and shown in Admin > Emails, nothing is sent.
 * SMTP_HOST set    -> real email through your provider (or Mailpit in Docker).
 */
@Service
public class MailService {
    private static final Logger log = LoggerFactory.getLogger(MailService.class);

    private final ObjectProvider<JavaMailSender> senderProvider;
    private final EmailLogRepository emails;
    private final OrderRepository orders;
    private final DesignRepository designs;
    private final DesignService designService;
    private final AppProperties props;
    private final boolean smtpEnabled;

    public MailService(ObjectProvider<JavaMailSender> senderProvider, EmailLogRepository emails, OrderRepository orders,
                       DesignRepository designs, DesignService designService, AppProperties props,
                       @Value("${spring.mail.host:}") String smtpHost) {
        this.senderProvider = senderProvider; this.emails = emails; this.orders = orders;
        this.designs = designs; this.designService = designService; this.props = props;
        this.smtpEnabled = smtpHost != null && !smtpHost.isBlank();
    }

    public boolean isSmtpEnabled() { return smtpEnabled; }

    public String formatDate(Instant instant) {
        return DateTimeFormatter.ofPattern("MMM d, yyyy, h:mm a", Locale.ENGLISH).withZone(props.zone()).format(instant);
    }

    public String findOrderUrl() { return props.cleanBaseUrl() + "/find-order"; }

    public String downloadUrl(ShopOrder o) { return props.cleanBaseUrl() + "/download/" + o.getDownloadToken(); }

    /** Background version used right after payment, so checkout doesn't wait for the email server. */
    @Async
    public void sendDownloadEmailAsync(Long orderId) {
        orders.findById(orderId).ifPresent(this::sendDownloadEmail);
    }

    /** Returns the email status: sent, outbox or failed. */
    public String sendDownloadEmail(ShopOrder order) {
        Design design = designs.findById(order.getDesignId()).orElseThrow();
        List<String> labels = designService.filesFor(design.getId(), order.isWithPsd()).stream()
            .map(DesignFile::getLabel).toList();
        EmailTemplates.Email e = EmailTemplates.download(props.shopName(), design.getTitle(), Tier.packLabel(order.isWithPsd()),
            order.getRef(), order.getAmount(), downloadUrl(order), formatDate(order.getTokenExpires()), labels, findOrderUrl());
        return send(order.getEmail(), e, "download", order.getId());
    }

    public String send(String to, EmailTemplates.Email email, String kind, Long orderId) {
        if (!smtpEnabled) {
            emails.save(new EmailLog(orderId, to, email.subject(), kind, EmailLog.OUTBOX, null, email.html()));
            log.info("[test outbox] \"{}\" to {} (see Admin > Emails)", email.subject(), to);
            return EmailLog.OUTBOX;
        }
        try {
            JavaMailSender sender = senderProvider.getObject();
            MimeMessage msg = sender.createMimeMessage();
            MimeMessageHelper h = new MimeMessageHelper(msg, true, StandardCharsets.UTF_8.name());
            h.setFrom(fromAddress());
            h.setTo(to);
            h.setSubject(email.subject());
            h.setText(email.text(), email.html());
            sender.send(msg);
            emails.save(new EmailLog(orderId, to, email.subject(), kind, EmailLog.SENT, null, email.html()));
            return EmailLog.SENT;
        } catch (Exception ex) {
            String error = ex.getMessage() == null ? ex.getClass().getSimpleName() : ex.getMessage();
            log.error("Email to {} failed: {}", to, error);
            emails.save(new EmailLog(orderId, to, email.subject(), kind, EmailLog.FAILED,
                                     error.length() > 500 ? error.substring(0, 500) : error, email.html()));
            return EmailLog.FAILED;
        }
    }

    private InternetAddress fromAddress() throws Exception {
        String from = props.mailFrom();
        if (from != null && !from.isBlank()) return new InternetAddress(from, true);
        return new InternetAddress("no-reply@example.com", props.shopName(), StandardCharsets.UTF_8.name());
    }
}
