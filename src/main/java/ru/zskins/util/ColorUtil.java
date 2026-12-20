package ru.zskins.util;

import java.util.regex.Pattern;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;

public final class ColorUtil {
    private static final LegacyComponentSerializer SERIALIZER = LegacyComponentSerializer.legacySection();
    private static final Pattern AMPERSAND_COLOR = Pattern.compile("&([0-9A-FK-ORa-fk-or])");

    private ColorUtil() {
    }

    /**
     * Converts both legacy color formats to an Adventure component.
     * Ampersand codes are normalized to section codes before deserialization.
     */
    public static Component colorize(String message) {
        if (message == null || message.isEmpty()) {
            return Component.empty();
        }
        String normalized = AMPERSAND_COLOR.matcher(message).replaceAll("§$1");
        String[] lines = normalized.split("\n", -1);
        Component result = Component.empty();
        for (int i = 0; i < lines.length; i++) {
            if (i > 0) {
                result = result.append(Component.newline());
            }
            result = result.append(SERIALIZER.deserialize(lines[i]));
        }
        return result;
    }
}
