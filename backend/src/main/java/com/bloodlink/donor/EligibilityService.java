package com.bloodlink.donor;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.time.Period;
import java.util.ArrayList;
import java.util.List;

/**
 * The configurable donor eligibility rule engine (US-3.1/US-2.2).
 * Pure function of (donor, date, rules) — trivially unit-testable, and the same
 * engine backs both the public anonymous checker and the donor-portal verdict.
 *
 * Verdicts are guidance, never medical advice (PRD: final screening happens at
 * the blood bank).
 */
@Service
public class EligibilityService {

    @ConfigurationProperties(prefix = "bloodlink.donation")
    public record DonationRules(int minIntervalDays, int minAge, int maxAge, double minWeightKg) {}

    public enum Verdict { ELIGIBLE, TEMPORARILY_DEFERRED, PERMANENTLY_DEFERRED, CONSULT_STAFF }

    public record EligibilityResult(
            Verdict verdict,
            LocalDate nextEligibleDate,    // set for TEMPORARILY_DEFERRED
            List<String> reasons
    ) {}

    private final DonationRules rules;

    public EligibilityService(DonationRules rules) {
        this.rules = rules;
    }

    public EligibilityResult evaluate(Donor donor, LocalDate onDate) {
        List<String> reasons = new ArrayList<>();

        if (donor.isPermanentDeferral()) {
            return new EligibilityResult(Verdict.PERMANENTLY_DEFERRED, null,
                    List.of(reason(donor.getDeferralReason(), "Permanently deferred by medical screening")));
        }

        int age = Period.between(donor.getDateOfBirth(), onDate).getYears();
        if (age < rules.minAge()) {
            reasons.add("Minimum donation age is " + rules.minAge());
        }
        if (age > rules.maxAge()) {
            reasons.add("Maximum donation age is " + rules.maxAge());
        }
        if (donor.getWeightKg() != null && donor.getWeightKg() < rules.minWeightKg()) {
            reasons.add("Minimum weight is " + (int) rules.minWeightKg() + " kg");
        }

        LocalDate deferredUntil = latestDeferralDate(donor);
        if (deferredUntil != null && deferredUntil.isAfter(onDate)) {
            reasons.add(donor.getMedicallyDeferredUntil() != null
                    && donor.getMedicallyDeferredUntil().isAfter(onDate)
                    ? "Medically deferred until " + donor.getMedicallyDeferredUntil()
                    : "Last donation on " + donor.getLastDonationDate() + " — "
                    + rules.minIntervalDays() + "-day interval applies");
            return new EligibilityResult(Verdict.TEMPORARILY_DEFERRED, deferredUntil, reasons);
        }

        if (!reasons.isEmpty()) {
            // Age/weight findings are not time-bounded: staff must assess.
            return new EligibilityResult(Verdict.CONSULT_STAFF, null, reasons);
        }
        return new EligibilityResult(Verdict.ELIGIBLE, null,
                List.of("All checks passed. Final screening happens at the blood bank."));
    }

    /** The later of interval-based and medical deferral end dates, or null when none applies. */
    private LocalDate latestDeferralDate(Donor donor) {
        LocalDate intervalEnd = donor.getLastDonationDate() == null
                ? null
                : donor.getLastDonationDate().plusDays(rules.minIntervalDays());
        LocalDate medicalEnd = donor.getMedicallyDeferredUntil();
        if (intervalEnd == null) return medicalEnd;
        if (medicalEnd == null) return intervalEnd;
        return intervalEnd.isAfter(medicalEnd) ? intervalEnd : medicalEnd;
    }

    private String reason(String specific, String fallback) {
        return specific == null || specific.isBlank() ? fallback : specific;
    }
}
