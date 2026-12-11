package io.github.generiabchenko.toolshop.tests.invoices;

import io.github.generiabchenko.toolshop.models.Invoice;
import io.github.generiabchenko.toolshop.specs.Specs;
import io.qameta.allure.Allure;
import io.qameta.allure.AttachmentOptions;
import io.qameta.allure.Description;
import io.qameta.allure.Severity;
import io.qameta.allure.SeverityLevel;
import io.qameta.allure.Story;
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
import java.util.Arrays;
import java.util.Locale;

import static org.assertj.core.api.SoftAssertions.assertSoftly;
import static org.hamcrest.Matchers.allOf;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.equalTo;
import static org.hamcrest.Matchers.startsWith;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Level 1 and 2 for the invoice PDF: one invoice is created for the class and the tests wait for its PDF once
 * (about 1-3 minutes, see {@link BaseInvoicesTest#waitForPdf}).
 * <p>
 * Note: invoices cannot be deleted through the API, so every run leaves the owner and one invoice on the server.
 */
@Story("Invoice PDF")
class InvoicePdfTest extends BaseInvoicesTest {

    private Invoice invoice;

    @BeforeAll
    void ownerBuysSomethingAndPdfIsRendered() {
        invoice = createInvoice();
        waitForPdf(invoice.invoiceNumber());
    }

    private byte[] download() {
        return invoicesOf(owner).pdf(invoice.invoiceNumber()).then().statusCode(200).extract().asByteArray();
    }

    /** PDF text with single spaces: table cells may wrap. */
    private static String text(byte[] pdf) throws IOException {
        try (PDDocument document = Loader.loadPDF(pdf)) {
            return new PDFTextStripper().getText(document).replaceAll("\\s+", " ");
        }
    }

    /** Amount as the invoice template prints it, e.g. $1,234.50 */
    private static String money(BigDecimal amount) {
        return "$" + String.format(Locale.US, "%,.2f", amount);
    }

    // ---- Level 1 ----

    @Test
    @Severity(SeverityLevel.NORMAL)
    @DisplayName("PDF status of a rendered invoice is COMPLETED")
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
            .header("Content-Disposition",
                allOf(startsWith("attachment"), containsString(invoice.invoiceNumber() + ".pdf")))
            .extract().asByteArray();
        Allure.attachment(invoice.invoiceNumber() + ".pdf", "application/pdf",
            new ByteArrayInputStream(pdf), AttachmentOptions.withFileExtension("pdf"));

        assertEquals("%PDF-", new String(Arrays.copyOf(pdf, 5), StandardCharsets.US_ASCII), "PDF header");
        assertTrue(new String(pdf, StandardCharsets.ISO_8859_1).stripTrailing().endsWith("%%EOF"), "PDF trailer");
        try (PDDocument document = Loader.loadPDF(pdf)) {
            assertTrue(document.getNumberOfPages() >= 1, "PDF has at least one page");
        }
    }

    // ---- Level 2 ----

    @Test
    @Severity(SeverityLevel.CRITICAL)
    @Description("The PDF text is compared with the invoice from the API: number, billing address, "
        + "the product line (name, quantity, line total) and the invoice total.")
    @DisplayName("The PDF shows the invoice number, billing address, product line and total")
    void pdfMatchesInvoice() throws IOException {
        Invoice actual = invoicesOf(owner).get(invoice.id()).then().spec(Specs.ok()).extract().as(Invoice.class);
        String text = text(download());
        Allure.attachment("PDF text", text);

        String lineTotal = money(productPrice.multiply(BigDecimal.valueOf(QUANTITY)));
        assertSoftly(softly -> {
            softly.assertThat(text).as("invoice number").contains("Invoice Number " + invoice.invoiceNumber());
            softly.assertThat(text).as("billing street").contains("Main street 1");
            softly.assertThat(text).as("billing postcode").contains("1017CG");
            softly.assertThat(text).as("billing city").contains(actual.billingCity());
            softly.assertThat(text).as("quantity and product name").contains(QUANTITY + " " + productName);
            softly.assertThat(text).as("line total").contains(lineTotal);
            softly.assertThat(text).as("invoice total").contains("Total " + money(actual.total()));
        });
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
