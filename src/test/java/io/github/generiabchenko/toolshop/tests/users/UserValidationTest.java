package io.github.generiabchenko.toolshop.tests.users;

import io.github.generiabchenko.toolshop.auth.TestUser;
import io.github.generiabchenko.toolshop.clients.UsersClient;
import io.github.generiabchenko.toolshop.data.Lengths;
import io.github.generiabchenko.toolshop.models.Address;
import io.github.generiabchenko.toolshop.models.LoginRequest;
import io.github.generiabchenko.toolshop.models.UserRequest;
import io.github.generiabchenko.toolshop.specs.Specs;
import io.qameta.allure.Description;
import io.qameta.allure.Severity;
import io.qameta.allure.SeverityLevel;
import io.qameta.allure.Story;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.ValueSource;

import java.util.function.BiFunction;
import java.util.stream.Stream;

import static io.github.generiabchenko.toolshop.config.Role.ADMIN;
import static io.restassured.RestAssured.given;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.equalTo;
import static org.hamcrest.Matchers.hasItem;

/** Level 2: registration validation with boundary values (limits from the OpenAPI spec). */
@Story("User validation")
class UserValidationTest extends BaseUsersTest {

    /** A user field: its JSON key in errors, its limits and how to put a value into a request. */
    enum Field {
        FIRST_NAME("first_name", Lengths.of(1, 40), UserRequest::withFirstName),
        LAST_NAME("last_name", Lengths.of(1, 20), UserRequest::withLastName),
        PHONE("phone", Lengths.upTo(24), UserRequest::withPhone),
        STREET("address.street", Lengths.upTo(70), (r, v) -> r.withAddress(address(r).withStreet(v))),
        HOUSE_NUMBER("address.house_number", Lengths.upTo(10), (r, v) -> r.withAddress(address(r).withHouseNumber(v))),
        CITY("address.city", Lengths.upTo(40), (r, v) -> r.withAddress(address(r).withCity(v))),
        STATE("address.state", Lengths.upTo(40), (r, v) -> r.withAddress(address(r).withState(v))),
        COUNTRY("address.country", Lengths.upTo(40), (r, v) -> r.withAddress(address(r).withCountry(v))),
        POSTAL_CODE("address.postal_code", Lengths.upTo(10), (r, v) -> r.withAddress(address(r).withPostalCode(v)));

        final String key;
        final Lengths limits;
        final BiFunction<UserRequest, String, UserRequest> setter;

        Field(String key, Lengths limits, BiFunction<UserRequest, String, UserRequest> setter) {
            this.key = key;
            this.limits = limits;
            this.setter = setter;
        }

        private static Address address(UserRequest r) {
            return r.address() == null ? Address.valid() : r.address();
        }
    }

    @ParameterizedTest(name = "{0} of {1} characters")
    @MethodSource("validLengths")
    @Severity(SeverityLevel.MINOR)
    @DisplayName("Field length inside the limits is accepted on registration")
    void lengthWithinLimitsIsAccepted(Field field, int length) {
        register(field.setter.apply(UserRequest.valid(), Lengths.text(length)))
            .then().statusCode(201);
    }

    @ParameterizedTest(name = "{0} of {1} characters")
    @MethodSource("invalidLengths")
    @Severity(SeverityLevel.MINOR)
    @DisplayName("Field length outside the limits is rejected with 422")
    void lengthOutsideLimitsIsRejected(Field field, int length) {
        String value = length == 0 ? "" : Lengths.text(length);

        register(field.setter.apply(UserRequest.valid(), value))
            .then()
                .statusCode(422)
                .body("'" + field.key + "'", hasItem(length == 0
                    ? "The " + field.key.replace('_', ' ') + " field is required."
                    : Lengths.tooLong(field.key, field.limits.max())));
    }

    static Stream<Arguments> validLengths() {
        return Stream.of(Field.values()).flatMap(f -> f.limits.valid().mapToObj(n -> Arguments.of(f, n)));
    }

    static Stream<Arguments> invalidLengths() {
        return Stream.of(Field.values()).flatMap(f -> f.limits.invalid().mapToObj(n -> Arguments.of(f, n)));
    }

    // ---- Email and password ----

    @ParameterizedTest(name = "email of {0} characters")
    @ValueSource(ints = {255, 256})
    @Severity(SeverityLevel.MINOR)
    @DisplayName("Email up to 256 characters is accepted")
    void emailWithinLimitIsAccepted(int length) {
        register(UserRequest.valid().withEmail(emailOfLength(length))).then().statusCode(201);
    }

