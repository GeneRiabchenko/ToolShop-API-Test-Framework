package io.github.generiabchenko.toolshop.clients;

import io.qameta.allure.Step;
import io.restassured.response.Response;
import io.restassured.specification.RequestSpecification;

import java.io.File;
import java.util.Map;

import static io.restassured.RestAssured.given;

/** Client for /messages (contact form). */
public class MessagesClient {

    private static final String MESSAGE = "/messages/{messageId}";

    private final RequestSpecification spec;

    public MessagesClient(RequestSpecification spec) {
        this.spec = spec;
    }

    @Step("Send contact message")
    public Response send(Map<String, ?> body) {
        return given().spec(spec).body(body).when().post("/messages");
    }

    @Step("Get messages")
    public Response getAll() {
        return given().spec(spec).when().get("/messages");
    }

    @Step("Get message {messageId}")
    public Response get(String messageId) {
        return given().spec(spec).pathParam("messageId", messageId).when().get(MESSAGE);
    }

    @Step("Reply to message {messageId}")
    public Response reply(String messageId, String text) {
        return given().spec(spec).pathParam("messageId", messageId).body(Map.of("message", text))
            .when().post(MESSAGE + "/reply");
    }

    @Step("Set status of message {messageId} to {status}")
    public Response setStatus(String messageId, String status) {
        return given().spec(spec).pathParam("messageId", messageId).body(Map.of("status", status))
            .when().put(MESSAGE + "/status");
    }

    @Step("Attach file to message {messageId}")
    public Response attach(String messageId, File file) {
        return given().spec(spec).contentType("multipart/form-data").pathParam("messageId", messageId)
            .multiPart("file", file, "text/plain")
            .when().post(MESSAGE + "/attach-file");
    }
}
