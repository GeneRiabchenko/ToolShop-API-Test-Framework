package io.github.generiabchenko.toolshop.tests.misc;

import io.github.generiabchenko.toolshop.specs.Specs;
import io.github.generiabchenko.toolshop.tests.BaseApiTest;
import io.qameta.allure.Description;
import io.qameta.allure.Feature;
import io.qameta.allure.Severity;
import io.qameta.allure.SeverityLevel;
import io.qameta.allure.Story;
import io.restassured.common.mapper.TypeRef;
import io.restassured.response.Response;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.util.HashMap;
import java.util.Map;

import static io.restassured.RestAssured.given;
import static io.restassured.module.jsv.JsonSchemaValidator.matchesJsonSchemaInClasspath;
import static org.hamcrest.Matchers.equalTo;
import static org.hamcrest.Matchers.hasItem;
import static org.junit.jupiter.api.Assertions.assertEquals;

/** GET /postcode-lookup: public, no token, so no auth tests. No string limits are documented. */
@Feature("Postcode")
@Story("Postcode lookup")
class PostcodeTest extends BaseApiTest {

    private static final TypeRef<Map<String, Object>> ADDRESS = new TypeRef<>() {
    };

    private static Response lookup(String country, String postcode, String houseNumber) {
        Map<String, Object> params = new HashMap<>();
        if (country != null) {
            params.put("country", country);
        }
        if (postcode != null) {
            params.put("postcode", postcode);
        }
        if (houseNumber != null) {
            params.put("house_number", houseNumber);
        }
        return given().spec(Specs.anonymous()).queryParams(params).when().get("/postcode-lookup");
    }

    @Test
    @Severity(SeverityLevel.BLOCKER)
    @DisplayName("A valid postcode returns an address for that country, postcode and house number")
    void validLookup() {
        lookup("NL", "1012AB", "7").then().spec(Specs.ok())
            .body(matchesJsonSchemaInClasspath("schemas/postcode.json"))
            .body("country", equalTo("NL"))
            .body("postcode", equalTo("1012AB"))
            .body("house_number", equalTo("7"));
    }

    @Test
    @Severity(SeverityLevel.NORMAL)
    @DisplayName("The same postcode always returns the same address")
    void lookupIsStable() {
        Map<String, Object> first = lookup("NL", "1017CG", null).then().spec(Specs.ok()).extract().as(ADDRESS);
        Map<String, Object> second = lookup("NL", "1017CG", null).then().spec(Specs.ok()).extract().as(ADDRESS);

        assertEquals(first, second);
    }

    @Test
    @Severity(SeverityLevel.NORMAL)
    @DisplayName("Country and postcode are required")
    void requiredParameters() {
        lookup(null, null, null)
            .then()
                .statusCode(422)
                .body("errors.country", hasItem("The country field is required."))
                .body("errors.postcode", hasItem("The postcode field is required."));
    }

    @Test
    @Severity(SeverityLevel.NORMAL)
    @DisplayName("A postcode in the wrong format for the country is rejected")
    void wrongPostcodeFormat() {
        lookup("NL", "abc", null)
            .then().statusCode(422)
            .body("message", equalTo("The postal code format is not valid for the selected country."));
    }

    @Test
    @Tag("known-issue")
    @Severity(SeverityLevel.MINOR)
    @Description("An unknown country code (XX) returns a made-up address instead of an error. Expected: 422.")
    @DisplayName("[KNOWN ISSUE] An unknown country returns an address")
    void unknownCountryReturnsAddress() {
        lookup("XX", "1012AB", null).then().statusCode(200).body("country", equalTo("XX"));
    }
}
