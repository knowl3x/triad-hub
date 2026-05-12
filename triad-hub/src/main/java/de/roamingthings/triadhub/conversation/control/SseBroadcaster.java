package de.roamingthings.triadhub.conversation.control;

import de.roamingthings.triadhub.conversation.entity.Message;
import de.roamingthings.triadhub.conversation.entity.Participant;
import io.smallrye.mutiny.Multi;
import io.smallrye.mutiny.operators.multi.processors.BroadcastProcessor;
import jakarta.enterprise.context.ApplicationScoped;

/// Fan-out of newly accepted messages to all subscribed SSE clients.
///
/// Subscribers filter out their own participant identity to avoid echoing
/// a sender's own message back to them.
@ApplicationScoped
public class SseBroadcaster {

    BroadcastProcessor<Message> processor = BroadcastProcessor.create();

    public void publish(Message message) {
        this.processor.onNext(message);
    }

    public Multi<Message> stream(Participant subscriber) {
        return this.processor.filter(message -> message.sender() != subscriber);
    }
}
