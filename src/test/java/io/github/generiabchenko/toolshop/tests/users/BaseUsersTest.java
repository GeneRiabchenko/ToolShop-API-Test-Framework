package io.github.generiabchenko.toolshop.tests.users;

import io.github.generiabchenko.toolshop.auth.TestUser;
import io.github.generiabchenko.toolshop.auth.TestUsers;
import io.github.generiabchenko.toolshop.clients.UsersClient;
import io.github.generiabchenko.toolshop.models.UserRequest;
import io.github.generiabchenko.toolshop.specs.Specs;
import io.github.generiabchenko.toolshop.tests.BaseApiTest;
import io.qameta.allure.Feature;
import io.qameta.allure.Step;
import io.restassured.response.Response;

import static io.restassured.RestAssured.given;

/** Registers users through the client and deletes every user a test created. */
@Feature("User")
abstract class BaseUsersTest extends BaseApiTest {

    protected final UsersClient users = new UsersClient(Specs.anonymous());

    @Step("Register user")
    protected Response register(UserRequest request) {
        Response response = given().spec(Specs.anonymous())
            .body(request).when().post("/users/register");
        if (response.statusCode() == 201) {
            String id = response.path("id");
            onCleanup(() -> TestUsers.delete(new TestUser(id, request.email(), request.password(), null, null)));
        }
        return response;
    }

    protected TestUser registerValid() {
        UserRequest request = UserRequest.valid();
        String id = register(request).then().statusCode(201).extract().path("id");
        return new TestUser(id, request.email(), request.password(), request.firstName(), request.lastName());
    }
}
