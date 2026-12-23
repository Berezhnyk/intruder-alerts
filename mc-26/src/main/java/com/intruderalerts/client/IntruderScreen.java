package com.intruderalerts.client;

import com.intruderalerts.core.TelemetryManager;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.CycleButton;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.ObjectSelectionList;
import net.minecraft.client.gui.screens.ConfirmScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * Main mod screen, opened with /intruder, the "Open IntruderAlerts" key (default I) or ModMenu.
 * Two tabs: a searchable sighting history (with trust / clear actions) and the settings toggles.
 * Tabs are plain buttons rather than the vanilla TabNavigationBar, whose API differs between
 * 26.1.x and 26.2+.
 */
public class IntruderScreen extends Screen {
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
    private EditBox searchBox;
    private Button trustButton;
    private int historyRevision = -1;

    public IntruderScreen(Screen parent) {
        this(parent, null);
    }

    public IntruderScreen(Screen parent, Tab initialTab) {
        super(Component.translatable("intruderalerts.screen.title"));
        this.parent = parent;
        this.tab = initialTab == null ? lastTab : initialTab;
    }

    @Override
    protected void init() {
        // Drop widgets from the previous tab; rebuildWidgets() clears them from the screen, not these fields.
        historyList = null;
        searchBox = null;
        trustButton = null;

        int tabsX = this.width / 2 - TAB_WIDTH;
        Button historyTab = addRenderableWidget(Button.builder(Component.translatable("intruderalerts.screen.tab.history"),
                        button -> switchTab(Tab.HISTORY))
                .bounds(tabsX, TABS_Y, TAB_WIDTH, BUTTON_HEIGHT).build());
        Button settingsTab = addRenderableWidget(Button.builder(Component.translatable("intruderalerts.screen.tab.settings"),
                        button -> switchTab(Tab.SETTINGS))
                .bounds(tabsX + TAB_WIDTH, TABS_Y, TAB_WIDTH, BUTTON_HEIGHT).build());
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

        searchBox = new EditBox(this.font, left, CONTENT_Y, contentWidth, BUTTON_HEIGHT,
                Component.translatable("intruderalerts.screen.history.search"));
        searchBox.setHint(Component.translatable("intruderalerts.screen.history.search").withStyle(ChatFormatting.DARK_GRAY));
        searchBox.setMaxLength(36);
        searchBox.setValue(filter);
        searchBox.setResponder(value -> {
            filter = value;
            refreshHistory();
        });
        addRenderableWidget(searchBox);

        int listTop = CONTENT_Y + BUTTON_HEIGHT + 4;
        historyList = new HistoryList(this.minecraft, this.width, Math.max(0, footerY - 4 - listTop), listTop, contentWidth);
        addRenderableWidget(historyList);
        historyRevision = -1;
        refreshHistory();

        int buttonWidth = Math.min(120, (this.width - 40) / 3);
        int buttonsX = this.width / 2 - (buttonWidth * 3 + 8) / 2;
        trustButton = addRenderableWidget(Button.builder(Component.translatable("intruderalerts.screen.history.trust"),
                        button -> trustSelected())
                .bounds(buttonsX, footerY, buttonWidth, BUTTON_HEIGHT).build());
        addRenderableWidget(Button.builder(Component.translatable("intruderalerts.screen.history.clear"),
                        button -> confirmClear())
                .bounds(buttonsX + buttonWidth + 4, footerY, buttonWidth, BUTTON_HEIGHT).build());
        addRenderableWidget(Button.builder(CommonComponents.GUI_DONE, button -> onClose())
                .bounds(buttonsX + (buttonWidth + 4) * 2, footerY, buttonWidth, BUTTON_HEIGHT).build());
        updateTrustButton();
    }

    private void initSettings() {
        int x = this.width / 2 - SETTING_WIDTH / 2;
        int y = CONTENT_Y + 4;

        addRenderableWidget(CycleButton.onOffBuilder(IntruderAlertsClient.isEnabled())
                .create(x, y, SETTING_WIDTH, BUTTON_HEIGHT, Component.translatable("intruderalerts.config.alerts"),
                        (button, value) -> IntruderAlertsClient.setEnabled(value)));
        y += ROW_SPACING;

        SettingsManager settings = IntruderAlertsClient.getSettingsManager();
        addRenderableWidget(CycleButton.onOffBuilder(settings.isSoundEnabled())
                .create(x, y, SETTING_WIDTH, BUTTON_HEIGHT, Component.translatable("intruderalerts.config.sound"),
                        (button, value) -> settings.setSoundEnabled(value)));
        y += ROW_SPACING;

        addRenderableWidget(CycleButton.onOffBuilder(settings.isHudEnabled())
                .create(x, y, SETTING_WIDTH, BUTTON_HEIGHT, Component.translatable("intruderalerts.config.hud"),
                        (button, value) -> settings.setHudEnabled(value)));
        y += ROW_SPACING;

        TelemetryManager telemetry = IntruderAlertsClient.getTelemetryManager();
        addRenderableWidget(CycleButton.onOffBuilder(telemetry.isEnabled())
                .create(x, y, SETTING_WIDTH, BUTTON_HEIGHT, Component.translatable("intruderalerts.config.telemetry"),
                        (button, value) -> telemetry.setEnabled(value)));

        addRenderableWidget(Button.builder(CommonComponents.GUI_DONE, button -> onClose())
                .bounds(this.width / 2 - SETTING_WIDTH / 2, this.height - 28, SETTING_WIDTH, BUTTON_HEIGHT)
                .build());
    }

