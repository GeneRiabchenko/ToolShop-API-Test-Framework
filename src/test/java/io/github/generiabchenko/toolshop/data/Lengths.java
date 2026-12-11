package io.github.generiabchenko.toolshop.data;

import java.util.UUID;
import java.util.stream.IntStream;

/**
 * Boundary value analysis for string length limits.
 * For a range [min, max] the values inside are min, min + 1, max - 1, max
 * and the values outside are min - 1 (when min > 0) and max + 1.
 */
public record Lengths(int min, int max) {

    /** Length of the random part of {@link #text(int)}; shorter values are not unique. */
    private static final int UNIQUE_LENGTH = 8;

    public static Lengths of(int min, int max) {
        return new Lengths(min, max);
    }

    /** An optional field: empty is allowed, only the maximum is limited. */
    public static Lengths upTo(int max) {
        return new Lengths(0, max);
    }

    public IntStream valid() {
        return IntStream.of(min, min + 1, max - 1, max).filter(n -> n >= 1).distinct();
    }

    public IntStream invalid() {
        return min > 0 ? IntStream.of(min - 1, max + 1) : IntStream.of(max + 1);
    }

    /** A string of exactly the given length, unique when it is long enough to hold a suffix. */
    public static String text(int length) {
        return text(length, 'a');
    }

    public static String text(int length, char filler) {
        String unique = UUID.randomUUID().toString().replace("-", "").substring(0, UNIQUE_LENGTH);
        if (length <= unique.length()) {
            return unique.substring(0, length);
        }
        return unique + String.valueOf(filler).repeat(length - unique.length());
    }

    /** A value this short has no room for a unique suffix, so it may already be taken on a shared server. */
    public static boolean mayCollide(int length) {
        return length <= UNIQUE_LENGTH;
    }

    public static String tooLong(String field, int max) {
        return "The " + field.replace('_', ' ') + " field must not be greater than " + max + " characters.";
    }
}
