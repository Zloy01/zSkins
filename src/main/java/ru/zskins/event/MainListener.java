package ru.zskins.event;

import ru.zskins.Main;
import ru.zskins.manager.FavoritesManager;
import ru.zskins.manager.SelectedSkinsManager;
import ru.zskins.manager.SkinManager;
import ru.zskins.type.MenuType;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;

public final class MainListener implements Listener {
    private final Main plugin;
    private final FavoritesManager favoritesManager;
    private final SkinManager skinManager;
    private final SelectedSkinsManager selectedSkinsManager;

    public MainListener(Main plugin, FavoritesManager favoritesManager, SkinManager skinManager,
                          SelectedSkinsManager selectedSkinsManager) {
        this.plugin = plugin;
        this.favoritesManager = favoritesManager;
        this.skinManager = skinManager;
        this.selectedSkinsManager = selectedSkinsManager;
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void onJoin(PlayerJoinEvent event) {
        Player player = event.getPlayer();
        this.selectedSkinsManager.addPlayer(player);
        this.skinManager.getSkinAsync(player.getName(), 3);
        this.favoritesManager.preloadFavorites(player);
        if (this.plugin.SESSION_AGNOSTIC_SKINS) {
            String selectedSkin = this.selectedSkinsManager.getSelectedSkin(player);
            this.skinManager.setSkinFromName(player,
                    selectedSkin.isEmpty() ? player.getName() : selectedSkin, false);
        } else {
            this.skinManager.setCurrentSkin(player, player.getName());
        }
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        Player player = event.getPlayer();
        this.plugin.menu.setCurrentMenuType(player, MenuType.MAIN);
        this.plugin.menu.setCurrentPage(player, 1);
        this.skinManager.clearCurrentSkin(player);
    }
}
