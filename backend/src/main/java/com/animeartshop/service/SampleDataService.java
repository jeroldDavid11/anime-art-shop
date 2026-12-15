package com.animeartshop.service;

import com.animeartshop.config.AppProperties;
import com.animeartshop.dto.AdminDtos.Message;
import com.animeartshop.model.*;
import com.animeartshop.repository.*;
import com.animeartshop.service.image.PreviewGenerator;
import com.animeartshop.service.image.SampleArt;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

/**
 * Sample designs and orders for testing (Admin > "Add sample data").
 * All sample designs have links starting with "sample-", so they can be removed without touching your own designs.
 */
@Service
public class SampleDataService {
    private record Sample(String slug, String title, String desc, int price, Integer pricePsd, boolean hidden,
                          SampleArt.Style style, String name, String role, String personality, String story) {}

    /** method == null means the order is still pending (not paid). expiresIn is from now; negative = already expired. */
    private record SampleOrder(String slug, boolean withPsd, String email, String method, Duration ago, Duration expiresIn,
                               String provider, String country) {
        boolean paid() { return method != null; }
        boolean international() { return !"PH".equals(country); }
    }

    /** Philippine buyer paying through PayMongo (GCash, Maya or card). */
    private static SampleOrder ph(String slug, boolean withPsd, String email, String method, Duration ago, Duration expiresIn) {
        return new SampleOrder(slug, withPsd, email, method, ago, expiresIn, "paymongo", "PH");
    }

    /** International buyer: PayPal, or card through PayMongo. */
    private static SampleOrder intl(String slug, boolean withPsd, String email, String provider, String method,
                                    Duration ago, Duration expiresIn, String country) {
        return new SampleOrder(slug, withPsd, email, method, ago, expiresIn, provider, country);
    }

    private static Duration days(long d) { return Duration.ofDays(d); }
    private static Duration hours(long h) { return Duration.ofHours(h); }
    private static Duration minutes(long m) { return Duration.ofMinutes(m); }

    private static final boolean PSD = true, PACK = false;

    private static final List<Sample> SAMPLES = List.of(
        new Sample("sample-sakura-spirit", "Sakura Spirit", "Hana in full bloom, surrounded by falling petals. Looks great on white or pink shirts.",
            599, 299, false, new SampleArt.Style("Sakura Spirit", "#ffb3d9", "#9b6bff", "#ff6fae", "#5b2a86", "#ffe066", false),
            "Hana", "Guardian of the last sakura tree", "Cheerful, stubborn, secretly afraid of the dark",
            "Every spring Hana wakes inside the oldest sakura tree in the city. When the petals fall, so does her power, so she has one season to find who keeps cutting the trees down."),
        new Sample("sample-night-fox", "Night Fox", "Kitsu under the moon. Perfect for dark shirts and lock screens.",
            599, 299, false, new SampleArt.Style("Night Fox", "#1d2b64", "#f8cdda", "#ff9a3c", "#1d2b64", "#ffffff", true),
            "Kitsu", "Fox spirit and night-market thief", "Lazy by day, brilliant by night",
            "Kitsu only wakes after sunset and steals back things people lost. Nobody knows why he never keeps anything for himself."),
        new Sample("sample-ramen-cat", "Ramen Cat", "Miso and his giant bowl of ramen. Cute sticker and phone wallpaper.",
            599, null, false, new SampleArt.Style("Ramen Cat", "#fff1c1", "#ff8a5b", "#3d3d3d", "#2b2b2b", "#ff4d4d", true),
            "Miso", "Apprentice chef at a cat-run ramen shop", "Always hungry, always cheerful",
            "Miso dreams of making the perfect bowl of ramen, but he keeps eating the ingredients before the customers arrive."),
        new Sample("sample-cyber-samurai", "Cyber Samurai", "Rin, the neon samurai of a future Manila. Bold colors for dark backgrounds.",
            699, 349, false, new SampleArt.Style("Cyber Samurai", "#0f0c29", "#00d4ff", "#00e5ff", "#ff2e88", "#ff2e88", false),
            "Rin", "Courier-samurai of Neo Manila", "Quiet, loyal, never late",
            "In 2099 Rin delivers what nobody else dares to carry across the flooded neon city, armed only with a light blade and her grandmother's rules."),
        new Sample("sample-sunflower-idol", "Sunflower Idol", "Sunny on stage with her sunflower clips.",
            599, 299, false, new SampleArt.Style("Sunflower Idol", "#fff7ad", "#7ed957", "#ffb000", "#3b7d1d", "#ffffff", false),
            "Sunny", "Rookie idol from a farm town", "Loud, kind, terrible at dancing",
            "Sunny sings to her family's sunflower field every morning. Now she has one concert to prove a farm girl can become a star."),
        new Sample("sample-old-draft", "Old Draft (hidden)", "Hidden design example: not shown in the shop, but past buyers can still download it.",
            599, 299, true, new SampleArt.Style("Old Draft", "#d9d9d9", "#8c8c8c", "#555555", "#222222", "#ffffff", false),
            null, null, null, null));

