package com.bloodlink.request;

import com.bloodlink.auth.security.AuthPrincipal;
import com.bloodlink.common.Enums.RequestStatus;
import com.bloodlink.common.Enums.Role;
import com.bloodlink.common.error.ApiException;
import com.bloodlink.common.error.ErrorCode;
import com.bloodlink.common.web.PageResponse;
import com.bloodlink.request.RequestRepositories.BloodRequestRepository;
import com.bloodlink.request.dto.RequestDtos.*;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/blood-requests")
@RequiredArgsConstructor
@Tag(name = "requests", description = "Blood request lifecycle")
public class RequestController {

    private final RequestService service;
    private final BloodRequestRepository requests;

    @PostMapping
    @PreAuthorize("hasAnyRole('HOSPITAL_ADMIN','EMERGENCY_OPERATOR')")
    @ResponseStatus(HttpStatus.CREATED)
    public RequestResponse create(@AuthenticationPrincipal AuthPrincipal principal,
                                  @Valid @RequestBody CreateRequest request) {
        if (principal.role() == Role.HOSPITAL_ADMIN) {
            if (principal.tenantId() == null) {
                throw ApiException.businessRule("User is not linked to a hospital");
            }
            return RequestResponse.from(
                    service.createForHospital(principal.tenantId(), principal.userId(), request));
        }
        return RequestResponse.from(service.createForOperator(
                principal.userId(), request, null, null, null, null));
    }

    @GetMapping
    @PreAuthorize("hasAnyRole('HOSPITAL_ADMIN','BLOOD_BANK_ADMIN','EMERGENCY_OPERATOR','SUPER_ADMIN')")
    public PageResponse<RequestResponse> list(@AuthenticationPrincipal AuthPrincipal principal,
                                              @RequestParam(required = false) RequestStatus status,
                                              @RequestParam(defaultValue = "0") int page,
                                              @RequestParam(defaultValue = "20") int size) {
        var pageable = PageRequest.of(page, Math.min(size, 100));
        // Scoped listing per role (api-design §3.5).
        var result = switch (principal.role()) {
            case HOSPITAL_ADMIN -> requests.findByHospitalIdOrderByCreatedAtDesc(principal.tenantId(), pageable);
            case BLOOD_BANK_ADMIN -> requests.bankInbox(principal.tenantId(), status, pageable);
            default -> requests.findAll(pageable);   // operators & super admin
        };
        return PageResponse.from(result, RequestResponse::from);
    }

    @GetMapping("/{id}")
    @PreAuthorize("hasAnyRole('HOSPITAL_ADMIN','BLOOD_BANK_ADMIN','EMERGENCY_OPERATOR','SUPER_ADMIN')")
    public RequestResponse get(@AuthenticationPrincipal AuthPrincipal principal, @PathVariable UUID id) {
        return RequestResponse.from(visibleTo(principal, id));
    }

    @GetMapping("/{id}/timeline")
    @PreAuthorize("hasAnyRole('HOSPITAL_ADMIN','BLOOD_BANK_ADMIN','EMERGENCY_OPERATOR','SUPER_ADMIN')")
    public List<TimelineEntry> timeline(@AuthenticationPrincipal AuthPrincipal principal,
                                        @PathVariable UUID id) {
        visibleTo(principal, id);
        return service.timeline(id);
    }

    @PostMapping("/{id}/approve")
    @PreAuthorize("hasRole('BLOOD_BANK_ADMIN')")
    public RequestResponse approve(@AuthenticationPrincipal AuthPrincipal principal,
                                   @PathVariable UUID id,
                                   @Valid @RequestBody ApproveRequest request) {
        return RequestResponse.from(
                service.approve(principal.tenantId(), principal.userId(), id, request));
    }

    @PostMapping("/{id}/reject")
    @PreAuthorize("hasRole('BLOOD_BANK_ADMIN')")
    public RequestResponse reject(@AuthenticationPrincipal AuthPrincipal principal,
                                  @PathVariable UUID id,
                                  @Valid @RequestBody RejectRequest request) {
        return RequestResponse.from(
                service.reject(principal.tenantId(), principal.userId(), id, request.reason()));
    }

    @PostMapping("/{id}/distribute")
    @PreAuthorize("hasRole('BLOOD_BANK_ADMIN')")
    public RequestResponse distribute(@AuthenticationPrincipal AuthPrincipal principal,
                                      @PathVariable UUID id,
                                      @Valid @RequestBody DistributeRequest request) {
        return RequestResponse.from(
                service.distribute(principal.tenantId(), principal.userId(), id, request));
    }

    @PostMapping("/{id}/cancel")
    @PreAuthorize("hasAnyRole('HOSPITAL_ADMIN','EMERGENCY_OPERATOR')")
    public RequestResponse cancel(@AuthenticationPrincipal AuthPrincipal principal,
                                  @PathVariable UUID id) {
        BloodRequest request = visibleTo(principal, id);
        if (principal.role() == Role.HOSPITAL_ADMIN
                && !principal.tenantId().equals(request.getHospitalId())) {
            throw new ApiException(ErrorCode.ACCESS_DENIED, "Not your request");
        }
        return RequestResponse.from(service.cancel(principal.userId(), id));
    }

    /** Tenant scoping: a request outside the caller's scope is a plain 404 (no existence leak). */
    private BloodRequest visibleTo(AuthPrincipal principal, UUID id) {
        BloodRequest request = service.get(id);
        boolean visible = switch (principal.role()) {
            case HOSPITAL_ADMIN -> principal.tenantId() != null
                    && principal.tenantId().equals(request.getHospitalId());
            case BLOOD_BANK_ADMIN -> request.getAssignedBloodBankId() == null
                    || principal.tenantId().equals(request.getAssignedBloodBankId());
            case EMERGENCY_OPERATOR, SUPER_ADMIN -> true;
            default -> false;
        };
        if (!visible) {
            throw ApiException.notFound("Request");
        }
        return request;
    }
}
