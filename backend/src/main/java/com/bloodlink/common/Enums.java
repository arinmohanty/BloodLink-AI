package com.bloodlink.common;

/**
 * Shared domain enums. Names match the database CHECK constraint values exactly
 * (persisted with EnumType.STRING), so a rename here is a schema migration.
 */
public final class Enums {

    private Enums() {}

    public enum Role {
        SUPER_ADMIN, BLOOD_BANK_ADMIN, HOSPITAL_ADMIN, DONOR, PATIENT, EMERGENCY_OPERATOR
    }

    public enum UserStatus { UNVERIFIED, ACTIVE, LOCKED, DEACTIVATED }

    public enum BloodComponent { WHOLE_BLOOD, RBC, PLASMA, PLATELETS }

    public enum UnitStatus { COLLECTED, TESTING, AVAILABLE, RESERVED, DISTRIBUTED, EXPIRED, DISCARDED }

    public enum RequestStatus { PENDING, APPROVED, PARTIALLY_FULFILLED, FULFILLED, REJECTED, CANCELLED }

    public enum RequestOrigin { HOSPITAL, OPERATOR, PUBLIC }

    public enum Priority { ROUTINE, URGENT, CRITICAL }

    public enum AlertResponse { PENDING, ACCEPTED, DECLINED, EXPIRED }

    public enum RiskLevel { LOW, MEDIUM, HIGH, CRITICAL }
}
