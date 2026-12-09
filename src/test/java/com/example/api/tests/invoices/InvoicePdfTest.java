package com.example.api.tests.invoices;

import com.example.api.clients.ProductsClient;
import com.example.api.models.Invoice;
import com.example.api.models.InvoiceRequest;
import com.example.api.specs.Specs;
import io.qameta.allure.Allure;
import io.qameta.allure.AttachmentOptions;
import io.qameta.allure.Description;
import io.qameta.allure.Severity;
import io.qameta.allure.SeverityLevel;
import io.qameta.allure.Step;
import io.qameta.allure.Story;
import io.restassured.response.Response;
import org.apache.pdfbox.Loader;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.text.PDFTextStripper;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.util.Arrays;
import java.util.Locale;

import static org.hamcrest.Matchers.allOf;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.equalTo;
import static org.hamcrest.Matchers.startsWith;
import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.fail;

/**
 * The server renders an invoice PDF in the background: a scheduled job picks up new invoices every minute
 * and a queue worker renders them, so the PDF is usually ready 1-2 minutes after checkout.
 * One invoice is created for the class and the tests wait for its PDF once.
 */
@Story("Invoice PDF")
class InvoicePdfTest extends BaseInvoicesTest {

    private static final Duration PDF_TIMEOUT = Duration.ofMinutes(4);
    private static final Duration POLL_INTERVAL = Duration.ofSeconds(10);

    private Invoice invoice;
    private String productName;

    @BeforeAll
    void createInvoiceAndWaitForPdf() throws InterruptedException {
        invoice = invoicesOf(owner).create(InvoiceRequest.cashOnDelivery(filledCart()))
            .then().statusCode(201).extract().as(Invoice.class);
        productName = new ProductsClient(Specs.anonymous()).getById(productId)
            .then().spec(Specs.ok()).extract().path("name");
        waitForPdf(invoice.invoiceNumber());
    }

    @Step("Wait until the PDF of invoice {invoiceNumber} is COMPLETED")
    private void waitForPdf(String invoiceNumber) throws InterruptedException {
        Instant deadline = Instant.now().plus(PDF_TIMEOUT);
        String status = null;
        while (Instant.now().isBefore(deadline)) {
            Response response = invoicesOf(owner).pdfStatus(invoiceNumber);
            status = response.path("status");
            if ("COMPLETED".equals(status)) {
                return;
            }
            Thread.sleep(POLL_INTERVAL.toMillis());
        }
        fail("PDF of " + invoiceNumber + " was not ready after " + PDF_TIMEOUT + ", last status: " + status);
    }

    private static String text(byte[] pdf) throws IOException {
        try (PDDocument document = Loader.loadPDF(pdf)) {
            // table cells may wrap: compare against text with single spaces
            return new PDFTextStripper().getText(document).replaceAll("\\s+", " ");
        }
    }

    private static String money(BigDecimal amount) {
        return "$" + String.format(Locale.US, "%,.2f", amount);
    }

    @Test
    @Severity(SeverityLevel.NORMAL)
    @DisplayName("PDF status of a rendered invoice is COMPLETED with 200")
    void statusIsCompleted() {
        invoicesOf(owner).pdfStatus(invoice.invoiceNumber())
            .then().spec(Specs.ok()).body("status", equalTo("COMPLETED"));
    }

    @Test
    @Severity(SeverityLevel.CRITICAL)
    @DisplayName("The owner downloads a valid PDF file named after the invoice number")
    void pdfIsDownloaded() throws IOException {
        byte[] pdf = invoicesOf(owner).pdf(invoice.invoiceNumber())
            .then().statusCode(200)
            .contentType(startsWith("application/pdf"))
            .header("Content-Disposition", allOf(startsWith("attachment"), containsString(invoice.invoiceNumber() + ".pdf")))
            .extract().asByteArray();
        Allure.attachment(invoice.invoiceNumber() + ".pdf", "application/pdf",
            new ByteArrayInputStream(pdf), AttachmentOptions.withFileExtension("pdf"));

        assertEquals("%PDF-", new String(Arrays.copyOf(pdf, 5), StandardCharsets.US_ASCII), "PDF header");
        assertTrue(new String(pdf, StandardCharsets.ISO_8859_1).stripTrailing().endsWith("%%EOF"), "PDF trailer");
        try (PDDocument document = Loader.loadPDF(pdf)) {
            assertTrue(document.getNumberOfPages() >= 1, "PDF has at least one page");
        }
    }

    @Test
    @Severity(SeverityLevel.CRITICAL)
    @Description("The PDF text is compared with the invoice from the API: number, billing address, "
        + "the product line (name, quantity, line total) and the invoice total.")
    @DisplayName("The PDF shows the invoice number, billing address, product line and total")
    void pdfMatchesInvoice() throws IOException {
        Invoice actual = invoicesOf(owner).get(invoice.id()).then().spec(Specs.ok()).extract().as(Invoice.class);
        String text = text(invoicesOf(owner).pdf(invoice.invoiceNumber())
            .then().statusCode(200).extract().asByteArray());
        Allure.attachment("PDF text", text);

        BigDecimal lineTotal = productPrice.multiply(BigDecimal.valueOf(QUANTITY));
        assertAll(
            () -> assertTrue(text.contains("Invoice Number " + invoice.invoiceNumber()), "invoice number"),
            () -> assertTrue(text.contains("Main street 1"), "billing street"),
            () -> assertTrue(text.contains("1017CG"), "billing postcode"),
            () -> assertTrue(text.contains(actual.billingCity()), "billing city"),
            () -> assertTrue(text.contains(productName), "product name"),
            () -> assertTrue(text.contains(QUANTITY + " " + productName), "product quantity"),
            () -> assertTrue(text.contains(money(lineTotal)), "line total " + money(lineTotal)),
            () -> assertTrue(text.contains("Total " + money(actual.total())), "invoice total " + money(actual.total()))
        );
    }

    @Test
    @Tag("security-finding")
    @Severity(SeverityLevel.BLOCKER)
    @Description("IDOR: GET /invoices/{number}/download-pdf only checks that the file exists, not who owns the "
        + "invoice. Once the PDF is rendered, any logged-in user who knows or guesses the invoice number "
        + "downloads it with the owner's name, address and order. Expected: 403/404. The test pins the current "
        + "behaviour. (InvoicesIdorTest#strangerCannotDownloadPdf passes only because it runs before the PDF exists.)")
    @DisplayName("[SECURITY FINDING] Another user downloads the owner's invoice PDF once it is rendered")
    void strangerDownloadsRenderedPdf() throws IOException {
        byte[] pdf = invoicesOf(stranger).pdf(invoice.invoiceNumber())
            .then().statusCode(200).contentType(startsWith("application/pdf"))
            .extract().asByteArray();

        assertTrue(text(pdf).contains(invoice.invoiceNumber()), "the PDF is the owner's invoice");
    }
}
