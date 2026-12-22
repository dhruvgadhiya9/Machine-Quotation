package com.textilequote.file;

import java.time.Duration;
import java.util.Optional;

/** Object storage abstraction: AWS S3 / MinIO in deployed environments, local disk for development and tests. */
public interface StorageService {

    void put(String key, byte[] content, String contentType);

    byte[] get(String key);

    void delete(String key);

    /**
     * A short-lived URL a browser or phone can open directly, if the backend supports presigning
     * (S3). Empty means the caller must use the application's signed download endpoint.
     */
    Optional<String> presignedUrl(String key, String contentType, String downloadName, Duration ttl);
}
