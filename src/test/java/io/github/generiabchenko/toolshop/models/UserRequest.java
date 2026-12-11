package io.github.generiabchenko.toolshop.models;

import io.github.generiabchenko.toolshop.auth.TestUsers;
import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.databind.PropertyNamingStrategies;
import com.fasterxml.jackson.databind.annotation.JsonNaming;

import java.util.UUID;

/** Body of POST /users/register and PUT / PATCH /users/{id}. Null fields are not sent. */
@JsonInclude(JsonInclude.Include.NON_NULL)
@JsonNaming(PropertyNamingStrategies.SnakeCaseStrategy.class)
public record UserRequest(String firstName, String lastName, Address address, String phone,
                          String dob, String password, String email) {

    /** A valid unique user. The password meets every rule: upper, lower, digit, symbol, 8+ chars. */
    public static UserRequest valid() {
        return new UserRequest("Test", "User", Address.valid(), "0123456789", "1990-01-01",
            strongPassword(), TestUsers.uniqueEmail());
    }

    public static String strongPassword() {
        return "Ra1!" + UUID.randomUUID().toString().substring(0, 8) + "Xy";
    }

    /** Only first_name, for PATCH. */
    public UserRequest onlyFirstName(String value) {
        return new UserRequest(value, null, null, null, null, null, null);
    }

    public UserRequest withFirstName(String value) {
        return new UserRequest(value, lastName, address, phone, dob, password, email);
    }

    public UserRequest withLastName(String value) {
        return new UserRequest(firstName, value, address, phone, dob, password, email);
    }

    public UserRequest withEmail(String value) {
        return new UserRequest(firstName, lastName, address, phone, dob, password, value);
    }

    public UserRequest withPassword(String value) {
        return new UserRequest(firstName, lastName, address, phone, dob, value, email);
    }

    public UserRequest withPhone(String value) {
        return new UserRequest(firstName, lastName, address, value, dob, password, email);
    }

    public UserRequest withAddress(Address value) {
        return new UserRequest(firstName, lastName, value, phone, dob, password, email);
    }
}
