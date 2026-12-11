package io.github.generiabchenko.toolshop.tests.products;

import io.github.generiabchenko.toolshop.clients.ProductsClient;
import io.github.generiabchenko.toolshop.data.Lengths;
import io.github.generiabchenko.toolshop.models.Product;
import io.github.generiabchenko.toolshop.models.ProductRequest;
import io.github.generiabchenko.toolshop.specs.Specs;
import io.github.generiabchenko.toolshop.support.ProtectedEndpoints;
import io.qameta.allure.Description;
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
import org.junit.jupiter.params.provider.ValueSource;

import java.math.BigDecimal;
import java.util.Map;
import java.util.stream.Stream;

import static io.github.generiabchenko.toolshop.config.Role.ADMIN;
import static io.restassured.module.jsv.JsonSchemaValidator.matchesJsonSchemaInClasspath;
import static org.hamcrest.Matchers.equalTo;
import static org.hamcrest.Matchers.hasItem;
import static org.junit.jupiter.api.Assertions.assertEquals;

/** Level 2: response contract, field validation with boundary values, error responses. */
@Story("Product validation")
class ProductValidationTest extends BaseProductsTest {

    private static final Lengths NAME = Lengths.of(1, 120);
    private static final Lengths DESCRIPTION = Lengths.upTo(1250);
    private static final BigDecimal MAX_PRICE = new BigDecimal("99999999.99");

    enum Method { POST, PUT, PATCH }

    enum Field { NAME, DESCRIPTION }

    // ---- Contract ----

    @Test
    @Severity(SeverityLevel.NORMAL)
    @DisplayName("GET /products/{id} matches the contract")
    void productMatchesContract() {
        Product product = createProduct();
        products.getById(product.id()).then().spec(Specs.ok())
            .body(matchesJsonSchemaInClasspath("schemas/product.json"));
    }

    @Test
    @Severity(SeverityLevel.NORMAL)
    @DisplayName("GET /products returns a page that matches the contract")
    void pageMatchesContract() {
        products.getAll(Map.of("page", 1)).then().spec(Specs.ok())
            .body(matchesJsonSchemaInClasspath("schemas/products-page.json"))
            .body("current_page", equalTo(1));
    }

    @Test
    @Severity(SeverityLevel.NORMAL)
    @DisplayName("GET /images matches the contract")
    void imagesMatchContract() {
        products.images().then().spec(Specs.ok())
            .body(matchesJsonSchemaInClasspath("schemas/images.json"));
    }

    // ---- Boundary values: text fields ----

    @ParameterizedTest(name = "{0} {1} of {2} characters")
    @MethodSource("validLengthCases")
    @Severity(SeverityLevel.MINOR)
    @DisplayName("Field length inside the limits is accepted")
    void lengthWithinLimitsIsAccepted(Method method, Field field, int length) {
        String value = Lengths.text(length);
        Product product = method == Method.POST
            ? createProduct(with(validProduct(), field, value))
            : changeAndFetch(method, field, value);

        assertEquals(value, field == Field.NAME ? product.name() : product.description());
    }

    @ParameterizedTest(name = "{0} {1} of {2} characters")
    @MethodSource("invalidLengthCases")
    @Severity(SeverityLevel.MINOR)
    @DisplayName("Field length outside the limits is rejected with 422")
    void lengthOutsideLimitsIsRejected(Method method, Field field, int length, String message) {
        String value = length == 0 ? "" : Lengths.text(length);
        String key = field.name().toLowerCase();

        if (method == Method.POST) {
            products.create(with(validProduct(), field, value))
                .then().statusCode(422).body(key, hasItem(message));
            return;
        }
        Product product = createProduct();
        send(method, product.id(), field, value)
            .then().statusCode(422).body(key, hasItem(message));
        assertEquals(product.name(), fetch(product.id()).name());
    }

    static Stream<Arguments> validLengthCases() {
        return Stream.of(Method.values()).flatMap(method -> Stream.concat(
            NAME.valid().mapToObj(n -> Arguments.of(method, Field.NAME, n)),
            DESCRIPTION.valid().mapToObj(n -> Arguments.of(method, Field.DESCRIPTION, n))));
    }

    static Stream<Arguments> invalidLengthCases() {
        return Stream.of(Method.values()).flatMap(method -> Stream.of(
            Arguments.of(method, Field.NAME, 0, method == Method.POST
                ? "The name field is required." : "The name field must be a string."),
            Arguments.of(method, Field.NAME, NAME.max() + 1, Lengths.tooLong("name", NAME.max())),
            Arguments.of(method, Field.DESCRIPTION, DESCRIPTION.max() + 1,
                Lengths.tooLong("description", DESCRIPTION.max()))));
    }

