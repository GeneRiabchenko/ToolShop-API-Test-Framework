package io.github.generiabchenko.toolshop.clients;

import io.github.generiabchenko.toolshop.models.PaymentRequest;
import io.qameta.allure.Step;
import io.restassured.response.Response;
import io.restassured.specification.RequestSpecification;

import static io.restassured.RestAssured.given;

/** Client for POST /payment/check. Works against the real API or a mock server, depending on the spec. */
public class PaymentClient {

    private final RequestSpecification spec;

    public PaymentClient(RequestSpecification spec) {
        this.spec = spec;
    }

    @Step("Check payment with {request.paymentMethod}")
    public Response check(PaymentRequest request) {
        return given().spec(spec).body(request).when().post("/payment/check");
    }
}
