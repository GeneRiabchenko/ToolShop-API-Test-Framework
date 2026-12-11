package io.github.generiabchenko.toolshop.models;

/** Body of POST /users/login. */
public record LoginRequest(String email, String password) {
}
