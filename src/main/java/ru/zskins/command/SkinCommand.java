package ru.zskins.command;

import java.util.Locale;
import java.util.Map;

import org.bukkit.Bukkit;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import ru.zskins.Main;
import ru.zskins.manager.FavoritesManager;
import ru.zskins.manager.MessageManager;
import ru.zskins.manager.SkinManager;
import ru.zskins.util.FormatUtil;

public final class SkinCommand implements CommandExecutor {
    private final Main plugin;
    private final FavoritesManager favoritesManager;
    private final SkinManager skinManager;
    private final MessageManager messageManager;
    private final HelpMessage helpMessage;

    public SkinCommand(Main plugin, FavoritesManager favoritesManager, SkinManager skinManager, MessageManager messageManager) {
        this.plugin = plugin;
        this.favoritesManager = favoritesManager;
        this.skinManager = skinManager;
        this.messageManager = messageManager;
        this.helpMessage = new HelpMessage(messageManager);
    }

    @Override
    public boolean onCommand(@NotNull CommandSender sender, @NotNull Command command, @NotNull String label, @NotNull String[] args) {
        if (!sender.hasPermission("zskins.command.skin")) {
            sender.sendMessage(this.messageManager.translate("messages.no-permission"));
            return true;
        }

        if (args.length == 0) {
            Player player = this.requirePlayer(sender);
            if (player != null) {
                this.plugin.menu.open(player, this.plugin.menu.getCurrentPage(player));
            }
            return true;
        }

        switch (args[0].toLowerCase(Locale.ROOT)) {
            case "set" -> this.handleSet(sender, args);
            case "random" -> this.handleRandom(sender, args);
            case "help" -> this.handleHelp(sender, args);
            case "default" -> this.handleDefault(sender, args);
            case "favorites" -> this.handleFavorites(sender, args);
            case "settings" -> this.handleSettings(sender, args);
            case "cache" -> this.handleCache(sender, args);
            case "update" -> this.handleUpdate(sender, args);
            default -> this.invalidUsage(sender);
        }

        return true;
    }

    private void handleSet(CommandSender sender, String[] args) {
        if (args.length == 2) {
            Player player = this.requirePlayer(sender);
            if (player != null) {
                this.skinManager.setSkinFromName(player, args[1], true);
            }
            return;
        }

        if (args.length == 3) {
            Player target = Bukkit.getPlayerExact(args[2]);
            if (target == null) {
                sender.sendMessage(this.messageManager.translate("messages.player-not-found", Map.of("ph1", args[2])));
                return;
            }
            this.skinManager.setSkinFromName(sender, target, args[1], true);
            return;
        }

        this.invalidUsage(sender);
    }

    private void handleRandom(CommandSender sender, String[] args) {
        if (args.length == 1) {
            Player player = this.requirePlayer(sender);
            if (player != null) {
                this.skinManager.applyRandomSkin(player, true);
            }
            return;
        }

        if (args.length == 2) {
            Player target = Bukkit.getPlayerExact(args[1]);
            if (target == null) {
                sender.sendMessage(this.messageManager.translate("messages.player-not-found", Map.of("ph1", args[1])));
                return;
            }

            this.skinManager.applyRandomSkin(sender, target, true);
            return;
        }

        this.invalidUsage(sender);
    }

    private void handleHelp(CommandSender sender, String[] args) {
        if (this.helpMessage.isFlat()) {
            if (args.length != 1) {
                this.invalidUsage(sender);
                return;
            }
            this.helpMessage.sendHelp(sender, 1);
            return;
        }

        if (args.length > 2) {
            this.invalidUsage(sender);
            return;
        }

        int page = 1;
        if (args.length == 2) {
            try {
                page = Integer.parseInt(args[1]);
            } catch (NumberFormatException e) {
                sender.sendMessage(this.messageManager.translate("messages.invalid-help-page"));
                return;
            }
        }

        this.helpMessage.sendHelp(sender, page);
    }

