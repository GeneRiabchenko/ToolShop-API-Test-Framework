package io.github.generiabchenko.toolshop.tests.invoices;

import io.github.generiabchenko.toolshop.clients.InvoicesClient;
import io.github.generiabchenko.toolshop.data.Lengths;
import io.github.generiabchenko.toolshop.models.Invoice;
import io.github.generiabchenko.toolshop.models.InvoiceRequest;
import io.github.generiabchenko.toolshop.specs.Specs;
import io.github.generiabchenko.toolshop.support.ProtectedEndpoints;
import io.qameta.allure.Description;
import io.qameta.allure.Severity;
import io.qameta.allure.SeverityLevel;
import io.qameta.allure.Story;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.ValueSource;

import java.util.List;
import java.util.Map;
import java.util.stream.Stream;

import static io.github.generiabchenko.toolshop.config.Role.ADMIN;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.equalTo;
import static org.hamcrest.Matchers.hasItem;

/** Level 2: invoice validation with boundary values, invalid input and known issues. */
@Story("Invoice validation")
class InvoiceValidationTest extends BaseInvoicesTest {

    private static final Lengths STREET = Lengths.of(1, 70);
    private static final String STATUS_MESSAGE_ERROR = "The status message field must be between 5 and 50 characters.";

    /** One invoice for the status checks: changing a status is repeatable. */
    private Invoice invoice;

    @BeforeAll
    void createInvoiceForStatusChecks() {
        invoice = createInvoice();
    }

    private static InvoiceRequest withStreet(InvoiceRequest r, String street) {
        return new InvoiceRequest(street, r.billingCity(), r.billingState(), r.billingCountry(),
            r.billingPostalCode(), r.paymentMethod(), r.cartId(), r.paymentDetails());
    }

    // ---- Boundary values: billing street ----

    @ParameterizedTest(name = "billing_street of {0} characters")
    @MethodSource("validStreetLengths")
    @Severity(SeverityLevel.MINOR)
    @DisplayName("Billing street inside 1..70 is accepted")
    void streetWithinLimitsIsAccepted(int length) {
        String street = Lengths.text(length);

        invoicesOf(owner).create(withStreet(InvoiceRequest.cashOnDelivery(filledCart()), street))
            .then().statusCode(201).body("billing_street", equalTo(street));
    }

    @ParameterizedTest(name = "billing_street of {0} characters")
    @MethodSource("invalidStreetLengths")
    @Severity(SeverityLevel.MINOR)
    @DisplayName("Billing street outside 1..70 is rejected with 422")
    void streetOutsideLimitsIsRejected(int length, String message) {
        String street = length == 0 ? "" : Lengths.text(length);

        invoicesOf(owner).create(withStreet(InvoiceRequest.cashOnDelivery(filledCart()), street))
            .then().statusCode(422).body("billing_street", hasItem(message));
    }

    static Stream<Integer> validStreetLengths() {
        return STREET.valid().boxed();
    }

    static Stream<Arguments> invalidStreetLengths() {
        return Stream.of(
            Arguments.of(0, "The billing street field is required."),
            Arguments.of(STREET.max() + 1, Lengths.tooLong("billing_street", STREET.max())));
    }

    @Test
    @Severity(SeverityLevel.MINOR)
    @DisplayName("Billing city over 40 and postal code over 10 characters are rejected")
    void cityAndPostalCodeTooLong() {
        InvoiceRequest r = InvoiceRequest.cashOnDelivery(filledCart());
        invoicesOf(owner).create(new InvoiceRequest(r.billingStreet(), Lengths.text(41), r.billingState(),
                r.billingCountry(), Lengths.text(11), r.paymentMethod(), r.cartId(), r.paymentDetails()))
            .then()
                .statusCode(422)
                .body("billing_city", hasItem(Lengths.tooLong("billing_city", 40)))
                .body("billing_postal_code", hasItem(Lengths.tooLong("billing_postal_code", 10)));
    }

    // ---- Boundary values: status message (admin) ----

    @ParameterizedTest(name = "status_message of {0} characters")
    @ValueSource(ints = {5, 6, 49, 50})
    @Severity(SeverityLevel.MINOR)
    @DisplayName("Status message inside 5..50 is accepted")
    void statusMessageWithinLimitsIsAccepted(int length) {
        assumeCredentials(ADMIN);
        new InvoicesClient(Specs.admin()).updateStatus(invoice.id(), "ON_HOLD", Lengths.text(length))
            .then().spec(Specs.ok()).body("success", equalTo(true));
    }

