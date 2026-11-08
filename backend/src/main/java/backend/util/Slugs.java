package backend.util;

import java.text.Normalizer;
import java.util.Locale;

/** Turns display names into URL-safe slugs ("Home & Living" -> "home-living"). */
public final class Slugs {

    private static final int MAX_LENGTH = 80;

    private Slugs() {
    }

    /** @return lower-case slug of letters, digits and single dashes; empty if nothing usable remains */
    public static String slugify(String input) {
        if (input == null) {
            return "";
        }
        String ascii = Normalizer.normalize(input, Normalizer.Form.NFD).replaceAll("\\p{M}", "");
        String slug = ascii.toLowerCase(Locale.ROOT)
                .replaceAll("[^a-z0-9]+", "-")
                .replaceAll("(^-+|-+$)", "");
        return slug.length() > MAX_LENGTH ? slug.substring(0, MAX_LENGTH).replaceAll("-+$", "") : slug;
    }
}
