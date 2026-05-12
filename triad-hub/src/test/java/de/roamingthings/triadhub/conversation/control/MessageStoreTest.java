package de.roamingthings.triadhub.conversation.control;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Instant;

import org.junit.jupiter.api.Test;

import de.roamingthings.triadhub.conversation.entity.Message;
import de.roamingthings.triadhub.conversation.entity.Participant;

class MessageStoreTest {

    @Test
    void appendsAndReturnsImmutableSnapshot() {
        var store = new MessageStore();
        var first = Message.text(Participant.HUMAN, "hi");
        var second = Message.text(Participant.AGENT_A, "hello");
        store.add(first);
        store.add(second);

        var snapshot = store.all();

        assertThat(snapshot).containsExactly(first, second);
        assertThat(store.size()).isEqualTo(2);
    }

    @Test
    void sinceReturnsOnlyMessagesAfterCutoff() throws Exception {
        var store = new MessageStore();
        store.add(Message.text(Participant.HUMAN, "old"));
        Thread.sleep(5);
        var cutoff = Instant.now();
        Thread.sleep(5);
        var fresh = Message.text(Participant.AGENT_A, "new");
        store.add(fresh);

        assertThat(store.since(cutoff)).containsExactly(fresh);
    }

    @Test
    void clearEmptiesTheStore() {
        var store = new MessageStore();
        store.add(Message.text(Participant.HUMAN, "hi"));

        store.clear();

        assertThat(store.all()).isEmpty();
    }
}
