package ru.zskins.manager;

import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ThreadLocalRandom;

import org.bukkit.Bukkit;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

import ru.zskins.Main;
import ru.zskins.SkinData;
import ru.zskins.util.FormatUtil;

public final class FavoritesManager {
    private final Main plugin;
    private final SkinManager skinManager;
    private final CacheManager cacheManager;
    private final MessageManager messageManager;
    private final File file;
    private FileConfiguration config;

    public FavoritesManager(Main plugin, SkinManager skinManager, CacheManager cacheManager, MessageManager messageManager) {
        this.plugin = plugin;
        this.skinManager = skinManager;
        this.cacheManager = cacheManager;
        this.messageManager = messageManager;
        this.file = new File(plugin.getDataFolder(), "favorites.yml");
        this.loadFile();
    }

    private void loadFile() {
        if (!this.file.exists()) {
            this.plugin.saveResource("favorites.yml", false);
        }
        this.config = YamlConfiguration.loadConfiguration(this.file);
    }

    public synchronized void saveFile() {
        try {
            this.config.save(this.file);
        } catch (IOException e) {
            this.plugin.getLogger().severe("Could not save favorites.yml: " + e.getMessage());
        }
    }

    public List<String> getAllFavorites() {
        List<String> allFavorites = new ArrayList<>();
        ConfigurationSection players = this.config.getConfigurationSection("players");
        if (players != null) {
            for (String uuid : players.getKeys(false)) {
                allFavorites.addAll(this.config.getStringList("players." + uuid));
            }
        }
        return allFavorites;
    }

    public List<String> getFavorites(@NotNull Player player) {
        return new ArrayList<>(this.config.getStringList("players." + player.getUniqueId()));
    }

    public void addFavorite(@NotNull Player player, @NotNull String skinName, boolean playerFeedback) {
        String normalizedSkinName = FormatUtil.normalize(skinName);
        this.skinManager.getSkinAsync(normalizedSkinName, 3).whenComplete((SkinData skin, Throwable error) -> {
            if (!this.plugin.isEnabled()) {
                return;
            }

            Bukkit.getScheduler().runTask(this.plugin, () -> {
                if (!player.isOnline()) {
                    return;
                }

                if (error != null || skin == null) {
                    this.sendFeedback(player, playerFeedback, "messages.invalid-profile", Map.of("ph1", normalizedSkinName));
                    return;
                }

                List<String> favorites = this.getFavorites(player);
                if (favorites.contains(normalizedSkinName)) {
                    this.sendFeedback(player, playerFeedback, "messages.already-in-favorites", Map.of("ph1", normalizedSkinName));
                    return;
                }

                favorites.add(normalizedSkinName);
                this.config.set("players." + player.getUniqueId(), favorites);
                this.saveFile();
                this.sendFeedback(player, playerFeedback, "messages.added-to-favorites", Map.of("ph1", normalizedSkinName));
            });
        });
    }

    public void removeFavorite(@NotNull Player player, @NotNull String skinName, boolean playerFeedback) {
        String normalizedSkinName = FormatUtil.normalize(skinName);
        List<String> favorites = this.getFavorites(player);
        if (!favorites.contains(normalizedSkinName)) {
            this.sendFeedback(player, playerFeedback, "messages.not-in-favorites", Map.of("ph1", normalizedSkinName));
            return;
        }

        favorites.remove(normalizedSkinName);
        this.config.set("players." + player.getUniqueId(), favorites);
        this.saveFile();
        this.sendFeedback(player, playerFeedback, "messages.removed-from-favorites", Map.of("ph1", normalizedSkinName));
    }

    public String getRandomFavorite(@NotNull Player player) {
        List<String> favorites = this.getFavorites(player);
        if (favorites.size() < 2) {
            return "";
        }

        String currentSkin = this.skinManager.getCurrentSkin(player);
        List<String> candidates = favorites.stream()
            .filter(favorite -> currentSkin == null || !favorite.equalsIgnoreCase(currentSkin))
            .toList();
        if (candidates.isEmpty()) {
            return "";
        }

        return candidates.get(ThreadLocalRandom.current().nextInt(candidates.size()));
    }

    public void preloadAllFavorites() {
        List<String> favorites = this.getAllFavorites();
        if (this.plugin.DEBUG) {
            this.plugin.getLogger().info("Loading " + favorites.size() + " favorite(s)");
        }

        for (String skinName : favorites) {
            if (!this.cacheManager.hasSkin(skinName)) {
                this.skinManager.getSkinAsync(skinName, 5);
            }
        }
    }

    public void preloadFavorites(@NotNull Player player) {
        for (String skinName : this.getFavorites(player)) {
            if (!this.cacheManager.hasSkin(skinName)) {
                this.skinManager.getSkinAsync(skinName, 5);
            }
        }
    }

    public boolean isFavorite(@NotNull Player player, @NotNull String skinName) {
        String normalizedSkinName = FormatUtil.normalize(skinName);
        return this.getFavorites(player).stream().anyMatch(favorite -> favorite.equalsIgnoreCase(normalizedSkinName));
    }

    private void sendFeedback(Player player, boolean playerFeedback, String key, Map<String, String> placeholders) {
        if (this.plugin.PLAYER_FEEDBACK && playerFeedback && player.isOnline()) {
            player.sendMessage(this.messageManager.translate(key, placeholders));
        }
    }
}
