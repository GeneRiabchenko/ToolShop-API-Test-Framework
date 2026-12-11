package io.github.generiabchenko.toolshop.tests.carts;

import io.github.generiabchenko.toolshop.clients.CartsClient;
import io.github.generiabchenko.toolshop.clients.ProductsClient;
import io.github.generiabchenko.toolshop.models.Cart;
import io.github.generiabchenko.toolshop.models.CartItemRequest;
import io.github.generiabchenko.toolshop.specs.Specs;
import io.github.generiabchenko.toolshop.tests.BaseApiTest;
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
