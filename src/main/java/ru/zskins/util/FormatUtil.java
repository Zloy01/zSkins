package ru.zskins.util;

import java.util.Locale;

public final class FormatUtil {
    private FormatUtil() {
    }

    public static String normalize(String value) {
        if (value == null) {
            return "";
        }

        return value.toLowerCase(Locale.ROOT).replace(" ", "");
    }

    public static String humanReadableByteCount(long bytes) {
        if (bytes < 1024L) {
            return bytes + " B";
        }

        int exp = (int) (Math.log(bytes) / Math.log(1024.0));
        exp = Math.max(1, Math.min(exp, 6));
        char prefix = "KMGTPE".charAt(exp - 1);
        return String.format(Locale.ROOT, "%.1f %sB", (double) bytes / Math.pow(1024.0, exp), prefix);
    }
}
