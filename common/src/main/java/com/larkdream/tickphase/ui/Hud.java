package com.larkdream.tickphase.ui;

import com.larkdream.tickphase.Config;
import com.larkdream.tickphase.TickMeter;
import com.larkdream.tickphase.TickphaseClient;
import java.util.Locale;
import net.minecraft.client.Minecraft;

/**
 * Draws the overlay. The card and minimal styles share anchors, scale and readout switches.
 */
public final class Hud {

    private static final int PANEL_W = 128;
    private static final int PAD = 9;
    private static final int RADIUS = 6;
    private static final int VALUE_H = 17;
    private static final int STATS_LINE_H = 9;
    private static final int BLOCK_GAP = 6;
    private static final int STRIP_H = 10;
    private static final int SPARK_H = 18;
    private static final float VALUE_SCALE = 2.0f;
    /** Margin from the screen edge, shared with the drag editor. */
    public static final int MARGIN = 4;
    private static final int MIN_STRIP_H = 8;
    private static final int MIN_SPARK_H = 12;

    private final TickMeter meter;

    public Hud(TickMeter meter) {
        this.meter = meter;
    }

    public int width(Canvas canvas, Config config) {
        float scale = config.scale / 100.0f;
        if (config.style == Config.Style.MINIMAL) {
            // Width follows the digits, so 9.9 -> 10.0 shifts a left/centre anchored overlay
            // by one character. Harmless, but visible if you watch for it.
            return Math.round(minimalWidth(canvas, config) * scale);
        }
        return Math.round(PANEL_W * scale);
    }

    public int height(Config config) {
        if (config.style == Config.Style.MINIMAL) {
            int height = VALUE_H;
            if (config.showStrip) {
                height += MIN_STRIP_H;
            }
            if (config.showSparkline) {
                height += MIN_SPARK_H;
            }
            return height;
        }
        int height = PAD;
        int block = Math.max(config.showValue ? VALUE_H : 0, statLines(config) * STATS_LINE_H);
        if (block > 0) {
            height += block + BLOCK_GAP;
        }
        if (config.showStrip) {
            height += STRIP_H;
        }
        if (config.showSparkline) {
            height += SPARK_H;
        }
        if (config.showStability) {
            height += STATS_LINE_H + 2;
        }
        return height + PAD;
    }

    /** Draws wherever the player dragged it to. */
    public void render(Canvas canvas, Config config) {
        if (!config.enabled || Minecraft.getInstance().level == null) {
            return;
        }
        renderAt(canvas, config, originX(canvas, config), originY(canvas, config));
    }

    /**
     * The anchor is a fraction of the free space, so 0.5 / 0.5 means dead centre at any
     * resolution, and the overlay never hangs off an edge.
     */
    public int originX(Canvas canvas, Config config) {
        int free = Math.max(0, canvas.width() - width(canvas, config) - MARGIN * 2);
        return MARGIN + Math.round(free * config.anchorX);
    }

    public int originY(Canvas canvas, Config config) {
        int free = Math.max(0, canvas.height() - height(config) - MARGIN * 2);
        return MARGIN + Math.round(free * config.anchorY);
    }

    /** Draws at an explicit position. The settings screen uses this for its live preview. */
    public void renderAt(Canvas canvas, Config config, int x, int y) {
        if (config.style == Config.Style.MINIMAL) {
            renderMinimal(canvas, config, x, y);
            return;
        }

        float scale = config.scale / 100.0f;
        int height = height(config);
        int backdrop = Math.round(Math.max(0, Math.min(100, config.opacity)) * 2.55f);

        boolean hasReading = meter.hasReading();
        int accent = Palette.zoneColour(hasReading, TickMeter.zoneOf(meter.latest(), meter.tickMillis()));

        canvas.pushScale(x, y, scale);

        if (backdrop > 0) {
            // backdrop drives the edge alpha too
            Draw.card(canvas, x, y, PANEL_W, height, RADIUS,
                    Palette.alpha(Palette.CARD_SHADE, backdrop),
                    Palette.alpha(0xFFFFFF, Math.min(60, backdrop / 3)));
        }

        int left = x + PAD;
        int right = x + PANEL_W - PAD;
        int cursor = values(canvas, config, left, right, y + PAD, accent, hasReading);
        if (config.showStability) {
            cursor = stabilityLine(canvas, left, right, cursor);
        }
        if (config.showStrip) {
            strip(canvas, left, cursor + 3, PANEL_W - PAD * 2);
        }
        if (config.showSparkline) {
            spark(canvas, left, cursor + STRIP_H, PANEL_W - PAD * 2, SPARK_H - 4);
        }

        canvas.pop();
    }

