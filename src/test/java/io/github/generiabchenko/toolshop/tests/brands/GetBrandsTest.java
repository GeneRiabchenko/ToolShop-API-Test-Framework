package io.github.generiabchenko.toolshop.tests.brands;

import io.github.generiabchenko.toolshop.data.BrandData;
import io.github.generiabchenko.toolshop.models.Brand;
import io.github.generiabchenko.toolshop.specs.Specs;
import io.qameta.allure.Severity;
import io.qameta.allure.SeverityLevel;
import io.qameta.allure.Story;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.UUID;

import static io.restassured.module.jsv.JsonSchemaValidator.matchesJsonSchemaInClasspath;
import static org.hamcrest.Matchers.equalTo;
import static org.hamcrest.Matchers.everyItem;
import static org.hamcrest.Matchers.containsStringIgnoringCase;
import static org.hamcrest.Matchers.empty;
import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.not;
import static org.junit.jupiter.api.Assertions.assertEquals;

@Story("Read brands")
class GetBrandsTest extends BaseBrandsTest {

    @Test
    @Severity(SeverityLevel.CRITICAL)
    @DisplayName("GET /brands returns a non-empty list that matches the contract")
    void allBrandsMatchContract() {
        brands.getAll()
            .then().spec(Specs.ok())
                .body(matchesJsonSchemaInClasspath("schemas/brands.json"))
                .body("$", not(empty()));
    }

    @Test
    @Severity(SeverityLevel.CRITICAL)
    @DisplayName("A created brand appears in GET /brands")
    void createdBrandIsListed() {
        Brand brand = createBrand();

        brands.getAll()
            .then().spec(Specs.ok())
                .body("id", hasItem(brand.id()));
    }

    @Test
    @Severity(SeverityLevel.CRITICAL)
    @DisplayName("GET /brands/{id} returns the requested brand")
    void brandCanBeFetchedById() {
        Brand created = createBrand();

        Brand fetched = brands.getById(created.id())
            .then().spec(Specs.ok())
                .body(matchesJsonSchemaInClasspath("schemas/brand.json"))
                .extract().as(Brand.class);

        assertEquals(created, fetched);
    }

    @Test
    @Severity(SeverityLevel.NORMAL)
    @DisplayName("GET /brands/{id} for an unknown id returns 404")
    void unknownBrandReturns404() {
        brands.getById("does-not-exist-" + BrandData.uniqueSlug())
            .then()
                .statusCode(404)
                .body("message", equalTo("Requested item not found"));
    }

    @Test
    @Severity(SeverityLevel.NORMAL)
    @DisplayName("Search finds a brand by part of its name")
    void searchFindsBrandByName() {
        Brand brand = createBrand();
        String query = brand.name().substring(brand.name().lastIndexOf(' ') + 1); // the unique suffix

        brands.search(query)
            .then().spec(Specs.ok())
                .body("$", hasSize(1))
                .body("[0].id", equalTo(brand.id()))
                .body("name", everyItem(containsStringIgnoringCase(query)));
    }

    @Test
    @Severity(SeverityLevel.MINOR)
    @DisplayName("Search with no matches returns an empty list")
    void searchWithoutMatchesReturnsEmptyList() {
        // a single random token: search splits the query into words, so "brand-..." would match "Brand"
        brands.search(UUID.randomUUID().toString().replace("-", ""))
            .then().spec(Specs.ok())
                .body("$", empty());
    }

    @Test
    @Severity(SeverityLevel.TRIVIAL)
    @DisplayName("DELETE on the brands collection returns 405")
    void deleteOnCollectionIsNotAllowed() {
        brands.deleteAll()
            .then()
                .statusCode(405)
                .body("message", equalTo("Method is not allowed for the requested route"));
    }
}
