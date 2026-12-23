package com.intruderalerts.client;

import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;

/**
 * A UI sound whose volume setting works for every sound. Some vanilla sounds have a built-in gain
 * above 1 (the bell's is 12) to carry further, and the engine caps the total at 1, so scaling them
 * directly would leave them at full loudness. This caps the built-in gain first.
 */
public class AlertSound extends SimpleSoundInstance {

    public AlertSound(SoundInstance base, float volume) {
        super(base.getIdentifier(), base.getSource(), volume, 1.0f, SoundInstance.createUnseededRandom(), false, 0,
                SoundInstance.Attenuation.NONE, 0.0, 0.0, 0.0, true);
    }

    @Override
    public float getVolume() {
        return Math.min(super.getVolume(), volume);
    }
}
