package ctsv.dash;

import android.content.SharedPreferences;

/**
 * The car's own odometer. The cluster sends it by itself: at every key-on, and about every hundred meters on the road. C8 7B 60 01 and
 * four bytes, as one number 1/64 of a kilometer. Checked on eight recorded drives against the engine computer's own distance: 5.46
 * against 5.51 miles, 2.16 against 2.15, 4.60 against 4.61, 4.93 against 4.94, 2.80 against 2.80. NOT PROVEN on a 2004 or 2005.
 * No Android in here but the settings' own interface. Main thread only.
 */
final class Miles {
    private Miles() {
    }

    /** the setting: what it said last */
    static final String KEY = "odometer";
    private static final double PER_MILE = 64 * 1.609344;
    /** a million miles; what is more is no reading */
    private static final long MOST = (long) (1000000 * PER_MILE);
    /** driven in between without the radio on: more than this has to be said twice */
    private static final long JUMP = 64 * 2000;
    private static long now, last, doubt;

    /** counters: the small file, see Counters. That one also writes down what is heard here. */
    static void load(SharedPreferences counters) {
        Object v = counters.getAll().get(KEY);
        last = v instanceof Long && (Long) v > 0 && (Long) v <= MOST ? (Long) v : 0;
        now = doubt = 0;
    }

    /** Every message, without its checksum. */
    static void heard(int[] f) {
        if (f.length != 8 || f[1] != 0x7B || f[2] != Signals.CLUSTER || f[3] != 0x01 || !Signals.report(f)) return;
        long v = (long) f[4] << 24 | f[5] << 16 | f[6] << 8 | f[7];
        if (v <= 0 || v > MOST) return;
        // backwards, or a week's driving at once: another cluster, or a message that is not what it seems
        if (last != 0 && (v < last || v - last > JUMP) && !(doubt != 0 && v >= doubt && v - doubt < 640)) {
            doubt = v;
            return;
        }
        doubt = 0;
        now = last = v;
        Counters.put(KEY, last);
        Counters.look();
    }

    /** In miles, NaN = not heard yet since the launcher started. */
    static double now() {
        return now == 0 ? Double.NaN : now / PER_MILE;
    }

    /** The last one that was ever heard, also from before the radio was off; NaN = none. */
    static double last() {
        return last == 0 ? Double.NaN : last / PER_MILE;
    }
}
