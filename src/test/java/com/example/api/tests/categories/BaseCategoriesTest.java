package com.example.api.tests.categories;

import com.example.api.clients.CategoriesClient;
import com.example.api.config.Config;
import com.example.api.data.CategoryData;
import com.example.api.models.Category;
import com.example.api.models.CategoryRequest;
import com.example.api.specs.Specs;
import com.example.api.tests.BaseApiTest;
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
