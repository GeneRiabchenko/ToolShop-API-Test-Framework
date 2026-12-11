package io.github.generiabchenko.toolshop.tests.payment;

import io.github.generiabchenko.toolshop.clients.PaymentClient;
import io.github.generiabchenko.toolshop.models.PaymentRequest;
import io.github.generiabchenko.toolshop.models.PaymentRequest.CreditCard;
import io.github.generiabchenko.toolshop.specs.Specs;
import io.github.generiabchenko.toolshop.tests.BaseApiTest;
import com.github.tomakehurst.wiremock.WireMockServer;
import com.github.tomakehurst.wiremock.http.Fault;
import io.qameta.allure.Feature;
import io.qameta.allure.Severity;
import io.qameta.allure.SeverityLevel;
import io.qameta.allure.Story;
import io.restassured.response.Response;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInstance;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;

import static com.github.tomakehurst.wiremock.client.WireMock.aResponse;
import static com.github.tomakehurst.wiremock.client.WireMock.containing;
import static com.github.tomakehurst.wiremock.client.WireMock.equalTo;
import static com.github.tomakehurst.wiremock.client.WireMock.matchingJsonPath;
import static com.github.tomakehurst.wiremock.client.WireMock.post;
import static com.github.tomakehurst.wiremock.client.WireMock.postRequestedFor;
import static com.github.tomakehurst.wiremock.client.WireMock.urlEqualTo;
import static com.github.tomakehurst.wiremock.core.WireMockConfiguration.wireMockConfig;
import static io.restassured.module.jsv.JsonSchemaValidator.matchesJsonSchemaInClasspath;
import static org.hamcrest.Matchers.hasItem;
import static org.junit.jupiter.api.Assertions.assertThrows;

/**
 * Credit card payment against a local WireMock server instead of the demo API.
 * <p>
 * What this checks: our client sends the right request and the tests handle responses the real API
 * cannot produce on demand (declined card, outage, slow or broken response).
 * What it does not check: how the real API behaves — that is PaymentTest.
 * <p>
 * Stub responses copy the real API's format. Card data is a dummy (all zeros) and never leaves the machine.
 * The mock server is shared by the tests of this class, so they run one after another.
 */
@Tag("mock")
@Feature("Payment")
@Story("Payment (mock server)")
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
@Execution(ExecutionMode.SAME_THREAD)
class PaymentMockTest extends BaseApiTest {

    private static final String PATH = "/payment/check";

    private WireMockServer server;
    private PaymentClient payments;

    @BeforeAll
    void startServer() {
        server = new WireMockServer(wireMockConfig().dynamicPort());
        server.start();
        payments = new PaymentClient(Specs.at(server.baseUrl()));
    }

    @AfterAll
    void stopServer() {
        server.stop();
    }

    @BeforeEach
    void resetStubs() {
        server.resetAll();
    }

    private void stub(int status, String body) {
        server.stubFor(post(urlEqualTo(PATH))
            .willReturn(aResponse().withStatus(status).withHeader("Content-Type", "application/json").withBody(body)));
    }

    // ---- Level 1 ----

    @Test
    @Severity(SeverityLevel.BLOCKER)
    @DisplayName("A credit card payment succeeds and the response matches the contract")
    void creditCardPaymentSucceeds() {
        stub(200, "{\"message\":\"Payment was successful\"}");

        payments.check(PaymentRequest.creditCard(CreditCard.dummy()))
            .then().spec(Specs.ok())
                .body(matchesJsonSchemaInClasspath("schemas/payment.json"))
                .body("message", org.hamcrest.Matchers.equalTo("Payment was successful"));
    }

    @Test
    @Severity(SeverityLevel.CRITICAL)
    @DisplayName("The client sends the card in the format the API expects")
    void requestMatchesApiContract() {
        stub(200, "{\"message\":\"Payment was successful\"}");

        payments.check(PaymentRequest.creditCard(CreditCard.dummy()));

        server.verify(1, postRequestedFor(urlEqualTo(PATH))
            .withHeader("Content-Type", containing("application/json"))
            .withRequestBody(matchingJsonPath("$.payment_method", equalTo("credit-card")))
            .withRequestBody(matchingJsonPath("$.payment_details.credit_card_number", equalTo("0000-0000-0000-0000")))
            .withRequestBody(matchingJsonPath("$.payment_details.expiration_date", equalTo("12/2099")))
            .withRequestBody(matchingJsonPath("$.payment_details.cvv", equalTo("000")))
            .withRequestBody(matchingJsonPath("$.payment_details.card_holder_name", equalTo("Test User"))));
    }

