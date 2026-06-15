package com.bloodlink.auth;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

public final class AuthRepositories {

    private AuthRepositories() {}

    @Repository
    public interface UserRepository extends JpaRepository<User, UUID> {
        Optional<User> findByEmailIgnoreCase(String email);
        boolean existsByEmailIgnoreCase(String email);
        java.util.List<User> findByRole(com.bloodlink.common.Enums.Role role);
        java.util.List<User> findByHospitalId(UUID hospitalId);
        java.util.List<User> findByBloodBankId(UUID bloodBankId);
    }

    @Repository
    public interface RefreshTokenRepository extends JpaRepository<RefreshToken, UUID> {
        Optional<RefreshToken> findByTokenHash(String tokenHash);

        @Modifying
        @Query("update RefreshToken t set t.revokedAt = :now where t.familyId = :familyId and t.revokedAt is null")
        int revokeFamily(@Param("familyId") UUID familyId, @Param("now") Instant now);

        @Modifying
        @Query("update RefreshToken t set t.revokedAt = :now where t.userId = :userId and t.revokedAt is null")
        int revokeAllForUser(@Param("userId") UUID userId, @Param("now") Instant now);
    }

    @Repository
    public interface VerificationTokenRepository extends JpaRepository<VerificationToken, UUID> {
        Optional<VerificationToken> findByTokenHashAndType(String tokenHash, VerificationToken.Type type);
    }
}
