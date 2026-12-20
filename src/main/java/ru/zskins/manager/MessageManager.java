package ru.zskins.manager;

import java.util.Map;

import net.kyori.adventure.text.Component;
import org.bukkit.configuration.ConfigurationSection;
import ru.zskins.Main;
import ru.zskins.util.ColorUtil;

public final class MessageManager {
    private final Main plugin;

    public MessageManager(Main plugin) {
        this.plugin = plugin;
    }

    public Component translate(String key, Map<String, String> placeholders) {
        String message = this.plugin.getConfig().getString(key);
        if (message == null) {
            message = key;
        }
        return this.translateText(message, placeholders);
    }

    public Component translate(String key) {
        return this.translate(key, Map.of());
    }

    public Component translateText(String text, Map<String, String> placeholders) {
        String message = text == null ? "" : text.replace("\r\n", "\n").replace('\r', '\n');
        for (Map.Entry<String, String> entry : placeholders.entrySet()) {
            String value = entry.getValue();
            if (value != null) {
                message = message.replace("%" + entry.getKey() + "%", value);
            }
        }
        return ColorUtil.colorize(message);
    }

    public Component translateText(String text) {
        return this.translateText(text, Map.of());
    }

    public Object getValue(String path) {
        return this.plugin.getConfig().get(path);
    }

    public ConfigurationSection getSection(String path) {
        return this.plugin.getConfig().getConfigurationSection(path);
    }
}
