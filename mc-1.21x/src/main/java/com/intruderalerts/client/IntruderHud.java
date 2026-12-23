package com.intruderalerts.client;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.network.AbstractClientPlayerEntity;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * On-screen list of the intruders currently in range (the same set that drives the glow
 * outline), with live distance, compass direction, and relative elevation. Drawn every
 * frame; registration is version-specific (see HudUtil in the per-version source dirs).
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

    public static void render(DrawContext context) {
        MinecraftClient client = MinecraftClient.getInstance();
        if (client.player == null || client.world == null || client.options.hudHidden) {
            return;
        }
        if (!IntruderAlertsClient.isEnabled()) {
            return;
        }
        SettingsManager settings = IntruderAlertsClient.getSettingsManager();
        if (settings == null || !settings.isHudEnabled()) {
            return;
        }

        record Row(double distance, Text text) {
        }
        List<Row> rows = new ArrayList<>();
        for (AbstractClientPlayerEntity player : client.world.getPlayers()) {
            if (!GlowTargets.isTarget(player.getUuid())) {
                continue;
            }
            double dx = player.getX() - client.player.getX();
            double dy = player.getY() - client.player.getY();
            double dz = player.getZ() - client.player.getZ();
            double distance = Math.sqrt(dx * dx + dy * dy + dz * dz);
            String elevation = dy > ELEVATION_THRESHOLD ? UP : dy < -ELEVATION_THRESHOLD ? DOWN : "";
            Text text = Text.empty()
                    .append(Text.literal(player.getName().getString()).formatted(Formatting.YELLOW))
                    .append(Text.literal(String.format(" %dm %s%s", Math.round(distance), Compass.cardinal(dx, dz), elevation))
                            .formatted(Formatting.GRAY));
            rows.add(new Row(distance, text));
        }
        if (rows.isEmpty()) {
            return;
        }
        rows.sort(Comparator.comparingDouble(Row::distance));

        Text header = Text.translatable("intruderalerts.hud.title", rows.size()).formatted(Formatting.RED, Formatting.BOLD);
        int width = client.textRenderer.getWidth(header);
        for (Row row : rows) {
            width = Math.max(width, client.textRenderer.getWidth(row.text()));
        }

        int x = MARGIN + PADDING;
        int y = MARGIN + PADDING;
        int height = (rows.size() + 1) * LINE_HEIGHT;
        context.fill(MARGIN, MARGIN, MARGIN + width + PADDING * 2, MARGIN + height + PADDING * 2, 0x90000000);
        context.drawTextWithShadow(client.textRenderer, header, x, y, 0xFFFFFFFF);
        for (Row row : rows) {
            y += LINE_HEIGHT;
            context.drawTextWithShadow(client.textRenderer, row.text(), x, y, 0xFFFFFFFF);
        }
    }
}
