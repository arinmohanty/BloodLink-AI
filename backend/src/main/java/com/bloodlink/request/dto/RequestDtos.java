package com.bloodlink.request.dto;

import com.bloodlink.common.BloodGroup;
import com.bloodlink.common.Enums.BloodComponent;
import com.bloodlink.common.Enums.Priority;
import com.bloodlink.common.Enums.RequestOrigin;
import com.bloodlink.common.Enums.RequestStatus;
import com.bloodlink.request.BloodRequest;
import com.bloodlink.request.RequestStatusHistory;
import jakarta.validation.constraints.*;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

public final class RequestDtos {

    private RequestDtos() {}

    public record CreateRequest(
            @NotNull BloodGroup bloodGroup,
            @NotNull BloodComponent component,
            @Min(1) @Max(50) int unitsRequested,
            @NotNull Priority priority,
            @Future Instant neededBy,
            @Size(max = 1000) String notes
    ) {}

    public record PublicEmergencyRequest(
            @NotBlank @Size(max = 200) String requesterName,
            @NotBlank @Pattern(regexp = "^\\+?[0-9]{10,15}$") String requesterPhone,
            @NotBlank @Size(max = 100) String city,
            @NotBlank @Size(max = 200) String hospitalName,
            @NotNull BloodGroup bloodGroup,
            @Min(1) @Max(20) int unitsRequested,
            @Future Instant neededBy
    ) {}

    public record ApproveRequest(@NotEmpty @Size(max = 50) List<UUID> unitIds) {}

    public record RejectRequest(@NotBlank @Size(max = 300) String reason) {}

    public record DistributeRequest(
            @NotEmpty @Size(max = 50) List<UUID> unitIds,
            @Size(max = 500) String handoverNote
    ) {}

    public record TimelineEntry(String fromStatus, String toStatus, String note, Instant at) {
        public static TimelineEntry from(RequestStatusHistory h) {
            return new TimelineEntry(h.getFromStatus(), h.getToStatus(), h.getNote(), h.getCreatedAt());
        }
    }

    public record RequestResponse(
            UUID id,
            String trackingCode,
            RequestOrigin origin,
            UUID hospitalId,
            UUID assignedBloodBankId,
            BloodGroup bloodGroup,
            BloodComponent component,
            int unitsRequested,
            int unitsFulfilled,
            Priority priority,
            RequestStatus status,
            String rejectionReason,
            Instant neededBy,
            String notes,
            Instant createdAt
    ) {
        public static RequestResponse from(BloodRequest r) {
            return new RequestResponse(r.getId(), r.getTrackingCode(), r.getOrigin(),
                    r.getHospitalId(), r.getAssignedBloodBankId(), r.getBloodGroup(),
                    r.getComponent(), r.getUnitsRequested(), r.getUnitsFulfilled(),
                    r.getPriority(), r.getStatus(), r.getRejectionReason(),
                    r.getNeededBy(), r.getNotes(), r.getCreatedAt());
        }
    }

    /** Public tracking view — status only, no parties, no internals. */
    public record PublicTrackingResponse(
            String trackingCode, BloodGroup bloodGroup, int unitsRequested,
            int unitsFulfilled, RequestStatus status, Instant createdAt
    ) {
        public static PublicTrackingResponse from(BloodRequest r) {
            return new PublicTrackingResponse(r.getTrackingCode(), r.getBloodGroup(),
                    r.getUnitsRequested(), r.getUnitsFulfilled(), r.getStatus(), r.getCreatedAt());
        }
    }
}
