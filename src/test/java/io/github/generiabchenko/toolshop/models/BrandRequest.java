package io.github.generiabchenko.toolshop.models;

import com.fasterxml.jackson.annotation.JsonInclude;

/**
 * Body of POST / PUT / PATCH /brands.
 * Null fields are not sent, so the same record works for partial updates (PATCH).
 */
@JsonInclude(JsonInclude.Include.NON_NULL)
public record BrandRequest(String name, String slug) {

    public static BrandRequest nameOnly(String name) {
        return new BrandRequest(name, null);
    }
}
