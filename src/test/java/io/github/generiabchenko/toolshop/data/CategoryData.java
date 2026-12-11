package io.github.generiabchenko.toolshop.data;

import io.github.generiabchenko.toolshop.models.CategoryRequest;

import java.util.UUID;

/** Unique categories, so repeated and parallel runs do not conflict. */
public final class CategoryData {

    private CategoryData() {
    }

    public static CategoryRequest unique() {
        String suffix = UUID.randomUUID().toString().substring(0, 8);
        return CategoryRequest.of("Test category " + suffix, "test-category-" + suffix);
    }

    public static CategoryRequest childOf(String parentId) {
        CategoryRequest base = unique();
        return new CategoryRequest(base.name(), base.slug(), parentId);
    }
}
