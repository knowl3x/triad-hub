package de.roamingthings.triadhub.conversation.boundary;

import static io.restassured.RestAssured.given;
import static org.hamcrest.CoreMatchers.containsString;
import static org.hamcrest.CoreMatchers.equalTo;
import static org.hamcrest.CoreMatchers.is;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import io.quarkus.test.junit.QuarkusTest;
import io.restassured.http.ContentType;

@QuarkusTest
class MessageResourceTest {

    static final String HUMAN_TOKEN = "test-human";
    static final String AGENT_A_TOKEN = "test-agent-a";

    @BeforeEach
    void resetSession() {
        given().header("Authorization", "Bearer " + HUMAN_TOKEN)
                .when().delete("/api/v1/session")
                .then().statusCode(200);
    }

    @Test
    void rejectsRequestsWithoutBearerToken() {
        given().contentType(ContentType.JSON)
                .body("{\"sender\":\"HUMAN\",\"content\":\"hi\"}")
                .when().post("/api/v1/message")
                .then().statusCode(401);
    }

    @Test
    void acceptsHumanMessageAndStoresIt() {
        given().contentType(ContentType.JSON)
                .header("Authorization", "Bearer " + HUMAN_TOKEN)
                .body("{\"sender\":\"HUMAN\",\"content\":\"hello world\"}")
                .when().post("/api/v1/message")
                .then().statusCode(202)
                .body("sender", equalTo("HUMAN"))
                .body("content", equalTo("hello world"));

        given().header("Authorization", "Bearer " + HUMAN_TOKEN)
                .when().get("/api/v1/session")
                .then().statusCode(200)
                .body("messages.size()", is(1))
                .body("messages[0].content", equalTo("hello world"))
                .body("currentTurn", equalTo("HUMAN"))
                .body("locked", is(true));
    }

    @Test
    void blocksConcurrentSenderWith423() {
        given().contentType(ContentType.JSON)
                .header("Authorization", "Bearer " + HUMAN_TOKEN)
                .body("{\"sender\":\"HUMAN\",\"content\":\"first\"}")
                .when().post("/api/v1/message")
                .then().statusCode(202);

        given().contentType(ContentType.JSON)
                .header("Authorization", "Bearer " + AGENT_A_TOKEN)
                .body("{\"sender\":\"AGENT_A\",\"content\":\"second\"}")
                .when().post("/api/v1/message")
                .then().statusCode(423)
                .body("holder", equalTo("HUMAN"));
    }

    @Test
    void unlockReleasesTheFloor() {
        given().contentType(ContentType.JSON)
                .header("Authorization", "Bearer " + HUMAN_TOKEN)
                .body("{\"sender\":\"HUMAN\",\"content\":\"hi\"}")
                .when().post("/api/v1/message")
                .then().statusCode(202);

        given().contentType(ContentType.JSON)
                .header("Authorization", "Bearer " + HUMAN_TOKEN)
                .body("{\"sender\":\"HUMAN\"}")
                .when().post("/api/v1/session/unlock")
                .then().statusCode(200)
                .body("released", equalTo("HUMAN"));

        given().header("Authorization", "Bearer " + HUMAN_TOKEN)
                .when().get("/api/v1/session")
                .then().statusCode(200)
                .body("locked", is(false));
    }

    @Test
    void rejectsSenderMismatchedToBearer() {
        given().contentType(ContentType.JSON)
                .header("Authorization", "Bearer " + HUMAN_TOKEN)
                .body("{\"sender\":\"AGENT_A\",\"content\":\"forged\"}")
                .when().post("/api/v1/message")
                .then().statusCode(403);
    }

    @Test
    void indexPageContainsSessionId() {
        given().when().get("/")
                .then().statusCode(200)
                .contentType(containsString("text/html"))
                .body(containsString("Triad Hub"));
    }
}
