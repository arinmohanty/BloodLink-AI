package com.bloodlink.bloodbank;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.UuidGenerator;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "unit_test_results", schema = "core")
@Getter
@Setter
@NoArgsConstructor
public class UnitTestResult {

    public enum TestType { HIV, HBV, HCV, SYPHILIS, MALARIA, BLOOD_GROUP_CONFIRM }

    public enum Result { PASS, FAIL }

    @Id
    @UuidGenerator
    private UUID id;

    @Column(name = "unit_id", nullable = false)
    private UUID unitId;

    @Enumerated(EnumType.STRING)
    @Column(name = "test_type", nullable = false)
    private TestType testType;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private Result result;

    @Column(name = "tested_at", nullable = false)
    private Instant testedAt = Instant.now();

    @Column(name = "tested_by", nullable = false)
    private UUID testedBy;
}
