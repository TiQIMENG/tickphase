package com.larkdream.tickphase.platform;

import com.larkdream.tickphase.ui.AbstractModScreen;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;

/** Settings screen for 1.21.11. */
final class SettingsScreen extends AbstractModScreen {

    SettingsScreen(Screen parent) {
        super(parent);
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        super.render(graphics, mouseX, mouseY, partialTick);
        paint(new PlatformCanvas(graphics), mouseX, mouseY);
    }
}
