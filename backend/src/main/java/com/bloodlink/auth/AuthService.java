package com.bloodlink.auth;

import com.bloodlink.audit.SecurityEvent;
import com.bloodlink.audit.SecurityEventService;
import com.bloodlink.auth.AuthRepositories.RefreshTokenRepository;
import com.bloodlink.auth.AuthRepositories.UserRepository;
import com.bloodlink.auth.AuthRepositories.VerificationTokenRepository;
import com.bloodlink.auth.dto.AuthDtos.*;
import com.bloodlink.auth.security.JwtService;
import com.bloodlink.auth.security.TokenHasher;
import com.bloodlink.common.Enums.Role;
import com.bloodlink.common.Enums.UserStatus;
import com.bloodlink.common.error.ApiException;
import com.bloodlink.common.error.ErrorCode;
import com.bloodlink.config.SecurityProperties;
import com.bloodlink.donor.Donor;
import com.bloodlink.donor.DonorRepositories.DonorRepository;
import com.bloodlink.donor.DonorRepositories.PatientRepository;
import com.bloodlink.donor.Patient;
import com.bloodlink.notification.MailService;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.time.Instant;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class AuthService {

    private static final Duration EMAIL_VERIFY_TTL = Duration.ofHours(24);
    private static final Duration PASSWORD_RESET_TTL = Duration.ofHours(1);

    private final UserRepository users;
    private final RefreshTokenRepository refreshTokens;
    private final VerificationTokenRepository verificationTokens;
    private final DonorRepository donors;
    private final PatientRepository patients;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;
    private final MailService mailService;
    private final SecurityEventService securityEvents;
    private final SecurityProperties props;

    /** Result of login/refresh: access token for the body, raw refresh token for the cookie. */
    public record AuthResult(String accessToken, String rawRefreshToken, long expiresInSeconds) {}

    // ------------------------------------------------------------------ register

    @Transactional
    public void register(RegisterRequest request) {
        if (users.existsByEmailIgnoreCase(request.email())) {
            // Uniform outward behavior (no enumeration) is preserved by the controller,
            // which returns the same "check your email" message on this exception path.
            throw ApiException.duplicate("An account could not be created with this email");
        }
        if (request.role() == RegisterRole.DONOR && request.donorProfile() == null) {
            throw ApiException.businessRule("Donor registration requires a donor profile");
        }

        User user = new User();
        user.setEmail(request.email().toLowerCase());
        user.setPasswordHash(passwordEncoder.encode(request.password()));
        user.setFullName(request.fullName());
        user.setPhone(request.phone());
        user.setRole(request.role() == RegisterRole.DONOR ? Role.DONOR : Role.PATIENT);
        user.setStatus(UserStatus.UNVERIFIED);
        users.save(user);

        if (request.role() == RegisterRole.DONOR) {
            var p = request.donorProfile();
            Donor donor = new Donor();
            donor.setUserId(user.getId());
            donor.setBloodGroup(p.bloodGroup());
            donor.setDateOfBirth(p.dateOfBirth());
            donor.setGender(p.gender());
            donor.setWeightKg(p.weightKg());
            donor.setCity(p.city());
            donor.setDistrict(p.district());
            donor.setState(p.state());
            donor.setLatitude(p.latitude());
            donor.setLongitude(p.longitude());
            if (p.alertConsent() != null) donor.setAlertConsent(p.alertConsent());
            if (p.alertRadiusKm() != null) donor.setAlertRadiusKm(p.alertRadiusKm());
            donors.save(donor);
        } else {
            Patient patient = new Patient();
            patient.setUserId(user.getId());
            patients.save(patient);
        }

        issueVerificationEmail(user);
    }

    @Transactional
    public void resendVerification(String email) {
        users.findByEmailIgnoreCase(email)
                .filter(u -> u.getStatus() == UserStatus.UNVERIFIED)
                .ifPresent(this::issueVerificationEmail);
        // Always silent success outward — no account enumeration.
    }

    @Transactional
    public void verifyEmail(String rawToken) {
        VerificationToken token = verificationTokens
                .findByTokenHashAndType(TokenHasher.sha256(rawToken), VerificationToken.Type.EMAIL_VERIFY)
                .filter(VerificationToken::isUsable)
                .orElseThrow(() -> new ApiException(ErrorCode.TOKEN_EXPIRED,
                        "Verification link is invalid or expired. Request a new one."));
        token.setUsedAt(Instant.now());

        User user = users.findById(token.getUserId()).orElseThrow(() -> ApiException.notFound("User"));
        if (user.getStatus() == UserStatus.UNVERIFIED) {
            user.setStatus(UserStatus.ACTIVE);
            user.setEmailVerifiedAt(Instant.now());
        }
    }

    private void issueVerificationEmail(User user) {
        String raw = TokenHasher.newToken();
        VerificationToken token = new VerificationToken();
        token.setUserId(user.getId());
        token.setTokenHash(TokenHasher.sha256(raw));
        token.setType(VerificationToken.Type.EMAIL_VERIFY);
        token.setExpiresAt(Instant.now().plus(EMAIL_VERIFY_TTL));
        verificationTokens.save(token);
        mailService.sendVerificationEmail(user.getEmail(), raw);
    }

    // ------------------------------------------------------------------ login

    @Transactional
    public AuthResult login(LoginRequest request, HttpServletRequest http) {
        User user = users.findByEmailIgnoreCase(request.email()).orElse(null);

        if (user == null) {
            securityEvents.record(SecurityEvent.Type.LOGIN_FAILURE, null, request.email(), http);
            throw new ApiException(ErrorCode.INVALID_CREDENTIALS, "Email or password is incorrect");
        }
        if (user.isLockedNow()) {
            throw new ApiException(ErrorCode.ACCOUNT_LOCKED,
                    "Too many failed attempts. Try again in a few minutes.");
        }
        if (!passwordEncoder.matches(request.password(), user.getPasswordHash())) {
            registerFailedAttempt(user, http);
            throw new ApiException(ErrorCode.INVALID_CREDENTIALS, "Email or password is incorrect");
        }
        if (user.getStatus() == UserStatus.UNVERIFIED) {
            throw new ApiException(ErrorCode.EMAIL_NOT_VERIFIED,
                    "Verify your email address before signing in");
        }
        if (user.getStatus() == UserStatus.DEACTIVATED) {
            // Indistinguishable from a wrong password on purpose.
            throw new ApiException(ErrorCode.INVALID_CREDENTIALS, "Email or password is incorrect");
        }

        user.setFailedLoginAttempts(0);
        user.setLockedUntil(null);
        securityEvents.record(SecurityEvent.Type.LOGIN_SUCCESS, user.getId(), user.getEmail(), http);
        return issueTokenPair(user, UUID.randomUUID());   // new rotation family per login
    }

    private void registerFailedAttempt(User user, HttpServletRequest http) {
        int attempts = user.getFailedLoginAttempts() + 1;
        user.setFailedLoginAttempts(attempts);
        if (attempts >= props.maxFailedLogins()) {
            user.setLockedUntil(Instant.now().plus(props.lockoutDuration()));
            user.setFailedLoginAttempts(0);
            securityEvents.record(SecurityEvent.Type.LOCKOUT, user.getId(), user.getEmail(), http);
            mailService.sendAccountLockedEmail(user.getEmail());
        } else {
            securityEvents.record(SecurityEvent.Type.LOGIN_FAILURE, user.getId(), user.getEmail(), http);
        }
    }

    // ------------------------------------------------------------------ refresh rotation

    @Transactional
    public AuthResult refresh(String rawRefreshToken, HttpServletRequest http) {
        RefreshToken stored = refreshTokens.findByTokenHash(TokenHasher.sha256(rawRefreshToken))
                .orElseThrow(() -> new ApiException(ErrorCode.TOKEN_EXPIRED, "Session expired. Sign in again."));

        if (stored.getRotatedAt() != null) {
            // Reuse of an already-rotated token: assume theft, kill the whole family (US-1.3).
            refreshTokens.revokeFamily(stored.getFamilyId(), Instant.now());
            securityEvents.record(SecurityEvent.Type.TOKEN_REUSE, stored.getUserId(), null, http);
            throw new ApiException(ErrorCode.TOKEN_REUSED, "Session invalidated for security. Sign in again.");
        }
        if (!stored.isActive()) {
            throw new ApiException(ErrorCode.TOKEN_EXPIRED, "Session expired. Sign in again.");
        }

        User user = users.findById(stored.getUserId()).orElseThrow(() -> ApiException.notFound("User"));
        if (user.getStatus() != UserStatus.ACTIVE) {
            throw new ApiException(ErrorCode.TOKEN_EXPIRED, "Session expired. Sign in again.");
        }

        stored.setRotatedAt(Instant.now());
        return issueTokenPair(user, stored.getFamilyId());
    }

    @Transactional
    public void logout(String rawRefreshToken, HttpServletRequest http) {
        if (rawRefreshToken == null) return;
        refreshTokens.findByTokenHash(TokenHasher.sha256(rawRefreshToken)).ifPresent(stored -> {
            refreshTokens.revokeFamily(stored.getFamilyId(), Instant.now());
            securityEvents.record(SecurityEvent.Type.LOGOUT, stored.getUserId(), null, http);
        });
    }

    private AuthResult issueTokenPair(User user, UUID familyId) {
        String rawRefresh = TokenHasher.newToken();
        RefreshToken refresh = new RefreshToken();
        refresh.setUserId(user.getId());
        refresh.setTokenHash(TokenHasher.sha256(rawRefresh));
        refresh.setFamilyId(familyId);
        refresh.setExpiresAt(Instant.now().plus(props.refreshTokenTtl()));
        refreshTokens.save(refresh);

        String access = jwtService.issueAccessToken(user);
        return new AuthResult(access, rawRefresh, props.accessTokenTtl().toSeconds());
    }

    @Transactional(readOnly = true)
    public User getUser(UUID userId) {
        return users.findById(userId).orElseThrow(() -> ApiException.notFound("User"));
    }

    // ------------------------------------------------------------------ password reset

    @Transactional
    public void forgotPassword(String email) {
        users.findByEmailIgnoreCase(email)
                .filter(u -> u.getStatus() == UserStatus.ACTIVE || u.getStatus() == UserStatus.LOCKED)
                .ifPresent(user -> {
                    String raw = TokenHasher.newToken();
                    VerificationToken token = new VerificationToken();
                    token.setUserId(user.getId());
                    token.setTokenHash(TokenHasher.sha256(raw));
                    token.setType(VerificationToken.Type.PASSWORD_RESET);
                    token.setExpiresAt(Instant.now().plus(PASSWORD_RESET_TTL));
                    verificationTokens.save(token);
                    mailService.sendPasswordResetEmail(user.getEmail(), raw);
                });
        // Uniform outward response regardless of account existence.
    }

    @Transactional
    public void resetPassword(ResetPasswordRequest request, HttpServletRequest http) {
        VerificationToken token = verificationTokens
                .findByTokenHashAndType(TokenHasher.sha256(request.token()), VerificationToken.Type.PASSWORD_RESET)
                .filter(VerificationToken::isUsable)
                .orElseThrow(() -> new ApiException(ErrorCode.TOKEN_EXPIRED,
                        "Reset link is invalid or expired. Request a new one."));
        token.setUsedAt(Instant.now());

        User user = users.findById(token.getUserId()).orElseThrow(() -> ApiException.notFound("User"));
        user.setPasswordHash(passwordEncoder.encode(request.newPassword()));
        user.setFailedLoginAttempts(0);
        user.setLockedUntil(null);

        // All sessions die with the password (US-1.4).
        refreshTokens.revokeAllForUser(user.getId(), Instant.now());
        securityEvents.record(SecurityEvent.Type.PASSWORD_RESET, user.getId(), user.getEmail(), http);
    }
}
