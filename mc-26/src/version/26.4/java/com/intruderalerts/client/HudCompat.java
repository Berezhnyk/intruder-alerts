package com.intruderalerts.client;

import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.resources.Identifier;

import java.util.function.Consumer;

// 26.4 moved the mouse position and tick delta from render method parameters onto GuiGraphicsExtractor.
public final class HudCompat {

    public static void addLast(Identifier id, Consumer<GuiGraphicsExtractor> renderer) {
        HudElementRegistry.addLast(id, renderer::accept);
    }
}
