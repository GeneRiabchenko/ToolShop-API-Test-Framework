package io.github.generiabchenko.toolshop.tests.users;

import io.github.generiabchenko.toolshop.auth.TestUser;
import io.github.generiabchenko.toolshop.auth.TestUsers;
import io.github.generiabchenko.toolshop.clients.UsersClient;
import io.github.generiabchenko.toolshop.models.LoginRequest;
import io.github.generiabchenko.toolshop.specs.Specs;
import io.qameta.allure.Description;
import io.qameta.allure.Severity;
import io.qameta.allure.SeverityLevel;
import io.qameta.allure.Step;
import io.qameta.allure.Story;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.Map;

import static io.github.generiabchenko.toolshop.config.Role.ADMIN;
import static io.restassured.module.jsv.JsonSchemaValidator.matchesJsonSchemaInClasspath;
import static org.hamcrest.Matchers.equalTo;
import static org.hamcrest.Matchers.notNullValue;

/**
 * POST /users/login: a token on success (level 1), wrong credentials and account lockout (level 2).
 * Each test registers its own user (deleted after the test by {@link BaseUsersTest}), because failed logins
 * change the account.
 * <p>
 * A customer account is locked after {@value #MAX_FAILED_ATTEMPTS} wrong passwords in a row;
 * a successful login resets the counter.
 * Admin accounts are never locked, and the tests never send wrong passwords for the shared accounts.
 */
@Story("Login")
class LoginTest extends BaseUsersTest {

    private static final int MAX_FAILED_ATTEMPTS = 3;
    private static final String WRONG_PASSWORD = "Wrong1!pass";
    private static final String LOCKED = "Account locked, too many failed attempts. Please contact the administrator.";

    @Step("Log in {times} times with a wrong password")
    private void failLogin(TestUser user, int times) {
        for (int i = 0; i < times; i++) {
            users.login(new LoginRequest(user.email(), WRONG_PASSWORD))
                .then().statusCode(401).body("error", equalTo("Unauthorized"));
        }
    }

    // ---- Level 1 ----

    @Test
    @Severity(SeverityLevel.BLOCKER)
    @DisplayName("Login returns a bearer token that matches the contract")
    void loginReturnsToken() {
        TestUser user = registerValid();

        users.login(user.credentials()).then().spec(Specs.ok())
            .body(matchesJsonSchemaInClasspath("schemas/token.json"));
    }

    // ---- Level 2 ----

    @Test
    @Severity(SeverityLevel.CRITICAL)
    @DisplayName("Login with an unknown email is rejected with 401, like a wrong password")
    void unknownEmail() {
        users.login(new LoginRequest(TestUsers.uniqueEmail(), WRONG_PASSWORD))
            .then().statusCode(401).body("error", equalTo("Unauthorized"));
    }

    @Test
    @Severity(SeverityLevel.NORMAL)
    @DisplayName("Login without a password or with an empty body is rejected with 401")
    void missingCredentials() {
        TestUser user = registerValid();

        users.login(new LoginRequest(user.email(), null))
            .then().statusCode(401).body("error", equalTo("Invalid login request"));
        users.login(new LoginRequest(null, null))
            .then().statusCode(401).body("error", equalTo("Invalid login request"));
    }

    @Test
    @Severity(SeverityLevel.CRITICAL)
    @DisplayName("Wrong passwords below the limit do not lock the account, and a good login resets the count")
    void successfulLoginResetsFailedAttempts() {
        TestUser user = registerValid();

        failLogin(user, MAX_FAILED_ATTEMPTS - 1);
        users.login(user.credentials()).then().spec(Specs.ok()).body("access_token", notNullValue());

        // the count starts again from zero, so the same number of mistakes is allowed again
        failLogin(user, MAX_FAILED_ATTEMPTS - 1);
        users.login(user.credentials()).then().spec(Specs.ok()).body("access_token", notNullValue());
    }

    @Test
    @Severity(SeverityLevel.BLOCKER)
    @Description("After 3 wrong passwords in a row the account is locked: every login, even with the right "
        + "password, answers 423 Locked until an administrator resets the counter.")
    @DisplayName("The account is locked after 3 wrong passwords, even the right password is then rejected")
    void accountIsLockedAfterRepeatedFailures() {
        TestUser user = registerValid();

        failLogin(user, MAX_FAILED_ATTEMPTS);

        users.login(user.credentials())
            .then().statusCode(423).body("error", equalTo(LOCKED));
        users.login(new LoginRequest(user.email(), WRONG_PASSWORD))
            .then().statusCode(423).body("error", equalTo(LOCKED));
    }

    @Test
    @Severity(SeverityLevel.CRITICAL)
    @DisplayName("Admin unlocks a locked account by resetting failed_login_attempts")
    void adminUnlocksAccount() {
        assumeCredentials(ADMIN);
        TestUser user = registerValid();
        failLogin(user, MAX_FAILED_ATTEMPTS);
        users.login(user.credentials()).then().statusCode(423);

        UsersClient admin = new UsersClient(Specs.admin());
        admin.get(user.id()).then().spec(Specs.ok())
            .body("failed_login_attempts", equalTo(MAX_FAILED_ATTEMPTS));
        admin.patch(user.id(), Map.of("failed_login_attempts", 0))
            .then().spec(Specs.ok()).body("success", equalTo(true));

        users.login(user.credentials()).then().spec(Specs.ok()).body("access_token", notNullValue());
    }
}
