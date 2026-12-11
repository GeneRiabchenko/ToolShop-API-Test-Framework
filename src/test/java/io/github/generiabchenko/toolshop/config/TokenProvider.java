package io.github.generiabchenko.toolshop.config;

import io.github.generiabchenko.toolshop.models.TokenResponse;
import io.restassured.http.ContentType;

import java.time.Instant;
import java.util.EnumMap;
import java.util.Map;

import static io.restassured.RestAssured.given;

/**
 * Logs in once per role and reuses the token until it is about to expire.
 * synchronized so tokens are fetched correctly when tests run in parallel.
 */
public final class TokenProvider {

    private static final long REFRESH_MARGIN_SECONDS = 30;

    private record CachedToken(String value, Instant expiresAt) {
        boolean isValid() {
            return Instant.now().isBefore(expiresAt);
        }
    }

    private static final Map<Role, CachedToken> TOKENS = new EnumMap<>(Role.class);

    private TokenProvider() {
    }

    public static synchronized String token(Role role) {
        CachedToken cached = TOKENS.get(role);
        if (cached == null || !cached.isValid()) {
            cached = login(role);
            TOKENS.put(role, cached);
        }
        return cached.value();
    }

    private static CachedToken login(Role role) {
        TokenResponse response = given()
                .baseUri(Config.baseUrl())
                .contentType(ContentType.JSON)
                .accept(ContentType.JSON)
                .body(Config.credentials(role))
            .when()
                .post("/users/login")
            .then()
                .statusCode(200)
                .extract().as(TokenResponse.class);
        long lifetime = Math.max(0, response.expiresIn() - REFRESH_MARGIN_SECONDS);
        return new CachedToken(response.accessToken(), Instant.now().plusSeconds(lifetime));
    }
}
