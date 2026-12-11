package io.github.generiabchenko.toolshop.tests.products;

import io.github.generiabchenko.toolshop.clients.ProductsClient;
import io.github.generiabchenko.toolshop.models.Image;
import io.github.generiabchenko.toolshop.specs.Specs;
import io.github.generiabchenko.toolshop.tests.BaseApiTest;
import io.qameta.allure.Feature;
import io.qameta.allure.Severity;
import io.qameta.allure.SeverityLevel;
import io.qameta.allure.Story;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

import static io.restassured.module.jsv.JsonSchemaValidator.matchesJsonSchemaInClasspath;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Image is read-only: GET /images. Checked for contract and consistency with products. */
@Feature("Image")
@Story("Images")
class ImagesTest extends BaseApiTest {

    private final ProductsClient products = new ProductsClient(Specs.anonymous());

    @Test
    @Severity(SeverityLevel.NORMAL)
    @DisplayName("GET /images returns a non-empty list that matches the contract")
    void imagesMatchContract() {
        products.images().then().spec(Specs.ok())
            .body(matchesJsonSchemaInClasspath("schemas/images.json"));
    }

    @Test
    @Severity(SeverityLevel.TRIVIAL)
    @DisplayName("Image ids are unique")
    void imageIdsAreUnique() {
        List<String> ids = products.images().then().spec(Specs.ok()).extract().path("id");

        assertEquals(ids.size(), Set.copyOf(ids).size());
    }

    @Test
    @Severity(SeverityLevel.MINOR)
    @DisplayName("Every product on the first page uses an image from GET /images")
    void productsUseKnownImages() {
        Set<String> imageIds = products.images().then().spec(Specs.ok())
            .extract().jsonPath().getList("", Image.class).stream()
            .map(Image::id).collect(Collectors.toSet());
        List<String> used = products.getAll(Map.of("page", 1)).then().spec(Specs.ok())
            .extract().path("data.product_image.id");

        assertTrue(imageIds.containsAll(used), "Unknown image ids: " + used);
    }
}
