package com.intruderalerts.client;

import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * On-screen list of the intruders currently in range (the same set that drives the glow
 * outline), with live distance, compass direction, and relative elevation. Registered as
 * a Fabric HUD element; 26.x draws HUD elements through the render-state extractor.
 */
public final class IntruderHud {
    private static final int MARGIN = 4;
    private static final int PADDING = 3;
    private static final int LINE_HEIGHT = 10;
    private static final double ELEVATION_THRESHOLD = 8.0;
    private static final String UP = " ▲";
    private static final String DOWN = " ▼";

    private IntruderHud() {
    }

    public static void register() {
        HudElementRegistry.addLast(Identifier.fromNamespaceAndPath("intruderalerts", "intruder_list"),
                (graphics, deltaTracker) -> render(graphics));
    }

    private static void render(GuiGraphicsExtractor graphics) {
        Minecraft client = Minecraft.getInstance();
        if (client.player == null || client.level == null || GuiUtil.isHudHidden(client)) {
            return;
        }
        if (!IntruderAlertsClient.isEnabled()) {
            return;
        }
        SettingsManager settings = IntruderAlertsClient.getSettingsManager();
        if (settings == null || !settings.isHudEnabled()) {
            return;
        }

        record Row(double distance, Component text) {
        }
        List<Row> rows = new ArrayList<>();
        for (AbstractClientPlayer player : client.level.players()) {
            if (!GlowTargets.isTarget(player.getUUID())) {
                continue;
            }
            double dx = player.getX() - client.player.getX();
            double dy = player.getY() - client.player.getY();
            double dz = player.getZ() - client.player.getZ();
            double distance = Math.sqrt(dx * dx + dy * dy + dz * dz);
            String elevation = dy > ELEVATION_THRESHOLD ? UP : dy < -ELEVATION_THRESHOLD ? DOWN : "";
            Component text = Component.empty()
                    .append(Component.literal(player.getName().getString()).withStyle(ChatFormatting.YELLOW))
                    .append(Component.literal(String.format(" %dm %s%s", Math.round(distance), Compass.cardinal(dx, dz), elevation))
                            .withStyle(ChatFormatting.GRAY));
            rows.add(new Row(distance, text));
        }
        if (rows.isEmpty()) {
            return;
        }
        rows.sort(Comparator.comparingDouble(Row::distance));

        Component header = Component.translatable("intruderalerts.hud.title", rows.size())
                .withStyle(ChatFormatting.RED, ChatFormatting.BOLD);
        int width = client.font.width(header);
        for (Row row : rows) {
            width = Math.max(width, client.font.width(row.text()));
        }

        int x = MARGIN + PADDING;
        int y = MARGIN + PADDING;
        int height = (rows.size() + 1) * LINE_HEIGHT;
        graphics.fill(MARGIN, MARGIN, MARGIN + width + PADDING * 2, MARGIN + height + PADDING * 2, 0x90000000);
        graphics.text(client.font, header, x, y, 0xFFFFFFFF, true);
        for (Row row : rows) {
            y += LINE_HEIGHT;
            graphics.text(client.font, row.text(), x, y, 0xFFFFFFFF, true);
        }
    }
}
