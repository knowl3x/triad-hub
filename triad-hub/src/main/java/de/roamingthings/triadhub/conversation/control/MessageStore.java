package de.roamingthings.triadhub.conversation.control;

import java.time.Instant;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

import de.roamingthings.triadhub.conversation.entity.Message;
import jakarta.enterprise.context.ApplicationScoped;

/// Append-only, thread-safe log of messages for the single active session.
///
/// Backed by [CopyOnWriteArrayList] so iteration during broadcast cannot
/// observe concurrent appends and snapshots can be returned without copying.
@ApplicationScoped
public class MessageStore {

    CopyOnWriteArrayList<Message> messages = new CopyOnWriteArrayList<>();

    public void add(Message message) {
        this.messages.add(message);
    }

    public List<Message> all() {
        return List.copyOf(this.messages);
    }

    public void clear() {
        this.messages.clear();
    }

    public List<Message> since(Instant cutoff) {
        return this.messages.stream()
                .filter(m -> m.timestamp().isAfter(cutoff))
                .toList();
    }

    public int size() {
        return this.messages.size();
    }
}
