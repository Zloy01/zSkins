package ru.zskins.manager;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.TimeUnit;
import java.util.regex.Pattern;

import org.bukkit.Bukkit;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import com.destroystokyo.paper.profile.PlayerProfile;
import com.destroystokyo.paper.profile.ProfileProperty;
import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import net.kyori.adventure.text.Component;
import ru.zskins.Main;
import ru.zskins.SkinData;
import ru.zskins.util.FormatUtil;
import ru.zskins.util.StatusCodeUtil;

public final class SkinManager {
    public static final String PROFILE_URL = "https://api.mojang.com/users/profiles/minecraft/";
    public static final String SKIN_URL = "https://sessionserver.mojang.com/session/minecraft/profile/%s?unsigned=false";
    public static final HttpClient HTTP_CLIENT = HttpClient.newBuilder()
        .version(HttpClient.Version.HTTP_1_1)
        .connectTimeout(Duration.ofSeconds(10))
        .build();

    private static final Duration REQUEST_TIMEOUT = Duration.ofSeconds(10);
    private static final Pattern USERNAME_PATTERN = Pattern.compile("^[A-Za-z0-9_]{1,16}$");
    private static final Map<UUID, String> CURRENT_SKINS = new ConcurrentHashMap<>();

    private final Main plugin;
    private final MessageManager messageManager;

    public SkinManager(Main plugin, MessageManager messageManager) {
        this.plugin = plugin;
        this.messageManager = messageManager;
    }

    public void setSkinFromName(@NotNull Player target, @NotNull String skinName, boolean playerFeedback) {
        this.setSkinFromName(target, skinName, playerFeedback, 3);
    }

    public void setSkinFromName(@NotNull Player target, @NotNull String skinName, boolean playerFeedback, int attempts) {
        this.changeSkin(null, target, skinName, playerFeedback, attempts, false, SkinChange.SET);
    }

    public void setSkinFromName(@NotNull Player target, @NotNull String skinName, boolean playerFeedback, int attempts, boolean skipCache) {
        this.changeSkin(null, target, skinName, playerFeedback, attempts, skipCache, SkinChange.SET);
    }

    public void setSkinFromName(@NotNull CommandSender caller, @NotNull Player target, @NotNull String skinName, boolean playerFeedback) {
        this.setSkinFromName(caller, target, skinName, playerFeedback, 3);
    }

    public void setSkinFromName(@NotNull CommandSender caller, @NotNull Player target, @NotNull String skinName, boolean playerFeedback, int attempts) {
        this.changeSkin(caller, target, skinName, playerFeedback, attempts, false, SkinChange.SET);
    }

    public void setSkinFromName(@NotNull CommandSender caller, @NotNull Player target, @NotNull String skinName, boolean playerFeedback, int attempts, boolean skipCache) {
        this.changeSkin(caller, target, skinName, playerFeedback, attempts, skipCache, SkinChange.SET);
    }

    public void resetSkin(@NotNull Player target, boolean playerFeedback) {
        this.resetSkinInternal(null, target, playerFeedback);
    }

    public void resetSkin(@NotNull CommandSender caller, @NotNull Player target, boolean playerFeedback) {
        this.resetSkinInternal(caller, target, playerFeedback);
    }

    public void applyRandomSkin(@NotNull Player target, boolean playerFeedback) {
        this.applyRandomSkinInternal(null, target, playerFeedback);
    }

    public void applyRandomSkin(@NotNull CommandSender caller, @NotNull Player target, boolean playerFeedback) {
        this.applyRandomSkinInternal(caller, target, playerFeedback);
    }

