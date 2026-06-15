package com.bloodlink.common.error;

import org.springframework.http.HttpStatus;

/** Canonical error codes — the catalog from api-design.md §2. */
public enum ErrorCode {
    VALIDATION_FAILED(HttpStatus.BAD_REQUEST, "Validation failed"),
    INVALID_CREDENTIALS(HttpStatus.UNAUTHORIZED, "Email or password is incorrect"),
    TOKEN_EXPIRED(HttpStatus.UNAUTHORIZED, "Token expired"),
    TOKEN_REUSED(HttpStatus.UNAUTHORIZED, "Refresh token reuse detected"),
    EMAIL_NOT_VERIFIED(HttpStatus.UNAUTHORIZED, "Email address not verified"),
    ACCOUNT_LOCKED(HttpStatus.LOCKED, "Account temporarily locked"),
    ACCESS_DENIED(HttpStatus.FORBIDDEN, "Access denied"),
    RESOURCE_NOT_FOUND(HttpStatus.NOT_FOUND, "Resource not found"),
    ILLEGAL_TRANSITION(HttpStatus.CONFLICT, "Illegal state transition"),
    UNIT_CONFLICT(HttpStatus.CONFLICT, "Unit no longer available"),
    DUPLICATE_RESOURCE(HttpStatus.CONFLICT, "Resource already exists"),
    BUSINESS_RULE_VIOLATION(HttpStatus.UNPROCESSABLE_ENTITY, "Business rule violated"),
    RATE_LIMITED(HttpStatus.TOO_MANY_REQUESTS, "Too many requests"),
    AI_UNAVAILABLE(HttpStatus.SERVICE_UNAVAILABLE, "AI service temporarily unavailable");

    public final HttpStatus status;
    public final String defaultTitle;

    ErrorCode(HttpStatus status, String defaultTitle) {
        this.status = status;
        this.defaultTitle = defaultTitle;
    }
}
