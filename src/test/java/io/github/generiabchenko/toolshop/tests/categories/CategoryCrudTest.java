package io.github.generiabchenko.toolshop.tests.categories;

import io.github.generiabchenko.toolshop.clients.CategoriesClient;
import io.github.generiabchenko.toolshop.data.CategoryData;
import io.github.generiabchenko.toolshop.models.Category;
import io.github.generiabchenko.toolshop.models.CategoryRequest;
import io.github.generiabchenko.toolshop.specs.Specs;
import io.qameta.allure.Severity;
import io.qameta.allure.SeverityLevel;
import io.qameta.allure.Story;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static io.github.generiabchenko.toolshop.config.Role.ADMIN;
import static org.hamcrest.Matchers.equalTo;
import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.hasSize;
import static org.assertj.core.api.SoftAssertions.assertSoftly;
import static org.junit.jupiter.api.Assertions.assertEquals;

/** Level 1: the main positive flow — create, read, update and delete a category. */
@Story("Category CRUD")
class CategoryCrudTest extends BaseCategoriesTest {

    @Test
    @Severity(SeverityLevel.BLOCKER)
    @DisplayName("A category is created and can be fetched by id")
    void categoryIsCreated() {
        CategoryRequest request = CategoryData.unique();

        Category created = createCategory(request);
        Category fetched = fetch(created.id());

        assertSoftly(softly -> {
            softly.assertThat(fetched.name()).as("name").isEqualTo(request.name());
            softly.assertThat(fetched.slug()).as("slug").isEqualTo(request.slug());
            softly.assertThat(fetched.parentId()).as("parent_id").isNull();
        });
    }

    @Test
    @Severity(SeverityLevel.BLOCKER)
    @DisplayName("A created category appears in the list, the tree and the search")
    void createdCategoryIsListed() {
        Category category = createCategory();

        categories.getAll().then().spec(Specs.ok())
            .body("id", hasItem(category.id()));
        categories.getTree().then().spec(Specs.ok())
            .body("id", hasItem(category.id()));
        // search splits the query into words, so search by the unique suffix only
        String suffix = category.name().substring(category.name().lastIndexOf(' ') + 1);
        categories.search(suffix).then().spec(Specs.ok())
            .body("id", hasItem(category.id()));
    }

    @Test
    @Severity(SeverityLevel.CRITICAL)
    @DisplayName("A subcategory is shown inside its parent in the tree")
    void subcategoryIsShownInParentTree() {
        Category parent = createCategory();
        Category child = createCategory(CategoryData.childOf(parent.id()));

        assertEquals(parent.id(), child.parentId());
        categories.getTreeBySlug(parent.slug())
            .then().spec(Specs.ok())
                .body("$", hasSize(1))
                .body("[0].sub_categories.id", hasItem(child.id()));
    }

    @Test
    @Severity(SeverityLevel.BLOCKER)
    @DisplayName("PUT replaces the name and slug")
    void categoryIsUpdated() {
        Category category = createCategory();
        CategoryRequest changes = CategoryData.unique();

        categories.update(category.id(), changes)
            .then().spec(Specs.ok())
                .body("success", equalTo(true));

        Category updated = fetch(category.id());
        assertEquals(changes.name(), updated.name());
        assertEquals(changes.slug(), updated.slug());
    }

    @Test
    @Severity(SeverityLevel.CRITICAL)
    @DisplayName("PATCH changes only the fields that were sent")
    void categoryIsPatched() {
        Category category = createCategory();
        String newName = category.name() + " patched";

        categories.patch(category.id(), new CategoryRequest(newName, null, null))
            .then().spec(Specs.ok())
                .body("success", equalTo(true));

        Category patched = fetch(category.id());
        assertEquals(newName, patched.name());
        assertEquals(category.slug(), patched.slug());
    }

    @Test
    @Severity(SeverityLevel.BLOCKER)
    @DisplayName("Admin deletes a category, after which it is no longer found")
    void categoryIsDeleted() {
        assumeCredentials(ADMIN);
        Category category = categories.create(CategoryData.unique())
            .then().spec(Specs.created())
            .extract().as(Category.class);

        new CategoriesClient(Specs.admin()).delete(category.id())
            .then().statusCode(204);

        categories.getById(category.id()).then().statusCode(404);
    }
}
