package io.github.generiabchenko.toolshop.specs;

import io.github.generiabchenko.toolshop.config.Config;
import io.github.generiabchenko.toolshop.config.Role;
import io.github.generiabchenko.toolshop.config.TokenProvider;
import io.qameta.allure.restassured.AllureRestAssured;
import io.restassured.RestAssured;
import io.restassured.builder.RequestSpecBuilder;
import io.restassured.builder.ResponseSpecBuilder;
import io.restassured.config.LogConfig;
import io.restassured.http.ContentType;
import io.restassured.specification.RequestSpecification;
import io.restassured.specification.ResponseSpecification;

import static org.hamcrest.Matchers.lessThan;

/** Shared request and response settings, kept in one place instead of copied into every test. */
public final class Specs {

    static {
        // log request and response ONLY when a test fails
        RestAssured.enableLoggingOfRequestAndResponseIfValidationFails();
        // keep tokens out of CI logs
        RestAssured.config = RestAssured.config()
            .logConfig(LogConfig.logConfig().blacklistHeader("Authorization"));
    }

    private Specs() {
    }

    /** Requests without a token. Most Brand endpoints are public. */
    public static RequestSpecification anonymous() {
        return base().build();
    }

    /** Requests without a token to another server, e.g. a local mock server. */
    public static RequestSpecification at(String baseUri) {
        return base().setBaseUri(baseUri).build();
    }

    /** Requests with an admin token. The token is fetched on first use. */
    public static RequestSpecification admin() {
        return as(Role.ADMIN);
    }

    /** Requests with a regular customer token. */
    public static RequestSpecification customer() {
        return as(Role.CUSTOMER);
    }

    public static RequestSpecification as(Role role) {
        return withToken(TokenProvider.token(role));
    }

    /** Requests with a specific token, e.g. of a temporary user or a stale one. */
    public static RequestSpecification withToken(String token) {
        return base()
            .addHeader("Authorization", "Bearer " + token)
            .build();
    }

    public static ResponseSpecification ok() {
        return json(200);
    }

    public static ResponseSpecification created() {
        return json(201);
    }

    private static ResponseSpecification json(int status) {
        return new ResponseSpecBuilder()
            .expectStatusCode(status)
            .expectContentType(ContentType.JSON)
            .expectResponseTime(lessThan(5000L))   // a safety net, not a load test
            .build();
    }

    private static RequestSpecBuilder base() {
        return new RequestSpecBuilder()
            .setBaseUri(Config.baseUrl())
            .setContentType(ContentType.JSON)
            .setAccept(ContentType.JSON)
            .addFilter(new AllureRestAssured());   // request/response in the Allure report
    }
}
