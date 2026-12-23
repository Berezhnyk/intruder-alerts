package com.intruderalerts.client;

import net.minecraft.client.sound.PositionedSoundInstance;
import net.minecraft.client.sound.SoundInstance;

/**
 * A UI sound whose volume setting works for every sound. Some vanilla sounds have a built-in gain
 * above 1 (the bell's is 12) to carry further, and the engine caps the total at 1, so scaling them
 * directly would leave them at full loudness. This caps the built-in gain first.
 */
public class AlertSound extends PositionedSoundInstance {

    public AlertSound(SoundInstance base, float volume) {
        super(base.getId(), base.getCategory(), volume, 1.0f, SoundInstance.createRandom(), false, 0,
                SoundInstance.AttenuationType.NONE, 0.0, 0.0, 0.0, true);
    }

    @Override
    public float getVolume() {
        return Math.min(super.getVolume(), volume);
    }
}
