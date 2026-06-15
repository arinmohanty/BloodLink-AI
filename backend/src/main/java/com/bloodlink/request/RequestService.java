package com.bloodlink.request;

import com.bloodlink.audit.AuditService;
import com.bloodlink.auth.AuthRepositories.UserRepository;
import com.bloodlink.bloodbank.BloodUnit;
import com.bloodlink.bloodbank.InventoryService;
import com.bloodlink.common.Enums.Priority;
import com.bloodlink.common.Enums.RequestOrigin;
import com.bloodlink.common.Enums.RequestStatus;
import com.bloodlink.common.Enums.Role;
import com.bloodlink.common.error.ApiException;
import com.bloodlink.notification.Notification;
import com.bloodlink.notification.NotificationService;
import com.bloodlink.request.RequestRepositories.BloodRequestRepository;
import com.bloodlink.request.RequestRepositories.RequestStatusHistoryRepository;
import com.bloodlink.request.RequestRepositories.UnitReservationRepository;
import com.bloodlink.request.dto.RequestDtos.*;
import com.bloodlink.ws.WsPublisher;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.security.SecureRandom;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class RequestService {

    // No 0/O/1/I — tracking codes get read out over the phone.
    private static final char[] CODE_ALPHABET = "23456789ABCDEFGHJKLMNPQRSTUVWXYZ".toCharArray();
    private static final SecureRandom RANDOM = new SecureRandom();

    private final BloodRequestRepository requests;
    private final RequestStatusHistoryRepository history;
    private final UnitReservationRepository reservations;
    private final InventoryService inventory;
    private final NotificationService notifications;
    private final UserRepository users;
    private final AuditService audit;
    private final WsPublisher ws;

    // ------------------------------------------------------------ create

    @Transactional
    public BloodRequest createForHospital(UUID hospitalId, UUID createdBy, CreateRequest req) {
        BloodRequest request = base(req.bloodGroup(), req.component(), req.unitsRequested(),
                req.priority(), req.neededBy());
        request.setOrigin(RequestOrigin.HOSPITAL);
        request.setHospitalId(hospitalId);
        request.setNotes(req.notes());
        request.setCreatedBy(createdBy);
        return persistNew(request);
    }

    @Transactional
    public BloodRequest createForOperator(UUID createdBy, CreateRequest req,
                                          String requesterName, String requesterPhone, String city,
                                          String hospitalName) {
        BloodRequest request = base(req.bloodGroup(), req.component(), req.unitsRequested(),
                req.priority(), req.neededBy());
        request.setOrigin(RequestOrigin.OPERATOR);
        request.setRequesterName(requesterName);
        request.setRequesterPhone(requesterPhone);
        request.setRequesterCity(city);
        request.setRequesterHospitalName(hospitalName);
        request.setNotes(req.notes());
        request.setCreatedBy(createdBy);
        return persistNew(request);
    }

    @Transactional
    public BloodRequest createPublic(PublicEmergencyRequest req) {
        BloodRequest request = base(req.bloodGroup(),
                com.bloodlink.common.Enums.BloodComponent.WHOLE_BLOOD,
                req.unitsRequested(), Priority.CRITICAL, req.neededBy());
        request.setOrigin(RequestOrigin.PUBLIC);
        request.setRequesterName(req.requesterName());
        request.setRequesterPhone(req.requesterPhone());
        request.setRequesterCity(req.city());
        request.setRequesterHospitalName(req.hospitalName());
        return persistNew(request);
    }

    private BloodRequest base(com.bloodlink.common.BloodGroup group,
                              com.bloodlink.common.Enums.BloodComponent component,
                              int units, Priority priority, Instant neededBy) {
        BloodRequest request = new BloodRequest();
        request.setTrackingCode(newTrackingCode());
        request.setBloodGroup(group);
        request.setComponent(component);
        request.setUnitsRequested(units);
        request.setPriority(priority);
        request.setNeededBy(neededBy);
        return request;
    }

    private BloodRequest persistNew(BloodRequest request) {
        requests.save(request);
        recordHistory(request, null, RequestStatus.PENDING, request.getCreatedBy(), null);
        audit.record("REQUEST_CREATED", "BloodRequest", request.getId().toString(),
                null, Map.of("trackingCode", request.getTrackingCode(),
                        "group", request.getBloodGroup().code(),
                        "priority", request.getPriority().name()));

        // CRITICAL requests enter the emergency pipeline immediately (US-5.4):
        // every operator is notified inside this same transaction.
        if (request.getPriority() == Priority.CRITICAL) {
            for (var operator : users.findByRole(Role.EMERGENCY_OPERATOR)) {
                notifications.notifyUser(operator.getId(), Notification.Type.EMERGENCY_ALERT,
                        "CRITICAL: " + request.getUnitsRequested() + "u "
                                + request.getBloodGroup().code(),
                        "New critical request " + request.getTrackingCode()
                                + (request.getRequesterCity() != null ? " in " + request.getRequesterCity() : ""),
                        "/emergency", "BloodRequest", request.getId());
            }
            ws.emergencyBoard(boardEvent(request, "CREATED"));
        }
        publishUpdate(request);
        return request;
    }

    // ------------------------------------------------------------ bank actions

    @Transactional
    public BloodRequest approve(UUID bankId, UUID actor, UUID requestId, ApproveRequest req) {
        BloodRequest request = requests.findById(requestId)
                .orElseThrow(() -> ApiException.notFound("Request"));
        if (request.getAssignedBloodBankId() != null && !request.getAssignedBloodBankId().equals(bankId)) {
            throw ApiException.businessRule("Request is already assigned to another blood bank");
        }
        if (req.unitIds().size() > request.getUnitsRequested()) {
            throw ApiException.businessRule("Cannot reserve more units than requested");
        }

        // Optimistic-locked transition AVAILABLE -> RESERVED; 409 on concurrent grab.
        List<BloodUnit> reserved = inventory.reserveUnits(bankId, req.unitIds(),
                request.getBloodGroup(), request.getComponent());
        for (BloodUnit unit : reserved) {
            UnitReservation reservation = new UnitReservation();
            reservation.setUnitId(unit.getId());
            reservation.setRequestId(requestId);
            reservation.setReservedBy(actor);
            reservations.save(reservation);
        }

        RequestStatus from = request.transitionTo(RequestStatus.APPROVED);
        request.setAssignedBloodBankId(bankId);
        recordHistory(request, from, RequestStatus.APPROVED, actor,
                reserved.size() + " unit(s) reserved");
        audit.record("REQUEST_APPROVED", "BloodRequest", requestId.toString(),
                Map.of("status", from.name()),
                Map.of("status", "APPROVED", "reservedUnits", reserved.size()));
        notifyRequester(request, "Request " + request.getTrackingCode() + " approved",
                reserved.size() + " unit(s) reserved for you");
        publishUpdate(request);
        ws.inventoryUpdate(bankId, Map.of("event", "UNITS_RESERVED", "count", reserved.size()));
        return request;
    }

    @Transactional
    public BloodRequest reject(UUID bankId, UUID actor, UUID requestId, String reason) {
        BloodRequest request = requests.findById(requestId)
                .orElseThrow(() -> ApiException.notFound("Request"));
        RequestStatus from = request.transitionTo(RequestStatus.REJECTED);
        request.setAssignedBloodBankId(bankId);
        request.setRejectionReason(reason);
        recordHistory(request, from, RequestStatus.REJECTED, actor, reason);
        audit.record("REQUEST_REJECTED", "BloodRequest", requestId.toString(),
                Map.of("status", from.name()), Map.of("status", "REJECTED", "reason", reason));
        notifyRequester(request, "Request " + request.getTrackingCode() + " could not be fulfilled",
                "Reason: " + reason + ". It remains visible to other blood banks.");
        publishUpdate(request);
        return request;
    }

    @Transactional
    public BloodRequest distribute(UUID bankId, UUID actor, UUID requestId, DistributeRequest req) {
        BloodRequest request = requests.findById(requestId)
                .orElseThrow(() -> ApiException.notFound("Request"));
        if (!bankId.equals(request.getAssignedBloodBankId())) {
            throw ApiException.businessRule("Request is not assigned to this blood bank");
        }

        List<UnitReservation> active = reservations.findByRequestIdAndStatus(
                requestId, UnitReservation.Status.ACTIVE);
        var activeUnitIds = active.stream().map(UnitReservation::getUnitId).toList();
        if (!activeUnitIds.containsAll(req.unitIds())) {
            throw ApiException.businessRule("All distributed units must be actively reserved for this request");
        }

        inventory.distributeUnits(bankId, req.unitIds());
        Instant now = Instant.now();
        active.stream()
                .filter(r -> req.unitIds().contains(r.getUnitId()))
                .forEach(r -> {
                    r.setStatus(UnitReservation.Status.FULFILLED);
                    r.setFulfilledAt(now);
                });

        request.setUnitsFulfilled(request.getUnitsFulfilled() + req.unitIds().size());
        RequestStatus target = request.getUnitsFulfilled() >= request.getUnitsRequested()
                ? RequestStatus.FULFILLED
                : RequestStatus.PARTIALLY_FULFILLED;
        if (request.getStatus() != target) {
            RequestStatus from = request.transitionTo(target);
            recordHistory(request, from, target, actor, req.handoverNote());
        }
        audit.record("UNITS_DISTRIBUTED", "BloodRequest", requestId.toString(),
                null, Map.of("units", req.unitIds().size(), "status", request.getStatus().name()));
        notifyRequester(request, "Units on the way for " + request.getTrackingCode(),
                req.unitIds().size() + " unit(s) issued ("
                        + request.getUnitsFulfilled() + "/" + request.getUnitsRequested() + ")");
        publishUpdate(request);
        ws.inventoryUpdate(bankId, Map.of("event", "UNITS_DISTRIBUTED", "count", req.unitIds().size()));
        return request;
    }

    @Transactional
    public BloodRequest cancel(UUID actor, UUID requestId) {
        BloodRequest request = requests.findById(requestId)
                .orElseThrow(() -> ApiException.notFound("Request"));
        RequestStatus from = request.transitionTo(RequestStatus.CANCELLED);

        // Release any still-active reservations back to stock.
        List<UnitReservation> active = reservations.findByRequestIdAndStatus(
                requestId, UnitReservation.Status.ACTIVE);
        if (!active.isEmpty()) {
            inventory.releaseUnits(active.stream().map(UnitReservation::getUnitId).toList());
            Instant now = Instant.now();
            active.forEach(r -> {
                r.setStatus(UnitReservation.Status.RELEASED);
                r.setReleasedAt(now);
            });
        }
        recordHistory(request, from, RequestStatus.CANCELLED, actor,
                active.isEmpty() ? null : active.size() + " reservation(s) released");
        audit.record("REQUEST_CANCELLED", "BloodRequest", requestId.toString(),
                Map.of("status", from.name()),
                Map.of("status", "CANCELLED", "releasedUnits", active.size()));
        publishUpdate(request);
        return request;
    }

    // ------------------------------------------------------------ queries

    @Transactional(readOnly = true)
    public BloodRequest get(UUID requestId) {
        return requests.findById(requestId).orElseThrow(() -> ApiException.notFound("Request"));
    }

    @Transactional(readOnly = true)
    public List<TimelineEntry> timeline(UUID requestId) {
        return history.findByRequestIdOrderByCreatedAtAsc(requestId).stream()
                .map(TimelineEntry::from).toList();
    }

    @Transactional(readOnly = true)
    public BloodRequest byTrackingCode(String code) {
        return requests.findByTrackingCode(code.toUpperCase())
                .orElseThrow(() -> ApiException.notFound("Request"));
    }

    // ------------------------------------------------------------ helpers

    private void recordHistory(BloodRequest request, RequestStatus from, RequestStatus to,
                               UUID actor, String note) {
        RequestStatusHistory entry = new RequestStatusHistory();
        entry.setRequestId(request.getId());
        entry.setFromStatus(from == null ? null : from.name());
        entry.setToStatus(to.name());
        entry.setActorUserId(actor);
        entry.setNote(note);
        history.save(entry);
    }

    /** Hospital staff get in-app + email; account-less public requesters get simulated SMS. */
    private void notifyRequester(BloodRequest request, String title, String body) {
        if (request.getHospitalId() != null) {
            for (var staff : users.findByHospitalId(request.getHospitalId())) {
                notifications.notifyUser(staff.getId(), Notification.Type.REQUEST_UPDATE,
                        title, body, "/hospital/requests/" + request.getId(),
                        "BloodRequest", request.getId());
            }
        } else if (request.getRequesterPhone() != null) {
            notifications.notifyAddress(request.getRequesterPhone(),
                    com.bloodlink.notification.NotificationOutbox.Channel.SMS,
                    title, body + " Track: " + request.getTrackingCode(),
                    "BloodRequest", request.getId());
        }
    }

    private void publishUpdate(BloodRequest request) {
        Map<String, Object> payload = Map.of(
                "requestId", request.getId().toString(),
                "trackingCode", request.getTrackingCode(),
                "status", request.getStatus().name(),
                "unitsFulfilled", request.getUnitsFulfilled());
        ws.requestUpdate(request.getHospitalId(), payload);
        ws.requestUpdate(request.getAssignedBloodBankId(), payload);
        if (request.getPriority() == Priority.CRITICAL) {
            ws.emergencyBoard(boardEvent(request, request.getStatus().name()));
        }
    }

    private Map<String, Object> boardEvent(BloodRequest request, String event) {
        return Map.of("event", event,
                "requestId", request.getId().toString(),
                "trackingCode", request.getTrackingCode(),
                "group", request.getBloodGroup().code(),
                "units", request.getUnitsRequested(),
                "status", request.getStatus().name());
    }

    private String newTrackingCode() {
        for (int attempt = 0; attempt < 5; attempt++) {
            StringBuilder sb = new StringBuilder("BL-");
            for (int i = 0; i < 8; i++) {
                sb.append(CODE_ALPHABET[RANDOM.nextInt(CODE_ALPHABET.length)]);
            }
            String code = sb.toString();
            if (requests.findByTrackingCode(code).isEmpty()) {
                return code;
            }
        }
        throw new IllegalStateException("Could not generate a unique tracking code");
    }
}
