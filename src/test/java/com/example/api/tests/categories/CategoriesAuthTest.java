package com.example.api.tests.categories;

import com.example.api.support.Endpoint;
import com.example.api.support.ProtectedEndpoints;
import com.example.api.tests.AuthRequiredTest;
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
