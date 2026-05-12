package de.roamingthings.triadhub.conversation.control;

import static java.lang.System.Logger.Level.WARNING;

import org.jspecify.annotations.Nullable;

import de.roamingthings.triadhub.conversation.entity.LoopDetectionResult;
import de.roamingthings.triadhub.conversation.entity.Message;
import de.roamingthings.triadhub.conversation.entity.MessageType;
import de.roamingthings.triadhub.conversation.entity.Participant;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;

/// Inbound message workflow: claim-or-keep the floor, append, broadcast,
/// run loop detection, and emit a `LOOP_BREAK` if the heuristic fires.
@ApplicationScoped
public class ConversationFlow {

    static final System.Logger LOGGER = System.getLogger(ConversationFlow.class.getName());

    @Inject
    MessageStore messages;

    @Inject
    TurnCoordinator turns;

    @Inject
    LoopDetector loops;

    @Inject
    SseBroadcaster broadcaster;

    public SubmitResult submit(Participant sender, String content) {
        var current = this.turns.current();
        if (current != null && current != sender) {
            return new SubmitResult.Locked(current);
        }

        this.turns.claim(sender);

        var message = Message.text(sender, content);
        this.messages.add(message);
        this.broadcaster.publish(message);

        var detection = this.loops.analyze(this.messages.all());
        if (detection.isPresent()) {
            var loopBreak = breakLoop(detection.get());
            return new SubmitResult.LoopBroken(message, loopBreak, detection.get());
        }

        return new SubmitResult.Accepted(message);
    }

    public ClaimResult claim(Participant participant) {
        var claimed = this.turns.claim(participant);
        if (claimed) {
            return new ClaimResult.Claimed(participant);
        }
        var holder = this.turns.current();
        if (holder == participant) {
            return new ClaimResult.AlreadyHeld(participant);
        }
        return new ClaimResult.HeldByOther(holder);
    }

    public ReleaseResult release(Participant participant) {
        if (this.turns.release(participant)) {
            return new ReleaseResult.Released(participant);
        }
        return new ReleaseResult.NotHolder(this.turns.current());
    }

    Message breakLoop(LoopDetectionResult detection) {
        var content = "Loop detected between %s and %s. Human, please intervene."
                .formatted(detection.first(), detection.second());
        LOGGER.log(WARNING, "loop detected: {0}", content);
        var loopBreak = Message.of(Participant.HUMAN, content, MessageType.LOOP_BREAK);
        this.messages.add(loopBreak);
        this.broadcaster.publish(loopBreak);
        this.turns.forceRelease();
        this.turns.claim(Participant.HUMAN);
        return loopBreak;
    }

    public sealed interface SubmitResult {
        record Accepted(Message message) implements SubmitResult {
        }

        record Locked(Participant holder) implements SubmitResult {
        }

        record LoopBroken(Message message, Message loopBreak, LoopDetectionResult detection)
                implements SubmitResult {
        }
    }

    public sealed interface ClaimResult {
        record Claimed(Participant participant) implements ClaimResult {
        }

        record AlreadyHeld(Participant participant) implements ClaimResult {
        }

        record HeldByOther(@Nullable Participant holder) implements ClaimResult {
        }
    }

    public sealed interface ReleaseResult {
        record Released(Participant participant) implements ReleaseResult {
        }

        record NotHolder(@Nullable Participant holder) implements ReleaseResult {
        }
    }
}
