package io.github.generiabchenko.toolshop.tests.products;

import io.github.generiabchenko.toolshop.clients.ProductsClient;
import io.github.generiabchenko.toolshop.models.Product;
import io.github.generiabchenko.toolshop.models.ProductRequest;
import io.github.generiabchenko.toolshop.models.ProductSpec;
import io.github.generiabchenko.toolshop.models.ProductSpecRequest;
import io.github.generiabchenko.toolshop.specs.Specs;
import io.qameta.allure.Description;
import io.qameta.allure.Severity;
import io.qameta.allure.SeverityLevel;
import io.qameta.allure.Story;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import static io.github.generiabchenko.toolshop.config.Role.ADMIN;
import static io.github.generiabchenko.toolshop.config.Role.CUSTOMER;
import static org.hamcrest.Matchers.equalTo;
import static org.junit.jupiter.api.Assertions.assertEquals;

/** Level 2: who may do what with products and their specs. */
@Story("Product access control")
class ProductAccessTest extends BaseProductsTest {

    @Test
    @Severity(SeverityLevel.CRITICAL)
    @DisplayName("A customer cannot delete a product: 403 and the product still exists")
    void customerCannotDeleteProduct() {
        assumeCredentials(CUSTOMER);
        Product product = createProduct();

        new ProductsClient(Specs.customer()).delete(product.id())
            .then().statusCode(403).body("message", equalTo("Forbidden"));

        fetch(product.id());
    }

    @Test
    @Tag("security-finding")
    @Severity(SeverityLevel.CRITICAL)
    @Description("POST, PUT and PATCH /products have no authorization: anyone can create products or "
        + "change any price. Expected: 401. The test pins the current behaviour.")
    @DisplayName("[SECURITY FINDING] Anonymous user can create products and change prices")
    void anonymousCanWriteProducts() {
        Product product = createProduct();   // POST without a token

        products.patch(product.id(), ProductRequest.only().withPrice(BigDecimal.ONE))
            .then().statusCode(200);

        assertEquals(0, BigDecimal.ONE.compareTo(fetch(product.id()).price()));
    }

    @Test
    @Tag("security-finding")
    @Severity(SeverityLevel.CRITICAL)
    @Description("Product spec endpoints check only that a user is logged in, not that it is an admin: "
        + "a customer can add, change and delete specs of any product. Expected: 403.")
    @DisplayName("[SECURITY FINDING] A customer can add, change and delete product specs")
    void customerCanManageSpecs() {
        assumeCredentials(CUSTOMER);
        assumeCredentials(ADMIN);
        Product product = createProduct();
        ProductsClient customer = new ProductsClient(Specs.customer());

        ProductSpec spec = customer.addSpec(product.id(), new ProductSpecRequest("Weight", "1", "kg"))
            .then().statusCode(201).extract().as(ProductSpec.class);
        customer.updateSpec(product.id(), spec.id(), new ProductSpecRequest(null, "2", null))
            .then().statusCode(200);
        customer.deleteSpec(product.id(), spec.id())
            .then().statusCode(204);
    }
}
