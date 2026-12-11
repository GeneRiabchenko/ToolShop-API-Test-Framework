package io.github.generiabchenko.toolshop.models;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.databind.PropertyNamingStrategies;
import com.fasterxml.jackson.databind.annotation.JsonNaming;

import java.math.BigDecimal;

/** Product as returned by the API, with its image, category and brand embedded. */
@JsonIgnoreProperties(ignoreUnknown = true)
@JsonNaming(PropertyNamingStrategies.SnakeCaseStrategy.class)
public record Product(String id, String name, String description, BigDecimal price,
                      Boolean isLocationOffer, Boolean isRental, String co2Rating,
                      Boolean inStock, Boolean isEcoFriendly,
                      Image productImage, Category category, Brand brand) {
}
