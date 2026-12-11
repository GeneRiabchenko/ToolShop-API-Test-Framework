package io.github.generiabchenko.toolshop.tests.invoices;

import io.github.generiabchenko.toolshop.auth.TestUser;
import io.github.generiabchenko.toolshop.clients.CartsClient;
import io.github.generiabchenko.toolshop.clients.InvoicesClient;
import io.github.generiabchenko.toolshop.clients.ProductsClient;
import io.github.generiabchenko.toolshop.models.CartItemRequest;
import io.github.generiabchenko.toolshop.models.Invoice;
import io.github.generiabchenko.toolshop.models.InvoiceRequest;
import io.github.generiabchenko.toolshop.specs.Specs;
import io.github.generiabchenko.toolshop.tests.BaseTwoUsersTest;
import io.qameta.allure.Feature;
import io.qameta.allure.Step;
import org.junit.jupiter.api.BeforeAll;

import java.math.BigDecimal;
import java.time.Duration;
import java.util.Map;

import static org.awaitility.Awaitility.await;
import static org.hamcrest.Matchers.equalTo;

/**
 * Invoices are created by a fresh customer from a cart with a seed product.
 * Invoices cannot be deleted through the API, so tests create as few as they can.
 */
@Feature("Invoice")
abstract class BaseInvoicesTest extends BaseTwoUsersTest {

    protected static final int QUANTITY = 2;
    private static final Duration PDF_TIMEOUT = Duration.ofMinutes(4);
    private static final Duration PDF_POLL_INTERVAL = Duration.ofSeconds(10);

    protected final CartsClient carts = new CartsClient(Specs.anonymous());
    protected String productId;
    protected BigDecimal productPrice;
    protected String productName;

    @BeforeAll
    void pickProduct() {
        var product = new ProductsClient(Specs.anonymous()).getAll(Map.of("page", 1))
            .then().spec(Specs.ok()).extract().jsonPath();
        productId = product.getString("data[0].id");
        productPrice = new BigDecimal(product.getString("data[0].price"));
        productName = product.getString("data[0].name");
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

    /**
     * The PDF is rendered in the background: a scheduled job picks up new invoices every minute,
     * so it is usually ready 1-3 minutes after checkout. Awaitility polls the status until it is COMPLETED
     * and fails with the last status after the timeout.
     */
    @Step("Wait until the PDF of invoice {invoiceNumber} is rendered")
    protected void waitForPdf(String invoiceNumber) {
        await("PDF of " + invoiceNumber + " is COMPLETED")
            .atMost(PDF_TIMEOUT)
            .pollInterval(PDF_POLL_INTERVAL)
            .until(() -> invoicesOf(owner).pdfStatus(invoiceNumber).path("status"), equalTo("COMPLETED"));
    }

    protected Invoice createInvoice() {
        return invoicesOf(owner).create(InvoiceRequest.cashOnDelivery(filledCart()))
            .then().statusCode(201).extract().as(Invoice.class);
    }
}
