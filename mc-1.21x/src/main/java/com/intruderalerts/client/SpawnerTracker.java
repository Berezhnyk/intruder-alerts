package com.intruderalerts.client;

import net.minecraft.block.Blocks;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.decoration.DisplayEntity;
import net.minecraft.util.math.BlockPos;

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
    private final Map<BlockPos, DisplayEntity.BlockDisplayEntity> markers = new HashMap<>();
    private final Set<String> alerted = new HashSet<>();
    private ClientWorld markerWorld;

    public SpawnerTracker(AlertManager alertManager, SettingsManager settingsManager) {
        this.alertManager = alertManager;
        this.settingsManager = settingsManager;
    }

    /** Syncs markers with the spawners currently in range and alerts on newly found ones. */
    public void update(MinecraftClient client, Set<BlockPos> spawners, String dimension) {
        ClientWorld world = client.world;
        if (world != markerWorld) {
            // World/dimension switch: the old world (and its marker entities) is gone already.
            dropMarkers();
            markerWorld = world;
        }

        if (!settingsManager.isSpawnerAlertsEnabled()) {
            // Drops existing markers below. Nothing is recorded as announced, so spawners still in
            // range are announced once the setting is turned back on.
            spawners = Set.of();
        }

        // Markers only exist to carry the outline, so there are none while it is turned off.
        boolean glow = settingsManager.isGlowEnabled();
        Iterator<Map.Entry<BlockPos, DisplayEntity.BlockDisplayEntity>> it = markers.entrySet().iterator();
        while (it.hasNext()) {
            Map.Entry<BlockPos, DisplayEntity.BlockDisplayEntity> entry = it.next();
            if (!glow || !spawners.contains(entry.getKey())) {
                removeMarker(world, entry.getValue());
                it.remove();
            }
        }

        for (BlockPos pos : spawners) {
            if (glow && !markers.containsKey(pos)) {
                markers.put(pos, addMarker(world, pos));
            }
            if (alerted.add(dimension + "|" + pos.asLong())) {
                alertManager.alertSpawner(pos.getX(), pos.getY(), pos.getZ());
            }
        }
    }

    /** Removes all markers (tracking disabled, or the player entered a safe zone). */
    public void clear(MinecraftClient client) {
        if (client.world != null && client.world == markerWorld) {
            for (DisplayEntity.BlockDisplayEntity marker : markers.values()) {
                removeMarker(markerWorld, marker);
            }
        }
        dropMarkers();
    }

    /** Forgets everything, including which spawners were already announced (left the world). */
    public void reset() {
        dropMarkers();
        markerWorld = null;
        alerted.clear();
    }

    private void dropMarkers() {
        for (DisplayEntity.BlockDisplayEntity marker : markers.values()) {
            GlowTargets.set(marker.getUuid(), false);
        }
        markers.clear();
    }

    private static DisplayEntity.BlockDisplayEntity addMarker(ClientWorld world, BlockPos pos) {
        DisplayEntity.BlockDisplayEntity marker = new DisplayEntity.BlockDisplayEntity(EntityType.BLOCK_DISPLAY, world);
        marker.setId(nextMarkerId--);
        marker.refreshPositionAndAngles(pos.getX(), pos.getY(), pos.getZ(), 0.0f, 0.0f);
        marker.setBlockState(Blocks.SPAWNER.getDefaultState());
        world.addEntity(marker);
        GlowTargets.set(marker.getUuid(), true);
        return marker;
    }

    private static void removeMarker(ClientWorld world, DisplayEntity.BlockDisplayEntity marker) {
        GlowTargets.set(marker.getUuid(), false);
        world.removeEntity(marker.getId(), Entity.RemovalReason.DISCARDED);
    }
}
