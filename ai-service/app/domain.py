"""Shared domain constants — kept in lockstep with the backend enums/DDL."""
from __future__ import annotations

BLOOD_GROUPS = ["A+", "A-", "B+", "B-", "AB+", "AB-", "O+", "O-"]

COMPONENTS = ["WHOLE_BLOOD", "RBC", "PLASMA", "PLATELETS"]

# Donor groups whose red cells a recipient can receive, exact-match first.
# Mirror of BloodGroup.compatibleDonors() in the Java backend.
COMPATIBLE_DONORS: dict[str, list[str]] = {
    "O-": ["O-"],
    "O+": ["O+", "O-"],
    "A-": ["A-", "O-"],
    "A+": ["A+", "A-", "O+", "O-"],
    "B-": ["B-", "O-"],
    "B+": ["B+", "B-", "O+", "O-"],
    "AB-": ["AB-", "A-", "B-", "O-"],
    "AB+": ["AB+", "AB-", "A+", "A-", "B+", "B-", "O+", "O-"],
}

# rough population frequencies (India-ish), used by the synthetic generator
GROUP_FREQUENCY: dict[str, float] = {
    "O+": 0.275, "B+": 0.255, "A+": 0.21, "AB+": 0.07,
    "O-": 0.07, "B-": 0.04, "A-": 0.04, "AB-": 0.04,
}

SHELF_LIFE_DAYS = {"WHOLE_BLOOD": 35, "RBC": 35, "PLASMA": 365, "PLATELETS": 5}
