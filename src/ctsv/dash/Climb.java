package ctsv.dash;

/**
 * How fast the engine speed is now, while it climbs. What the engine computer says is already old when the light stands on the glass,
 * and at full throttle in a low gear the engine has gained a few hundred rpm by then. So as long as it climbs steadily the light goes by
 * what the engine speed has become since: the last reading, and what it gains in the time that has gone by.
 *
 * Only for the shift light, the number on the page is always the real reading. Only with three readings in a row that climb, never more
 * than 400 rpm ahead, and not faster than an engine can in gear: with the clutch in it flies up, and that is no moment to shift. The
 * clutch itself is not asked for, because every question takes time from the engine speed.
 *
 * Rather a little late than early: how careful it is was tried on the recorded drives, see ClimbTests. Ten readings a second say less
 * about now than forty, so then it goes only part of the way.
 *
 * Nothing is made new in here. No Android in here. Main thread only.
 */
final class Climb {
    static final int MOST = 400;
    /** rpm a second: under it nobody is late, over it the clutch is in */
    private static final int SLOWEST = 300, FASTEST = 4600;
    /** three readings may take this long, and what is older than that says nothing about now */
    private static final long LOOK_MS = 420, NEAR_MS = 110, OLD_MS = 300;
    /** from the engine computer to here, as far as anybody knows without a car: over its own network, and over the body network of 2004 and 2005 */
    static final int READ_MS = 6, READ_BODY_MS = 12;
    /** from here to the glass: two pictures of the radio */
    static final int GLASS_MS = 28;
    /** and so much of it is left out, to be on the safe side */
    private static final int LESS_MS = 9;
    /** readings further apart than this are few: only so much of the way, and never more than that */
    private static final long FEW_MS = 60;
    private static final double PART = 0.8;
    private static final int MOST_FEW = 250;

    private static final int N = 16;
    private final double[] rpm = new double[N];
    private final long[] at = new long[N];
    private int n;
    private double gains;
    private boolean few;
    private int readMs = READ_MS;

    void body(boolean is) {
        readMs = is ? READ_BODY_MS : READ_MS;
    }

    void forget() {
        n = 0;
        gains = 0;
    }

    private int i(int back) {
        return (n - 1 - back + N * 2) % N;
    }

    /** A reading, and when it came. */
    void heard(double v, long when) {
        if (Double.isNaN(v)) {
            forget();
            return;
        }
        if (n > 0 && when <= at[i(0)]) return;
        if (n >= N * 1000) n -= N * 500;
        rpm[n % N] = v;
        at[n++ % N] = when;
        few = n >= 3 && when - at[i(2)] > 2 * FEW_MS;
        gains = slope();
    }

    /** rpm a second, 0 when it does not climb steadily. */
    private double slope() {
        int all = Math.min(n, N), k = 1;
        long last = at[i(0)];
        while (k < all && last - at[i(k)] <= (k < 2 ? LOOK_MS : NEAR_MS)) {
            // a step down, and what was before it does not count
            if (rpm[i(k)] >= rpm[i(k - 1)]) break;
            k++;
        }
        if (k < 3 && all >= 3 && last - at[i(2)] <= LOOK_MS && rpm[i(2)] < rpm[i(1)] && rpm[i(1)] < rpm[i(0)]) k = 3;
        if (k < 3) return 0;
        int half = k / 2;
        double whole = (rpm[i(0)] - rpm[i(k - 1)]) * 1000.0 / (last - at[i(k - 1)]), late = (rpm[i(0)] - rpm[i(half)]) * 1000.0 / (last - at[i(half)]);
        // it climbs less than before: the newer half counts, and when it is much less he has lifted
        double s = Math.min(whole, late);
        return s < SLOWEST || whole > FASTEST || late > FASTEST || late < 0.8 * whole ? 0 : s;
    }

    /** It climbs, so it is another one with every picture. */
    boolean climbs(long now) {
        return gains > 0 && n > 0 && now - at[i(0)] <= OLD_MS;
    }

    /** The engine speed when a picture that is begun now stands on the glass. raw: the last reading, for when it does not climb. */
    double now(double raw, long now) {
        if (!climbs(now)) return raw;
        double more = gains * (now - at[i(0)] + readMs + GLASS_MS - LESS_MS) / 1000.0;
        return rpm[i(0)] + (few ? Math.min(MOST_FEW, PART * more) : Math.min(MOST, more));
    }
}