    @ParameterizedTest(name = "status_message of {0} characters")
    @ValueSource(ints = {4, 51})
    @Severity(SeverityLevel.MINOR)
    @DisplayName("Status message outside 5..50 is rejected with 422")
    void statusMessageOutsideLimitsIsRejected(int length) {
        assumeCredentials(ADMIN);
        new InvoicesClient(Specs.admin()).updateStatus(invoice.id(), "ON_HOLD", Lengths.text(length))
            .then().statusCode(422).body("errors.status_message", hasItem(STATUS_MESSAGE_ERROR));
    }

    @Test
    @Severity(SeverityLevel.NORMAL)
    @DisplayName("An unknown status is rejected with 422")
    void unknownStatus() {
        assumeCredentials(ADMIN);
        new InvoicesClient(Specs.admin()).updateStatus(invoice.id(), "LOST", "Not a status")
            .then().statusCode(422).body("errors.status", hasItem("The selected status is invalid."));
    }

    // ---- Other rules ----

    @Test
    @Severity(SeverityLevel.NORMAL)
    @DisplayName("An invoice without fields lists the required fields")
    void requiredFields() {
        invoicesOf(owner).create(new InvoiceRequest(null, null, null, null, null, null, null, null))
            .then()
                .statusCode(422)
                .body("payment_method", hasItem("The payment method field is required."))
                .body("billing_street", hasItem("The billing street field is required."))
                .body("billing_city", hasItem("The billing city field is required."));
    }

    @Test
    @Severity(SeverityLevel.NORMAL)
    @DisplayName("An unknown payment method is rejected with 422")
    void unknownPaymentMethod() {
        InvoiceRequest r = InvoiceRequest.cashOnDelivery(filledCart());
        invoicesOf(owner).create(new InvoiceRequest(r.billingStreet(), r.billingCity(), r.billingState(),
                r.billingCountry(), r.billingPostalCode(), "crypto", r.cartId(), r.paymentDetails()))
            .then().statusCode(422).body("payment_method", hasItem("The selected payment method is invalid."));
    }

    @Test
    @Severity(SeverityLevel.NORMAL)
    @DisplayName("A city that does not belong to the country is rejected")
    void cityMustMatchCountry() {
        InvoiceRequest r = InvoiceRequest.cashOnDelivery(filledCart());
        invoicesOf(owner).create(r.withBillingCity("Kyiv"))
            .then().statusCode(422)
            .body("billing_country", hasItem(containsString("does not match the entered address")));
    }

    @Test
    @Severity(SeverityLevel.NORMAL)
    @DisplayName("Unknown cart and unknown invoice return 404")
    void unknownIds() {
        invoicesOf(owner).create(InvoiceRequest.cashOnDelivery(ProtectedEndpoints.ANY_ID)).then().statusCode(404);
        invoicesOf(owner).get(ProtectedEndpoints.ANY_ID).then().statusCode(404);
    }

    @Test
    @Tag("known-issue")
    @Severity(SeverityLevel.MINOR)
    @Description("GET /invoices/{number}/download-pdf-status answers 400 {\"status\":\"NOT_INITIATED\"} for any "
        + "value, even an invoice number that does not exist or is malformed. Expected: 404 for an unknown invoice "
        + "(and 200 for the normal NOT_INITIATED state of an existing one).")
    @DisplayName("[KNOWN ISSUE] PDF status of an unknown invoice is NOT_INITIATED instead of 404")
    void pdfStatusOfUnknownInvoice() {
        for (String number : List.of("INV-0000000000", "not-an-invoice")) {
            invoicesOf(owner).pdfStatus(number)
                .then().statusCode(400).body("status", equalTo("NOT_INITIATED"));
        }
    }

    @Test
    @Tag("known-issue")
    @Severity(SeverityLevel.CRITICAL)
    @Description("An invoice is created from an empty cart (total 0). Expected: 422.")
    @DisplayName("[KNOWN ISSUE] An invoice is created from an empty cart")
    void emptyCartIsAccepted() {
        String emptyCart = carts.create().then().statusCode(201).extract().path("id");

        invoicesOf(owner).create(InvoiceRequest.cashOnDelivery(emptyCart)).then().statusCode(201);
    }

    @Test
    @Tag("known-issue")
    @Description("payment_method credit-card without payment_details crashes the server (500). Expected: 422.")
    @Severity(SeverityLevel.NORMAL)
    @DisplayName("[KNOWN ISSUE] Credit card without card details returns 500")
    void creditCardWithoutDetailsCausesServerError() {
        InvoiceRequest r = InvoiceRequest.cashOnDelivery(filledCart());
        invoicesOf(owner).create(new InvoiceRequest(r.billingStreet(), r.billingCity(), r.billingState(),
                r.billingCountry(), r.billingPostalCode(), "credit-card", r.cartId(), Map.of()))
            .then().statusCode(500);
    }
}