    @Test
    @Severity(SeverityLevel.CRITICAL)
    @DisplayName("A payment is sent exactly once (no double charge)")
    void paymentIsSentOnce() {
        stub(200, "{\"message\":\"Payment was successful\"}");

        payments.check(PaymentRequest.creditCard(CreditCard.dummy()));

        server.verify(1, postRequestedFor(urlEqualTo(PATH)));
    }

    // ---- Level 2: responses the real API does not give on demand ----

    @Test
    @Severity(SeverityLevel.NORMAL)
    @DisplayName("Validation errors (422) are returned per field")
    void validationErrors() {
        stub(422, "{\"message\":\"The payment details.cvv field format is invalid.\","
            + "\"errors\":{\"payment_details.cvv\":[\"The payment details.cvv field format is invalid.\"]}}");

        payments.check(PaymentRequest.creditCard(new CreditCard("0000-0000-0000-0000", "12/2099", "0", "Test User")))
            .then().statusCode(422)
            .body("errors.'payment_details.cvv'", hasItem("The payment details.cvv field format is invalid."));
    }

    @Test
    @Severity(SeverityLevel.CRITICAL)
    @DisplayName("A declined card is reported as 402 with a reason")
    void declinedCard() {
        stub(402, "{\"message\":\"Card declined\",\"reason\":\"insufficient_funds\"}");

        payments.check(PaymentRequest.creditCard(CreditCard.dummy()))
            .then().statusCode(402)
            .body("reason", org.hamcrest.Matchers.equalTo("insufficient_funds"));
    }

    @Test
    @Severity(SeverityLevel.NORMAL)
    @DisplayName("A payment service outage is reported as 503 with Retry-After")
    void serviceUnavailable() {
        server.stubFor(post(urlEqualTo(PATH)).willReturn(aResponse().withStatus(503)
            .withHeader("Retry-After", "30")
            .withHeader("Content-Type", "application/json")
            .withBody("{\"message\":\"Payment provider unavailable\"}")));

        payments.check(PaymentRequest.creditCard(CreditCard.dummy()))
            .then().statusCode(503).header("Retry-After", "30");
    }

    @Test
    @Severity(SeverityLevel.MINOR)
    @DisplayName("A response slower than 5 s fails the response-time check of Specs.ok()")
    void slowResponseIsCaught() {
        server.stubFor(post(urlEqualTo(PATH)).willReturn(aResponse().withStatus(200)
            .withHeader("Content-Type", "application/json")
            .withBody("{\"message\":\"Payment was successful\"}")
            .withFixedDelay(5_200)));

        Response response = payments.check(PaymentRequest.creditCard(CreditCard.dummy()));

        assertThrows(AssertionError.class, () -> response.then().spec(Specs.ok()));
    }

    @Test
    @Severity(SeverityLevel.MINOR)
    @DisplayName("A broken response body fails the contract check")
    void brokenBodyIsCaught() {
        stub(200, "{\"status\":\"ok\"}");   // no "message" field

        Response response = payments.check(PaymentRequest.creditCard(CreditCard.dummy()));

        assertThrows(AssertionError.class, () -> response.then()
            .body(matchesJsonSchemaInClasspath("schemas/payment.json")));
    }

    @Test
    @Severity(SeverityLevel.CRITICAL)
    @DisplayName("A dropped connection is raised as an error, not a successful payment")
    void droppedConnection() {
        server.stubFor(post(urlEqualTo(PATH)).willReturn(aResponse().withFault(Fault.CONNECTION_RESET_BY_PEER)));

        assertThrows(Exception.class, () -> payments.check(PaymentRequest.creditCard(CreditCard.dummy())));
    }
}