    private static final List<SampleOrder> ORDERS = List.of(
        // ---- New / normal paid orders (link still valid for days) ----
        ph("sample-cyber-samurai", PSD, "new.today@example.com", "gcash", minutes(10), days(7)),
        ph("sample-ramen-cat", PACK, "kim.reyes@example.com", "gcash", days(1), days(6)),
        ph("sample-night-fox", PACK, "juan.dc@example.com", "paymaya", days(3), days(4)),
        ph("sample-sakura-spirit", PSD, "shop.owner@example.com", "card", days(4), days(3)),
        // ---- Expiring soon (less than a day left) ----
        ph("sample-sakura-spirit", PACK, "maria.santos@example.com", "gcash", days(6), hours(20)),
        ph("sample-old-draft", PACK, "old.customer@example.com", "paymaya", days(6).plusHours(12), hours(12)),
        ph("sample-sunflower-idol", PACK, "expiring.hours@example.com", "paymaya", days(7).minusHours(5), hours(5)),
        // ---- Pending (started checkout, never paid) ----
        ph("sample-ramen-cat", PACK, "unpaid.buyer@example.com", null, minutes(15), null),
        ph("sample-night-fox", PSD, "pending.gcash@example.com", null, hours(2), null),
        ph("sample-sakura-spirit", PACK, "abandoned.cart@example.com", null, days(3), null),
        // ---- Already expired ----
        ph("sample-cyber-samurai", PACK, "expired.hour@example.com", "card", days(7).plusHours(1), hours(-1)),
        ph("sample-ramen-cat", PACK, "expired.yesterday@example.com", "gcash", days(8), days(-1)),
        ph("sample-night-fox", PACK, "expired.link@example.com", "card", days(30), days(-23)),
        // ---- International buyers (outside the Philippines) ----
        intl("sample-sakura-spirit", PACK, "anime.fan.us@example.com", "paypal", "paypal", hours(3), days(7), "US"),
        intl("sample-cyber-samurai", PSD, "merch.shop.uk@example.com", "paypal", "paypal", days(2), days(5), "GB"),
        intl("sample-night-fox", PACK, "card.buyer.jp@example.com", "paymongo", "card", days(1), days(6), "JP"),
        intl("sample-ramen-cat", PACK, "paypal.pending.ca@example.com", "paypal", null, hours(1), null, "CA"));

    private final DesignRepository designs;
    private final DesignFileRepository files;
    private final OrderRepository orders;
    private final PaymentRepository payments;
    private final SampleArt art;
    private final PreviewGenerator previews;
    private final StorageService storage;
    private final AppProperties props;
    private final JdbcTemplate jdbc;

    public SampleDataService(DesignRepository designs, DesignFileRepository files, OrderRepository orders,
                             PaymentRepository payments, SampleArt art, PreviewGenerator previews,
                             StorageService storage, AppProperties props, JdbcTemplate jdbc) {
        this.designs = designs; this.files = files; this.orders = orders; this.payments = payments;
        this.art = art; this.previews = previews; this.storage = storage; this.props = props; this.jdbc = jdbc;
    }

    @Transactional
    public Message add() {
        int addedDesigns = 0;
        for (Sample s : SAMPLES) {
            if (designs.existsBySlug(s.slug())) continue;
            addDesign(s);
            addedDesigns++;
        }
        int addedOrders = addOrders(); // only adds sample orders that aren't there yet
        return new Message("Added " + addedDesigns + " sample designs and " + addedOrders + " sample orders.");
    }

    @Transactional
    public Message clear() {
        List<Design> list = designs.findBySlugStartingWith("sample-");
        for (Design d : list) {
            List<DesignFile> f = files.findByDesignIdOrderByIdAsc(d.getId());
            jdbc.update("DELETE FROM emails WHERE order_id IN (SELECT id FROM orders WHERE design_id = ?)", d.getId());
            jdbc.update("DELETE FROM payments WHERE order_id IN (SELECT id FROM orders WHERE design_id = ?)", d.getId());
            jdbc.update("DELETE FROM orders WHERE design_id = ?", d.getId());
            designs.delete(d);
            f.forEach(x -> storage.deletePrivate(x.getStoredName()));
            storage.deletePreview(d.getPreviewFile());
        }
        return new Message("Removed " + list.size() + " sample designs and their orders. Your own designs were not touched.");
    }

