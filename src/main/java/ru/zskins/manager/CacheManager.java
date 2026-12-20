package ru.zskins.manager;

import java.io.BufferedReader;
import java.io.BufferedWriter;
import java.io.IOException;
import java.lang.reflect.Type;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

import org.bukkit.Bukkit;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.reflect.TypeToken;

import ru.zskins.Main;
import ru.zskins.SkinData;
import ru.zskins.util.FormatUtil;

public final class CacheManager {
    private final Main plugin;
    private final Path cacheFile;
    private final Map<String, SkinData> cache = new ConcurrentHashMap<>();
    private final Gson gson = new GsonBuilder().setPrettyPrinting().create();
    private final long expiryMs;

    public CacheManager(Main plugin, Path cacheFile) {
        this.plugin = plugin;
        this.cacheFile = cacheFile;
        this.expiryMs = plugin.CACHE_EXPIRY;
        if (plugin.PERSISTENT_CACHE) {
            this.loadCache();
        }

        Bukkit.getScheduler().runTaskTimerAsynchronously(plugin, () -> this.cleanupCache(true), 12000L, 12000L);
    }

    private void loadCache() {
        if (!Files.exists(this.cacheFile)) {
            return;
        }

        Type type = new TypeToken<Map<String, SkinData>>() { }.getType();
        try (BufferedReader reader = Files.newBufferedReader(this.cacheFile)) {
            Map<String, SkinData> loaded = this.gson.fromJson(reader, type);
            if (loaded != null) {
                loaded.forEach((name, data) -> {
                    if (name != null && data != null) {
                        this.cache.put(FormatUtil.normalize(name), data);
                    }
                });
            }
        } catch (IOException | RuntimeException e) {
            this.plugin.getLogger().warning("Failed to load cache: " + e.getMessage());
        }
    }

    public synchronized void saveCache() {
        if (!this.plugin.PERSISTENT_CACHE) {
            return;
        }

        try {
            Files.createDirectories(this.cacheFile.getParent());
            try (BufferedWriter writer = Files.newBufferedWriter(this.cacheFile)) {
                this.gson.toJson(this.cache, writer);
            }
        } catch (IOException | RuntimeException e) {
            this.plugin.getLogger().warning("Failed to save cache.json: " + e.getMessage());
        }
    }

    private void saveAsync() {
        if (!this.plugin.PERSISTENT_CACHE || !this.plugin.isEnabled()) {
            return;
        }

        try {
            Bukkit.getScheduler().runTaskAsynchronously(this.plugin, this::saveCache);
        } catch (RuntimeException e) {
            if (this.plugin.DEBUG) {
                this.plugin.getLogger().warning("Could not schedule cache save: " + e.getMessage());
            }
        }
    }

    public SkinData getSkin(String skinName) {
        String key = FormatUtil.normalize(skinName);
        SkinData skinData = this.cache.get(key);
        if (skinData == null) {
            return null;
        }

        if (skinData.isDirty(this.expiryMs)) {
            this.cache.remove(key, skinData);
            if (this.plugin.DEBUG) {
                this.plugin.getLogger().info("SkinData expired for '" + key + "'");
            }
            return null;
        }
        return skinData;
    }

    public boolean addSkin(SkinData skinData) {
        String key = FormatUtil.normalize(skinData.getUsername());
        boolean cached = this.cache.containsKey(key);
        this.cache.put(key, skinData);
        this.saveAsync();
        return !cached;
    }

    public boolean removeSkin(String skinName) {
        boolean cached = this.cache.remove(FormatUtil.normalize(skinName)) != null;
        this.saveAsync();
        return cached;
    }

    public void cleanupCache(boolean async) {
        if (this.plugin.DEBUG) {
            this.plugin.getLogger().info("Performing cache cleanup " + (async ? "(async)" : "(sync)"));
        }

        this.cache.entrySet().removeIf(entry -> entry.getValue() == null || entry.getValue().isDirty(this.expiryMs));
        if (async) {
            this.saveAsync();
        } else {
            this.saveCache();
        }
    }

    public void clearCache() {
        this.cache.clear();
        this.saveAsync();
    }

    public int getTotalSkinsCachedAmount() {
        return this.cache.size();
    }

    public List<String> getCachedSkins() {
        return List.copyOf(this.cache.keySet());
    }

    public String getCacheSize() {
        if (!this.plugin.PERSISTENT_CACHE || !Files.exists(this.cacheFile)) {
            return "0 B";
        }

        try {
            return FormatUtil.humanReadableByteCount(Files.size(this.cacheFile));
        } catch (IOException e) {
            if (this.plugin.DEBUG) {
                this.plugin.getLogger().warning("Failed to get cache size: " + e.getMessage());
            }
            return "Unknown";
        }
    }

    public boolean hasSkin(String skinName) {
        return this.getSkin(skinName) != null;
    }
}
