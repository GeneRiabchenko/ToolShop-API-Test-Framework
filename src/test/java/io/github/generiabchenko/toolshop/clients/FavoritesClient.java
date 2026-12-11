package io.github.generiabchenko.toolshop.clients;

import io.qameta.allure.Step;
import io.restassured.response.Response;
import io.restassured.specification.RequestSpecification;

import java.util.HashMap;
import java.util.Map;

import static io.restassured.RestAssured.given;

/** Client for /favorites. All endpoints need a token; the data belongs to the token's user. */
public class FavoritesClient {

    private static final String FAVORITE = "/favorites/{favoriteId}";

    private final RequestSpecification spec;

    public FavoritesClient(RequestSpecification spec) {
        this.spec = spec;
    }

    @Step("Get my favorites")
    public Response getAll() {
        return given().spec(spec).when().get("/favorites");
    }

    @Step("Get favorite {favoriteId}")
    public Response get(String favoriteId) {
        return given().spec(spec).pathParam("favoriteId", favoriteId).when().get(FAVORITE);
    }

    @Step("Add product {productId} to favorites")
    public Response add(String productId) {
        Map<String, Object> body = new HashMap<>();
        if (productId != null) {
            body.put("product_id", productId);
        }
        return given().spec(spec).body(body).when().post("/favorites");
    }

    @Step("Delete favorite {favoriteId}")
    public Response delete(String favoriteId) {
        return given().spec(spec).pathParam("favoriteId", favoriteId).when().delete(FAVORITE);
    }
}
