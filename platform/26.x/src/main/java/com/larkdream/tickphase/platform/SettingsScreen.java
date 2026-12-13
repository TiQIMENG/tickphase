package com.larkdream.tickphase.platform;

import com.larkdream.tickphase.ui.AbstractModScreen;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;

/** Settings screen for 26.1鈥?6.3. */
final class SettingsScreen extends AbstractModScreen {

    SettingsScreen(Screen parent) {
        super(parent);
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        super.extractRenderState(graphics, mouseX, mouseY, partialTick);
        paint(new PlatformCanvas(graphics), mouseX, mouseY);
    }
}
