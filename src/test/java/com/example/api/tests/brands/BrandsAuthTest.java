package com.example.api.tests.brands;

import com.example.api.support.Endpoint;
import com.example.api.support.ProtectedEndpoints;
import com.example.api.tests.AuthRequiredTest;
import io.qameta.allure.Feature;

import java.util.stream.Stream;

@Feature("Brands")
class BrandsAuthTest extends AuthRequiredTest {

    @Override
    protected Stream<Endpoint> protectedEndpoints() {
        return ProtectedEndpoints.brands();
    }
}
