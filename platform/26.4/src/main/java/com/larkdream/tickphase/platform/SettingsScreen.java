package com.larkdream.tickphase.platform;

import com.larkdream.tickphase.ui.AbstractModScreen;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;

/**
 * Settings screen for 26.4, which no longer passes the pointer to the render hook, so it is
 * tracked from the input events.
 */
final class SettingsScreen extends AbstractModScreen {

    private double pointerX;
    private double pointerY;

    SettingsScreen(Screen parent) {
        super(parent);
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics) {
        super.extractRenderState(graphics);
        paint(new PlatformCanvas(graphics), (int) pointerX, (int) pointerY);
    }

    @Override
    public void mouseMoved(double mouseX, double mouseY) {
        pointerX = mouseX;
        pointerY = mouseY;
        super.mouseMoved(mouseX, mouseY);
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubled) {
        pointerX = event.x();
        pointerY = event.y();
        return super.mouseClicked(event, doubled);
    }

    @Override
    public boolean mouseDragged(MouseButtonEvent event, double dragX, double dragY) {
        pointerX = event.x();
        pointerY = event.y();
        return super.mouseDragged(event, dragX, dragY);
    }
}
