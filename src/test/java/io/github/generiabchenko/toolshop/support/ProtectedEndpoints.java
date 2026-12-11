package io.github.generiabchenko.toolshop.support;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.stream.Stream;

import static io.github.generiabchenko.toolshop.support.Endpoint.delete;
import static io.github.generiabchenko.toolshop.support.Endpoint.get;
import static io.github.generiabchenko.toolshop.support.Endpoint.patch;
import static io.github.generiabchenko.toolshop.support.Endpoint.post;
import static io.github.generiabchenko.toolshop.support.Endpoint.put;

/**
 * Catalog of endpoints that require a token, per category.
 * Category auth tests use their own list; the slow expired-token test runs them all.
 */
public final class ProtectedEndpoints {

    /** Any id works: the token is checked before the resource is looked up. */
    public static final String ANY_ID = "01AAAAAAAAAAAAAAAAAAAAAAAA";

    private ProtectedEndpoints() {
    }

    public static Stream<Endpoint> brands() {
        return Stream.of(
            delete("/brands/" + ANY_ID)
        );
    }

    public static Stream<Endpoint> categories() {
        return Stream.of(
            delete("/categories/" + ANY_ID)
        );
    }

    public static Stream<Endpoint> products() {
        Map<String, Object> spec = body("spec_name", "Weight", "spec_value", "1");
        return Stream.of(
            delete("/products/" + ANY_ID),
            post("/products/" + ANY_ID + "/specs", spec),
            put("/products/" + ANY_ID + "/specs/" + ANY_ID, spec),
            delete("/products/" + ANY_ID + "/specs/" + ANY_ID)
        );
    }

    public static Stream<Endpoint> favorites() {
        return Stream.of(
            get("/favorites"),
            post("/favorites", body("product_id", ANY_ID)),
            get("/favorites/" + ANY_ID),
            delete("/favorites/" + ANY_ID)
        );
    }

    public static Stream<Endpoint> users() {
        Map<String, Object> user = body("first_name", "A", "last_name", "B");
        return Stream.of(
            get("/users"),
            get("/users/me"),
            get("/users/logout"),
            get("/users/search?q=a"),
            post("/users/change-password", body("current_password", "x", "new_password", "y",
                "new_password_confirmation", "y")),
            get("/users/" + ANY_ID),
            put("/users/" + ANY_ID, user),
            patch("/users/" + ANY_ID, user),
            delete("/users/" + ANY_ID)
        );
    }

    public static Stream<Endpoint> totp() {
        return Stream.of(
            post("/totp/setup", null),
            post("/totp/verify", body("access_token", "x", "totp", "123456"))
        );
    }

    public static Stream<Endpoint> invoices() {
        Map<String, Object> invoice = body("billing_street", "x", "payment_method", "cash-on-delivery");
        return Stream.of(
            get("/invoices"),
            post("/invoices", invoice),
            get("/invoices/" + ANY_ID),
            put("/invoices/" + ANY_ID, invoice),
            patch("/invoices/" + ANY_ID, invoice),
            put("/invoices/" + ANY_ID + "/status", body("status", "SHIPPED")),
            get("/invoices/INV-000000/download-pdf"),
            get("/invoices/INV-000000/download-pdf-status"),
            get("/invoices/search?q=INV")
        );
    }

    public static Stream<Endpoint> messages() {
        return Stream.of(
            get("/messages"),
            get("/messages/" + ANY_ID),
            post("/messages/" + ANY_ID + "/reply", body("message", "x")),
            put("/messages/" + ANY_ID + "/status", body("status", "RESOLVED"))
        );
    }

    public static Stream<Endpoint> reports() {
        return Stream.of(
            get("/reports/total-sales-per-country"),
            get("/reports/top10-purchased-products"),
            get("/reports/top10-best-selling-categories"),
            get("/reports/total-sales-of-years?years=1"),
            get("/reports/average-sales-per-month?year=2025"),
            get("/reports/average-sales-per-week?year=2025"),
            get("/reports/customers-by-country")
        );
    }

    public static Stream<Endpoint> all() {
        return Stream.of(
            brands(),
            categories(),
            products(),
            favorites(),
            users(),
            totp(),
            invoices(),
            messages(),
            reports()
        ).flatMap(s -> s);
    }

    static Map<String, Object> body(Object... keyValues) {
        Map<String, Object> map = new LinkedHashMap<>();
        for (int i = 0; i < keyValues.length; i += 2) {
            map.put((String) keyValues[i], keyValues[i + 1]);
        }
        return map;
    }
}
