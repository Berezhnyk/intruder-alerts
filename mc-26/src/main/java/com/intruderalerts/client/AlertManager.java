package com.intruderalerts.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.toasts.SystemToast;
import net.minecraft.network.chat.Component;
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

        sendChatAlert(client, playerName);
        sendToastAlert(client, playerName);
        if (settingsManager.isSoundEnabled()) {
            playSoundAlert(client);
        }
    }

    public void alertSpawner(int x, int y, int z) {
        Minecraft client = Minecraft.getInstance();
        if (client.player == null) {
            return;
        }

        String coords = x + ", " + y + ", " + z;
        client.player.sendSystemMessage(Component.empty()
                .append(Component.translatable("intruderalerts.prefix").withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD))
                .append(Component.translatable("intruderalerts.alert.spawner",
                        Component.literal(coords).withStyle(ChatFormatting.YELLOW)).withStyle(ChatFormatting.GOLD)));
        SystemToast.add(
                GuiUtil.toastManager(client),
                SystemToast.SystemToastId.PERIODIC_NOTIFICATION,
                Component.translatable("intruderalerts.alert.spawner.toast.title"),
                Component.translatable("intruderalerts.alert.spawner.toast.body", coords)
        );
        if (settingsManager.isSoundEnabled()) {
            SoundUtil.playSpawnerAlert(client);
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

    private void playSoundAlert(Minecraft client) {
        SoundUtil.playAlert(client);
    }
}
