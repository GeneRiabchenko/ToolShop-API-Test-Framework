package io.github.generiabchenko.toolshop.tests;

import io.github.generiabchenko.toolshop.auth.TestUser;
import io.github.generiabchenko.toolshop.auth.TestUsers;
import io.github.generiabchenko.toolshop.auth.Tokens;
import io.github.generiabchenko.toolshop.specs.Specs;
import io.restassured.specification.RequestSpecification;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.TestInstance;

import java.util.HashMap;
import java.util.Map;

/**
 * Two fresh users per test class: the owner of the data and a stranger who tries to reach it (IDOR).
 * They are registered before the first test and deleted (with an admin token) after the last one.
 */
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
public abstract class BaseTwoUsersTest extends BaseApiTest {

    private static final long REFRESH_MARGIN_SECONDS = 30;

    protected TestUser owner;
    protected TestUser stranger;

    private final Map<String, String> tokens = new HashMap<>();

    @BeforeAll
    void registerUsers() {
        owner = TestUsers.register();
        stranger = TestUsers.register();
    }

    @AfterAll
    void deleteUsers() {
        TestUsers.delete(owner);
        TestUsers.delete(stranger);
    }

    /** Requests as the given user; the token is reused until it is about to expire. */
    protected synchronized RequestSpecification as(TestUser user) {
        String token = tokens.get(user.id());
        if (token == null || Tokens.secondsUntilExpiry(token) < REFRESH_MARGIN_SECONDS) {
            token = user.login();
            tokens.put(user.id(), token);
        }
        return Specs.withToken(token);
    }
}
