package com.intruderalerts.client;

import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Client-local registry of player UUIDs that should be drawn with a glowing outline
 * (Spectral Arrow / Glowing-effect style — a white silhouette visible through walls).
 *
 * <p>The outline cannot be produced with {@code Entity#setGlowing} client-side: in both the
 * Yarn (1.21.x) and Mojmap (26.x) eras the client reads the server-synced data-tracker flag,
 * not the local field that setter writes. Instead, {@code PlayerTracker} keeps this set in sync
 * with the currently-nearby intruders, and the era-specific outline mixin
 * ({@code MinecraftClient#hasOutline} / {@code Minecraft#shouldEntityAppearGlowing}) reads it to
 * force the outline on. Kept in mapping-agnostic core so both eras share one registry.
 *
 * <p>Reads happen on the render thread and writes on the client tick thread, so the backing set
 * is concurrent.
 */
public final class GlowTargets {
    private static final Set<UUID> TARGETS = ConcurrentHashMap.newKeySet();

    private static volatile boolean enabled = true;

    private GlowTargets() {
    }

    /** Turns all outlines on or off without forgetting the current targets. */
    public static void setEnabled(boolean enabled) {
        GlowTargets.enabled = enabled;
    }

    /** Marks (or unmarks) a player's entity for the intruder outline. */
    public static void set(UUID uuid, boolean glowing) {
        if (glowing) {
            TARGETS.add(uuid);
        } else {
            TARGETS.remove(uuid);
        }
    }

    /** @return whether the entity with this UUID should be outlined as an intruder. */
    public static boolean isTarget(UUID uuid) {
        return enabled && !TARGETS.isEmpty() && TARGETS.contains(uuid);
    }

    /** Drops all outlines (e.g. when tracking is disabled or the player enters a safe zone). */
    public static void clear() {
        TARGETS.clear();
    }
}
