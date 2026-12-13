package com.larkdream.tickphase.integration;

import com.larkdream.tickphase.platform.Platform;
import com.terraformersmc.modmenu.api.ConfigScreenFactory;
import com.terraformersmc.modmenu.api.ModMenuApi;

/**
 * Mod Menu entrypoint. Only resolved when Mod Menu is installed.
 */
public final class ModMenuIntegration implements ModMenuApi {

    @Override
    public ConfigScreenFactory<?> getModConfigScreenFactory() {
        return parent -> Platform.createSettingsScreen(parent);
    }
}
