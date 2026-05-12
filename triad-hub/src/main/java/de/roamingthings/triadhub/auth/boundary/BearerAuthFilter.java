package de.roamingthings.triadhub.auth.boundary;

import java.io.IOException;

import de.roamingthings.triadhub.auth.control.TokenRegistry;
import jakarta.inject.Inject;
import jakarta.ws.rs.container.ContainerRequestContext;
import jakarta.ws.rs.container.ContainerRequestFilter;
import jakarta.ws.rs.core.HttpHeaders;
import jakarta.ws.rs.core.Response;
import jakarta.ws.rs.ext.Provider;

/// Maps every `/api/*` request's `Authorization: Bearer …` header to a
/// participant and stores the resolved identity on the request context under
/// [#AUTHENTICATED_PARTICIPANT]. Unauthenticated requests are rejected with 401.
///
/// The SSE endpoint is intentionally excluded so the browser can connect
/// without forging custom headers; agents use the REST endpoints which are
/// fully authenticated.
@Provider
public class BearerAuthFilter implements ContainerRequestFilter {

    public static final String AUTHENTICATED_PARTICIPANT = "triad-hub.authenticatedParticipant";
    static final String BEARER_PREFIX = "Bearer ";

    @Inject
    TokenRegistry tokens;

    @Override
    public void filter(ContainerRequestContext context) throws IOException {
        var path = context.getUriInfo().getPath();
        if (!path.startsWith("api/") && !path.startsWith("/api/")) {
            return;
        }
        var header = context.getHeaderString(HttpHeaders.AUTHORIZATION);
        if (header == null || !header.startsWith(BEARER_PREFIX)) {
            context.abortWith(Response.status(Response.Status.UNAUTHORIZED).build());
            return;
        }
        var token = header.substring(BEARER_PREFIX.length()).trim();
        var participant = this.tokens.resolve(token);
        if (participant.isEmpty()) {
            context.abortWith(Response.status(Response.Status.UNAUTHORIZED).build());
            return;
        }
        context.setProperty(AUTHENTICATED_PARTICIPANT, participant.get());
    }
}
