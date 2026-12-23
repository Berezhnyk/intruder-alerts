package com.intruderalerts.client;

import net.minecraft.client.Minecraft;
import net.minecraft.sounds.SoundEvent;

public class SoundUtil {

    public static void play(Minecraft client, SoundEvent sound, float volume) {
        client.getSoundManager().play(new AlertSound(SoundCompat.forUI(sound, volume), volume));
    }
}