    /**
     * One line of text, after the vanilla frame counter: the number, its unit, and the
     * window statistics in brackets. No card, no bar, no label.
     */
    private void renderMinimal(Canvas canvas, Config config, int x, int y) {
        canvas.pushScale(x, y, config.scale / 100.0f);

        int cursor = x;
        if (config.showValue) {
            String value = number(meter.latest());
            canvas.pushScale(x, y, VALUE_SCALE);
            canvas.text(value, x, y, Palette.INK, true);
            canvas.pop();
            cursor += canvas.textWidth(value) * 2;
            canvas.text(" ms", cursor, y + 9, Palette.INK_DIM, true);
            cursor += canvas.textWidth(" ms");
        }

        String stats = statsText(config);
        if (!stats.isEmpty()) {
            canvas.text(stats, cursor, y + 9, Palette.INK_FAINT, true);
        }

        if (config.showStability) {
            float stability = meter.stability();
            if (!Float.isNaN(stability)) {
                String tag = "  STB " + number(stability);
                canvas.text(tag, cursor + canvas.textWidth(stats), y + 9, Palette.INK_FAINT, true);
            }
        }

        // same switches, same behaviour in both styles
        int width = minimalWidth(canvas, config);
        int below = y + VALUE_H;
        if (config.showStrip) {
            strip(canvas, x, below + 3, width);
            below += MIN_STRIP_H;
        }
        if (config.showSparkline) {
            spark(canvas, x, below + 2, width, MIN_SPARK_H - 3);
        }

        canvas.pop();
    }

    private int minimalWidth(Canvas canvas, Config config) {
        int width = 0;
        if (config.showValue) {
            width += canvas.textWidth(number(meter.latest())) * 2 + canvas.textWidth(" ms");
        }
        width += canvas.textWidth(statsText(config));
        if (config.showStability && !Float.isNaN(meter.stability())) {
            width += canvas.textWidth("  STB " + number(meter.stability()));
        }
        return width;
    }

    private String statsText(Config config) {
        // Three labelled numbers do not fit the card, so min and max collapse into a range.
        String head = config.showAverage ? "avg " + number(meter.average()) : "";
        String tail = "";
        if (config.showMinimum && config.showMaximum) {
            tail = number(meter.minimum()) + "-" + number(meter.maximum());
        } else if (config.showMinimum) {
            tail = "min " + number(meter.minimum());
        } else if (config.showMaximum) {
            tail = "max " + number(meter.maximum());
        }
        if (head.isEmpty()) {
            return tail;
        }
        return tail.isEmpty() ? head : head + " " + tail;
    }

    /**
     * Stability: the reading with half the round trip folded back out. The number on the
     * left is already a window mean, so the pair on the right is its range.
     */
    private int stabilityLine(Canvas canvas, int left, int right, int top) {
        float value = meter.stability();
        if (Float.isNaN(value)) {
            return top;
        }
        String head = "STB " + number(value);
        canvas.text(head, left, top + 2, Palette.INK_SOFT, true);

        String range = number(meter.stabilityMinimum()) + "-" + number(meter.stabilityMaximum());
        canvas.text(range, right - canvas.textWidth(range), top + 2, Palette.INK_FAINT, true);
        return top + STATS_LINE_H;
    }

