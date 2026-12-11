package io.github.generiabchenko.toolshop.tests.misc;

import io.github.generiabchenko.toolshop.specs.Specs;
import io.github.generiabchenko.toolshop.tests.BaseApiTest;
import io.qameta.allure.Description;
import io.qameta.allure.Feature;
import io.qameta.allure.Severity;
import io.qameta.allure.SeverityLevel;
import io.qameta.allure.Story;
import io.restassured.response.Response;
import io.restassured.specification.RequestSpecification;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.ValueSource;

import java.time.Year;
import java.util.List;
import java.util.stream.Stream;

import static io.github.generiabchenko.toolshop.config.Role.ADMIN;
import static io.github.generiabchenko.toolshop.config.Role.CUSTOMER;
import static io.restassured.RestAssured.given;
import static io.restassured.module.jsv.JsonSchemaValidator.matchesJsonSchemaInClasspath;
import static org.hamcrest.Matchers.allOf;
import static org.hamcrest.Matchers.equalTo;
import static org.hamcrest.Matchers.everyItem;
import static org.hamcrest.Matchers.greaterThanOrEqualTo;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.lessThanOrEqualTo;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assumptions.assumeFalse;

/** Admin-only sales reports. Token checks are in ReportsAuthTest. */
@Feature("Report")
class ReportsTest extends BaseApiTest {

    private static Response report(RequestSpecification spec, String path) {
        return given().spec(spec).when().get("/reports/" + path);
    }

    static Stream<Arguments> reports() {
        return Stream.of(
            Arguments.of("total-sales-per-country", "schemas/report-sales-per-country.json"),
            Arguments.of("top10-purchased-products", "schemas/report-top-products.json"),
            Arguments.of("top10-best-selling-categories", "schemas/report-top-categories.json"),
            Arguments.of("total-sales-of-years?years=2", "schemas/report-sales-of-years.json"),
            Arguments.of("average-sales-per-month?year=2025", "schemas/report-average-per-month.json"),
            Arguments.of("average-sales-per-week?year=2025", "schemas/report-average-per-week.json"),
            Arguments.of("customers-by-country", "schemas/report-customers-by-country.json")
        );
    }

    /** The same reports, paths only, for tests that do not check the response body. */
    static Stream<String> reportPaths() {
        return reports().map(arguments -> (String) arguments.get()[0]);
    }

    // ---- Level 1 ----

    @ParameterizedTest(name = "{0}")
    @MethodSource("reports")
    @Story("Reports")
    @Severity(SeverityLevel.BLOCKER)
    @DisplayName("Admin gets the report and it matches the contract")
    void adminGetsReport(String path, String schema) {
        assumeCredentials(ADMIN);
        report(Specs.admin(), path).then().spec(Specs.ok())
            .body(matchesJsonSchemaInClasspath(schema));
    }

    @Test
    @Story("Reports")
    @Severity(SeverityLevel.MINOR)
    @DisplayName("Top 10 reports return at most 10 rows")
    void topTenHasAtMostTenRows() {
        assumeCredentials(ADMIN);
        report(Specs.admin(), "top10-purchased-products").then().body("size()", lessThanOrEqualTo(10));
        report(Specs.admin(), "top10-best-selling-categories").then().body("size()", lessThanOrEqualTo(10));
    }

    @Test
    @Story("Reports")
    @Severity(SeverityLevel.MINOR)
    @DisplayName("Average per month has 12 months and per week has weeks 1..53")
    void periodsAreComplete() {
        assumeCredentials(ADMIN);
        report(Specs.admin(), "average-sales-per-month?year=2025").then()
            .body("$", hasSize(12))
            .body("month", equalTo(List.of(1, 2, 3, 4, 5, 6, 7, 8, 9, 10, 11, 12)));
        report(Specs.admin(), "average-sales-per-week?year=2025").then()
            .body("week", everyItem(allOf(greaterThanOrEqualTo(1), lessThanOrEqualTo(53))));
    }

    // ---- Level 2 ----

    @ParameterizedTest(name = "{0}")
    @MethodSource("reportPaths")
    @Story("Report access control")
    @Severity(SeverityLevel.CRITICAL)
    @DisplayName("A customer cannot get the report: 403")
    void customerCannotGetReport(String path) {
        assumeCredentials(CUSTOMER);
        report(Specs.customer(), path).then().statusCode(403).body("message", equalTo("Forbidden"));
    }

    @ParameterizedTest(name = "years={0}")
    @ValueSource(ints = {1, 2, 3})
    @Story("Report validation")
    @Severity(SeverityLevel.NORMAL)
    @DisplayName("Total sales of N years returns at most N years, ending with the current year")
    void salesOfYears(int years) {
        assumeCredentials(ADMIN);
        List<Integer> result = report(Specs.admin(), "total-sales-of-years?years=" + years)
            .then().spec(Specs.ok()).extract().path("year");

        assertTrue(result.size() <= years + 1, "Too many years: " + result);
        assertEquals(Year.now().getValue(), result.getLast());
    }

    @Test
    @Tag("known-issue")
    @Story("Report validation")
    @Description("A non-numeric years parameter crashes the server (500 \"Server Error\"). Expected: 422.")
    @Severity(SeverityLevel.MINOR)
    @DisplayName("[KNOWN ISSUE] years=abc returns 500")
    void nonNumericYearsCausesServerError() {
        assumeCredentials(ADMIN);
        report(Specs.admin(), "total-sales-of-years?years=abc").then().statusCode(500);
    }

    @Test
    @Tag("known-issue")
    @Story("Report validation")
    @Severity(SeverityLevel.MINOR)
    @Description("Sales per country lists the same country under two names (\"The Netherlands\" and \"NL\"), "
        + "because billing_country is stored as free text. Expected: one normalized country code.")
    @DisplayName("[KNOWN ISSUE] The same country appears under two names in sales per country")
    void countryNamesAreNotNormalized() {
        assumeCredentials(ADMIN);
        List<String> countries = report(Specs.admin(), "total-sales-per-country")
            .then().spec(Specs.ok()).extract().path("billing_country");
        // the report depends on the shared server's data, which changes; nothing to check when it is empty
        assumeFalse(countries.isEmpty(), "The sales per country report is empty");

        assertTrue(
            countries.contains("The Netherlands") && countries.contains("NL"), "Countries: " + countries);
    }
}
