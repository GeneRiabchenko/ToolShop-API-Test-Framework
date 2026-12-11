package io.github.generiabchenko.toolshop.tests.categories;

import io.github.generiabchenko.toolshop.support.Endpoint;
import io.github.generiabchenko.toolshop.support.ProtectedEndpoints;
import io.github.generiabchenko.toolshop.tests.AuthRequiredTest;
import io.qameta.allure.Feature;

import java.util.stream.Stream;

/** Level 2 and 3: no token, malformed and stale tokens on protected category endpoints. */
@Feature("Categories")
class CategoriesAuthTest extends AuthRequiredTest {

    @Override
    protected Stream<Endpoint> protectedEndpoints() {
        return ProtectedEndpoints.categories();
    }
}
