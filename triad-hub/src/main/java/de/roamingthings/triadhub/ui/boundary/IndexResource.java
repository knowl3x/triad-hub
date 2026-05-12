package de.roamingthings.triadhub.ui.boundary;

import de.roamingthings.triadhub.conversation.control.SingleSessionManager;
import io.quarkus.qute.CheckedTemplate;
import io.quarkus.qute.TemplateInstance;
import jakarta.inject.Inject;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.core.MediaType;

@Path("/")
public class IndexResource {

    @Inject
    SingleSessionManager sessions;

    @CheckedTemplate
    static class Templates {
        public static native TemplateInstance index(String sessionId);
    }

    @GET
    @Produces(MediaType.TEXT_HTML)
    public TemplateInstance index() {
        return Templates.index(this.sessions.currentId().toString());
    }
}
