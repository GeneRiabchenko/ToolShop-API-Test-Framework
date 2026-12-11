package io.github.generiabchenko.toolshop.clients;

import io.github.generiabchenko.toolshop.models.ProductRequest;
import io.github.generiabchenko.toolshop.models.ProductSpecRequest;
import io.qameta.allure.Step;
import io.restassured.response.Response;
import io.restassured.specification.RequestSpecification;

import java.util.Map;

import static io.restassured.RestAssured.given;

/** Client for /products, /products/{id}/specs and /product-specs. */
public class ProductsClient {

    private static final String PRODUCTS = "/products";
    private static final String PRODUCT = "/products/{productId}";
    private static final String SPECS = PRODUCT + "/specs";
    private static final String SPEC = SPECS + "/{specId}";

    private final RequestSpecification spec;

    public ProductsClient(RequestSpecification spec) {
        this.spec = spec;
    }

    @Step("Get products with filters {filters}")
    public Response getAll(Map<String, ?> filters) {
        return given().spec(spec).queryParams(filters).when().get(PRODUCTS);
    }

    @Step("Get product {productId}")
    public Response getById(String productId) {
        return given().spec(spec).pathParam("productId", productId).when().get(PRODUCT);
    }

    @Step("Get products related to {productId}")
    public Response related(String productId) {
        return given().spec(spec).pathParam("productId", productId).when().get(PRODUCT + "/related");
    }

    @Step("Search products by \"{query}\"")
    public Response search(String query) {
        return given().spec(spec).queryParam("q", query).when().get(PRODUCTS + "/search");
    }

    @Step("Create product")
    public Response create(ProductRequest body) {
        return given().spec(spec).body(body).when().post(PRODUCTS);
    }

    @Step("Update product {productId}")
    public Response update(String productId, ProductRequest body) {
        return given().spec(spec).pathParam("productId", productId).body(body).when().put(PRODUCT);
    }

    @Step("Partially update product {productId}")
    public Response patch(String productId, ProductRequest body) {
        return given().spec(spec).pathParam("productId", productId).body(body).when().patch(PRODUCT);
    }

    @Step("Delete product {productId}")
    public Response delete(String productId) {
        return given().spec(spec).pathParam("productId", productId).when().delete(PRODUCT);
    }

    // ---- Product specs ----

    @Step("Get specs of product {productId}")
    public Response getSpecs(String productId) {
        return given().spec(spec).pathParam("productId", productId).when().get(SPECS);
    }

    @Step("Get spec {specId} of product {productId}")
    public Response getSpec(String productId, String specId) {
        return given().spec(spec).pathParams("productId", productId, "specId", specId).when().get(SPEC);
    }

    @Step("Add spec to product {productId}")
    public Response addSpec(String productId, ProductSpecRequest body) {
        return given().spec(spec).pathParam("productId", productId).body(body).when().post(SPECS);
    }

    @Step("Update spec {specId} of product {productId}")
    public Response updateSpec(String productId, String specId, ProductSpecRequest body) {
        return given().spec(spec).pathParams("productId", productId, "specId", specId).body(body).when().put(SPEC);
    }

    @Step("Delete spec {specId} of product {productId}")
    public Response deleteSpec(String productId, String specId) {
        return given().spec(spec).pathParams("productId", productId, "specId", specId).when().delete(SPEC);
    }

    @Step("Get all spec names")
    public Response specNames() {
        return given().spec(spec).when().get("/product-specs/names");
    }

    @Step("Get all images")
    public Response images() {
        return given().spec(spec).when().get("/images");
    }
}
