package com.bloodlink.donor;

import com.bloodlink.common.BloodGroup;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.UuidGenerator;

import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

@Entity
@Table(name = "donors", schema = "core")
@Getter
@Setter
@NoArgsConstructor
public class Donor {

    @Id
    @UuidGenerator
    private UUID id;

    @Column(name = "user_id", nullable = false, unique = true)
    private UUID userId;

    /** Stored as "A+" etc. via the auto-applied BloodGroupConverter. */
    @Column(name = "blood_group", nullable = false)
    private BloodGroup bloodGroup;

    @Column(name = "blood_group_verified", nullable = false)
    private boolean bloodGroupVerified;

    @Column(name = "date_of_birth", nullable = false)
    private LocalDate dateOfBirth;

    @Column(nullable = false)
    private String gender;

    @Column(name = "weight_kg")
    private Double weightKg;

    @Column(name = "address_line")
    private String addressLine;

    private String city;
    private String district;
    private String state;
    private String pincode;
    private Double latitude;
    private Double longitude;

    @Column(name = "last_donation_date")
    private LocalDate lastDonationDate;

    @Column(name = "alert_consent", nullable = false)
    private boolean alertConsent = true;

    @Column(name = "alert_radius_km", nullable = false)
    private int alertRadiusKm = 25;

    @Column(name = "medically_deferred_until")
    private LocalDate medicallyDeferredUntil;

    @Column(name = "permanent_deferral", nullable = false)
    private boolean permanentDeferral;

    @Column(name = "deferral_reason")
    private String deferralReason;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt = Instant.now();

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt = Instant.now();

    @PreUpdate
    void onUpdate() {
        this.updatedAt = Instant.now();
    }
}
