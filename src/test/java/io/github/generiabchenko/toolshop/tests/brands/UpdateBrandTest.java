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

import java.util.stream.Stream;

import static org.hamcrest.Matchers.equalTo;
import static org.hamcrest.Matchers.hasItem;
import static org.junit.jupiter.api.Assertions.assertEquals;

@Story("Update brand")
class UpdateBrandTest extends BaseBrandsTest {

    @Test
    @Severity(SeverityLevel.BLOCKER)
    @DisplayName("PUT replaces the name and slug")
    void brandIsUpdated() {
        Brand brand = createBrand();
        BrandRequest changes = BrandData.uniqueBrand();

        brands.update(brand.id(), changes)
            .then().spec(Specs.ok())
                .body("success", equalTo(true));

        Brand updated = fetch(brand.id());
        assertEquals(new Brand(brand.id(), changes.name(), changes.slug()), updated);
    }

    @Test
    @Severity(SeverityLevel.CRITICAL)
    @DisplayName("PATCH changes only the fields that were sent")
    void patchChangesOnlySentFields() {
        Brand brand = createBrand();
        String newName = brand.name() + " updated";

        brands.patch(brand.id(), BrandRequest.nameOnly(newName))
            .then().spec(Specs.ok())
                .body("success", equalTo(true));

        Brand patched = fetch(brand.id());
        assertEquals(new Brand(brand.id(), newName, brand.slug()), patched);
    }

    @Test
    @Severity(SeverityLevel.NORMAL)
    @DisplayName("PUT with a slug that belongs to another brand is rejected with 409")
    void updateToTakenSlugIsRejected() {
        Brand first = createBrand();
        Brand second = createBrand();

        brands.update(second.id(), new BrandRequest(second.name(), first.slug()))
            .then()
                .statusCode(409)
                // unlike POST, PUT returns a generic message instead of a field error
                .body("message", equalTo("Duplicate Entry"));
    }

    @Test
    @Severity(SeverityLevel.NORMAL)
    @DisplayName("PUT for an unknown id returns 404")
    void updateUnknownBrandReturns404() {
        brands.update("does-not-exist-" + BrandData.uniqueSlug(), BrandData.uniqueBrand())
            .then()
                .statusCode(404)
                .body("message", equalTo("Requested item not found"));
    }

    // ---- Boundary values: name and slug accept 1..120 characters on PUT and PATCH ----

    enum Method { PUT, PATCH }

    enum Field { NAME, SLUG }

    @ParameterizedTest(name = "{0} {1} of {2} characters")
    @MethodSource("validLengthCases")
    @Severity(SeverityLevel.MINOR)
    @DisplayName("Field length inside the limits is accepted on update")
    void lengthWithinLimitsIsAccepted(Method method, Field field, int length) {
        Brand brand = createBrand();
        String value = valueOfLength(field, length);

        Response response = send(method, brand.id(), changeOf(method, brand, field, value));
        if (field == Field.SLUG) {
            skipIfSlugTaken(response, length);
        }
        response.then().spec(Specs.ok())
            .body("success", equalTo(true));

        assertEquals(expectedAfterChange(brand, field, value), fetch(brand.id()));
    }

    @ParameterizedTest(name = "{0} {1} of {2} characters")
    @MethodSource("lengthOutsideLimitsCases")
    @Severity(SeverityLevel.MINOR)
    @DisplayName("Field length outside the limits is rejected on update and the brand is unchanged")
    void lengthOutsideLimitsIsRejected(Method method, Field field, int length, String message) {
        Brand brand = createBrand();
        String value = length == 0 ? "" : valueOfLength(field, length);
        String key = field.name().toLowerCase();

        send(method, brand.id(), changeOf(method, brand, field, value))
            .then()
                .statusCode(422)
                .body(key, hasItem(message));

        assertEquals(brand, fetch(brand.id()));
    }

    static Stream<Arguments> validLengthCases() {
        return Stream.of(Method.values()).flatMap(method ->
            Stream.of(Field.values()).flatMap(field ->
                LIMITS.valid().mapToObj(length -> Arguments.of(method, field, length))));
    }

    static Stream<Arguments> lengthOutsideLimitsCases() {
        return Stream.of(Method.values()).flatMap(method -> Stream.of(
            // on update an empty value is reported as "must be a string", not as "required"
            Arguments.of(method, Field.NAME, 0, "The name field must be a string."),
            Arguments.of(method, Field.NAME, LIMITS.max() + 1, Lengths.tooLong("name", LIMITS.max())),
            Arguments.of(method, Field.SLUG, 0, "The slug field must be a string."),
            Arguments.of(method, Field.SLUG, LIMITS.max() + 1, Lengths.tooLong("slug", LIMITS.max()))
        ));
    }

    private Response send(Method method, String brandId, BrandRequest body) {
        return switch (method) {
            case PUT -> brands.update(brandId, body);
            case PATCH -> brands.patch(brandId, body);
        };
    }

    /** PUT sends the full brand with one field changed, PATCH sends only the changed field. */
    private static BrandRequest changeOf(Method method, Brand brand, Field field, String value) {
        if (method == Method.PATCH) {
            return field == Field.NAME ? new BrandRequest(value, null) : new BrandRequest(null, value);
        }
        return field == Field.NAME
            ? new BrandRequest(value, brand.slug())
            : new BrandRequest(brand.name(), value);
    }

    private static Brand expectedAfterChange(Brand brand, Field field, String value) {
        return field == Field.NAME
            ? new Brand(brand.id(), value, brand.slug())
            : new Brand(brand.id(), brand.name(), value);
    }

    private static String valueOfLength(Field field, int length) {
        return field == Field.NAME ? BrandData.nameOfLength(length) : BrandData.slugOfLength(length);
    }

    private Brand fetch(String brandId) {
        return brands.getById(brandId)
            .then().spec(Specs.ok())
            .extract().as(Brand.class);
    }
}
