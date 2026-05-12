package de.roamingthings.triadhub.conversation.control;

import java.time.Instant;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicReference;

import de.roamingthings.triadhub.conversation.entity.Session;
import jakarta.annotation.PostConstruct;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;

/// Enforces the invariant that exactly one [Session] exists at a time.
///
/// Reset replaces the session and clears the message log; turn ownership is
/// dropped because the session-id contract guarantees a fresh conversation.
@ApplicationScoped
public class SingleSessionManager {

    @Inject
    MessageStore messages;

    @Inject
    TurnCoordinator turns;

    AtomicReference<Session> session = new AtomicReference<>();

    @PostConstruct
    void initialize() {
        this.session.set(Session.empty());
    }

    public Session current() {
        return new Session(
                this.session.get().id(),
                this.session.get().createdAt(),
                this.messages.all(),
                this.turns.current(),
                !this.turns.available());
    }

    public UUID currentId() {
        return this.session.get().id();
    }

    public Session reset() {
        var fresh = new Session(UUID.randomUUID(), Instant.now(), java.util.List.of(), null, false);
        this.session.set(fresh);
        this.messages.clear();
        this.turns.forceRelease();
        return fresh;
    }
}
