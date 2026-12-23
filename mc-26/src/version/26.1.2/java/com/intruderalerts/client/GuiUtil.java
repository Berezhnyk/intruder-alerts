package com.intruderalerts.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.components.toasts.ToastManager;

// 26.1.x: the toast manager still hangs off Minecraft, and HUD visibility is the hideGui option.
public final class GuiUtil {

    public static ToastManager toastManager(Minecraft client) {
        return client.getToastManager();
    }

    public static boolean isHudHidden(Minecraft client) {
        return client.options.hideGui;
    }

    public static Screen currentScreen(Minecraft client) {
        return client.screen;
    }
}
