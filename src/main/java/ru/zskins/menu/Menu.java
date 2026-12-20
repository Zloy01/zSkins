package ru.zskins.menu;

import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import org.bukkit.Bukkit;
import org.bukkit.Sound;
import org.bukkit.entity.HumanEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryCloseEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.jetbrains.annotations.NotNull;

import ru.zskins.Main;
import ru.zskins.item.Items;
import ru.zskins.manager.FavoritesManager;
import ru.zskins.manager.MessageManager;
import ru.zskins.manager.SkinManager;
import ru.zskins.type.InputType;
import ru.zskins.type.MenuType;

public final class Menu implements Listener {
    private static final int FAVORITES_PER_PAGE = 27;

    private final Main plugin;
    private final FavoritesManager favoritesManager;
    private final SkinManager skinManager;
    private final MessageManager messageManager;
    private final Set<Inventory> menuInventories = new HashSet<>();
    private final Map<UUID, MenuType> currentMenuTypes = new HashMap<>();
    private final Map<UUID, Integer> currentPages = new HashMap<>();

    public Menu(Main plugin, FavoritesManager favoritesManager, SkinManager skinManager, MessageManager messageManager) {
        this.plugin = plugin;
        this.favoritesManager = favoritesManager;
        this.skinManager = skinManager;
        this.messageManager = messageManager;
    }

    public void open(@NotNull Player player, int page) {
        int totalPages = this.totalPages(player);
        page = Math.max(1, Math.min(page, totalPages));
        this.setCurrentMenuType(player, MenuType.MAIN);
        this.setCurrentPage(player, page);

        List<String> favorites = this.favoritesManager.getFavorites(player);
        Inventory menu = Bukkit.createInventory(null, 45,
            this.messageManager.translate("menu.title-main",
                Map.of("ph1", String.valueOf(page), "ph2", String.valueOf(totalPages))));
        this.menuInventories.add(menu);

        int startIndex = (page - 1) * FAVORITES_PER_PAGE;
        int endIndex = Math.min(startIndex + FAVORITES_PER_PAGE, favorites.size());
        if (favorites.size() > 1) {
            menu.setItem(0, Items.randomSkin());
        }

        String currentSkin = this.skinManager.getCurrentSkin(player);
        if (currentSkin != null && !player.getName().equalsIgnoreCase(currentSkin)) {
            menu.setItem(2, Items.resetSkin());
        }

        menu.setItem(4, Items.changeSkin(player));
        menu.setItem(6, Items.manageFavorites());
        menu.setItem(8, Items.settings());
        if (page > 1) {
            menu.setItem(36, Items.previousPage());
        }

        if (endIndex < favorites.size()) {
            menu.setItem(44, Items.nextPage());
        }

        menu.setItem(40, Items.close());
        this.fillBackground(MenuType.MAIN, menu);

        for (int i = startIndex; i < endIndex; i++) {
            int slot = i - startIndex + 9;
            String skinName = favorites.get(i);
            Items.favoriteSkinHead(skinName).whenComplete((item, error) -> {
                if (error != null) {
                    if (this.plugin.DEBUG) {
                        this.plugin.getLogger().warning("Could not load favorite head '" + skinName + "': " + error.getMessage());
                    }
                    return;
                }

                if (item == null || !this.plugin.isEnabled()) {
                    return;
                }

                Bukkit.getScheduler().runTask(this.plugin, () -> {
                    if (this.menuInventories.contains(menu)) {
                        menu.setItem(slot, item);
                    }
                });
            });
        }
        player.openInventory(menu);
    }

    public void openSettings(@NotNull Player player) {
        this.setCurrentMenuType(player, MenuType.SETTINGS);
        Inventory menu = Bukkit.createInventory(null, 18, this.messageManager.translate("menu.title-settings"));
        this.menuInventories.add(menu);
        menu.setItem(3, Items.clearCache());
        menu.setItem(5, Items.removeSkinFromCache());
        menu.setItem(9, Items.back());
        menu.setItem(13, Items.close());
        this.fillBackground(MenuType.SETTINGS, menu);
        player.openInventory(menu);
    }

