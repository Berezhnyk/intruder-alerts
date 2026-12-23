package com.intruderalerts.client;

import net.minecraft.world.entity.Display;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EntityTypes;

// 26.2 moved the vanilla entity type constants from EntityType to EntityTypes.
public final class EntityCompat {

    public static EntityType<Display.BlockDisplay> blockDisplay() {
        return EntityTypes.BLOCK_DISPLAY;
    }
}
