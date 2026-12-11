package io.github.generiabchenko.toolshop.clients;

import io.github.generiabchenko.toolshop.models.InvoiceRequest;
import io.qameta.allure.Step;
import io.restassured.response.Response;
import io.restassured.specification.RequestSpecification;

import java.util.HashMap;
import java.util.Map;

import static io.restassured.RestAssured.given;

/** Client for /invoices. All endpoints need a token; invoices belong to the token's user. */
public class InvoicesClient {

    private static final String INVOICE = "/invoices/{invoiceId}";

    private final RequestSpecification spec;

    public InvoicesClient(RequestSpecification spec) {
        this.spec = spec;
    }

    @Step("Create invoice")
    public Response create(InvoiceRequest body) {
        return given().spec(spec).body(body).when().post("/invoices");
    }

    @Step("Get my invoices")
    public Response getAll() {
        return given().spec(spec).when().get("/invoices");
    }

    @Step("Get invoice {invoiceId}")
    public Response get(String invoiceId) {
        return given().spec(spec).pathParam("invoiceId", invoiceId).when().get(INVOICE);
    }

    @Step("Search invoices by \"{query}\"")
    public Response search(String query) {
        return given().spec(spec).queryParam("q", query).when().get("/invoices/search");
    }

    @Step("Update invoice {invoiceId}")
    public Response update(String invoiceId, InvoiceRequest body) {
        return given().spec(spec).pathParam("invoiceId", invoiceId).body(body).when().put(INVOICE);
    }

    @Step("Partially update invoice {invoiceId}")
    public Response patch(String invoiceId, Map<String, ?> body) {
        return given().spec(spec).pathParam("invoiceId", invoiceId).body(body).when().patch(INVOICE);
    }

    @Step("Set status of invoice {invoiceId} to {status}")
    public Response updateStatus(String invoiceId, String status, String message) {
        Map<String, Object> body = new HashMap<>();
        body.put("status", status);
        if (message != null) {
            body.put("status_message", message);
        }
        return given().spec(spec).pathParam("invoiceId", invoiceId).body(body).when().put(INVOICE + "/status");
    }

    @Step("Get PDF status of invoice {invoiceNumber}")
    public Response pdfStatus(String invoiceNumber) {
        return given().spec(spec).pathParam("number", invoiceNumber).when().get("/invoices/{number}/download-pdf-status");
    }

    @Step("Download PDF of invoice {invoiceNumber}")
    public Response pdf(String invoiceNumber) {
        return given().spec(spec).pathParam("number", invoiceNumber).when().get("/invoices/{number}/download-pdf");
    }
}
