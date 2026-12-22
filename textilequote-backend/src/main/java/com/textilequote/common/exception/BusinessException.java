package com.textilequote.common.exception;

import org.springframework.http.HttpStatus;

/**
 * A rule of the business was violated (invalid state transition, duplicate record, ...).
 */
public class BusinessException extends RuntimeException {

    private final HttpStatus status;
    private final String field;

    public BusinessException(String message) {
        this(HttpStatus.BAD_REQUEST, message, null);
    }

    public BusinessException(HttpStatus status, String message) {
        this(status, message, null);
    }

    public BusinessException(HttpStatus status, String message, String field) {
        super(message);
        this.status = status;
        this.field = field;
    }

    public static BusinessException conflict(String message) {
        return new BusinessException(HttpStatus.CONFLICT, message);
    }

    public static BusinessException field(String field, String message) {
        return new BusinessException(HttpStatus.BAD_REQUEST, message, field);
    }

    public HttpStatus getStatus() {
        return status;
    }

    public String getField() {
        return field;
    }
}
