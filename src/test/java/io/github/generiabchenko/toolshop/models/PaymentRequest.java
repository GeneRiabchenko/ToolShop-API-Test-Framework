package io.github.generiabchenko.toolshop.models;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.databind.PropertyNamingStrategies;
import com.fasterxml.jackson.databind.annotation.JsonNaming;

/** Body of POST /payment/check. */
@JsonInclude(JsonInclude.Include.NON_NULL)
@JsonNaming(PropertyNamingStrategies.SnakeCaseStrategy.class)
public record PaymentRequest(String paymentMethod, Object paymentDetails) {

    /** Card details. Tests use only dummy values (all zeros), never real card data. */
    @JsonInclude(JsonInclude.Include.NON_NULL)
    @JsonNaming(PropertyNamingStrategies.SnakeCaseStrategy.class)
    public record CreditCard(String creditCardNumber, String expirationDate, String cvv, String cardHolderName) {

        public static CreditCard dummy() {
            return new CreditCard("0000-0000-0000-0000", "12/2099", "000", "Test User");
        }
    }

    public static PaymentRequest creditCard(CreditCard card) {
        return new PaymentRequest("credit-card", card);
    }
}
