package de.roamingthings.triadhub.conversation.control;

import java.util.concurrent.atomic.AtomicReference;

import org.jspecify.annotations.Nullable;

import de.roamingthings.triadhub.conversation.entity.Participant;
import jakarta.enterprise.context.ApplicationScoped;

/// Tracks which participant currently "has the floor".
///
/// Only the holder may release the floor; other participants are rejected.
/// The hub is the single source of truth — agents never share state.
@ApplicationScoped
public class TurnCoordinator {

    AtomicReference<@Nullable Participant> holder = new AtomicReference<>();

    public boolean claim(Participant participant) {
        return this.holder.compareAndSet(null, participant);
    }

    public boolean release(Participant participant) {
        return this.holder.compareAndSet(participant, null);
    }

    public void forceRelease() {
        this.holder.set(null);
    }

    public @Nullable Participant current() {
        return this.holder.get();
    }

    public boolean available() {
        return this.holder.get() == null;
    }

    public boolean heldBy(Participant participant) {
        return this.holder.get() == participant;
    }
}
