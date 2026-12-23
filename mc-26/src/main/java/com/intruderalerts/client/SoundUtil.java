package com.intruderalerts.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.sounds.SoundEvents;

public class SoundUtil {

    public static void playAlert(Minecraft client) {
        client.getSoundManager().play(
                SimpleSoundInstance.forUI(SoundEvents.ENDER_DRAGON_GROWL, 1.0f, 1.0f)
        );
    }

    public static void playSpawnerAlert(Minecraft client) {
        client.getSoundManager().play(
                SimpleSoundInstance.forUI(SoundEvents.EXPERIENCE_ORB_PICKUP, 1.0f, 1.0f)
        );
    }
}
