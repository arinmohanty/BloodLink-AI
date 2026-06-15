package com.bloodlink.bloodbank;

import com.bloodlink.common.BloodGroup;
import com.bloodlink.common.Enums.BloodComponent;
import com.bloodlink.common.Enums.UnitStatus;
import com.bloodlink.common.error.ApiException;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.UuidGenerator;

import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

/**
 * The atomic inventory item. State transitions go through the guarded methods —
 * never raw setStatus from services — so every illegal move fails loudly,
 * and @Version makes concurrent reservations a 409, not a double-sell.
 */
@Entity
@Table(name = "blood_units", schema = "core")
@Getter
@Setter
@NoArgsConstructor
public class BloodUnit {

    /** Shelf life by component (database-design.md §3.3). */
    public static int shelfLifeDays(BloodComponent component) {
        return switch (component) {
            case WHOLE_BLOOD, RBC -> 35;
            case PLASMA -> 365;
            case PLATELETS -> 5;
        };
    }

    @Id
    @UuidGenerator
    private UUID id;

    @Column(name = "unit_number", nullable = false)
    private String unitNumber;

    @Column(name = "donation_id", nullable = false, unique = true)
    private UUID donationId;

    @Column(name = "blood_bank_id", nullable = false)
    private UUID bloodBankId;

    @Column(name = "blood_group", nullable = false)
    private BloodGroup bloodGroup;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private BloodComponent component;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private UnitStatus status = UnitStatus.COLLECTED;

    @Column(name = "collected_on", nullable = false)
    private LocalDate collectedOn;

    @Column(name = "expiry_date")
    private LocalDate expiryDate;

    @Column(name = "discard_reason")
    private String discardReason;

    @Version
    @Column(nullable = false)
    private long version;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt = Instant.now();

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt = Instant.now();

    @PreUpdate
    void onUpdate() {
        this.updatedAt = Instant.now();
    }

    // ------------------------------------------------------------ transitions

    public void startTesting() {
        require(status == UnitStatus.COLLECTED, "start testing");
        status = UnitStatus.TESTING;
    }

    public void clearForInventory() {
        require(status == UnitStatus.TESTING, "clear for inventory");
        status = UnitStatus.AVAILABLE;
        expiryDate = collectedOn.plusDays(shelfLifeDays(component));
    }

    public void reserve() {
        require(status == UnitStatus.AVAILABLE, "reserve");
        status = UnitStatus.RESERVED;
    }

    public void releaseReservation() {
        require(status == UnitStatus.RESERVED, "release");
        status = UnitStatus.AVAILABLE;
    }

    public void distribute() {
        require(status == UnitStatus.RESERVED, "distribute");
        status = UnitStatus.DISTRIBUTED;
    }

    public void expire() {
        require(status == UnitStatus.AVAILABLE || status == UnitStatus.RESERVED, "expire");
        status = UnitStatus.EXPIRED;
    }

    public void discard(String reason) {
        require(status == UnitStatus.TESTING || status == UnitStatus.AVAILABLE, "discard");
        if (reason == null || reason.isBlank()) {
            throw ApiException.businessRule("A discard reason is required");
        }
        status = UnitStatus.DISCARDED;
        discardReason = reason;
    }

    private void require(boolean condition, String action) {
        if (!condition) {
            throw ApiException.illegalTransition(
                    "Cannot " + action + ": unit " + unitNumber + " is " + status);
        }
    }
}
