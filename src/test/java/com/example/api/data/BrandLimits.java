package com.example.api.data;

import java.util.stream.IntStream;

/**
 * Length limits of brand fields and their boundary values.
 * Both name and slug accept 1..120 characters on POST, PUT and PATCH.
 */
public final class BrandLimits {

    public static final int MIN_LENGTH = 1;
    public static final int MAX_LENGTH = 120;

    private BrandLimits() {
    }

    /** Boundary values inside the range: min, min + 1, max - 1, max. */
    public static IntStream validLengths() {
        return IntStream.of(MIN_LENGTH, MIN_LENGTH + 1, MAX_LENGTH - 1, MAX_LENGTH);
    }

    /** Short values may already be taken on a shared server, because a unique suffix does not fit in them. */
    public static boolean mayCollide(int length) {
        return length <= 8;
    }

    public static String tooLongMessage(String field) {
        return "The " + field + " field must not be greater than " + MAX_LENGTH + " characters.";
    }
}
