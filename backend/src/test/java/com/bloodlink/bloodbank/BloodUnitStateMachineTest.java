package com.bloodlink.bloodbank;

import com.bloodlink.common.BloodGroup;
import com.bloodlink.common.Enums.BloodComponent;
import com.bloodlink.common.Enums.UnitStatus;
import com.bloodlink.common.error.ApiException;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** The blood-unit lifecycle is enforced on the entity itself — illegal moves throw
 *  before any persistence (architecture §3.3). */
class BloodUnitStateMachineTest {

    private BloodUnit unit(BloodComponent component) {
        BloodUnit u = new BloodUnit();
        u.setUnitNumber("BB-1");
        u.setBloodGroup(BloodGroup.O_NEG);
        u.setComponent(component);
        u.setCollectedOn(LocalDate.of(2026, 6, 1));
        return u;
    }

    @Test
    void happyPath_collected_to_distributed() {
        BloodUnit u = unit(BloodComponent.WHOLE_BLOOD);
        assertThat(u.getStatus()).isEqualTo(UnitStatus.COLLECTED);
        u.startTesting();
        u.clearForInventory();
        assertThat(u.getStatus()).isEqualTo(UnitStatus.AVAILABLE);
        // whole blood shelf life is 35 days from collection
        assertThat(u.getExpiryDate()).isEqualTo(LocalDate.of(2026, 6, 1).plusDays(35));
        u.reserve();
        u.distribute();
        assertThat(u.getStatus()).isEqualTo(UnitStatus.DISTRIBUTED);
    }

    @Test
    void plateletsGetFiveDayShelfLife() {
        BloodUnit u = unit(BloodComponent.PLATELETS);
        u.startTesting();
        u.clearForInventory();
        assertThat(u.getExpiryDate()).isEqualTo(LocalDate.of(2026, 6, 1).plusDays(5));
    }

    @Test
    void cannotReserveBeforeAvailable() {
        BloodUnit u = unit(BloodComponent.WHOLE_BLOOD);   // COLLECTED
        assertThatThrownBy(u::reserve)
                .isInstanceOf(ApiException.class)
                .hasMessageContaining("Cannot reserve");
    }

    @Test
    void cannotDistributeWithoutReservation() {
        BloodUnit u = unit(BloodComponent.WHOLE_BLOOD);
        u.startTesting();
        u.clearForInventory();      // AVAILABLE, not RESERVED
        assertThatThrownBy(u::distribute).isInstanceOf(ApiException.class);
    }

    @Test
    void discardRequiresAReason() {
        BloodUnit u = unit(BloodComponent.WHOLE_BLOOD);
        u.startTesting();
        assertThatThrownBy(() -> u.discard("  "))
                .isInstanceOf(ApiException.class)
                .hasMessageContaining("reason is required");
        u.discard("Failed HIV screen");
        assertThat(u.getStatus()).isEqualTo(UnitStatus.DISCARDED);
        assertThat(u.getDiscardReason()).isEqualTo("Failed HIV screen");
    }

    @Test
    void releaseReturnsReservedUnitToInventory() {
        BloodUnit u = unit(BloodComponent.WHOLE_BLOOD);
        u.startTesting();
        u.clearForInventory();
        u.reserve();
        u.releaseReservation();
        assertThat(u.getStatus()).isEqualTo(UnitStatus.AVAILABLE);
    }
}
