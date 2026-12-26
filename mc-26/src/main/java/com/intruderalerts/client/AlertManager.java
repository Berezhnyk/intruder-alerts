package com.intruderalerts.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.toasts.SystemToast;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.ChatFormatting;

public class AlertManager {

    private final SettingsManager settingsManager;

    public AlertManager(SettingsManager settingsManager) {
        this.settingsManager = settingsManager;
    }

    public void alert(String playerName) {
        Minecraft client = Minecraft.getInstance();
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
        Minecraft client = Minecraft.getInstance();
        if (client.player == null) {
            return;
        }

        String coords = x + ", " + y + ", " + z;
        if (settingsManager.isChatEnabled()) {
            client.player.sendSystemMessage(Component.empty()
                    .append(Component.translatable("intruderalerts.prefix").withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD))
                    .append(Component.translatable("intruderalerts.alert.spawner",
                            Component.literal(coords).withStyle(ChatFormatting.YELLOW)).withStyle(ChatFormatting.GOLD)));
        }
        if (settingsManager.isToastEnabled()) {
            SystemToast.add(
                    GuiUtil.toastManager(client),
                    SystemToast.SystemToastId.PERIODIC_NOTIFICATION,
                    Component.translatable("intruderalerts.alert.spawner.toast.title"),
                    Component.translatable("intruderalerts.alert.spawner.toast.body", coords)
            );
        }
        if (settingsManager.isSoundEnabled()) {
            SoundUtil.play(client, SoundEvents.EXPERIENCE_ORB_PICKUP, volume());
        }
    }

    private void sendChatAlert(Minecraft client, String playerName) {
        Component message = Component.empty()
                .append(Component.translatable("intruderalerts.prefix").withStyle(ChatFormatting.RED, ChatFormatting.BOLD))
                .append(Component.translatable("intruderalerts.alert.entered_render_distance",
                        Component.literal(playerName).withStyle(ChatFormatting.YELLOW)).withStyle(ChatFormatting.RED));

        client.player.sendSystemMessage(message);
    }

    private void sendToastAlert(Minecraft client, String playerName) {
        SystemToast.add(
                GuiUtil.toastManager(client),
                SystemToast.SystemToastId.PERIODIC_NOTIFICATION,
                Component.translatable("intruderalerts.alert.toast.title"),
                Component.translatable("intruderalerts.alert.toast.body", playerName)
        );
    }

    /** Plays the configured intruder sound, also used to preview it when the setting changes. */
    public void playAlertSound() {
        Minecraft client = Minecraft.getInstance();
        Identifier id = Identifier.tryParse(settingsManager.getAlertSound());
        if (id == null || client.getSoundManager().getSoundEvent(id) == null) {
            // Hand-edited typo, or a sound from a resource pack that is no longer loaded.
            id = Identifier.tryParse(SettingsManager.DEFAULT_ALERT_SOUND);
        }
        SoundUtil.play(client, SoundEvent.createVariableRangeEvent(id), volume());
    }

    private float volume() {
        return settingsManager.getSoundVolume() / 100.0f;
    }
}
