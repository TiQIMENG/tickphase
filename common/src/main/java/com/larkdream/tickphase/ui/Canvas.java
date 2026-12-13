package com.larkdream.tickphase.ui;

/**
 * The draw calls this mod uses. GuiGraphics and GuiGraphicsExtractor both fit this shape.
 */
public interface Canvas {

    int width();

    int height();

    int textWidth(String text);

    void fill(int x0, int y0, int x1, int y1, int argb);

    void text(String text, int x, int y, int argb, boolean shadow);

    /** Scales everything drawn afterwards, around {@code (originX, originY)}. */
    void pushScale(int originX, int originY, float scale);

    void pop();
}
