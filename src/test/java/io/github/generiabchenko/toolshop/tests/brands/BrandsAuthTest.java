package io.github.generiabchenko.toolshop.tests.brands;

import io.github.generiabchenko.toolshop.support.Endpoint;
import io.github.generiabchenko.toolshop.support.ProtectedEndpoints;
import io.github.generiabchenko.toolshop.tests.AuthRequiredTest;
import io.qameta.allure.Feature;

import java.util.stream.Stream;

@Feature("Brands")
class BrandsAuthTest extends AuthRequiredTest {

    @Override
    protected Stream<Endpoint> protectedEndpoints() {
        return ProtectedEndpoints.brands();
    }
}
