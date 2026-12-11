package io.github.generiabchenko.toolshop.tests;

import io.github.generiabchenko.toolshop.auth.Tokens;
import io.github.generiabchenko.toolshop.config.Config;
import io.github.generiabchenko.toolshop.config.Role;
import io.github.generiabchenko.toolshop.specs.Specs;
import io.github.generiabchenko.toolshop.support.Endpoint;
import io.qameta.allure.Severity;
import io.qameta.allure.SeverityLevel;
import io.qameta.allure.Story;
import io.restassured.specification.RequestSpecification;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.TestInstance;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

import java.util.stream.Stream;

import static org.hamcrest.Matchers.equalTo;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

/**
 * Authorization checks shared by every category: each protected endpoint must answer 401
 * when the token is missing, malformed or no longer valid.
 * <p>
 * Stale tokens belong to the admin, who may call every endpoint. So a 401 can only be caused
 * by the token itself, not by missing rights.
 */
@Story("Authorization")
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
public abstract class AuthRequiredTest extends BaseApiTest {

    private String loggedOutToken;
    private String refreshedToken;
    private String expiredToken;

    /** The endpoints of the category that require a token. */
    protected abstract Stream<Endpoint> protectedEndpoints();

    @BeforeAll
    void prepareStaleTokens() {
        if (Config.hasAdminCredentials()) {
            var admin = Config.credentials(Role.ADMIN);
            loggedOutToken = Tokens.loggedOut(admin);
            refreshedToken = Tokens.replacedByRefresh(admin);
            expiredToken = Tokens.withExpiryInThePast(admin);
        }
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("protectedEndpoints")
    @Severity(SeverityLevel.CRITICAL)
    @DisplayName("Request without a token is rejected with 401")
    void requestWithoutToken(Endpoint endpoint) {
        expectUnauthorized(endpoint, Specs.anonymous());
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("protectedEndpoints")
    @Severity(SeverityLevel.CRITICAL)
    @DisplayName("Request with a malformed token is rejected with 401")
    void requestWithMalformedToken(Endpoint endpoint) {
        expectUnauthorized(endpoint, Specs.withToken("not.a.jwt"));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("protectedEndpoints")
    @Severity(SeverityLevel.CRITICAL)
    @DisplayName("Request with a logged-out token is rejected with 401")
    void requestWithLoggedOutToken(Endpoint endpoint) {
        expectUnauthorized(endpoint, Specs.withToken(stale(loggedOutToken)));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("protectedEndpoints")
    @Severity(SeverityLevel.CRITICAL)
    @DisplayName("Request with a token replaced by refresh is rejected with 401")
    void requestWithRefreshedToken(Endpoint endpoint) {
        expectUnauthorized(endpoint, Specs.withToken(stale(refreshedToken)));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("protectedEndpoints")
    @Severity(SeverityLevel.CRITICAL)
    @DisplayName("Request with an expired (exp in the past) token is rejected with 401")
    void requestWithExpiredToken(Endpoint endpoint) {
        expectUnauthorized(endpoint, Specs.withToken(stale(expiredToken)));
    }

    private static String stale(String token) {
        assumeTrue(token != null, "ADMIN_EMAIL and ADMIN_PASSWORD are not set, skipping stale token test");
        return token;
    }

    private static void expectUnauthorized(Endpoint endpoint, RequestSpecification spec) {
        endpoint.send(spec)
            .then()
                .statusCode(401)
                .body("message", equalTo("Unauthorized"));
    }
}
