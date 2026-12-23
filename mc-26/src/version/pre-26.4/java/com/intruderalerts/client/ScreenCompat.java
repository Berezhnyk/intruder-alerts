package com.intruderalerts.client;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.ObjectSelectionList;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

// Before 26.4, render methods are passed the mouse position and tick delta.
public abstract class ScreenCompat extends Screen {

    protected ScreenCompat(Component title) {
        super(title);
    }

    /** Draws on top of the screen's background and widgets. */
    protected abstract void drawForeground(GuiGraphicsExtractor graphics);

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        super.extractRenderState(graphics, mouseX, mouseY, partialTick);
        drawForeground(graphics);
    }

    public abstract static class Row<E extends Row<E>> extends ObjectSelectionList.Entry<E> {

        protected abstract void drawRow(GuiGraphicsExtractor graphics);

        @Override
        public void extractContent(GuiGraphicsExtractor graphics, int mouseX, int mouseY, boolean hovered, float partialTick) {
            drawRow(graphics);
        }
    }
}
