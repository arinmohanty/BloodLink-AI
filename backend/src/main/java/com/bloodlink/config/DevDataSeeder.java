package com.bloodlink.config;

import com.bloodlink.auth.AuthRepositories.UserRepository;
import com.bloodlink.auth.User;
import com.bloodlink.bloodbank.*;
import com.bloodlink.bloodbank.BankRepositories.*;
import com.bloodlink.common.BloodGroup;
import com.bloodlink.common.Enums.*;
import com.bloodlink.donor.Donor;
import com.bloodlink.donor.DonorRepositories.DonorRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.CommandLineRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.UUID;

/**
 * Demo data for local development and walkthroughs (dev profile only, idempotent).
 * Logins (password for all: Demo1234567):
 *   admin@bloodlink.dev      SUPER_ADMIN
 *   operator@bloodlink.dev   EMERGENCY_OPERATOR
 *   bank@bloodlink.dev       BLOOD_BANK_ADMIN  (Bhubaneswar Central Blood Bank)
 *   hospital@bloodlink.dev   HOSPITAL_ADMIN    (City Care Hospital)
 *   donor1..8@bloodlink.dev  DONOR             (mixed groups around Bhubaneswar)
 */
@Component
@Profile("dev")
@RequiredArgsConstructor
@Slf4j
public class DevDataSeeder implements CommandLineRunner {

    private static final String PASSWORD = "Demo1234567";

    private final UserRepository users;
    private final DonorRepository donors;
    private final BloodBankRepository banks;
    private final HospitalRepository hospitals;
    private final DonationRepository donations;
    private final BloodUnitRepository units;
    private final CampRepository camps;
    private final PasswordEncoder encoder;

    @Override
    @Transactional
    public void run(String... args) {
        if (users.existsByEmailIgnoreCase("admin@bloodlink.dev")) {
            log.info("Dev seed already present — skipping");
            return;
        }
        log.info("Seeding dev data…");

        BloodBank bank = seedBank();
        Hospital hospital = seedHospital();
        seedUser("admin@bloodlink.dev", "Vikram Sahu", Role.SUPER_ADMIN, null, null);
        seedUser("operator@bloodlink.dev", "Anita Das", Role.EMERGENCY_OPERATOR, null, null);
        User bankAdmin = seedUser("bank@bloodlink.dev", "Dr. Meera Patnaik",
                Role.BLOOD_BANK_ADMIN, bank.getId(), null);
        seedUser("hospital@bloodlink.dev", "Suresh Mohanty", Role.HOSPITAL_ADMIN, null, hospital.getId());

        // donors around Bhubaneswar (20.27, 85.84) with varied groups/recency
        record Seed(String name, BloodGroup g, double lat, double lng, Integer daysSinceDonation) {}
        List<Seed> seeds = List.of(
                new Seed("Rohan Mishra", BloodGroup.O_NEG, 20.296, 85.824, 200),
                new Seed("Priya Nayak", BloodGroup.O_POS, 20.270, 85.844, 120),
                new Seed("Amit Behera", BloodGroup.A_POS, 20.250, 85.800, null),
                new Seed("Sneha Rout", BloodGroup.A_NEG, 20.310, 85.880, 95),
                new Seed("Kiran Swain", BloodGroup.B_POS, 20.240, 85.860, 30),   // deferred (interval)
                new Seed("Lopa Jena", BloodGroup.B_NEG, 20.330, 85.790, 400),
                new Seed("Deepak Sahoo", BloodGroup.AB_POS, 20.280, 85.810, 150),
                new Seed("Rina Pradhan", BloodGroup.AB_NEG, 20.260, 85.870, null));

        int i = 1;
        for (Seed s : seeds) {
            User u = seedUser("donor" + i++ + "@bloodlink.dev", s.name(), Role.DONOR, null, null);
            Donor d = new Donor();
            d.setUserId(u.getId());
            d.setBloodGroup(s.g());
            d.setBloodGroupVerified(s.daysSinceDonation() != null);
            d.setDateOfBirth(LocalDate.now().minusYears(25 + (i % 20)));
            d.setGender(i % 2 == 0 ? "FEMALE" : "MALE");
            d.setWeightKg(60.0 + i);
            d.setCity("Bhubaneswar");
            d.setDistrict("Khurda");
            d.setState("Odisha");
            d.setLatitude(s.lat());
            d.setLongitude(s.lng());
            if (s.daysSinceDonation() != null) {
                d.setLastDonationDate(LocalDate.now().minusDays(s.daysSinceDonation()));
            }
            donors.save(d);

            if (s.daysSinceDonation() != null) {
                seedDonationWithUnit(bank, bankAdmin, d, s.daysSinceDonation());
            }
        }

        seedCamp(bank);
        log.info("Dev seed complete — all demo passwords: {}", PASSWORD);
    }

