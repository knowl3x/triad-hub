package de.roamingthings.triadhub.conversation.control;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import de.roamingthings.triadhub.conversation.entity.Message;
import de.roamingthings.triadhub.conversation.entity.Participant;

class SingleSessionManagerTest {

    SingleSessionManager sessions = new SingleSessionManager();

    @BeforeEach
    void wire() {
        this.sessions.messages = new MessageStore();
        this.sessions.turns = new TurnCoordinator();
        this.sessions.initialize();
    }

    @Test
    void currentReflectsStoredMessagesAndTurnHolder() {
        this.sessions.messages.add(Message.text(Participant.HUMAN, "hi"));
        this.sessions.turns.claim(Participant.AGENT_A);

        var snapshot = this.sessions.current();

        assertThat(snapshot.messages()).hasSize(1);
        assertThat(snapshot.currentTurn()).isEqualTo(Participant.AGENT_A);
        assertThat(snapshot.locked()).isTrue();
    }

    @Test
    void resetCreatesNewSessionAndClearsState() {
        var originalId = this.sessions.currentId();
        this.sessions.messages.add(Message.text(Participant.HUMAN, "hi"));
        this.sessions.turns.claim(Participant.AGENT_A);

        var fresh = this.sessions.reset();

        assertThat(fresh.id()).isNotEqualTo(originalId);
        assertThat(this.sessions.current().messages()).isEmpty();
        assertThat(this.sessions.current().currentTurn()).isNull();
        assertThat(this.sessions.current().locked()).isFalse();
    }
}
