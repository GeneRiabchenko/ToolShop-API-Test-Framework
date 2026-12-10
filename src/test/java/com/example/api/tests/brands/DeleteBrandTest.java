package com.example.api.tests.brands;

import com.example.api.clients.BrandsClient;
import com.example.api.config.Config;
import com.example.api.data.BrandData;
import com.example.api.models.Brand;
import com.example.api.specs.Specs;
import io.qameta.allure.Severity;
import io.qameta.allure.SeverityLevel;
import io.qameta.allure.Story;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.hamcrest.Matchers.equalTo;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

@Story("Delete brand")
class DeleteBrandTest extends BaseBrandsTest {

    @Test
    @Severity(SeverityLevel.CRITICAL)
    @DisplayName("DELETE without a token is rejected with 401")
    void deleteWithoutTokenIsRejected() {
        brands.delete("any-id")
            .then()
                .statusCode(401)
                .body("message", equalTo("Unauthorized"));
    }

    @Test
    @Severity(SeverityLevel.BLOCKER)
    @DisplayName("Admin can delete a brand, after which it is no longer found")
    void adminCanDeleteBrand() {
        assumeAdminCredentials();
        BrandsClient admin = new BrandsClient(Specs.admin());
        Brand brand = brands.create(BrandData.uniqueBrand())
            .then().spec(Specs.created())
            .extract().as(Brand.class);

        admin.delete(brand.id())
            .then()
                .statusCode(204);

        brands.getById(brand.id())
            .then()
                .statusCode(404);
    }

    @Test
    @Severity(SeverityLevel.NORMAL)
    @DisplayName("Admin DELETE for an unknown id returns 404")
    void deleteUnknownBrandReturns404() {
        assumeAdminCredentials();

        new BrandsClient(Specs.admin())
            .delete("does-not-exist-" + BrandData.uniqueSlug())
            .then()
                .statusCode(404);
    }

    private static void assumeAdminCredentials() {
        assumeTrue(Config.hasAdminCredentials(),
            "ADMIN_EMAIL and ADMIN_PASSWORD are not set, skipping admin test");
    }
}
