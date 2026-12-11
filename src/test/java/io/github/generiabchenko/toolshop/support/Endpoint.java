package io.github.generiabchenko.toolshop.support;

import io.restassured.http.Method;
import io.restassured.response.Response;
import io.restassured.specification.RequestSpecification;

import static io.restassured.RestAssured.given;

/**
 * One API call described as data, so the same authorization checks can run against many endpoints.
 * Path ids are already filled in; a fake id is enough, because authorization is checked first.
 */
public record Endpoint(Method method, String path, Object body) {

    public static Endpoint get(String path) {
        return new Endpoint(Method.GET, path, null);
    }

    public static Endpoint post(String path, Object body) {
        return new Endpoint(Method.POST, path, body);
    }

    public static Endpoint put(String path, Object body) {
        return new Endpoint(Method.PUT, path, body);
    }

    public static Endpoint patch(String path, Object body) {
        return new Endpoint(Method.PATCH, path, body);
    }

    public static Endpoint delete(String path) {
        return new Endpoint(Method.DELETE, path, null);
    }

    public Response send(RequestSpecification spec) {
        RequestSpecification request = given().spec(spec);
        if (body != null) {
            request.body(body);
        }
        return request.request(method, path);
    }

    /** Shown as the test name in reports. */
    @Override
    public String toString() {
        return method + " " + path;
    }
}
