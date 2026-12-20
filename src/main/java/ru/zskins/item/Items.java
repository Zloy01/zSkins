package ru.zskins.item;

import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;

import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.inventory.meta.SkullMeta;
import org.bukkit.persistence.PersistentDataType;
import org.jetbrains.annotations.Nullable;

import com.destroystokyo.paper.profile.PlayerProfile;
import com.destroystokyo.paper.profile.ProfileProperty;

import net.kyori.adventure.text.Component;
import ru.zskins.Main;
import ru.zskins.SkinData;
import ru.zskins.util.FormatUtil;

public final class Items {
    private static final String PAGE_SWITCH_BASE64 = "eyJ0ZXh0dXJlcyI6eyJTS0lOIjp7InVybCI6Imh0dHA6Ly90ZXh0dXJlcy5taW5lY3JhZnQubmV0L3RleHR1cmUvNDA4OWQwZTBjODhlNTI1MDAzOGU2NTlmNTA4ZWJkYTViNjVhNWJlMGJmYzQxMDNkMGUxMmZhYmE0MDE4ZDVjYiJ9fX0=";
    private static final String RANDOM_SKIN_BASE64 = "eyJ0ZXh0dXJlcyI6eyJTS0lOIjp7InVybCI6Imh0dHA6Ly90ZXh0dXJlcy5taW5lY3JhZnQubmV0L3RleHR1cmUvZDM0ZTA2M2NhZmI0NjdhNWM4ZGU0M2VjNzg2MTkzOTlmMzY5ZjRhNTI0MzRkYTgwMTdhOTgzY2RkOTI1MTZhMCJ9fX0=";
    private static final String RESET_SKIN_BASE64 = "eyJ0ZXh0dXJlcyI6eyJTS0lOIjp7InVybCI6Imh0dHA6Ly90ZXh0dXJlcy5taW5lY3JhZnQubmV0L3RleHR1cmUvY2U1YWQxMzU2N2EzY2E5NjgyYzUxMzliNzJlZjhiNTY0NTUxZjRmNGNjYzE4NGE5NDYwZDVkNTVkNzIwZmU2NiJ9fX0=";
    private static final String SETTINGS_BASE64 = "eyJ0ZXh0dXJlcyI6eyJTS0lOIjp7InVybCI6Imh0dHA6Ly90ZXh0dXJlcy5taW5lY3JhZnQubmV0L3RleHR1cmUvYWQyNzM3YThkMTlhYjA3OWNlZjdhODI0ZjE0OTcxNTVkYWE5MjVlOGMxYzZiN2E2Yzc1NjVlOGJlMzAzOWZhMCJ9fX0=";

    private Items() {
    }

    public static CompletableFuture<ItemStack> favoriteSkinHead(String name) {
        Main plugin = plugin();
        String normalizedName = FormatUtil.normalize(name);
        SkinData cached = plugin.cacheManager.getSkin(normalizedName);
        CompletableFuture<SkinData> future = cached != null
            ? CompletableFuture.completedFuture(cached)
            : plugin.skinManager.getSkinAsync(normalizedName, 3);

        return future.thenCompose(skinData -> {
            CompletableFuture<ItemStack> result = new CompletableFuture<>();
            Bukkit.getScheduler().runTask(plugin, () -> {
                try {
                    ItemStack item = new ItemStack(Material.PLAYER_HEAD);
                    SkullMeta meta = (SkullMeta) item.getItemMeta();
                    if (meta == null) {
                        result.complete(item);
                        return;
                    }

                    PlayerProfile profile = Bukkit.createProfile(UUID.randomUUID(), normalizedName);
                    if (skinData != null) {
                        profile.setProperty(skinData.getTextureProperty());
                    }

                    meta.setPlayerProfile(profile);
                    meta.displayName(plugin.messageManager.translate("menu.favorite-name", Map.of("ph1", normalizedName)));
                    meta.lore(List.of(
                        plugin.messageManager.translate("menu.apply-skin"),
                        plugin.messageManager.translate("menu.remove-skin")
                    ));

                    item.setItemMeta(meta);
                    setAction(item, "favorite", normalizedName);
                    result.complete(item);
                } catch (Exception e) {
                    plugin.getLogger().warning("Could not create favorite skin head: " + e.getMessage());
                    result.complete(failedItem());
                }
            });
            return result;
        });
    }

    public static ItemStack changeSkin(Player player) {
        Main plugin = plugin();
        ItemStack item = new ItemStack(Material.PLAYER_HEAD);
        SkullMeta meta = (SkullMeta) item.getItemMeta();
        if (meta != null) {
            String currentSkin = plugin.skinManager.getCurrentSkin(player);
            if (currentSkin == null || currentSkin.isEmpty()) {
                currentSkin = player.getName();
            }

            PlayerProfile profile = Bukkit.createProfile(player.getUniqueId(), player.getName());
            meta.setPlayerProfile(profile);
            meta.displayName(plugin.messageManager.translate("menu.change-skin"));
            Component current = currentSkin.equalsIgnoreCase(player.getName())
                ? plugin.messageManager.translate("menu.current-skin-default", Map.of("ph1", currentSkin.toLowerCase()))
                : plugin.messageManager.translate("menu.current-skin", Map.of("ph1", currentSkin.toLowerCase()));
            meta.lore(List.of(current,
                plugin.messageManager.translate("menu.for-yourself"),
                plugin.messageManager.translate("menu.for-another-player")
            ));
            item.setItemMeta(meta);
        }

        setAction(item, "change-skin");
        return item;
    }

