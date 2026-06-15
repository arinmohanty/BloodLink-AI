package com.bloodlink.common;

import java.util.Arrays;
import java.util.List;

/**
 * The eight ABO/Rh blood groups. {@link #code} is the persisted/serialized form
 * ("A+", "O-", ...) matching the database CHECK constraints and the API contract.
 */
public enum BloodGroup {
    A_POS("A+"), A_NEG("A-"),
    B_POS("B+"), B_NEG("B-"),
    AB_POS("AB+"), AB_NEG("AB-"),
    O_POS("O+"), O_NEG("O-");

    private final String code;

    BloodGroup(String code) {
        this.code = code;
    }

    public String code() {
        return code;
    }

    public static BloodGroup fromCode(String code) {
        return Arrays.stream(values())
                .filter(g -> g.code.equals(code))
                .findFirst()
                .orElseThrow(() -> new IllegalArgumentException("Unknown blood group: " + code));
    }

    /**
     * Donor groups whose red cells a recipient of this group can receive,
     * ordered exact-match first, then by typical fallback preference.
     * Used for compatibility expansion in emergency matching (FR-5).
     */
    public List<BloodGroup> compatibleDonors() {
        return switch (this) {
            case O_NEG  -> List.of(O_NEG);
            case O_POS  -> List.of(O_POS, O_NEG);
            case A_NEG  -> List.of(A_NEG, O_NEG);
            case A_POS  -> List.of(A_POS, A_NEG, O_POS, O_NEG);
            case B_NEG  -> List.of(B_NEG, O_NEG);
            case B_POS  -> List.of(B_POS, B_NEG, O_POS, O_NEG);
            case AB_NEG -> List.of(AB_NEG, A_NEG, B_NEG, O_NEG);
            case AB_POS -> List.of(AB_POS, AB_NEG, A_POS, A_NEG, B_POS, B_NEG, O_POS, O_NEG);
        };
    }

    /** True if a donor of this group can give red cells to the given recipient. */
    public boolean canDonateTo(BloodGroup recipient) {
        return recipient.compatibleDonors().contains(this);
    }
}
