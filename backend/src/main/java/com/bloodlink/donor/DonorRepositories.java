package com.bloodlink.donor;

import com.bloodlink.common.BloodGroup;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDate;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public final class DonorRepositories {

    private DonorRepositories() {}

    @Repository
    public interface DonorRepository extends JpaRepository<Donor, UUID> {
        Optional<Donor> findByUserId(UUID userId);

        /**
         * Emergency matching pool pre-filter (AI-1 candidate set): compatible group,
         * consenting, not deferred, inside the bounding box, donation interval elapsed.
         * Exact distance ranking happens in the service after this index-friendly cut.
         */
        @Query("""
                select d from Donor d
                where d.bloodGroup in :groups
                  and d.alertConsent = true
                  and d.permanentDeferral = false
                  and (d.medicallyDeferredUntil is null or d.medicallyDeferredUntil <= :today)
                  and (d.lastDonationDate is null or d.lastDonationDate <= :eligibleCutoff)
                  and d.latitude between :minLat and :maxLat
                  and d.longitude between :minLng and :maxLng
                """)
        List<Donor> findMatchingPool(@Param("groups") Collection<BloodGroup> groups,
                                     @Param("today") LocalDate today,
                                     @Param("eligibleCutoff") LocalDate eligibleCutoff,
                                     @Param("minLat") double minLat, @Param("maxLat") double maxLat,
                                     @Param("minLng") double minLng, @Param("maxLng") double maxLng);

        List<Donor> findByLastDonationDate(LocalDate date);

        long countByAlertConsentTrueAndPermanentDeferralFalse();
    }

    @Repository
    public interface PatientRepository extends JpaRepository<Patient, UUID> {
        Optional<Patient> findByUserId(UUID userId);
    }
}
