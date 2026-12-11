package io.github.generiabchenko.toolshop.tests.brands;

import io.github.generiabchenko.toolshop.clients.BrandsClient;
import io.github.generiabchenko.toolshop.config.Config;
import io.github.generiabchenko.toolshop.data.BrandData;
import io.github.generiabchenko.toolshop.data.Lengths;
import io.github.generiabchenko.toolshop.models.Brand;
import io.github.generiabchenko.toolshop.models.BrandRequest;
import io.github.generiabchenko.toolshop.specs.Specs;
import io.github.generiabchenko.toolshop.tests.BaseApiTest;
import io.qameta.allure.Feature;
import io.restassured.response.Response;

import static org.junit.jupiter.api.Assumptions.abort;

/** Common setup for Brand tests: a public client and a helper that creates test data. */
@Feature("Brands")
abstract class BaseBrandsTest extends BaseApiTest {

    /** name and slug accept 1..120 characters on POST, PUT and PATCH. */
    protected static final Lengths LIMITS = Lengths.of(1, 120);

    protected final BrandsClient brands = new BrandsClient(Specs.anonymous());

    /** Creates a unique brand and registers it for cleanup. */
    protected Brand createBrand() {
        return createBrand(BrandData.uniqueBrand());
    }

    protected Brand createBrand(BrandRequest request) {
        Brand brand = brands.create(request)
            .then().spec(Specs.created())
            .extract().as(Brand.class);
        registerForCleanup(brand.id());
        return brand;
    }

    /**
     * 409 means a short slug passed length validation (422 comes first) but is already taken
     * on the shared server, so the rest of the test is skipped instead of failing.
     */
    protected static void skipIfSlugTaken(Response response, int slugLength) {
        if (Lengths.mayCollide(slugLength) && response.statusCode() == 409) {
            abort("Slug of length " + slugLength + " is already taken on the server");
        }
    }

    /** Deleting needs an admin token, so without credentials the test data stays on the server. */
    protected void registerForCleanup(String brandId) {
        if (Config.hasAdminCredentials()) {
            onCleanup(() -> new BrandsClient(Specs.admin()).delete(brandId));
        }
    }
}
