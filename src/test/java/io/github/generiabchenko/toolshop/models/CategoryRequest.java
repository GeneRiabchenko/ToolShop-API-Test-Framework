package io.github.generiabchenko.toolshop.models;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.databind.PropertyNamingStrategies;
import com.fasterxml.jackson.databind.annotation.JsonNaming;

/** Body of POST / PUT / PATCH /categories. Null fields are not sent (useful for PATCH). */
@JsonInclude(JsonInclude.Include.NON_NULL)
@JsonNaming(PropertyNamingStrategies.SnakeCaseStrategy.class)
public record CategoryRequest(String name, String slug, String parentId) {

    public static CategoryRequest of(String name, String slug) {
        return new CategoryRequest(name, slug, null);
    }
}
