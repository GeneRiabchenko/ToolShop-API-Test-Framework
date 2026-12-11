package io.github.generiabchenko.toolshop.tests.misc;

import io.github.generiabchenko.toolshop.specs.Specs;
import io.github.generiabchenko.toolshop.support.SseEvents;
import io.github.generiabchenko.toolshop.support.SseEvents.Event;
import io.github.generiabchenko.toolshop.tests.BaseApiTest;
import io.qameta.allure.Description;
import io.qameta.allure.Feature;
import io.qameta.allure.Severity;
import io.qameta.allure.SeverityLevel;
import io.qameta.allure.Story;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.List;

import static io.restassured.RestAssured.given;
import static org.hamcrest.Matchers.containsString;
import static org.assertj.core.api.SoftAssertions.assertSoftly;
import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * GET /sales-stream: a public Server-Sent Events feed that ends after "limit" sales.
 * Events: open → sale × N → end. No token, so no auth tests.
 */
@Feature("Stream")
@Story("Sales stream")
class SalesStreamTest extends BaseApiTest {

    private static List<Event> stream(String query) {
        String body = given().spec(Specs.anonymous()).accept("text/event-stream")
            .when().get("/sales-stream?" + query)
            .then().statusCode(200).header("Content-Type", containsString("text/event-stream"))
            .extract().asString();
        return SseEvents.parse(body);
    }

    private static List<Event> sales(List<Event> events) {
        return events.stream().filter(e -> e.name().equals("sale")).toList();
    }

    @Test
    @Severity(SeverityLevel.BLOCKER)
    @DisplayName("The stream sends open, the requested number of sales and end")
    void streamHasOpenSalesAndEnd() {
        List<Event> events = stream("limit=3&interval=1");

        assertEquals("open", events.getFirst().name());
        assertEquals("end", events.getLast().name());
        assertEquals(3, sales(events).size());
        assertEquals(3, events.getLast().data().getInt("count"));
    }

    @Test
    @Severity(SeverityLevel.CRITICAL)
    @DisplayName("Each sale is consistent: amount = price × quantity, running total adds up, seq increases")
    void salesAreConsistent() {
        List<Event> sales = sales(stream("limit=5&interval=1"));
        BigDecimal running = BigDecimal.ZERO;

        for (int i = 0; i < sales.size(); i++) {
            var sale = sales.get(i).data();
            BigDecimal amount = new BigDecimal(sale.getString("amount"));
            BigDecimal expected = new BigDecimal(sale.getString("unit_price"))
                .multiply(BigDecimal.valueOf(sale.getInt("quantity"))).setScale(2, RoundingMode.HALF_UP);
            running = running.add(amount);
            int index = i;
            BigDecimal total = running;
            String name = "sale " + (i + 1) + " ";
            assertSoftly(softly -> {
                softly.assertThat(sale.getInt("seq")).as(name + "seq").isEqualTo(index + 1);
                softly.assertThat(amount).as(name + "amount = price × quantity").isEqualByComparingTo(expected);
                softly.assertThat(new BigDecimal(sale.getString("running_total"))).as(name + "running_total")
                    .isEqualByComparingTo(total);
                softly.assertThat(sale.getInt("quantity")).as(name + "quantity").isGreaterThanOrEqualTo(1);
            });
        }
    }

    @Test
    @Severity(SeverityLevel.NORMAL)
    @DisplayName("The same seed gives the same sequence of products")
    void seedIsDeterministic() {
        List<String> first = sales(stream("limit=4&interval=1&seed=42")).stream()
            .map(e -> e.data().getString("product_id")).toList();
        List<String> second = sales(stream("limit=4&interval=1&seed=42")).stream()
            .map(e -> e.data().getString("product_id")).toList();

        assertEquals(first, second);
    }

    @ParameterizedTest(name = "limit={0} → {1} sales")
    @CsvSource({"1, 1", "2, 2", "49, 49", "50, 50", "51, 50"})
    @Severity(SeverityLevel.MINOR)
    @DisplayName("limit boundaries: 1..50 are honoured, larger values are capped at 50")
    void limitBoundaries(String limit, int expected) {
        List<Event> events = stream("limit=" + limit + "&interval=1");

        assertEquals(expected, sales(events).size());
        assertEquals(expected, events.getFirst().data().getInt("limit"));
    }

    @Test
    @Severity(SeverityLevel.MINOR)
    @DisplayName("interval below the minimum is raised to 100 ms")
    void intervalHasMinimum() {
        List<Event> events = stream("limit=1&interval=1");

        assertEquals(100, events.getFirst().data().getInt("interval_ms"));
    }

    @Test
    @Tag("known-issue")
    @Severity(SeverityLevel.MINOR)
    @Description("Invalid limit values (0, -1, abc) are silently replaced with 1 instead of being rejected. "
        + "Expected: 422 for values outside 1..50.")
    @DisplayName("[KNOWN ISSUE] Invalid limit values are silently replaced with 1")
    void invalidLimitIsReplaced() {
        for (String limit : List.of("0", "-1", "abc")) {
            assertEquals(1, sales(stream("limit=" + limit + "&interval=1")).size(), "limit=" + limit);
        }
    }
}
