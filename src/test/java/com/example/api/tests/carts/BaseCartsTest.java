package com.example.api.tests.carts;

import com.example.api.clients.CartsClient;
import com.example.api.clients.ProductsClient;
import com.example.api.models.Cart;
import com.example.api.models.CartItemRequest;
import com.example.api.specs.Specs;
import com.example.api.tests.BaseApiTest;
import io.qameta.allure.Feature;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.TestInstance;

import java.util.List;
import java.util.Map;

/** Carts use existing products read-only, so no catalog data is created. */
@Feature("Cart")
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
abstract class BaseCartsTest extends BaseApiTest {

    protected final CartsClient carts = new CartsClient(Specs.anonymous());

    protected String productId;
    protected String otherProductId;

    @BeforeAll
    void pickProducts() {
        List<String> ids = new ProductsClient(Specs.anonymous()).getAll(Map.of("page", 1))
            .then().spec(Specs.ok()).extract().path("data.id");
        productId = ids.get(0);
        otherProductId = ids.get(1);
    }

    /** Creates an empty cart that is deleted after the test (deleting a cart needs no token). */
    protected String createCart() {
        String cartId = carts.create().then().statusCode(201).extract().path("id");
        onCleanup(() -> carts.delete(cartId));
        return cartId;
    }

    protected void add(String cartId, String product, int quantity) {
        carts.addItem(cartId, new CartItemRequest(product, quantity))
            .then().spec(Specs.ok());
    }

    protected Cart fetch(String cartId) {
        return carts.get(cartId).then().spec(Specs.ok()).extract().as(Cart.class);
    }
}
