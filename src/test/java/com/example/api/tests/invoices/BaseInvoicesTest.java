package com.example.api.tests.invoices;

import com.example.api.auth.TestUser;
import com.example.api.clients.CartsClient;
import com.example.api.clients.InvoicesClient;
import com.example.api.clients.ProductsClient;
import com.example.api.models.CartItemRequest;
import com.example.api.models.Invoice;
import com.example.api.models.InvoiceRequest;
import com.example.api.specs.Specs;
import com.example.api.tests.BaseTwoUsersTest;
import io.qameta.allure.Feature;
import org.junit.jupiter.api.BeforeAll;

import java.math.BigDecimal;
import java.util.Map;

/**
 * Invoices are created by a fresh customer from a cart with a seed product.
 * Invoices cannot be deleted through the API, so tests create as few as they can.
 */
@Feature("Invoice")
abstract class BaseInvoicesTest extends BaseTwoUsersTest {

    protected static final int QUANTITY = 2;

    protected final CartsClient carts = new CartsClient(Specs.anonymous());
    protected String productId;
    protected BigDecimal productPrice;

    @BeforeAll
    void pickProduct() {
        var product = new ProductsClient(Specs.anonymous()).getAll(Map.of("page", 1))
            .then().spec(Specs.ok()).extract().jsonPath();
        productId = product.getString("data[0].id");
        productPrice = new BigDecimal(product.getString("data[0].price"));
    }

    protected InvoicesClient invoicesOf(TestUser user) {
        return new InvoicesClient(as(user));
    }

    /** A cart with QUANTITY pieces of the product. */
    protected String filledCart() {
        String cartId = carts.create().then().statusCode(201).extract().path("id");
        carts.addItem(cartId, new CartItemRequest(productId, QUANTITY)).then().spec(Specs.ok());
        return cartId;
    }

    protected Invoice createInvoice() {
        return invoicesOf(owner).create(InvoiceRequest.cashOnDelivery(filledCart()))
            .then().statusCode(201).extract().as(Invoice.class);
    }
}
