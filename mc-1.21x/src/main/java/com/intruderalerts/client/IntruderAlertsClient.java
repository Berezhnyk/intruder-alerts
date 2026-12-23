package com.intruderalerts.client;

import com.intruderalerts.core.TelemetryManager;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.network.ServerInfo;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;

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
    private static KeyBinding openKey;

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
        HudUtil.registerHud();
        registerTelemetryLifecycle(telemetryManager);
        registerHistoryServerScope();
        registerOpenKey();
        CommandRegistrar.register(trustManager, playerTracker, zoneManager, alertManager, settingsManager, historyManager, ignoreManager, telemetryManager);
    }

    private void registerOpenKey() {
        openKey = KeyBindingHelper.registerKeyBinding(ScreenCompat.createOpenKey());
        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            while (openKey.wasPressed()) {
                if (client.currentScreen == null) {
                    client.setScreen(new IntruderScreen(null));
                    recordUiOpen(client, "gui.key");
                }
            }
        });
    }

    static void recordUiOpen(MinecraftClient client, String source) {
        String uuid = client.player == null ? null : client.player.getUuid().toString();
        ServerInfo entry = client.getCurrentServerEntry();
        String rawServer = entry == null ? null : entry.address;
        telemetryManager.recordCommand(uuid, rawServer, client.isInSingleplayer(), source);
    }

    private void registerHistoryServerScope() {
        // History is per server: scope it on every join, before the first scan records anything.
        ClientPlayConnectionEvents.JOIN.register((handler, sender, client) -> {
            ServerInfo entry = client.getCurrentServerEntry();
            String rawServer = entry == null ? null : entry.address;
            historyManager.setCurrentServer(ServerKey.of(rawServer, client.isInSingleplayer(), worldName(client, entry)));
        });
    }

    private void registerTelemetryLifecycle(TelemetryManager telemetryManager) {
        // The player exists by the time JOIN fires (unlike at onInitializeClient), so the
        // player id, nickname and server/world context are available here.
        ClientPlayConnectionEvents.JOIN.register((handler, sender, client) -> {
            if (client.player == null) {
                return;
            }
            String uuid = client.player.getUuid().toString();
            ServerInfo entry = client.getCurrentServerEntry();
            String rawServer = entry == null ? null : entry.address;
            boolean singleplayer = client.isInSingleplayer();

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
    private static String worldName(MinecraftClient client, ServerInfo entry) {
        if (client.getServer() != null) {
            return client.getServer().getSaveProperties().getLevelName();
        }
        return entry == null ? null : entry.name;
    }

    private void showFirstRunNotice(MinecraftClient client) {
        client.inGameHud.getChatHud().addMessage(Text.empty()
                .append(Text.translatable("intruderalerts.prefix").formatted(Formatting.GREEN))
                .append(Text.translatable("intruderalerts.telemetry.notice").formatted(Formatting.GRAY)));
        client.inGameHud.getChatHud().addMessage(Text.empty()
                .append(Text.translatable("intruderalerts.prefix").formatted(Formatting.GREEN))
                .append(Text.translatable("intruderalerts.telemetry.notice.hint").formatted(Formatting.YELLOW)));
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

    public static KeyBinding getOpenKey() {
        return openKey;
    }
}
