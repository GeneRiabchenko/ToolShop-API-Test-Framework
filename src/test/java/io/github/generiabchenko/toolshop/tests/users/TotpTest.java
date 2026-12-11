package io.github.generiabchenko.toolshop.tests.users;

import io.github.generiabchenko.toolshop.auth.TestUser;
import io.github.generiabchenko.toolshop.auth.TestUsers;
import io.github.generiabchenko.toolshop.clients.UsersClient;
import io.github.generiabchenko.toolshop.specs.Specs;
import io.github.generiabchenko.toolshop.support.Totp;
import io.github.generiabchenko.toolshop.tests.BaseApiTest;
import io.qameta.allure.Description;
import io.qameta.allure.Feature;
import io.qameta.allure.Severity;
import io.qameta.allure.SeverityLevel;
import io.qameta.allure.Story;
import io.restassured.response.Response;
import io.restassured.specification.RequestSpecification;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.util.HashMap;
import java.util.Map;

import static io.restassured.RestAssured.given;
import static io.restassured.module.jsv.JsonSchemaValidator.matchesJsonSchemaInClasspath;
import static org.hamcrest.Matchers.anyOf;
import static org.hamcrest.Matchers.equalTo;
import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.is;

/** Two-factor authentication: each test uses its own fresh user, because enabling TOTP changes the account. */
@Feature("TOTP")
@Story("TOTP")
class TotpTest extends BaseApiTest {

    private TestUser newUser() {
        TestUser user = TestUsers.register();
        onCleanup(() -> TestUsers.delete(user));
        return user;
    }

    private static Response setup(RequestSpecification spec) {
        return given().spec(spec).when().post("/totp/setup");
    }

    private static Response verify(RequestSpecification spec, String accessToken, String code) {
        Map<String, Object> body = new HashMap<>();
        if (accessToken != null) {
            body.put("access_token", accessToken);
        }
        if (code != null) {
            body.put("totp", code);
        }
        return given().spec(spec).body(body).when().post("/totp/verify");
    }

    /** Sets up and enables TOTP; returns the secret. */
    private static String enable(String token) {
        String secret = setup(Specs.withToken(token)).then().spec(Specs.ok()).extract().path("secret");
        verify(Specs.withToken(token), token, Totp.code(secret))
            .then().spec(Specs.ok()).body("message", equalTo("TOTP enabled successfully"));
        return secret;
    }

    // ---- Level 1 ----

    @Test
    @Severity(SeverityLevel.BLOCKER)
    @DisplayName("Setup returns a secret and an otpauth URL that matches the contract")
    void setupReturnsSecret() {
        String token = newUser().login();

        setup(Specs.withToken(token)).then().spec(Specs.ok())
            .body(matchesJsonSchemaInClasspath("schemas/totp-setup.json"));
    }

    @Test
    @Severity(SeverityLevel.BLOCKER)
    @DisplayName("A correct code enables TOTP for the user")
    void correctCodeEnablesTotp() {
        String token = newUser().login();

        enable(token);

        new UsersClient(Specs.withToken(token)).me().then().spec(Specs.ok())
            .body("totp_enabled", equalTo(true));
    }

    // ---- Level 2 ----

    @Test
    @Severity(SeverityLevel.CRITICAL)
    @DisplayName("A wrong code is rejected and TOTP stays disabled")
    void wrongCodeIsRejected() {
        String token = newUser().login();
        setup(Specs.withToken(token)).then().spec(Specs.ok());

        verify(Specs.withToken(token), token, "000000")
            .then().statusCode(400).body("error", equalTo("Invalid TOTP"));

        new UsersClient(Specs.withToken(token)).me().then().body("totp_enabled", equalTo(false));
    }

    @ParameterizedTest(name = "code \"{0}\"")
    @ValueSource(strings = {"12345", "1234567", "abcdef"})
    @Severity(SeverityLevel.NORMAL)
    @DisplayName("A code that is not 6 digits is rejected and TOTP stays disabled")
    void malformedCodeIsRejected(String code) {
        String token = newUser().login();
        setup(Specs.withToken(token)).then().spec(Specs.ok());

        verify(Specs.withToken(token), token, code)
            .then().statusCode(anyOf(is(400), is(422)));

        new UsersClient(Specs.withToken(token)).me().then().body("totp_enabled", equalTo(false));
    }

    @Test
    @Severity(SeverityLevel.NORMAL)
    @DisplayName("Verify without a code is rejected with 422")
    void codeIsRequired() {
        String token = newUser().login();

        verify(Specs.withToken(token), null, null)
            .then().statusCode(422).body("errors.totp", hasItem("The totp field is required."));
    }

    @Test
    @Severity(SeverityLevel.NORMAL)
    @DisplayName("Setup when TOTP is already enabled is rejected with 400")
    void setupTwiceIsRejected() {
        String token = newUser().login();
        enable(token);

        setup(Specs.withToken(token)).then().statusCode(400).body("error", equalTo("TOTP already enabled"));
    }

    @Test
    @Severity(SeverityLevel.CRITICAL)
    @DisplayName("With TOTP enabled, the password alone gives only a restricted token")
    void passwordAloneIsNotEnough() {
        TestUser user = newUser();
        enable(user.login());

        Response login = given().spec(Specs.anonymous()).body(user.credentials()).when().post("/users/login");
        login.then().spec(Specs.ok()).body("requires_totp", equalTo(true));

        new UsersClient(Specs.withToken(login.path("access_token"))).me()
            .then().statusCode(401).body("message", equalTo("Unauthorized token usage"));
    }

    @Test
    @Tag("known-issue")
    @Severity(SeverityLevel.CRITICAL)
    @Description("After enabling TOTP the user cannot finish logging in: /totp/verify with the restricted "
        + "token answers 401, and /users/login with a \"totp\" field answers 500. Expected: a full token "
        + "after a correct code. The test pins the current behaviour.")
    @DisplayName("[KNOWN ISSUE] A user with TOTP enabled cannot complete the login")
    void secondLoginStepFails() {
        TestUser user = newUser();
        String secret = enable(user.login());

        String restricted = given().spec(Specs.anonymous()).body(user.credentials())
            .when().post("/users/login").then().spec(Specs.ok()).extract().path("access_token");
        verify(Specs.withToken(restricted), restricted, Totp.code(secret)).then().statusCode(401);

        given().spec(Specs.anonymous())
            .body(Map.of("email", user.email(), "password", user.password(), "totp", Totp.code(secret)))
            .when().post("/users/login")
            .then().statusCode(500);
    }
}
