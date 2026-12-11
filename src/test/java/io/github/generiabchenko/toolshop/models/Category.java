package io.github.generiabchenko.toolshop.models;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.databind.PropertyNamingStrategies;
import com.fasterxml.jackson.databind.annotation.JsonNaming;

import java.util.List;

/** Category as returned by the API. sub_categories is present only in tree responses. */
@JsonIgnoreProperties(ignoreUnknown = true)
@JsonNaming(PropertyNamingStrategies.SnakeCaseStrategy.class)
public record Category(String id, String name, String slug, String parentId, List<Category> subCategories) {

    /** The same category without the tree part, for comparing with flat responses. */
    public Category flat() {
        return new Category(id, name, slug, parentId, null);
    }
}
