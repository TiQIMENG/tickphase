package com.larkdream.tickphase;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import net.fabricmc.loader.api.FabricLoader;

/**
 * Flat settings object, read from and written to config/tickphase.json.
 */
public final class Config {

    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static final String FILE_NAME = "tickphase.json";

    public boolean enabled = true;
    /** Where the overlay sits, as a fraction of the free space: 0 = left/top, 1 = right/bottom. */
    public float anchorX = 1.0f;
    public float anchorY = 0.0f;
    public boolean snapToGrid = true;
    public Style style = Style.CARD;
    public int scale = 100;
    public int opacity = 55;
    public Smoothing smoothing = Smoothing.MEDIUM;

    public boolean showValue = true;
    public boolean showAverage = false;
    public boolean showMinimum = false;
    public boolean showMaximum = false;
    public boolean showStrip = true;
    public boolean showSparkline = false;
    public boolean showStability = false;

    /** Card: the rounded panel. Minimal: one line of text, like the vanilla frame counter. */
    public enum Style {
        CARD,
        MINIMAL
    }

    /** How often the reading is refreshed, in client ticks (20 = once a second). */
    public enum Smoothing {
        OFF(1),
        LOW(10),
        MEDIUM(20),
        HIGH(40);

        private final int windowTicks;

        Smoothing(int windowTicks) {
            this.windowTicks = windowTicks;
        }

        public int windowTicks() {
            return windowTicks;
        }
    }

    public static Config load() {
        Path path = path();
        if (Files.isRegularFile(path)) {
            try {
                Config loaded = GSON.fromJson(Files.readString(path), Config.class);
                if (loaded != null) {
                    loaded.sanitise();
                    return loaded;
                }
            } catch (IOException | RuntimeException e) {
                TickphaseClient.LOG.warn("could not read {}, falling back to defaults", path, e);
            }
        }
        Config fresh = new Config();
        fresh.save();
        return fresh;
    }

    public void save() {
        Path path = path();
        try {
            Files.createDirectories(path.getParent());
            Files.writeString(path, GSON.toJson(this));
        } catch (IOException e) {
            TickphaseClient.LOG.warn("could not write {}", path, e);
        }
    }

    public Config copyFrom(Config other) {
        enabled = other.enabled;
        anchorX = other.anchorX;
        anchorY = other.anchorY;
        snapToGrid = other.snapToGrid;
        style = other.style;
        scale = other.scale;
        opacity = other.opacity;
        smoothing = other.smoothing;
        showValue = other.showValue;
        showAverage = other.showAverage;
        showMinimum = other.showMinimum;
        showMaximum = other.showMaximum;
        showStrip = other.showStrip;
        showSparkline = other.showSparkline;
        showStability = other.showStability;
        return this;
    }

    private void sanitise() {
        if (style == null) {
            style = Style.CARD;
        }
        if (smoothing == null) {
            smoothing = Smoothing.MEDIUM;
        }
        anchorX = clamp(anchorX, 0.0f, 1.0f);
        anchorY = clamp(anchorY, 0.0f, 1.0f);
        scale = clamp(scale, 50, 200);
        opacity = clamp(opacity, 0, 100);
    }

    private static int clamp(int value, int min, int max) {
        return Math.max(min, Math.min(max, value));
    }

    private static float clamp(float value, float min, float max) {
        return Math.max(min, Math.min(max, value));
    }

    private static Path path() {
        return FabricLoader.getInstance().getConfigDir().resolve(FILE_NAME);
    }
}
