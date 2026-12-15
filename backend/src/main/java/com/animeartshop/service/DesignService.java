package com.animeartshop.service;

import com.animeartshop.config.AppProperties;
import com.animeartshop.dto.AdminDtos.*;
import com.animeartshop.dto.ShopDtos.*;
import com.animeartshop.exception.ApiException;
import com.animeartshop.model.Design;
import com.animeartshop.model.DesignFile;
import com.animeartshop.model.Tier;
import com.animeartshop.repository.DesignFileRepository;
import com.animeartshop.repository.DesignRepository;
import com.animeartshop.repository.OrderRepository;
import com.animeartshop.service.image.PreviewGenerator;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.util.*;
import java.util.stream.Collectors;

@Service
public class DesignService {
    private final DesignRepository designs;
    private final DesignFileRepository files;
    private final OrderRepository orders;
    private final StorageService storage;
    private final PreviewGenerator previews;
    private final AppProperties props;
    private final JdbcTemplate jdbc;

    public DesignService(DesignRepository designs, DesignFileRepository files, OrderRepository orders,
                         StorageService storage, PreviewGenerator previews, AppProperties props, JdbcTemplate jdbc) {
        this.designs = designs; this.files = files; this.orders = orders;
        this.storage = storage; this.previews = previews; this.props = props; this.jdbc = jdbc;
    }

    public static String previewUrl(Design d) { return "/previews/" + d.getPreviewFile(); }

    /** Files a buyer receives: the character pack, plus the PSD add-on files if they bought it. */
    public List<DesignFile> filesFor(Long designId, boolean withPsd) {
        return withPsd
            ? files.findByDesignIdOrderByIdAsc(designId)
            : files.findByDesignIdAndTierOrderByIdAsc(designId, Tier.PERSONAL);
    }

    /** What the admin form sends (create + update). */
    public record DesignInput(String title, String description, Integer price, Integer pricePsd,
                              String characterName, String characterRole, String characterPersonality,
                              String characterStory) {}

    // ---------------- Public shop ----------------

    @Transactional(readOnly = true)
    public List<DesignSummary> listActive() {
        return designs.findByActiveTrueOrderByCreatedAtDescIdDesc().stream()
            .map(d -> new DesignSummary(d.getId(), d.getSlug(), d.getTitle(), d.getPrice(),
                                        d.getPricePsd(), previewUrl(d), d.getCharacterName()))
            .toList();
    }

    @Transactional(readOnly = true)
    public DesignDetail getActive(String slug) {
        Design d = designs.findBySlugAndActiveTrue(slug).orElseThrow(() -> ApiException.notFound("Design not found."));
        List<PackFileInfo> fileInfos = files.findByDesignIdOrderByIdAsc(d.getId()).stream()
            .map(f -> new PackFileInfo(f.getId(), f.getLabel(), f.getTier())).toList();
        CharacterProfile profile = new CharacterProfile(d.getCharacterName(), d.getCharacterRole(),
                                                        d.getCharacterPersonality(), d.getCharacterStory());
        return new DesignDetail(d.getId(), d.getSlug(), d.getTitle(), d.getDescription(), d.getPrice(),
                                d.getPricePsd(), previewUrl(d), fileInfos, profile);
    }

    // ---------------- Admin ----------------

    @Transactional(readOnly = true)
    public List<AdminDesign> listAll() {
        Map<Long, Long> sales = new HashMap<>();
        jdbc.query("SELECT design_id, COUNT(*) FROM orders WHERE status = 'paid' GROUP BY design_id",
                   rs -> { sales.put(rs.getLong(1), rs.getLong(2)); });
        List<Design> all = designs.findAllByOrderByCreatedAtDescIdDesc();
        Map<Long, Long> fileCounts = files.findByDesignIdIn(all.stream().map(Design::getId).toList()).stream()
            .collect(Collectors.groupingBy(DesignFile::getDesignId, Collectors.counting()));
        return all.stream().map(d -> toAdmin(d, fileCounts.getOrDefault(d.getId(), 0L), sales.getOrDefault(d.getId(), 0L))).toList();
    }

    @Transactional(readOnly = true)
    public AdminDesignDetail getForAdmin(Long id) {
        Design d = designs.findById(id).orElseThrow(() -> ApiException.notFound("Design not found."));
        List<AdminFile> list = files.findByDesignIdOrderByIdAsc(id).stream()
            .map(f -> new AdminFile(f.getId(), f.getLabel(), f.getTier(), f.getOriginalName(), f.getSizeBytes())).toList();
        Long sales = jdbc.queryForObject("SELECT COUNT(*) FROM orders WHERE design_id = ? AND status = 'paid'", Long.class, id);
        return new AdminDesignDetail(toAdmin(d, list.size(), sales == null ? 0 : sales), list);
    }

    /** One extra pack file from the upload form. */
    public record PackUpload(MultipartFile file, String label, String tier) {}

