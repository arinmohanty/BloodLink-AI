package com.bloodlink.donor;

import com.bloodlink.common.BloodGroup;
import com.bloodlink.donor.EligibilityService.DonationRules;
import com.bloodlink.donor.EligibilityService.Verdict;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;

import static org.assertj.core.api.Assertions.assertThat;

class EligibilityServiceTest {

    private static final LocalDate TODAY = LocalDate.of(2026, 6, 13);

    private EligibilityService service;

    @BeforeEach
    void setUp() {
        service = new EligibilityService(new DonationRules(90, 18, 65, 50));
    }

    private Donor donor() {
        Donor d = new Donor();
        d.setBloodGroup(BloodGroup.O_POS);
        d.setDateOfBirth(TODAY.minusYears(30));
        d.setGender("MALE");
        d.setWeightKg(70.0);
        return d;
    }

    @Test
    void healthyDonorWithNoHistoryIsEligible() {
        var result = service.evaluate(donor(), TODAY);
        assertThat(result.verdict()).isEqualTo(Verdict.ELIGIBLE);
    }

    @Test
    void recentDonationDefersUntilIntervalElapses() {
        Donor d = donor();
        d.setLastDonationDate(TODAY.minusDays(30));
        var result = service.evaluate(d, TODAY);
        assertThat(result.verdict()).isEqualTo(Verdict.TEMPORARILY_DEFERRED);
        assertThat(result.nextEligibleDate()).isEqualTo(TODAY.minusDays(30).plusDays(90));
    }

    @Test
    void donationExactlyIntervalDaysAgoIsEligibleAgain() {
        Donor d = donor();
        d.setLastDonationDate(TODAY.minusDays(90));
        assertThat(service.evaluate(d, TODAY).verdict()).isEqualTo(Verdict.ELIGIBLE);
    }

    @Test
    void medicalDeferralWinsWhenLaterThanIntervalDeferral() {
        Donor d = donor();
        d.setLastDonationDate(TODAY.minusDays(30));            // interval ends day +60
        d.setMedicallyDeferredUntil(TODAY.plusDays(120));      // medical ends later
        var result = service.evaluate(d, TODAY);
        assertThat(result.verdict()).isEqualTo(Verdict.TEMPORARILY_DEFERRED);
        assertThat(result.nextEligibleDate()).isEqualTo(TODAY.plusDays(120));
    }

    @Test
    void permanentDeferralShortCircuitsEverything() {
        Donor d = donor();
        d.setPermanentDeferral(true);
        d.setDeferralReason("Condition X");
        var result = service.evaluate(d, TODAY);
        assertThat(result.verdict()).isEqualTo(Verdict.PERMANENTLY_DEFERRED);
        assertThat(result.reasons()).containsExactly("Condition X");
    }

    @Test
    void underageAndUnderweightRequireStaffConsult() {
        Donor d = donor();
        d.setDateOfBirth(TODAY.minusYears(16));
        d.setWeightKg(45.0);
        var result = service.evaluate(d, TODAY);
        assertThat(result.verdict()).isEqualTo(Verdict.CONSULT_STAFF);
        assertThat(result.reasons()).hasSize(2);
    }
}
