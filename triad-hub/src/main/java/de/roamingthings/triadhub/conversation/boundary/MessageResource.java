package de.roamingthings.triadhub.conversation.boundary;

import de.roamingthings.triadhub.auth.boundary.BearerAuthFilter;
import de.roamingthings.triadhub.conversation.control.ConversationFlow;
import de.roamingthings.triadhub.conversation.entity.Participant;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import jakarta.ws.rs.BadRequestException;
import jakarta.ws.rs.Consumes;
import jakarta.ws.rs.ForbiddenException;
import jakarta.ws.rs.POST;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.core.Context;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;
import jakarta.ws.rs.container.ContainerRequestContext;

@Path("/api/v1/message")
@Consumes(MediaType.APPLICATION_JSON)
@Produces(MediaType.APPLICATION_JSON)
@ApplicationScoped
public class MessageResource {

    @Inject
    ConversationFlow flow;

    @POST
    public Response submit(SubmitRequest body, @Context ContainerRequestContext context) {
        if (body == null || body.content() == null || body.content().isBlank()) {
            throw new BadRequestException("content is required");
        }
        var sender = authenticatedSender(context);
        if (sender != body.sender()) {
            throw new ForbiddenException("token does not match sender");
        }
        return switch (this.flow.submit(sender, body.content())) {
            case ConversationFlow.SubmitResult.Accepted accepted ->
                    Response.accepted(accepted.message()).build();
            case ConversationFlow.SubmitResult.Locked locked ->
                    Response.status(423).entity(java.util.Map.of("holder", locked.holder())).build();
            case ConversationFlow.SubmitResult.LoopBroken broken ->
                    Response.status(Response.Status.CONFLICT)
                            .entity(java.util.Map.of(
                                    "message", broken.message(),
                                    "loopBreak", broken.loopBreak()))
                            .build();
        };
    }

    static Participant authenticatedSender(ContainerRequestContext context) {
        var participant = context.getProperty(BearerAuthFilter.AUTHENTICATED_PARTICIPANT);
        if (participant instanceof Participant p) {
            return p;
        }
        throw new ForbiddenException();
    }
}
