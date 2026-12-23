package com.intruderalerts.mixin.client;

import com.intruderalerts.client.GlowTargets;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Forces a glowing outline on tracked intruders. {@code shouldEntityAppearGlowing(Entity)} (the
 * Mojmap-era equivalent of {@code hasOutline}) is the gate the level renderer uses to decide whether
 * to draw the glow silhouette, so returning {@code true} here makes an intruder render exactly like a
 * target hit by a Spectral Arrow — without touching the synced Glowing flag (which the client can't
 * set locally).
 */
@Mixin(Minecraft.class)
public class MinecraftMixin {

    @Inject(method = "shouldEntityAppearGlowing", at = @At("HEAD"), cancellable = true)
    private void intruderalerts$outlineIntruders(Entity entity, CallbackInfoReturnable<Boolean> cir) {
        if (GlowTargets.isTarget(entity.getUUID())) {
            cir.setReturnValue(true);
        }
    }
}
