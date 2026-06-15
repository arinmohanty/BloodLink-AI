package com.bloodlink.auth.security;

import com.bloodlink.common.Enums.Role;

import java.util.UUID;

/**
 * The authenticated identity placed in the SecurityContext by {@link JwtAuthFilter}.
 * tenantId is the blood bank / hospital id for staff roles, null otherwise.
 */
public record AuthPrincipal(UUID userId, String email, Role role, UUID tenantId) {}
