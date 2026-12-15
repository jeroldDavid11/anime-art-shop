package com.animeartshop.service;

import com.animeartshop.config.AppProperties;
import com.animeartshop.exception.ApiException;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.security.SecureRandom;
import java.util.HexFormat;
import java.util.Locale;
import java.util.Set;

/** Saves uploaded files with random names in storage/private (never public). */
@Service
public class StorageService {
    /** File types allowed in packs. Checked by extension AND, for images, by the file's real content. */
    public static final Set<String> ALLOWED_EXT = Set.of(
        "png", "jpg", "jpeg", "webp", "gif", "psd", "svg", "ai", "pdf", "zip", "clip", "tif", "tiff");
    public static final Set<String> IMAGE_EXT = Set.of("png", "jpg", "jpeg", "webp");

    private static final SecureRandom RANDOM = new SecureRandom();
    private final AppProperties props;

    public StorageService(AppProperties props) { this.props = props; }

    public record Stored(String storedName, String originalName, long size) {}

    public Stored savePrivate(MultipartFile file) {
        String original = cleanName(file.getOriginalFilename());
        String ext = extension(original);
        if (!ALLOWED_EXT.contains(ext)) throw ApiException.badRequest("File type not allowed: " + original);
        String stored = randomHex(16) + "." + ext;
        Path target = props.privateDir().resolve(stored);
        try (InputStream in = file.getInputStream()) {
            Files.copy(in, target, StandardCopyOption.REPLACE_EXISTING);
            if (IMAGE_EXT.contains(ext) && !looksLikeImage(target, ext)) {
                Files.deleteIfExists(target);
                throw ApiException.badRequest(original + " is not a real " + ext.toUpperCase(Locale.ROOT) + " image.");
            }
        } catch (IOException e) {
            throw new ApiException(org.springframework.http.HttpStatus.INTERNAL_SERVER_ERROR, "Could not save " + original);
        }
        return new Stored(stored, original, file.getSize());
    }

    public Path privatePath(String storedName) {
        Path p = props.privateDir().resolve(storedName).normalize();
        if (!p.startsWith(props.privateDir())) throw ApiException.notFound("File not found.");
        return p;
    }

    public Path previewPath(String previewName) { return props.previewDir().resolve(previewName).normalize(); }

    public void deletePrivate(String storedName) { deleteQuietly(privatePath(storedName)); }
    public void deletePreview(String previewName) { deleteQuietly(previewPath(previewName)); }

    public static String randomHex(int bytes) {
        byte[] b = new byte[bytes];
        RANDOM.nextBytes(b);
        return HexFormat.of().formatHex(b);
    }

    public static String extension(String name) {
        int dot = name.lastIndexOf('.');
        return dot < 0 ? "" : name.substring(dot + 1).toLowerCase(Locale.ROOT);
    }

    private static String cleanName(String name) {
        if (name == null || name.isBlank()) return "file";
        String base = name.replace('\\', '/');
        base = base.substring(base.lastIndexOf('/') + 1);
        return base.replaceAll("[\\p{Cntrl}\"]", "").trim();
    }

    /** Checks the first bytes ("magic numbers") so a renamed harmful file can't pretend to be an image. */
    private static boolean looksLikeImage(Path file, String ext) throws IOException {
        byte[] h = new byte[12];
        try (InputStream in = Files.newInputStream(file)) {
            if (in.readNBytes(h, 0, 12) < 12) return false;
        }
        return switch (ext) {
            case "png" -> (h[0] & 0xFF) == 0x89 && h[1] == 'P' && h[2] == 'N' && h[3] == 'G';
            case "jpg", "jpeg" -> (h[0] & 0xFF) == 0xFF && (h[1] & 0xFF) == 0xD8;
            case "webp" -> h[0] == 'R' && h[1] == 'I' && h[2] == 'F' && h[3] == 'F' && h[8] == 'W' && h[9] == 'E' && h[10] == 'B' && h[11] == 'P';
            default -> true;
        };
    }

    private static void deleteQuietly(Path p) {
        try { Files.deleteIfExists(p); } catch (IOException ignored) { }
    }
}
