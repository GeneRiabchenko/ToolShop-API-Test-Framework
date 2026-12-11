package io.github.generiabchenko.toolshop.auth;

import io.github.generiabchenko.toolshop.config.Config;
import io.github.generiabchenko.toolshop.config.TokenProvider;
import io.github.generiabchenko.toolshop.config.Role;
import io.github.generiabchenko.toolshop.models.UserRequest;
import io.restassured.http.ContentType;

import java.util.UUID;

import static io.restassured.RestAssured.given;

/**
 * Registers temporary users through POST /users/register and deletes them with an admin token.
 * Used where a test needs a user of its own, for example two users for IDOR checks.
 */
public final class TestUsers {

    private TestUsers() {
    }

    public static TestUser register() {
        UserRequest request = UserRequest.valid();
        String id = given()
                .baseUri(Config.baseUrl())
                .contentType(ContentType.JSON)
                .accept(ContentType.JSON)
                .body(request)
            .when()
                .post("/users/register")
            .then()
                .statusCode(201)
                .extract().path("id");
        return new TestUser(id, request.email(), request.password(), request.firstName(), request.lastName());
    }

    /** Deleting users needs an admin token; without one the user stays on the server. */
    public static void delete(TestUser user) {
        if (user == null || !Config.hasAdminCredentials()) {
            return;
        }
        given()
            .baseUri(Config.baseUrl())
            .accept(ContentType.JSON)
            .auth().oauth2(TokenProvider.token(Role.ADMIN))
        .when()
            .delete("/users/{id}", user.id());
    }

    public static String uniqueEmail() {
        return "ra-" + UUID.randomUUID().toString().substring(0, 12) + "@example.com";
    }
}
