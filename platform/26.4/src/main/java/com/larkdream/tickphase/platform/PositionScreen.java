package com.larkdream.tickphase.platform;

import com.larkdream.tickphase.TickphaseClient;
import com.larkdream.tickphase.ui.PositionEditor;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;

/** Drag-to-place screen for 26.4, same pointer tracking as SettingsScreen. */
final class PositionScreen extends Screen {

    private final Screen parent;
    private final PositionEditor editor;
    private double pointerX;
    private double pointerY;

    PositionScreen(Screen parent) {
        super(Component.translatable("tickphase.edit.title"));
        this.parent = parent;
        this.editor = new PositionEditor(TickphaseClient.config(), TickphaseClient.hud(), this::onClose);
    }

    @Override
    protected void init() {
        editor.layout(width, height);
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics) {
        super.extractRenderState(graphics);
        editor.draw(new PlatformCanvas(graphics), (int) pointerX, (int) pointerY);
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
        return editor.mouseClicked(event.x(), event.y(), event.button()) || super.mouseClicked(event, doubled);
    }

    @Override
    public boolean mouseDragged(MouseButtonEvent event, double dragX, double dragY) {
        pointerX = event.x();
        pointerY = event.y();
        return editor.mouseDragged(event.x(), event.y()) || super.mouseDragged(event, dragX, dragY);
    }

    @Override
    public boolean mouseReleased(MouseButtonEvent event) {
        return editor.mouseReleased() || super.mouseReleased(event);
    }

    @Override
    public void onClose() {
        Platform.openScreen(parent);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
