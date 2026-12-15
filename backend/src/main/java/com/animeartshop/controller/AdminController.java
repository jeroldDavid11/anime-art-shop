package com.animeartshop.controller;

import com.animeartshop.dto.AdminDtos.*;
import com.animeartshop.service.*;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.multipart.MultipartHttpServletRequest;

import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.*;

/** Admin API. Everything except login/me needs the admin session (see SecurityConfig). */
@RestController
@RequestMapping("/api/admin")
public class AdminController {
    private final AdminAuthService auth;
    private final DesignService designs;
    private final OrderService orders;
    private final ReportService reports;
    private final SampleDataService samples;

    public AdminController(AdminAuthService auth, DesignService designs, OrderService orders, ReportService reports,
                           SampleDataService samples) {
        this.auth = auth; this.designs = designs; this.orders = orders; this.reports = reports; this.samples = samples;
    }

    // ---------- login ----------
    @PostMapping("/login")
    public AuthStatus login(@RequestBody LoginRequest req, HttpServletRequest http, HttpServletResponse res) {
        auth.login(req.password(), http, res);
        return new AuthStatus(true);
    }

    @PostMapping("/logout")
    public AuthStatus logout(HttpServletRequest http) {
        auth.logout(http);
        return new AuthStatus(false);
    }

    @GetMapping("/me")
    public AuthStatus me() { return new AuthStatus(auth.isAdmin()); }

    // ---------- settings ----------
    @GetMapping("/account")
    public AccountInfo account() { return auth.account(); }

    @PostMapping("/password")
    public Message changePassword(@RequestBody PasswordChangeRequest req, HttpServletRequest http, HttpServletResponse res) {
        auth.changePassword(req.currentPassword(), req.newPassword(), http, res);
        return new Message("Password changed. Other devices were signed out.");
    }

    // ---------- dashboard ----------
    @GetMapping("/stats")
    public Stats stats() { return reports.stats(); }

    @PostMapping("/sample-data")
    public Message addSamples() { return samples.add(); }

    @DeleteMapping("/sample-data")
    public Message clearSamples() { return samples.clear(); }

    // ---------- designs ----------
    @GetMapping("/designs")
    public List<AdminDesign> designs() { return designs.listAll(); }

    @GetMapping("/designs/{id}")
    public AdminDesignDetail design(@PathVariable Long id) { return designs.getForAdmin(id); }

    /**
     * Multipart form: artwork + title/description/price/pricePsd + character profile
     * + pack files named file_0, file_1... with label_0, tier_0 ("personal" = in the pack, "psd" = PSD add-on).
     */
    @PostMapping(value = "/designs", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public AdminDesign create(MultipartHttpServletRequest req) {
        return designs.create(designInput(req), req.getFile("artwork"), packFiles(req));
    }

    @PostMapping(value = "/designs/{id}", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public AdminDesign update(@PathVariable Long id, MultipartHttpServletRequest req) {
        return designs.update(id, designInput(req), "true".equals(req.getParameter("active")), packFiles(req));
    }

    @DeleteMapping("/designs/{id}")
    public DeleteResult delete(@PathVariable Long id) { return designs.delete(id); }

    @DeleteMapping("/files/{id}")
    public Message deleteFile(@PathVariable Long id) {
        designs.deleteFile(id);
        return new Message("File removed.");
    }

    // ---------- orders ----------
    @GetMapping("/orders")
    public List<AdminOrder> orders() { return orders.adminList(); }

    @PostMapping("/orders/{id}/extend")
    public Message extend(@PathVariable Long id) { return orders.extend(id); }

    @PostMapping("/orders/{id}/resend")
    public Message resend(@PathVariable Long id) { return orders.resend(id); }

    // ---------- transactions ----------
    @GetMapping("/transactions")
    public PaymentsReport transactions() { return reports.payments(); }

    @GetMapping("/transactions.csv")
    public ResponseEntity<String> transactionsCsv() {
        return ResponseEntity.ok()
            .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"transactions-" + LocalDate.now() + ".csv\"")
            .contentType(new MediaType("text", "csv", StandardCharsets.UTF_8))
            .body(reports.paymentsCsv());
    }

    // ---------- emails ----------
    @GetMapping("/emails")
    public List<EmailRow> emails() { return reports.emails(); }

    /** The saved email exactly as the buyer sees it. Sandboxed so nothing in it can run. */
    @GetMapping("/emails/{id}/html")
    public ResponseEntity<String> emailHtml(@PathVariable Long id) {
        return ResponseEntity.ok()
            .header("Content-Security-Policy", "default-src 'none'; style-src 'unsafe-inline'; img-src * data:; sandbox allow-popups allow-popups-to-escape-sandbox")
            .contentType(new MediaType("text", "html", StandardCharsets.UTF_8))
            .body(reports.emailHtml(id));
    }

    // ---------- helpers ----------
    private static DesignService.DesignInput designInput(HttpServletRequest req) {
        return new DesignService.DesignInput(req.getParameter("title"), req.getParameter("description"),
            intParam(req, "price"), intParam(req, "pricePsd"),
            req.getParameter("characterName"), req.getParameter("characterRole"),
            req.getParameter("characterPersonality"), req.getParameter("characterStory"));
    }

    private static Integer intParam(HttpServletRequest req, String name) {
        String v = req.getParameter(name);
        if (v == null || v.isBlank()) return null;
        try { return Integer.valueOf(v.trim()); } catch (NumberFormatException e) { return -1; }
    }

    private static List<DesignService.PackUpload> packFiles(MultipartHttpServletRequest req) {
        List<DesignService.PackUpload> list = new ArrayList<>();
        Map<String, MultipartFile> fileMap = new TreeMap<>(req.getFileMap());
        for (var e : fileMap.entrySet()) {
            if (!e.getKey().matches("file_\\d+")) continue;
            String i = e.getKey().substring(5);
            list.add(new DesignService.PackUpload(e.getValue(), req.getParameter("label_" + i), req.getParameter("tier_" + i)));
        }
        return list;
    }
}
