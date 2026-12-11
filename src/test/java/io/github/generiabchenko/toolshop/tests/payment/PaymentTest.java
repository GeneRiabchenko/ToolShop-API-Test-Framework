package io.github.generiabchenko.toolshop.tests.payment;

import io.github.generiabchenko.toolshop.specs.Specs;
import io.github.generiabchenko.toolshop.tests.BaseApiTest;
import io.qameta.allure.Description;
import io.qameta.allure.Feature;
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

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;

import static io.restassured.RestAssured.given;
import static io.restassured.module.jsv.JsonSchemaValidator.matchesJsonSchemaInClasspath;
import static org.hamcrest.Matchers.equalTo;
import static org.hamcrest.Matchers.hasItem;

/**
 * POST /payment/check is a mock payment check without a token, so there are no auth tests here.
 * Only dummy values are used; no real card or bank data.
 */
@Feature("Payment")
class PaymentTest extends BaseApiTest {

    private static final String SUCCESS = "Payment was successful";

    private static Response check(String method, Map<String, ?> details) {
        Map<String, Object> body = new HashMap<>();
        if (method != null) {
            body.put("payment_method", method);
        }
        if (details != null) {
            body.put("payment_details", details);
        }
        return given().spec(Specs.anonymous()).body(body).when().post("/payment/check");
    }

    // ---- Level 1 ----

    @ParameterizedTest(name = "{0}")
    @MethodSource("validPayments")
    @Story("Payment check")
    @Severity(SeverityLevel.BLOCKER)
    @DisplayName("A payment with complete details is successful")
    void validPaymentSucceeds(String method, Map<String, ?> details) {
        check(method, details).then().spec(Specs.ok())
            .body(matchesJsonSchemaInClasspath("schemas/payment.json"))
            .body("message", equalTo(SUCCESS));
    }

    static Stream<Arguments> validPayments() {
        return Stream.of(
            Arguments.of("cash-on-delivery", Map.of()),
            Arguments.of("buy-now-pay-later", Map.of("monthly_installments", "3")),
            Arguments.of("gift-card", Map.of("gift_card_number", "0000000000000000", "validation_code", "0000")),
            Arguments.of("bank-transfer", Map.of("bank_name", "Test Bank", "account_name", "Test User",
                "account_number", "000000"))
        );
    }

    // ---- Level 2 ----

    @ParameterizedTest(name = "{0}")
    @MethodSource("requiredDetails")
    @Story("Payment validation")
    @Severity(SeverityLevel.NORMAL)
    @DisplayName("Missing payment details are listed per method")
    void detailsAreRequired(String method, List<String> fields) {
        Response response = check(method, Map.of());
        response.then().statusCode(422);
        for (String field : fields) {
            response.then().body("errors.'payment_details." + field + "'",
                hasItem("The payment details." + field.replace('_', ' ') + " field is required."));
        }
    }

    static Stream<Arguments> requiredDetails() {
        return Stream.of(
            Arguments.of("buy-now-pay-later", List.of("monthly_installments")),
            Arguments.of("gift-card", List.of("gift_card_number", "validation_code")),
            Arguments.of("bank-transfer", List.of("bank_name", "account_name", "account_number")),
            Arguments.of("credit-card", List.of("credit_card_number", "expiration_date", "cvv", "card_holder_name"))
        );
    }

    @Test
    @Story("Payment validation")
    @Severity(SeverityLevel.NORMAL)
    @DisplayName("Malformed credit card details are rejected with format errors")
    void malformedCardIsRejected() {
        check("credit-card", Map.of("credit_card_number", "abc", "expiration_date", "13/99",
                "cvv", "1", "card_holder_name", "Test"))
            .then()
                .statusCode(422)
                .body("errors.'payment_details.credit_card_number'",
                    hasItem("The payment details.credit card number field format is invalid."));
    }

    @Test
    @Tag("known-issue")
    @Story("Payment validation")
    @Severity(SeverityLevel.CRITICAL)
    @Description("An unknown payment method and even an empty request are reported as a successful payment. "
        + "Expected: 422 with payment_method required / invalid.")
    @DisplayName("[KNOWN ISSUE] Unknown method and empty request are 'successful' payments")
    void unknownMethodSucceeds() {
        check("crypto", Map.of()).then().statusCode(200).body("message", equalTo(SUCCESS));
        check(null, null).then().statusCode(200).body("message", equalTo(SUCCESS));
    }

    @Test
    @Tag("known-issue")
    @Story("Payment validation")
    @Description("monthly_installments has no range: 0 and 13 are accepted. Expected: a fixed set (e.g. 3, 6, 9, 12).")
    @Severity(SeverityLevel.NORMAL)
    @DisplayName("[KNOWN ISSUE] Any number of installments is accepted, including 0")
    void installmentsHaveNoRange() {
        check("buy-now-pay-later", Map.of("monthly_installments", "0")).then().statusCode(200);
        check("buy-now-pay-later", Map.of("monthly_installments", "13")).then().statusCode(200);
    }
}
