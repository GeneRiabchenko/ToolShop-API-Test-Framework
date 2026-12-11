package io.github.generiabchenko.toolshop.tests.carts;

import io.github.generiabchenko.toolshop.clients.CartsClient;
import io.github.generiabchenko.toolshop.models.CartItemRequest;
import io.github.generiabchenko.toolshop.specs.Specs;
import io.qameta.allure.Description;
import io.qameta.allure.Severity;
import io.qameta.allure.SeverityLevel;
import io.qameta.allure.Story;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import static io.github.generiabchenko.toolshop.config.Role.CUSTOMER;
import static org.hamcrest.Matchers.equalTo;

/**
 * Carts have no protected endpoints, so there are no token checks (levels 2–3) here.
 * Instead: a cart is not bound to its owner — anyone who knows the id can use it.
 */
@Story("Cart access control")
class CartAccessTest extends BaseCartsTest {

    @Test
    @Tag("security-finding")
    @Severity(SeverityLevel.CRITICAL)
    @Description("A cart created by a logged-in customer is not bound to that customer: anyone who knows "
        + "the cart id can read it, change it and delete it without a token (IDOR). The OpenAPI spec "
        + "documents 401 for DELETE /carts/{id}. Expected: 401/403 for anyone except the owner.")
    @DisplayName("[SECURITY FINDING] A customer's cart can be read, changed and deleted by anyone")
    void cartOfCustomerIsOpenToEveryone() {
        assumeCredentials(CUSTOMER);
        CartsClient customer = new CartsClient(Specs.customer());
        String cartId = customer.create().then().statusCode(201).extract().path("id");
        customer.addItem(cartId, new CartItemRequest(productId, 1)).then().spec(Specs.ok());

        // anonymous user, not the owner
        carts.get(cartId).then().statusCode(200).body("id", equalTo(cartId));
        carts.updateQuantity(cartId, new CartItemRequest(productId, 9)).then().statusCode(200);
        carts.removeItem(cartId, productId).then().statusCode(204);
        carts.delete(cartId).then().statusCode(204);
    }
}
