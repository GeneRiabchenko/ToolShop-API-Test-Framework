package io.github.generiabchenko.toolshop.clients;

import io.github.generiabchenko.toolshop.models.BrandRequest;
import io.qameta.allure.Step;
import io.restassured.response.Response;
import io.restassured.specification.RequestSpecification;

import static io.restassured.RestAssured.given;

/**
 * "Page Object for the API": tests call methods and know nothing about URLs or HTTP methods.
 * Returns Response so the same method works for both positive and negative tests.
 */
public class BrandsClient {

    private static final String BRANDS = "/brands";
    private static final String BRAND = "/brands/{brandId}";
    private static final String BRAND_SEARCH = "/search";

    private final RequestSpecification spec;

    public BrandsClient(RequestSpecification spec) {
        this.spec = spec;
    }

    @Step("Get all brands")
    public Response getAll() {
        return given().spec(spec)
               .when().get(BRANDS);
    }

    @Step("Get brand {brandId}")
    public Response getById(String brandId) {
        return given().spec(spec).pathParam("brandId", brandId)
               .when().get(BRAND);
    }

    @Step("Search brands by \"{query}\"")
    public Response search(String query) {
        return given().spec(spec).queryParam("q", query)
               .when().get(BRANDS + BRAND_SEARCH);
    }

    @Step("Create brand")
    public Response create(BrandRequest body) {
        return given().spec(spec).body(body)
               .when().post(BRANDS);
    }

    @Step("Update brand {brandId}")
    public Response update(String brandId, BrandRequest body) {
        return given().spec(spec).pathParam("brandId", brandId).body(body)
               .when().put(BRAND);
    }

    @Step("Partially update brand {brandId}")
    public Response patch(String brandId, BrandRequest body) {
        return given().spec(spec).pathParam("brandId", brandId).body(body)
               .when().patch(BRAND);
    }

    @Step("Delete brand {brandId}")
    public Response delete(String brandId) {
        return given().spec(spec).pathParam("brandId", brandId)
               .when().delete(BRAND);
    }

    @Step("Send DELETE to the brands collection")
    public Response deleteAll() {
        return given().spec(spec)
               .when().delete(BRANDS);
    }
}
