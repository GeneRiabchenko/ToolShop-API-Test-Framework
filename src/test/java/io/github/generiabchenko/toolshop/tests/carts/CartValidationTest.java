package io.github.generiabchenko.toolshop.tests.carts;

import io.github.generiabchenko.toolshop.models.CartItemRequest;
import io.github.generiabchenko.toolshop.specs.Specs;
import io.github.generiabchenko.toolshop.support.ProtectedEndpoints;
import io.qameta.allure.Description;
import io.qameta.allure.Severity;
import io.qameta.allure.SeverityLevel;
import io.qameta.allure.Story;
import io.restassured.response.Response;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

import java.util.stream.Stream;

import static io.restassured.module.jsv.JsonSchemaValidator.matchesJsonSchemaInClasspath;
import static org.hamcrest.Matchers.equalTo;
import static org.hamcrest.Matchers.hasItem;
import static org.junit.jupiter.api.Assertions.assertEquals;

/** Level 2: contract, quantity boundaries (1..99), invalid input, unknown ids. */
@Story("Cart validation")
class CartValidationTest extends BaseCartsTest {

    private static final int MIN = 1;
    private static final int MAX = 99;

    enum Method { ADD, UPDATE }

    @Test
    @Severity(SeverityLevel.NORMAL)
    @DisplayName("GET /carts/{id} matches the contract")
    void cartMatchesContract() {
        String cartId = createCart();
        add(cartId, productId, 1);

        carts.get(cartId).then().spec(Specs.ok())
            .body(matchesJsonSchemaInClasspath("schemas/cart.json"));
    }

    @ParameterizedTest(name = "{0} quantity {1}")
    @MethodSource("validQuantities")
    @Severity(SeverityLevel.NORMAL)
    @DisplayName("Quantity inside 1..99 is accepted")
    void quantityWithinLimitsIsAccepted(Method method, int quantity) {
        String cartId = createCart();
        if (method == Method.UPDATE) {
            add(cartId, productId, 1);
        }

        send(method, cartId, new CartItemRequest(productId, quantity)).then().spec(Specs.ok());

        assertEquals(quantity, fetch(cartId).item(productId).orElseThrow().quantity());
    }

    @ParameterizedTest(name = "{0} quantity {1}")
    @MethodSource("invalidQuantities")
    @Severity(SeverityLevel.NORMAL)
    @DisplayName("Quantity outside 1..99 is rejected with 422")
    void quantityOutsideLimitsIsRejected(Method method, int quantity, String message) {
        String cartId = createCart();
        if (method == Method.UPDATE) {
            add(cartId, productId, 1);
        }

        send(method, cartId, new CartItemRequest(productId, quantity))
            .then().statusCode(422).body("errors.quantity", hasItem(message));
    }

    static Stream<Arguments> validQuantities() {
        return Stream.of(Method.values()).flatMap(m ->
            Stream.of(MIN, MIN + 1, MAX - 1, MAX).map(q -> Arguments.of(m, q)));
    }

    static Stream<Arguments> invalidQuantities() {
        return Stream.of(Method.values()).flatMap(m -> Stream.of(
            Arguments.of(m, MIN - 1, "The quantity field must be at least 1."),
            Arguments.of(m, MAX + 1, "The quantity field must not be greater than 99.")));
    }

    private Response send(Method method, String cartId, CartItemRequest body) {
        return method == Method.ADD ? carts.addItem(cartId, body) : carts.updateQuantity(cartId, body);
    }

    @Test
    @Severity(SeverityLevel.NORMAL)
    @DisplayName("Adding without fields lists both required fields")
    void requiredFields() {
        carts.addItem(createCart(), new CartItemRequest(null, null))
            .then()
                .statusCode(422)
                .body("errors.product_id", hasItem("The product id field is required."))
                .body("errors.quantity", hasItem("The quantity field is required."));
    }

    @Test
    @Severity(SeverityLevel.NORMAL)
    @DisplayName("A quantity that is not an integer is rejected")
    void quantityMustBeInteger() {
        carts.addItem(createCart(), new CartItemRequest(productId, "abc"))
            .then().statusCode(422).body("errors.quantity", hasItem("The quantity field must be an integer."));
    }

    @Test
    @Severity(SeverityLevel.NORMAL)
    @DisplayName("An unknown product is rejected")
    void unknownProduct() {
        carts.addItem(createCart(), new CartItemRequest(ProtectedEndpoints.ANY_ID, 1))
            .then().statusCode(422).body("errors.product_id", hasItem("The selected product id is invalid."));
    }

    @Test
    @Severity(SeverityLevel.NORMAL)
    @DisplayName("Unknown cart returns 404")
    void unknownCart() {
        carts.get(ProtectedEndpoints.ANY_ID).then().statusCode(404);
        carts.addItem(ProtectedEndpoints.ANY_ID, new CartItemRequest(productId, 1))
            .then().statusCode(404).body("message", equalTo("Cart not found"));
    }

    @Test
    @Tag("known-issue")
    @Severity(SeverityLevel.NORMAL)
    @Description("The 99 limit is checked per request only: adding the same product twice gives 100 items. "
        + "Expected: 422 when the total exceeds 99.")
    @DisplayName("[KNOWN ISSUE] Repeated adding exceeds the quantity limit of 99")
    void repeatedAddingExceedsLimit() {
        String cartId = createCart();
        add(cartId, productId, MAX);
        add(cartId, productId, 1);

        assertEquals(MAX + 1, fetch(cartId).item(productId).orElseThrow().quantity());
    }
}
