package io.github.generiabchenko.toolshop.tests;

import io.github.generiabchenko.toolshop.auth.Tokens;
import io.github.generiabchenko.toolshop.config.Config;
import io.github.generiabchenko.toolshop.config.Role;
import io.github.generiabchenko.toolshop.specs.Specs;
import io.github.generiabchenko.toolshop.support.Endpoint;
import io.github.generiabchenko.toolshop.support.ProtectedEndpoints;
import io.qameta.allure.Feature;
import io.qameta.allure.Severity;
import io.qameta.allure.Step;
import io.qameta.allure.SeverityLevel;
import io.qameta.allure.Story;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.TestInstance;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

import java.time.Duration;
import java.util.stream.Stream;

import static org.awaitility.Awaitility.await;
import static org.hamcrest.Matchers.equalTo;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

/**
 * A real token that expired on its own (lifetime 300 s) must not work on any protected endpoint.
 * Slow: waits for the token to expire, so it is excluded from the default run.
 * Run it with: mvn test -Dgroups=slow -Dexcluded.groups=none
 */
@Tag("slow")
@Feature("Authorization")
@Story("Expired token")
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class ExpiredTokenTest extends BaseApiTest {

    /** The server clock may lag a little: wait until the token is this many seconds past its "exp". */
    private static final long EXTRA_WAIT_SECONDS = 5;
    private static final Duration POLL_INTERVAL = Duration.ofSeconds(5);

    private String expiredToken;

    @BeforeAll
    void loginAndWaitForExpiry() {
        assumeTrue(Config.hasAdminCredentials(), "ADMIN_EMAIL and ADMIN_PASSWORD are not set");
        expiredToken = Tokens.login(Config.credentials(Role.ADMIN)).accessToken();
        waitForExpiry(expiredToken, Tokens.secondsUntilExpiry(expiredToken) + EXTRA_WAIT_SECONDS);
    }

    @Step("Wait {seconds} s until the token expires")
    private static void waitForExpiry(String token, long seconds) {
        await("token is " + EXTRA_WAIT_SECONDS + " s past its exp")
            .atMost(Duration.ofSeconds(seconds).plus(POLL_INTERVAL.multipliedBy(2)))
            .pollInterval(POLL_INTERVAL)
            .until(() -> Tokens.secondsUntilExpiry(token) <= -EXTRA_WAIT_SECONDS);
    }

    Stream<Endpoint> endpoints() {
        return ProtectedEndpoints.all();
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("endpoints")
    @Severity(SeverityLevel.CRITICAL)
    @DisplayName("Request with a naturally expired token is rejected with 401")
    void expiredTokenIsRejected(Endpoint endpoint) {
        endpoint.send(Specs.withToken(expiredToken))
            .then()
                .statusCode(401)
                .body("message", equalTo("Unauthorized"));
    }
}
