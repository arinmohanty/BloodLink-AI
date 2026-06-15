package com.bloodlink.bloodbank;

import com.bloodlink.auth.AuthRepositories.UserRepository;
import com.bloodlink.bloodbank.BankRepositories.BloodUnitRepository;
import com.bloodlink.common.Enums.UnitStatus;
import com.bloodlink.notification.Notification;
import com.bloodlink.notification.NotificationService;
import com.bloodlink.ws.WsPublisher;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;

/**
 * Nightly expiry job (02:00, architecture §8). Marks past-expiry units EXPIRED and
 * alerts each affected bank's admins — expired-while-RESERVED units are called out
 * separately because a request was counting on them.
 */
@Component
@RequiredArgsConstructor
@Slf4j
public class InventoryScheduler {

    private final BloodUnitRepository units;
    private final UserRepository users;
    private final NotificationService notifications;
    private final WsPublisher ws;

    @Scheduled(cron = "0 0 2 * * *")
    @Transactional
    public void expireUnits() {
        List<BloodUnit> expired = units.findByStatusInAndExpiryDateBefore(
                List.of(UnitStatus.AVAILABLE, UnitStatus.RESERVED), LocalDate.now());
        if (expired.isEmpty()) {
            return;
        }

        Map<UUID, List<BloodUnit>> byBank = expired.stream()
                .collect(Collectors.groupingBy(BloodUnit::getBloodBankId));

        for (var entry : byBank.entrySet()) {
            long reservedCount = entry.getValue().stream()
                    .filter(u -> u.getStatus() == UnitStatus.RESERVED).count();
            entry.getValue().forEach(BloodUnit::expire);

            String body = entry.getValue().size() + " unit(s) expired overnight"
                    + (reservedCount > 0
                    ? " — " + reservedCount + " were RESERVED for open requests, review immediately"
                    : "");
            for (var admin : users.findByBloodBankId(entry.getKey())) {
                notifications.notifyUser(admin.getId(), Notification.Type.SYSTEM,
                        "Expired units", body, "/bank/inventory?status=EXPIRED",
                        "BloodBank", entry.getKey());
            }
            ws.inventoryUpdate(entry.getKey(),
                    Map.of("event", "UNITS_EXPIRED", "count", entry.getValue().size()));
        }
        log.info("Expiry job: {} unit(s) expired across {} bank(s)", expired.size(), byBank.size());
    }
}
