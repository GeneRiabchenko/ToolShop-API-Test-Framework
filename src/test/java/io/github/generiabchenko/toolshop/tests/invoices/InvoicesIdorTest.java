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
import io.qameta.allure.Description;
import io.qameta.allure.Feature;
import io.qameta.allure.Severity;
import io.qameta.allure.SeverityLevel;
import io.qameta.allure.Story;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.util.Map;

import static org.hamcrest.Matchers.equalTo;
import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.not;
import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * IDOR for /invoices: the owner buys something, a stranger uses the owner's invoice id and number.
 * Each rejection is paired with a control showing the owner can do the same.
 * <p>
 * Note: invoices cannot be deleted through the API and a user with invoices cannot be deleted (409),
 * so every run leaves the owner and one invoice on the server.
 */
@Feature("Invoice")
@Story("Invoice IDOR")
class InvoicesIdorTest extends BaseTwoUsersTest {

    private Invoice invoice;

    @BeforeAll
    void ownerBuysSomething() {
        String productId = new ProductsClient(Specs.anonymous()).getAll(Map.of("page", 1))
            .then().spec(Specs.ok()).extract().path("data[0].id");
        CartsClient carts = new CartsClient(Specs.anonymous());
        String cartId = carts.create().then().statusCode(201).extract().path("id");
        carts.addItem(cartId, new CartItemRequest(productId, 1)).then().spec(Specs.ok());

        invoice = invoicesOf(owner).create(InvoiceRequest.cashOnDelivery(cartId))
            .then().statusCode(201).extract().as(Invoice.class);
    }

    private InvoicesClient invoicesOf(TestUser user) {
        return new InvoicesClient(as(user));
    }

    @Test
    @Severity(SeverityLevel.CRITICAL)
    @DisplayName("Another user cannot read the owner's invoice; the owner can")
    void strangerCannotRead() {
        invoicesOf(owner).get(invoice.id()).then().spec(Specs.ok())
            .body("invoice_number", equalTo(invoice.invoiceNumber()));

        invoicesOf(stranger).get(invoice.id())
            .then().statusCode(404).body("message", equalTo("Requested item not found"));
    }

    @Test
    @Severity(SeverityLevel.CRITICAL)
    @DisplayName("The owner's invoice is not in another user's list or search")
    void strangerCannotListOrSearch() {
        invoicesOf(owner).getAll().then().spec(Specs.ok())
            .body("data.id", hasItem(invoice.id()));

        invoicesOf(stranger).getAll().then().spec(Specs.ok())
            .body("data.id", not(hasItem(invoice.id())));
        invoicesOf(stranger).search(invoice.invoiceNumber()).then().spec(Specs.ok())
            .body("data.id", not(hasItem(invoice.id())));
    }

    @Test
    @Severity(SeverityLevel.CRITICAL)
    @DisplayName("Another user cannot change the owner's invoice with PUT or PATCH")
    void strangerCannotUpdate() {
        // a valid body, so the request is not stopped by validation (422) before the owner check
        String cartId = new CartsClient(Specs.anonymous()).create().then().statusCode(201).extract().path("id");
        invoicesOf(stranger).update(invoice.id(), InvoiceRequest.cashOnDelivery(cartId).withBillingCity("Delfzijl"))
            .then().statusCode(404);
        invoicesOf(stranger).patch(invoice.id(), Map.of("billing_city", "Hacked"))
            .then().statusCode(404);

        invoicesOf(owner).get(invoice.id()).then().spec(Specs.ok())
            .body("billing_city", equalTo(invoice.billingCity()));
    }

    @Test
    @Severity(SeverityLevel.CRITICAL)
    @DisplayName("Another user cannot download the owner's invoice PDF")
    void strangerCannotDownloadPdf() {
        invoicesOf(stranger).pdf(invoice.invoiceNumber())
            .then().statusCode(404);
    }

    @Test
    @Severity(SeverityLevel.CRITICAL)
    @DisplayName("The PDF status of the owner's invoice tells another user nothing")
    void pdfStatusRevealsNothingToStranger() {
        // the answer for another user's real invoice must not differ from the answer for an invoice
        // that does not exist; otherwise invoice numbers could be enumerated
        var forOwnersInvoice = invoicesOf(stranger).pdfStatus(invoice.invoiceNumber());
        var forUnknownInvoice = invoicesOf(stranger).pdfStatus("INV-0000000000");

        assertEquals(forUnknownInvoice.statusCode(), forOwnersInvoice.statusCode());
        assertEquals(forUnknownInvoice.asString(), forOwnersInvoice.asString());
    }

    @Test
    @Tag("security-finding")
    @Severity(SeverityLevel.BLOCKER)
    @Description("IDOR: PUT /invoices/{id}/status does not check the owner (or the admin role). "
        + "Any logged-in customer can change the status of another customer's invoice, e.g. mark it SHIPPED. "
        + "Expected: 403/404. The test pins the current behaviour.")
    @DisplayName("[SECURITY FINDING] Another user can change the status of the owner's invoice")
    void strangerCanChangeStatus() {
        invoicesOf(stranger).updateStatus(invoice.id(), "SHIPPED", "Changed by another user")
            .then().statusCode(200).body("success", equalTo(true));

        String status = invoicesOf(owner).get(invoice.id())
            .then().spec(Specs.ok()).extract().path("status");
        assertEquals("SHIPPED", status);
    }
}
