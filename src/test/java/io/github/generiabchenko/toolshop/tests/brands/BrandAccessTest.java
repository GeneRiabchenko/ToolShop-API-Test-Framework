package io.github.generiabchenko.toolshop.tests.brands;

import io.github.generiabchenko.toolshop.clients.BrandsClient;
import io.github.generiabchenko.toolshop.config.Config;
import io.github.generiabchenko.toolshop.config.Role;
import io.github.generiabchenko.toolshop.data.BrandData;
import io.github.generiabchenko.toolshop.models.Brand;
import io.github.generiabchenko.toolshop.models.BrandRequest;
import io.github.generiabchenko.toolshop.specs.Specs;
import io.qameta.allure.Description;
import io.qameta.allure.Severity;
import io.qameta.allure.SeverityLevel;
import io.qameta.allure.Story;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import static org.hamcrest.Matchers.equalTo;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

/** Who may do what with brands. */
@Story("Brand access control")
class BrandAccessTest extends BaseBrandsTest {

    @Test
    @Severity(SeverityLevel.CRITICAL)
    @DisplayName("A customer cannot delete a brand: 403 and the brand still exists")
    void customerCannotDeleteBrand() {
        assumeTrue(Config.hasCredentials(Role.CUSTOMER),
            "CUSTOMER_EMAIL and CUSTOMER_PASSWORD are not set, skipping customer test");
        Brand brand = createBrand();

        new BrandsClient(Specs.customer()).delete(brand.id())
            .then()
                .statusCode(403);

        brands.getById(brand.id())
            .then().spec(Specs.ok())
                .body("id", equalTo(brand.id()));
    }

    /**
     * Security findings: these endpoints should require an admin token (expected 401),
     * but the API accepts anonymous requests. The tests pin the current behaviour so the
     * finding stays visible in the report. When the API is fixed they fail: change the
     * expectation to 401 and remove the "security-finding" tag.
     */
    @Nested
    @Tag("security-finding")
    @DisplayName("[SECURITY FINDING] Brands can be changed without a token")
    class AnonymousWriteAccess {

        private static final String EXPECTED = " Expected: 401 Unauthorized, because only admins should manage brands.";

        @Test
        @Severity(SeverityLevel.CRITICAL)
        @Description("POST /brands has no authorization: anyone can create brands." + EXPECTED)
        @DisplayName("Anonymous user can create a brand")
        void anonymousCanCreateBrand() {
            createBrand();   // 201 without a token; fails with a clear message once the API returns 401
        }

        @Test
        @Severity(SeverityLevel.CRITICAL)
        @Description("PUT /brands/{id} has no authorization: anyone can rename any brand." + EXPECTED)
        @DisplayName("Anonymous user can replace any brand (PUT)")
        void anonymousCanUpdateBrand() {
            Brand brand = createBrand();
            BrandRequest changes = BrandData.uniqueBrand();

            brands.update(brand.id(), changes)
                .then().spec(Specs.ok());

            assertEquals(changes.name(), fetch(brand.id()).name());
        }

        @Test
        @Severity(SeverityLevel.CRITICAL)
        @Description("PATCH /brands/{id} has no authorization: anyone can change any brand." + EXPECTED)
        @DisplayName("Anonymous user can change any brand (PATCH)")
        void anonymousCanPatchBrand() {
            Brand brand = createBrand();
            String newName = brand.name() + " hacked";

            brands.patch(brand.id(), BrandRequest.nameOnly(newName))
                .then().spec(Specs.ok());

            assertEquals(newName, fetch(brand.id()).name());
        }
    }

    private Brand fetch(String brandId) {
        return brands.getById(brandId)
            .then().spec(Specs.ok())
            .extract().as(Brand.class);
    }
}
