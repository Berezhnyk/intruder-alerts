package com.intruderalerts.client;

import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.widget.AlwaysSelectedEntryListWidget;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.util.InputUtil;
import net.minecraft.text.Text;
import org.lwjgl.glfw.GLFW;

// 1.21.4: string key categories, raw keyCode/scanCode input, and list entries that receive
// their bounds as render() arguments.
public final class ScreenCompat {

    private ScreenCompat() {
    }

    public static KeyBinding createOpenKey() {
        return new KeyBinding("key.intruderalerts.open", InputUtil.Type.KEYSYM, GLFW.GLFW_KEY_I,
                "key.category.intruderalerts.main");
    }

    /** Screen that closes when the open key is pressed again, unless {@link #canCloseWithOpenKey()} says no. */
    public abstract static class KeyClosableScreen extends net.minecraft.client.gui.screen.Screen {
        protected KeyClosableScreen(Text title) {
            super(title);
        }

        protected abstract boolean canCloseWithOpenKey();

        @Override
        public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
            if (canCloseWithOpenKey() && IntruderAlertsClient.getOpenKey().matchesKey(keyCode, scanCode)) {
                close();
                return true;
            }
            return super.keyPressed(keyCode, scanCode, modifiers);
        }
    }

    public abstract static class ListEntry<E extends ListEntry<E>> extends AlwaysSelectedEntryListWidget.Entry<E> {
        protected abstract void renderRow(DrawContext context, int left, int top, int right);

        protected abstract void onClicked();

        @Override
        public void render(DrawContext context, int index, int y, int x, int entryWidth, int entryHeight,
                           int mouseX, int mouseY, boolean hovered, float tickDelta) {
            renderRow(context, x, y, x + entryWidth - 4);
        }

        @Override
        public boolean mouseClicked(double mouseX, double mouseY, int button) {
            onClicked();
            return true;
        }
    }
}
