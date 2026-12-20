package ru.zskins.manager;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.AsyncPlayerChatEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.scheduler.BukkitRunnable;
import org.bukkit.scheduler.BukkitTask;
import org.jetbrains.annotations.NotNull;

import ru.zskins.Main;
import ru.zskins.type.InputType;
import ru.zskins.util.FormatUtil;

public final class InputManager implements Listener {
    private final Main plugin;
    private final Map<UUID, InputType> awaitingInput = new ConcurrentHashMap<>();
    private final Map<UUID, String> firstInput = new ConcurrentHashMap<>();
    private final Map<UUID, Integer> step = new ConcurrentHashMap<>();
    private final Map<UUID, BukkitTask> timeoutTasks = new ConcurrentHashMap<>();

    public InputManager(Main plugin) {
        this.plugin = plugin;
    }

    public void awaitInput(@NotNull Player player, @NotNull InputType inputType) {
        this.remove(player);
        player.closeInventory();
        this.awaitingInput.put(player.getUniqueId(), inputType);
        this.step.put(player.getUniqueId(), 1);
        this.sendInstruction(player, inputType, 1);
        BukkitTask task = new BukkitRunnable() {
            @Override
            public void run() {
                if (InputManager.this.awaitingInput.containsKey(player.getUniqueId())) {
                    InputManager.this.remove(player);
                    if (player.isOnline()) {
                        player.sendMessage(InputManager.this.plugin.messageManager.translate("messages.chat-input-expired"));
                    }
                }
            }
        }.runTaskLater(this.plugin, 400L);
        this.timeoutTasks.put(player.getUniqueId(), task);
    }

    @EventHandler
    public void onChat(AsyncPlayerChatEvent event) {
        Player player = event.getPlayer();
        InputType inputType = this.awaitingInput.get(player.getUniqueId());
        if (inputType == null) {
            return;
        }

        event.setCancelled(true);
        String input = event.getMessage().trim();
        int currentStep = this.step.getOrDefault(player.getUniqueId(), 1);
        Bukkit.getScheduler().runTask(this.plugin, () -> this.handleInput(player, inputType, currentStep, input));
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        this.remove(event.getPlayer());
    }

    private void handleInput(@NotNull Player player, @NotNull InputType inputType, int currentStep, String input) {
        if (!player.isOnline()) {
            this.remove(player);
            return;
        }

        switch (inputType) {
            case CHANGE_SKIN_SELF -> {
                this.plugin.skinManager.setSkinFromName(player, input, true);
                this.remove(player);
            }

            case CHANGE_SKIN_OTHER -> {
                if (currentStep == 1) {
                    this.firstInput.put(player.getUniqueId(), input);
                    this.step.put(player.getUniqueId(), 2);
                    this.sendInstruction(player, inputType, 2);
                    return;
                }
                String skinName = this.firstInput.get(player.getUniqueId());
                Player target = Bukkit.getPlayerExact(input);
                if (skinName == null || target == null) {
                    player.sendMessage(this.plugin.messageManager.translate("messages.player-not-found", Map.of("ph1", input)));
                    this.remove(player);
                    return;
                }
                this.plugin.skinManager.setSkinFromName(player, target, skinName, true);
                this.remove(player);
            }

            case ADD_FAVORITE -> {
                this.plugin.favoritesManager.addFavorite(player, input, true);
                this.remove(player);
            }

            case REMOVE_FAVORITE -> {
                this.plugin.favoritesManager.removeFavorite(player, input, true);
                this.remove(player);
            }

            case RESET_SKIN_OTHER -> {
                Player target = Bukkit.getPlayerExact(input);
                if (target == null) {
                    player.sendMessage(this.plugin.messageManager.translate("messages.player-not-found", Map.of("ph1", input)));
                } else {
                    this.plugin.skinManager.resetSkin(player, target, true);
                }
                this.remove(player);
            }

            case RANDOM_SKIN_OTHER -> {
                Player target = Bukkit.getPlayerExact(input);
                if (target == null) {
                    player.sendMessage(this.plugin.messageManager.translate("messages.player-not-found", Map.of("ph1", input)));
                } else {
                    this.plugin.skinManager.applyRandomSkin(player, target, true);
                }
                this.remove(player);
            }

            case REMOVE_SKIN_FROM_CACHE -> {
                String skinName = FormatUtil.normalize(input);
                boolean wasCached = this.plugin.cacheManager.removeSkin(skinName);
                String messageKey = wasCached ? "messages.skin-removed-from-cache" : "messages.not-cached";
                player.sendMessage(this.plugin.messageManager.translate(messageKey, Map.of("ph1", skinName)));
                this.remove(player);
            }
        }
    }

    private void sendInstruction(@NotNull Player player, @NotNull InputType inputType, int currentStep) {
        String messageKey = switch (inputType) {
            case CHANGE_SKIN_SELF, ADD_FAVORITE, REMOVE_FAVORITE, REMOVE_SKIN_FROM_CACHE -> "messages.enter-skin-name";
            case CHANGE_SKIN_OTHER -> currentStep == 1 ? "messages.enter-skin-name" : "messages.enter-target-name";
            case RESET_SKIN_OTHER, RANDOM_SKIN_OTHER -> "messages.enter-target-name";
        };
        player.sendMessage(this.plugin.messageManager.translate(messageKey));
    }

    private void remove(Player player) {
        UUID uuid = player.getUniqueId();
        this.awaitingInput.remove(uuid);
        this.firstInput.remove(uuid);
        this.step.remove(uuid);
        BukkitTask task = this.timeoutTasks.remove(uuid);
        if (task != null && !task.isCancelled()) {
            task.cancel();
        }
    }
}
