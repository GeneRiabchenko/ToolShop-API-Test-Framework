package io.github.generiabchenko.toolshop.tests.categories;

import io.github.generiabchenko.toolshop.clients.CategoriesClient;
import io.github.generiabchenko.toolshop.data.CategoryData;
import io.github.generiabchenko.toolshop.models.Category;
import io.github.generiabchenko.toolshop.models.CategoryRequest;
import io.github.generiabchenko.toolshop.specs.Specs;
import io.qameta.allure.Description;
import io.qameta.allure.Severity;
import io.qameta.allure.SeverityLevel;
import io.qameta.allure.Story;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import static io.github.generiabchenko.toolshop.config.Role.CUSTOMER;
import static org.hamcrest.Matchers.equalTo;
import static org.junit.jupiter.api.Assertions.assertEquals;

/** Level 2: who may do what with categories. */
@Story("Category access control")
class CategoryAccessTest extends BaseCategoriesTest {

    @Test
    @Severity(SeverityLevel.CRITICAL)
    @DisplayName("A customer cannot delete a category: 403 and the category still exists")
    void customerCannotDelete() {
        assumeCredentials(CUSTOMER);
        Category category = createCategory();

        new CategoriesClient(Specs.customer()).delete(category.id())
            .then().statusCode(403).body("message", equalTo("Forbidden"));

        fetch(category.id());
    }

    @Test
    @Tag("security-finding")
    @Severity(SeverityLevel.CRITICAL)
    @Description("POST, PUT and PATCH /categories have no authorization: anyone can create or change "
        + "categories. Expected: 401. The test pins the current behaviour.")
    @DisplayName("[SECURITY FINDING] Anonymous user can create and change categories")
    void anonymousCanWrite() {
        Category category = createCategory();   // POST without a token
        CategoryRequest changes = CategoryData.unique();

        categories.update(category.id(), changes).then().statusCode(200);
        categories.patch(category.id(), new CategoryRequest(changes.name() + " x", null, null))
            .then().statusCode(200);

        assertEquals(changes.name() + " x", fetch(category.id()).name());
    }
}
