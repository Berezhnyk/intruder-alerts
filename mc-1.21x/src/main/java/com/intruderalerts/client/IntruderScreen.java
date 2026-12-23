package com.intruderalerts.client;

import com.intruderalerts.core.TelemetryManager;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.ConfirmScreen;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.AlwaysSelectedEntryListWidget;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.client.gui.widget.CyclingButtonWidget;
import net.minecraft.client.gui.widget.TextFieldWidget;
import net.minecraft.screen.ScreenTexts;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * Main mod screen, opened with /intruder, the "Open IntruderAlerts" key (default I) or ModMenu.
 * Two tabs: a searchable sighting history (with trust / clear actions) and the settings toggles.
 * Input handling and list-row rendering differ between 1.21.4 and 1.21.11, so those live in the
 * per-version {@link ScreenCompat}.
 */
public class IntruderScreen extends ScreenCompat.KeyClosableScreen {
    public enum Tab { HISTORY, SETTINGS }

    private static final int BUTTON_HEIGHT = 20;
    private static final int TAB_WIDTH = 100;
    private static final int SETTING_WIDTH = 200;
    private static final int ROW_SPACING = 24;
    private static final int TABS_Y = 24;
    private static final int CONTENT_Y = 52;

    // Remembered for the session so reopening lands on the tab the player last used.
    private static Tab lastTab = Tab.HISTORY;

    private final Screen parent;
    private Tab tab;
    // Survives tab switches and the clear-confirmation round trip, but not reopening the screen.
    private String filter = "";

    private HistoryList historyList;
    private TextFieldWidget searchBox;
    private ButtonWidget trustButton;
    private int historyRevision = -1;

    public IntruderScreen(Screen parent) {
        this(parent, null);
    }

    public IntruderScreen(Screen parent, Tab initialTab) {
        super(Text.translatable("intruderalerts.screen.title"));
        this.parent = parent;
        this.tab = initialTab == null ? lastTab : initialTab;
    }

    @Override
    protected void init() {
        // Drop widgets from the previous tab; clearAndInit() clears them from the screen, not these fields.
        historyList = null;
        searchBox = null;
        trustButton = null;

        int tabsX = this.width / 2 - TAB_WIDTH;
        ButtonWidget historyTab = addDrawableChild(ButtonWidget.builder(Text.translatable("intruderalerts.screen.tab.history"),
                        button -> switchTab(Tab.HISTORY))
                .dimensions(tabsX, TABS_Y, TAB_WIDTH, BUTTON_HEIGHT).build());
        ButtonWidget settingsTab = addDrawableChild(ButtonWidget.builder(Text.translatable("intruderalerts.screen.tab.settings"),
                        button -> switchTab(Tab.SETTINGS))
                .dimensions(tabsX + TAB_WIDTH, TABS_Y, TAB_WIDTH, BUTTON_HEIGHT).build());
        // The selected tab is shown as a pressed (inactive) button.
        historyTab.active = tab != Tab.HISTORY;
        settingsTab.active = tab != Tab.SETTINGS;

        if (tab == Tab.HISTORY) {
            initHistory();
        } else {
            initSettings();
        }
    }

    private void initHistory() {
        int footerY = this.height - 28;
        int contentWidth = Math.min(this.width - 20, 400);
        int left = this.width / 2 - contentWidth / 2;

        searchBox = new TextFieldWidget(this.textRenderer, left, CONTENT_Y, contentWidth, BUTTON_HEIGHT,
                Text.translatable("intruderalerts.screen.history.search"));
        searchBox.setPlaceholder(Text.translatable("intruderalerts.screen.history.search").formatted(Formatting.DARK_GRAY));
        searchBox.setMaxLength(36);
        searchBox.setText(filter);
        searchBox.setChangedListener(value -> {
            filter = value;
            refreshHistory();
        });
        addDrawableChild(searchBox);

        int listTop = CONTENT_Y + BUTTON_HEIGHT + 4;
        historyList = new HistoryList(this.client, this.width, Math.max(0, footerY - 4 - listTop), listTop, contentWidth);
        addDrawableChild(historyList);
        historyRevision = -1;
        refreshHistory();

        int buttonWidth = Math.min(120, (this.width - 40) / 3);
        int buttonsX = this.width / 2 - (buttonWidth * 3 + 8) / 2;
        trustButton = addDrawableChild(ButtonWidget.builder(Text.translatable("intruderalerts.screen.history.trust"),
                        button -> trustSelected())
                .dimensions(buttonsX, footerY, buttonWidth, BUTTON_HEIGHT).build());
        addDrawableChild(ButtonWidget.builder(Text.translatable("intruderalerts.screen.history.clear"),
                        button -> confirmClear())
                .dimensions(buttonsX + buttonWidth + 4, footerY, buttonWidth, BUTTON_HEIGHT).build());
        addDrawableChild(ButtonWidget.builder(ScreenTexts.DONE, button -> close())
                .dimensions(buttonsX + (buttonWidth + 4) * 2, footerY, buttonWidth, BUTTON_HEIGHT).build());
        updateTrustButton();
    }

