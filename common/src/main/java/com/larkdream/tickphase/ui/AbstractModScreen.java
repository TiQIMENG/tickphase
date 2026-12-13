package com.larkdream.tickphase.ui;

import com.larkdream.tickphase.TickphaseClient;
import com.larkdream.tickphase.platform.Platform;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;

/**
 * Screen plumbing shared by the 1.21.x and 26.x variants: layout on resize, click routing,
 * save on exit.
 */
public abstract class AbstractModScreen extends Screen {

    private final Screen parent;
    private final SettingsView view;

    protected AbstractModScreen(Screen parent) {
        super(Component.translatable("tickphase.screen.title"));
        this.parent = parent;
        this.view = new SettingsView(
                TickphaseClient.config(),
                TickphaseClient.hud(),
                TickphaseClient.meter(),
                this::onClose,
                () -> Platform.openScreen(Platform.createPositionScreen(this)));
    }

    @Override
    protected void init() {
        view.layout(width, height);
    }

    protected final void paint(Canvas canvas, int mouseX, int mouseY) {
        view.draw(canvas, mouseX, mouseY);
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubled) {
        return view.mouseClicked(event.x(), event.y(), event.button()) || super.mouseClicked(event, doubled);
    }

    @Override
    public boolean mouseDragged(MouseButtonEvent event, double dragX, double dragY) {
        return view.mouseDragged(event.x(), event.y()) || super.mouseDragged(event, dragX, dragY);
    }

    @Override
    public boolean mouseReleased(MouseButtonEvent event) {
        return view.mouseReleased() || super.mouseReleased(event);
    }

    @Override
    public void onClose() {
        Platform.openScreen(parent);
    }

    @Override
    public void removed() {
        TickphaseClient.config().save();
        super.removed();
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