    private void changeSkin(@Nullable CommandSender caller, @NotNull Player target, @NotNull String skinName, boolean playerFeedback, int attempts, boolean skipCache, SkinChange action) {
        if (skinName.isEmpty() || !target.isOnline()) {
            return;
        }

        String normalizedSkinName = FormatUtil.normalize(skinName);
        if (action == SkinChange.SET && !skipCache && this.isWearingSkin(target, normalizedSkinName)) {
            if (this.plugin.PLAYER_FEEDBACK && playerFeedback) {
                if (caller == null) {
                    target.sendMessage(
                        this.messageManager.translate("messages.already-wearing-skin-self",
                        Map.of("ph1", normalizedSkinName))
                    );
                } else {
                    caller.sendMessage(
                        this.messageManager.translate("messages.already-wearing-skin-other",
                         Map.of("ph1", target.getName(), "ph2", normalizedSkinName))
                    );
                }
            }
            return;
        }

        this.getSkinAsync(normalizedSkinName, attempts, skipCache).whenComplete((skin, error) -> {
            if (!this.plugin.isEnabled()) {
                return;
            }

            Bukkit.getScheduler().runTask(this.plugin, () -> {
                if (!target.isOnline()) {
                    return;
                }

                if (error != null) {
                    if (this.plugin.DEBUG) {
                        this.plugin.getLogger().warning("Error fetching skin '" + normalizedSkinName + "': " + errorMessage(error));
                    }
                    this.sendError(caller, target, playerFeedback, errorMessage(error));
                    return;
                }

                if (skin == null) {
                    this.sendError(caller, target, playerFeedback, null, normalizedSkinName);
                    return;
                }

                try {
                    PlayerProfile profile = target.getPlayerProfile();
                    profile.setProperty(skin.getTextureProperty());
                    target.setPlayerProfile(profile);
                    this.setCurrentSkin(target, normalizedSkinName);
                    this.plugin.selectedSkinsManager.setSelectedSkin(target, normalizedSkinName);
                    this.sendSuccess(caller, target, normalizedSkinName, playerFeedback, action);
                } catch (Exception e) {
                    if (this.plugin.DEBUG) {
                        this.plugin.getLogger().warning("Failed to apply skin '" + normalizedSkinName + "' to " + target.getName() + ": " + e.getMessage());
                    }

                    this.sendError(caller, target, playerFeedback, e.getMessage());
                }
            });
        });
    }

    private void resetSkinInternal(@Nullable CommandSender caller, @NotNull Player target, boolean playerFeedback) {
        String defaultSkinName = target.getName().toLowerCase(Locale.ROOT);
        if (this.isWearingSkin(target, defaultSkinName)) {
            if (this.plugin.PLAYER_FEEDBACK && playerFeedback) {
                if (caller == null) {
                    target.sendMessage(this.messageManager.translate("messages.already-wearing-default-self"));
                } else {
                    caller.sendMessage(
                        this.messageManager.translate("messages.already-wearing-default-other",
                        Map.of("ph1", target.getName()))
                    );
                }
            }
            return;
        }

        this.changeSkin(caller, target, defaultSkinName, playerFeedback, 3, false, SkinChange.RESET);
    }

    private void applyRandomSkinInternal(@Nullable CommandSender caller, @NotNull Player target, boolean playerFeedback) {
        String randomSkin = this.plugin.favoritesManager.getRandomFavorite(target);
        if (randomSkin.isEmpty()) {
            if (this.plugin.PLAYER_FEEDBACK && playerFeedback) {
                Component message = this.messageManager.translate("messages.need-two-favorites");
                if (caller == null) {
                    target.sendMessage(message);
                } else {
                    caller.sendMessage(message);
                }
            }
            return;
        }

        this.changeSkin(caller, target, randomSkin, playerFeedback, 3, false, SkinChange.RANDOM);
    }

    private void sendSuccess(@Nullable CommandSender caller, @NotNull Player target, String skinName, boolean playerFeedback, SkinChange action) {
        if (!this.plugin.PLAYER_FEEDBACK || !playerFeedback) {
            return;
        }

        switch (action) {
            case SET -> {
                target.sendMessage(this.messageManager.translate("messages.skin-changed-self", Map.of("ph1", skinName)));
                if (caller != null) {
                    boolean endsWithS = target.getName().endsWith("s") || target.getName().endsWith("S");
                    caller.sendMessage(this.messageManager.translate(endsWithS ? "messages.skin-changed-other-s" : "messages.skin-changed-other", Map.of("ph1", target.getName(), "ph2", skinName)));
                }
            }

            case RESET -> {
                target.sendMessage(this.messageManager.translate("messages.skin-reset-self"));
                if (caller != null) {
                    boolean endsWithS = target.getName().endsWith("s") || target.getName().endsWith("S");
                    caller.sendMessage(this.messageManager.translate(endsWithS ? "messages.skin-reset-other-s" : "messages.skin-reset-other", Map.of("ph1", target.getName())));
                }
            }

            case RANDOM -> {
                Component message = this.messageManager.translate("messages.skin-random", Map.of("ph1", skinName));
                target.sendMessage(message);
                if (caller != null) {
                    caller.sendMessage(message);
                }
            }
        }
    }

