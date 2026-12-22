package com.textilequote.file;

import com.textilequote.common.exception.BusinessException;
import com.textilequote.common.exception.NotFoundException;
import com.textilequote.common.security.CurrentUser;
import com.textilequote.common.security.PermissionCodes;
import com.textilequote.common.security.SecurityUtils;
import com.textilequote.common.util.Hashing;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.util.Arrays;
import java.util.HexFormat;
import java.util.Locale;
import java.util.UUID;

/**
 * Validates, stores and serves files. Content type is decided by sniffing magic bytes, never by
 * trusting the client's declared type; storage keys are random so user-supplied names never reach
 * the storage path.
 */
@Service
public class FileService {

    private static final DateTimeFormatter KEY_DATE = DateTimeFormatter.ofPattern("yyyy/MM").withZone(ZoneOffset.UTC);

    private final StoredFileRepository repository;
    private final StorageService storage;
    private final StorageProperties properties;

    public FileService(StoredFileRepository repository, StorageService storage, StorageProperties properties) {
        this.repository = repository;
        this.storage = storage;
        this.properties = properties;
    }

    public record FileAccess(StoredFile file, String url, Instant expiresAt) {
    }

    @Transactional
    public StoredFile upload(MultipartFile upload, FileCategory category) {
        if (upload == null || upload.isEmpty()) {
            throw BusinessException.field("file", "File is required");
        }
        try {
            return store(upload.getBytes(), upload.getOriginalFilename(), category);
        } catch (IOException e) {
            throw new BusinessException("Could not read the uploaded file");
        }
    }

    @Transactional
    public StoredFile store(byte[] content, String originalName, FileCategory category) {
        CurrentUser user = SecurityUtils.current();
        return store(user.companyId(), user.userId(), content, originalName, category);
    }

    @Transactional
    public StoredFile store(Long companyId, Long userId, byte[] content, String originalName, FileCategory category) {
        if (content.length == 0) {
            throw BusinessException.field("file", "File is empty");
        }
        if (content.length > category.maxBytes()) {
            throw new BusinessException(HttpStatus.PAYLOAD_TOO_LARGE,
                    "File exceeds the limit of " + (category.maxBytes() / 1024 / 1024) + " MB");
        }
        String safeName = sanitizeName(originalName);
        String extension = extensionOf(safeName);
        if (!category.kind().extensions.contains(extension)) {
            throw BusinessException.field("file", "File type ." + extension + " is not allowed. Allowed: "
                    + String.join(", ", category.kind().extensions));
        }
        String detected = sniffContentType(content);
        if (detected == null || !category.kind().mimeTypes.contains(detected)) {
            throw BusinessException.field("file", "File content does not match an allowed type");
        }
        String key = "companies/%d/%s/%s/%s.%s".formatted(companyId, category.name().toLowerCase(Locale.ROOT),
                KEY_DATE.format(Instant.now()), UUID.randomUUID(), extension);
        storage.put(key, content, detected);

        StoredFile file = new StoredFile();
        file.setCompanyId(companyId);
        file.setStorageKey(key);
        file.setOriginalName(safeName);
        file.setContentType(detected);
        file.setSizeBytes(content.length);
        file.setSha256(Hashing.sha256Hex(content));
        file.setCategory(category);
        file.setUploadedBy(userId);
        return repository.save(file);
    }

    @Transactional(readOnly = true)
    public StoredFile get(Long id) {
        CurrentUser user = SecurityUtils.current();
        StoredFile file = repository.findByIdAndCompanyId(id, user.companyId())
                .orElseThrow(() -> new NotFoundException("File", id));
        if (file.getCategory() == FileCategory.QUOTATION_PDF && !user.has(PermissionCodes.DOWNLOAD_QUOTATIONS)) {
            throw new org.springframework.security.access.AccessDeniedException("Missing DOWNLOAD_QUOTATIONS");
        }
        return file;
    }

    /** Reads content of a file of the current company, without the permission check (internal use). */
    public byte[] readContent(StoredFile file) {
        return storage.get(file.getStorageKey());
    }