    @EventHandler
    public void onInventoryClick(InventoryClickEvent event) {
        HumanEntity humanEntity = event.getWhoClicked();
        if (!(humanEntity instanceof Player player) || !this.menuInventories.contains(event.getInventory())) {
            return;
        }

        event.setCancelled(true);
        if (!this.menuInventories.contains(event.getClickedInventory())) {
            return;
        }

        ItemStack clickedItem = event.getCurrentItem();
        String action = Items.getAction(clickedItem);
        if (action == null) {
            return;
        }

        player.playSound(player.getLocation(), Sound.UI_BUTTON_CLICK, 0.25f, 1.0f);

        switch (action) {
            case "change-skin" -> {
                if (event.isLeftClick()) {
                    this.plugin.inputManager.awaitInput(player, InputType.CHANGE_SKIN_SELF);
                } else if (event.isRightClick()) {
                    this.plugin.inputManager.awaitInput(player, InputType.CHANGE_SKIN_OTHER);
                }
            }

            case "manage-favorites" -> {
                if (event.isLeftClick()) {
                    this.plugin.inputManager.awaitInput(player, InputType.ADD_FAVORITE);
                } else if (event.isRightClick()) {
                    this.plugin.inputManager.awaitInput(player, InputType.REMOVE_FAVORITE);
                }
            }

            case "reset-skin" -> {
                if (event.isLeftClick()) {
                    this.skinManager.resetSkin(player, true);
                } else if (event.isRightClick()) {
                    this.plugin.inputManager.awaitInput(player, InputType.RESET_SKIN_OTHER);
                }
            }

            case "random-skin" -> {
                if (event.isLeftClick()) {
                    this.skinManager.applyRandomSkin(player, true);
                    player.closeInventory();
                } else if (event.isRightClick()) {
                    this.plugin.inputManager.awaitInput(player, InputType.RANDOM_SKIN_OTHER);
                }
            }

            case "favorite" -> this.handleFavoriteClick(player, clickedItem, event.isLeftClick(), event.isRightClick());

            case "previous-page" -> this.open(player, this.getCurrentPage(player) - 1);

            case "next-page" -> this.open(player, this.getCurrentPage(player) + 1);

            case "settings" -> this.openSettings(player);

            case "back" -> this.open(player, this.getCurrentPage(player));

            case "clear-cache" -> {
                this.skinManager.clearCache();
                player.sendMessage(this.messageManager.translate("messages.cache-cleared"));
                player.closeInventory();
            }

            case "remove-skin-from-cache" ->
                this.plugin.inputManager.awaitInput(player, InputType.REMOVE_SKIN_FROM_CACHE);

            case "close" -> player.closeInventory();

            default -> {
            }
        }
    }

    private void handleFavoriteClick(Player player, ItemStack item, boolean leftClick, boolean rightClick) {
        String skinName = Items.getSkinName(item);
        if (skinName == null) {
            return;
        }

        if (leftClick) {
            this.skinManager.setSkinFromName(player, skinName, true);
            player.closeInventory();
        } else if (rightClick) {
            this.favoritesManager.removeFavorite(player, skinName, true);
            this.open(player, this.getCurrentPage(player));
        }
    }

    @EventHandler
    public void onInventoryClose(InventoryCloseEvent event) {
        this.menuInventories.remove(event.getInventory());
    }

    @EventHandler
    public void onInventoryDrag(InventoryDragEvent event) {
        if (this.menuInventories.contains(event.getInventory())) {
            event.setCancelled(true);
        }
    }

    public MenuType getCurrentMenuType(@NotNull Player player) {
        return this.currentMenuTypes.getOrDefault(player.getUniqueId(), MenuType.MAIN);
    }

    public void setCurrentMenuType(@NotNull Player player, MenuType menuType) {
        this.currentMenuTypes.put(player.getUniqueId(), menuType);
    }

    public int getCurrentPage(@NotNull Player player) {
        return this.currentPages.getOrDefault(player.getUniqueId(), 1);
    }

    public void setCurrentPage(@NotNull Player player, int value) {
        this.currentPages.put(player.getUniqueId(), value);
    }

    public int totalPages(@NotNull Player player) {
        int favoritesSize = this.favoritesManager.getFavorites(player).size();
        return Math.max(1, (favoritesSize + FAVORITES_PER_PAGE - 1) / FAVORITES_PER_PAGE);
    }

    private void fillBackground(MenuType menuType, @NotNull Inventory inventory) {
        for (int slot = 0; slot < inventory.getSize(); slot++) {
            if (inventory.getItem(slot) != null) {
                continue;
            }

            if (menuType == MenuType.MAIN && slot >= 9 && slot < 36) {
                continue;
            }

            boolean mainActionSlot = menuType == MenuType.MAIN && slot < 9
                && (slot == 0 || slot == 2 || slot == 4 || slot == 6 || slot == 8);
            inventory.setItem(slot, mainActionSlot ? Items.backgroundBlack() : Items.backgroundGray());
        }
    }
}
