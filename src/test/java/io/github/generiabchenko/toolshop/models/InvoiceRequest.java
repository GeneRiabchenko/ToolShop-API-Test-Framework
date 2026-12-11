package io.github.generiabchenko.toolshop.models;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.databind.PropertyNamingStrategies;
import com.fasterxml.jackson.databind.annotation.JsonNaming;

import java.util.Map;

/** Body of POST / PUT / PATCH /invoices. */
@JsonInclude(JsonInclude.Include.NON_NULL)
@JsonNaming(PropertyNamingStrategies.SnakeCaseStrategy.class)
public record InvoiceRequest(String billingStreet, String billingCity, String billingState,
                             String billingCountry, String billingPostalCode, String paymentMethod,
                             String cartId, Map<String, Object> paymentDetails) {

    /**
     * Cash on delivery to an address the API accepts: billing city must belong to the country
     * (the check uses the API's own address data, so a seed address is used).
     */
    public static InvoiceRequest cashOnDelivery(String cartId) {
        return new InvoiceRequest("Main street 1", "Delfzijl", "Zeeland", "NL", "1017CG",
            "cash-on-delivery", cartId, Map.of());
    }

    public InvoiceRequest withBillingCity(String value) {
        return new InvoiceRequest(billingStreet, value, billingState, billingCountry, billingPostalCode,
            paymentMethod, cartId, paymentDetails);
    }
}
