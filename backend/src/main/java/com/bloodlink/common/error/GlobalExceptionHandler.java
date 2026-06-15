package com.bloodlink.common.error;

import jakarta.servlet.http.HttpServletRequest;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.AuthenticationException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

import java.net.URI;
import java.util.List;
import java.util.Map;

/**
 * Translates every error into RFC 7807 application/problem+json
 * (api-design.md §2). Unexpected exceptions are logged with the request id
 * and surfaced as an opaque 500 — internals never leak to clients.
 */
@Slf4j
@RestControllerAdvice
public class GlobalExceptionHandler {

    private static final String ERROR_TYPE_BASE = "https://bloodlink.ai/errors/";

    @ExceptionHandler(ApiException.class)
    public ProblemDetail handleApi(ApiException ex, HttpServletRequest req) {
        return problem(ex.getCode(), ex.getMessage(), req);
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ProblemDetail handleValidation(MethodArgumentNotValidException ex, HttpServletRequest req) {
        ProblemDetail pd = problem(ErrorCode.VALIDATION_FAILED, "One or more fields are invalid", req);
        List<Map<String, String>> errors = ex.getBindingResult().getFieldErrors().stream()
                .map(fe -> Map.of("field", fe.getField(),
                        "message", fe.getDefaultMessage() == null ? "invalid" : fe.getDefaultMessage()))
                .toList();
        pd.setProperty("errors", errors);
        return pd;
    }

    @ExceptionHandler(OptimisticLockingFailureException.class)
    public ProblemDetail handleOptimisticLock(OptimisticLockingFailureException ex, HttpServletRequest req) {
        return problem(ErrorCode.UNIT_CONFLICT,
                "The resource was modified concurrently. Refresh and retry.", req);
    }

    @ExceptionHandler(AccessDeniedException.class)
    public ProblemDetail handleAccessDenied(AccessDeniedException ex, HttpServletRequest req) {
        return problem(ErrorCode.ACCESS_DENIED, "You do not have permission to perform this action", req);
    }

    @ExceptionHandler(AuthenticationException.class)
    public ProblemDetail handleAuthentication(AuthenticationException ex, HttpServletRequest req) {
        return problem(ErrorCode.INVALID_CREDENTIALS, "Authentication required", req);
    }

    @ExceptionHandler(Exception.class)
    public ProblemDetail handleUnexpected(Exception ex, HttpServletRequest req) {
        String requestId = requestId(req);
        log.error("Unhandled exception [requestId={}]", requestId, ex);
        ProblemDetail pd = ProblemDetail.forStatus(HttpStatus.INTERNAL_SERVER_ERROR);
        pd.setTitle("Internal server error");
        pd.setDetail("An unexpected error occurred. Reference: " + requestId);
        pd.setProperty("requestId", requestId);
        return pd;
    }

    private ProblemDetail problem(ErrorCode code, String detail, HttpServletRequest req) {
        ProblemDetail pd = ProblemDetail.forStatus(code.status);
        pd.setType(URI.create(ERROR_TYPE_BASE + code.name().toLowerCase().replace('_', '-')));
        pd.setTitle(code.defaultTitle);
        pd.setDetail(detail);
        pd.setProperty("code", code.name());
        pd.setProperty("requestId", requestId(req));
        return pd;
    }

    private String requestId(HttpServletRequest req) {
        String id = req.getHeader("X-Request-Id");
        return id == null ? "n/a" : id;
    }
}