    private void initSettings() {
        int x = this.width / 2 - SETTING_WIDTH / 2;
        int y = CONTENT_Y + 4;

        addDrawableChild(CyclingButtonWidget.onOffBuilder(IntruderAlertsClient.isEnabled())
                .build(x, y, SETTING_WIDTH, BUTTON_HEIGHT, Text.translatable("intruderalerts.config.alerts"),
                        (button, value) -> IntruderAlertsClient.setEnabled(value)));
        y += ROW_SPACING;

        SettingsManager settings = IntruderAlertsClient.getSettingsManager();
        addDrawableChild(CyclingButtonWidget.onOffBuilder(settings.isSoundEnabled())
                .build(x, y, SETTING_WIDTH, BUTTON_HEIGHT, Text.translatable("intruderalerts.config.sound"),
                        (button, value) -> settings.setSoundEnabled(value)));
        y += ROW_SPACING;

        addDrawableChild(CyclingButtonWidget.onOffBuilder(settings.isHudEnabled())
                .build(x, y, SETTING_WIDTH, BUTTON_HEIGHT, Text.translatable("intruderalerts.config.hud"),
                        (button, value) -> settings.setHudEnabled(value)));
        y += ROW_SPACING;

        TelemetryManager telemetry = IntruderAlertsClient.getTelemetryManager();
        addDrawableChild(CyclingButtonWidget.onOffBuilder(telemetry.isEnabled())
                .build(x, y, SETTING_WIDTH, BUTTON_HEIGHT, Text.translatable("intruderalerts.config.telemetry"),
                        (button, value) -> telemetry.setEnabled(value)));

        addDrawableChild(ButtonWidget.builder(ScreenTexts.DONE, button -> close())
                .dimensions(this.width / 2 - SETTING_WIDTH / 2, this.height - 28, SETTING_WIDTH, BUTTON_HEIGHT)
                .build());
    }

    private void switchTab(Tab newTab) {
        tab = newTab;
        lastTab = newTab;
        clearAndInit();
    }

    @Override
    public void tick() {
        super.tick();
        // New sightings / exits arrive while the screen is open (multiplayer doesn't pause).
        if (tab == Tab.HISTORY && historyRevision != IntruderAlertsClient.getHistoryManager().getRevision()) {
            refreshHistory();
        }
    }

    private void refreshHistory() {
        if (historyList == null) {
            return;
        }
        HistoryManager history = IntruderAlertsClient.getHistoryManager();
        historyRevision = history.getRevision();

        HistoryRow selected = historyList.getSelectedOrNull();
        HistoryManager.HistoryEntry previouslySelected = selected == null ? null : selected.entry;
        List<HistoryManager.HistoryEntry> all = history.getEntries();
        List<HistoryRow> rows = new ArrayList<>();
        HistoryRow reselect = null;
        for (int i = all.size() - 1; i >= 0; i--) {
            HistoryManager.HistoryEntry entry = all.get(i);
            if (HistoryFormat.matchesFilter(entry, filter)) {
                HistoryRow row = new HistoryRow(entry);
                rows.add(row);
                if (entry == previouslySelected) {
                    reselect = row;
                }
            }
        }
        historyList.replaceEntries(rows);
        historyList.setSelected(reselect);
        updateTrustButton();
    }

    private void updateTrustButton() {
        if (trustButton == null) {
            return;
        }
        HistoryRow selected = historyList == null ? null : historyList.getSelectedOrNull();
        UUID uuid = selected == null ? null : selected.uuid();
        trustButton.active = uuid != null && !IntruderAlertsClient.getTrustManager().isTrusted(uuid);
    }

    private void trustSelected() {
        HistoryRow selected = historyList.getSelectedOrNull();
        UUID uuid = selected == null ? null : selected.uuid();
        if (uuid == null) {
            return;
        }
        String name = selected.entry.name == null ? uuid.toString() : selected.entry.name;
        IntruderAlertsClient.getTrustManager().trust(uuid, name);
        updateTrustButton();
    }

    private void confirmClear() {
        this.client.setScreen(new ConfirmScreen(confirmed -> {
            if (confirmed) {
                IntruderAlertsClient.getHistoryManager().clear();
            }
            this.client.setScreen(this);
        }, Text.translatable("intruderalerts.screen.history.clear.title"),
                Text.translatable("intruderalerts.screen.history.clear.message")));
    }

    @Override
    protected boolean canCloseWithOpenKey() {
        // Same key that opened the screen closes it, unless the player is typing in the search box.
        return !(getFocused() instanceof TextFieldWidget);
    }