    private User seedUser(String email, String name, Role role, UUID bankId, UUID hospitalId) {
        User u = new User();
        u.setEmail(email);
        u.setPasswordHash(encoder.encode(PASSWORD));
        u.setFullName(name);
        u.setPhone("+919900000000");
        u.setRole(role);
        u.setStatus(UserStatus.ACTIVE);
        u.setEmailVerifiedAt(Instant.now());
        u.setBloodBankId(bankId);
        u.setHospitalId(hospitalId);
        return users.save(u);
    }

    private BloodBank seedBank() {
        BloodBank b = new BloodBank();
        b.setName("Bhubaneswar Central Blood Bank");
        b.setLicenseNumber("OD-BBSR-001");
        b.setStatus(BloodBank.TenantStatus.ACTIVE);
        b.setContactEmail("contact@bbsrblood.dev");
        b.setContactPhone("+916740000001");
        b.setAddressLine("Unit 4, Janpath");
        b.setCity("Bhubaneswar");
        b.setDistrict("Khurda");
        b.setState("Odisha");
        b.setPincode("751001");
        b.setLatitude(20.2961);
        b.setLongitude(85.8245);
        return banks.save(b);
    }

    private Hospital seedHospital() {
        Hospital h = new Hospital();
        h.setName("City Care Hospital");
        h.setLicenseNumber("OD-HOSP-042");
        h.setStatus(BloodBank.TenantStatus.ACTIVE);
        h.setBedCount(400);
        h.setContactEmail("contact@citycare.dev");
        h.setContactPhone("+916740000002");
        h.setAddressLine("Sahid Nagar");
        h.setCity("Bhubaneswar");
        h.setDistrict("Khurda");
        h.setState("Odisha");
        h.setPincode("751007");
        h.setLatitude(20.2900);
        h.setLongitude(85.8500);
        return hospitals.save(h);
    }

    private void seedDonationWithUnit(BloodBank bank, User recordedBy, Donor donor, int daysAgo) {
        Donation don = new Donation();
        don.setDonorId(donor.getId());
        don.setBloodBankId(bank.getId());
        don.setDonationDate(LocalDate.now().minusDays(daysAgo));
        don.setComponent(BloodComponent.WHOLE_BLOOD);
        don.setVolumeMl(450);
        don.setHemoglobinGDl(13.5);
        don.setRecordedBy(recordedBy.getId());
        donations.save(don);

        BloodUnit unit = new BloodUnit();
        unit.setUnitNumber("BB-" + donor.getBloodGroup().name() + "-" + daysAgo);
        unit.setDonationId(don.getId());
        unit.setBloodBankId(bank.getId());
        unit.setBloodGroup(donor.getBloodGroup());
        unit.setComponent(BloodComponent.WHOLE_BLOOD);
        unit.setCollectedOn(don.getDonationDate());
        units.save(unit);
        unit.startTesting();

        long shelfLife = BloodUnit.shelfLifeDays(BloodComponent.WHOLE_BLOOD);
        if (daysAgo < shelfLife) {
            unit.clearForInventory();   // recent units land AVAILABLE with real expiry dates
        } else {
            unit.clearForInventory();
            unit.expire();              // old ones exercise the EXPIRED state in demos
        }
    }

    private void seedCamp(BloodBank bank) {
        DonationCamp camp = new DonationCamp();
        camp.setBloodBankId(bank.getId());
        camp.setName("Mega Blood Donation Drive");
        camp.setVenue("Rotary Club Hall, Janpath");
        camp.setCity("Bhubaneswar");
        camp.setDistrict("Khurda");
        camp.setLatitude(20.2800);
        camp.setLongitude(85.8300);
        camp.setStartsAt(Instant.now().plus(7, ChronoUnit.DAYS));
        camp.setEndsAt(Instant.now().plus(7, ChronoUnit.DAYS).plus(6, ChronoUnit.HOURS));
        camp.setCapacity(100);
        camp.setStatus(DonationCamp.CampStatus.PUBLISHED);
        camps.save(camp);
    }
}
