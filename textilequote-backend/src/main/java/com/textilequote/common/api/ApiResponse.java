package com.textilequote.common.api;

import java.time.Instant;
import java.util.List;

/**
 * Consistent response envelope for every API endpoint.
 */
public record ApiResponse<T>(boolean success, T data, String message, List<FieldError> errors, Instant timestamp) {

    public record FieldError(String field, String message) {
    }

    public static <T> ApiResponse<T> ok(T data) {
        return new ApiResponse<>(true, data, null, null, Instant.now());
    }

    public static <T> ApiResponse<T> ok(T data, String message) {
        return new ApiResponse<>(true, data, message, null, Instant.now());
    }

    public static <T> ApiResponse<T> error(String message, List<FieldError> errors) {
        return new ApiResponse<>(false, null, message, errors, Instant.now());
    }
}
