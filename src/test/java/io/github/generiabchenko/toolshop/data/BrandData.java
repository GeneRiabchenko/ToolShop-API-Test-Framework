package io.github.generiabchenko.toolshop.data;

import io.github.generiabchenko.toolshop.models.BrandRequest;
import net.datafaker.Faker;

import java.util.Locale;
import java.util.UUID;

/** Generates unique brands so repeated and parallel runs do not conflict. */
public final class BrandData {

    private static final Faker FAKER = new Faker(Locale.ENGLISH);

    private BrandData() {
    }

    public static BrandRequest uniqueBrand() {
        String name = FAKER.company().name() + " " + suffix();
        return new BrandRequest(name, toSlug(name));
    }

    public static String uniqueSlug() {
        return "brand-" + suffix();
    }

    /** A name of exactly the given length, unique when it is long enough to hold the suffix. */
    public static String nameOfLength(int length) {
        return ofLength(length, 'n');
    }

    /** A valid slug of exactly the given length, unique when it is long enough to hold the suffix. */
    public static String slugOfLength(int length) {
        return ofLength(length, 's');
    }

    private static String ofLength(int length, char filler) {
        String unique = suffix();
        if (length <= unique.length()) {
            // too short for a unique suffix: random letters and digits, collisions are possible
            return FAKER.regexify("[a-z0-9]{" + length + "}");
        }
        return unique + String.valueOf(filler).repeat(length - unique.length());
    }

    /** "Acme Tools 1a2b3c" -> "acme-tools-1a2b3c" */
    public static String toSlug(String name) {
        return name.toLowerCase(Locale.ROOT)
            .replaceAll("[^a-z0-9]+", "-")
            .replaceAll("(^-|-$)", "");
    }

    private static String suffix() {
        return UUID.randomUUID().toString().substring(0, 8);
    }
}
