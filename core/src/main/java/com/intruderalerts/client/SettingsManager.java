package com.intruderalerts.client;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonParseException;
import net.fabricmc.loader.api.FabricLoader;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

public class SettingsManager {
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();

    public static final String DEFAULT_ALERT_SOUND = "minecraft:entity.ender_dragon.growl";

    /** Sounds offered on the settings screen; any other sound id can be set by command or in the config file. */
    public static final List<String> ALERT_SOUND_PRESETS = List.of(
            DEFAULT_ALERT_SOUND,
            "minecraft:entity.experience_orb.pickup",
            "minecraft:entity.player.levelup",
            "minecraft:block.bell.use",
            "minecraft:block.note_block.pling",
            "minecraft:block.anvil.land"
    );

    private final Path configPath;
    private boolean soundEnabled = true;
    private boolean hudEnabled = true;
    private boolean chatEnabled = true;
    private boolean toastEnabled = true;
    private boolean glowEnabled = true;
    private boolean spawnerAlertsEnabled = false;
    private String alertSound = DEFAULT_ALERT_SOUND;
    private int soundVolume = 100;

    public SettingsManager() {
        this.configPath = FabricLoader.getInstance().getConfigDir().resolve("intruderalerts_settings.json");
        load();
    }

    public boolean isSoundEnabled() {
        return soundEnabled;
    }

    public boolean toggleSound() {
        soundEnabled = !soundEnabled;
        save();
        return soundEnabled;
    }

    public void setSoundEnabled(boolean enabled) {
        soundEnabled = enabled;
        save();
    }

    public boolean isHudEnabled() {
        return hudEnabled;
    }

    public boolean toggleHud() {
        hudEnabled = !hudEnabled;
        save();
        return hudEnabled;
    }

    public void setHudEnabled(boolean enabled) {
        hudEnabled = enabled;
        save();
    }

    public boolean isChatEnabled() {
        return chatEnabled;
    }

    public boolean toggleChat() {
        setChatEnabled(!chatEnabled);
        return chatEnabled;
    }

    public void setChatEnabled(boolean enabled) {
        chatEnabled = enabled;
        save();
    }

    public boolean isToastEnabled() {
        return toastEnabled;
    }

    public boolean toggleToast() {
        setToastEnabled(!toastEnabled);
        return toastEnabled;
    }

    public void setToastEnabled(boolean enabled) {
        toastEnabled = enabled;
        save();
    }

    public boolean isGlowEnabled() {
        return glowEnabled;
    }

    public boolean toggleGlow() {
        setGlowEnabled(!glowEnabled);
        return glowEnabled;
    }

    public void setGlowEnabled(boolean enabled) {
        glowEnabled = enabled;
        GlowTargets.setEnabled(enabled);
        save();
    }

    /** @return whether nearby monster spawners are announced and outlined. */
    public boolean isSpawnerAlertsEnabled() {
        return spawnerAlertsEnabled;
    }

    public boolean toggleSpawnerAlerts() {
        setSpawnerAlertsEnabled(!spawnerAlertsEnabled);
        return spawnerAlertsEnabled;
    }

    public void setSpawnerAlertsEnabled(boolean enabled) {
        spawnerAlertsEnabled = enabled;
        save();
    }

    /** @return the sound id played for intruders, e.g. {@code minecraft:block.bell.use}. */
    public String getAlertSound() {
        return alertSound;
    }

    public void setAlertSound(String soundId) {
        alertSound = soundId;
        save();
    }

    /** @return alert volume in percent, 0 to 100. */
    public int getSoundVolume() {
        return soundVolume;
    }

    public void setSoundVolume(int percent) {
        soundVolume = clampVolume(percent);
        save();
    }

    private static int clampVolume(int percent) {
        return Math.max(0, Math.min(100, percent));
    }

    private void load() {
        if (!Files.exists(configPath)) {
            return;
        }
        try {
            String json = Files.readString(configPath);
            SettingsData data = GSON.fromJson(json, SettingsData.class);
            if (data != null) {
                soundEnabled = data.soundEnabled;
                hudEnabled = data.hudEnabled;
                chatEnabled = data.chatEnabled;
                toastEnabled = data.toastEnabled;
                glowEnabled = data.glowEnabled;
                spawnerAlertsEnabled = data.spawnerAlertsEnabled;
                alertSound = data.alertSound == null ? DEFAULT_ALERT_SOUND : data.alertSound;
                soundVolume = clampVolume(data.soundVolume);
                GlowTargets.setEnabled(glowEnabled);
            }
        } catch (IOException | JsonParseException e) {
            e.printStackTrace();
        }
    }

    private void save() {
        SettingsData data = new SettingsData();
        data.soundEnabled = soundEnabled;
        data.hudEnabled = hudEnabled;
        data.chatEnabled = chatEnabled;
        data.toastEnabled = toastEnabled;
        data.glowEnabled = glowEnabled;
        data.spawnerAlertsEnabled = spawnerAlertsEnabled;
        data.alertSound = alertSound;
        data.soundVolume = soundVolume;
        try {
            Files.createDirectories(configPath.getParent());
            Files.writeString(configPath, GSON.toJson(data));
        } catch (IOException e) {
            e.printStackTrace();
        }
    }

    private static class SettingsData {
        boolean soundEnabled = true;
        boolean hudEnabled = true;
        boolean chatEnabled = true;
        boolean toastEnabled = true;
        boolean glowEnabled = true;
        boolean spawnerAlertsEnabled = false;
        String alertSound = DEFAULT_ALERT_SOUND;
        int soundVolume = 100;
    }
}
