package com.intruderalerts.mixin.client;

import com.intruderalerts.client.GlowTargets;
import net.minecraft.client.MinecraftClient;
import net.minecraft.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Forces a glowing outline on tracked intruders. {@code hasOutline(Entity)} is the gate the world
 * renderer uses to decide whether to draw the glow silhouette, so returning {@code true} here makes
 * an intruder render exactly like a target hit by a Spectral Arrow — without touching the synced
 * Glowing data-tracker flag (which the client can't set locally).
 */
@Mixin(MinecraftClient.class)
public class MinecraftClientMixin {

    @Inject(method = "hasOutline", at = @At("HEAD"), cancellable = true)
    private void intruderalerts$outlineIntruders(Entity entity, CallbackInfoReturnable<Boolean> cir) {
        if (GlowTargets.isTarget(entity.getUuid())) {
            cir.setReturnValue(true);
        }
    }
}
