package com.intruderalerts.client;

import com.mojang.authlib.GameProfile;

import java.util.UUID;

// authlib is not remapped, so this matches the 1.21.11 (record-accessor) variant.
public class ProfileUtil {

    public static String getName(GameProfile profile) {
        return profile.name();
    }

    public static UUID getId(GameProfile profile) {
        return profile.id();
    }
}
