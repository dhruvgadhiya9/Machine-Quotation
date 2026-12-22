package com.textilequote.file;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class StorageConfig {

    @Bean
    StorageService storageService(StorageProperties properties) {
        if ("local".equalsIgnoreCase(properties.type())) {
            return new LocalStorageService(properties.localRoot());
        }
        return new S3StorageService(properties.s3());
    }
}
