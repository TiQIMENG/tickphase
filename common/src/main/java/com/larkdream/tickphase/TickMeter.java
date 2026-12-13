package com.larkdream.tickphase;

/**
 * How far our tick start sits from the server's tick anchor, in one-tick units. Tick length
 * comes from the game time those packets carry, so a 40 TPS server reads 25 ms.
 */
public final class TickMeter {

    /** One server tick, in nanoseconds, before calibration. */
    public static final long DEFAULT_TICK_NANOS = 50_000_000L;

    private static final int WINDOW = 240;
    private static final int MAX_WINDOW = 40;
    private static final double TWO_PI = Math.PI * 2.0;
    private static final float MIN_TICK_MILLIS = 5.0f;
    private static final float MAX_TICK_MILLIS = 200.0f;

    private final float[] samples = new float[WINDOW];
    private int size;
    private int cursor;

    private final float[] recent = new float[MAX_WINDOW];
    private int recentCursor;
    private int recentCount;

    private volatile long anchor;
    private volatile boolean anchored;
    private volatile float tickMillis = DEFAULT_TICK_NANOS / 1_000_000.0f;
    private volatile float latencyMillis;

    /**
     * Recent (game time, arrival) pairs. One anchor alone carries the whole network jitter
     * of that packet; a straight line through sixteen of them does not.
     */
    private static final int ANCHORS = 32;
    private final long[] anchorGameTime = new long[ANCHORS];
    private final long[] anchorArrival = new long[ANCHORS];
    private int anchorCount;
    private int anchorCursor;

    private volatile double fitSlope = Double.NaN;
    private volatile long fitBase;
    private volatile boolean fitReady;

    private long lastGameTime = Long.MIN_VALUE;
    private long lastGameTimeNanos;

    private float published = Float.NaN;
    private int sincePublish;

    private Config.Smoothing smoothing = Config.Smoothing.MEDIUM;

    private float average;
    private float minimum;
    private float maximum;

    private volatile float stabilityAverage = Float.NaN;
    private volatile float stabilityMinimum = Float.NaN;
    private volatile float stabilityMaximum = Float.NaN;

    public void configure(Config.Smoothing mode) {
        if (mode != null) {
            smoothing = mode;
        }
    }

    /**
     * Called from the netty thread the instant a time update is read off the socket.
     *
     * @param nanos    local arrival timestamp
     * @param gameTime the server's game time, used to measure how long its tick is
     */
    public void onTimeAnchor(long nanos, long gameTime) {
        calibrate(nanos, gameTime);
        // The packet left the server half a round trip before it landed here, so the real
        // boundary sits that far back. Without this the reading carries the player's ping.
        anchor = nanos - Math.round(latencyMillis * 0.5f * 1_000_000.0f);
        recordAnchor(nanos, gameTime);
        anchored = true;
    }

    private void recordAnchor(long nanos, long gameTime) {
        anchorGameTime[anchorCursor] = gameTime;
        anchorArrival[anchorCursor] = nanos;
        anchorCursor = (anchorCursor + 1) % ANCHORS;
        if (anchorCount < ANCHORS) {
            anchorCount++;
        }
        refit();
    }

