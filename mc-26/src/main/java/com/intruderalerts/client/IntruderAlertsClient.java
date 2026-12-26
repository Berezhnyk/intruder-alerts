package com.intruderalerts.client;

import com.intruderalerts.core.TelemetryManager;
import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.ChatFormatting;

public class IntruderAlertsClient implements ClientModInitializer {
    private static boolean enabled = true;

    // Static so the intruder screen (opened by ModMenu, /intruder or the key, outside the
    // constructor-injection chain) can reach the shared manager instances.
    private static SettingsManager settingsManager;
    private static AlertManager alertManager;
    private static TelemetryManager telemetryManager;
    private static PlayerTracker playerTracker;
    private static HistoryManager historyManager;
    private static TrustManager trustManager;
    private static KeyMapping openKey;

    @Override
    public void onInitializeClient() {
        trustManager = new TrustManager();
        settingsManager = new SettingsManager();
        alertManager = new AlertManager(settingsManager);
        ZoneManager zoneManager = new ZoneManager();
        historyManager = new HistoryManager();
        IgnoreManager ignoreManager = new IgnoreManager();
        telemetryManager = new TelemetryManager();
        playerTracker = new PlayerTracker(trustManager, alertManager, zoneManager, historyManager, ignoreManager, telemetryManager, new SpawnerTracker(alertManager, settingsManager));
        playerTracker.register();
        IntruderHud.register();
        registerTelemetryLifecycle(telemetryManager);
        registerHistoryServerScope();
        registerOpenKey();
        CommandRegistrar.register(trustManager, playerTracker, zoneManager, alertManager, settingsManager, historyManager, ignoreManager, telemetryManager);
    }

    private void registerOpenKey() {
        KeyMapping.Category category = KeyMapping.Category.register(Identifier.fromNamespaceAndPath("intruderalerts", "main"));
        openKey = KeyMappingHelper.registerKeyMapping(
                new KeyMapping("key.intruderalerts.open", InputConstants.KEY_I, category));
        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            while (openKey.consumeClick()) {
                if (GuiUtil.currentScreen(client) == null) {
                    client.setScreenAndShow(new IntruderScreen(null));
                    recordUiOpen(client, "gui.key");
                }
            }
        });
    }

    static void recordUiOpen(Minecraft client, String source) {
        String uuid = client.player == null ? null : client.player.getUUID().toString();
        ServerData entry = client.getCurrentServer();
        String rawServer = entry == null ? null : entry.ip;
        telemetryManager.recordCommand(uuid, rawServer, client.hasSingleplayerServer(), source);
    }

    private void registerHistoryServerScope() {
        // History is per server: scope it on every join, before the first scan records anything.
        ClientPlayConnectionEvents.JOIN.register((handler, sender, client) -> {
            ServerData entry = client.getCurrentServer();
            String rawServer = entry == null ? null : entry.ip;
            historyManager.setCurrentServer(ServerKey.of(rawServer, client.hasSingleplayerServer(), worldName(client, entry)));
        });
    }

    private void registerTelemetryLifecycle(TelemetryManager telemetryManager) {
        ClientPlayConnectionEvents.JOIN.register((handler, sender, client) -> {
            if (client.player == null) {
                return;
            }
            String uuid = client.player.getUUID().toString();
            ServerData entry = client.getCurrentServer();
            String rawServer = entry == null ? null : entry.ip;
            boolean singleplayer = client.hasSingleplayerServer();

            telemetryManager.setSessionContext(client.player.getName().getString(), worldName(client, entry));
            telemetryManager.recordSessionStart(uuid, rawServer, singleplayer);

            if (telemetryManager.shouldShowFirstRunNotice()) {
                showFirstRunNotice(client);
                telemetryManager.markNoticeShown();
            }
        });

        ClientPlayConnectionEvents.DISCONNECT.register((handler, client) ->
                telemetryManager.onDisconnect());
    }

    /** Singleplayer save name, or the server's name as entered in the multiplayer list. */
    private static String worldName(Minecraft client, ServerData entry) {
        if (client.getSingleplayerServer() != null) {
            return client.getSingleplayerServer().getWorldData().getLevelName();
        }
        return entry == null ? null : entry.name;
    }

    private void showFirstRunNotice(Minecraft client) {
        client.player.sendSystemMessage(Component.empty()
                .append(Component.translatable("intruderalerts.prefix").withStyle(ChatFormatting.GREEN))
                .append(Component.translatable("intruderalerts.telemetry.notice").withStyle(ChatFormatting.GRAY)));
        client.player.sendSystemMessage(Component.empty()
                .append(Component.translatable("intruderalerts.prefix").withStyle(ChatFormatting.GREEN))
                .append(Component.translatable("intruderalerts.telemetry.notice.hint").withStyle(ChatFormatting.YELLOW)));
    }

    public static boolean isEnabled() {
        return enabled;
    }

    public static boolean toggleEnabled() {
        setEnabled(!enabled);
        return enabled;
    }

    public static void setEnabled(boolean value) {
        enabled = value;
        if (!enabled && playerTracker != null) {
            playerTracker.clearTracking();
        }
    }

    public static AlertManager getAlertManager() {
        return alertManager;
    }

    public static SettingsManager getSettingsManager() {
        return settingsManager;
    }

    public static TelemetryManager getTelemetryManager() {
        return telemetryManager;
    }

    public static HistoryManager getHistoryManager() {
        return historyManager;
    }

    public static TrustManager getTrustManager() {
        return trustManager;
    }

    public static KeyMapping getOpenKey() {
        return openKey;
    }
}