    @Transactional
    public AdminDesign create(DesignInput in, MultipartFile artwork, List<PackUpload> packFiles) {
        String cleanTitle = requireTitle(in.title());
        checkPrices(in.price(), in.pricePsd());
        if (artwork == null || artwork.isEmpty() || !StorageService.IMAGE_EXT.contains(StorageService.extension(
                Objects.requireNonNullElse(artwork.getOriginalFilename(), "")))) {
            throw ApiException.badRequest("Main artwork must be a PNG, JPG or WEBP image.");
        }

        // Save the full artwork privately, then make the public watermarked preview from it.
        StorageService.Stored art = storage.savePrivate(artwork);
        String slug = uniqueSlug(cleanTitle);
        String previewName = slug + "-" + StorageService.randomHex(4) + ".jpg";
        try {
            previews.makePreview(storage.privatePath(art.storedName()), storage.previewPath(previewName),
                                 props.artistName() + " • PREVIEW");
        } catch (IOException e) {
            storage.deletePrivate(art.storedName());
            throw ApiException.badRequest("Could not read that image. Try exporting it again as PNG.");
        }

        Design d = new Design();
        d.setSlug(slug);
        d.setTitle(cleanTitle);
        apply(d, in);
        d.setPreviewFile(previewName);
        designs.save(d);

        files.save(new DesignFile(d.getId(), "Full artwork (high resolution)", Tier.PERSONAL,
                                  art.storedName(), art.originalName(), art.size()));
        savePackFiles(d.getId(), packFiles);
        return toAdmin(d, files.countByDesignId(d.getId()), 0);
    }

    @Transactional
    public AdminDesign update(Long id, DesignInput in, boolean active, List<PackUpload> packFiles) {
        Design d = designs.findById(id).orElseThrow(() -> ApiException.notFound("Design not found."));
        d.setTitle(requireTitle(in.title()));
        checkPrices(in.price(), in.pricePsd());
        apply(d, in);
        d.setActive(active);
        savePackFiles(id, packFiles);
        return getForAdmin(id).design();
    }

    @Transactional
    public DeleteResult delete(Long id) {
        Design d = designs.findById(id).orElseThrow(() -> ApiException.notFound("Design not found."));
        if (orders.existsByDesignId(id)) {
            // Keep the files so past buyers can still download; just hide it from the shop.
            d.setActive(false);
            return new DeleteResult(false, "\"" + d.getTitle() + "\" has orders, so it was hidden instead of deleted.");
        }
        List<DesignFile> list = files.findByDesignIdOrderByIdAsc(id);
        designs.delete(d); // files rows are removed by ON DELETE CASCADE
        list.forEach(f -> storage.deletePrivate(f.getStoredName()));
        storage.deletePreview(d.getPreviewFile());
        return new DeleteResult(true, "Deleted \"" + d.getTitle() + "\".");
    }

    @Transactional
    public Long deleteFile(Long fileId) {
        DesignFile f = files.findById(fileId).orElseThrow(() -> ApiException.notFound("File not found."));
        files.delete(f);
        storage.deletePrivate(f.getStoredName());
        return f.getDesignId();
    }

    // ---------------- helpers ----------------

    private void savePackFiles(Long designId, List<PackUpload> packFiles) {
        if (packFiles == null) return;
        for (PackUpload p : packFiles) {
            if (p.file() == null || p.file().isEmpty()) continue;
            StorageService.Stored s = storage.savePrivate(p.file());
            String label = clean(p.label(), 120);
            if (label.isEmpty()) label = s.originalName();
            String tier = Tier.normalizeFileTier(p.tier());
            files.save(new DesignFile(designId, label, tier, s.storedName(), s.originalName(), s.size()));
        }
    }

    private AdminDesign toAdmin(Design d, long fileCount, long sales) {
        return new AdminDesign(d.getId(), d.getSlug(), d.getTitle(), d.getDescription(), d.getPrice(),
                               d.getPricePsd(), previewUrl(d), d.isActive(), d.getCreatedAt(), fileCount, sales,
                               d.getCharacterName(), d.getCharacterRole(), d.getCharacterPersonality(),
                               d.getCharacterStory());
    }

    /** Copies the editable fields (prices are checked before this). Empty profile fields are stored as null. */
    private static void apply(Design d, DesignInput in) {
        d.setDescription(clean(in.description(), 1000));
        d.setPrice(in.price());
        d.setPricePsd(in.pricePsd());
        d.setCharacterName(blankToNull(clean(in.characterName(), 80)));
        d.setCharacterRole(blankToNull(clean(in.characterRole(), 120)));
        d.setCharacterPersonality(blankToNull(clean(in.characterPersonality(), 300)));
        d.setCharacterStory(blankToNull(clean(in.characterStory(), 3000)));
    }

    private static String blankToNull(String s) { return s == null || s.isBlank() ? null : s; }

    private static String requireTitle(String title) {
        String t = clean(title, 80);
        if (t.isEmpty()) throw ApiException.badRequest("Please add a title.");
        return t;
    }

    private static void checkPrices(Integer price, Integer psd) {
        if (price == null || price < 20) throw ApiException.badRequest("Pack price must be at least ₱20.");
        if (psd != null && psd < 20)
            throw ApiException.badRequest("PSD add-on price must be at least ₱20 (or leave it empty).");
        if (price > 1_000_000 || (psd != null && psd > 1_000_000))
            throw new ApiException(HttpStatus.BAD_REQUEST, "That price is too high.");
    }

    private static String clean(String s, int max) {
        if (s == null) return "";
        String t = s.trim();
        return t.length() > max ? t.substring(0, max) : t;
    }

    private String uniqueSlug(String title) {
        String base = title.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9]+", "-").replaceAll("(^-|-$)", "");
        if (base.isEmpty()) base = "design";
        if (base.length() > 60) base = base.substring(0, 60);
        String slug = base;
        for (int i = 2; designs.existsBySlug(slug); i++) slug = base + "-" + i;
        return slug;
    }
}
