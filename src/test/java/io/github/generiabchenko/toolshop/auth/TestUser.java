package io.github.generiabchenko.toolshop.auth;

import io.github.generiabchenko.toolshop.models.LoginRequest;

/** A temporary user registered by the tests. */
public record TestUser(String id, String email, String password, String firstName, String lastName) {

    public LoginRequest credentials() {
        return new LoginRequest(email, password);
    }

    /** A fresh token for this user (not cached, so tests can invalidate it safely). */
    public String login() {
        return Tokens.login(credentials()).accessToken();
    }
}
