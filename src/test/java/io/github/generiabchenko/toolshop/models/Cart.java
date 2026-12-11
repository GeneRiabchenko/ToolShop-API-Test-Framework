package io.github.generiabchenko.toolshop.models;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.databind.PropertyNamingStrategies;
import com.fasterxml.jackson.databind.annotation.JsonNaming;

import java.util.List;
import java.util.Optional;

/** Cart with its items (GET /carts/{id}). */
@JsonIgnoreProperties(ignoreUnknown = true)
@JsonNaming(PropertyNamingStrategies.SnakeCaseStrategy.class)
public record Cart(String id, List<Item> cartItems) {

    @JsonIgnoreProperties(ignoreUnknown = true)
    @JsonNaming(PropertyNamingStrategies.SnakeCaseStrategy.class)
    public record Item(String id, int quantity, String cartId, String productId, Product product) {
    }

    public Optional<Item> item(String productId) {
        return cartItems.stream().filter(i -> i.productId().equals(productId)).findFirst();
    }
}
