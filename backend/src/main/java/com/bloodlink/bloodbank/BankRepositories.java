package com.bloodlink.bloodbank;

import com.bloodlink.common.BloodGroup;
import com.bloodlink.common.Enums.BloodComponent;
import com.bloodlink.common.Enums.UnitStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public final class BankRepositories {

    private BankRepositories() {}

    @Repository
    public interface BloodBankRepository extends JpaRepository<BloodBank, UUID> {
        Optional<BloodBank> findByLicenseNumber(String licenseNumber);
    }

    @Repository
    public interface HospitalRepository extends JpaRepository<Hospital, UUID> {}

    @Repository
    public interface DonationRepository extends JpaRepository<Donation, UUID> {
        Page<Donation> findByDonorIdOrderByDonationDateDesc(UUID donorId, Pageable pageable);
        long countByBloodBankIdAndDonationDate(UUID bloodBankId, LocalDate date);
    }

    @Repository
    public interface BloodUnitRepository extends JpaRepository<BloodUnit, UUID> {

        Optional<BloodUnit> findByIdAndBloodBankId(UUID id, UUID bloodBankId);

        boolean existsByBloodBankIdAndUnitNumber(UUID bloodBankId, String unitNumber);

        /** FEFO inventory listing for one bank. */
        @Query("""
                select u from BloodUnit u
                where u.bloodBankId = :bankId
                  and (:group is null or u.bloodGroup = :group)
                  and (:component is null or u.component = :component)
                  and (:status is null or u.status = :status)
                order by u.expiryDate asc nulls last, u.collectedOn asc
                """)
        Page<BloodUnit> searchInventory(@Param("bankId") UUID bankId,
                                        @Param("group") BloodGroup group,
                                        @Param("component") BloodComponent component,
                                        @Param("status") UnitStatus status,
                                        Pageable pageable);

        List<BloodUnit> findByIdInAndBloodBankId(List<UUID> ids, UUID bloodBankId);

        /** Cross-bank aggregate availability — counts only, no unit serials (privacy by design). */
        @Query("""
                select u.bloodBankId as bankId, u.bloodGroup as bloodGroup,
                       u.component as component, count(u) as units
                from BloodUnit u
                where u.status = com.bloodlink.common.Enums.UnitStatus.AVAILABLE
                  and (:group is null or u.bloodGroup = :group)
                  and (:component is null or u.component = :component)
                group by u.bloodBankId, u.bloodGroup, u.component
                """)
        List<AvailabilityRow> aggregateAvailability(@Param("group") BloodGroup group,
                                                    @Param("component") BloodComponent component);

        interface AvailabilityRow {
            UUID getBankId();
            BloodGroup getBloodGroup();
            BloodComponent getComponent();
            long getUnits();
        }

        List<BloodUnit> findByStatusInAndExpiryDateBefore(List<UnitStatus> statuses, LocalDate date);

        @Query("""
                select u.bloodGroup as bloodGroup, u.status as status, count(u) as units
                from BloodUnit u where u.bloodBankId = :bankId
                group by u.bloodGroup, u.status
                """)
        List<SummaryRow> summarize(@Param("bankId") UUID bankId);

        interface SummaryRow {
            BloodGroup getBloodGroup();
            UnitStatus getStatus();
            long getUnits();
        }

        long countByStatus(UnitStatus status);
    }

    @Repository
    public interface UnitTestResultRepository extends JpaRepository<UnitTestResult, UUID> {
        List<UnitTestResult> findByUnitId(UUID unitId);
    }

    @Repository
    public interface CampRepository extends JpaRepository<DonationCamp, UUID> {
        Page<DonationCamp> findByBloodBankIdOrderByStartsAtDesc(UUID bankId, Pageable pageable);
        List<DonationCamp> findByStatusAndStartsAtAfter(DonationCamp.CampStatus status, Instant after);
    }
}
