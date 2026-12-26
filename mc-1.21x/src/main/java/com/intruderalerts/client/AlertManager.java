package com.intruderalerts.client;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.toast.SystemToast;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;
import net.minecraft.sound.SoundEvent;
import net.minecraft.sound.SoundEvents;
import net.minecraft.util.Formatting;

public class AlertManager {

    private final SettingsManager settingsManager;

    public AlertManager(SettingsManager settingsManager) {
        this.settingsManager = settingsManager;
    }

    public void alert(String playerName) {
        MinecraftClient client = MinecraftClient.getInstance();
        if (client.player == null) {
            return;
        }

        if (settingsManager.isChatEnabled()) {
            sendChatAlert(client, playerName);
        }
        if (settingsManager.isToastEnabled()) {
            sendToastAlert(client, playerName);
        }
        if (settingsManager.isSoundEnabled()) {
            playAlertSound();
        }
    }

    public void alertSpawner(int x, int y, int z) {
        MinecraftClient client = MinecraftClient.getInstance();
        if (client.player == null) {
            return;
        }

        String coords = x + ", " + y + ", " + z;
        if (settingsManager.isChatEnabled()) {
            client.inGameHud.getChatHud().addMessage(Text.empty()
                    .append(Text.translatable("intruderalerts.prefix").formatted(Formatting.GOLD, Formatting.BOLD))
                    .append(Text.translatable("intruderalerts.alert.spawner",
                            Text.literal(coords).formatted(Formatting.YELLOW)).formatted(Formatting.GOLD)));
        }
        if (settingsManager.isToastEnabled()) {
            SystemToast.show(
                    client.getToastManager(),
                    SystemToast.Type.PERIODIC_NOTIFICATION,
                    Text.translatable("intruderalerts.alert.spawner.toast.title"),
                    Text.translatable("intruderalerts.alert.spawner.toast.body", coords)
            );
        }
        if (settingsManager.isSoundEnabled()) {
            SoundUtil.play(client, SoundEvents.ENTITY_EXPERIENCE_ORB_PICKUP, volume());
        }
    }

    private void sendChatAlert(MinecraftClient client, String playerName) {
        Text message = Text.empty()
                .append(Text.translatable("intruderalerts.prefix").formatted(Formatting.RED, Formatting.BOLD))
                .append(Text.translatable("intruderalerts.alert.entered_render_distance",
                        Text.literal(playerName).formatted(Formatting.YELLOW)).formatted(Formatting.RED));

        client.inGameHud.getChatHud().addMessage(message);
    }

    private void sendToastAlert(MinecraftClient client, String playerName) {
        SystemToast.show(
                client.getToastManager(),
                SystemToast.Type.PERIODIC_NOTIFICATION,
                Text.translatable("intruderalerts.alert.toast.title"),
                Text.translatable("intruderalerts.alert.toast.body", playerName)
        );
    }

    /** Plays the configured intruder sound, also used to preview it when the setting changes. */
    public void playAlertSound() {
        MinecraftClient client = MinecraftClient.getInstance();
        Identifier id = Identifier.tryParse(settingsManager.getAlertSound());
        if (id == null || client.getSoundManager().get(id) == null) {
            // Hand-edited typo, or a sound from a resource pack that is no longer loaded.
            id = Identifier.tryParse(SettingsManager.DEFAULT_ALERT_SOUND);
        }
        SoundUtil.play(client, SoundEvent.of(id), volume());
    }

    private float volume() {
        return settingsManager.getSoundVolume() / 100.0f;
    }
}
