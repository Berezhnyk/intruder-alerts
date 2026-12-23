package com.intruderalerts.client;

import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.sounds.SoundEvent;

// Before 26.4, UI sounds are created straight from the SoundEvent.
public final class SoundCompat {

    public static SimpleSoundInstance forUI(SoundEvent sound, float volume) {
        return SimpleSoundInstance.forUI(sound, 1.0f, volume);
    }
}
