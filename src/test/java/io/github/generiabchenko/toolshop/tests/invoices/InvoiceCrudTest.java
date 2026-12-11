package io.github.generiabchenko.toolshop.tests.invoices;

import io.github.generiabchenko.toolshop.clients.InvoicesClient;
import io.github.generiabchenko.toolshop.models.Invoice;
import io.github.generiabchenko.toolshop.models.InvoiceRequest;
import io.github.generiabchenko.toolshop.specs.Specs;
import io.qameta.allure.Severity;
import io.qameta.allure.SeverityLevel;
import io.qameta.allure.Story;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.HashMap;
import java.util.Map;

import static io.github.generiabchenko.toolshop.config.Role.ADMIN;
import static io.restassured.RestAssured.given;
import static io.restassured.module.jsv.JsonSchemaValidator.matchesJsonSchemaInClasspath;
import static org.hamcrest.Matchers.equalTo;
import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.startsWith;
import static org.junit.jupiter.api.Assertions.assertEquals;

/** Level 1: checkout creates an invoice; the customer reads and updates it; an admin changes its status. */
@Story("Invoice CRUD")
class InvoiceCrudTest extends BaseInvoicesTest {

    @Test
    @Severity(SeverityLevel.BLOCKER)
    @DisplayName("Checkout creates an invoice with the right total, readable by its owner")
    void invoiceIsCreated() {
        Invoice invoice = invoicesOf(owner).create(InvoiceRequest.cashOnDelivery(filledCart()))
            .then().statusCode(201)
            .body("user_id", equalTo(owner.id()))
            .extract().as(Invoice.class);

        invoicesOf(owner).get(invoice.id()).then().spec(Specs.ok())
            .body(matchesJsonSchemaInClasspath("schemas/invoice.json"))
            .body("status", equalTo("AWAITING_FULFILLMENT"))
            .body("invoicelines[0].product_id", equalTo(productId))
            .body("invoicelines[0].quantity", equalTo(QUANTITY));

        BigDecimal total = new BigDecimal(invoicesOf(owner).get(invoice.id()).path("total").toString());
        assertEquals(0, productPrice.multiply(BigDecimal.valueOf(QUANTITY)).compareTo(total));
    }

    @Test
    @Severity(SeverityLevel.CRITICAL)
    @DisplayName("The invoice is in the owner's list and found by its number")
    void invoiceIsListedAndFound() {
        Invoice invoice = createInvoice();

        invoicesOf(owner).getAll().then().spec(Specs.ok())
            .body("data.id", hasItem(invoice.id()));
        invoicesOf(owner).search(invoice.invoiceNumber()).then().spec(Specs.ok())
            .body("data.id", hasItem(invoice.id()));
    }

    @Test
    @Severity(SeverityLevel.BLOCKER)
    @DisplayName("The owner updates the billing street with PUT and PATCH")
    void invoiceIsUpdated() {
        Invoice invoice = createInvoice();
        InvoiceRequest changed = new InvoiceRequest("Put street 2", "Delfzijl", "Zeeland", "NL", "1017CG",
            "cash-on-delivery", filledCart(), Map.of());

        invoicesOf(owner).update(invoice.id(), changed).then().spec(Specs.ok()).body("success", equalTo(true));
        invoicesOf(owner).get(invoice.id()).then().body("billing_street", equalTo("Put street 2"));

        invoicesOf(owner).patch(invoice.id(), Map.of("billing_street", "Patch street 3"))
            .then().spec(Specs.ok()).body("success", equalTo(true));
        invoicesOf(owner).get(invoice.id()).then().body("billing_street", equalTo("Patch street 3"));
    }

    @Test
    @Severity(SeverityLevel.CRITICAL)
    @DisplayName("Admin changes the invoice status")
    void adminChangesStatus() {
        assumeCredentials(ADMIN);
        Invoice invoice = createInvoice();

        new InvoicesClient(Specs.admin()).updateStatus(invoice.id(), "SHIPPED", "Sent by courier")
            .then().spec(Specs.ok()).body("success", equalTo(true));

        invoicesOf(owner).get(invoice.id()).then()
            .body("status", equalTo("SHIPPED"))
            .body("status_message", equalTo("Sent by courier"));
    }

    @Test
    @Severity(SeverityLevel.NORMAL)
    @DisplayName("A new invoice has no PDF yet: status NOT_INITIATED, download not available")
    void newInvoiceHasNoPdf() {
        Invoice invoice = createInvoice();

        // the API answers 400 for this normal state (see InvoiceValidationTest for the known issue)
        invoicesOf(owner).pdfStatus(invoice.invoiceNumber())
            .then().statusCode(400).body("status", equalTo("NOT_INITIATED"));
        invoicesOf(owner).pdf(invoice.invoiceNumber())
            .then().statusCode(404).body("message", equalTo("Document not created. Try again later."));
    }

    @Test
    @Severity(SeverityLevel.CRITICAL)
    @DisplayName("A guest checks out without an account")
    void guestCheckout() {
        Map<String, Object> body = new HashMap<>(Map.of(
            "billing_street", "Main street 1", "billing_city", "Delfzijl", "billing_state", "Zeeland",
            "billing_country", "NL", "billing_postal_code", "1017CG", "payment_method", "cash-on-delivery",
            "cart_id", filledCart(), "payment_details", Map.of()));
        body.putAll(Map.of("guest_email", "guest-" + owner.id() + "@example.com",
            "guest_first_name", "Guest", "guest_last_name", "Buyer"));

        given().spec(Specs.anonymous()).body(body).when().post("/invoices/guest")
            .then().statusCode(201).body("invoice_number", startsWith("INV-"));
    }
}
