package io.github.generiabchenko.toolshop.models;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

/** Brand returned by the API (BrandResponse in the OpenAPI spec). */
@JsonIgnoreProperties(ignoreUnknown = true)   // new API fields do not break the tests
public record Brand(String id, String name, String slug) {
}
