package com.bloodlink.analytics;

import com.bloodlink.analytics.dto.AnalyticsDtos.*;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * Analytics dashboards (api-design §3.9). Data is role-scoped at the service layer
 * in a fuller build; v1 serves platform-level aggregates to authorized roles.
 */
@RestController
@RequestMapping("/api/v1/analytics")
@RequiredArgsConstructor
@Tag(name = "analytics", description = "Executive, inventory, demand/supply, emergency and donor dashboards")
public class AnalyticsController {

    private final AnalyticsService service;

    @GetMapping("/executive")
    @PreAuthorize("hasAnyRole('SUPER_ADMIN','BLOOD_BANK_ADMIN')")
    public ExecutiveAnalytics executive() {
        return service.executive();
    }

    @GetMapping("/inventory")
    @PreAuthorize("hasAnyRole('SUPER_ADMIN','BLOOD_BANK_ADMIN')")
    public InventoryAnalytics inventory() {
        return service.inventory();
    }

    @GetMapping("/demand-supply")
    @PreAuthorize("hasAnyRole('SUPER_ADMIN','BLOOD_BANK_ADMIN','HOSPITAL_ADMIN')")
    public DemandSupplyAnalytics demandSupply(@RequestParam(defaultValue = "weekly") String granularity) {
        return service.demandSupply(granularity);
    }

    @GetMapping("/emergency")
    @PreAuthorize("hasAnyRole('SUPER_ADMIN','EMERGENCY_OPERATOR')")
    public EmergencyAnalytics emergency() {
        return service.emergency();
    }

    @GetMapping("/donor-behavior")
    @PreAuthorize("hasAnyRole('SUPER_ADMIN','BLOOD_BANK_ADMIN')")
    public DonorBehaviorAnalytics donorBehavior() {
        return service.donorBehavior();
    }
}
