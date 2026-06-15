package com.bloodlink.security;

import com.bloodlink.auth.User;
import com.bloodlink.auth.security.JwtService;
import com.bloodlink.common.Enums.Role;
import com.bloodlink.support.AbstractIntegrationTest;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.test.web.servlet.MockMvc;

import java.util.UUID;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Enforces the PRD §5 permissions matrix at the HTTP layer: anonymous requests to
 * protected endpoints are 401, wrong-role requests are 403, and public endpoints are
 * open. This suite is the regression guard for "every endpoint checks authorization".
 */
@AutoConfigureMockMvc
class RbacMatrixTest extends AbstractIntegrationTest {

    @Autowired MockMvc mvc;
    @Autowired JwtService jwtService;

    private String token(Role role) {
        User u = new User();
        u.setId(UUID.randomUUID());
        u.setEmail(role.name().toLowerCase() + "@test.dev");
        u.setRole(role);
        return "Bearer " + jwtService.issueAccessToken(u);
    }

    @Test
    void anonymousCannotReachProtectedEndpoints() throws Exception {
        mvc.perform(get("/api/v1/donors/me")).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/v1/analytics/executive")).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/v1/inventory/summary")).andExpect(status().isUnauthorized());
    }

    @Test
    void publicEndpointsAreOpen() throws Exception {
        mvc.perform(get("/api/v1/public/stats")).andExpect(status().isOk());
        mvc.perform(get("/api/v1/public/compatibility")).andExpect(status().isOk());
    }

    @Test
    void donorCannotReachAdminAnalytics() throws Exception {
        mvc.perform(get("/api/v1/analytics/executive").header("Authorization", token(Role.DONOR)))
                .andExpect(status().isForbidden());
    }

    @Test
    void hospitalAdminCannotManageBankInventory() throws Exception {
        mvc.perform(get("/api/v1/inventory/summary").header("Authorization", token(Role.HOSPITAL_ADMIN)))
                .andExpect(status().isForbidden());
    }

    @Test
    void superAdminReachesExecutiveAnalytics() throws Exception {
        // authorization passes (200); contents are validated elsewhere
        mvc.perform(get("/api/v1/analytics/executive").header("Authorization", token(Role.SUPER_ADMIN)))
                .andExpect(status().isOk());
    }

    @Test
    void emergencyOperatorCannotSeeBankInventorySummary() throws Exception {
        mvc.perform(get("/api/v1/inventory/summary").header("Authorization", token(Role.EMERGENCY_OPERATOR)))
                .andExpect(status().isForbidden());
    }
}
