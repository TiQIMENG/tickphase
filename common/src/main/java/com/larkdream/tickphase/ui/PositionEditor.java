package com.larkdream.tickphase.ui;

import com.larkdream.tickphase.Config;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.network.chat.Component;

/**
 * Body of the drag-to-place screen: the overlay itself, corner snaps and the grid toggle.
 */
public final class PositionEditor {

    private static final int BUTTON_W = 34;
    private static final int BUTTON_H = 20;
    private static final int GAP = 8;
    private static final int BOTTOM_MARGIN = 20;
    /** Lattice spacing in GUI units. */
    private static final int GRID = 4;

    private final Config config;
    private final Hud hud;
    private final Runnable onDone;
    private final List<Button> buttons = new ArrayList<>();

    private int screenWidth;
    private int screenHeight;

    private int overlayX;
    private int overlayY;
    private int overlayWidth;
    private int overlayHeight;

    private boolean dragging;
    private int grabX;
    private int grabY;

    private enum Action {
        SNAP_TOP_LEFT,
        SNAP_TOP_RIGHT,
        SNAP_BOTTOM_LEFT,
        SNAP_BOTTOM_RIGHT,
        GRID,
        DONE
    }

    private record Button(int x, int y, int w, int h, Action action) {
        boolean contains(double mouseX, double mouseY) {
            return mouseX >= x && mouseX < x + w && mouseY >= y && mouseY < y + h;
        }
    }

    public PositionEditor(Config config, Hud hud, Runnable onDone) {
        this.config = config;
        this.hud = hud;
        this.onDone = onDone;
    }

    public void layout(int screenWidth, int screenHeight) {
        this.screenWidth = screenWidth;
        this.screenHeight = screenHeight;
        buttons.clear();

        Action[] actions = {
                Action.SNAP_TOP_LEFT, Action.SNAP_TOP_RIGHT,
                Action.SNAP_BOTTOM_LEFT, Action.SNAP_BOTTOM_RIGHT,
                Action.GRID, Action.DONE
        };
        int total = actions.length * BUTTON_W + (actions.length - 1) * GAP;
        int x = (screenWidth - total) / 2;
        int y = screenHeight - BOTTOM_MARGIN - BUTTON_H;
        for (Action action : actions) {
            buttons.add(new Button(x, y, BUTTON_W, BUTTON_H, action));
            x += BUTTON_W + GAP;
        }
    }

    public void draw(Canvas canvas, int mouseX, int mouseY) {
        canvas.fill(0, 0, canvas.width(), canvas.height(), 0x66000000);

        String hint = tr("tickphase.edit.hint");
        canvas.text(hint, (canvas.width() - canvas.textWidth(hint)) / 2, 14, Palette.INK, true);

        overlayWidth = hud.width(canvas, config);
        overlayHeight = hud.height(config);
        overlayX = hud.originX(canvas, config);
        overlayY = hud.originY(canvas, config);

        if (config.snapToGrid) {
            // guide lines
            canvas.fill(0, overlayY, canvas.width(), overlayY + 1, 0x2EFFFFFF);
            canvas.fill(overlayX, 0, overlayX + 1, canvas.height(), 0x2EFFFFFF);
        }
        if (dragging) {
            Draw.roundedRing(canvas, overlayX - 3, overlayY - 3,
                    overlayWidth + 6, overlayHeight + 6, 4, 0xCCFFFFFF);
        }
        hud.renderAt(canvas, config, overlayX, overlayY);

        for (Button button : buttons) {
            boolean hovered = button.contains(mouseX, mouseY);
            Draw.roundedRect(canvas, button.x(), button.y(), button.w(), button.h(), 5,
                    hovered ? Palette.ROW_ACTIVE : Palette.alpha(0xFFFFFF, 0x1E));
            Draw.roundedRing(canvas, button.x(), button.y(), button.w(), button.h(), 5,
                    hovered ? Palette.alpha(0xFFFFFF, 0x50) : Palette.alpha(0xFFFFFF, 0x28));
            String label = label(button.action());
            canvas.text(label,
                    button.x() + (button.w() - canvas.textWidth(label)) / 2,
                    button.y() + (button.h() - 8) / 2,
                    hovered ? Palette.INK : Palette.INK_SOFT, false);
        }
    }

    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        for (Button candidate : buttons) {
            if (!candidate.contains(mouseX, mouseY)) {
                continue;
            }            apply(candidate.action());
            return true;
        }
        if (mouseX >= overlayX && mouseX < overlayX + overlayWidth
                && mouseY >= overlayY && mouseY < overlayY + overlayHeight) {
            dragging = true;
            grabX = (int) mouseX - overlayX;
            grabY = (int) mouseY - overlayY;
            return true;
        }
        return false;
    }

    public boolean mouseDragged(double mouseX, double mouseY) {
        if (!dragging) {
            return false;
        }
        int freeX = Math.max(1, screenWidth - overlayWidth - Hud.MARGIN * 2);
        int freeY = Math.max(1, screenHeight - overlayHeight - Hud.MARGIN * 2);

        double targetX = mouseX - grabX;
        double targetY = mouseY - grabY;
        if (config.snapToGrid) {
            targetX = Math.round((targetX - Hud.MARGIN) / GRID) * GRID + Hud.MARGIN;
            targetY = Math.round((targetY - Hud.MARGIN) / GRID) * GRID + Hud.MARGIN;
        }
        config.anchorX = clampAnchor((float) ((targetX - Hud.MARGIN) / freeX));
        config.anchorY = clampAnchor((float) ((targetY - Hud.MARGIN) / freeY));
        return true;
    }

    public boolean mouseReleased() {
        if (!dragging) {
            return false;
        }
        dragging = false;
        config.save();
        return true;
    }

    public boolean isDragging() {
        return dragging;
    }

    private void apply(Action action) {
        switch (action) {
            case SNAP_TOP_LEFT -> {
                config.anchorX = 0.0f;
                config.anchorY = 0.0f;
            }
            case SNAP_TOP_RIGHT -> {
                config.anchorX = 1.0f;
                config.anchorY = 0.0f;
            }
            case SNAP_BOTTOM_LEFT -> {
                config.anchorX = 0.0f;
                config.anchorY = 1.0f;
            }
            case SNAP_BOTTOM_RIGHT -> {
                config.anchorX = 1.0f;
                config.anchorY = 1.0f;
            }
            case GRID -> config.snapToGrid = !config.snapToGrid;
            case DONE -> {
                config.save();
                onDone.run();
                return;
            }
        }
        config.save();
    }

    private String label(Action action) {
        return switch (action) {
            case SNAP_TOP_LEFT -> tr("tickphase.edit.top_left");
            case SNAP_TOP_RIGHT -> tr("tickphase.edit.top_right");
            case SNAP_BOTTOM_LEFT -> tr("tickphase.edit.bottom_left");
            case SNAP_BOTTOM_RIGHT -> tr("tickphase.edit.bottom_right");
            case GRID -> tr(config.snapToGrid ? "tickphase.edit.grid" : "tickphase.edit.free");
            case DONE -> tr("tickphase.button.done");
        };
    }

    private static float clampAnchor(float value) {
        return Math.max(0.0f, Math.min(1.0f, value));
    }

    private static String tr(String key) {
        return Component.translatable(key).getString();
    }
}
