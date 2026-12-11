package io.github.generiabchenko.toolshop.tests.products;

import io.github.generiabchenko.toolshop.clients.BrandsClient;
import io.github.generiabchenko.toolshop.clients.CategoriesClient;
import io.github.generiabchenko.toolshop.clients.ProductsClient;
import io.github.generiabchenko.toolshop.config.Config;
import io.github.generiabchenko.toolshop.data.BrandData;
import io.github.generiabchenko.toolshop.data.CategoryData;
import io.github.generiabchenko.toolshop.models.Brand;
import io.github.generiabchenko.toolshop.models.Category;
import io.github.generiabchenko.toolshop.models.Product;
import io.github.generiabchenko.toolshop.models.ProductRequest;
import io.github.generiabchenko.toolshop.specs.Specs;
import io.github.generiabchenko.toolshop.tests.BaseApiTest;
import io.qameta.allure.Feature;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.TestInstance;

import java.math.BigDecimal;
import java.util.UUID;

/**
 * Products need a brand, a category and an image. The class creates its own brand and category
 * once, so tests never change seed data; they are deleted after the last test.
 */
@Feature("Products")
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
abstract class BaseProductsTest extends BaseApiTest {

    protected final ProductsClient products = new ProductsClient(Specs.anonymous());

    protected Brand brand;
    protected Category category;
    protected String imageId;

    @BeforeAll
    void createCatalog() {
        brand = new BrandsClient(Specs.anonymous()).create(BrandData.uniqueBrand())
            .then().spec(Specs.created()).extract().as(Brand.class);
        category = new CategoriesClient(Specs.anonymous()).create(CategoryData.unique())
            .then().spec(Specs.created()).extract().as(Category.class);
        imageId = products.images().then().spec(Specs.ok()).extract().path("[0].id");
    }

    @AfterAll
    void deleteCatalog() {
        if (Config.hasAdminCredentials()) {
            new CategoriesClient(Specs.admin()).delete(category.id());
            new BrandsClient(Specs.admin()).delete(brand.id());
        }
    }

    /** A valid product in this class's brand and category, with a unique name. */
    protected ProductRequest validProduct() {
        String suffix = UUID.randomUUID().toString().substring(0, 8);
        return new ProductRequest("Test product " + suffix, "Created by API tests", new BigDecimal("19.99"),
            category.id(), brand.id(), imageId, false, false, "B");
    }

    protected Product createProduct() {
        return createProduct(validProduct());
    }

    protected Product createProduct(ProductRequest request) {
        Product product = products.create(request)
            .then().spec(Specs.created())
            .extract().as(Product.class);
        registerForCleanup(product.id());
        return product;
    }

    protected void registerForCleanup(String productId) {
        if (Config.hasAdminCredentials()) {
            onCleanup(() -> new ProductsClient(Specs.admin()).delete(productId));
        }
    }

    protected Product fetch(String productId) {
        return products.getById(productId)
            .then().spec(Specs.ok())
            .extract().as(Product.class);
    }
}
