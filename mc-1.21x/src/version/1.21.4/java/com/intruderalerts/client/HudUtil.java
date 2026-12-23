package com.intruderalerts.client;

import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;

public class HudUtil {

    public static void registerHud() {
        HudRenderCallback.EVENT.register((context, tickCounter) -> IntruderHud.render(context));
    }
}
