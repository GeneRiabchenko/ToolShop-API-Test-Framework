package io.github.generiabchenko.toolshop.tests;

import io.github.generiabchenko.toolshop.config.Config;
import io.github.generiabchenko.toolshop.config.Role;
import io.qameta.allure.Epic;
import org.junit.jupiter.api.AfterEach;

import java.util.ArrayDeque;
import java.util.Deque;

import static org.junit.jupiter.api.Assumptions.assumeTrue;

/**
 * Base for all API tests: cleanup of the data a test created, run in reverse order
 * (a product is deleted before the category it belongs to).
 * <p>
 * Cleanup actions are kept per thread, not per test class instance. Classes with
 * {@code @TestInstance(PER_CLASS)} share one instance between tests that run in parallel;
 * JUnit runs a test and its {@code @AfterEach} on the same thread, so each test cleans up
 * only its own data. Call {@link #onCleanup} from tests or {@code @BeforeEach}, not {@code @BeforeAll}.
 */
@Epic("Toolshop API")
public abstract class BaseApiTest {

    private static final ThreadLocal<Deque<Runnable>> CLEANUP = ThreadLocal.withInitial(ArrayDeque::new);

    /** Registers an action that runs after the current test, even if the test fails. */
    protected void onCleanup(Runnable action) {
        CLEANUP.get().push(action);
    }

    @AfterEach
    void runCleanup() {
        Deque<Runnable> actions = CLEANUP.get();
        try {
            while (!actions.isEmpty()) {
                try {
                    actions.pop().run();
                } catch (RuntimeException | AssertionError e) {
                    // cleanup must not hide the real test result
                    System.err.println("Cleanup failed: " + e.getMessage());
                }
            }
        } finally {
            CLEANUP.remove();
        }
    }

    protected static void assumeCredentials(Role role) {
        assumeTrue(Config.hasCredentials(role),
            role + "_EMAIL and " + role + "_PASSWORD are not set, skipping test");
    }
}
