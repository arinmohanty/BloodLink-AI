package com.bloodlink.auth;

import com.bloodlink.auth.dto.AuthDtos.*;
import com.bloodlink.auth.security.AuthPrincipal;
import com.bloodlink.common.error.ApiException;
import com.bloodlink.common.error.ErrorCode;
import com.bloodlink.config.SecurityProperties;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseCookie;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.time.Duration;

@RestController
@RequestMapping("/api/v1/auth")
@RequiredArgsConstructor
@Tag(name = "auth", description = "Registration, login, token lifecycle, verification, password reset")
public class AuthController {

    private final AuthService authService;
    private final SecurityProperties props;

    private static final String CHECK_EMAIL_MESSAGE =
            "If the email address is valid, a message has been sent. Please check your inbox.";

    @PostMapping("/register")
    @Operation(summary = "Self-serve donor/patient registration; sends a verification email")
    @ResponseStatus(HttpStatus.CREATED)
    public MessageResponse register(@Valid @RequestBody RegisterRequest request) {
        try {
            authService.register(request);
        } catch (ApiException e) {
            // Anti-enumeration: duplicate email looks identical to success from outside;
            // the existing owner is implicitly informed via the absent verification mail.
            if (e.getCode() != ErrorCode.DUPLICATE_RESOURCE) throw e;
        }
        return new MessageResponse(CHECK_EMAIL_MESSAGE);
    }

    @PostMapping("/login")
    public ResponseEntity<TokenResponse> login(@Valid @RequestBody LoginRequest request,
                                               HttpServletRequest http) {
        AuthService.AuthResult result = authService.login(request, http);
        return withRefreshCookie(result);
    }

    @PostMapping("/refresh")
    @Operation(summary = "Rotate the refresh token (cookie) and issue a new access token")
    public ResponseEntity<TokenResponse> refresh(
            @CookieValue(name = "${bloodlink.security.refresh-cookie-name}", required = false) String refreshToken,
            HttpServletRequest http) {
        if (refreshToken == null) {
            throw new ApiException(ErrorCode.TOKEN_EXPIRED, "No session. Sign in.");
        }
        AuthService.AuthResult result = authService.refresh(refreshToken, http);
        return withRefreshCookie(result);
    }

    @PostMapping("/logout")
    public ResponseEntity<MessageResponse> logout(
            @CookieValue(name = "${bloodlink.security.refresh-cookie-name}", required = false) String refreshToken,
            HttpServletRequest http) {
        authService.logout(refreshToken, http);
        return ResponseEntity.ok()
                .header(HttpHeaders.SET_COOKIE, expiredRefreshCookie().toString())
                .body(new MessageResponse("Signed out"));
    }

    @PostMapping("/verify-email")
    public MessageResponse verifyEmail(@Valid @RequestBody VerifyEmailRequest request) {
        authService.verifyEmail(request.token());
        return new MessageResponse("Email verified. You can sign in now.");
    }

    @PostMapping("/resend-verification")
    public MessageResponse resendVerification(@Valid @RequestBody ResendVerificationRequest request) {
        authService.resendVerification(request.email());
        return new MessageResponse(CHECK_EMAIL_MESSAGE);
    }

    @PostMapping("/forgot-password")
    public MessageResponse forgotPassword(@Valid @RequestBody ForgotPasswordRequest request) {
        authService.forgotPassword(request.email());
        return new MessageResponse(CHECK_EMAIL_MESSAGE);
    }

    @PostMapping("/reset-password")
    public MessageResponse resetPassword(@Valid @RequestBody ResetPasswordRequest request,
                                         HttpServletRequest http) {
        authService.resetPassword(request, http);
        return new MessageResponse("Password updated. All sessions were signed out — sign in again.");
    }

    @GetMapping("/me")
    public MeResponse me(@AuthenticationPrincipal AuthPrincipal principal) {
        if (principal == null) {
            throw new ApiException(ErrorCode.INVALID_CREDENTIALS, "Authentication required");
        }
        var user = authService.getUser(principal.userId());
        return new MeResponse(principal.userId(), principal.email(), user.getFullName(),
                principal.role(), principal.tenantId());
    }

    // ------------------------------------------------------------------ cookie helpers

    private ResponseEntity<TokenResponse> withRefreshCookie(AuthService.AuthResult result) {
        ResponseCookie cookie = ResponseCookie.from(props.refreshCookieName(), result.rawRefreshToken())
                .httpOnly(true)
                .secure(props.cookieSecure())
                .sameSite("Strict")
                .path("/api/v1/auth")           // never sent to non-auth endpoints
                .maxAge(props.refreshTokenTtl())
                .build();
        return ResponseEntity.ok()
                .header(HttpHeaders.SET_COOKIE, cookie.toString())
                .body(TokenResponse.bearer(result.accessToken(), result.expiresInSeconds()));
    }

    private ResponseCookie expiredRefreshCookie() {
        return ResponseCookie.from(props.refreshCookieName(), "")
                .httpOnly(true)
                .secure(props.cookieSecure())
                .sameSite("Strict")
                .path("/api/v1/auth")
                .maxAge(Duration.ZERO)
                .build();
    }
}
