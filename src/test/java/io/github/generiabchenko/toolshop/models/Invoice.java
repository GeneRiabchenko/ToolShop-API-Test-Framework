package io.github.generiabchenko.toolshop.models;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.databind.PropertyNamingStrategies;
import com.fasterxml.jackson.databind.annotation.JsonNaming;

import java.math.BigDecimal;

/** Invoice as returned by the API (only the fields the tests use). */
@JsonIgnoreProperties(ignoreUnknown = true)
@JsonNaming(PropertyNamingStrategies.SnakeCaseStrategy.class)
public record Invoice(String id, String userId, String invoiceNumber, String status,
                      String billingCity, BigDecimal total) {
}
