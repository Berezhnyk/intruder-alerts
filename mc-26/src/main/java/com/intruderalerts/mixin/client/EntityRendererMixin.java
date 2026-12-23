package com.intruderalerts.mixin.client;

import com.intruderalerts.client.Exemptions;
import com.llamalad7.mixinextras.sugar.Local;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Hides exempt players from the world entirely. {@code shouldRender} is the gate the level
 * extractor checks before pulling an entity into the frame's render state, so returning
 * {@code false} here skips the model, shadow, nametag, and outline in one place. Targets the
 * generic {@code EntityRenderer} because the player renderer ({@code AvatarRenderer}) never
 * overrides {@code shouldRender}.
 *
 * <p>The local player also flows through this method (F5 third person), so it is excluded: the
 * exempt account still renders normally to itself.
 *
 * <p>The entity is captured with {@code @Local(argsOnly = true)} instead of mirroring the full
 * parameter list, because 26.3 appended a {@code float} to {@code shouldRender}'s signature; this
 * keeps one handler valid on 26.1.2, 26.2 and 26.3.
 */
@Mixin(EntityRenderer.class)
public class EntityRendererMixin {

    @Inject(method = "shouldRender", at = @At("HEAD"), cancellable = true)
    private void intruderalerts$hideExemptPlayer(CallbackInfoReturnable<Boolean> cir,
            @Local(argsOnly = true) Entity entity) {
        if (entity instanceof AbstractClientPlayer
                && !(entity instanceof LocalPlayer)
                && Exemptions.isExempt(entity.getUUID(), entity.getName().getString())) {
            cir.setReturnValue(false);
        }
    }
}
