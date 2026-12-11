package io.github.generiabchenko.toolshop.tests.favorites;

import io.github.generiabchenko.toolshop.auth.TestUser;
import io.github.generiabchenko.toolshop.clients.FavoritesClient;
import io.github.generiabchenko.toolshop.clients.ProductsClient;
import io.github.generiabchenko.toolshop.models.Favorite;
import io.github.generiabchenko.toolshop.specs.Specs;
import io.github.generiabchenko.toolshop.support.ProtectedEndpoints;
import io.github.generiabchenko.toolshop.tests.BaseTwoUsersTest;
import io.qameta.allure.Description;
import io.qameta.allure.Feature;
import io.qameta.allure.Severity;
import io.qameta.allure.SeverityLevel;
import io.qameta.allure.Story;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;

import static io.restassured.module.jsv.JsonSchemaValidator.matchesJsonSchemaInClasspath;
import static org.hamcrest.Matchers.empty;
import static org.hamcrest.Matchers.equalTo;
import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.not;

/**
 * Favorites belong to a user. The owner and a stranger are fresh temporary users.
 * Favorite has no free-text fields, so there are no length boundaries; product_id is checked instead.
 */
@Feature("Favorite")
class FavoritesTest extends BaseTwoUsersTest {

    /** Tests run in parallel for the same owner, so each one takes its own product (no 409). */
    private final AtomicInteger next = new AtomicInteger();
    private List<String> productIds;

    @BeforeAll
    void pickProducts() {
        productIds = new ProductsClient(Specs.anonymous()).getAll(Map.of("page", 1))
            .then().spec(Specs.ok()).extract().path("data.id");
    }

    private String nextProduct() {
        return productIds.get(next.getAndIncrement() % productIds.size());
    }

    private FavoritesClient favoritesOf(TestUser user) {
        return new FavoritesClient(as(user));
    }

    private Favorite addFavorite(String product) {
        Favorite favorite = favoritesOf(owner).add(product)
            .then().statusCode(201)
            .body(matchesJsonSchemaInClasspath("schemas/favorite.json"))
            .extract().as(Favorite.class);
        onCleanup(() -> favoritesOf(owner).delete(favorite.id()));
        return favorite;
    }

    // ---- Level 1 ----

    @Test
    @Story("Favorite CRUD")
    @Severity(SeverityLevel.BLOCKER)
    @DisplayName("A product is added to favorites, read, listed and removed")
    void favoriteLifecycle() {
        String productId = nextProduct();
        Favorite favorite = addFavorite(productId);

        favoritesOf(owner).get(favorite.id()).then().spec(Specs.ok())
            .body("product_id", equalTo(productId))
            .body("user_id", equalTo(owner.id()));
        favoritesOf(owner).getAll().then().spec(Specs.ok())
            .body(matchesJsonSchemaInClasspath("schemas/favorites.json"))
            .body("id", hasItem(favorite.id()))
            .body("product.id", hasItem(productId));

        favoritesOf(owner).delete(favorite.id()).then().statusCode(204);
        favoritesOf(owner).get(favorite.id()).then().statusCode(404);
    }

    // ---- Level 2: validation ----

    @Test
    @Story("Favorite validation")
    @Severity(SeverityLevel.NORMAL)
    @DisplayName("The same product cannot be added twice: 409")
    void duplicateIsRejected() {
        String productId = nextProduct();
        addFavorite(productId);

        favoritesOf(owner).add(productId)
            .then().statusCode(409).body("message", equalTo("Duplicate Entry"));
    }

    @Test
    @Story("Favorite validation")
    @Severity(SeverityLevel.NORMAL)
    @DisplayName("product_id is required and must exist")
    void productIdIsValidated() {
        favoritesOf(owner).add(null)
            .then().statusCode(422).body("product_id", hasItem("The product id field is required."));
        favoritesOf(owner).add(ProtectedEndpoints.ANY_ID)
            .then().statusCode(422).body("product_id", hasItem("The selected product id is invalid."));
    }

    @Test
    @Story("Favorite validation")
    @Severity(SeverityLevel.NORMAL)
    @DisplayName("Unknown favorite id returns 404")
    void unknownIdReturns404() {
        favoritesOf(owner).get(ProtectedEndpoints.ANY_ID)
            .then().statusCode(404).body("message", equalTo("Requested item not found"));
    }

    // ---- Level 2: IDOR ----

    @Nested
    @Story("Favorite IDOR")
    @DisplayName("Another user and the owner's favorites")
    class Idor {

        @Test
        @Severity(SeverityLevel.CRITICAL)
        @DisplayName("Another user's list does not contain the owner's favorites")
        void strangerListIsSeparate() {
            Favorite favorite = addFavorite(nextProduct());

            favoritesOf(stranger).getAll().then().spec(Specs.ok())
                .body("id", not(hasItem(favorite.id())));
        }

        @Test
        @Severity(SeverityLevel.CRITICAL)
        @Description("DELETE of another user's favorite must not remove it. The API answers 204 "
            + "although nothing is deleted; 403 or 404 would be correct (see the known issue below).")
        @DisplayName("Another user cannot delete the owner's favorite")
        void strangerCannotDelete() {
            Favorite favorite = addFavorite(nextProduct());

            favoritesOf(stranger).delete(favorite.id());

            favoritesOf(owner).get(favorite.id()).then().spec(Specs.ok());
        }

        @Test
        @Tag("known-issue")
        @Severity(SeverityLevel.MINOR)
        @Description("DELETE of another user's favorite returns 204 although nothing is deleted. "
            + "Expected: 404 (or 403). The test pins the current behaviour.")
        @DisplayName("[KNOWN ISSUE] Deleting another user's favorite answers 204")
        void strangerDeleteAnswers204() {
            Favorite favorite = addFavorite(nextProduct());

            favoritesOf(stranger).delete(favorite.id()).then().statusCode(204);
        }

        @Test
        @Tag("security-finding")
        @Severity(SeverityLevel.CRITICAL)
        @Description("IDOR: GET /favorites/{id} does not check the owner. Any logged-in user can read "
            + "another user's favorite, including the owner's user_id. Expected: 404 (or 403).")
        @DisplayName("[SECURITY FINDING] Another user can read the owner's favorite by id")
        void strangerCanReadFavorite() {
            Favorite favorite = addFavorite(nextProduct());

            favoritesOf(stranger).get(favorite.id())
                .then().statusCode(200)
                .body("user_id", equalTo(owner.id()));
        }
    }

    @Test
    @Story("Favorite validation")
    @Severity(SeverityLevel.MINOR)
    @DisplayName("A new user has no favorites")
    void newUserHasNoFavorites() {
        favoritesOf(stranger).getAll().then().spec(Specs.ok()).body("$", empty());
    }
}
