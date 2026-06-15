package com.bloodlink.auth.security;

import com.bloodlink.auth.User;
import com.bloodlink.common.Enums.Role;
import com.bloodlink.config.SecurityProperties;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.springframework.stereotype.Service;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Date;
import java.util.Optional;
import java.util.UUID;

/**
 * Issues and verifies access tokens. HS256 with a >=64-char secret from the
 * environment; claims: sub (user id), email, role, tenantId.
 * (AD-6 amendment: HS256 instead of RS256 — a single service signs and verifies
 * in v1; switch to RS256 when other services must verify tokens independently.)
 */
@Service
public class JwtService {

    private final SecretKey key;
    private final SecurityProperties props;

    public JwtService(SecurityProperties props) {
        this.props = props;
        this.key = Keys.hmacShaKeyFor(props.jwtSecret().getBytes(StandardCharsets.UTF_8));
    }

    public String issueAccessToken(User user) {
        Instant now = Instant.now();
        UUID tenantId = user.getBloodBankId() != null ? user.getBloodBankId() : user.getHospitalId();
        var builder = Jwts.builder()
                .subject(user.getId().toString())
                .claim("email", user.getEmail())
                .claim("role", user.getRole().name())
                .issuedAt(Date.from(now))
                .expiration(Date.from(now.plus(props.accessTokenTtl())))
                .signWith(key);
        if (tenantId != null) {
            builder.claim("tenantId", tenantId.toString());
        }
        return builder.compact();
    }

    /** Empty when the token is missing, malformed, expired, or has a bad signature. */
    public Optional<AuthPrincipal> verify(String token) {
        try {
            Claims claims = Jwts.parser().verifyWith(key).build()
                    .parseSignedClaims(token).getPayload();
            String tenant = claims.get("tenantId", String.class);
            return Optional.of(new AuthPrincipal(
                    UUID.fromString(claims.getSubject()),
                    claims.get("email", String.class),
                    Role.valueOf(claims.get("role", String.class)),
                    tenant == null ? null : UUID.fromString(tenant)));
        } catch (JwtException | IllegalArgumentException e) {
            return Optional.empty();
        }
    }
}