    /**
     * Least squares through the anchors gives the server's tick length on our clock; the
     * smallest residual out of the window picks the packet that took the cleanest path,
     * which is the NTP clock filter trick. Queueing delay only ever adds, so the shortest
     * trip is the closest thing to the true one.
     */
    private void refit() {
        int n = anchorCount;
        if (n < 4) {
            fitReady = false;
            return;
        }
        long g0 = anchorGameTime[0];
        long n0 = anchorArrival[0];
        double sx = 0, sy = 0, sxx = 0, sxy = 0;
        for (int i = 0; i < n; i++) {
            double x = anchorGameTime[i] - g0;
            double y = anchorArrival[i] - n0;
            sx += x;
            sy += y;
            sxx += x * x;
            sxy += x * y;
        }
        double denom = n * sxx - sx * sx;
        if (denom == 0.0) {
            fitReady = false;
            return;
        }
        double slope = (n * sxy - sx * sy) / denom;
        if (!(slope > 1_000_000.0 && slope < 400_000_000.0)) {
            fitReady = false;
            return;
        }
        double intercept = (sy - slope * sx) / n;
        double[] residuals = new double[n];
        for (int i = 0; i < n; i++) {
            double pred = intercept + slope * (anchorGameTime[i] - g0);
            residuals[i] = (anchorArrival[i] - n0) - pred;
        }
        java.util.Arrays.sort(residuals);
        // A quarter of the way up the residuals, not the minimum. The server sends inside
        // its tick with some spread, so the smallest residual is biased low by that spread;
        // the 25th percentile cancels it and still ignores the queueing tail.
        double picked = residuals[Math.min(n - 1, Math.round(n * 0.25f))];
        fitSlope = slope;
        fitBase = n0 + Math.round(intercept + picked);
        tickMillis = (float) (slope / 1_000_000.0);
        fitReady = true;
    }

    /**
     * Round trip time in milliseconds, fed in from the client every tick. Smoothed because
     * a single spiky keep-alive would otherwise drag the whole reading with it.
     */
    public void setLatency(int millis) {
        if (millis <= 0 || millis > 5000) {
            return;
        }
        latencyMillis = latencyMillis <= 0.0f
                ? millis
                : latencyMillis * 0.85f + millis * 0.15f;
        recomputeStability();
    }

    /** Half of this is what the reading is compensated by. Zero until the first keep-alive. */
    public float latencyMillis() {
        return latencyMillis;
    }

    /** Called at the start of every client tick. */
    public void onClientTick() {
        if (!anchored) {
            return;
        }
        long now = System.nanoTime();
        if (fitReady) {
            double led = fitSlope;
            double base = fitBase - latencyMillis * 0.5f * 1_000_000.0;
            double raw = now - base;
            raw %= led;
            if (raw < 0) {
                raw += led;
            }
            float millis = (float) (raw / 1_000_000.0);
            push(millis);
            pushRecent(millis);
            recompute();
            recomputeStability();
            follow(millis);
            return;
        }
        long period = Math.round(tickMillis * 1_000_000.0);
        if (period <= 0L) {
            return;
        }
        long sinceAnchor = now - anchor;
        if (sinceAnchor < 0L) {
            return;
        }
        float raw = (sinceAnchor % period) / 1_000_000.0f;
        push(raw);
        pushRecent(raw);
        recompute();
        recomputeStability();
        follow(raw);
    }

    public void reset() {
        anchored = false;
        anchor = 0L;
        latencyMillis = 0.0f;
        anchorCount = 0;
        anchorCursor = 0;
        fitReady = false;
        fitSlope = Double.NaN;
        fitBase = 0L;
        lastGameTime = Long.MIN_VALUE;
        clearStats();
        tickMillis = DEFAULT_TICK_NANOS / 1_000_000.0f;
    }

    public boolean hasReading() {
        return !Float.isNaN(published);
    }

    /** True once a time update has been observed at least once on this connection. */
    public boolean isAnchored() {
        return anchored;
    }

    /** The value on screen: the mean of the last refresh window. */
    public float latest() {
        return published;
    }

    /** Length of one server tick in milliseconds, as measured from the game clock. */
    public float tickMillis() {
        return tickMillis;
    }

    public float average() {
        return average;
    }

    public float minimum() {
        return minimum;
    }

    public float maximum() {
        return maximum;
    }

    /**
     * The reading with the delay it should carry taken back out again, folded into one
     * tick. Half a round trip is how far the boundary has already moved by the time the
     * packet lands, so a reading that exactly matches it means the two are locked together.
     * Negative results wrap to the top, which is why 10 against 15 reads 45 and not 鈭?.
     */
    public float stability() {
        if (Float.isNaN(published)) {
            return Float.NaN;
        }
        return foldStability(published);
    }

    public float stabilityAverage() {
        return stabilityAverage;
    }

    public float stabilityMinimum() {
        return stabilityMinimum;
    }