    private void sendError(@Nullable CommandSender caller, @NotNull Player target, boolean playerFeedback, @Nullable String error) {
        this.sendError(caller, target, playerFeedback, error, null);
    }

    private void sendError(@Nullable CommandSender caller, @NotNull Player target, boolean playerFeedback, @Nullable String error, @Nullable String skinName) {
        if (!this.plugin.PLAYER_FEEDBACK || !playerFeedback) {
            return;
        }

        Component message;
        if (skinName != null) {
            message = this.messageManager.translate("messages.invalid-profile", Map.of("ph1", skinName));
        } else {
            message = this.messageManager.translate("messages.error-changing-skin", Map.of("ph1", error == null ? "Unknown error" : error));
        }

        if (caller == null) {
            target.sendMessage(message);
        } else {
            caller.sendMessage(message);
        }
    }

    private static String errorMessage(Throwable error) {
        Throwable cause = error;
        while (cause instanceof CompletionException && cause.getCause() != null) {
            cause = cause.getCause();
        }

        return cause.getMessage() == null ? cause.getClass().getSimpleName() : cause.getMessage();
    }

    public CompletableFuture<SkinData> getSkinAsync(String skinName, int attempts) {
        return this.getSkinAsync(skinName, attempts, false);
    }

    public CompletableFuture<SkinData> getSkinAsync(String skinName, int attempts, boolean skipCache) {
        String normalizedSkinName = FormatUtil.normalize(skinName);
        if (normalizedSkinName.isEmpty() || attempts < 1) {
            return CompletableFuture.completedFuture(null);
        }

        if (!skipCache) {
            SkinData cached = this.plugin.cacheManager.getSkin(normalizedSkinName);
            if (cached != null) {
                return CompletableFuture.completedFuture(cached);
            }
        }

        return this.fetchSkinAttempt(normalizedSkinName, attempts);
    }

    private CompletableFuture<SkinData> fetchSkinAttempt(String skinName, int attemptsLeft) {
        String normalizedSkinName = FormatUtil.normalize(skinName);
        if (!USERNAME_PATTERN.matcher(normalizedSkinName).matches()) {
            if (this.plugin.DEBUG) {
                this.plugin.getLogger().warning("Invalid skin name format: '" + normalizedSkinName + "'");
            }
            return CompletableFuture.completedFuture(null);
        }

        final URI profileURI;
        try {
            profileURI = URI.create(PROFILE_URL + normalizedSkinName);
        } catch (IllegalArgumentException e) {
            if (this.plugin.DEBUG) {
                this.plugin.getLogger().warning("Invalid skin name input: " + e.getMessage());
            }
            return CompletableFuture.completedFuture(null);
        }

        HttpRequest profileRequest = HttpRequest.newBuilder().uri(profileURI).timeout(REQUEST_TIMEOUT).GET().build();
        return HTTP_CLIENT.sendAsync(profileRequest, HttpResponse.BodyHandlers.ofString())
            .thenCompose(response -> this.handleProfileResponse(response, normalizedSkinName, attemptsLeft))
            .exceptionally(error -> {
                if (this.plugin.DEBUG) {
                    this.plugin.getLogger().warning("Unexpected error while fetching '" + normalizedSkinName + "': " + errorMessage(error));
                }
                return null;
            });
    }

    private CompletableFuture<SkinData> handleProfileResponse(HttpResponse<String> response, String skinName, int attemptsLeft) {
        if (this.plugin.DEBUG) {
            this.plugin.getLogger().info("Profile request: " + response.uri());
        }

        String body = response.body();
        int status = response.statusCode();
        if (status != 200 || body == null || body.startsWith("<!DOCTYPE")) {
            if (status == 404 || status == 400) {
                return CompletableFuture.completedFuture(null);
            }
            this.logStatus(status, skinName);
            return this.retryOrEmpty(skinName, attemptsLeft);
        }

        final JsonObject profile;
        try {
            profile = JsonParser.parseString(body).getAsJsonObject();
        } catch (RuntimeException e) {
            return this.retryOrEmpty(skinName, attemptsLeft);
        }

        if (!profile.has("id")) {
            return this.retryOrEmpty(skinName, attemptsLeft);
        }

        final String uuid;
        try {
            uuid = profile.get("id").getAsString();
        } catch (RuntimeException e) {
            return this.retryOrEmpty(skinName, attemptsLeft);
        }

        HttpRequest skinRequest = HttpRequest.newBuilder()
            .uri(URI.create(String.format(SKIN_URL, uuid)))
            .timeout(REQUEST_TIMEOUT)
            .GET()
            .build();

        return HTTP_CLIENT.sendAsync(skinRequest, HttpResponse.BodyHandlers.ofString())
                .thenCompose(skinResponse -> this.handleSkinResponse(skinResponse, skinName, attemptsLeft));
    }

