package io.github.generiabchenko.toolshop.tests.users;

import io.github.generiabchenko.toolshop.auth.Tokens;
import io.github.generiabchenko.toolshop.config.Config;
import io.github.generiabchenko.toolshop.specs.Specs;
import io.github.generiabchenko.toolshop.support.Endpoint;
import io.github.generiabchenko.toolshop.support.ProtectedEndpoints;
import io.github.generiabchenko.toolshop.tests.AuthRequiredTest;
import io.qameta.allure.Description;
import io.qameta.allure.Feature;
import io.qameta.allure.Severity;
import io.qameta.allure.SeverityLevel;
import io.restassured.specification.RequestSpecification;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.util.stream.Stream;

import static io.github.generiabchenko.toolshop.config.Role.ADMIN;
import static io.restassured.RestAssured.given;
import static org.hamcrest.Matchers.equalTo;

/**
 * Level 2 and 3: no token, malformed and stale tokens on protected user endpoints.
 * GET /users/refresh behaves differently and has its own tests below.
 */
@Feature("User")
class UsersAuthTest extends AuthRequiredTest {

    @Override
    protected Stream<Endpoint> protectedEndpoints() {
        return ProtectedEndpoints.users();
    }

    private static void refresh(RequestSpecification spec, int status) {
        given().spec(spec).when().get("/users/refresh").then().statusCode(status);
    }

    @Test
    @Severity(SeverityLevel.CRITICAL)
    @DisplayName("Refresh with a logged-out or already refreshed token is rejected with 401")
    void refreshWithStaleToken() {
        assumeCredentials(ADMIN);
        var admin = Config.credentials(ADMIN);

        given().spec(Specs.withToken(Tokens.loggedOut(admin))).when().get("/users/refresh")
            .then().statusCode(401).body("message", equalTo("Token is not valid"));
        given().spec(Specs.withToken(Tokens.replacedByRefresh(admin))).when().get("/users/refresh")
            .then().statusCode(401).body("message", equalTo("Token is not valid"));
    }

    @Test
    @Tag("known-issue")
    @Severity(SeverityLevel.NORMAL)
    @Description("GET /users/refresh without a token, with a malformed token or with an expired token "
        + "crashes the server (500). Expected: 401. Access is still denied, so this is a robustness issue.")
    @DisplayName("[KNOWN ISSUE] Refresh without a valid token returns 500 instead of 401")
    void refreshWithoutValidTokenCausesServerError() {
        refresh(Specs.anonymous(), 500);
        refresh(Specs.withToken("not.a.jwt"), 500);
        if (Config.hasAdminCredentials()) {
            refresh(Specs.withToken(Tokens.withExpiryInThePast(Config.credentials(ADMIN))), 500);
        }
    }
}
