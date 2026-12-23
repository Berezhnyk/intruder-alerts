package com.intruderalerts.client;

import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.sounds.SoundEvent;

// 26.4 creates UI sounds from a registry holder instead of the SoundEvent itself.
public final class SoundCompat {

    public static SimpleSoundInstance forUI(SoundEvent sound, float volume) {
        return SimpleSoundInstance.forUI(BuiltInRegistries.SOUND_EVENT.wrapAsHolder(sound), 1.0f, volume);
    }
}
