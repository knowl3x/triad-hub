package de.roamingthings.triadhub.conversation.entity;

import java.util.List;

public record LoopDetectionResult(
        Participant first,
        Participant second,
        int alternations,
        double maxSimilarity,
        List<Message> evidence) {
}
