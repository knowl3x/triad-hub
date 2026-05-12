package de.roamingthings.triadhub.conversation.entity;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

import org.jspecify.annotations.Nullable;

public record Session(
        UUID id,
        Instant createdAt,
        List<Message> messages,
        @Nullable Participant currentTurn,
        boolean locked) {

    public static Session empty() {
        return new Session(UUID.randomUUID(), Instant.now(), List.of(), null, false);
    }
}
