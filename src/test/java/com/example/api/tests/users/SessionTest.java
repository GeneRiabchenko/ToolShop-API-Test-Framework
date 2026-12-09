package com.example.api.tests.users;

import com.example.api.auth.TestUser;
import com.example.api.auth.Tokens;
import com.example.api.clients.UsersClient;
import com.example.api.models.TokenResponse;
import com.example.api.specs.Specs;
import io.qameta.allure.Severity;
import io.qameta.allure.SeverityLevel;
import io.qameta.allure.Story;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.hamcrest.Matchers.equalTo;
import static org.hamcrest.Matchers.greaterThan;
import static org.junit.jupiter.api.Assertions.assertNotEquals;

/**
 * Level 1 for the token lifecycle of a fresh user: refresh issues a working token and retires the old one,
 * logout ends only the session of the token it was called with.
 * Stale tokens on every protected endpoint are covered by the *AuthTest classes.
 */
@Story("Session")
class SessionTest extends BaseUsersTest {

    private static UsersClient with(String token) {
        return new UsersClient(Specs.withToken(token));
    }

    @Test
    @Severity(SeverityLevel.BLOCKER)
    @DisplayName("Refresh issues a new working token for the same user and retires the old one")
    void refreshReplacesToken() {
        TestUser user = registerValid();
        String oldToken = user.login();

        TokenResponse refreshed = with(oldToken).refresh()
            .then().spec(Specs.ok())
            .body("token_type", equalTo("bearer"))
            .body("expires_in", greaterThan(0))
            .extract().as(TokenResponse.class);

        assertNotEquals(oldToken, refreshed.accessToken());
        with(refreshed.accessToken()).me().then().spec(Specs.ok()).body("id", equalTo(user.id()));
        with(oldToken).me().then().statusCode(401);
    }

    @Test
    @Severity(SeverityLevel.CRITICAL)
    @DisplayName("A refreshed token can be refreshed again")
    void refreshedTokenCanBeRefreshed() {
        TestUser user = registerValid();
        String first = with(user.login()).refresh().then().spec(Specs.ok()).extract().path("access_token");

        String second = with(first).refresh().then().spec(Specs.ok()).extract().path("access_token");

        with(second).me().then().spec(Specs.ok()).body("id", equalTo(user.id()));
        with(first).me().then().statusCode(401);
    }

    @Test
    @Severity(SeverityLevel.BLOCKER)
    @DisplayName("Logout invalidates the token: the profile and refresh are no longer available")
    void logoutInvalidatesToken() {
        TestUser user = registerValid();
        String token = user.login();

        with(token).logout().then().spec(Specs.ok())
            .body("message", equalTo("Successfully logged out"));

        with(token).me().then().statusCode(401);
        with(token).refresh().then().statusCode(401);
        with(token).logout().then().statusCode(401);
    }

    @Test
    @Severity(SeverityLevel.CRITICAL)
    @DisplayName("Logout ends only its own session: another login of the same user keeps working")
    void logoutKeepsOtherSessions() {
        TestUser user = registerValid();
        String laptop = user.login();
        String phone = user.login();

        with(laptop).logout().then().spec(Specs.ok());

        with(phone).me().then().spec(Specs.ok()).body("id", equalTo(user.id()));
        with(laptop).me().then().statusCode(401);
    }

    @Test
    @Severity(SeverityLevel.NORMAL)
    @DisplayName("After logout the user can log in again")
    void loginAfterLogout() {
        TestUser user = registerValid();
        with(user.login()).logout().then().spec(Specs.ok());

        String token = Tokens.login(user.credentials()).accessToken();
        with(token).me().then().spec(Specs.ok()).body("id", equalTo(user.id()));
    }
}
