package com.intruderalerts.client;

import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.minecraft.util.Identifier;

public class HudUtil {

    public static void registerHud() {
        HudElementRegistry.addLast(Identifier.of("intruderalerts", "intruder_list"),
                (context, tickCounter) -> IntruderHud.render(context));
    }
}
