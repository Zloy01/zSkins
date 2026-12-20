package ru.zskins.manager;

import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

import ru.zskins.Main;
import ru.zskins.util.FormatUtil;

public final class SelectedSkinsManager {
    private final Main plugin;
    private final SkinManager skinManager;
    private final File file;
    private FileConfiguration config;

    public SelectedSkinsManager(Main plugin, SkinManager skinManager) {
        this.plugin = plugin;
        this.skinManager = skinManager;
        this.file = new File(plugin.getDataFolder(), "skins.yml");
        this.loadFile();
    }

    private void loadFile() {
        if (!this.file.exists()) {
            this.plugin.saveResource("skins.yml", false);
        }
        this.config = YamlConfiguration.loadConfiguration(this.file);
    }

    public void saveFile() {
        try {
            this.config.save(this.file);
        } catch (IOException e) {
            this.plugin.getLogger().severe("Could not save skins.yml: " + e.getMessage());
        }
    }

    public void addPlayer(@NotNull Player player) {
        String uuid = player.getUniqueId().toString();
        if (!this.config.contains("players." + uuid)) {
            this.config.set("players." + uuid, player.getName().toLowerCase(Locale.ROOT));
            this.saveFile();
        }
    }

    public List<String> getAllSelectedSkins() {
        List<String> selectedSkins = new ArrayList<>();
        ConfigurationSection players = this.config.getConfigurationSection("players");
        if (players != null) {
            for (String uuid : players.getKeys(false)) {
                String skin = this.config.getString("players." + uuid);
                if (skin != null && !skin.isEmpty()) {
                    selectedSkins.add(skin);
                }
            }
        }

        return selectedSkins;
    }

    public String getSelectedSkin(@NotNull Player player) {
        String selectedSkin = this.config.getString("players." + player.getUniqueId());
        return selectedSkin == null ? "" : selectedSkin;
    }

    public void setSelectedSkin(@NotNull Player player, @NotNull String skinName) {
        this.config.set("players." + player.getUniqueId(), FormatUtil.normalize(skinName));
        this.saveFile();
    }

    public void preloadSelectedSkins() {
        List<String> selectedSkins = this.getAllSelectedSkins();
        if (this.plugin.DEBUG) {
            this.plugin.getLogger().info("Loading " + selectedSkins.size() + " selected skin(s)");
        }

        for (String skinName : selectedSkins) {
            this.skinManager.getSkinAsync(skinName, 3);
        }
    }
}
