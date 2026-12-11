package io.github.generiabchenko.toolshop.models;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.databind.PropertyNamingStrategies;
import com.fasterxml.jackson.databind.annotation.JsonNaming;

/** Body of POST /carts/{id} and PUT /carts/{id}/product/quantity. Quantity is Object to send invalid types. */
@JsonInclude(JsonInclude.Include.NON_NULL)
@JsonNaming(PropertyNamingStrategies.SnakeCaseStrategy.class)
public record CartItemRequest(String productId, Object quantity) {
}
