package io.github.generiabchenko.toolshop.tests.users;

import io.github.generiabchenko.toolshop.auth.TestUser;
import io.github.generiabchenko.toolshop.auth.TestUsers;
import io.github.generiabchenko.toolshop.clients.UsersClient;
import io.github.generiabchenko.toolshop.models.UserRequest;
import io.github.generiabchenko.toolshop.specs.Specs;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import io.qameta.allure.Description;
import io.qameta.allure.Feature;
import io.qameta.allure.Severity;
import io.qameta.allure.SeverityLevel;
import io.qameta.allure.Story;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.util.HashMap;
import java.util.Map;

import static io.restassured.RestAssured.given;
import static org.hamcrest.Matchers.equalTo;

/**
 * A customer must not be able to make themselves an admin.
 * <p>
 * The update endpoints react to a {@code role} field, which looks alarming, so these tests confirm the
 * customer gains no admin rights by any route. The admin-only endpoint {@code GET /users} is the probe:
 * it stays 403 even with a token issued after the attempt.
 * <p>
 * The API handles the field three different ways: {@code PUT} rejects it (403), {@code PATCH} and
 * {@code register} answer success but ignore it. None escalates; the inconsistency is pinned below.
 */
@Feature("User")
@Story("Privilege escalation")
class PrivilegeEscalationTest extends BaseUsersTest {

    private static final TypeReference<Map<String, Object>> AS_MAP = new TypeReference<>() {
    };

    private void assertNotAdmin(TestUser user) {
        // a brand-new token, so a changed role would show up here
        new UsersClient(Specs.withToken(user.login())).getAll()
            .then().statusCode(403).body("message", equalTo("Forbidden"));
    }

    @Test
    @Severity(SeverityLevel.BLOCKER)
    @DisplayName("PATCH role=admin answers success but grants no admin rights")
    void patchRoleDoesNotEscalate() {
        TestUser user = registerValid();
        assertNotAdmin(user);

        given().spec(Specs.withToken(user.login())).body(Map.of("role", "admin"))
            .when().patch("/users/{id}", user.id())
            .then().statusCode(200).body("success", equalTo(true));

        assertNotAdmin(user);
    }

    @Test
    @Severity(SeverityLevel.CRITICAL)
    @DisplayName("PUT with a role field is rejected and grants no admin rights")
    void putRoleIsRejected() {
        TestUser user = registerValid();

        given().spec(Specs.withToken(user.login()))
            .body(merge(UserRequest.valid().withEmail(user.email()).withPassword(null), "role", "admin"))
            .when().put("/users/{id}", user.id())
            .then().statusCode(403).body("error", equalTo("Only admins can update the role."));

        assertNotAdmin(user);
    }

    @Test
    @Severity(SeverityLevel.CRITICAL)
    @DisplayName("Registering with a role field does not create an admin")
    void registerWithRoleDoesNotEscalate() {
        UserRequest request = UserRequest.valid();

        String id = given().spec(Specs.anonymous()).body(merge(request, "role", "admin"))
            .when().post("/users/register").then().statusCode(201).extract().path("id");
        TestUser user = new TestUser(id, request.email(), request.password(), null, null);
        onCleanup(() -> TestUsers.delete(user));

        assertNotAdmin(user);
    }

    @Test
    @Tag("known-issue")
    @Severity(SeverityLevel.MINOR)
    @Description("The role field is handled inconsistently: PUT rejects it with 403 \"Only admins can "
        + "update the role\", while PATCH answers 200 success and silently ignores it. Neither escalates, "
        + "but PATCH should reject the field the same way. The test pins the current behaviour.")
    @DisplayName("[KNOWN ISSUE] PUT rejects a role change, PATCH silently ignores it")
    void putAndPatchHandleRoleDifferently() {
        TestUser user = registerValid();
        Map<String, Object> withRole = merge(UserRequest.valid().withEmail(user.email()).withPassword(null),
            "role", "admin");

        given().spec(Specs.withToken(user.login())).body(withRole)
            .when().put("/users/{id}", user.id()).then().statusCode(403);
        given().spec(Specs.withToken(user.login())).body(Map.of("role", "admin"))
            .when().patch("/users/{id}", user.id()).then().statusCode(200);
    }

    /**
     * The request records have no role field, so the body is built as a map with an extra field.
     * The record's own annotations already give snake_case names and leave out null fields.
     */
    private static Map<String, Object> merge(UserRequest request, String key, Object value) {
        Map<String, Object> body = new HashMap<>(new ObjectMapper().convertValue(request, AS_MAP));
        body.put(key, value);
        return body;
    }
}
