package io.github.generiabchenko.toolshop.config;

/** Accounts the tests log in with. Credentials are read from {PREFIX}_EMAIL and {PREFIX}_PASSWORD. */
public enum Role {
    ADMIN("ADMIN"),
    CUSTOMER("CUSTOMER");

    private final String envPrefix;

    Role(String envPrefix) {
        this.envPrefix = envPrefix;
    }

    String emailVariable() {
        return envPrefix + "_EMAIL";
    }

    String passwordVariable() {
        return envPrefix + "_PASSWORD";
    }
}
