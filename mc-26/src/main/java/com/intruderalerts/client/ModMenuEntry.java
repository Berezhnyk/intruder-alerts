package com.intruderalerts.client;

import com.terraformersmc.modmenu.api.ConfigScreenFactory;
import com.terraformersmc.modmenu.api.ModMenuApi;

/**
 * Only instantiated by ModMenu itself (via the "modmenu" entrypoint), so the compile-only
 * ModMenu dependency never has to be present at runtime.
 */
public class ModMenuEntry implements ModMenuApi {

    @Override
    public ConfigScreenFactory<?> getModConfigScreenFactory() {
        return parent -> new IntruderScreen(parent, IntruderScreen.Tab.SETTINGS);
    }
}
