package com.bloodlink.request;

import com.bloodlink.common.Enums.RequestStatus;
import com.bloodlink.common.error.ApiException;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** Request state machine (architecture §3.2): only declared transitions are legal. */
class BloodRequestTransitionTest {

    private BloodRequest pending() {
        BloodRequest r = new BloodRequest();
        r.setTrackingCode("BL-TEST0001");
        return r;   // defaults to PENDING
    }

    @Test
    void pendingCanBeApprovedRejectedOrCancelled() {
        assertThat(pending().transitionTo(RequestStatus.APPROVED)).isEqualTo(RequestStatus.PENDING);
        assertThat(pending().transitionTo(RequestStatus.REJECTED)).isEqualTo(RequestStatus.PENDING);
        assertThat(pending().transitionTo(RequestStatus.CANCELLED)).isEqualTo(RequestStatus.PENDING);
    }

    @Test
    void pendingCannotJumpStraightToFulfilled() {
        assertThatThrownBy(() -> pending().transitionTo(RequestStatus.FULFILLED))
                .isInstanceOf(ApiException.class)
                .hasMessageContaining("cannot move");
    }

    @Test
    void approvedFlowsToPartialThenFulfilled() {
        BloodRequest r = pending();
        r.transitionTo(RequestStatus.APPROVED);
        r.transitionTo(RequestStatus.PARTIALLY_FULFILLED);
        r.transitionTo(RequestStatus.FULFILLED);
        assertThat(r.getStatus()).isEqualTo(RequestStatus.FULFILLED);
    }

    @Test
    void terminalStatesAreFinal() {
        BloodRequest r = pending();
        r.transitionTo(RequestStatus.REJECTED);
        assertThatThrownBy(() -> r.transitionTo(RequestStatus.APPROVED))
                .isInstanceOf(ApiException.class);
    }

    @Test
    void fulfilledCannotBeReopened() {
        BloodRequest r = pending();
        r.transitionTo(RequestStatus.APPROVED);
        r.transitionTo(RequestStatus.FULFILLED);
        assertThatThrownBy(() -> r.transitionTo(RequestStatus.CANCELLED))
                .isInstanceOf(ApiException.class);
    }
}