    public float stabilityMaximum() {
        return stabilityMaximum;
    }

    private float foldStability(float reading) {
        float period = tickMillis;
        if (period <= 0.0f) {
            return Float.NaN;
        }
        float offset = (latencyMillis * 0.5f) % period;
        float folded = reading - offset;
        if (folded < 0.0f) {
            folded += period;
        }
        if (folded >= period) {
            folded -= period;
        }
        return folded;
    }

    /** Same circular mean as the reading, applied to the folded stability samples. */
    private void recomputeStability() {
        if (size == 0) {
            stabilityAverage = Float.NaN;
            stabilityMinimum = Float.NaN;
            stabilityMaximum = Float.NaN;
            return;
        }
        double sumSin = 0.0;
        double sumCos = 0.0;
        for (int i = 0; i < size; i++) {
            float folded = foldStability(historyAt(i));
            if (Float.isNaN(folded)) {
                stabilityAverage = Float.NaN;
                return;
            }
            double angle = TWO_PI * folded / tickMillis;
            sumSin += Math.sin(angle);
            sumCos += Math.cos(angle);
        }
        double mean = Math.atan2(sumSin, sumCos);
        if (mean < 0.0) {
            mean += TWO_PI;
        }
        stabilityAverage = (float) (mean / TWO_PI * tickMillis);

        float lo = Float.MAX_VALUE;
        float hi = -Float.MAX_VALUE;
        for (int i = 0; i < size; i++) {
            float delta = foldStability(historyAt(i)) - stabilityAverage;
            delta %= tickMillis;
            if (delta > tickMillis * 0.5f) {
                delta -= tickMillis;
            }
            lo = Math.min(lo, delta);
            hi = Math.max(hi, delta);
        }
        stabilityMinimum = stabilityAverage + lo;
        stabilityMaximum = stabilityAverage + hi;
    }

    public int historySize() {
        return size;
    }

    /** 0 is the oldest retained sample, {@code historySize() - 1} the newest. */
    public float historyAt(int index) {
        return samples[(cursor - size + index + WINDOW * 2) % WINDOW];
    }

    /**
     * Derives the server's tick length from the game clock: the server increments game
     * time once per tick, so the wall clock delta divided by the game time delta is the
     * tick. Smoothed, guarded, and a large step resets the statistics because the old
     * samples belong to a different period.
     */
    // TODO: assumes the server advances game time exactly once per tick. A core that fakes
    // the clock will calibrate to the wrong period and nothing here can tell.
    private void calibrate(long nanos, long gameTime) {
        if (lastGameTime != Long.MIN_VALUE) {
            long deltaTicks = gameTime - lastGameTime;
            long deltaNanos = nanos - lastGameTimeNanos;
            if (deltaTicks >= 1L && deltaTicks <= 400L
                    && deltaNanos > 1_000_000L && deltaNanos < 20_000_000_000L) {
                float sample = (float) (deltaNanos / 1_000_000.0 / deltaTicks);
                if (sample >= MIN_TICK_MILLIS && sample <= MAX_TICK_MILLIS) {
                    float smoothed = tickMillis * 0.7f + sample * 0.3f;
                    if (Math.abs(smoothed - tickMillis) > tickMillis * 0.2f) {
                        clearStats();
                        smoothed = sample;
                    }
                    tickMillis = smoothed;
                }
            }
        }
        lastGameTime = gameTime;
        lastGameTimeNanos = nanos;
    }

    private void clearStats() {
        size = 0;
        cursor = 0;
        recentCursor = 0;
        recentCount = 0;
        published = Float.NaN;
        sincePublish = 0;
        average = 0.0f;
        minimum = 0.0f;
        maximum = 0.0f;
        stabilityAverage = Float.NaN;
        stabilityMinimum = Float.NaN;
        stabilityMaximum = Float.NaN;
    }

