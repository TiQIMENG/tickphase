package com.larkdream.tickphase.ui;

import com.larkdream.tickphase.Config;
import com.larkdream.tickphase.TickMeter;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import net.minecraft.network.chat.Component;

/**
 * Body of the settings screen. Two cards of controls, drawn and hit tested from one table.
 */
public final class SettingsView {

    private static final int PANEL_W = 260;
    private static final int PAD = 8;
    private static final int CARD_PAD = 5;
    private static final int ROW_H = 14;
    private static final int SEG_H = 15;
    private static final int CARD_R = 6;
    private static final int PANEL_R = 8;
    private static final int FOOTER_H = 18;
    private static final int GAP = 3;
    private static final int TITLE_H = 14;
    private static final int CARD_TITLE_H = 11;
    private static final int PREVIEW_GAP = 22;
    private static final int PILL_W = 26;
    private static final int PILL_H = 12;

    private static final int LOOK_H = CARD_PAD + CARD_TITLE_H + SEG_H + 3 + ROW_H + 3 + ROW_H + 3 + ROW_H + CARD_PAD;
    private static final int OUT_H = CARD_PAD + CARD_TITLE_H + SEG_H + 3 + ROW_H * 4 + CARD_PAD;

    private final Config config;
    private final Hud hud;
    private final TickMeter meter;
    private final Runnable onDone;
    private final Runnable onEditPosition;
    private final List<Row> rows = new ArrayList<>();

    private int panelX;
    private int panelY;
    private int lookY;
    private int outY;
    private int cardX;
    private int cardW;
    private int[] styleSeg;
    private int[] refreshSeg;
    private Action dragging;

    private record Row(int x, int y, int w, int h, Action action, int index) {
        boolean contains(double mouseX, double mouseY) {
            return mouseX >= x && mouseX < x + w && mouseY >= y && mouseY < y + h;
        }
    }

    private enum Action {
        STYLE,
        SCALE,
        BACKDROP,
        POSITION,
        REFRESH,
        VALUE,
        AVERAGE,
        MINIMUM,
        MAXIMUM,
        STRIP,
        SPARKLINE,
        STABILITY,
        RESET,
        DONE
    }

    public SettingsView(Config config, Hud hud, TickMeter meter, Runnable onDone, Runnable onEditPosition) {
        this.config = config;
        this.hud = hud;
        this.meter = meter;
        this.onDone = onDone;
        this.onEditPosition = onEditPosition;
    }

    public int height() {
        return PAD + TITLE_H + GAP + LOOK_H + GAP + OUT_H + GAP + FOOTER_H + PAD;
    }

    public void layout(int screenWidth, int screenHeight) {
        rows.clear();
        panelX = (screenWidth - PANEL_W) / 2;
        panelY = (screenHeight - height()) / 2;
        cardX = panelX + PAD;
        cardW = PANEL_W - PAD * 2;
        int innerX = cardX + CARD_PAD;
        int innerW = cardW - CARD_PAD * 2;

        lookY = panelY + PAD + TITLE_H + GAP;
        int styleY = lookY + CARD_PAD + CARD_TITLE_H;
        styleSeg = new int[] {innerX, styleY, innerW, SEG_H};
        addSegments(Action.STYLE, styleSeg, 2);

        int scaleY = styleY + SEG_H + 3;
        rows.add(new Row(innerX, scaleY, innerW, ROW_H, Action.SCALE, 0));
        int backdropY = scaleY + ROW_H + 3;
        rows.add(new Row(innerX, backdropY, innerW, ROW_H, Action.BACKDROP, 0));
        int positionY = backdropY + ROW_H + 3;
        rows.add(new Row(innerX, positionY, innerW, ROW_H, Action.POSITION, 0));

        outY = lookY + LOOK_H + GAP;
        int refreshY = outY + CARD_PAD + CARD_TITLE_H;
        refreshSeg = new int[] {innerX, refreshY, innerW, SEG_H};
        addSegments(Action.REFRESH, refreshSeg, 4);

        int toggleY = refreshY + SEG_H + 3;
        int colW = (innerW - GAP) / 2;
        Action[] toggles = {Action.VALUE, Action.AVERAGE, Action.MINIMUM, Action.MAXIMUM,
                Action.STRIP, Action.SPARKLINE, Action.STABILITY};
        for (int i = 0; i < toggles.length; i++) {
            int x = innerX + (i % 2) * (colW + GAP);
            int y = toggleY + (i / 2) * ROW_H;
            rows.add(new Row(x, y, colW, ROW_H, toggles[i], 0));
        }

        int footerY = panelY + height() - PAD - FOOTER_H;
        int buttonW = (innerW - GAP) / 2;
        rows.add(new Row(innerX, footerY, buttonW, FOOTER_H, Action.RESET, 0));
        rows.add(new Row(innerX + buttonW + GAP, footerY, buttonW, FOOTER_H, Action.DONE, 0));
    }

