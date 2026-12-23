package com.intruderalerts.client;

import java.util.UUID;

/**
 * Hardcoded exemption for the mod author's own account: an exempt player never triggers alerts,
 * glow, telemetry, or history ({@code PlayerTracker} skips them), and their entity is not rendered
 * in-world (the era-specific {@code EntityRenderer#shouldRender} mixin cancels it). Tab list and
 * chat are deliberately untouched.
 *
 * <p>Matches by Mojang account UUID (online-mode servers, survives renames) or, as a fallback for
 * offline-mode servers where UUIDs are name-derived, by case-insensitive name.
 *
 * <p>Stateless and immutable, so safe to call from both the client tick thread (PlayerTracker)
 * and the render thread (mixin). Kept in mapping-agnostic core so both eras share one definition.
 */
public final class Exemptions {
    private static final UUID EXEMPT_UUID = UUID.fromString("808ea02f-deed-490a-ba32-5afade155940");
    private static final String EXEMPT_NAME = "berezhnyk";

    private Exemptions() {
    }

    /** @return whether this player is exempt from tracking, alerts, and in-world rendering. */
    public static boolean isExempt(UUID uuid, String name) {
        return EXEMPT_UUID.equals(uuid) || (name != null && EXEMPT_NAME.equalsIgnoreCase(name));
    }
}
