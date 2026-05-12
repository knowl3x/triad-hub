package de.roamingthings.triadhub.conversation.boundary;

import de.roamingthings.triadhub.conversation.control.ConversationFlow;
import de.roamingthings.triadhub.conversation.control.SingleSessionManager;
import de.roamingthings.triadhub.conversation.entity.Session;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import jakarta.ws.rs.BadRequestException;
import jakarta.ws.rs.Consumes;
import jakarta.ws.rs.DELETE;
import jakarta.ws.rs.ForbiddenException;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.POST;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.container.ContainerRequestContext;
import jakarta.ws.rs.core.Context;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;

@Path("/api/v1/session")
@Consumes(MediaType.APPLICATION_JSON)
@Produces(MediaType.APPLICATION_JSON)
@ApplicationScoped
public class SessionResource {

    @Inject
    SingleSessionManager sessions;

    @Inject
    ConversationFlow flow;

    @GET
    public Session current() {
        return this.sessions.current();
    }

    @DELETE
    public Session reset() {
        return this.sessions.reset();
    }

    @POST
    @Path("lock")
    public Response lock(TurnRequest body, @Context ContainerRequestContext context) {
        var sender = MessageResource.authenticatedSender(context);
        requireMatchingSender(body, sender);
        return switch (this.flow.claim(sender)) {
            case ConversationFlow.ClaimResult.Claimed claimed ->
                    Response.ok(java.util.Map.of("holder", claimed.participant())).build();
            case ConversationFlow.ClaimResult.AlreadyHeld held ->
                    Response.ok(java.util.Map.of("holder", held.participant())).build();
            case ConversationFlow.ClaimResult.HeldByOther other ->
                    Response.status(423).entity(java.util.Map.of("holder", other.holder())).build();
        };
    }

    @POST
    @Path("unlock")
    public Response unlock(TurnRequest body, @Context ContainerRequestContext context) {
        var sender = MessageResource.authenticatedSender(context);
        requireMatchingSender(body, sender);
        return switch (this.flow.release(sender)) {
            case ConversationFlow.ReleaseResult.Released released ->
                    Response.ok(java.util.Map.of("released", released.participant())).build();
            case ConversationFlow.ReleaseResult.NotHolder other ->
                    Response.status(Response.Status.CONFLICT)
                            .entity(java.util.Map.of("holder", other.holder()))
                            .build();
        };
    }

    static void requireMatchingSender(TurnRequest body, java.lang.Enum<?> authenticatedSender) {
        if (body == null || body.sender() == null) {
            throw new BadRequestException("sender is required");
        }
        if (body.sender() != authenticatedSender) {
            throw new ForbiddenException("token does not match sender");
        }
    }
}
