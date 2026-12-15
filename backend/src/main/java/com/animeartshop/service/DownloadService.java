package com.animeartshop.service;

import com.animeartshop.config.AppProperties;
import com.animeartshop.dto.ShopDtos.DownloadFile;
import com.animeartshop.dto.ShopDtos.DownloadInfo;
import com.animeartshop.exception.ApiException;
import com.animeartshop.model.Design;
import com.animeartshop.model.DesignFile;
import com.animeartshop.model.ShopOrder;
import com.animeartshop.repository.DesignRepository;
import com.animeartshop.repository.OrderRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.io.IOException;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

/** Paid downloads. Every method first checks the secret token is valid, paid and not expired. */
@Service
public class DownloadService {
    private final OrderRepository orders;
    private final DesignRepository designs;
    private final DesignService designService;
    private final StorageService storage;
    private final OrderService orderService;
    private final AppProperties props;

    public DownloadService(OrderRepository orders, DesignRepository designs, DesignService designService,
                           StorageService storage, OrderService orderService, AppProperties props) {
        this.orders = orders; this.designs = designs; this.designService = designService;
        this.storage = storage; this.orderService = orderService; this.props = props;
    }

    public record Access(ShopOrder order, Design design, List<DesignFile> files) {}

    public record FileDownload(Path path, String filename) {}

    @Transactional(readOnly = true)
    public Access access(String token) {
        ShopOrder o = orders.findByDownloadTokenAndStatus(token, ShopOrder.PAID)
            .orElseThrow(() -> ApiException.notFound("This download link is not valid."));
        if (o.isLinkExpired())
            throw ApiException.gone("This download link expired. Use Find my order with your order code " + o.getRef() + ".");
        Design d = designs.findById(o.getDesignId()).orElseThrow();
        return new Access(o, d, designService.filesFor(d.getId(), o.isWithPsd()));
    }

    public DownloadInfo info(String token) {
        Access a = access(token);
        List<DownloadFile> files = a.files().stream()
            .map(f -> new DownloadFile(f.getId(), f.getLabel(), f.getOriginalName(), f.getSizeBytes(), f.getTier())).toList();
        return new DownloadInfo(a.order().getRef(), a.order().getEmail(), a.order().isWithPsd(), a.design().getTitle(),
            a.order().getAmount(), a.order().getTokenExpires(), orderService.emailedDownload(a.order().getId()), files);
    }

    @Transactional
    public FileDownload file(String token, Long fileId) {
        Access a = access(token);
        DesignFile f = a.files().stream().filter(x -> x.getId().equals(fileId)).findFirst()
            .orElseThrow(() -> ApiException.notFound("File not found.")); // also blocks PSD files for buyers without the add-on
        orders.incrementDownloads(a.order().getId());
        return new FileDownload(storage.privatePath(f.getStoredName()), f.getOriginalName());
    }

    public String license(String token) {
        Access a = access(token);
        return LicenseText.build(a.design(), a.order(), props.artistName(), props.contactEmail(), props.zone());
    }

    @Transactional
    public Access startZip(String token) {
        Access a = access(token);
        orders.incrementDownloads(a.order().getId());
        return a;
    }

    /** Writes every file (named by its label) + LICENSE.txt into one ZIP, streamed straight to the buyer. */
    public void writeZip(Access a, OutputStream out) throws IOException {
        try (ZipOutputStream zip = new ZipOutputStream(out)) {
            Set<String> used = new HashSet<>();
            for (DesignFile f : a.files()) {
                String ext = StorageService.extension(f.getOriginalName());
                String base = f.getLabel().replaceAll("[\\\\/:*?\"<>|]+", "").trim();
                if (base.isEmpty()) base = "file";
                String name = base + (ext.isEmpty() ? "" : "." + ext);
                for (int i = 2; !used.add(name); i++) name = base + " (" + i + ")" + (ext.isEmpty() ? "" : "." + ext);
                zip.putNextEntry(new ZipEntry(name));
                Files.copy(storage.privatePath(f.getStoredName()), zip);
                zip.closeEntry();
            }
            zip.putNextEntry(new ZipEntry("LICENSE.txt"));
            zip.write(LicenseText.build(a.design(), a.order(), props.artistName(), props.contactEmail(), props.zone())
                                     .getBytes(StandardCharsets.UTF_8));
            zip.closeEntry();
        }
    }
}