    private CompletableFuture<SkinData> handleSkinResponse(HttpResponse<String> response, String skinName, int attemptsLeft) {
        if (this.plugin.DEBUG) {
            this.plugin.getLogger().info("Skin request: " + response.uri());
        }
        String body = response.body();
        int status = response.statusCode();
        if (status != 200 || body == null || body.startsWith("<!DOCTYPE")) {
            if (status == 404 || status == 400) {
                return CompletableFuture.completedFuture(null);
            }

            this.logStatus(status, skinName);
            return this.retryOrEmpty(skinName, attemptsLeft);
        }

        try {
            JsonObject skinObject = JsonParser.parseString(body).getAsJsonObject();
            JsonArray properties = skinObject.getAsJsonArray("properties");
            if (properties == null || properties.size() == 0) {
                return this.retryOrEmpty(skinName, attemptsLeft);
            }

            JsonObject property = properties.get(0).getAsJsonObject();
            if (!property.has("value") || !property.has("signature")) {
                return this.retryOrEmpty(skinName, attemptsLeft);
            }

            String value = property.get("value").getAsString();
            String signature = property.get("signature").getAsString();
            ProfileProperty textureProperty = new ProfileProperty("textures", value, signature);
            SkinData skinData = new SkinData(skinName, textureProperty, System.currentTimeMillis());
            this.plugin.cacheManager.addSkin(skinData);
            return CompletableFuture.completedFuture(skinData);
        } catch (RuntimeException e) {
            if (this.plugin.DEBUG) {
                this.plugin.getLogger().warning("Failed to parse skin response for '" + skinName + "': " + e.getMessage());
            }
            return this.retryOrEmpty(skinName, attemptsLeft);
        }
    }

    private void logStatus(int status, String skinName) {
        if (this.plugin.DEBUG) {
            this.plugin.getLogger().warning("Received " + status + " (" + StatusCodeUtil.toString(status) + ") for '" + skinName + "'");
        }
    }

    private CompletableFuture<SkinData> retryOrEmpty(String skinName, int attemptsLeft) {
        return attemptsLeft > 1 ? this.scheduleRetry(skinName, attemptsLeft) : CompletableFuture.completedFuture(null);
    }

    private CompletableFuture<SkinData> scheduleRetry(String skinName, int attemptsLeft) {
        long delayMs = Math.max(100, this.plugin.RETRY_DELAY);
        if (this.plugin.DEBUG) {
            this.plugin.getLogger().info("Scheduling retry for '" + skinName + "', attempts left: " + (attemptsLeft - 1));
        }

        return CompletableFuture.supplyAsync(() -> null,
            CompletableFuture.delayedExecutor(delayMs, TimeUnit.MILLISECONDS))
                .thenCompose(ignored -> this.fetchSkinAttempt(skinName, attemptsLeft - 1));
    }

    public void setCurrentSkin(@NotNull Player player, @NotNull String skinName) {
        String normalizedSkinName = FormatUtil.normalize(skinName);
        if (!normalizedSkinName.isEmpty()) {
            CURRENT_SKINS.put(player.getUniqueId(), normalizedSkinName);
        }
    }

    @Nullable
    public String getCurrentSkin(@NotNull Player player) {
        return CURRENT_SKINS.get(player.getUniqueId());
    }

    public boolean isWearingSkin(@NotNull Player player, @NotNull String skinName) {
        return FormatUtil.normalize(skinName).equals(CURRENT_SKINS.get(player.getUniqueId()));
    }

    public void clearCurrentSkin(@NotNull Player player) {
        CURRENT_SKINS.remove(player.getUniqueId());
    }

    public void clearCache() {
        this.plugin.cacheManager.clearCache();
    }

    private enum SkinChange {
        SET,
        RESET,
        RANDOM
    }
}
