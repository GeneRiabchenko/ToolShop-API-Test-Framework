package io.github.generiabchenko.toolshop.tests.contact;

import io.github.generiabchenko.toolshop.auth.TestUser;
import io.github.generiabchenko.toolshop.clients.MessagesClient;
import io.github.generiabchenko.toolshop.data.Lengths;
import io.github.generiabchenko.toolshop.specs.Specs;
import io.github.generiabchenko.toolshop.tests.BaseTwoUsersTest;
import io.qameta.allure.Description;
import io.qameta.allure.Feature;
import io.qameta.allure.Severity;
import io.qameta.allure.SeverityLevel;
import io.qameta.allure.Story;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.Map;
import java.util.stream.Stream;

import static io.github.generiabchenko.toolshop.config.Role.ADMIN;
import static io.restassured.module.jsv.JsonSchemaValidator.matchesJsonSchemaInClasspath;
import static org.hamcrest.Matchers.empty;
import static org.hamcrest.Matchers.equalTo;
import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.not;

/**
 * Contact form. The owner and a stranger are fresh users.
 * Note: a user who replied to a message cannot be deleted (409), so the stranger may stay on the server.
 */
@Feature("Contact")
class ContactTest extends BaseTwoUsersTest {

    private static final Lengths SUBJECT = Lengths.of(1, 120);
    private static final Lengths MESSAGE = Lengths.of(1, 250);

    private static Map<String, Object> message() {
        Map<String, Object> body = new HashMap<>();
        body.put("name", "Test Customer");
        body.put("email", "customer@example.com");
        body.put("subject", "customer-service");
        body.put("message", "Hello, this is a message from the API tests.");
        return body;
    }

    private static Map<String, Object> messageWith(String field, String value) {
        Map<String, Object> body = message();
        body.put(field, value);
        return body;
    }

    private MessagesClient messagesOf(TestUser user) {
        return new MessagesClient(as(user));
    }

    private String ownerMessage() {
        return messagesOf(owner).send(message()).then().statusCode(200).extract().path("id");
    }

    // ---- Level 1 ----

    @Test
    @Story("Contact CRUD")
    @Severity(SeverityLevel.BLOCKER)
    @DisplayName("A guest sends a message")
    void guestSendsMessage() {
        new MessagesClient(Specs.anonymous()).send(message())
            .then().statusCode(200)
            .body(matchesJsonSchemaInClasspath("schemas/message.json"))
            .body("status", equalTo("NEW"));
    }

    @Test
    @Story("Contact CRUD")
    @Severity(SeverityLevel.BLOCKER)
    @DisplayName("A customer sends a message, sees it in the list and reads it")
    void customerSendsAndReadsMessage() {
        String id = ownerMessage();

        messagesOf(owner).getAll().then().spec(Specs.ok()).body("data.id", hasItem(id));
        messagesOf(owner).get(id).then().spec(Specs.ok())
            .body("user_id", equalTo(owner.id()))
            .body("status", equalTo("NEW"));
    }

    @Test
    @Story("Contact CRUD")
    @Severity(SeverityLevel.CRITICAL)
    @DisplayName("Admin replies to a message and changes its status")
    void adminHandlesMessage() {
        assumeCredentials(ADMIN);
        String id = ownerMessage();
        MessagesClient admin = new MessagesClient(Specs.admin());

        admin.reply(id, "We are looking into it.").then().statusCode(201)
            .body("message", equalTo("We are looking into it."));
        admin.setStatus(id, "RESOLVED").then().spec(Specs.ok()).body("success", equalTo(true));
        admin.get(id).then().spec(Specs.ok()).body("status", equalTo("RESOLVED"));
    }

    @Test
    @Story("Contact CRUD")
    @Severity(SeverityLevel.NORMAL)
    @DisplayName("A file can be attached to a message")
    void fileIsAttached(@TempDir Path dir) throws IOException {
        String id = ownerMessage();
        Path file = Files.writeString(dir.resolve("note.txt"), "");

        new MessagesClient(Specs.anonymous()).attach(id, file.toFile())
            .then().statusCode(200);
    }

    // ---- Level 2: boundary values ----

    @ParameterizedTest(name = "{0} of {1} characters")
    @MethodSource("validLengths")
    @Story("Contact validation")
    @Severity(SeverityLevel.MINOR)
    @DisplayName("Field length inside the limits is accepted")
    void lengthWithinLimitsIsAccepted(String field, int length) {
        String value = Lengths.text(length);
        new MessagesClient(Specs.anonymous()).send(messageWith(field, value))
            .then().statusCode(200).body(field, equalTo(value));
    }

