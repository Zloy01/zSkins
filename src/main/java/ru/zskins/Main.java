package ru.zskins;

import java.util.logging.Level;

import org.bukkit.command.PluginCommand;
import org.bukkit.plugin.java.JavaPlugin;

import ru.zskins.command.SkinCommand;
import ru.zskins.command.SkinCommandTabCompleter;
import ru.zskins.event.MainListener;
import ru.zskins.manager.CacheManager;
import ru.zskins.manager.FavoritesManager;
import ru.zskins.manager.InputManager;
import ru.zskins.manager.MessageManager;
import ru.zskins.manager.SelectedSkinsManager;
import ru.zskins.manager.SkinManager;
import ru.zskins.menu.Menu;

public final class Main extends JavaPlugin {
    private static Main instance;

    public SkinManager skinManager;
    public FavoritesManager favoritesManager;
    public SelectedSkinsManager selectedSkinsManager;
    public Menu menu;
    public CacheManager cacheManager;
    public InputManager inputManager;
    public MessageManager messageManager;
    public boolean PLAYER_FEEDBACK;
    public boolean DEBUG;
    public boolean SESSION_AGNOSTIC_SKINS;
    public boolean PERSISTENT_CACHE;
    public int RETRY_DELAY;
    public long CACHE_EXPIRY;

    public static Main getInstance() {
        return instance;
    }

    @Override
    public void onEnable() {
        instance = this;
        try {
            this.init();
        } catch (Exception e) {
            this.getLogger().log(Level.SEVERE, "Could not enable zSkins", e);
            this.getServer().getPluginManager().disablePlugin(this);
            return;
        }
        this.getLogger().info("zSkins was enabled!");
    }

    @Override
    public void onDisable() {
        if (this.cacheManager != null) {
            this.cacheManager.cleanupCache(false);
        }
        this.getLogger().info("zSkins was disabled, goodbye!");
    }

    private void init() {
        this.saveDefaultConfig();
        this.reloadConfig();

        this.PLAYER_FEEDBACK = this.getConfig().getBoolean("player-feedback", true);
        this.DEBUG = this.getConfig().getBoolean("debug", false);
        this.SESSION_AGNOSTIC_SKINS = this.getConfig().getBoolean("session-agnostic-skins", true);
        this.PERSISTENT_CACHE = this.getConfig().getBoolean("persistent-cache", true);
        this.RETRY_DELAY = this.getConfig().getInt("retry-delay", 2000);
        this.CACHE_EXPIRY = this.getConfig().getLong("cache-expiry-ms", 86400000L);

        this.messageManager = new MessageManager(this);
        this.cacheManager = new CacheManager(this, this.getDataFolder().toPath().resolve("cache.json"));
        this.skinManager = new SkinManager(this, this.messageManager);
        this.selectedSkinsManager = new SelectedSkinsManager(this, this.skinManager);
        this.favoritesManager = new FavoritesManager(this, this.skinManager, this.cacheManager, this.messageManager);
        this.inputManager = new InputManager(this);
        this.menu = new Menu(this, this.favoritesManager, this.skinManager, this.messageManager);

        PluginCommand skinCommand = this.getCommand("skin");
        if (skinCommand == null) {
            throw new IllegalStateException("The skin command is missing from plugin.yml");
        }

        skinCommand.setExecutor(new SkinCommand(this, this.favoritesManager, this.skinManager, this.messageManager));
        skinCommand.setTabCompleter(new SkinCommandTabCompleter(this, this.favoritesManager, this.skinManager));

        this.getServer().getPluginManager().registerEvents(
                new MainListener(this, this.favoritesManager, this.skinManager, this.selectedSkinsManager), this);
        this.getServer().getPluginManager().registerEvents(this.menu, this);
        this.getServer().getPluginManager().registerEvents(this.inputManager, this);

        this.selectedSkinsManager.preloadSelectedSkins();
    }
}
