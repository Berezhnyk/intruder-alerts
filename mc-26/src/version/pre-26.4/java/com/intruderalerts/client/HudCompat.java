package com.intruderalerts.client;

import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.resources.Identifier;

import java.util.function.Consumer;

// Before 26.4, render methods are passed the mouse position and tick delta.
public final class HudCompat {

    public static void addLast(Identifier id, Consumer<GuiGraphicsExtractor> renderer) {
        HudElementRegistry.addLast(id, (graphics, deltaTracker) -> renderer.accept(graphics));
    }
}
