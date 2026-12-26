package ctsv.dash;

import java.util.Arrays;
import java.util.HashMap;

/**
 * What a value did in the last 15 minutes, one point every two seconds, and its lowest and highest since the engine was started.
 * Only what was heard while somebody looked is in here: a gap stays a gap. Nothing is made new while it is filled or read.
 * No Android in here. Main thread only.
 */
final class GaugePast {
    static final int EVERY_MS = 2000, KEPT = 450;

    private final float[] v = new float[KEPT];
    /** the two seconds of the newest point, counted from the radio's start */
    private long slot = Long.MIN_VALUE;
    float lowest = Float.NaN, highest = Float.NaN;

    private GaugePast() {
        Arrays.fill(v, Float.NaN);
    }

    private static final HashMap<String, GaugePast> ALL = new HashMap<String, GaugePast>();
    private static boolean ran;

    /** when the engine was started and when it was last heard running, -1 = it does not run */
    private static long startedAt = -1, ranAt = -1;
    /** it ran and was switched off: the numbers of that drive stay until the next start, and what a standing engine says is not one of them */
    private static boolean stood;
    /** the starter pulls the battery down, and the oil needs a moment to get to the gauge: that is not how the engine runs */
    private static final long SETTLE_MS = 5000;
    /** a car that says nothing for so long has been left, whatever it said last */
    private static final long LEFT_MS = 60000;
    /** the engine speed itself counts from the first moment */
    private boolean atOnce;

    static GaugePast of(String id) {
        GaugePast p = ALL.get(id);
        if (p == null) {
            ALL.put(id, p = new GaugePast());
            p.atOnce = id.equals(GaugeValue.RPM);
        }
        return p;
    }

    /** The engine starts: lowest and highest begin again. NaN = nobody knows, and that changes nothing. off: it is off for certain. */
    static void engine(double rpm, boolean off, long now) {
        if (off || ran && ranAt >= 0 && now - ranAt > LEFT_MS) {
            stood |= ran;
            ran = false;
            startedAt = -1;
        }
        if (off || Double.isNaN(rpm)) return;
        boolean runs = rpm >= 400;
        if (runs) ranAt = now;
        if (runs && !ran) {
            startedAt = now;
            stood = false;
            for (GaugePast p : ALL.values()) p.lowest = p.highest = Float.NaN;
        }
        if (rpm < 50) stood |= ran;
        if (runs || rpm < 50) ran = runs;
        if (!ran) startedAt = -1;
    }

    /** When the engine was started, -1 = it does not run, as far as anybody has heard. */
    static long started() {
        return startedAt;
    }

    boolean empty() {
        return slot == Long.MIN_VALUE;
    }

    static void forget() {
        ALL.clear();
        ran = false;
        startedAt = ranAt = -1;
        stood = false;
    }

    /** "Start over": from the reading now. */
    void again() {
        lowest = highest = slot == Long.MIN_VALUE ? Float.NaN : v[(int) (slot % KEPT)];
    }

    /** A reading; now: elapsedRealtime. True when the graph has one more point. */
    boolean heard(double x, long now) {
        long s = now / EVERY_MS;
        boolean more = s != slot;
        if (slot == Long.MIN_VALUE || s - slot >= KEPT || s < slot) Arrays.fill(v, Float.NaN);
        else for (long i = slot + 1; i <= s; i++) v[(int) (i % KEPT)] = Float.NaN;
        slot = s;
        if (Double.isNaN(x)) return more;
        float f = (float) x;
        v[(int) (s % KEPT)] = f;
        if (stood || !atOnce && startedAt >= 0 && now - startedAt < SETTLE_MS) return more;
        if (!(lowest <= f)) lowest = f;
        if (!(highest >= f)) highest = f;
        return more;
    }

    /** A made-up line: the engine has been running all that time, so every point of it is one of the lowest and highest. */
    void pretended(long now) {
        if (!ran) {
            ran = true;
            stood = false;
            startedAt = Math.max(0, now - (long) KEPT * EVERY_MS);
            ranAt = now;
        }
        lowest = highest = Float.NaN;
        for (float f : v) {
            if (Float.isNaN(f)) continue;
            if (!(lowest <= f)) lowest = f;
            if (!(highest >= f)) highest = f;
        }
    }

    /** The newest n points up to now, the newest one last; NaN where nobody listened. */
    void last(float[] to, int n, long now) {
        long s = now / EVERY_MS;
        for (int i = 0; i < n; i++) {
            long at = s - (n - 1 - i);
            to[i] = slot == Long.MIN_VALUE || at > slot || slot - at >= KEPT || at < 0 ? Float.NaN : v[(int) (at % KEPT)];
        }
    }
}