    private void addSegments(Action action, int[] bounds, int count) {
        int segW = bounds[2] / count;
        for (int i = 0; i < count; i++) {
            rows.add(new Row(bounds[0] + i * segW, bounds[1], segW, bounds[3], action, i));
        }
    }

    public void draw(Canvas canvas, int mouseX, int mouseY) {
        Draw.card(canvas, panelX, panelY, PANEL_W, height(), PANEL_R, Palette.alpha(Palette.CARD, 248),
                Palette.alpha(0xFFFFFF, 36));

        title(canvas);

        card(canvas, lookY, LOOK_H, "tickphase.card.look");
        segmentBack(canvas, styleSeg, 2);
        card(canvas, outY, OUT_H, "tickphase.card.output");
        segmentBack(canvas, refreshSeg, 4);

        for (Row row : rows) {
            drawRow(canvas, row, mouseX, mouseY);
        }
        preview(canvas);
    }

    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        for (Row row : rows) {
            if (!row.contains(mouseX, mouseY)) {
                continue;
            }
            switch (row.action()) {
                case SCALE, BACKDROP -> {
                    dragging = row.action();
                    dragTo(row, mouseX);
                    return true;
                }
                case STYLE, REFRESH -> {
                    pick(row.action(), row.index());
                    return true;
                }
                case POSITION -> {
                    config.save();
                    onEditPosition.run();
                    return true;
                }
                default -> {
                    toggle(row.action());
                    return true;
                }
            }
        }
        return false;
    }

    public boolean mouseDragged(double mouseX, double mouseY) {
        if (dragging == null) {
            return false;
        }
        for (Row row : rows) {
            if (row.action() == dragging) {
                dragTo(row, mouseX);
                return true;
            }
        }
        return false;
    }

    public boolean mouseReleased() {
        if (dragging == null) {
            return false;
        }
        dragging = null;
        config.save();
        return true;
    }

    private void title(Canvas canvas) {
        int textY = panelY + PAD + 2;
        canvas.text(tr("tickphase.screen.title"), panelX + PAD, textY, Palette.INK, true);

        String live = meter.hasReading()
                ? String.format(Locale.ROOT, "%.1f ms | %d tps | %d ping", meter.latest(),
                        Math.round(1000.0f / meter.tickMillis()), Math.round(meter.latencyMillis()))
                : tr("tickphase.state.waiting");
        canvas.text(live, panelX + PANEL_W - PAD - canvas.textWidth(live), textY,
                Palette.zoneColour(meter.hasReading(), TickMeter.zoneOf(meter.latest(), meter.tickMillis())), true);
    }

    private void card(Canvas canvas, int y, int height, String titleKey) {
        Draw.card(canvas, cardX, y, cardW, height, CARD_R, Palette.alpha(0xFFFFFF, 30), Palette.alpha(0xFFFFFF, 40));
        spaced(canvas, tr(titleKey), cardX + CARD_PAD, y + CARD_PAD + 1, Palette.INK_DIM);
    }

    private void segmentBack(Canvas canvas, int[] bounds, int count) {
        Draw.roundedRect(canvas, bounds[0], bounds[1], bounds[2], bounds[3], 4, 0x1FFFFFFF);
    }

    private void drawRow(Canvas canvas, Row row, int mouseX, int mouseY) {
        // Draw and hit test read the same row table, so they can't drift apart when a
        // control moves.
        boolean hovered = row.contains(mouseX, mouseY);
        switch (row.action()) {
            case STYLE, REFRESH -> segment(canvas, row, hovered);
            case SCALE, BACKDROP -> slider(canvas, row, hovered);
            case POSITION -> navigation(canvas, row, hovered);
            case RESET, DONE -> button(canvas, row, hovered);
            default -> toggleRow(canvas, row, hovered);
        }
    }

    private void segment(Canvas canvas, Row row, boolean hovered) {
        boolean selected = selectedIndex(row.action()) == row.index();
        if (selected) {
            Draw.roundedRect(canvas, row.x() + 1, row.y() + 1, row.w() - 2, row.h() - 2, 3,
                    Palette.alpha(0xFFFFFF, 56));
        }
        String label = segmentLabel(row.action(), row.index());
        canvas.text(label, row.x() + (row.w() - canvas.textWidth(label)) / 2, row.y() + (row.h() - 8) / 2,
                selected ? Palette.INK : (hovered ? Palette.INK_SOFT : Palette.INK_DIM), false);
    }

    private void slider(Canvas canvas, Row row, boolean hovered) {
        boolean active = hovered || dragging == row.action();
        canvas.text(label(row.action()), row.x(), row.y() + (row.h() - 8) / 2, Palette.INK_SOFT, false);

        int trackX = row.x() + 58;
        int trackW = row.w() - 58 - 34;
        int trackY = row.y() + row.h() / 2;
        Draw.roundedRect(canvas, trackX, trackY - 1, trackW, 3, 1, 0x2EFFFFFF);
        int fill = Math.round(trackW * fraction(row.action()));
        if (fill > 0) {
            Draw.roundedRect(canvas, trackX, trackY - 1, fill, 3, 1, Palette.alpha(Palette.INK_SOFT, active ? 255 : 210));
        }
        Draw.roundedRect(canvas, trackX + fill - 3, trackY - 6, 6, 12, 3, active ? Palette.INK : Palette.INK_SOFT);

        String value = value(row.action());
        canvas.text(value, row.x() + row.w() - canvas.textWidth(value), row.y() + (row.h() - 8) / 2,
                active ? Palette.INK : Palette.INK_DIM, false);
    }

    private void navigation(Canvas canvas, Row row, boolean hovered) {
        if (hovered) {
            Draw.roundedRect(canvas, row.x() - 2, row.y(), row.w() + 4, row.h(), 3, Palette.ROW_HOVER);
        }
        canvas.text(label(row.action()), row.x(), row.y() + (row.h() - 8) / 2, Palette.INK_SOFT, false);
        String value = tr("tickphase.option.edit") + "  >";
        canvas.text(value, row.x() + row.w() - canvas.textWidth(value), row.y() + (row.h() - 8) / 2,
                hovered ? Palette.INK : Palette.INK_DIM, false);
    }

    private void toggleRow(Canvas canvas, Row row, boolean hovered) {
        if (hovered) {
            Draw.roundedRect(canvas, row.x() - 2, row.y(), row.w() + 4, row.h(), 3, Palette.ROW_HOVER);
        }
        canvas.text(label(row.action()), row.x(), row.y() + (row.h() - 8) / 2, Palette.INK_SOFT, false);
        pill(canvas, row.x() + row.w() - PILL_W, row.y() + (row.h() - PILL_H) / 2, flag(row.action()));
    }

    private void pill(Canvas canvas, int x, int y, boolean on) {
        Draw.roundedRect(canvas, x, y, PILL_W, PILL_H, PILL_H / 2,
                on ? Palette.alpha(Palette.SYNC, 70) : 0x24FFFFFF);
        Draw.roundedRing(canvas, x, y, PILL_W, PILL_H, PILL_H / 2,
                on ? Palette.alpha(Palette.SYNC, 190) : 0x30FFFFFF);
        int knobX = on ? x + PILL_W - 11 : x + 3;
        Draw.roundedRect(canvas, knobX, y + 3, 8, PILL_H - 6, 3, on ? Palette.SYNC : Palette.INK_DIM);
    }

    private void button(Canvas canvas, Row row, boolean hovered) {
        boolean primary = row.action() == Action.DONE;
        int fill = primary
                ? Palette.alpha(0xFFFFFF, hovered ? 210 : 186)
                : (hovered ? Palette.alpha(0xFFFFFF, 26) : Palette.alpha(0xFFFFFF, 14));
        Draw.roundedRect(canvas, row.x(), row.y(), row.w(), row.h(), 5, fill);
        Draw.roundedRing(canvas, row.x(), row.y(), row.w(), row.h(), 5,
                primary ? Palette.alpha(0xFFFFFF, 220) : Palette.alpha(0xFFFFFF, 28));
        String label = label(row.action());
        canvas.text(label, row.x() + (row.w() - canvas.textWidth(label)) / 2, row.y() + (row.h() - 8) / 2,
                primary ? 0xFF14171C : Palette.INK, false);
    }

    private void preview(Canvas canvas) {
        int previewX = panelX + PANEL_W + PREVIEW_GAP;
        if (previewX + hud.width(canvas, config) > canvas.width() - 8) {
            return;
        }
        spaced(canvas, tr("tickphase.preview"), previewX, panelY + 3, Palette.INK_FAINT);
        hud.renderAt(canvas, config, previewX, panelY + 15);
    }

    private void pick(Action action, int index) {
        if (action == Action.STYLE) {
            config.style = Config.Style.values()[index];
        } else if (action == Action.REFRESH) {
            config.smoothing = Config.Smoothing.values()[index];
        }
        config.save();
    }

    private int selectedIndex(Action action) {
        if (action == Action.STYLE) {
            return config.style.ordinal();
        }
        return action == Action.REFRESH ? config.smoothing.ordinal() : 0;
    }

    private String segmentLabel(Action action, int index) {
        if (action == Action.STYLE) {
            return tr("tickphase.style." + Config.Style.values()[index].name().toLowerCase(Locale.ROOT));
        }
        return tr("tickphase.smoothing." + Config.Smoothing.values()[index].name().toLowerCase(Locale.ROOT));
    }

    private void dragTo(Row row, double mouseX) {
        int trackX = row.x() + 58;
        int trackW = row.w() - 58 - 34;
        float t = (float) ((mouseX - trackX) / (double) trackW);
        t = Math.max(0.0f, Math.min(1.0f, t));
        switch (row.action()) {
            case SCALE -> config.scale = quantise(50 + t * 150, 5, 50, 200);
            case BACKDROP -> config.opacity = quantise(t * 100, 5, 0, 100);
            default -> {
            }
        }
    }

    private float fraction(Action action) {
        return switch (action) {
            case SCALE -> (config.scale - 50) / 150.0f;
            case BACKDROP -> config.opacity / 100.0f;
            default -> 0.0f;
        };
    }

    private static int quantise(float value, int step, int min, int max) {
        return Math.max(min, Math.min(max, Math.round(value / step) * step));
    }

    private void toggle(Action action) {
        switch (action) {
            case VALUE -> config.showValue = !config.showValue;
            case AVERAGE -> config.showAverage = !config.showAverage;
            case MINIMUM -> config.showMinimum = !config.showMinimum;
            case MAXIMUM -> config.showMaximum = !config.showMaximum;
            case STRIP -> config.showStrip = !config.showStrip;
            case SPARKLINE -> config.showSparkline = !config.showSparkline;
            case STABILITY -> config.showStability = !config.showStability;
            case RESET -> config.copyFrom(new Config());
            case DONE -> {
                config.save();
                onDone.run();
                return;
            }
            default -> {
                return;
            }
        }
        config.save();
    }

    private boolean flag(Action action) {
        return switch (action) {
            case VALUE -> config.showValue;
            case AVERAGE -> config.showAverage;
            case MINIMUM -> config.showMinimum;
            case MAXIMUM -> config.showMaximum;
            case STRIP -> config.showStrip;
            case SPARKLINE -> config.showSparkline;
            case STABILITY -> config.showStability;
            default -> false;
        };
    }

    private String label(Action action) {
        return tr(switch (action) {
            case SCALE -> "tickphase.option.scale";
            case BACKDROP -> "tickphase.option.backdrop";
            case POSITION -> "tickphase.option.position";
            case VALUE -> "tickphase.readout.value";
            case AVERAGE -> "tickphase.readout.average";
            case MINIMUM -> "tickphase.readout.minimum";
            case MAXIMUM -> "tickphase.readout.maximum";
            case STRIP -> "tickphase.readout.strip";
            case SPARKLINE -> "tickphase.readout.graph";
            case STABILITY -> "tickphase.readout.stability";
            case RESET -> "tickphase.button.reset";
            case DONE -> "tickphase.button.done";
            default -> "tickphase.screen.title";
        });
    }

    private String value(Action action) {
        return switch (action) {
            case SCALE -> config.scale + "%";
            case BACKDROP -> config.opacity <= 0 ? tr("tickphase.state.off") : config.opacity + "%";
            default -> "";
        };
    }

    private static void spaced(Canvas canvas, String text, int x, int y, int argb) {
        int cursor = x;
        for (int i = 0; i < text.length(); i++) {
            String glyph = String.valueOf(text.charAt(i));
            canvas.text(glyph, cursor, y, argb, true);
            cursor += canvas.textWidth(glyph) + 1;
        }
    }

    private static String tr(String key) {
        return Component.translatable(key).getString();
    }
}
