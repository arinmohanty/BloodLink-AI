package com.bloodlink.donor;

import com.bloodlink.common.BloodGroup;
import com.bloodlink.common.error.ApiException;
import com.bloodlink.donor.DonorRepositories.DonorRepository;
import com.bloodlink.donor.dto.DonorDtos.UpdateDonorMeRequest;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class DonorService {

    private final DonorRepository donors;

    @Transactional(readOnly = true)
    public Donor getByUserId(UUID userId) {
        return donors.findByUserId(userId).orElseThrow(() -> ApiException.notFound("Donor profile"));
    }

    @Transactional
    public Donor updateOwnProfile(UUID userId, UpdateDonorMeRequest request) {
        Donor donor = getByUserId(userId);
        if (request.weightKg() != null) donor.setWeightKg(request.weightKg());
        if (request.addressLine() != null) donor.setAddressLine(request.addressLine());
        if (request.city() != null) donor.setCity(request.city());
        if (request.district() != null) donor.setDistrict(request.district());
        if (request.state() != null) donor.setState(request.state());
        if (request.pincode() != null) donor.setPincode(request.pincode());
        if (request.latitude() != null) donor.setLatitude(request.latitude());
        if (request.longitude() != null) donor.setLongitude(request.longitude());
        if (request.alertConsent() != null) donor.setAlertConsent(request.alertConsent());
        if (request.alertRadiusKm() != null) donor.setAlertRadiusKm(request.alertRadiusKm());
        return donor;
    }

    @Transactional(readOnly = true)
    public Donor getById(UUID donorId) {
        return donors.findById(donorId).orElseThrow(() -> ApiException.notFound("Donor"));
    }

    /**
     * Called by the blood bank module when a collection is recorded: maintains the
     * denormalized last_donation_date cache transactionally, marks the blood group
     * verified (the bank confirms it at collection), and returns the group for the
     * unit label. The donor's denormalized date never moves backwards.
     */
    @Transactional
    public BloodGroup recordDonation(UUID donorId, LocalDate donationDate) {
        Donor donor = getById(donorId);
        if (donor.getLastDonationDate() == null || donationDate.isAfter(donor.getLastDonationDate())) {
            donor.setLastDonationDate(donationDate);
        }
        donor.setBloodGroupVerified(true);
        return donor.getBloodGroup();
    }
}
