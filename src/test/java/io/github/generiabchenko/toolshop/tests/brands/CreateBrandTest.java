package io.github.generiabchenko.toolshop.tests.brands;

import io.github.generiabchenko.toolshop.data.BrandData;
import io.github.generiabchenko.toolshop.data.Lengths;
import io.github.generiabchenko.toolshop.models.Brand;
import io.github.generiabchenko.toolshop.models.BrandRequest;
import io.github.generiabchenko.toolshop.specs.Specs;
import io.qameta.allure.Severity;
import io.qameta.allure.SeverityLevel;
import io.qameta.allure.Story;
import io.restassured.response.Response;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

import java.util.stream.IntStream;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Named.named;
import static io.restassured.module.jsv.JsonSchemaValidator.matchesJsonSchemaInClasspath;
import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.notNullValue;
import static org.assertj.core.api.SoftAssertions.assertSoftly;
import static org.junit.jupiter.api.Assertions.assertEquals;

@Story("Create brand")
class CreateBrandTest extends BaseBrandsTest {

    @Test
    @Severity(SeverityLevel.BLOCKER)
    @DisplayName("A created brand is returned with an id and can be fetched")
    void brandIsCreated() {
        BrandRequest request = BrandData.uniqueBrand();

        Brand created = brands.create(request)
            .then().spec(Specs.created())
                .body(matchesJsonSchemaInClasspath("schemas/brand.json"))
                .body("id", notNullValue())
                .extract().as(Brand.class);
        registerForCleanup(created.id());

        Brand fetched = brands.getById(created.id())
            .then().spec(Specs.ok())
            .extract().as(Brand.class);

        assertSoftly(softly -> {
            softly.assertThat(created.id()).as("id").isNotNull();
            softly.assertThat(fetched.name()).as("name").isEqualTo(request.name());
            softly.assertThat(fetched.slug()).as("slug").isEqualTo(request.slug());
        });
    }

    @Test
    @Severity(SeverityLevel.NORMAL)
    @DisplayName("A duplicate slug is rejected with 409")
    void duplicateSlugIsRejected() {
        Brand existing = createBrand();

        brands.create(new BrandRequest("Another name", existing.slug()))
            .then()
                .statusCode(409)
                .body("slug", hasItem("A brand already exists with this slug."));
    }

    // ---- Boundary values: name and slug accept 1..120 characters ----

    @ParameterizedTest(name = "name of {0} characters")
    @MethodSource("validLengths")
    @Severity(SeverityLevel.MINOR)
    @DisplayName("Name length inside the limits is accepted")
    void nameWithinLimitsIsAccepted(int length) {
        String name = BrandData.nameOfLength(length);

        Brand created = createBrand(new BrandRequest(name, BrandData.uniqueSlug()));

        assertEquals(name, created.name());
    }

    @ParameterizedTest(name = "slug of {0} characters")
    @MethodSource("validLengths")
    @Severity(SeverityLevel.MINOR)
    @DisplayName("Slug length inside the limits is accepted")
    void slugWithinLimitsIsAccepted(int length) {
        String slug = BrandData.slugOfLength(length);

        Response response = brands.create(new BrandRequest("Brand", slug));
        skipIfSlugTaken(response, length);

        Brand created = response.then().spec(Specs.created()).extract().as(Brand.class);
        registerForCleanup(created.id());
        assertEquals(slug, created.slug());
    }

    @ParameterizedTest(name = "{0} of {1} characters")
    @MethodSource("lengthsOutsideLimits")
    @Severity(SeverityLevel.MINOR)
    @DisplayName("Field length outside the limits is rejected with 422")
    void lengthOutsideLimitsIsRejected(String field, int length, String message) {
        boolean isName = field.equals("name");
        String value = length == 0 ? ""
            : isName ? BrandData.nameOfLength(length) : BrandData.slugOfLength(length);
        BrandRequest body = isName
            ? new BrandRequest(value, BrandData.uniqueSlug())
            : new BrandRequest("Brand", value);

        brands.create(body)
            .then()
                .statusCode(422)
                .body(field, hasItem(message));
    }

    // ---- Other validation rules ----

    /** The case name is attached to the body with Named, so it shows in the report without an extra parameter. */
    @ParameterizedTest(name = "{0}")
    @MethodSource("invalidBrands")
    @Severity(SeverityLevel.NORMAL)
    @DisplayName("An invalid brand is rejected with 422")
    void invalidBrandIsRejected(BrandRequest body, String field, String message) {
        brands.create(body)
            .then()
                .statusCode(422)
                .body(field, hasItem(message));
    }

    static IntStream validLengths() {
        return LIMITS.valid();
    }

    static Stream<Arguments> lengthsOutsideLimits() {
        return Stream.of(
            Arguments.of("name", 0, "The name field is required."),
            Arguments.of("name", LIMITS.max() + 1, Lengths.tooLong("name", LIMITS.max())),
            Arguments.of("slug", 0, "The slug field is required."),
            Arguments.of("slug", LIMITS.max() + 1, Lengths.tooLong("slug", LIMITS.max()))
        );
    }

    static Stream<Arguments> invalidBrands() {
        return Stream.of(
            Arguments.of(named("missing name", new BrandRequest(null, BrandData.uniqueSlug())),
                "name", "The name field is required."),
            Arguments.of(named("name of spaces only", new BrandRequest("   ", BrandData.uniqueSlug())),
                "name", "The name field is required."),
            Arguments.of(named("missing slug", BrandRequest.nameOnly("Brand")),
                "slug", "The slug field is required."),
            Arguments.of(named("slug with spaces and symbols", new BrandRequest("Brand", "Has Spaces!")),
                "slug", "The slug field must only contain letters, numbers, dashes, and underscores.")
        );
    }
}