    private void switchTab(Tab newTab) {
        tab = newTab;
        lastTab = newTab;
        rebuildWidgets();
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

        HistoryManager.HistoryEntry previouslySelected = historyList.getSelected() == null ? null : historyList.getSelected().entry;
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
        HistoryRow selected = historyList == null ? null : historyList.getSelected();
        UUID uuid = selected == null ? null : selected.uuid();
        trustButton.active = uuid != null && !IntruderAlertsClient.getTrustManager().isTrusted(uuid);
    }

    private void trustSelected() {
        HistoryRow selected = historyList.getSelected();
        UUID uuid = selected == null ? null : selected.uuid();
        if (uuid == null) {
            return;
        }
        String name = selected.entry.name == null ? uuid.toString() : selected.entry.name;
        IntruderAlertsClient.getTrustManager().trust(uuid, name);
        updateTrustButton();
    }

    private void confirmClear() {
        this.minecraft.setScreenAndShow(new ConfirmScreen(confirmed -> {
            if (confirmed) {
                IntruderAlertsClient.getHistoryManager().clear();
            }
            this.minecraft.setScreenAndShow(this);
        }, Component.translatable("intruderalerts.screen.history.clear.title"),
                Component.translatable("intruderalerts.screen.history.clear.message")));
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        // Same key that opened the screen closes it, unless the player is typing in the search box.
        if (!(getFocused() instanceof EditBox) && IntruderAlertsClient.getOpenKey().matches(event)) {
            onClose();
            return true;
        }
        return super.keyPressed(event);
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        super.extractRenderState(graphics, mouseX, mouseY, partialTick);
        graphics.centeredText(this.font, this.title, this.width / 2, 10, 0xFFFFFFFF);

        if (tab == Tab.HISTORY && historyList != null && historyList.children().isEmpty()) {
            Component empty = searchBox.getValue().isBlank()
                    ? Component.translatable("intruderalerts.command.history.empty")
                    : Component.translatable("intruderalerts.command.history.not_found",
                    Component.literal(searchBox.getValue().trim()).withStyle(ChatFormatting.YELLOW));
            graphics.centeredText(this.font, empty.copy().withStyle(ChatFormatting.GRAY),
                    this.width / 2, historyList.getY() + 20, 0xFFFFFFFF);
        } else if (tab == Tab.SETTINGS) {
            int y = CONTENT_Y + 4 + ROW_SPACING * 4 + 8;
            graphics.centeredText(this.font,
                    Component.translatable("intruderalerts.screen.settings.key_hint",
                            IntruderAlertsClient.getOpenKey().getTranslatedKeyMessage().copy().withStyle(ChatFormatting.YELLOW))
                            .withStyle(ChatFormatting.GRAY),
                    this.width / 2, y, 0xFFFFFFFF);
            graphics.centeredText(this.font,
                    Component.translatable("intruderalerts.config.hint").withStyle(ChatFormatting.GRAY),
                    this.width / 2, y + 12, 0xFFFFFFFF);
        }
    }

    @Override
    public void onClose() {
        this.minecraft.setScreenAndShow(parent);
    }

    private class HistoryList extends ObjectSelectionList<HistoryRow> {
        private final int rowWidth;

        HistoryList(Minecraft minecraft, int width, int height, int y, int rowWidth) {
            super(minecraft, width, height, y, 26);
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

    private class HistoryRow extends ObjectSelectionList.Entry<HistoryRow> {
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
        public Component getNarration() {
            return Component.literal(displayName());
        }

        @Override
        public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
            historyList.setSelected(this);
            return true;
        }

        @Override
        public void extractContent(GuiGraphicsExtractor graphics, int mouseX, int mouseY, boolean hovered, float partialTick) {
            int x = getContentX();
            int y = getContentY();
            int right = getContentRight();
            long now = System.currentTimeMillis();

            UUID uuid = uuid();
            boolean trusted = uuid != null && IntruderAlertsClient.getTrustManager().isTrusted(uuid);
            Component name = Component.literal(displayName()).withStyle(trusted ? ChatFormatting.GREEN : ChatFormatting.YELLOW);
            if (trusted) {
                name = name.copy().append(Component.translatable("intruderalerts.screen.history.trusted_suffix")
                        .withStyle(ChatFormatting.DARK_GREEN));
            }
            graphics.text(font, name, x, y, 0xFFFFFFFF, false);

            Component status;
            if (entry.exitedAt == null) {
                status = Component.translatable("intruderalerts.command.history.row_open").withStyle(ChatFormatting.GREEN)
                        .append(Component.literal(" · " + HistoryFormat.duration(now - entry.enteredAt)).withStyle(ChatFormatting.GRAY));
            } else {
                boolean loggedOut = HistoryManager.EXIT_LOGGED_OUT.equals(entry.exitReason);
                status = Component.translatable(loggedOut
                                ? "intruderalerts.command.history.exit_logout"
                                : "intruderalerts.command.history.exit_range")
                        .withStyle(loggedOut ? ChatFormatting.RED : ChatFormatting.AQUA)
                        .append(Component.literal(" · ").withStyle(ChatFormatting.GRAY))
                        .append(Component.translatable("intruderalerts.screen.history.ago",
                                HistoryFormat.duration(now - entry.exitedAt)).withStyle(ChatFormatting.GRAY));
            }
            graphics.text(font, status, right - font.width(status), y, 0xFFFFFFFF, false);

            long stayed = (entry.exitedAt == null ? now : entry.exitedAt) - entry.enteredAt;
            String details = HistoryFormat.time(entry.enteredAt)
                    + " · " + HistoryFormat.coords(entry.enterX, entry.enterY, entry.enterZ, entry.enterDimension)
                    + " · " + HistoryFormat.duration(stayed);
            graphics.text(font, font.plainSubstrByWidth(details, right - x), x, y + 12, 0xFFA0A0A0, false);
        }
    }
}
