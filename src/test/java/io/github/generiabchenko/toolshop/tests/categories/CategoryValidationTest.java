package io.github.generiabchenko.toolshop.tests.categories;

import io.github.generiabchenko.toolshop.clients.CategoriesClient;
import io.github.generiabchenko.toolshop.data.CategoryData;
import io.github.generiabchenko.toolshop.data.Lengths;
import io.github.generiabchenko.toolshop.models.Category;
import io.github.generiabchenko.toolshop.models.CategoryRequest;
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

import java.util.List;
import java.util.stream.Stream;

import static io.github.generiabchenko.toolshop.config.Role.ADMIN;
import static io.restassured.module.jsv.JsonSchemaValidator.matchesJsonSchemaInClasspath;
import static org.hamcrest.Matchers.equalTo;
import static org.hamcrest.Matchers.hasItem;
import static org.junit.jupiter.api.Assertions.assertEquals;

/** Level 2: response contract, field validation with boundary values, error responses. */
@Story("Category validation")
class CategoryValidationTest extends BaseCategoriesTest {

    /** name and slug accept 1..120 characters on POST, PUT and PATCH. */
    private static final Lengths LIMITS = Lengths.of(1, 120);

    enum Method { POST, PUT, PATCH }

    enum Field { NAME, SLUG }

    // ---- Contract ----

    @Test
    @Severity(SeverityLevel.NORMAL)
    @DisplayName("GET /categories matches the contract")
    void listMatchesContract() {
        categories.getAll().then().spec(Specs.ok())
            .body(matchesJsonSchemaInClasspath("schemas/categories.json"));
    }

    @Test
    @Severity(SeverityLevel.NORMAL)
    @DisplayName("GET /categories/tree/{id} matches the tree contract")
    void treeNodeMatchesContract() {
        Category parent = createCategory();
        createCategory(CategoryData.childOf(parent.id()));

        categories.getById(parent.id()).then().spec(Specs.ok())
            .body(matchesJsonSchemaInClasspath("schemas/category-tree.json"));
    }

    @Test
    @Severity(SeverityLevel.NORMAL)
    @DisplayName("POST /categories response matches the contract")
    void createResponseMatchesContract() {
        Response response = categories.create(CategoryData.unique());
        response.then().spec(Specs.created())
            .body(matchesJsonSchemaInClasspath("schemas/category.json"));
        registerForCleanup(response.path("id"));
    }

    // ---- Boundary values ----

    @ParameterizedTest(name = "{0} {1} of {2} characters")
    @MethodSource("validLengthCases")
    @Severity(SeverityLevel.MINOR)
    @DisplayName("Field length inside the limits is accepted")
    void lengthWithinLimitsIsAccepted(Method method, Field field, int length) {
        String value = field == Field.NAME ? Lengths.text(length) : Lengths.text(length, 's').toLowerCase();

        if (method == Method.POST) {
            CategoryRequest base = CategoryData.unique();
            Response response = categories.create(field == Field.NAME
                ? CategoryRequest.of(value, base.slug())
                : CategoryRequest.of(base.name(), value));
            if (field == Field.SLUG) {
                skipIfSlugTaken(response, length);
            }
            Category created = response.then().spec(Specs.created()).extract().as(Category.class);
            registerForCleanup(created.id());
            assertEquals(value, field == Field.NAME ? created.name() : created.slug());
            return;
        }

        Category category = createCategory();
        Response response = send(method, category, field, value);
        if (field == Field.SLUG) {
            skipIfSlugTaken(response, length);
        }
        response.then().spec(Specs.ok()).body("success", equalTo(true));
        Category updated = fetch(category.id());
        assertEquals(value, field == Field.NAME ? updated.name() : updated.slug());
    }

    @ParameterizedTest(name = "{0} {1} of {2} characters")
    @MethodSource("invalidLengthCases")
    @Severity(SeverityLevel.MINOR)
    @DisplayName("Field length outside the limits is rejected with 422")
    void lengthOutsideLimitsIsRejected(Method method, Field field, int length, String message) {
        String value = length == 0 ? "" : Lengths.text(length);
        String key = field.name().toLowerCase();

        if (method == Method.POST) {
            CategoryRequest base = CategoryData.unique();
            categories.create(field == Field.NAME
                    ? CategoryRequest.of(value, base.slug())
                    : CategoryRequest.of(base.name(), value))
                .then().statusCode(422).body(key, hasItem(message));
            return;
        }

        Category category = createCategory();
        send(method, category, field, value)
            .then().statusCode(422).body(key, hasItem(message));
        assertEquals(category.flat(), fetch(category.id()).flat());
    }

    static Stream<Arguments> validLengthCases() {
        return Stream.of(Method.values()).flatMap(method ->
            Stream.of(Field.values()).flatMap(field ->
                LIMITS.valid().mapToObj(length -> Arguments.of(method, field, length))));
    }

