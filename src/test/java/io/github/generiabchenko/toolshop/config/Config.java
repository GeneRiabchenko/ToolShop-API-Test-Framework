package io.github.generiabchenko.toolshop.config;

import io.github.generiabchenko.toolshop.models.LoginRequest;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.Map;

/**
 * Environment settings. Values come from -D system properties, environment variables
 * or a local .env file, so the same code runs against any environment without changes.
 * The default target is the Toolshop API in Docker (docker/docker-compose.yml) on http://localhost:8091;
 * the public demo API is used with mvn test -Ppublic or -DbaseUrl=https://api.practicesoftwaretesting.com.
 */
public final class Config {

    private static final Path DOT_ENV = Path.of(".env");
    private static final Map<String, String> DOT_ENV_VALUES = readDotEnv();

    public static final String LOCAL_URL = "http://localhost:8091";

    private Config() {
    }

    /** -DbaseUrl, then BASE_URL (environment variable or .env), then the local Docker API. */
    public static String baseUrl() {
        String value = System.getProperty("baseUrl");
        // CI passes an empty value when no URL is configured
        if (value == null || value.isBlank()) {
            value = value("BASE_URL");
        }
        return value == null ? LOCAL_URL : value.replaceAll("/+$", "");
    }

    // credentials come from environment variables (CI secrets) or a local .env file, never from the repository
    public static LoginRequest credentials(Role role) {
        return new LoginRequest(required(role.emailVariable()), required(role.passwordVariable()));
    }

    /** Lets tests that need a login be skipped instead of failing when credentials are absent. */
    public static boolean hasCredentials(Role role) {
        return value(role.emailVariable()) != null && value(role.passwordVariable()) != null;
    }

    public static boolean hasAdminCredentials() {
        return hasCredentials(Role.ADMIN);
    }

    private static String required(String name) {
        String value = value(name);
        if (value == null) {
            throw new IllegalStateException("Not set in environment variables or .env: " + name);
        }
        return value;
    }

    /** A real environment variable wins over the .env file. Blank values count as not set. */
    private static String value(String name) {
        String value = System.getenv(name);
        if (value == null || value.isBlank()) {
            value = DOT_ENV_VALUES.get(name);
        }
        return value == null || value.isBlank() ? null : value;
    }

    /** Reads KEY=VALUE lines from .env in the working directory (the project root). */
    private static Map<String, String> readDotEnv() {
        Map<String, String> values = new HashMap<>();
        if (!Files.isRegularFile(DOT_ENV)) {
            return values;
        }
        try {
            for (String line : Files.readAllLines(DOT_ENV, StandardCharsets.UTF_8)) {
                String trimmed = line.trim();
                int separator = trimmed.indexOf('=');
                if (trimmed.isEmpty() || trimmed.startsWith("#") || separator < 1) {
                    continue;
                }
                String key = trimmed.substring(0, separator).trim();
                String value = trimmed.substring(separator + 1).trim().replaceAll("^\"|\"$", "");
                values.put(key, value);
            }
        } catch (IOException e) {
            throw new UncheckedIOException("Cannot read " + DOT_ENV.toAbsolutePath(), e);
        }
        return values;
    }
}
