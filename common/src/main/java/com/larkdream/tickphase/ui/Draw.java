package com.larkdream.tickphase.ui;

/**
 * Rounded rectangles and matching one pixel outlines, drawn as horizontal slices so the
 * corners stay smooth at any GUI scale.
 */
public final class Draw {

    private Draw() {
    }

    /** How far a row of the corner arc is pulled in from the straight edge. */
    private static int inset(int radius, int row) {
        double dy = radius - row - 0.5;
        return (int) Math.round(radius - Math.sqrt(Math.max(0.0, (double) radius * radius - dy * dy)));
    }

    public static void roundedRect(Canvas canvas, int x, int y, int width, int height, int radius, int argb) {
        int r = Math.max(0, Math.min(radius, Math.min(width, height) / 2));
        if (r == 0) {
            canvas.fill(x, y, x + width, y + height, argb);
            return;
        }
        canvas.fill(x, y + r, x + width, y + height - r, argb);
        for (int row = 0; row < r; row++) {
            int edge = inset(r, row);
            canvas.fill(x + edge, y + row, x + width - edge, y + row + 1, argb);
            canvas.fill(x + edge, y + height - row - 1, x + width - edge, y + height - row, argb);
        }
    }

    /** One pixel outline that follows the same curve. */
    public static void roundedRing(Canvas canvas, int x, int y, int width, int height, int radius, int argb) {
        int r = Math.max(0, Math.min(radius, Math.min(width, height) / 2));
        for (int row = 0; row < height; row++) {
            int fromTop = Math.min(row, height - 1 - row);
            int edge = r == 0 ? 0 : inset(r, Math.min(fromTop, r - 1));
            boolean straight = fromTop == 0 || fromTop >= r;
            if (straight) {
                canvas.fill(x + edge, y + row, x + width - edge, y + row + 1, argb);
            } else {
                canvas.fill(x + edge, y + row, x + edge + 1, y + row + 1, argb);
                canvas.fill(x + width - edge - 1, y + row, x + width - edge, y + row + 1, argb);
            }
        }
    }

    /** Cards: translucent fill plus a hairline that keeps the edge readable on snow. */
    public static void card(Canvas canvas, int x, int y, int width, int height, int radius,
                            int fill, int edge) {
        roundedRect(canvas, x, y, width, height, radius, fill);
        roundedRing(canvas, x, y, width, height, radius, edge);
    }
}
