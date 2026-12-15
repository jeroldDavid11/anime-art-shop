package com.animeartshop.controller;

import com.animeartshop.dto.ShopDtos.DownloadInfo;
import com.animeartshop.service.DownloadService;
import org.springframework.core.io.FileSystemResource;
import org.springframework.core.io.Resource;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.method.annotation.StreamingResponseBody;

import java.nio.charset.StandardCharsets;

/** Paid downloads. The token in the link is the buyer's proof of payment. */
@RestController
@RequestMapping("/api/downloads/{token}")
public class DownloadController {
    private final DownloadService downloads;

    public DownloadController(DownloadService downloads) { this.downloads = downloads; }

    @GetMapping
    public DownloadInfo info(@PathVariable String token) { return downloads.info(token); }

    @GetMapping("/files/{fileId}")
    public ResponseEntity<Resource> file(@PathVariable String token, @PathVariable Long fileId) {
        DownloadService.FileDownload f = downloads.file(token, fileId);
        return ResponseEntity.ok()
            .header(HttpHeaders.CONTENT_DISPOSITION, attachment(f.filename()))
            .contentType(MediaType.APPLICATION_OCTET_STREAM)
            .body(new FileSystemResource(f.path()));
    }

    @GetMapping("/license")
    public ResponseEntity<String> license(@PathVariable String token) {
        return ResponseEntity.ok()
            .header(HttpHeaders.CONTENT_DISPOSITION, attachment("LICENSE.txt"))
            .contentType(new MediaType("text", "plain", StandardCharsets.UTF_8))
            .body(downloads.license(token));
    }

    @GetMapping("/zip")
    public ResponseEntity<StreamingResponseBody> zip(@PathVariable String token) {
        DownloadService.Access a = downloads.startZip(token);
        String name = a.design().getSlug() + (a.order().isWithPsd() ? "-pack-with-psd.zip" : "-pack.zip");
        return ResponseEntity.ok()
            .header(HttpHeaders.CONTENT_DISPOSITION, attachment(name))
            .contentType(MediaType.parseMediaType("application/zip"))
            .body(out -> downloads.writeZip(a, out));
    }

    private static String attachment(String filename) {
        return ContentDisposition.attachment().filename(filename, StandardCharsets.UTF_8).build().toString();
    }
}
