package com.intruderalerts.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.components.toasts.ToastManager;

// 26.2 moved the toast manager and HUD visibility onto Gui/Hud.
public final class GuiUtil {

    public static ToastManager toastManager(Minecraft client) {
        return client.gui.toastManager();
    }

    public static boolean isHudHidden(Minecraft client) {
        return client.gui.hud.isHidden();
    }

    public static Screen currentScreen(Minecraft client) {
        return client.gui.screen();
    }
}
