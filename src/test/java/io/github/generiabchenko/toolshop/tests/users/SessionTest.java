package io.github.generiabchenko.toolshop.tests.users;

import io.github.generiabchenko.toolshop.auth.TestUser;
import io.github.generiabchenko.toolshop.clients.UsersClient;
import io.github.generiabchenko.toolshop.models.TokenResponse;
import io.github.generiabchenko.toolshop.specs.Specs;
import io.qameta.allure.Severity;
import io.qameta.allure.SeverityLevel;
import io.qameta.allure.Story;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static io.restassured.module.jsv.JsonSchemaValidator.matchesJsonSchemaInClasspath;
import static org.hamcrest.Matchers.equalTo;
import static org.junit.jupiter.api.Assertions.assertNotEquals;

/**
 * Level 1 for the token lifecycle of a fresh user: refresh issues a working token and retires the old one,
 * logout ends only the session of its own token.
 * A stale token on every protected endpoint is level 3 and is covered by {@link UsersAuthTest} and the other
 * *AuthTest classes; here each check is made once, for a customer instead of the admin.
 */
@Story("Session")
class SessionTest extends BaseUsersTest {

    /** Requests with a specific token of the user, so the test controls which session it ends. */
    private static UsersClient usersWith(String token) {
        return new UsersClient(Specs.withToken(token));
    }

    @Test
    @Severity(SeverityLevel.BLOCKER)
    @DisplayName("Refresh issues a new working token for the same user and retires the old one")
    void refreshReplacesToken() {
        TestUser user = registerValid();
        String oldToken = user.login();

        TokenResponse refreshed = usersWith(oldToken).refresh().then().spec(Specs.ok())
            .body(matchesJsonSchemaInClasspath("schemas/token.json"))
            .extract().as(TokenResponse.class);

        assertNotEquals(oldToken, refreshed.accessToken());
        usersWith(refreshed.accessToken()).me().then().spec(Specs.ok()).body("id", equalTo(user.id()));
        usersWith(oldToken).me().then().statusCode(401);
    }

    @Test
    @Severity(SeverityLevel.CRITICAL)
    @DisplayName("A refreshed token can be refreshed again")
    void refreshedTokenCanBeRefreshed() {
        TestUser user = registerValid();
        String first = usersWith(user.login()).refresh().then().spec(Specs.ok()).extract().path("access_token");

        String second = usersWith(first).refresh().then().spec(Specs.ok()).extract().path("access_token");

        usersWith(second).me().then().spec(Specs.ok()).body("id", equalTo(user.id()));
        usersWith(first).me().then().statusCode(401);
    }

    @Test
    @Severity(SeverityLevel.BLOCKER)
    @DisplayName("Logout invalidates the token: profile, refresh and a second logout are rejected")
    void logoutInvalidatesToken() {
        TestUser user = registerValid();
        String token = user.login();

        usersWith(token).logout().then().spec(Specs.ok())
            .body("message", equalTo("Successfully logged out"));

        usersWith(token).me().then().statusCode(401);
        usersWith(token).refresh().then().statusCode(401);
        usersWith(token).logout().then().statusCode(401);
    }

    @Test
    @Severity(SeverityLevel.CRITICAL)
    @DisplayName("Logout ends only its own session: another login of the same user keeps working")
    void logoutKeepsOtherSessions() {
        TestUser user = registerValid();
        String laptop = user.login();
        String phone = user.login();

        usersWith(laptop).logout().then().spec(Specs.ok());

        usersWith(phone).me().then().spec(Specs.ok()).body("id", equalTo(user.id()));
        usersWith(laptop).me().then().statusCode(401);
    }

    @Test
    @Severity(SeverityLevel.NORMAL)
    @DisplayName("After logout the user can log in again")
    void loginAfterLogout() {
        TestUser user = registerValid();
        usersWith(user.login()).logout().then().spec(Specs.ok());

        String token = users.login(user.credentials()).then().spec(Specs.ok())
            .body(matchesJsonSchemaInClasspath("schemas/token.json"))
            .extract().path("access_token");
        usersWith(token).me().then().spec(Specs.ok()).body("id", equalTo(user.id()));
    }
}
