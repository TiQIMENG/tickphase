package com.larkdream.tickphase.platform;

import com.larkdream.tickphase.TickphaseClient;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElement;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.resources.Identifier;

/** 1.21.11 shims: GuiGraphics, render(), KeyBindingHelper. */
public final class Platform {

    private Platform() {
    }

    public static KeyMapping registerKey(KeyMapping mapping) {
        return KeyBindingHelper.registerKeyBinding(mapping);
    }

    public static void registerOverlay() {
        // addLast: draw over the vanilla hud elements instead of under them.
        HudElementRegistry.addLast(Identifier.fromNamespaceAndPath(TickphaseClient.ID, "overlay"), new Overlay());
    }

    public static void openSettings() {
        openScreen(createSettingsScreen(null));
    }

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
        public void render(GuiGraphics graphics, DeltaTracker delta) {
            TickphaseClient.hud().render(new PlatformCanvas(graphics), TickphaseClient.config());
        }
    }
}
