package ru.zskins.command;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

import org.bukkit.command.CommandSender;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.event.ClickEvent;
import net.kyori.adventure.text.event.HoverEvent;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import ru.zskins.manager.MessageManager;
import ru.zskins.util.ColorUtil;

public final class HelpMessage {
    private final Map<Integer, Map<String, Component>> pages = new LinkedHashMap<>();
    private final List<Component> lines = new ArrayList<>();
    private final MessageManager messageManager;
    private boolean flatHelp;

    public HelpMessage(MessageManager messageManager) {
        this.messageManager = messageManager;
        this.loadHelp();
    }

    private void loadHelp() {
        Object help = this.messageManager.getValue("help");
        if (help instanceof List<?> list) {
            this.flatHelp = true;
            this.loadLines(list);
            return;
        }

        if (help instanceof String text) {
            this.flatHelp = true;
            this.loadLines(List.of(text));
            return;
        }

        this.loadPages();
    }

    private void loadLines(List<?> values) {
        for (Object value : values) {
            if (!(value instanceof String text)) {
                continue;
            }

            String normalized = text.replace("\r\n", "\n").replace('\r', '\n');
            for (String line : normalized.split("\n", -1)) {
                this.lines.add(this.messageManager.translateText(line));
            }
        }
    }

    public boolean isFlat() {
        return this.flatHelp;
    }

    private void loadPages() {
        ConfigurationSection pagesSection = this.messageManager.getSection("help.pages");
        if (pagesSection == null) {
            this.loadLegacyPages();
            return;
        }

        Map<Integer, ConfigurationSection> sortedPages = new TreeMap<>();
        for (String pageKey : pagesSection.getKeys(false)) {
            ConfigurationSection pageSection = pagesSection.getConfigurationSection(pageKey);
            if (pageSection == null) {
                continue;
            }

            try {
                sortedPages.put(Integer.parseInt(pageKey), pageSection);
            } catch (NumberFormatException ignored) {
                // Ignore non-numeric page keys.
            }
        }

        for (Map.Entry<Integer, ConfigurationSection> pageEntry : sortedPages.entrySet()) {
            Map<String, Component> entries = new LinkedHashMap<>();
            ConfigurationSection entriesSection = pageEntry.getValue();
            for (String command : entriesSection.getKeys(false)) {
                String description = entriesSection.getString(command);
                if (description != null) {
                    entries.put(command, this.messageManager.translateText(description));
                }
            }

            if (!entries.isEmpty()) {
                this.pages.put(pageEntry.getKey(), entries);
            }
        }
    }

    private void loadLegacyPages() {
        Map<String, Component> page1 = new LinkedHashMap<>();
        page1.put("/skin", this.messageManager.translate("messages./skin-description"));
        page1.put("/skin set <skinName>", this.messageManager.translate("messages./skin-set-description"));
        page1.put("/skin set <skinName> <targetName>", this.messageManager.translate("messages./skin-set-target-description"));
        page1.put("/skin default", this.messageManager.translate("messages./skin-default-description"));
        page1.put("/skin default <targetName>", this.messageManager.translate("messages./skin-default-target-description"));
        this.pages.put(1, page1);

        Map<String, Component> page2 = new LinkedHashMap<>();
        page2.put("/skin random", this.messageManager.translate("messages./skin-random-description"));
        page2.put("/skin random <targetName>", this.messageManager.translate("messages./skin-random-target-description"));
        page2.put("/skin favorites add <skinName>", this.messageManager.translate("messages./skin-favorites-add-description"));
        page2.put("/skin favorites remove <skinName>", this.messageManager.translate("messages./skin-favorites-remove-description"));
        page2.put("/skin settings", this.messageManager.translate("messages./skin-settings-description"));
        this.pages.put(2, page2);

        Map<String, Component> page3 = new LinkedHashMap<>();
        page3.put("/skin cache clear", this.messageManager.translate("messages./skin-cache-clear-description"));
        page3.put("/skin cache remove <skinName>", this.messageManager.translate("messages./skin-cache-remove-description"));
        page3.put("/skin cache info", this.messageManager.translate("messages./skin-cache-info-description"));
        page3.put("/skin update", this.messageManager.translate("messages./skin-update-description"));
        page3.put("/skin update <targetName>", this.messageManager.translate("messages./skin-update-target-description"));
        this.pages.put(3, page3);
    }

    public void sendHelp(@NotNull CommandSender sender, int page) {
        if (this.flatHelp) {
            for (Component line : this.lines) {
                if (sender instanceof Player) {
                    sender.sendMessage(line);
                } else {
                    sender.sendMessage(PlainTextComponentSerializer.plainText().serialize(line));
                }
            }
            return;
        }

        Map<String, Component> entries = this.pages.get(page);
        if (entries == null) {
            sender.sendMessage(this.messageManager.translate("messages.invalid-help-page"));
            return;
        }

        sender.sendMessage(this.messageManager.translate("messages.help-header"));
        if (!(sender instanceof Player player)) {
            sender.sendMessage(" ");
            entries.forEach((command, description) -> sender.sendMessage(command + " - "
                + PlainTextComponentSerializer.plainText().serialize(description)));
            return;
        }

        sender.sendMessage(this.messageManager.translate("messages.hover-commands"));
        sender.sendMessage(Component.text(" "));
        for (Map.Entry<String, Component> entry : entries.entrySet()) {
            String command = entry.getKey();
            String suggestion = command.split("<", 2)[0].trim();
            Component line = ColorUtil.colorize("&7" + command)
                .clickEvent(ClickEvent.suggestCommand(suggestion))
                .hoverEvent(HoverEvent.showText(entry.getValue()));
            player.sendMessage(line);
        }

        net.kyori.adventure.text.TextComponent.Builder navigation = Component.text().append(Component.text("\n"));
        if (page > 1) {
            navigation.append(ColorUtil.colorize("&7&l←")
                .clickEvent(ClickEvent.runCommand("/skin help " + (page - 1)))
                .hoverEvent(HoverEvent.showText(this.messageManager.translate("messages.go-to-page",
                        Map.of("ph1", String.valueOf(page - 1))))));
        }

        navigation.append(Component.text(" "));
        navigation.append(this.messageManager.translate("messages.help-page",
                Map.of("ph1", String.valueOf(page), "ph2", String.valueOf(this.pages.size()))));
        navigation.append(Component.text(" "));
        if (page < this.pages.size()) {
            navigation.append(ColorUtil.colorize("&7&l→")
                .clickEvent(ClickEvent.runCommand("/skin help " + (page + 1)))
                .hoverEvent(HoverEvent.showText(this.messageManager.translate("messages.go-to-page",
                        Map.of("ph1", String.valueOf(page + 1))))));
        }

        player.sendMessage(navigation.build());
    }
}
