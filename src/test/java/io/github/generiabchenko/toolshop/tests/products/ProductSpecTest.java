package io.github.generiabchenko.toolshop.tests.products;

import io.github.generiabchenko.toolshop.clients.ProductsClient;
import io.github.generiabchenko.toolshop.data.Lengths;
import io.github.generiabchenko.toolshop.models.Product;
import io.github.generiabchenko.toolshop.models.ProductSpec;
import io.github.generiabchenko.toolshop.models.ProductSpecRequest;
import io.github.generiabchenko.toolshop.specs.Specs;
import io.github.generiabchenko.toolshop.support.ProtectedEndpoints;
import io.qameta.allure.Feature;
import io.qameta.allure.Severity;
import io.qameta.allure.SeverityLevel;
import io.qameta.allure.Story;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

import java.util.stream.Stream;

import static io.github.generiabchenko.toolshop.config.Role.ADMIN;
import static io.restassured.module.jsv.JsonSchemaValidator.matchesJsonSchemaInClasspath;
import static org.hamcrest.Matchers.equalTo;
import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.not;
import static org.hamcrest.Matchers.empty;
import static org.assertj.core.api.SoftAssertions.assertSoftly;
import static org.junit.jupiter.api.Assertions.assertEquals;

/** Product specs: level 1 CRUD and level 2 validation. Writing specs needs a token (admin here). */
@Feature("Product Spec")
@Story("Product spec CRUD and validation")
class ProductSpecTest extends BaseProductsTest {

    private static final Lengths NAME = Lengths.of(1, 100);
    private static final Lengths VALUE = Lengths.of(1, 255);
    private static final Lengths UNIT = Lengths.upTo(30);

    enum Field { SPEC_NAME, SPEC_VALUE, SPEC_UNIT }

    private ProductsClient admin;

    @BeforeEach
    void adminClient() {
        assumeCredentials(ADMIN);
        admin = new ProductsClient(Specs.admin());
    }

    private ProductSpec addSpec(String productId, ProductSpecRequest request) {
        return admin.addSpec(productId, request)
            .then().statusCode(201)
            .body(matchesJsonSchemaInClasspath("schemas/product-spec.json"))
            .extract().as(ProductSpec.class);
    }

    // ---- Level 1 ----

    @Test
    @Severity(SeverityLevel.BLOCKER)
    @DisplayName("A spec is added, read, updated and deleted")
    void specLifecycle() {
        Product product = createProduct();

        ProductSpec added = addSpec(product.id(), new ProductSpecRequest("Weight", "1.5", "kg"));
        assertSoftly(softly -> {
            softly.assertThat(added.productId()).as("product_id").isEqualTo(product.id());
            softly.assertThat(added.specName()).as("spec_name").isEqualTo("Weight");
            softly.assertThat(added.specValue()).as("spec_value").isEqualTo("1.5");
            softly.assertThat(added.specUnit()).as("spec_unit").isEqualTo("kg");
        });

        products.getSpecs(product.id()).then().spec(Specs.ok()).body("id", hasItem(added.id()));
        assertEquals(added, products.getSpec(product.id(), added.id())
            .then().spec(Specs.ok()).extract().as(ProductSpec.class));

        admin.updateSpec(product.id(), added.id(), new ProductSpecRequest(null, "2", null))
            .then().spec(Specs.ok()).body("success", equalTo(true));
        products.getSpec(product.id(), added.id()).then().spec(Specs.ok())
            .body("spec_value", equalTo("2"))
            .body("spec_name", equalTo("Weight"));

        admin.deleteSpec(product.id(), added.id()).then().statusCode(204);
        products.getSpec(product.id(), added.id()).then().statusCode(404);
    }

    @Test
    @Severity(SeverityLevel.NORMAL)
    @DisplayName("Spec names list is returned and matches the contract")
    void specNames() {
        products.specNames().then().spec(Specs.ok())
            .body(matchesJsonSchemaInClasspath("schemas/spec-names.json"))
            .body("$", not(empty()));
    }

    // ---- Level 2: boundary values ----

    @ParameterizedTest(name = "{0} of {1} characters")
    @MethodSource("validLengthCases")
    @Severity(SeverityLevel.MINOR)
    @DisplayName("Spec field length inside the limits is accepted")
    void lengthWithinLimitsIsAccepted(Field field, int length) {
        Product product = createProduct();
        String value = Lengths.text(length);

        ProductSpec spec = addSpec(product.id(), with(field, value));

        assertEquals(value, switch (field) {
            case SPEC_NAME -> spec.specName();
            case SPEC_VALUE -> spec.specValue();
            case SPEC_UNIT -> spec.specUnit();
        });
    }

    @ParameterizedTest(name = "{0} of {1} characters")
    @MethodSource("invalidLengthCases")
    @Severity(SeverityLevel.MINOR)
    @DisplayName("Spec field length outside the limits is rejected with 422")
    void lengthOutsideLimitsIsRejected(Field field, int length, String message) {
        Product product = createProduct();
        String value = length == 0 ? "" : Lengths.text(length);

        admin.addSpec(product.id(), with(field, value))
            .then()
                .statusCode(422)
                .body("errors." + field.name().toLowerCase(), hasItem(message));
    }

    static Stream<Arguments> validLengthCases() {
        return Stream.of(
            NAME.valid().mapToObj(n -> Arguments.of(Field.SPEC_NAME, n)),
            VALUE.valid().mapToObj(n -> Arguments.of(Field.SPEC_VALUE, n)),
            UNIT.valid().mapToObj(n -> Arguments.of(Field.SPEC_UNIT, n))
        ).flatMap(s -> s);
    }

    static Stream<Arguments> invalidLengthCases() {
        return Stream.of(
            Arguments.of(Field.SPEC_NAME, 0, "The spec name field is required."),
            Arguments.of(Field.SPEC_NAME, NAME.max() + 1, Lengths.tooLong("spec_name", NAME.max())),
            Arguments.of(Field.SPEC_VALUE, 0, "The spec value field is required."),
            Arguments.of(Field.SPEC_VALUE, VALUE.max() + 1, Lengths.tooLong("spec_value", VALUE.max())),
            Arguments.of(Field.SPEC_UNIT, UNIT.max() + 1, Lengths.tooLong("spec_unit", UNIT.max()))
        );
    }

    private static ProductSpecRequest with(Field field, String value) {
        return switch (field) {
            case SPEC_NAME -> new ProductSpecRequest(value, "1", "kg");
            case SPEC_VALUE -> new ProductSpecRequest("Weight", value, "kg");
            case SPEC_UNIT -> new ProductSpecRequest("Weight", "1", value);
        };
    }

    // ---- Level 2: other rules ----

    @Test
    @Severity(SeverityLevel.NORMAL)
    @DisplayName("POST without fields is rejected: spec_name and spec_value are required")
    void requiredFields() {
        Product product = createProduct();

        admin.addSpec(product.id(), new ProductSpecRequest(null, null, null))
            .then()
                .statusCode(422)
                .body("errors.spec_name", hasItem("The spec name field is required."))
                .body("errors.spec_value", hasItem("The spec value field is required."));
    }

    @Test
    @Severity(SeverityLevel.NORMAL)
    @DisplayName("Unknown spec id returns 404")
    void unknownSpecReturns404() {
        Product product = createProduct();

        products.getSpec(product.id(), ProtectedEndpoints.ANY_ID)
            .then().statusCode(404).body("message", equalTo("Requested item not found"));
    }
}
