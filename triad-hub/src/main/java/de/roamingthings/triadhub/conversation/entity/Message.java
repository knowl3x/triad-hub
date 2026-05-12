package de.roamingthings.triadhub.conversation.entity;

import java.time.Instant;
import java.util.UUID;

public record Message(
        UUID id,
        Instant timestamp,
        Participant sender,
        String content,
        MessageType type) {

    public static Message of(Participant sender, String content, MessageType type) {
        return new Message(UUID.randomUUID(), Instant.now(), sender, content, type);
    }

    public static Message text(Participant sender, String content) {
        return of(sender, content, MessageType.TEXT);
    }

    public static Message system(String content) {
        return of(Participant.HUMAN, content, MessageType.SYSTEM);
    }

    public static Message loopBreak(String content) {
        return of(Participant.HUMAN, content, MessageType.LOOP_BREAK);
    }
}
