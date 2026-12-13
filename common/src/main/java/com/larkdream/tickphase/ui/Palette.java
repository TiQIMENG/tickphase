package com.larkdream.tickphase.ui;

/**
 * Colours. Text is white with alpha rather than a fixed grey, so it works over both the
 * card and the game behind it.
 */
public final class Palette {

    private Palette() {
    }

    public static final int CARD = 0x14171C;
    public static final int CARD_SHADE = 0x0B0D11;

    public static final int INK = 0xFFF7FAFC;
    public static final int INK_SOFT = 0xFFC9D2DD;
    public static final int INK_DIM = 0xFF8D98A6;
    public static final int INK_FAINT = 0xFF5F6875;

    public static final int SYNC = 0xFF5EE39B;
    public static final int CROSSED = 0xFFB9A2FF;
    public static final int DRIFT = 0xFFFFC961;
    public static final int IDLE = 0xFF6B7280;

    /** Fill and edge for cards, as alphas so the backdrop setting scales both. */
    public static final int CARD_ALPHA = 150;
    public static final int EDGE_ALPHA = 30;

    public static final int ROW_HOVER = 0x14FFFFFF;
    public static final int ROW_ACTIVE = 0x24FFFFFF;
    public static final int RULE = 0x18FFFFFF;

    public static int alpha(int argb, int alpha) {
        return (alpha << 24) | (argb & 0xFFFFFF);
    }

    public static int zoneColour(boolean hasReading, com.larkdream.tickphase.TickMeter.Zone zone) {
        if (!hasReading) {
            return IDLE;
        }
        return switch (zone) {
            case SYNC -> SYNC;
            case CROSSED -> CROSSED;
            case DRIFT -> DRIFT;
        };
    }
}
