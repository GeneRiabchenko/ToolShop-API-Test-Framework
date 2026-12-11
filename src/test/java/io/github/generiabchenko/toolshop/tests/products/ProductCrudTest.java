package io.github.generiabchenko.toolshop.tests.products;

import io.github.generiabchenko.toolshop.clients.ProductsClient;
import io.github.generiabchenko.toolshop.models.Product;
import io.github.generiabchenko.toolshop.models.ProductRequest;
import io.github.generiabchenko.toolshop.specs.Specs;
import io.qameta.allure.Severity;
import io.qameta.allure.SeverityLevel;
import io.qameta.allure.Story;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.Map;

import static io.github.generiabchenko.toolshop.config.Role.ADMIN;
import static org.hamcrest.Matchers.equalTo;
import static org.hamcrest.Matchers.everyItem;
import static org.hamcrest.Matchers.hasItem;
import static org.assertj.core.api.SoftAssertions.assertSoftly;
import static org.junit.jupiter.api.Assertions.assertEquals;

/** Level 1: create, read, update and delete a product. */
@Story("Product CRUD")
class ProductCrudTest extends BaseProductsTest {

    @Test
    @Severity(SeverityLevel.BLOCKER)
    @DisplayName("A product is created and can be fetched with its brand, category and image")
    void productIsCreated() {
        ProductRequest request = validProduct();

        Product created = createProduct(request);
        Product fetched = fetch(created.id());

        assertSoftly(softly -> {
            softly.assertThat(fetched.name()).as("name").isEqualTo(request.name());
            softly.assertThat(fetched.description()).as("description").isEqualTo(request.description());
            softly.assertThat(fetched.price()).as("price").isEqualByComparingTo(request.price());
            softly.assertThat(fetched.co2Rating()).as("co2_rating").isEqualTo(request.co2Rating());
            softly.assertThat(fetched.brand().id()).as("brand").isEqualTo(brand.id());
            softly.assertThat(fetched.category().id()).as("category").isEqualTo(category.id());
            softly.assertThat(fetched.productImage().id()).as("product_image").isEqualTo(imageId);
        });
    }

    @Test
    @Severity(SeverityLevel.CRITICAL)
    @DisplayName("A created product is found by brand filter, category filter and search")
    void createdProductIsFound() {
        Product product = createProduct();
        String suffix = product.name().substring(product.name().lastIndexOf(' ') + 1);

        products.getAll(Map.of("by_brand", brand.id())).then().spec(Specs.ok())
            .body("data.id", hasItem(product.id()))
            .body("data.brand.id", everyItem(equalTo(brand.id())));
        products.getAll(Map.of("by_category", category.id())).then().spec(Specs.ok())
            .body("data.id", hasItem(product.id()));
        products.search(suffix).then().spec(Specs.ok())
            .body("data.id", hasItem(product.id()));
    }

    @Test
    @Severity(SeverityLevel.BLOCKER)
    @DisplayName("PUT updates the product")
    void productIsUpdated() {
        Product product = createProduct();
        ProductRequest changes = validProduct().withPrice(new BigDecimal("42.50")).withCo2Rating("E");

        products.update(product.id(), changes)
            .then().spec(Specs.ok()).body("success", equalTo(true));

        Product updated = fetch(product.id());
        assertEquals(changes.name(), updated.name());
        assertEquals(0, changes.price().compareTo(updated.price()));
        assertEquals("E", updated.co2Rating());
    }

    @Test
    @Severity(SeverityLevel.CRITICAL)
    @DisplayName("PATCH changes only the price")
    void productIsPatched() {
        Product product = createProduct();

        products.patch(product.id(), ProductRequest.only().withPrice(new BigDecimal("5.55")))
            .then().spec(Specs.ok()).body("success", equalTo(true));

        Product patched = fetch(product.id());
        assertEquals(0, new BigDecimal("5.55").compareTo(patched.price()));
        assertEquals(product.name(), patched.name());
    }

    @Test
    @Severity(SeverityLevel.BLOCKER)
    @DisplayName("Admin deletes a product, after which it is no longer found")
    void productIsDeleted() {
        assumeCredentials(ADMIN);
        Product product = products.create(validProduct())
            .then().spec(Specs.created()).extract().as(Product.class);

        new ProductsClient(Specs.admin()).delete(product.id())
            .then().statusCode(204);

        products.getById(product.id()).then().statusCode(404);
    }

    @Test
    @Severity(SeverityLevel.NORMAL)
    @DisplayName("Related products of a product are returned")
    void relatedProducts() {
        Product product = createProduct();
        Product sibling = createProduct();

        products.related(product.id()).then().spec(Specs.ok())
            .body("id", hasItem(sibling.id()));
    }
}