    public static ItemStack randomSkin() {
        return headItem(RANDOM_SKIN_BASE64, plugin().messageManager.translate("menu.random-skin"),
            List.of(
                plugin().messageManager.translate("menu.random-skin-description"),
                plugin().messageManager.translate("menu.for-yourself"),
                plugin().messageManager.translate("menu.for-another-player")
            ), "random-skin");
    }

    public static ItemStack resetSkin() {
        return headItem(RESET_SKIN_BASE64, plugin().messageManager.translate("menu.reset-skin"),
            List.of(
                plugin().messageManager.translate("menu.for-yourself"),
                plugin().messageManager.translate("menu.for-another-player")
            ), "reset-skin");
    }

    public static ItemStack manageFavorites() {
        return textItem(Material.BOOK, plugin().messageManager.translate("menu.manage-favorites"),
            List.of(
                plugin().messageManager.translate("menu.add-favorite"),
                plugin().messageManager.translate("menu.remove-favorite")
            ), "manage-favorites");
    }

    public static ItemStack settings() {
        return headItem(SETTINGS_BASE64, plugin().messageManager.translate("menu.settings"), null, "settings");
    }

    public static ItemStack clearCache() {
        return headItem(SETTINGS_BASE64, plugin().messageManager.translate("menu.clear-cache"),
            List.of(plugin().messageManager.translate("menu.clear-cache-description")), "clear-cache");
    }

    public static ItemStack removeSkinFromCache() {
        return headItem(SETTINGS_BASE64, plugin().messageManager.translate("menu.remove-skin-from-cache"),
            List.of(plugin().messageManager.translate("menu.remove-skin-from-cache-description")), "remove-skin-from-cache");
    }

    public static ItemStack previousPage() {
        return headItem(PAGE_SWITCH_BASE64, plugin().messageManager.translate("menu.previous-page"), null, "previous-page");
    }

    public static ItemStack nextPage() {
        return headItem(PAGE_SWITCH_BASE64, plugin().messageManager.translate("menu.next-page"), null, "next-page");
    }

    public static ItemStack back() {
        return headItem(PAGE_SWITCH_BASE64, plugin().messageManager.translate("menu.back"), null, "back");
    }

    public static ItemStack backgroundGray() {
        return textItem(Material.GRAY_STAINED_GLASS_PANE, Component.text(" "), null, null);
    }

    public static ItemStack backgroundBlack() {
        return textItem(Material.BLACK_STAINED_GLASS_PANE, Component.text(" "), null, null);
    }

    public static ItemStack close() {
        return textItem(Material.BARRIER, plugin().messageManager.translate("menu.close"), null, "close");
    }

    public static void setAction(ItemStack item, String action) {
        setAction(item, action, null);
    }

    public static void setAction(ItemStack item, String action, @Nullable String skinName) {
        ItemMeta meta = item.getItemMeta();
        if (meta == null) {
            return;
        }

        meta.getPersistentDataContainer().set(key("menu_action"), PersistentDataType.STRING, action);
        if (skinName == null) {
            meta.getPersistentDataContainer().remove(key("skin_name"));
        } else {
            meta.getPersistentDataContainer().set(key("skin_name"), PersistentDataType.STRING, skinName);
        }

        item.setItemMeta(meta);
    }

    @Nullable
    public static String getAction(@Nullable ItemStack item) {
        ItemMeta meta = getMeta(item);
        return meta == null ? null : meta.getPersistentDataContainer().get(key("menu_action"), PersistentDataType.STRING);
    }

    @Nullable
    public static String getSkinName(@Nullable ItemStack item) {
        ItemMeta meta = getMeta(item);
        return meta == null ? null : meta.getPersistentDataContainer().get(key("skin_name"), PersistentDataType.STRING);
    }

    private static ItemStack headItem(String base64, Component displayName, @Nullable List<Component> lore, @Nullable String action) {
        ItemStack item = new ItemStack(Material.PLAYER_HEAD);
        SkullMeta meta = (SkullMeta) item.getItemMeta();
        if (meta != null) {
            PlayerProfile profile = Bukkit.createProfile(UUID.randomUUID());
            profile.setProperty(new ProfileProperty("textures", base64));
            meta.setPlayerProfile(profile);
            meta.displayName(displayName);
            if (lore != null) {
                meta.lore(lore);
            }

            item.setItemMeta(meta);
        }

        if (action != null) {
            setAction(item, action);
        }

        return item;
    }

    private static ItemStack textItem(Material material, Component displayName, @Nullable List<Component> lore, @Nullable String action) {
        ItemStack item = new ItemStack(material);
        ItemMeta meta = item.getItemMeta();
        if (meta != null) {
            meta.displayName(displayName);
            if (lore != null) {
                meta.lore(lore);
            }
            item.setItemMeta(meta);
        }

        if (action != null) {
            setAction(item, action);
        }

        return item;
    }

    private static ItemStack failedItem() {
        return textItem(Material.PLAYER_HEAD, plugin().messageManager.translate("menu.failed-to-load"), null, null);
    }

    @Nullable
    private static ItemMeta getMeta(@Nullable ItemStack item) {
        if (item == null || !item.hasItemMeta()) {
            return null;
        }

        return item.getItemMeta();
    }

    private static NamespacedKey key(String name) {
        return new NamespacedKey(plugin(), name);
    }

    private static Main plugin() {
        return Main.getInstance();
    }
}