    /**
     * Publishes the mean of the last window, once per window: at the default of twenty
     * ticks that is one reading a second, which is exactly how often the vanilla debug
     * screen refreshes its frame counter.
     */
    private void follow(float raw) {
        if (Float.isNaN(published)) {
            published = raw;
            sincePublish = 0;
            return;
        }
        if (++sincePublish >= smoothing.windowTicks()) {
            sincePublish = 0;
            float mean = recentMean(smoothing.windowTicks());
            if (!Float.isNaN(mean)) {
                published = mean;
            }
        }
    }

    private void pushRecent(float phase) {
        recent[recentCursor] = phase;
        recentCursor = (recentCursor + 1) % MAX_WINDOW;
        if (recentCount < MAX_WINDOW) {
            recentCount++;
        }
    }

    private float recentMean(int window) {
        int count = Math.min(window, recentCount);
        if (count == 0) {
            return Float.NaN;
        }
        double sin = 0.0;
        double cos = 0.0;
        for (int i = 0; i < count; i++) {
            int index = (recentCursor - count + i + MAX_WINDOW * 2) % MAX_WINDOW;
            double angle = recent[index] * TWO_PI / tickMillis;
            sin += Math.sin(angle);
            cos += Math.cos(angle);
        }
        if (sin == 0.0 && cos == 0.0) {
            return Float.NaN;
        }
        return wrap((float) (Math.atan2(sin, cos) * tickMillis / TWO_PI), tickMillis);
    }

    private void push(float phase) {
        samples[cursor] = phase;
        cursor = (cursor + 1) % WINDOW;
        if (size < WINDOW) {
            size++;
        }
    }

    /**
     * Averages are circular: the reading lives on a ring, not on a line, so a run of
     * samples straddling the wrap point (49.8, 0.1, 49.9) has to average near zero instead
     * of near half a tick. Minimum and maximum are reported as offsets from that mean,
     * which keeps them meaningful across the same wrap.
     */
    private void recompute() {
        double sin = 0.0;
        double cos = 0.0;
        for (int i = 0; i < size; i++) {
            double angle = historyAt(i) * TWO_PI / tickMillis;
            sin += Math.sin(angle);
            cos += Math.cos(angle);
        }
        if (sin == 0.0 && cos == 0.0) {
            return;
        }
        average = wrap((float) (Math.atan2(sin, cos) * tickMillis / TWO_PI), tickMillis);

        float low = 0.0f;
        float high = 0.0f;
        for (int i = 0; i < size; i++) {
            float delta = signedOffset(historyAt(i), average, tickMillis);
            low = Math.min(low, delta);
            high = Math.max(high, delta);
        }
        minimum = wrap(average + low, tickMillis);
        maximum = wrap(average + high, tickMillis);
        if (maximum < minimum) {
            // The window straddles the wrap: report the maximum on the far side so the
            // pair still reads min <= max (24.6 .. 25.4 rather than 24.6 .. 0.4).
            maximum += tickMillis;
        }
    }

    public static float wrap(float phase, float period) {
        float wrapped = phase % period;
        return wrapped < 0.0f ? wrapped + period : wrapped;
    }

    /** Shortest signed distance from {@code reference} to {@code phase}. */
    public static float signedOffset(float phase, float reference, float period) {
        float delta = wrap(phase - reference, period);
        return delta >= period / 2.0f ? delta - period : delta;
    }

    public enum Zone {
        /** Close to the server's tick boundary. */
        SYNC,
        /** Half a tick away: the client lands in the middle of the server's window. */
        CROSSED,
        /** Everything in between. */
        DRIFT
    }

    /** Thresholds are fractions of a tick, so they hold at 20 TPS and at 40 TPS alike. */
    public static Zone zoneOf(float phase, float period) {
        if (Float.isNaN(phase) || period <= 0.0f) {
            return Zone.DRIFT;
        }
        float fromBoundary = Math.min(phase, period - phase);
        if (fromBoundary <= period * 0.1f) {
            return Zone.SYNC;
        }
        if (phase >= period * 0.35f && phase <= period * 0.65f) {
            return Zone.CROSSED;
        }
        return Zone.DRIFT;
    }
}