    private void addDesign(Sample s) {
        try {
            String base = s.slug().replaceFirst("^sample-", "");
            List<DesignFile> pack = new ArrayList<>();
            String full = png(s, 2400, 2400, false, true);
            String preview = s.slug() + "-" + StorageService.randomHex(4) + ".jpg";
            previews.makePreview(storage.privatePath(full), storage.previewPath(preview), props.artistName() + " • PREVIEW");

            Design d = new Design();
            d.setSlug(s.slug()); d.setTitle(s.title()); d.setDescription(s.desc());
            d.setPrice(s.price()); d.setPricePsd(s.pricePsd());
            d.setCharacterName(s.name()); d.setCharacterRole(s.role());
            d.setCharacterPersonality(s.personality()); d.setCharacterStory(s.story());
            d.setPreviewFile(preview); d.setActive(!s.hidden());
            designs.save(d);

            pack.add(file(d, "Full artwork (high resolution)", Tier.PERSONAL, full, base + ".png"));
            pack.add(file(d, "T-shirt print (transparent PNG)", Tier.PERSONAL, png(s, 3000, 3600, true, true), base + "-tshirt.png"));
            pack.add(file(d, "Phone wallpaper", Tier.PERSONAL, png(s, 1080, 2400, false, false), base + "-phone.png"));
            pack.add(file(d, "Desktop wallpaper", Tier.PERSONAL, png(s, 1920, 1080, false, false), base + "-desktop.png"));
            pack.add(file(d, "Sticker cutout", Tier.PERSONAL, png(s, 1200, 1200, true, false), base + "-sticker.png"));
            if (s.pricePsd() != null) {
                // Sample stand-in: a layered SVG. For your own designs, upload a real .psd as the add-on file.
                String svgName = StorageService.randomHex(16) + ".svg";
                Files.writeString(storage.privatePath(svgName), art.svg(s.style(), 3000, 3600));
                pack.add(file(d, "Editable layered file (PSD add-on)", Tier.PSD, svgName, base + "-layers.svg"));
            }
            files.saveAll(pack);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    private String png(Sample s, int w, int h, boolean transparent, boolean text) throws IOException {
        String name = StorageService.randomHex(16) + ".png";
        art.writePng(s.style(), w, h, transparent, text, storage.privatePath(name));
        return name;
    }

    private DesignFile file(Design d, String label, String tier, String stored, String original) throws IOException {
        Path p = storage.privatePath(stored);
        return new DesignFile(d.getId(), label, tier, stored, original, Files.size(p));
    }

    private int addOrders() {
        int n = 0;
        Instant now = Instant.now();
        for (SampleOrder so : ORDERS) {
            Long exists = jdbc.queryForObject("SELECT COUNT(*) FROM orders WHERE email = ?", Long.class, so.email());
            if (exists != null && exists > 0) continue;
            Design d = designs.findBySlug(so.slug()).orElse(null);
            if (d == null) continue;
            Instant created = now.minus(so.ago());
            ShopOrder o = new ShopOrder();
            o.setRef("ORD-" + OrderService.randomCode(10));
            o.setDesignId(d.getId());
            boolean withPsd = so.withPsd() && d.getPricePsd() != null;
            o.setTier(Tier.PERSONAL);
            o.setWithPsd(withPsd);
            o.setAmount(d.getPrice() + (withPsd ? d.getPricePsd() : 0));
            o.setEmail(so.email());
            o.setCreatedAt(created);
            o.setProvider(so.provider());
            o.setInternational(so.international());
            o.setCountry(so.country());
            if (so.paid()) {
                o.setStatus(ShopOrder.PAID);
                o.setPaidAt(created);
                o.setDownloadToken(StorageService.randomHex(24));
                o.setTokenExpires(now.plus(so.expiresIn()));
                o.setDownloads((int) (Math.random() * 4));
            }
            orders.save(o);
            if (so.paid()) {
                Payment p = new Payment(o.getId(), "mock", so.method(), o.getAmount(), "MOCK-" + o.getRef().substring(4, 12));
                p.setCreatedAt(created);
                payments.save(p);
            }
            n++;
        }
        return n;
    }
}
