package com.martecyber.ares.common;

import java.util.Collection;
import java.util.Locale;
import java.util.regex.Pattern;

/** Shape of the codes that identify resources in paths (docs/API_CONVENTIONS.md, section 2). */
public final class EntityCodes {

    private static final Pattern PROJECT_SUFFIX = Pattern.compile("[A-Z0-9_-]+");
    private static final Pattern DIGITS = Pattern.compile("[0-9]+");

    private EntityCodes() {}

    /** The organization part every code of that organization starts with. */
    public static String orgPrefix(String slug) {
        return slug == null ? "ORG" : slug.toUpperCase(Locale.ROOT);
    }

    /** Accepts a user-provided project code, either complete or just the part after the organization. */
    public static String projectCode(String requested, String slug) {
        String prefix = orgPrefix(slug) + "-";
        String code = requested.trim().toUpperCase(Locale.ROOT);
        String suffix = code.startsWith(prefix) ? code.substring(prefix.length()) : code;
        if (!PROJECT_SUFFIX.matcher(suffix).matches() || DIGITS.matcher(suffix).matches() || suffix.equals("NEW")) {
            throw new IllegalArgumentException("Project code may only use letters, digits, '-' and '_', "
                + "and cannot be only digits or 'new'");
        }
        return prefix + suffix;
    }

    /** One more than the highest number that directly follows {@code prefix} among {@code codes}. */
    public static long nextNumber(String prefix, Collection<String> codes) {
        long max = 0;
        for (String code : codes) {
            if (code == null || !code.startsWith(prefix)) continue;
            String rest = code.substring(prefix.length());
            if (DIGITS.matcher(rest).matches()) max = Math.max(max, Long.parseLong(rest));
        }
        return max + 1;
    }
}
