package io.github.generiabchenko.toolshop.clients;

import io.github.generiabchenko.toolshop.models.LoginRequest;
import io.github.generiabchenko.toolshop.models.UserRequest;
import io.qameta.allure.Step;
import io.restassured.response.Response;
import io.restassured.specification.RequestSpecification;

import java.util.Map;

import static io.restassured.RestAssured.given;

/** Client for /users. */
public class UsersClient {

    private static final String USER = "/users/{userId}";

    private final RequestSpecification spec;

    public UsersClient(RequestSpecification spec) {
        this.spec = spec;
    }

    @Step("Log in")
    public Response login(LoginRequest credentials) {
        return given().spec(spec).body(credentials).when().post("/users/login");
    }

    @Step("Log out (invalidate the token)")
    public Response logout() {
        return given().spec(spec).when().get("/users/logout");
    }

    @Step("Refresh the token")
    public Response refresh() {
        return given().spec(spec).when().get("/users/refresh");
    }

    @Step("Get current user")
    public Response me() {
        return given().spec(spec).when().get("/users/me");
    }

    @Step("Get all users")
    public Response getAll() {
        return given().spec(spec).when().get("/users");
    }

    @Step("Search users by \"{query}\"")
    public Response search(String query) {
        return given().spec(spec).queryParam("q", query).when().get("/users/search");
    }

    @Step("Get user {userId}")
    public Response get(String userId) {
        return given().spec(spec).pathParam("userId", userId).when().get(USER);
    }

    @Step("Update user {userId}")
    public Response update(String userId, UserRequest body) {
        return given().spec(spec).pathParam("userId", userId).body(body).when().put(USER);
    }

    @Step("Partially update user {userId}")
    public Response patch(String userId, UserRequest body) {
        return given().spec(spec).pathParam("userId", userId).body(body).when().patch(USER);
    }

    @Step("Partially update user {userId} with raw fields")
    public Response patch(String userId, Map<String, ?> body) {
        return given().spec(spec).pathParam("userId", userId).body(body).when().patch(USER);
    }

    @Step("Delete user {userId}")
    public Response delete(String userId) {
        return given().spec(spec).pathParam("userId", userId).when().delete(USER);
    }
}
