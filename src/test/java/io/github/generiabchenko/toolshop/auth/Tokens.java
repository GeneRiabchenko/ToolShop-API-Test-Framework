package io.github.generiabchenko.toolshop.auth;

import io.github.generiabchenko.toolshop.config.Config;
import io.github.generiabchenko.toolshop.models.LoginRequest;
import io.github.generiabchenko.toolshop.models.TokenResponse;
import io.restassured.http.ContentType;
import io.restassured.specification.RequestSpecification;

import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static io.restassured.RestAssured.given;

/**
 * Logs in and produces tokens that must no longer work: logged out, replaced by refresh,
 * or with an expiry date in the past. Each call logs in again, so cached tokens stay valid.
 */
public final class Tokens {

    private static final Pattern EXP = Pattern.compile("\"exp\":\\s*(\\d+)");
    private static final Pattern IAT = Pattern.compile("\"iat\":\\s*(\\d+)");

    private Tokens() {
    }

    public static TokenResponse login(LoginRequest credentials) {
        return plain()
                .body(credentials)
            .when()
                .post("/users/login")
            .then()
                .statusCode(200)
                .extract().as(TokenResponse.class);
    }

    /** A token that was invalidated by GET /users/logout. */
    public static String loggedOut(LoginRequest credentials) {
        String token = login(credentials).accessToken();
        plain().auth().oauth2(token)
            .when().get("/users/logout")
            .then().statusCode(200);
        return token;
    }

    /** The old token after GET /users/refresh issued a new one. */
    public static String replacedByRefresh(LoginRequest credentials) {
        String token = login(credentials).accessToken();
        plain().auth().oauth2(token)
            .when().get("/users/refresh")
            .then().statusCode(200);
        return token;
    }

    /**
     * A real token whose "exp" claim was moved into the past. The signature no longer matches,
     * so the server must reject it both as expired and as tampered.
     */
    public static String withExpiryInThePast(LoginRequest credentials) {
        String token = login(credentials).accessToken();
        String[] parts = token.split("\\.");
        String payload = new String(Base64.getUrlDecoder().decode(parts[1]), StandardCharsets.UTF_8);
        Matcher issuedAt = IAT.matcher(payload);
        long past = (issuedAt.find() ? Long.parseLong(issuedAt.group(1)) : 0) - 60;
        String expired = EXP.matcher(payload).replaceFirst("\"exp\":" + past);
        String encoded = Base64.getUrlEncoder().withoutPadding()
            .encodeToString(expired.getBytes(StandardCharsets.UTF_8));
        return parts[0] + "." + encoded + "." + parts[2];
    }

    /** Seconds until the token expires, read from its "exp" claim. */
    public static long secondsUntilExpiry(String token) {
        String payload = new String(Base64.getUrlDecoder().decode(token.split("\\.")[1]), StandardCharsets.UTF_8);
        Matcher exp = EXP.matcher(payload);
        if (!exp.find()) {
            throw new IllegalStateException("Token has no exp claim");
        }
        return Long.parseLong(exp.group(1)) - System.currentTimeMillis() / 1000;
    }

    /** No Allure filter: token handling is setup, not the subject of the test. */
    private static RequestSpecification plain() {
        return given()
            .baseUri(Config.baseUrl())
            .contentType(ContentType.JSON)
            .accept(ContentType.JSON);
    }
}
