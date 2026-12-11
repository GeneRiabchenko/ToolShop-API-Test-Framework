package io.github.generiabchenko.toolshop.tests.carts;

import io.github.generiabchenko.toolshop.models.Cart;
import io.github.generiabchenko.toolshop.models.CartItemRequest;
import io.github.generiabchenko.toolshop.specs.Specs;
import io.qameta.allure.Severity;
import io.qameta.allure.SeverityLevel;
import io.qameta.allure.Story;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.hamcrest.Matchers.empty;
import static org.hamcrest.Matchers.equalTo;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Level 1: create a cart, add, change and remove items, delete the cart. */
@Story("Cart CRUD")
class CartCrudTest extends BaseCartsTest {

    @Test
    @Severity(SeverityLevel.BLOCKER)
    @DisplayName("A new cart is created empty")
    void cartIsCreatedEmpty() {
        String cartId = createCart();

        carts.get(cartId).then().spec(Specs.ok())
            .body("id", equalTo(cartId))
            .body("cart_items", empty());
    }

    @Test
    @Severity(SeverityLevel.BLOCKER)
    @DisplayName("Added products are in the cart with their quantities")
    void productsAreAdded() {
        String cartId = createCart();

        carts.addItem(cartId, new CartItemRequest(productId, 2))
            .then().spec(Specs.ok()).body("result", equalTo("item added or updated"));
        add(cartId, otherProductId, 1);

        Cart cart = fetch(cartId);
        assertEquals(2, cart.cartItems().size());
        assertEquals(2, cart.item(productId).orElseThrow().quantity());
        assertEquals(1, cart.item(otherProductId).orElseThrow().quantity());
        assertEquals(productId, cart.item(productId).orElseThrow().product().id());
    }

    @Test
    @Severity(SeverityLevel.CRITICAL)
    @DisplayName("Adding the same product again adds up the quantity")
    void sameProductQuantityAddsUp() {
        String cartId = createCart();
        add(cartId, productId, 2);
        add(cartId, productId, 3);

        Cart cart = fetch(cartId);
        assertEquals(1, cart.cartItems().size());
        assertEquals(5, cart.item(productId).orElseThrow().quantity());
    }

    @Test
    @Severity(SeverityLevel.BLOCKER)
    @DisplayName("PUT quantity replaces the quantity of a product")
    void quantityIsUpdated() {
        String cartId = createCart();
        add(cartId, productId, 2);

        carts.updateQuantity(cartId, new CartItemRequest(productId, 7))
            .then().spec(Specs.ok());

        assertEquals(7, fetch(cartId).item(productId).orElseThrow().quantity());
    }

    @Test
    @Severity(SeverityLevel.BLOCKER)
    @DisplayName("A product is removed from the cart")
    void productIsRemoved() {
        String cartId = createCart();
        add(cartId, productId, 1);
        add(cartId, otherProductId, 1);

        carts.removeItem(cartId, productId).then().statusCode(204);

        Cart cart = fetch(cartId);
        assertTrue(cart.item(productId).isEmpty());
        assertTrue(cart.item(otherProductId).isPresent());
    }

    @Test
    @Severity(SeverityLevel.BLOCKER)
    @DisplayName("A deleted cart is no longer found")
    void cartIsDeleted() {
        String cartId = carts.create().then().statusCode(201).extract().path("id");

        carts.delete(cartId).then().statusCode(204);

        carts.get(cartId).then().statusCode(404);
    }
}
