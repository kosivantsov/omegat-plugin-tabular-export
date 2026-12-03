package org.truetranslation.omegat.tabularexport.core;

import java.util.regex.Pattern;

public final class FilenameUtils {
    private static final Pattern UNSAFE = Pattern.compile("[\\\\/:*?\"<>|\\p{Cntrl}]");
    private static final Pattern RESERVED = Pattern.compile("(?i)^(con|prn|aux|nul|com[1-9]|lpt[1-9])(\\..*)?$");

    private FilenameUtils() {
    }

    /** Replaces characters that are unsafe on common file systems. Returns an empty string if nothing usable remains. */
    public static String sanitize(String name) {
        if (name == null) return "";
        String s = UNSAFE.matcher(name).replaceAll("_").trim();
        while (s.endsWith(".") || s.endsWith(" ")) {
            s = s.substring(0, s.length() - 1);
        }
        if (s.isEmpty()) return "";
        if (RESERVED.matcher(s).matches()) s = "_" + s;
        return s;
    }
}