    @ParameterizedTest(name = "{0} of {1} characters")
    @MethodSource("invalidLengths")
    @Story("Contact validation")
    @Severity(SeverityLevel.MINOR)
    @DisplayName("Field length outside the limits is rejected with 422")
    void lengthOutsideLimitsIsRejected(String field, int length, String error) {
        new MessagesClient(Specs.anonymous()).send(messageWith(field, length == 0 ? "" : Lengths.text(length)))
            .then().statusCode(422).body(field, hasItem(error));
    }

    static Stream<Arguments> validLengths() {
        return Stream.of(
            SUBJECT.valid().mapToObj(n -> Arguments.of("subject", n)),
            MESSAGE.valid().mapToObj(n -> Arguments.of("message", n)),
            Stream.of(Arguments.of("name", 1), Arguments.of("name", 2))
        ).flatMap(s -> s);
    }

    static Stream<Arguments> invalidLengths() {
        return Stream.of(
            Arguments.of("subject", 0, "The subject field is required."),
            Arguments.of("subject", 121, Lengths.tooLong("subject", 120)),
            Arguments.of("message", 0, "The message field is required."),
            Arguments.of("message", 251, Lengths.tooLong("message", 250)),
            Arguments.of("name", 121, Lengths.tooLong("name", 120))
        );
    }

    @Test
    @Story("Contact validation")
    @Severity(SeverityLevel.NORMAL)
    @DisplayName("An invalid email is rejected")
    void invalidEmail() {
        new MessagesClient(Specs.anonymous()).send(messageWith("email", "not-an-email"))
            .then().statusCode(422).body("email", hasItem("The email field must be a valid email address."));
    }

    @Test
    @Story("Contact validation")
    @Severity(SeverityLevel.NORMAL)
    @DisplayName("An unknown status is rejected")
    void unknownStatus() {
        assumeCredentials(ADMIN);
        new MessagesClient(Specs.admin()).setStatus(ownerMessage(), "BOGUS")
            .then().statusCode(422).body("errors.status", hasItem("The selected status is invalid."));
    }

    @Test
    @Tag("known-issue")
    @Story("Contact validation")
    @Severity(SeverityLevel.NORMAL)
    @Description("The limit for name is 120, but a name of exactly 120 characters crashes the server (500). "
        + "Found by boundary value analysis. Expected: 200.")
    @DisplayName("[KNOWN ISSUE] A name of exactly 120 characters returns 500")
    void nameOfMaxLengthCausesServerError() {
        new MessagesClient(Specs.anonymous()).send(messageWith("name", Lengths.text(120)))
            .then().statusCode(500);
    }

    @Test
    @Tag("known-issue")
    @Story("Contact validation")
    @Description("The OpenAPI spec lists ON_HOLD as a message status, but the API rejects it (422).")
    @Severity(SeverityLevel.MINOR)
    @DisplayName("[KNOWN ISSUE] Status ON_HOLD from the spec is rejected")
    void onHoldStatusIsRejected() {
        assumeCredentials(ADMIN);
        new MessagesClient(Specs.admin()).setStatus(ownerMessage(), "ON_HOLD").then().statusCode(422);
    }

    // ---- Level 2: IDOR ----

    @Nested
    @Story("Contact IDOR")
    @DisplayName("Another user and the owner's message")
    class Idor {

        @Test
        @Severity(SeverityLevel.CRITICAL)
        @DisplayName("Another user cannot read the owner's message or see it in the list")
        void strangerCannotRead() {
            String id = ownerMessage();

            messagesOf(stranger).get(id).then().statusCode(200).body("$", empty());
            messagesOf(stranger).getAll().then().spec(Specs.ok()).body("data.id", not(hasItem(id)));
        }

        @Test
        @Tag("security-finding")
        @Severity(SeverityLevel.CRITICAL)
        @Description("IDOR: any logged-in user can reply to another user's message and change its status. "
            + "Expected: 403/404 (only the owner or an admin). The test pins the current behaviour.")
        @DisplayName("[SECURITY FINDING] Another user can reply to and change the status of the owner's message")
        void strangerCanReplyAndChangeStatus() {
            String id = ownerMessage();

            messagesOf(stranger).reply(id, "Reply from another user").then().statusCode(201);
            messagesOf(stranger).setStatus(id, "RESOLVED").then().statusCode(200);

            messagesOf(owner).get(id).then().spec(Specs.ok()).body("status", equalTo("RESOLVED"));
        }
    }
}
