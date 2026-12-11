package io.github.generiabchenko.toolshop.models;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.databind.PropertyNamingStrategies;
import com.fasterxml.jackson.databind.annotation.JsonNaming;

import java.math.BigDecimal;

/** Body of POST / PUT / PATCH /products. Null fields are not sent (useful for PATCH). */
@JsonInclude(JsonInclude.Include.NON_NULL)
@JsonNaming(PropertyNamingStrategies.SnakeCaseStrategy.class)
public record ProductRequest(String name, String description, BigDecimal price, String categoryId,
                             String brandId, String productImageId, Boolean isLocationOffer,
                             Boolean isRental, String co2Rating) {

    public static ProductRequest only() {
        return new ProductRequest(null, null, null, null, null, null, null, null, null);
    }

    public ProductRequest withName(String value) {
        return new ProductRequest(value, description, price, categoryId, brandId, productImageId, isLocationOffer, isRental, co2Rating);
    }

    public ProductRequest withDescription(String value) {
        return new ProductRequest(name, value, price, categoryId, brandId, productImageId, isLocationOffer, isRental, co2Rating);
    }

    public ProductRequest withPrice(BigDecimal value) {
        return new ProductRequest(name, description, value, categoryId, brandId, productImageId, isLocationOffer, isRental, co2Rating);
    }

    public ProductRequest withBrandId(String value) {
        return new ProductRequest(name, description, price, categoryId, value, productImageId, isLocationOffer, isRental, co2Rating);
    }

    public ProductRequest withCo2Rating(String value) {
        return new ProductRequest(name, description, price, categoryId, brandId, productImageId, isLocationOffer, isRental, value);
    }
}
