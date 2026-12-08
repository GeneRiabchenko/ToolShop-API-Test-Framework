package com.example.api.models;

/** Body of POST /users/login. */
public record LoginRequest(String email, String password) {
}
