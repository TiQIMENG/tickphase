package com.larkdream.tickphase.platform;

import com.larkdream.tickphase.TickphaseClient;
import com.larkdream.tickphase.ui.PositionEditor;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;

/** Drag-to-place screen for 26.1鈥?6.3. */
final class PositionScreen extends Screen {

    private final Screen parent;
    private final PositionEditor editor;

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
    public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        super.extractRenderState(graphics, mouseX, mouseY, partialTick);
        editor.draw(new PlatformCanvas(graphics), mouseX, mouseY);
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubled) {
        return editor.mouseClicked(event.x(), event.y(), event.button()) || super.mouseClicked(event, doubled);
    }

    @Override
    public boolean mouseDragged(MouseButtonEvent event, double dragX, double dragY) {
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
