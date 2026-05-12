package de.roamingthings.triadhub.conversation.control;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import de.roamingthings.triadhub.conversation.entity.Message;
import de.roamingthings.triadhub.conversation.entity.Participant;

class LoopDetectorTest {

    LoopDetector detector = new LoopDetector();

    @BeforeEach
    void configure() {
        this.detector.windowSize = 10;
    }

    @Test
    void detectsNearIdenticalAlternations() {
        var messages = pingPong(Participant.AGENT_A, Participant.AGENT_B,
                "API rate limit exceeded", "API rate limit exceeded", 4);

        var result = this.detector.analyze(messages);

        assertThat(result).isPresent();
        assertThat(result.get().alternations()).isGreaterThanOrEqualTo(3);
        assertThat(result.get().maxSimilarity()).isGreaterThan(0.9);
    }

    @Test
    void ignoresDistinctContent() {
        var aTexts = List.of(
                "What's the weather like today?",
                "Can you summarize the article?",
                "List the open tickets",
                "What is the build status?");
        var bTexts = List.of(
                "Sunny with a chance of rain in the afternoon",
                "The article argues for stronger encryption in messaging apps",
                "Ticket-42 (auth), ticket-87 (UI freeze), ticket-103 (CI flake)",
                "Build green; coverage at 87%");
        var messages = new ArrayList<Message>();
        for (var i = 0; i < aTexts.size(); i++) {
            messages.add(Message.text(Participant.AGENT_A, aTexts.get(i)));
            messages.add(Message.text(Participant.AGENT_B, bTexts.get(i)));
        }

        var result = this.detector.analyze(messages);

        assertThat(result).isEmpty();
    }

    @Test
    void ignoresConversationsWithMoreThanTwoParticipants() {
        var messages = new ArrayList<Message>();
        for (var i = 0; i < 4; i++) {
            messages.add(Message.text(Participant.AGENT_A, "ping"));
            messages.add(Message.text(Participant.AGENT_B, "ping"));
        }
        messages.add(Message.text(Participant.HUMAN, "intervene"));

        var result = this.detector.analyze(messages);

        assertThat(result).isEmpty();
    }

    static List<Message> pingPong(Participant first, Participant second, String firstText,
                                   String secondText, int rounds) {
        var messages = new ArrayList<Message>();
        for (var i = 0; i < rounds; i++) {
            messages.add(Message.text(first, firstText));
            messages.add(Message.text(second, secondText));
        }
        return messages;
    }
}