    @Test
    @Severity(SeverityLevel.MINOR)
    @DisplayName("Email of 257 characters is rejected")
    void emailTooLong() {
        register(UserRequest.valid().withEmail(emailOfLength(257)))
            .then().statusCode(422).body("email", hasItem(Lengths.tooLong("email", 256)));
    }

    private static String emailOfLength(int length) {
        String domain = "@example.com";
        return Lengths.text(length - domain.length(), 'e') + domain;
    }

    @Test
    @Severity(SeverityLevel.NORMAL)
    @DisplayName("A password of 8 characters that meets every rule is accepted")
    void passwordOfMinLengthIsAccepted() {
        register(UserRequest.valid().withPassword("Ra1!abcd")).then().statusCode(201);
    }

    @Test
    @Severity(SeverityLevel.NORMAL)
    @DisplayName("A password of 7 characters is rejected")
    void passwordTooShort() {
        register(UserRequest.valid().withPassword("Ra1!abc"))
            .then().statusCode(422).body("password", hasItem("The password field must be at least 8 characters."));
    }

    @Test
    @Severity(SeverityLevel.NORMAL)
    @DisplayName("A weak password lists every broken rule")
    void weakPassword() {
        register(UserRequest.valid().withPassword("password"))
            .then()
                .statusCode(422)
                .body("password", hasItem("The password field must contain at least one uppercase and one lowercase letter."))
                .body("password", hasItem("The password field must contain at least one symbol."))
                .body("password", hasItem("The password field must contain at least one number."));
    }

    @Test
    @Severity(SeverityLevel.NORMAL)
    @DisplayName("Registration without fields lists every required field")
    void requiredFields() {
        register(new UserRequest(null, null, null, null, null, null, null))
            .then()
                .statusCode(422)
                .body("first_name", hasItem("The first name field is required."))
                .body("last_name", hasItem("The last name field is required."))
                .body("email", hasItem("The email field is required."))
                .body("password", hasItem("The password field is required."));
    }

    @Test
    @Severity(SeverityLevel.CRITICAL)
    @DisplayName("An email that is already registered is rejected with 409")
    void duplicateEmail() {
        TestUser existing = registerValid();

        register(UserRequest.valid().withEmail(existing.email()))
            .then().statusCode(409).body("email", hasItem("A customer with this email address already exists."));
    }

    // ---- Findings ----

    @Test
    @Tag("known-issue")
    @Severity(SeverityLevel.NORMAL)
    @Description("Registration does not check the email format: \"not-an-email\" is accepted. Expected: 422.")
    @DisplayName("[KNOWN ISSUE] An email without @ is accepted")
    void invalidEmailIsAccepted() {
        register(UserRequest.valid().withEmail("not-an-email-" + Lengths.text(8)))
            .then().statusCode(201);
    }

    @Test
    @Tag("security-finding")
    @Severity(SeverityLevel.CRITICAL)
    @Description("Changing the email to one that is taken returns the raw database error: SQL text, "
        + "database name and host. Expected: 409/422 with a neutral message. Information disclosure.")
    @DisplayName("[SECURITY FINDING] A duplicate email on update leaks the SQL error")
    void duplicateEmailOnUpdateLeaksSql() {
        TestUser user = registerValid();
        TestUser other = registerValid();

        new UsersClient(Specs.withToken(user.login()))
            .patch(user.id(), new UserRequest(null, null, null, null, null, null, other.email()))
            .then()
                .statusCode(403)
                .body("error", containsString("SQLSTATE"));
    }

    @Test
    @Tag("known-issue")
    @Description("Admin DELETE /users/{id} with an id that is not a ULID crashes the server (500). Expected: 404.")
    @Severity(SeverityLevel.MINOR)
    @DisplayName("[KNOWN ISSUE] Deleting a user with a malformed id returns 500")
    void malformedIdOnDeleteCausesServerError() {
        assumeCredentials(ADMIN);
        new UsersClient(Specs.admin()).delete("not-a-ulid")
            .then().statusCode(500);
    }

    @Test
    @Severity(SeverityLevel.CRITICAL)
    @DisplayName("Login with a wrong password is rejected with 401")
    void wrongPassword() {
        TestUser user = registerValid();

        given().spec(Specs.anonymous())
            .body(new LoginRequest(user.email(), "Wrong1!pass"))
            .when().post("/users/login")
            .then().statusCode(401).body("error", equalTo("Unauthorized"));
    }
}
