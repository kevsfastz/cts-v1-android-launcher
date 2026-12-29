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
    /** only of the oil pressure, whose minimum goes with the engine speed: the speed at the lowest and at the highest one */
    float lowestRpm = Float.NaN, highestRpm = Float.NaN;
    /** and the reading that had the least room over GM's minimum at its moment, or was the farthest under it, with its speed */
    float tight = Float.NaN, tightRpm = Float.NaN;
    private boolean oil;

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
    /** off for so long is another drive, and not a stall or a stop for fuel */
    private static final long LEFT_MS = 60000;
    /**
     * And a car that nobody hears for so long has been left, whatever it said last. Until then only the cable may be gone, with the engine
     * running: that ends no drive, and what was in the red stays.
     */
    private static final long SILENT_MS = 30 * 60000L;
    /** since the engine was heard last the key was turned off, or the radio has slept */
    private static boolean left;
    /** the engine speed itself counts from the first moment */
    private boolean atOnce;

    static GaugePast of(String id) {
        GaugePast p = ALL.get(id);
        if (p == null) {
            ALL.put(id, p = new GaugePast());
            p.atOnce = id.equals(GaugeValue.RPM);
            p.oil = Limits.name(id).equals(Limits.OIL);
        }
        return p;
    }

    /** The engine starts: lowest and highest begin again. NaN = nobody knows, and that changes nothing. off: it is off for certain. */
    static void engine(double rpm, boolean off, long now) {
        if (off || ran && ranAt >= 0 && now - ranAt > (left ? LEFT_MS : SILENT_MS)) {
            stood |= ran;
            ran = false;
            startedAt = -1;
        }
        cranks = !off && !ran && rpm >= 50 && rpm < 400;
        if (off || Double.isNaN(rpm)) {
            slow = slowBefore = is = Float.NaN;
            return;
        }
        is = (float) rpm;
        if (now - slowAt >= WITH_MS || now < slowAt) {
            slowBefore = now - slowAt < 2 * WITH_MS && now >= slowAt ? slow : Float.NaN;
            slow = Float.NaN;
            slowAt = now;
        }
        if (!(slow <= rpm)) slow = (float) rpm;
        boolean runs = rpm >= 400;
        if (runs && !ran) rested = ranAt < 0 || now - ranAt > LEFT_MS;
        if (runs) {
            ranAt = now;
            left = false;
        }
        if (runs && !ran) {
            startedAt = now;
            stood = false;
            for (GaugePast p : ALL.values()) p.nothing();
        }
        if (rpm < 50) stood |= ran;
        if (runs || rpm < 50) ran = runs;
        if (!ran) startedAt = -1;
    }

    /** The key was turned off, or the radio slept: when nothing is heard of the engine from here on, it is because it stands. */
    static void left() {
        left = true;
    }

    private static boolean cranks;
    /**
     * The oil pressure follows the engine speed after a moment, and the car says both one after the other: a reading is judged with the
     * lowest engine speed of the last second or two, not with the one a tap on the gas has just made. But one that stays under the minimum for
     * as long as the chime waits is no such moment: that one is judged as the gauge has shown it, also when it is over a second later.
     */
    private static final long WITH_MS = 1000;
    private static long slowAt;
    private static float slow = Float.NaN, slowBefore = Float.NaN, is = Float.NaN;

    private static float slowly() {
        return slowBefore <= slow || Float.isNaN(slow) ? slowBefore : slow;
    }

    /** The starter turns, or the engine has only just come up: the battery and the oil pressure are not yet what they are in a running engine. */
    static boolean settles(long now) {
        return cranks || ran && startedAt >= 0 && now >= startedAt && now - startedAt < SETTLE_MS;
    }

    private void nothing() {
        lowest = highest = lowestRpm = highestRpm = tight = tightRpm = Float.NaN;
    }

    private static boolean rested;

    /** Before that start it had been off for a minute or more: it is another drive, and not a stall or a stop for fuel. */
    static boolean rested() {
        return rested;
    }

    /** When the engine was started, -1 = it does not run, as far as anybody has heard. */
    static long started() {
        return startedAt;
    }

    boolean empty() {
        return slot == Long.MIN_VALUE;
    }

    /** The numbers of this one are of another scale from now on. */
    static void forget(String id) {
        ALL.remove(id);
    }

    static void forget() {
        ALL.clear();
        ran = false;
        startedAt = ranAt = -1;
        stood = cranks = rested = left = false;
        slow = slowBefore = is = Float.NaN;
        slowAt = 0;
    }

    /** "Start over": from the reading now. */
    void again() {
        float f = slot == Long.MIN_VALUE ? Float.NaN : v[(int) (slot % KEPT)];
        nothing();
        if (!Float.isNaN(f)) counts(f, slot * EVERY_MS);
    }

    private void counts(float f, long now) {
        float with = !oil ? Float.NaN : OilWatch.low(now) ? is : slowly();
        if (!(lowest <= f)) {
            lowest = f;
            lowestRpm = with;
        }
        if (!(highest >= f)) {
            highest = f;
            highestRpm = with;
        }
        if (!(with >= 400f) || tight - OilWatch.least(tightRpm) <= f - OilWatch.least(with)) return;
        tight = f;
        tightRpm = with;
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
        counts(f, now);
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
