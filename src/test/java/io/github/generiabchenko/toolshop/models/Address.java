package io.github.generiabchenko.toolshop.models;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.databind.PropertyNamingStrategies;
import com.fasterxml.jackson.databind.annotation.JsonNaming;

/** User address, used in requests and responses. */
@JsonInclude(JsonInclude.Include.NON_NULL)
@JsonIgnoreProperties(ignoreUnknown = true)
@JsonNaming(PropertyNamingStrategies.SnakeCaseStrategy.class)
public record Address(String street, String houseNumber, String city, String state,
                      String country, String postalCode) {

    public static Address valid() {
        return new Address("Main street 1", "10", "Kyiv", "Kyiv", "UA", "01001");
    }

    public Address withStreet(String v) { return new Address(v, houseNumber, city, state, country, postalCode); }

    public Address withHouseNumber(String v) { return new Address(street, v, city, state, country, postalCode); }

    public Address withCity(String v) { return new Address(street, houseNumber, v, state, country, postalCode); }

    public Address withState(String v) { return new Address(street, houseNumber, city, v, country, postalCode); }

    public Address withCountry(String v) { return new Address(street, houseNumber, city, state, v, postalCode); }

    public Address withPostalCode(String v) { return new Address(street, houseNumber, city, state, country, v); }
}
