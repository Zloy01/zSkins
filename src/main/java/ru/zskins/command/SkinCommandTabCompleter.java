package ru.zskins.command;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import org.bukkit.Bukkit;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;
import org.bukkit.util.StringUtil;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import ru.zskins.Main;
import ru.zskins.manager.FavoritesManager;
import ru.zskins.manager.SkinManager;

public final class SkinCommandTabCompleter implements TabCompleter {
    private final Main plugin;
    private final FavoritesManager favoritesManager;
    private final SkinManager skinManager;

    public SkinCommandTabCompleter(Main plugin, FavoritesManager favoritesManager, SkinManager skinManager) {
        this.plugin = plugin;
        this.favoritesManager = favoritesManager;
        this.skinManager = skinManager;
    }

    @Override
    @Nullable
    public List<String> onTabComplete(@NotNull CommandSender sender, @NotNull Command command, @NotNull String alias, @NotNull String[] args) {
        if (args.length == 0) {
            return List.of();
        }

        List<String> completions = new ArrayList<>();
        if (args.length == 1) {
            completions.addAll(List.of("set", "default", "help", "favorites", "random", "settings", "cache", "update"));
        } else if (args.length == 2) {
            switch (args[0].toLowerCase(Locale.ROOT)) {
                case "set" -> {
                    completions.addAll(this.getOnlinePlayerNames());
                    if (sender instanceof Player player) {
                        completions.addAll(this.favoritesManager.getFavorites(player));
                    }
                }
                case "random", "default", "update" -> completions.addAll(this.getOnlinePlayerNames());
                case "favorites" -> completions.addAll(List.of("add", "remove"));
                case "cache" -> completions.addAll(List.of("clear", "remove", "info"));
                default -> {
                }
            }
        } else if (args.length == 3) {
            if (args[0].equalsIgnoreCase("set")) {
                completions.addAll(this.getOnlinePlayerNames());
            } else if (args[0].equalsIgnoreCase("favorites") && sender instanceof Player player) {
                if (args[1].equalsIgnoreCase("add")) {
                    String currentSkin = this.skinManager.getCurrentSkin(player);
                    if (currentSkin != null && !this.favoritesManager.isFavorite(player, currentSkin)) {
                        completions.add(currentSkin);
                    }
                } else if (args[1].equalsIgnoreCase("remove")) {
                    completions.addAll(this.favoritesManager.getFavorites(player));
                }
            } else if (args[0].equalsIgnoreCase("cache") && args[1].equalsIgnoreCase("remove")) {
                completions.addAll(this.plugin.cacheManager.getCachedSkins());
            }
        }

        return StringUtil.copyPartialMatches(args[args.length - 1], completions, new ArrayList<>());
    }

    private List<String> getOnlinePlayerNames() {
        return Bukkit.getOnlinePlayers().stream().map(Player::getName).toList();
    }
}