    @Override
    public void render(DrawContext context, int mouseX, int mouseY, float delta) {
        super.render(context, mouseX, mouseY, delta);
        context.drawCenteredTextWithShadow(this.textRenderer, this.title, this.width / 2, 10, 0xFFFFFFFF);

        if (tab == Tab.HISTORY && historyList != null && historyList.children().isEmpty()) {
            Text empty = searchBox.getText().isBlank()
                    ? Text.translatable("intruderalerts.command.history.empty")
                    : Text.translatable("intruderalerts.command.history.not_found",
                    Text.literal(searchBox.getText().trim()).formatted(Formatting.YELLOW));
            context.drawCenteredTextWithShadow(this.textRenderer, empty.copy().formatted(Formatting.GRAY),
                    this.width / 2, historyList.getY() + 20, 0xFFFFFFFF);
        } else if (tab == Tab.SETTINGS) {
            int y = CONTENT_Y + 4 + ROW_SPACING * 4 + 8;
            context.drawCenteredTextWithShadow(this.textRenderer,
                    Text.translatable("intruderalerts.screen.settings.key_hint",
                                    IntruderAlertsClient.getOpenKey().getBoundKeyLocalizedText().copy().formatted(Formatting.YELLOW))
                            .formatted(Formatting.GRAY),
                    this.width / 2, y, 0xFFFFFFFF);
            context.drawCenteredTextWithShadow(this.textRenderer,
                    Text.translatable("intruderalerts.config.hint").formatted(Formatting.GRAY),
                    this.width / 2, y + 12, 0xFFFFFFFF);
        }
    }

    @Override
    public void close() {
        this.client.setScreen(parent);
    }

    private class HistoryList extends AlwaysSelectedEntryListWidget<HistoryRow> {
        private final int rowWidth;

        HistoryList(MinecraftClient client, int width, int height, int y, int rowWidth) {
            super(client, width, height, y, 26);
            this.rowWidth = rowWidth;
        }

        @Override
        public int getRowWidth() {
            return rowWidth;
        }

        @Override
        public void setSelected(HistoryRow row) {
            super.setSelected(row);
            updateTrustButton();
        }
    }

    private class HistoryRow extends ScreenCompat.ListEntry<HistoryRow> {
        private final HistoryManager.HistoryEntry entry;

        HistoryRow(HistoryManager.HistoryEntry entry) {
            this.entry = entry;
        }

        UUID uuid() {
            try {
                return entry.uuid == null ? null : UUID.fromString(entry.uuid);
            } catch (IllegalArgumentException e) {
                return null;
            }
        }

        private String displayName() {
            return entry.name == null ? entry.uuid : entry.name;
        }

        @Override
        public Text getNarration() {
            return Text.literal(displayName());
        }

        @Override
        protected void onClicked() {
            historyList.setSelected(this);
        }

        @Override
        protected void renderRow(DrawContext context, int x, int y, int right) {
            long now = System.currentTimeMillis();

            UUID uuid = uuid();
            boolean trusted = uuid != null && IntruderAlertsClient.getTrustManager().isTrusted(uuid);
            Text name = Text.literal(displayName()).formatted(trusted ? Formatting.GREEN : Formatting.YELLOW);
            if (trusted) {
                name = name.copy().append(Text.translatable("intruderalerts.screen.history.trusted_suffix")
                        .formatted(Formatting.DARK_GREEN));
            }
            context.drawText(textRenderer, name, x, y, 0xFFFFFFFF, false);

            Text status;
            if (entry.exitedAt == null) {
                status = Text.translatable("intruderalerts.command.history.row_open").formatted(Formatting.GREEN)
                        .append(Text.literal(" · " + HistoryFormat.duration(now - entry.enteredAt)).formatted(Formatting.GRAY));
            } else {
                boolean loggedOut = HistoryManager.EXIT_LOGGED_OUT.equals(entry.exitReason);
                status = Text.translatable(loggedOut
                                ? "intruderalerts.command.history.exit_logout"
                                : "intruderalerts.command.history.exit_range")
                        .formatted(loggedOut ? Formatting.RED : Formatting.AQUA)
                        .append(Text.literal(" · ").formatted(Formatting.GRAY))
                        .append(Text.translatable("intruderalerts.screen.history.ago",
                                HistoryFormat.duration(now - entry.exitedAt)).formatted(Formatting.GRAY));
            }
            context.drawText(textRenderer, status, right - textRenderer.getWidth(status), y, 0xFFFFFFFF, false);

            long stayed = (entry.exitedAt == null ? now : entry.exitedAt) - entry.enteredAt;
            String details = HistoryFormat.time(entry.enteredAt)
                    + " · " + HistoryFormat.coords(entry.enterX, entry.enterY, entry.enterZ, entry.enterDimension)
                    + " · " + HistoryFormat.duration(stayed);
            context.drawText(textRenderer, textRenderer.trimToWidth(details, right - x), x, y + 12, 0xFFA0A0A0, false);
        }
    }
}
