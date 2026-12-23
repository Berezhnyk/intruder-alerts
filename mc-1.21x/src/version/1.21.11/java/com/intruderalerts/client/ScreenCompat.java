package com.intruderalerts.client;

import net.minecraft.client.gui.Click;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.widget.AlwaysSelectedEntryListWidget;
import net.minecraft.client.input.KeyInput;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.util.InputUtil;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;
import org.lwjgl.glfw.GLFW;

// 1.21.9+: registered key categories, KeyInput/Click input events, and list entries that know
// their own content bounds.
public final class ScreenCompat {

    private ScreenCompat() {
    }

    public static KeyBinding createOpenKey() {
        return new KeyBinding("key.intruderalerts.open", InputUtil.Type.KEYSYM, GLFW.GLFW_KEY_I,
                KeyBinding.Category.create(Identifier.of("intruderalerts", "main")));
    }

    /** Screen that closes when the open key is pressed again, unless {@link #canCloseWithOpenKey()} says no. */
    public abstract static class KeyClosableScreen extends net.minecraft.client.gui.screen.Screen {
        protected KeyClosableScreen(Text title) {
            super(title);
        }

        protected abstract boolean canCloseWithOpenKey();

        @Override
        public boolean keyPressed(KeyInput input) {
            if (canCloseWithOpenKey() && IntruderAlertsClient.getOpenKey().matchesKey(input)) {
                close();
                return true;
            }
            return super.keyPressed(input);
        }
    }

    public abstract static class ListEntry<E extends ListEntry<E>> extends AlwaysSelectedEntryListWidget.Entry<E> {
        protected abstract void renderRow(DrawContext context, int left, int top, int right);

        protected abstract void onClicked();

        @Override
        public void render(DrawContext context, int mouseX, int mouseY, boolean hovered, float tickDelta) {
            renderRow(context, getContentX(), getContentY(), getContentRightEnd());
        }

        @Override
        public boolean mouseClicked(Click click, boolean doubled) {
            onClicked();
            return true;
        }
    }
}