    @Transactional(readOnly = true)
    public FileAccess access(Long id) {
        return access(get(id), Duration.ofMinutes(properties.urlExpiryMinutes()));
    }

    public FileAccess access(StoredFile file, Duration ttl) {
        Instant expires = Instant.now().plus(ttl);
        String url = storage.presignedUrl(file.getStorageKey(), file.getContentType(), file.getOriginalName(), ttl)
                .orElseGet(() -> signedUrl(file.getId(), expires.getEpochSecond()));
        return new FileAccess(file, url, expires);
    }

    /** Short-lived access URL for a file id, or null if the id is null. */
    public String urlOrNull(StoredFile file) {
        return file == null ? null : access(file, Duration.ofMinutes(properties.urlExpiryMinutes())).url();
    }

    // --- signed URLs for storage backends without presigning (local) -----------------------------

    String signedUrl(Long fileId, long expiresEpoch) {
        return "%s/api/v1/files/public/%d?exp=%d&sig=%s".formatted(trimSlash(properties.publicBaseUrl()), fileId,
                expiresEpoch, sign(fileId + ":" + expiresEpoch));
    }

    @Transactional(readOnly = true)
    public StoredFile verifySignedAccess(Long fileId, long expiresEpoch, String signature) {
        if (Instant.now().getEpochSecond() > expiresEpoch) {
            throw new BusinessException(HttpStatus.FORBIDDEN, "Link has expired");
        }
        byte[] expected = sign(fileId + ":" + expiresEpoch).getBytes(StandardCharsets.UTF_8);
        if (signature == null || !MessageDigest.isEqual(expected, signature.getBytes(StandardCharsets.UTF_8))) {
            throw new BusinessException(HttpStatus.FORBIDDEN, "Invalid link");
        }
        return repository.findById(fileId).orElseThrow(() -> new NotFoundException("File", fileId));
    }

    private String sign(String value) {
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(properties.signingSecret().getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
            return HexFormat.of().formatHex(mac.doFinal(value.getBytes(StandardCharsets.UTF_8)));
        } catch (Exception e) {
            throw new IllegalStateException("Cannot sign URL", e);
        }
    }

    private static String trimSlash(String url) {
        return url.endsWith("/") ? url.substring(0, url.length() - 1) : url;
    }

    // --- validation helpers ----------------------------------------------------------------------

    static String sanitizeName(String name) {
        if (name == null || name.isBlank()) {
            return "file";
        }
        String base = name.replace('\\', '/');
        base = base.substring(base.lastIndexOf('/') + 1);
        base = base.replaceAll("[^A-Za-z0-9._ ()-]", "_").trim();
        if (base.length() > 150) {
            String ext = extensionOf(base);
            base = base.substring(0, 140) + "." + ext;
        }
        return base.isEmpty() ? "file" : base;
    }

    static String extensionOf(String name) {
        int dot = name.lastIndexOf('.');
        return dot < 0 ? "" : name.substring(dot + 1).toLowerCase(Locale.ROOT);
    }

    static String sniffContentType(byte[] c) {
        if (c.length >= 8 && (c[0] & 0xFF) == 0x89 && c[1] == 'P' && c[2] == 'N' && c[3] == 'G') {
            return "image/png";
        }
        if (c.length >= 3 && (c[0] & 0xFF) == 0xFF && (c[1] & 0xFF) == 0xD8 && (c[2] & 0xFF) == 0xFF) {
            return "image/jpeg";
        }
        if (c.length >= 12 && c[0] == 'R' && c[1] == 'I' && c[2] == 'F' && c[3] == 'F'
                && c[8] == 'W' && c[9] == 'E' && c[10] == 'B' && c[11] == 'P') {
            return "image/webp";
        }
        if (c.length >= 5 && Arrays.equals(Arrays.copyOf(c, 5), "%PDF-".getBytes(StandardCharsets.US_ASCII))) {
            return "application/pdf";
        }
        return null;
    }
}