    private Product changeAndFetch(Method method, Field field, String value) {
        Product product = createProduct();
        send(method, product.id(), field, value).then().spec(Specs.ok()).body("success", equalTo(true));
        return fetch(product.id());
    }

    /** PUT sends the full product, PATCH only the changed field. */
    private Response send(Method method, String productId, Field field, String value) {
        return method == Method.PUT
            ? products.update(productId, with(validProduct(), field, value))
            : products.patch(productId, with(ProductRequest.only(), field, value));
    }

    private static ProductRequest with(ProductRequest request, Field field, String value) {
        return field == Field.NAME ? request.withName(value) : request.withDescription(value);
    }

    // ---- Boundary values: price ----

    @ParameterizedTest(name = "price {0}")
    @ValueSource(strings = {"0.01", "1", "99999999.98", "99999999.99"})
    @Severity(SeverityLevel.NORMAL)
    @DisplayName("Price inside the supported range is stored as sent")
    void priceWithinRangeIsAccepted(String price) {
        Product product = createProduct(validProduct().withPrice(new BigDecimal(price)));

        assertEquals(0, new BigDecimal(price).compareTo(fetch(product.id()).price()));
    }

    @Test
    @Tag("known-issue")
    @Severity(SeverityLevel.CRITICAL)
    @Description("The API accepts a negative price. Expected: 422. The test pins the current behaviour.")
    @DisplayName("[KNOWN ISSUE] A negative price is accepted")
    void negativePriceIsAccepted() {
        Product product = createProduct(validProduct().withPrice(new BigDecimal("-0.01")));

        assertEquals(0, new BigDecimal("-0.01").compareTo(product.price()));
    }

    @Test
    @Tag("known-issue")
    @Description("A price above " + "99999999.99" + " crashes the server (500). Expected: 422 with a field error.")
    @Severity(SeverityLevel.NORMAL)
    @DisplayName("[KNOWN ISSUE] A price above the maximum returns 500 instead of 422")
    void priceAboveMaximumCausesServerError() {
        products.create(validProduct().withPrice(MAX_PRICE.add(new BigDecimal("0.01"))))
            .then().statusCode(500).body("message", equalTo("Something went wrong"));
    }

    // ---- Other rules ----

    @Test
    @Severity(SeverityLevel.NORMAL)
    @DisplayName("POST without fields lists every required field")
    void requiredFields() {
        products.create(ProductRequest.only())
            .then()
                .statusCode(422)
                .body("name", hasItem("The name field is required."))
                .body("price", hasItem("The price field is required."))
                .body("category_id", hasItem("The category id field is required."))
                .body("brand_id", hasItem("The brand id field is required."))
                .body("product_image_id", hasItem("The product image id field is required."))
                .body("is_location_offer", hasItem("The is location offer field is required."))
                .body("is_rental", hasItem("The is rental field is required."));
    }

    @Test
    @Severity(SeverityLevel.NORMAL)
    @DisplayName("Unknown id returns 404 on GET, PUT, PATCH and DELETE")
    void unknownIdReturns404() {
        String id = ProtectedEndpoints.ANY_ID;
        products.getById(id).then().statusCode(404).body("message", equalTo("Requested item not found"));
        products.update(id, validProduct()).then().statusCode(404);
        products.patch(id, ProductRequest.only().withName("x")).then().statusCode(404);
        assumeCredentials(ADMIN);
        new ProductsClient(Specs.admin()).delete(id).then().statusCode(404);
    }

    @Test
    @Tag("known-issue")
    @Description("A brand_id that does not exist crashes the server (500). Expected: 422 with a field error.")
    @Severity(SeverityLevel.NORMAL)
    @DisplayName("[KNOWN ISSUE] Unknown brand_id returns 500 instead of 422")
    void unknownBrandCausesServerError() {
        products.create(validProduct().withBrandId(ProtectedEndpoints.ANY_ID))
            .then().statusCode(500).body("message", equalTo("Something went wrong"));
    }

    @Test
    @Tag("known-issue")
    @Severity(SeverityLevel.MINOR)
    @Description("co2_rating accepts any value although the scale is A..E. Expected: 422.")
    @DisplayName("[KNOWN ISSUE] co2_rating outside A..E is accepted")
    void unknownCo2RatingIsAccepted() {
        Product product = createProduct(validProduct().withCo2Rating("Z"));

        assertEquals("Z", product.co2Rating());
    }
}