    static Stream<Arguments> invalidLengthCases() {
        return Stream.of(Method.values()).flatMap(method -> Stream.of(Field.values()).flatMap(field -> {
            String name = field.name().toLowerCase();
            // the API is inconsistent: POST and PATCH slug report an empty value as "required",
            // the other updates as "must be a string"
            boolean required = method == Method.POST || (method == Method.PATCH && field == Field.SLUG);
            String empty = required
                ? "The " + name + " field is required."
                : "The " + name + " field must be a string.";
            return Stream.of(
                Arguments.of(method, field, 0, empty),
                Arguments.of(method, field, LIMITS.max() + 1, Lengths.tooLong(name, LIMITS.max())));
        }));
    }

    private Response send(Method method, Category category, Field field, String value) {
        if (method == Method.PATCH) {
            return categories.patch(category.id(), field == Field.NAME
                ? new CategoryRequest(value, null, null)
                : new CategoryRequest(null, value, null));
        }
        return categories.update(category.id(), field == Field.NAME
            ? CategoryRequest.of(value, category.slug())
            : CategoryRequest.of(category.name(), value));
    }

    // ---- Other rules ----

    @Test
    @Severity(SeverityLevel.NORMAL)
    @DisplayName("POST without fields is rejected: name and slug are required")
    void requiredFields() {
        categories.create(new CategoryRequest(null, null, null))
            .then()
                .statusCode(422)
                .body("name", hasItem("The name field is required."))
                .body("slug", hasItem("The slug field is required."));
    }

    @Test
    @Severity(SeverityLevel.NORMAL)
    @DisplayName("A slug with spaces and symbols is rejected with 422")
    void slugFormat() {
        categories.create(CategoryRequest.of("Category", "Bad Slug!"))
            .then()
                .statusCode(422)
                .body("slug", hasItem("The slug field must only contain letters, numbers, dashes, and underscores."));
    }

    @Test
    @Severity(SeverityLevel.NORMAL)
    @DisplayName("A duplicate slug is rejected with 409 on POST and PUT")
    void duplicateSlug() {
        Category first = createCategory();
        Category second = createCategory();

        categories.create(CategoryRequest.of("Other", first.slug()))
            .then().statusCode(409)
                .body("slug", hasItem("A category already exists with this slug."));
        categories.update(second.id(), CategoryRequest.of(second.name(), first.slug()))
            .then().statusCode(409)
                .body("message", equalTo("Duplicate Entry"));
    }

    @Test
    @Severity(SeverityLevel.NORMAL)
    @DisplayName("Unknown id returns 404 on GET, PUT, PATCH and DELETE")
    void unknownIdReturns404() {
        String id = ProtectedEndpoints.ANY_ID;
        categories.getById(id).then().statusCode(404).body("message", equalTo("Requested item not found"));
        categories.update(id, CategoryData.unique()).then().statusCode(404);
        categories.patch(id, new CategoryRequest("x", null, null)).then().statusCode(404);
        assumeCredentials(ADMIN);
        new CategoriesClient(Specs.admin()).delete(id).then().statusCode(404);
    }

    @Test
    @Severity(SeverityLevel.CRITICAL)
    @DisplayName("A category with subcategories cannot be deleted: 409")
    void parentWithChildrenCannotBeDeleted() {
        assumeCredentials(ADMIN);
        Category parent = createCategory();
        createCategory(CategoryData.childOf(parent.id()));

        new CategoriesClient(Specs.admin()).delete(parent.id())
            .then()
                .statusCode(409)
                .body("message", equalTo("Seems like this category is used elsewhere."));
    }

    @Test
    @Tag("known-issue")
    @Severity(SeverityLevel.MINOR)
    @Description("Seed data breaks the API's own slug rule (letters, numbers, dashes, underscores): "
        + "the category \"Storage Solutions\" has the slug \"storage solutions\" with a space. "
        + "The test pins the current data; when fixed, no slug should break the rule.")
    @DisplayName("[KNOWN ISSUE] A seed category slug contains a space")
    void seedSlugBreaksSlugRule() {
        List<String> slugs = categories.getAll().then().spec(Specs.ok()).extract().path("slug");
        List<String> invalid = slugs.stream().filter(s -> !s.matches("[A-Za-z0-9_-]+")).toList();

        assertEquals(List.of("storage solutions"), invalid);
    }

    @Test
    @Tag("known-issue")
    @Severity(SeverityLevel.NORMAL)
    @Description("A parent_id that does not exist crashes the server (500 \"Something went wrong\"). "
        + "Expected: 422 with a field error. The test pins the current behaviour; when fixed, expect 422.")
    @DisplayName("[KNOWN ISSUE] Unknown parent_id returns 500 instead of 422")
    void unknownParentIdCausesServerError() {
        CategoryRequest base = CategoryData.unique();
        categories.create(new CategoryRequest(base.name(), base.slug(), ProtectedEndpoints.ANY_ID))
            .then()
                .statusCode(500)
                .body("message", equalTo("Something went wrong"));
    }
}
