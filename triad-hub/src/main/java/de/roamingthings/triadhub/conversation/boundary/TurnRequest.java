package de.roamingthings.triadhub.conversation.boundary;

import de.roamingthings.triadhub.conversation.entity.Participant;

public record TurnRequest(Participant sender) {
}
