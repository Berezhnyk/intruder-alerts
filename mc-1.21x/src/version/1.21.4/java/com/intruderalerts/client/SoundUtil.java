package com.intruderalerts.client;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.sound.PositionedSoundInstance;
import net.minecraft.sound.SoundEvent;

public class SoundUtil {

    public static void play(MinecraftClient client, SoundEvent sound, float volume) {
        client.getSoundManager().play(new AlertSound(PositionedSoundInstance.master(sound, 1.0f, volume), volume));
    }
}