    private int values(Canvas canvas, Config config, int left, int right, int top, int accent, boolean hasReading) {
        int lines = statLines(config);
        int block = Math.max(config.showValue ? VALUE_H : 0, lines * STATS_LINE_H);
        if (block == 0) {
            return top;
        }

        if (config.showValue) {
            String value = number(meter.latest());
            int valueY = top + (block - VALUE_H) / 2;
            canvas.pushScale(left, valueY, VALUE_SCALE);
            canvas.text(value, left, valueY, Palette.INK, true);
            canvas.pop();
            canvas.text("ms", left + canvas.textWidth(value) * 2 + 3, valueY + 9, Palette.INK_DIM, true);

            String status = hasReading ? switch (TickMeter.zoneOf(meter.latest(), meter.tickMillis())) {
                case SYNC -> "LOCKED";
                case CROSSED -> "HALF";
                case DRIFT -> "DRIFT";
            } : TickphaseClient.anchorMissing() ? "NO SYNC" : "WAIT";
            canvas.text(status, right - canvas.textWidth(status), valueY + 9, accent, true);
        }

        int statY = top;
        if (config.showAverage) {
            stat(canvas, "avg", meter.average(), right, statY);
            statY += STATS_LINE_H;
        }
        if (config.showMinimum) {
            stat(canvas, "min", meter.minimum(), right, statY);
            statY += STATS_LINE_H;
        }
        if (config.showMaximum) {
            stat(canvas, "max", meter.maximum(), right, statY);
        }
        return top + block;
    }

    private static void stat(Canvas canvas, String label, float value, int right, int y) {
        String text = number(value);
        int valueWidth = canvas.textWidth(text);
        canvas.text(text, right - valueWidth, y, Palette.INK_SOFT, true);
        canvas.text(label, right - valueWidth - 5 - canvas.textWidth(label), y, Palette.INK_FAINT, false);
    }

    private void strip(Canvas canvas, int x, int y, int width) {
        // 2px is the thinnest that still reads at GUI scale 2. Any thicker and it starts
        // competing with the number for attention.
        canvas.fill(x, y, x + width, y + 2, 0x24FFFFFF);

        // Quarter marks. It reads as a ruler rather than a progress bar.
        for (int quarter = 1; quarter <= 3; quarter++) {
            int tick = x + width * quarter / 4;
            canvas.fill(tick, y - 1, tick + 1, y + 3, 0x3AFFFFFF);
        }

        // Bands are fractions of one server tick, so 20 TPS and 40 TPS read the same.
        float period = meter.tickMillis();
        int syncWidth = Math.round(width * 0.1f);
        canvas.fill(x, y, x + syncWidth, y + 2, Palette.alpha(Palette.SYNC, 150));
        canvas.fill(x + width - syncWidth, y, x + width, y + 2, Palette.alpha(Palette.SYNC, 150));

        int crossedFrom = Math.round(width * 0.35f);
        int crossedTo = Math.round(width * 0.65f);
        canvas.fill(x + crossedFrom, y, x + crossedTo, y + 2, Palette.alpha(Palette.CROSSED, 90));

        if (meter.hasReading()) {
            int marker = x + Math.round(width * meter.latest() / period);
            canvas.fill(marker - 2, y - 2, marker + 2, y + 4, 0x59000000);
            canvas.fill(marker - 1, y - 2, marker + 1, y + 4, Palette.INK);
        }
    }

    private void spark(Canvas canvas, int x, int y, int width, int height) {
        int count = meter.historySize();
        if (count == 0) {
            return;
        }
        int pitch = 3;
        int columns = Math.max(1, width / pitch);

        for (int column = 0; column < columns; column++) {
            int from = count * column / columns;
            int to = Math.max(from + 1, count * (column + 1) / columns);
            float peak = 0.0f;
            for (int i = from; i < to && i < count; i++) {
                peak = Math.max(peak, meter.historyAt(i));
            }
            if (peak <= 0.0f) {
                continue;
            }
            int bar = Math.max(1, Math.round(peak / meter.tickMillis() * height));
            int barX = x + column * pitch;
            boolean newest = column == columns - 1;
            canvas.fill(barX, y + height - bar, barX + 2, y + height,
                    newest ? Palette.INK : 0x40FFFFFF);
        }
    }

    private static String number(float value) {
        return Float.isNaN(value) ? "---" : String.format(Locale.ROOT, "%.1f", value);
    }

    private static int statLines(Config config) {
        int lines = 0;
        if (config.showAverage) {
            lines++;
        }
        if (config.showMinimum) {
            lines++;
        }
        if (config.showMaximum) {
            lines++;
        }
        return lines;
    }
}
