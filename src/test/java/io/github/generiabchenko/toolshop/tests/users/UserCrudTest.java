package io.github.generiabchenko.toolshop.tests.users;

import io.github.generiabchenko.toolshop.auth.TestUser;
import io.github.generiabchenko.toolshop.auth.Tokens;
import io.github.generiabchenko.toolshop.clients.UsersClient;
import io.github.generiabchenko.toolshop.models.LoginRequest;
import io.github.generiabchenko.toolshop.models.UserRequest;
import io.github.generiabchenko.toolshop.specs.Specs;
import io.qameta.allure.Severity;
import io.qameta.allure.SeverityLevel;
import io.qameta.allure.Story;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.Map;

import static io.github.generiabchenko.toolshop.config.Role.ADMIN;
import static io.restassured.RestAssured.given;
import static io.restassured.module.jsv.JsonSchemaValidator.matchesJsonSchemaInClasspath;
import static org.hamcrest.Matchers.equalTo;

/** Level 1: register, read, update, change password, delete a user. */
@Story("User CRUD")
class UserCrudTest extends BaseUsersTest {

    @Test
    @Severity(SeverityLevel.BLOCKER)
    @DisplayName("A registered user can log in and read their own profile")
    void userIsRegistered() {
        UserRequest request = UserRequest.valid();

        register(request).then().statusCode(201)
            .body(matchesJsonSchemaInClasspath("schemas/user.json"))
            .body("email", equalTo(request.email()));

        String token = Tokens.login(new LoginRequest(request.email(), request.password())).accessToken();
        new UsersClient(Specs.withToken(token)).me().then().spec(Specs.ok())
            .body(matchesJsonSchemaInClasspath("schemas/user.json"))
            .body("email", equalTo(request.email()))
            .body("first_name", equalTo(request.firstName()))
            .body("address.city", equalTo(request.address().city()));
    }

    @Test
    @Severity(SeverityLevel.BLOCKER)
    @DisplayName("A user updates their own profile with PATCH and PUT")
    void userUpdatesOwnProfile() {
        TestUser user = registerValid();
        UsersClient self = new UsersClient(Specs.withToken(user.login()));

        self.patch(user.id(), UserRequest.valid().onlyFirstName("Patched"))
            .then().spec(Specs.ok()).body("success", equalTo(true));
        self.get(user.id()).then().spec(Specs.ok()).body("first_name", equalTo("Patched"));

        UserRequest replacement = UserRequest.valid().withEmail(user.email()).withLastName("Replaced").withPassword(null);
        self.update(user.id(), replacement).then().spec(Specs.ok()).body("success", equalTo(true));
        self.get(user.id()).then().spec(Specs.ok()).body("last_name", equalTo("Replaced"));
    }

    @Test
    @Severity(SeverityLevel.CRITICAL)
    @DisplayName("After a password change only the new password works")
    void passwordIsChanged() {
        TestUser user = registerValid();
        String newPassword = UserRequest.strongPassword();

        given().spec(Specs.withToken(user.login()))
            .body(Map.of("current_password", user.password(), "new_password", newPassword,
                "new_password_confirmation", newPassword))
            .when().post("/users/change-password")
            .then().spec(Specs.ok()).body("success", equalTo(true));

        Tokens.login(new LoginRequest(user.email(), newPassword));
        given().spec(Specs.anonymous()).body(user.credentials()).when().post("/users/login")
            .then().statusCode(401);
    }

    @Test
    @Severity(SeverityLevel.BLOCKER)
    @DisplayName("Admin reads and deletes a user, after which the user is not found")
    void adminDeletesUser() {
        assumeCredentials(ADMIN);
        TestUser user = registerValid();
        UsersClient admin = new UsersClient(Specs.admin());

        admin.get(user.id()).then().spec(Specs.ok()).body("email", equalTo(user.email()));
        admin.delete(user.id()).then().statusCode(204);
        admin.get(user.id()).then().statusCode(404);
    }

    @Test
    @Severity(SeverityLevel.NORMAL)
    @DisplayName("Forgot password accepts a registered email")
    void forgotPassword() {
        TestUser user = registerValid();

        given().spec(Specs.anonymous()).body(Map.of("email", user.email()))
            .when().post("/users/forgot-password")
            .then().spec(Specs.ok()).body("success", equalTo(true));
    }
}
