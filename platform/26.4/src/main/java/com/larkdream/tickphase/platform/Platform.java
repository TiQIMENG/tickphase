package com.larkdream.tickphase.platform;

import com.larkdream.tickphase.TickphaseClient;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElement;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.resources.Identifier;

/** 26.4 shims. extractRenderState lost its pointer arguments here, see SettingsScreen. */
public final class Platform {

    private Platform() {
    }

    public static KeyMapping registerKey(KeyMapping mapping) {
        return KeyMappingHelper.registerKeyMapping(mapping);
    }

    public static void registerOverlay() {
        HudElementRegistry.addLast(Identifier.fromNamespaceAndPath(TickphaseClient.ID, "overlay"), new Overlay());
    }

    public static void openSettings() {
        openScreen(createSettingsScreen(null));
    }

    // TODO: 26.4 has only been compile-checked. No live client here to confirm the HUD
    // hook fires and the pointer tracking lines up.
    public static Screen createSettingsScreen(Screen parent) {
        return new SettingsScreen(parent);
    }

    public static Screen createPositionScreen(Screen parent) {
        return new PositionScreen(parent);
    }

    /** {@code setScreenAndShow} is the one screen call that kept its shape across lines. */
    public static void openScreen(Screen screen) {
        Minecraft.getInstance().setScreenAndShow(screen);
    }

    private static final class Overlay implements HudElement {

        @Override
        public void extractRenderState(GuiGraphicsExtractor graphics) {
            TickphaseClient.hud().render(new PlatformCanvas(graphics), TickphaseClient.config());
        }
    }
}
