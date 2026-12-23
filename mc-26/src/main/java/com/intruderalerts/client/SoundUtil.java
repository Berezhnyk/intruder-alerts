package com.intruderalerts.client;

import net.minecraft.client.Minecraft;
import net.minecraft.sounds.SoundEvents;

public class SoundUtil {

    public static void playAlert(Minecraft client) {
        client.getSoundManager().play(
                SoundCompat.forUI(SoundEvents.ENDER_DRAGON_GROWL)
        );
    }

    public static void playSpawnerAlert(Minecraft client) {
        client.getSoundManager().play(
                SoundCompat.forUI(SoundEvents.EXPERIENCE_ORB_PICKUP)
        );
    }
}
