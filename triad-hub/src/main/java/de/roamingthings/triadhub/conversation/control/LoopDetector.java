package de.roamingthings.triadhub.conversation.control;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import org.eclipse.microprofile.config.inject.ConfigProperty;
import org.jspecify.annotations.Nullable;

import de.roamingthings.triadhub.conversation.entity.LoopDetectionResult;
import de.roamingthings.triadhub.conversation.entity.Message;
import de.roamingthings.triadhub.conversation.entity.MessageType;
import de.roamingthings.triadhub.conversation.entity.Participant;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;

/// Scans the most recent messages for a back-and-forth loop between two
/// participants where consecutive replies from the same side are nearly identical.
///
/// Heuristic — chosen to match the recurring "API-error / ack" failure mode
/// observed previously: two agents ping-pong with the same content. Three
/// alternations of A↔B plus content similarity > 0.9 is enough signal to break.
@ApplicationScoped
public class LoopDetector {

    static final double SIMILARITY_THRESHOLD = 0.9;
    static final int MIN_ALTERNATIONS = 3;

    @Inject
    @ConfigProperty(name = "triad-hub.loop.window-size", defaultValue = "10")
    int windowSize;

    public Optional<LoopDetectionResult> analyze(List<Message> messages) {
        var window = tailWindow(messages);
        if (window.size() < MIN_ALTERNATIONS * 2) {
            return Optional.empty();
        }

        var pair = findAlternatingPair(window);
        if (pair == null) {
            return Optional.empty();
        }

        var participantMessages = filterPair(window, pair);
        var alternations = countAlternations(participantMessages);
        if (alternations < MIN_ALTERNATIONS) {
            return Optional.empty();
        }

        var maxSimilarity = maxSelfSimilarity(participantMessages);
        if (maxSimilarity <= SIMILARITY_THRESHOLD) {
            return Optional.empty();
        }

        return Optional.of(new LoopDetectionResult(
                pair.first(),
                pair.second(),
                alternations,
                maxSimilarity,
                participantMessages));
    }

    List<Message> tailWindow(List<Message> messages) {
        var filtered = messages.stream()
                .filter(m -> m.type() == MessageType.TEXT)
                .toList();
        var from = Math.max(0, filtered.size() - this.windowSize);
        return filtered.subList(from, filtered.size());
    }

    @Nullable
    Pair findAlternatingPair(List<Message> window) {
        var seen = new java.util.LinkedHashSet<Participant>();
        for (var message : window) {
            seen.add(message.sender());
            if (seen.size() > 2) {
                return null;
            }
        }
        if (seen.size() != 2) {
            return null;
        }
        var iter = seen.iterator();
        return new Pair(iter.next(), iter.next());
    }

    List<Message> filterPair(List<Message> window, Pair pair) {
        return window.stream()
                .filter(m -> m.sender() == pair.first() || m.sender() == pair.second())
                .toList();
    }

    int countAlternations(List<Message> messages) {
        if (messages.size() < 2) {
            return 0;
        }
        var alternations = 0;
        for (var i = 1; i < messages.size(); i++) {
            if (messages.get(i).sender() != messages.get(i - 1).sender()) {
                alternations++;
            }
        }
        return alternations;
    }

    double maxSelfSimilarity(List<Message> messages) {
        var bySender = new java.util.EnumMap<Participant, List<String>>(Participant.class);
        for (var message : messages) {
            bySender.computeIfAbsent(message.sender(), k -> new ArrayList<>()).add(message.content());
        }
        var max = 0.0;
        for (var entries : bySender.values()) {
            for (var i = 1; i < entries.size(); i++) {
                var similarity = normalizedSimilarity(entries.get(i - 1), entries.get(i));
                if (similarity > max) {
                    max = similarity;
                }
            }
        }
        return max;
    }

    static double normalizedSimilarity(String a, String b) {
        var maxLength = Math.max(a.length(), b.length());
        if (maxLength == 0) {
            return 1.0;
        }
        var distance = levenshtein(a, b);
        return 1.0 - ((double) distance / maxLength);
    }

    static int levenshtein(String a, String b) {
        var previous = new int[b.length() + 1];
        var current = new int[b.length() + 1];
        for (var j = 0; j <= b.length(); j++) {
            previous[j] = j;
        }
        for (var i = 1; i <= a.length(); i++) {
            current[0] = i;
            for (var j = 1; j <= b.length(); j++) {
                var cost = a.charAt(i - 1) == b.charAt(j - 1) ? 0 : 1;
                current[j] = Math.min(
                        Math.min(current[j - 1] + 1, previous[j] + 1),
                        previous[j - 1] + cost);
            }
            System.arraycopy(current, 0, previous, 0, current.length);
        }
        return previous[b.length()];
    }

    record Pair(Participant first, Participant second) {
    }
}
