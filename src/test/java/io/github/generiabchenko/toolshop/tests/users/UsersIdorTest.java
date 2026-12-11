package io.github.generiabchenko.toolshop.tests.users;

import io.github.generiabchenko.toolshop.auth.TestUser;
import io.github.generiabchenko.toolshop.clients.UsersClient;
import io.github.generiabchenko.toolshop.models.UserRequest;
import io.github.generiabchenko.toolshop.specs.Specs;
import io.github.generiabchenko.toolshop.tests.BaseTwoUsersTest;
import io.qameta.allure.Description;
import io.qameta.allure.Feature;
import io.qameta.allure.Severity;
import io.qameta.allure.SeverityLevel;
import io.qameta.allure.Story;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import static org.hamcrest.Matchers.equalTo;
import static org.hamcrest.Matchers.greaterThan;
import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.not;

/**
 * IDOR for /users: a logged-in customer (stranger) uses the id of another customer (owner).
 * Each check is paired with a control: the owner can do the same with their own id,
 * so a rejection is caused by ownership and not by a broken request.
 */
@Feature("User")
@Story("User IDOR")
class UsersIdorTest extends BaseTwoUsersTest {

    private UsersClient usersOf(TestUser user) {
        return new UsersClient(as(user));
    }

    @Test
    @Severity(SeverityLevel.CRITICAL)
    @DisplayName("Another user cannot read the owner's profile; the owner can")
    void strangerCannotRead() {
        usersOf(owner).get(owner.id()).then().spec(Specs.ok())
            .body("email", equalTo(owner.email()));

        usersOf(stranger).get(owner.id())
            .then()
                .statusCode(404)
                .body("error", equalTo("You are not authorized to view this user."));
    }

    @Test
    @Severity(SeverityLevel.CRITICAL)
    @DisplayName("Another user cannot change the owner's profile with PATCH")
    void strangerCannotPatch() {
        usersOf(stranger).patch(owner.id(), UserRequest.valid().onlyFirstName("Hacked"))
            .then()
                .statusCode(403)
                .body("error", equalTo("You can only update your own data."));

        usersOf(owner).get(owner.id()).then().spec(Specs.ok())
            .body("first_name", equalTo(owner.firstName()));
    }

    @Test
    @Severity(SeverityLevel.CRITICAL)
    @DisplayName("Another user cannot replace the owner's profile with PUT")
    void strangerCannotPut() {
        UserRequest takeover = UserRequest.valid().withFirstName("Hacked").withEmail(owner.email());

        usersOf(stranger).update(owner.id(), takeover)
            .then().statusCode(403);

        usersOf(owner).get(owner.id()).then().spec(Specs.ok())
            .body("first_name", equalTo(owner.firstName()));
    }

    @Test
    @Severity(SeverityLevel.CRITICAL)
    @DisplayName("Another user cannot delete the owner's account")
    void strangerCannotDelete() {
        usersOf(stranger).delete(owner.id())
            .then().statusCode(403).body("message", equalTo("Forbidden"));

        usersOf(owner).me().then().spec(Specs.ok()).body("id", equalTo(owner.id()));
    }

    @Test
    @Severity(SeverityLevel.CRITICAL)
    @DisplayName("A customer cannot list all users: 403")
    void customerCannotListUsers() {
        usersOf(stranger).getAll()
            .then().statusCode(403).body("message", equalTo("Forbidden"));
    }

    @Test
    @Tag("security-finding")
    @Severity(SeverityLevel.BLOCKER)
    @Description("GET /users is admin-only (403 for customers), but GET /users/search is not: any customer "
        + "can search all users and gets their email, phone, date of birth and address. "
        + "Expected: 403 for customers. The test pins the current behaviour.")
    @DisplayName("[SECURITY FINDING] A customer can search all users and read their personal data")
    void customerCanSearchOtherUsers() {
        usersOf(stranger).search(owner.email())
            .then()
                .statusCode(200)
                .body("total", greaterThan(0))
                .body("data.email", hasItem(owner.email()))
                .body("data.id", not(hasItem(stranger.id())));
    }
}
