package com.intruderalerts.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Display;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.block.Blocks;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.Map;
import java.util.Set;

/**
 * Highlights monster spawners near the player and alerts once per spawner.
 *
 * <p>Blocks have no glow-outline path of their own, so each nearby spawner gets a client-only
 * block display entity showing a spawner at the same position. Its UUID goes into
 * {@link GlowTargets}, so the existing outline mixin draws it with the same through-walls glow as
 * an intruder. Display entities are neither pickable nor collidable, so the marker never gets in
 * the way of mining or using the real spawner.
 */
public class SpawnerTracker {
    // Negative ids never collide with the server-assigned (positive) entity ids.
    private static int nextMarkerId = -1_000_000;

    private final AlertManager alertManager;
    private final SettingsManager settingsManager;
    private final Map<BlockPos, Display.BlockDisplay> markers = new HashMap<>();
    private final Set<String> alerted = new HashSet<>();
    private ClientLevel markerLevel;

    public SpawnerTracker(AlertManager alertManager, SettingsManager settingsManager) {
        this.alertManager = alertManager;
        this.settingsManager = settingsManager;
    }

    /** Syncs markers with the spawners currently in range and alerts on newly found ones. */
    public void update(Minecraft client, Set<BlockPos> spawners, String dimension) {
        ClientLevel level = client.level;
        if (level != markerLevel) {
            // World/dimension switch: the old level (and its marker entities) is gone already.
            dropMarkers();
            markerLevel = level;
        }

        if (!settingsManager.isSpawnerAlertsEnabled()) {
            // Drops existing markers below. Nothing is recorded as announced, so spawners still in
            // range are announced once the setting is turned back on.
            spawners = Set.of();
        }

        // Markers only exist to carry the outline, so there are none while it is turned off.
        boolean glow = settingsManager.isGlowEnabled();
        Iterator<Map.Entry<BlockPos, Display.BlockDisplay>> it = markers.entrySet().iterator();
        while (it.hasNext()) {
            Map.Entry<BlockPos, Display.BlockDisplay> entry = it.next();
            if (!glow || !spawners.contains(entry.getKey())) {
                removeMarker(level, entry.getValue());
                it.remove();
            }
        }

        for (BlockPos pos : spawners) {
            if (glow && !markers.containsKey(pos)) {
                markers.put(pos, addMarker(level, pos));
            }
            if (alerted.add(dimension + "|" + pos.asLong())) {
                alertManager.alertSpawner(pos.getX(), pos.getY(), pos.getZ());
            }
        }
    }

    /** Removes all markers (tracking disabled, or the player entered a safe zone). */
    public void clear(Minecraft client) {
        if (client.level != null && client.level == markerLevel) {
            for (Display.BlockDisplay marker : markers.values()) {
                removeMarker(markerLevel, marker);
            }
        }
        dropMarkers();
    }

    /** Forgets everything, including which spawners were already announced (left the world). */
    public void reset() {
        dropMarkers();
        markerLevel = null;
        alerted.clear();
    }

    private void dropMarkers() {
        for (Display.BlockDisplay marker : markers.values()) {
            GlowTargets.set(marker.getUUID(), false);
        }
        markers.clear();
    }

    private static Display.BlockDisplay addMarker(ClientLevel level, BlockPos pos) {
        Display.BlockDisplay marker = new Display.BlockDisplay(EntityCompat.blockDisplay(), level);
        marker.setId(nextMarkerId--);
        marker.snapTo(pos.getX(), pos.getY(), pos.getZ());
        marker.setBlockState(Blocks.SPAWNER.defaultBlockState());
        level.addEntity(marker);
        GlowTargets.set(marker.getUUID(), true);
        return marker;
    }

    private static void removeMarker(ClientLevel level, Display.BlockDisplay marker) {
        GlowTargets.set(marker.getUUID(), false);
        level.removeEntity(marker.getId(), Entity.RemovalReason.DISCARDED);
    }
}
