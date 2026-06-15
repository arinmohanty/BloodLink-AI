package com.bloodlink.donor;

import com.bloodlink.common.BloodGroup;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.UuidGenerator;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "patients", schema = "core")
@Getter
@Setter
@NoArgsConstructor
public class Patient {

    @Id
    @UuidGenerator
    private UUID id;

    @Column(name = "user_id", nullable = false, unique = true)
    private UUID userId;

    @Column(name = "blood_group")
    private BloodGroup bloodGroup;

    private String city;
    private String district;
    private String state;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt = Instant.now();
}
