package de.roamingthings.triadhub.conversation.boundary;

import static io.restassured.RestAssured.given;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.fail;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.Objects;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;

import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import io.quarkus.test.common.http.TestHTTPResource;
import io.quarkus.test.junit.QuarkusTest;
import io.restassured.http.ContentType;

@QuarkusTest
class SseResourceTest {

    static final String HUMAN_TOKEN = "test-human";
    static final String AGENT_A_TOKEN = "test-agent-a";

    @TestHTTPResource
    @Nullable
    URI baseUri;

    @BeforeEach
    void resetSession() {
        given().header("Authorization", "Bearer " + HUMAN_TOKEN)
                .when().delete("/api/v1/session")
                .then().statusCode(200);
    }

    @Test
    void streamsSessionStateOnConnectAndBroadcastsMessagesToOtherParticipants() throws Exception {
        var sessionId = given().header("Authorization", "Bearer " + HUMAN_TOKEN)
                .when().get("/api/v1/session")
                .then().statusCode(200)
                .extract().jsonPath().getString("id");

        var sawSessionState = new CountDownLatch(1);
        var sawAgentMessage = new CountDownLatch(1);
        var capturedBody = new AtomicReference<String>("");

        var client = HttpClient.newHttpClient();
        var request = HttpRequest.newBuilder()
                .uri(Objects.requireNonNull(this.baseUri).resolve("/sse/session/" + sessionId + "?participant=HUMAN"))
                .header("Accept", "text/event-stream")
                .timeout(Duration.ofSeconds(10))
                .build();

        var future = client.sendAsync(request, HttpResponse.BodyHandlers.ofLines())
                .thenAccept(response -> response.body().forEach(line -> {
                    capturedBody.updateAndGet(prev -> prev + line + "\n");
                    var normalized = line.replace(" ", "");
                    if (normalized.equals("event:session-state")) {
                        sawSessionState.countDown();
                    }
                    if (normalized.equals("event:message")) {
                        sawAgentMessage.countDown();
                    }
                }));

        assertThat(sawSessionState.await(5, TimeUnit.SECONDS))
                .as("expected session-state event in: %s", capturedBody.get())
                .isTrue();

        given().contentType(ContentType.JSON)
                .header("Authorization", "Bearer " + AGENT_A_TOKEN)
                .body("{\"sender\":\"AGENT_A\",\"content\":\"hello human\"}")
                .when().post("/api/v1/message")
                .then().statusCode(202);

        if (!sawAgentMessage.await(5, TimeUnit.SECONDS)) {
            fail("expected message event in: %s".formatted(capturedBody.get()));
        }

        future.cancel(true);
    }
}
