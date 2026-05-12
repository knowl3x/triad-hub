package de.roamingthings.triadhub.conversation.boundary;

import java.util.UUID;

import org.jboss.resteasy.reactive.RestStreamElementType;

import de.roamingthings.triadhub.conversation.control.SingleSessionManager;
import de.roamingthings.triadhub.conversation.control.SseBroadcaster;
import de.roamingthings.triadhub.conversation.entity.Participant;
import io.smallrye.mutiny.Multi;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.PathParam;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.QueryParam;
import jakarta.ws.rs.core.Context;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.sse.OutboundSseEvent;
import jakarta.ws.rs.sse.Sse;

/// Server-Sent Events stream of the shared session for one participant.
///
/// On connect the client receives a `session-state` event with the full
/// current session, then a stream of `message` events for every new message
/// authored by anyone else. Reconnects from EventSource clients are handled by
/// resending session-state — there is no replay log to truncate against
/// `Last-Event-ID` because the initial state always contains everything.
@Path("/sse/session")
@ApplicationScoped
public class SseResource {

    @Inject
    SingleSessionManager sessions;

    @Inject
    SseBroadcaster broadcaster;

    @GET
    @Path("/{sessionId}")
    @Produces(MediaType.SERVER_SENT_EVENTS)
    @RestStreamElementType(MediaType.APPLICATION_JSON)
    public Multi<OutboundSseEvent> stream(
            @PathParam("sessionId") UUID sessionId,
            @QueryParam("participant") Participant participant,
            @Context Sse sse) {

        var snapshot = sse.newEventBuilder()
                .name("session-state")
                .data(this.sessions.current())
                .mediaType(MediaType.APPLICATION_JSON_TYPE)
                .build();

        var live = this.broadcaster.stream(participant)
                .map(message -> sse.newEventBuilder()
                        .name("message")
                        .id(message.id().toString())
                        .data(message)
                        .mediaType(MediaType.APPLICATION_JSON_TYPE)
                        .build());

        return Multi.createBy().concatenating()
                .streams(Multi.createFrom().item(snapshot), live);
    }
}
