package com.example.api.tests;

import com.example.api.auth.Tokens;
import com.example.api.config.Config;
import com.example.api.config.Role;
import com.example.api.specs.Specs;
import com.example.api.support.Endpoint;
import com.example.api.support.ProtectedEndpoints;
import io.qameta.allure.Feature;
import io.qameta.allure.Severity;
import io.qameta.allure.SeverityLevel;
import io.qameta.allure.Story;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.TestInstance;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

import java.util.stream.Stream;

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

    private static final long EXTRA_WAIT_SECONDS = 5;

    private String expiredToken;

    @BeforeAll
    void waitForTokenToExpire() throws InterruptedException {
        assumeTrue(Config.hasAdminCredentials(), "ADMIN_EMAIL and ADMIN_PASSWORD are not set");
        expiredToken = Tokens.login(Config.credentials(Role.ADMIN)).accessToken();
        long wait = Tokens.secondsUntilExpiry(expiredToken) + EXTRA_WAIT_SECONDS;
        System.out.println("Waiting " + wait + " s for the token to expire");
        Thread.sleep(wait * 1000);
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
