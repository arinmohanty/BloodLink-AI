package com.bloodlink.common;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class BloodGroupTest {

    @Test
    void universalDonorONegCanDonateToEveryone() {
        for (BloodGroup recipient : BloodGroup.values()) {
            assertThat(BloodGroup.O_NEG.canDonateTo(recipient))
                    .as("O- to %s", recipient.code())
                    .isTrue();
        }
    }

    @Test
    void universalRecipientAbPosAcceptsEveryone() {
        assertThat(BloodGroup.AB_POS.compatibleDonors())
                .containsExactlyInAnyOrder(BloodGroup.values());
    }

    @Test
    void rhNegativeRecipientsNeverAcceptRhPositive() {
        for (BloodGroup recipient : new BloodGroup[]{BloodGroup.A_NEG, BloodGroup.B_NEG,
                BloodGroup.AB_NEG, BloodGroup.O_NEG}) {
            assertThat(recipient.compatibleDonors())
                    .as("%s donors", recipient.code())
                    .allMatch(d -> d.code().endsWith("-"));
        }
    }

    @Test
    void exactMatchIsAlwaysFirstFallbackChoice() {
        for (BloodGroup g : BloodGroup.values()) {
            assertThat(g.compatibleDonors().get(0)).isEqualTo(g);
        }
    }

    @Test
    void codeRoundTrips() {
        for (BloodGroup g : BloodGroup.values()) {
            assertThat(BloodGroup.fromCode(g.code())).isEqualTo(g);
        }
        assertThatThrownBy(() -> BloodGroup.fromCode("X+"))
                .isInstanceOf(IllegalArgumentException.class);
    }
}
