package com.bloodlink.auth.dto;

import com.bloodlink.common.BloodGroup;
import com.bloodlink.common.Enums.Role;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;

import java.time.LocalDate;
import java.util.UUID;

/** Request/response records for the auth module (api-design.md §3.1). */
public final class AuthDtos {

    private AuthDtos() {}

    public enum RegisterRole { DONOR, PATIENT }   // only self-serve roles; admins are onboarded

    public record DonorProfileDto(
            @NotNull BloodGroup bloodGroup,
            @NotNull @Past LocalDate dateOfBirth,
            @NotBlank @Pattern(regexp = "MALE|FEMALE|OTHER") String gender,
            @DecimalMin("30") @DecimalMax("250") Double weightKg,
            @Size(max = 100) String city,
            @Size(max = 100) String district,
            @Size(max = 100) String state,
            Double latitude,
            Double longitude,
            Boolean alertConsent,
            @Min(1) @Max(200) Integer alertRadiusKm
    ) {}

    public record RegisterRequest(
            @NotBlank @Email @Size(max = 254) String email,
            // >=10 chars with upper, lower, digit (PRD US-1.1); 72 = BCrypt input cap
            @NotBlank @Pattern(regexp = "^(?=.*[a-z])(?=.*[A-Z])(?=.*\\d).{10,72}$",
                    message = "must be 10-72 chars with upper, lower and digit") String password,
            @NotBlank @Size(max = 200) String fullName,
            @Pattern(regexp = "^\\+?[0-9]{10,15}$", message = "must be a valid phone number") String phone,
            @NotNull RegisterRole role,
            @Valid DonorProfileDto donorProfile
    ) {}

    public record LoginRequest(
            @NotBlank @Email String email,
            @NotBlank String password
    ) {}

    public record TokenResponse(String accessToken, String tokenType, long expiresInSeconds) {
        public static TokenResponse bearer(String token, long expiresInSeconds) {
            return new TokenResponse(token, "Bearer", expiresInSeconds);
        }
    }

    public record MeResponse(UUID userId, String email, String fullName, Role role, UUID tenantId) {}

    public record VerifyEmailRequest(@NotBlank String token) {}

    public record ResendVerificationRequest(@NotBlank @Email String email) {}

    public record ForgotPasswordRequest(@NotBlank @Email String email) {}

    public record ResetPasswordRequest(
            @NotBlank String token,
            @NotBlank @Pattern(regexp = "^(?=.*[a-z])(?=.*[A-Z])(?=.*\\d).{10,72}$",
                    message = "must be 10-72 chars with upper, lower and digit") String newPassword
    ) {}

    public record MessageResponse(String message) {}
}
