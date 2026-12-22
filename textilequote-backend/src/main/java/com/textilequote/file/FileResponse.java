package com.textilequote.file;

import java.time.Instant;

public record FileResponse(Long id, String originalName, String contentType, long sizeBytes, String sha256,
                           FileCategory category, Instant createdAt, String url, Instant urlExpiresAt) {

    public static FileResponse of(FileService.FileAccess access) {
        StoredFile f = access.file();
        return new FileResponse(f.getId(), f.getOriginalName(), f.getContentType(), f.getSizeBytes(), f.getSha256(),
                f.getCategory(), f.getCreatedAt(), access.url(), access.expiresAt());
    }
}