    private void handleDefault(CommandSender sender, String[] args) {
        if (args.length == 1) {
            Player player = this.requirePlayer(sender);
            if (player != null) {
                this.skinManager.resetSkin(player, true);
            }
            return;
        }

        if (args.length == 2) {
            Player target = Bukkit.getPlayerExact(args[1]);
            if (target == null) {
                sender.sendMessage(this.messageManager.translate("messages.player-not-found", Map.of("ph1", args[1])));
                return;
            }
            this.skinManager.resetSkin(sender, target, true);
            return;
        }

        this.invalidUsage(sender);
    }

    private void handleFavorites(CommandSender sender, String[] args) {
        if (args.length != 3 || (!args[1].equalsIgnoreCase("add") && !args[1].equalsIgnoreCase("remove"))) {
            this.invalidUsage(sender);
            return;
        }

        Player player = this.requirePlayer(sender);
        if (player == null) {
            return;
        }
        if (args[1].equalsIgnoreCase("add")) {
            this.favoritesManager.addFavorite(player, args[2], true);
        } else {
            this.favoritesManager.removeFavorite(player, args[2], true);
        }
    }

    private void handleSettings(CommandSender sender, String[] args) {
        if (args.length != 1) {
            this.invalidUsage(sender);
            return;
        }

        Player player = this.requirePlayer(sender);
        if (player != null) {
            this.plugin.menu.openSettings(player);
        }
    }

    private void handleCache(CommandSender sender, String[] args) {
        if (args.length == 2 && args[1].equalsIgnoreCase("clear")) {
            this.plugin.cacheManager.clearCache();
            sender.sendMessage(this.messageManager.translate("messages.cache-cleared"));
            return;
        }

        if (args.length == 2 && args[1].equalsIgnoreCase("info")) {
            sender.sendMessage(this.messageManager.translate("messages.cache-info-header"));
            sender.sendMessage(this.messageManager.translate("messages.total-skins-cached",
                    Map.of("ph1", String.valueOf(this.plugin.cacheManager.getTotalSkinsCachedAmount()))));
            sender.sendMessage(this.messageManager.translate("messages.cache-size",
                    Map.of("ph1", this.plugin.cacheManager.getCacheSize())));
            return;
        }

        if (args.length == 3 && args[1].equalsIgnoreCase("remove")) {
            String skinName = FormatUtil.normalize(args[2]);
            boolean wasCached = this.plugin.cacheManager.removeSkin(skinName);
            String key = wasCached ? "messages.skin-removed-from-cache" : "messages.not-cached";
            sender.sendMessage(this.messageManager.translate(key, Map.of("ph1", skinName)));
            return;
        }

        this.invalidUsage(sender);
    }

    private void handleUpdate(CommandSender sender, String[] args) {
        if (args.length > 2) {
            this.invalidUsage(sender);
            return;
        }

        final Player target;
        if (args.length == 1) {
            Player player = this.requirePlayer(sender);
            if (player == null) {
                return;
            }

            target = player;
        } else {
            target = Bukkit.getPlayerExact(args[1]);
            if (target == null) {
                sender.sendMessage(this.messageManager.translate("messages.player-not-found", Map.of("ph1", args[1])));
                return;
            }
        }

        String currentSkin = this.skinManager.getCurrentSkin(target);
        if (currentSkin == null || currentSkin.isEmpty()) {
            currentSkin = target.getName();
        }

        if (sender == target) {
            this.skinManager.setSkinFromName(target, currentSkin, true, 3, true);
        } else {
            this.skinManager.setSkinFromName(sender, target, currentSkin, true, 3, true);
        }
    }

    @Nullable
    private Player requirePlayer(CommandSender sender) {
        if (sender instanceof Player player) {
            return player;
        }

        sender.sendMessage(this.messageManager.translate("messages.player-only"));
        return null;
    }

    private void invalidUsage(CommandSender sender) {
        sender.sendMessage(this.messageManager.translate("messages.invalid-usage"));
    }
}
