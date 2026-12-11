package io.github.generiabchenko.toolshop.tests.categories;

import io.github.generiabchenko.toolshop.clients.CategoriesClient;
import io.github.generiabchenko.toolshop.config.Config;
import io.github.generiabchenko.toolshop.data.CategoryData;
import io.github.generiabchenko.toolshop.models.Category;
import io.github.generiabchenko.toolshop.models.CategoryRequest;
import io.github.generiabchenko.toolshop.specs.Specs;
import io.github.generiabchenko.toolshop.tests.BaseApiTest;
import io.qameta.allure.Feature;
import io.restassured.response.Response;

import static org.junit.jupiter.api.Assumptions.abort;

@Feature("Categories")
abstract class BaseCategoriesTest extends BaseApiTest {

    protected final CategoriesClient categories = new CategoriesClient(Specs.anonymous());

    protected Category createCategory() {
        return createCategory(CategoryData.unique());
    }

    protected Category createCategory(CategoryRequest request) {
        Category category = categories.create(request)
            .then().spec(Specs.created())
            .extract().as(Category.class);
        registerForCleanup(category.id());
        return category;
    }

    /** Deleting needs an admin token; children are deleted before parents (cleanup runs in reverse). */
    protected void registerForCleanup(String categoryId) {
        if (Config.hasAdminCredentials()) {
            onCleanup(() -> new CategoriesClient(Specs.admin()).delete(categoryId));
        }
    }

    protected Category fetch(String categoryId) {
        return categories.getById(categoryId)
            .then().spec(Specs.ok())
            .extract().as(Category.class);
    }

    /** A short slug can already be taken on the shared server: 409 means the length was accepted. */
    protected static void skipIfSlugTaken(Response response, int slugLength) {
        if (slugLength <= 8 && response.statusCode() == 409) {
            abort("Slug of length " + slugLength + " is already taken on the server");
        }
    }
}
