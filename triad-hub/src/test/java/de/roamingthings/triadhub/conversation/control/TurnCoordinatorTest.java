package de.roamingthings.triadhub.conversation.control;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

import de.roamingthings.triadhub.conversation.entity.Participant;

class TurnCoordinatorTest {

    @Test
    void firstClaimerWinsTheFloor() {
        var turns = new TurnCoordinator();

        assertThat(turns.claim(Participant.HUMAN)).isTrue();
        assertThat(turns.current()).isEqualTo(Participant.HUMAN);
        assertThat(turns.available()).isFalse();
    }

    @Test
    void secondClaimerCannotTakeTheFloor() {
        var turns = new TurnCoordinator();
        turns.claim(Participant.HUMAN);

        assertThat(turns.claim(Participant.AGENT_A)).isFalse();
        assertThat(turns.current()).isEqualTo(Participant.HUMAN);
    }

    @Test
    void onlyHolderCanRelease() {
        var turns = new TurnCoordinator();
        turns.claim(Participant.AGENT_A);

        assertThat(turns.release(Participant.HUMAN)).isFalse();
        assertThat(turns.release(Participant.AGENT_A)).isTrue();
        assertThat(turns.available()).isTrue();
    }
}
