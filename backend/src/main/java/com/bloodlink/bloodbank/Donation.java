package com.bloodlink.bloodbank;

import com.bloodlink.common.Enums.BloodComponent;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.UuidGenerator;

import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

@Entity
@Table(name = "donations", schema = "core")
@Getter
@Setter
@NoArgsConstructor
public class Donation {

    @Id
    @UuidGenerator
    private UUID id;

    @Column(name = "donor_id", nullable = false)
    private UUID donorId;

    @Column(name = "blood_bank_id", nullable = false)
    private UUID bloodBankId;

    @Column(name = "camp_id")
    private UUID campId;

    @Column(name = "donation_date", nullable = false)
    private LocalDate donationDate;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private BloodComponent component;

    @Column(name = "volume_ml", nullable = false)
    private int volumeMl;

    @Column(name = "hemoglobin_g_dl")
    private Double hemoglobinGDl;

    @Column(name = "recorded_by", nullable = false)
    private UUID recordedBy;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt = Instant.now();
}
