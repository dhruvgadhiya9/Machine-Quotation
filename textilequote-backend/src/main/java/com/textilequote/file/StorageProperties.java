package com.textilequote.file;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "app.storage")
public record StorageProperties(String type, String localRoot, String signingSecret, int urlExpiryMinutes,
                                String publicBaseUrl, S3 s3) {

    public record S3(String bucket, String region, String endpoint, String publicEndpoint, String accessKey,
                     String secretKey, boolean pathStyle) {
    }
}
