package com.bloodlink.common.error;

import lombok.Getter;

/** Base for all expected application errors; maps 1:1 onto a problem-detail response. */
@Getter
public class ApiException extends RuntimeException {

    private final ErrorCode code;

    public ApiException(ErrorCode code, String detail) {
        super(detail);
        this.code = code;
    }

    public static ApiException notFound(String what) {
        return new ApiException(ErrorCode.RESOURCE_NOT_FOUND, what + " not found");
    }

    public static ApiException duplicate(String detail) {
        return new ApiException(ErrorCode.DUPLICATE_RESOURCE, detail);
    }

    public static ApiException businessRule(String detail) {
        return new ApiException(ErrorCode.BUSINESS_RULE_VIOLATION, detail);
    }

    public static ApiException illegalTransition(String detail) {
        return new ApiException(ErrorCode.ILLEGAL_TRANSITION, detail);
    }
}
