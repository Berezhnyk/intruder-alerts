package com.intruderalerts.mixin.client;

import com.intruderalerts.client.Exemptions;
import net.minecraft.client.network.AbstractClientPlayerEntity;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.client.render.Frustum;
import net.minecraft.client.render.entity.EntityRenderer;
import net.minecraft.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Hides exempt players from the world entirely. {@code shouldRender} is the gate the world renderer
 * checks before extracting an entity's render state, so returning {@code false} here skips the
 * model, shadow, nametag, and outline in one place. Targets the generic {@code EntityRenderer}
 * because the player renderer never overrides {@code shouldRender}, and the dispatcher class was
 * renamed between 1.21.4 and 1.21.11 — this is the only target that compiles against both.
 *
 * <p>The local player also flows through this method (F5 third person), so it is excluded: the
 * exempt account still renders normally to itself.
 */
@Mixin(EntityRenderer.class)
public class EntityRendererMixin {

    @Inject(method = "shouldRender", at = @At("HEAD"), cancellable = true)
    private void intruderalerts$hideExemptPlayer(Entity entity, Frustum frustum,
            double x, double y, double z, CallbackInfoReturnable<Boolean> cir) {
        if (entity instanceof AbstractClientPlayerEntity
                && !(entity instanceof ClientPlayerEntity)
                && Exemptions.isExempt(entity.getUuid(), entity.getName().getString())) {
            cir.setReturnValue(false);
        }
    }
}
