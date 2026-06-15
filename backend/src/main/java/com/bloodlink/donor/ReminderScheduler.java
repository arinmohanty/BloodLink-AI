package com.bloodlink.donor;

import com.bloodlink.donor.DonorRepositories.DonorRepository;
import com.bloodlink.donor.EligibilityService.DonationRules;
import com.bloodlink.notification.Notification;
import com.bloodlink.notification.NotificationService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.List;

/**
 * 08:00 daily (US-3.4): donors whose deferral interval ends today are told
 * they're eligible again. Targets exactly the day's cohort by date equality —
 * no scanning, no duplicate sends.
 */
@Component
@RequiredArgsConstructor
@Slf4j
public class ReminderScheduler {

    private final DonorRepository donors;
    private final NotificationService notifications;
    private final DonationRules rules;

    @Scheduled(cron = "0 0 8 * * *")
    @Transactional
    public void sendEligibilityReminders() {
        LocalDate becameEligibleToday = LocalDate.now().minusDays(rules.minIntervalDays());
        List<Donor> cohort = donors.findByLastDonationDate(becameEligibleToday);
        for (Donor donor : cohort) {
            if (donor.isPermanentDeferral() || !donor.isAlertConsent()) {
                continue;
            }
            notifications.notifyUser(donor.getUserId(), Notification.Type.REMINDER,
                    "You can donate again!",
                    "Your " + rules.minIntervalDays() + "-day interval is complete. "
                            + "Find a camp near you and save up to 3 lives.",
                    "/donor/camps", "Donor", donor.getId());
        }
        if (!cohort.isEmpty()) {
            log.info("Eligibility reminders sent to {} donor(s)", cohort.size());
        }
    }
}
