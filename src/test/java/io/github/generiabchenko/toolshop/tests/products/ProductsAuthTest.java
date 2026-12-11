package io.github.generiabchenko.toolshop.tests.products;

import io.github.generiabchenko.toolshop.support.Endpoint;
import io.github.generiabchenko.toolshop.support.ProtectedEndpoints;
import io.github.generiabchenko.toolshop.tests.AuthRequiredTest;
import io.qameta.allure.Feature;

import java.util.stream.Stream;

/** Level 2 and 3: no token, malformed and stale tokens on protected product and spec endpoints. */
@Feature("Products")
class ProductsAuthTest extends AuthRequiredTest {

    @Override
    protected Stream<Endpoint> protectedEndpoints() {
        return ProtectedEndpoints.products();
    }
}
