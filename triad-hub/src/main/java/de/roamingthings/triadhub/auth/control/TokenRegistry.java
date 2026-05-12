package de.roamingthings.triadhub.auth.control;

import java.util.EnumMap;
import java.util.Map;
import java.util.Optional;

import org.eclipse.microprofile.config.inject.ConfigProperty;
import org.jspecify.annotations.Nullable;

import de.roamingthings.triadhub.conversation.entity.Participant;
import jakarta.annotation.PostConstruct;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;

/// Resolves bearer tokens to participants.
///
/// Empty token values are treated as "not configured" and never match, so a
/// missing env var does not silently authenticate a request as that participant.
@ApplicationScoped
public class TokenRegistry {

    @Inject
    @ConfigProperty(name = "triad-hub.token.human", defaultValue = "")
    String humanToken;

    @Inject
    @ConfigProperty(name = "triad-hub.token.agent-a", defaultValue = "")
    String agentAToken;

    @Inject
    @ConfigProperty(name = "triad-hub.token.agent-b", defaultValue = "")
    String agentBToken;

    Map<Participant, String> tokens = new EnumMap<>(Participant.class);

    @PostConstruct
    void initialize() {
        register(Participant.HUMAN, this.humanToken);
        register(Participant.AGENT_A, this.agentAToken);
        register(Participant.AGENT_B, this.agentBToken);
    }

    void register(Participant participant, @Nullable String token) {
        if (token != null && !token.isBlank()) {
            this.tokens.put(participant, token);
        }
    }

    public Optional<Participant> resolve(String bearerToken) {
        return this.tokens.entrySet().stream()
                .filter(entry -> entry.getValue().equals(bearerToken))
                .map(Map.Entry::getKey)
                .findFirst();
    }

    public boolean isConfigured(Participant participant) {
        return this.tokens.containsKey(participant);
    }
}
