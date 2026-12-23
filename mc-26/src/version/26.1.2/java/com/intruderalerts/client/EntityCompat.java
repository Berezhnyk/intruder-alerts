package com.intruderalerts.client;

import net.minecraft.world.entity.Display;
import net.minecraft.world.entity.EntityType;

// 26.1.2 still keeps the vanilla entity type constants on EntityType.
public final class EntityCompat {

    public static EntityType<Display.BlockDisplay> blockDisplay() {
        return EntityType.BLOCK_DISPLAY;
    }
}
