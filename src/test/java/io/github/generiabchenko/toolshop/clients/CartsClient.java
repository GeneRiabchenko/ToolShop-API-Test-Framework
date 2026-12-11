package io.github.generiabchenko.toolshop.clients;

import io.github.generiabchenko.toolshop.models.CartItemRequest;
import io.qameta.allure.Step;
import io.restassured.response.Response;
import io.restassured.specification.RequestSpecification;

import static io.restassured.RestAssured.given;

/** Client for /carts. */
public class CartsClient {

    private static final String CART = "/carts/{cartId}";

    private final RequestSpecification spec;

    public CartsClient(RequestSpecification spec) {
        this.spec = spec;
    }

    @Step("Create cart")
    public Response create() {
        return given().spec(spec).when().post("/carts");
    }

    @Step("Get cart {cartId}")
    public Response get(String cartId) {
        return given().spec(spec).pathParam("cartId", cartId).when().get(CART);
    }

    @Step("Add product to cart {cartId}")
    public Response addItem(String cartId, CartItemRequest body) {
        return given().spec(spec).pathParam("cartId", cartId).body(body).when().post(CART);
    }

    @Step("Set product quantity in cart {cartId}")
    public Response updateQuantity(String cartId, CartItemRequest body) {
        return given().spec(spec).pathParam("cartId", cartId).body(body).when().put(CART + "/product/quantity");
    }

    @Step("Remove product {productId} from cart {cartId}")
    public Response removeItem(String cartId, String productId) {
        return given().spec(spec).pathParams("cartId", cartId, "productId", productId)
            .when().delete(CART + "/product/{productId}");
    }

    @Step("Delete cart {cartId}")
    public Response delete(String cartId) {
        return given().spec(spec).pathParam("cartId", cartId).when().delete(CART);
    }
}
