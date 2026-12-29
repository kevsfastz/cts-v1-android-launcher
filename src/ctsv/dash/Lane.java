package ctsv.dash;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

/**
 * The rpm for a shift light with the cable alone. Visits bring about nine values a second, and at full throttle in a low gear the engine
 * gains several hundred rpm between two of them. So near the shift point the cable stays with the engine, and the engine computer sends
 * packets by itself, 40 a second (tried in the car on 12/25/2026, but not this way: not proven on a car yet).
 *
 * From 2,200 rpm before the shift point on, while the rpm rises or the gas pedal is far down. It goes back to the body network as soon as
 * the rpm falls away or stays the same, after four seconds at the latest, hears that for as long as between two visits, and may come
 * back. A second packet has the oil pressure and the coolant, because a warning needs those. Whatever the driver taps, whatever has to be
 * given back or is about to be said only once ends it at once, see Sender.turn().
 *
 * Only for the engine of 2006 and 2007: the older one is on the body network itself, with ten values a second. Next to a box the cable has
 * the engine for itself and brings packets all the time, see Fast. And only while somebody asks for a value as fast as it goes: a page
 * that has forgotten to say that it is gone keeps nobody over there. The reader's thread; shift() is the page's, on the main thread.
 */
final class Lane {
    private Lane() {
    }

    static final int BEFORE_RPM = 2200;
    static final long MOST_MS = 4000L;
    /** after it the body network is heard for as long as between two visits, and the way there */
    private static final long ENDS_MS = 5000L, HOME_MS = 95L, WAY_MS = 150L, STOP_MS = 400L;
    /** the rpm rises: so many in a second, looked at over this time */
    private static final int RISES = 350, FALLS = 750, UNDER_RPM = 500;
    private static final long OVER_MS = 180L, OLD_MS = 450L;
    /** without a rise for so long, and the pedal not far down, there is nothing to see */
    private static final long STEADY_MS = 500L;
    /** the pedal, in percent */
    private static final int FAR = 60;
    private static final long FRESH_MS = 400L, SILENT_MS = 300L, REST_MS = 10000L, ASK_MS = 500L, TELL_MS = 300L, CALM_MS = 700L;

    private static final List<String> HAVE = Collections.unmodifiableList(Arrays.asList(Engine.ASK, "10 2212B4", "10 221470", "10 220005"));
    /** rpm and the pedal in percent; oil pressure and coolant */
    private static final String[] ORDERS = {"7E0 2C FE 00 0C 12 B4", "7E0 2C FD 14 70 00 05", "7E0 AA 04 FE FD"};
    static final String STOP = "7E0 AA 00";

    /** the shift point, 0 = nobody looks */
    private static volatile int at;
    /** the pedal as the car itself says it on the body network, in percent */
    private static volatile int pedal;
    private static volatile long pedalAt = -10000L;

    /** Main thread: the page with the shift light is there, or not any more (0). */
    static void shift(int rpm) {
        at = Math.max(0, rpm);
    }

    /** Main thread: the engine turns so fast that the cable is wanted there in a moment, with room for what is asked before that. */
    static boolean near(double rpm) {
        return at > 0 && rpm > at - BEFORE_RPM - UNDER_RPM;
    }

    /** Main thread: every message of the body network. */
    static void heard(int[] f, long now) {
        if (f.length < 5 || Signals.key(f[1], f[2], f[3]) != Signals.ACCELERATOR) return;
        pedal = f[4] * 100 / 254;
        pedalAt = now;
    }

    // ---------- the reader's thread ----------

    private static final int N = 32;
    private static final int[] rpms = new int[N];
    private static final long[] rpmAt = new long[N];
    private static int n;
    private static boolean in, first, owesStop;
    private static int step, bad, foot;
    private static long since, roseAt, restUntil, askAt, toldAt;
    /** when each of the two packets came last, and whether it did at all this time */
    private static final long[] cameAt = new long[2];
    private static final boolean[] came = new boolean[2];
    private static volatile long outAt = -10000L;
    private static volatile boolean looks;

    static void fresh() {
        in = owesStop = looks = false;
        step = bad = n = 0;
        restUntil = 0;
        outAt = -10000L;
    }

    /** What the engine computer has said about its speed, on a visit or in a packet. */
    static void rpm(int rpm, long now) {
        rpms[n % N] = rpm;
        rpmAt[n++ % N] = now;
        if (slope() >= RISES) roseAt = now;
    }

    private static int last() {
        return rpms[(n + N - 1) % N];
    }

    private static long lastAt() {
        return n == 0 ? -10000L : rpmAt[(n + N - 1) % N];
    }

    /** How fast it changes, in rpm a second, 0 when that is not known. */
    private static int slope() {
        for (int i = 2; i <= Math.min(n, N); i++) {
            int k = (n + N - i) % N;
            long ms = lastAt() - rpmAt[k];
            if (ms > OLD_MS) return 0;
            if (ms >= OVER_MS) return (int) ((last() - rpms[k]) * 1000L / ms);
        }
        return 0;
    }

    /** Whether the cable should be with the engine now, as far as the engine is concerned. */
    static boolean wanted(long now) {
        int a = at;
        // it takes a moment to get there: what the rpm will be by then. And once there it does not turn around at that very line
        int soon = in ? UNDER_RPM : Math.max(0, (int) (slope() * WAY_MS / 1000));
        if (a == 0 || !Asks.fast() || now < restUntil || now - lastAt() > FRESH_MS || last() + soon <= a - BEFORE_RPM) return false;
        if (!in) return now - outAt >= HOME_MS && (slope() >= RISES || (now - pedalAt < 1000 && pedal >= FAR && slope() > -RISES));
        // a warning needs the oil pressure and the coolant: the one with the rpm does not speak for the other one
        if (step == ORDERS.length && now - Math.min(cameAt[0], cameAt[1]) >= SILENT_MS) {
            fail(now);
            return false;
        }
        return now - since < MOST_MS && slope() > -FALLS && (now - roseAt < STEADY_MS || foot >= FAR || step < ORDERS.length);
    }

    /** It is over there, or on the way: what comes next, null = just listen to the packets. */
    static String next(long now) {
        if (!in) {
            in = true;
            step = 0;
            since = now;
            askAt = now;
            first = now - lastAt() >= HOME_MS;
            // on the way there the last rise counts
            roseAt = Math.max(roseAt, now - STEADY_MS / 2);
            foot = now - pedalAt < 1000 ? pedal : 0;
        }
        // back from home: the rpm of this moment first, the packets take a little longer
        return first ? Engine.ON_CAN : step < ORDERS.length ? ORDERS[step] : null;
    }

    /** One other value in between, but seldom: it costs two packets. */
    static boolean room(long now) {
        return step == ORDERS.length && now - askAt >= ASK_MS;
    }

    static void asked(long now) {
        askAt = now;
        first = false;
    }

    /** It goes home, whatever the reason. As often as wanted. */
    static void out(long now) {
        if (!in) return;
        in = false;
        outAt = now;
        looks = true;
        // it would end by itself 4.9 s later, but it is told. One of before is still owed when it did not even begin this time
        owesStop |= step == ORDERS.length;
        Asks.byThemselves(Collections.<String>emptyList());
    }

    static boolean in() {
        return in;
    }

    /** The engine computer still sends packets to nobody: told on a visit, once it is clear that nobody comes back for them at once. */
    static boolean owesStop(long now) {
        if (now - outAt >= ENDS_MS) owesStop = false;
        return owesStop && !in && now - outAt >= STOP_MS;
    }

    private static void fail(long now) {
        out(now);
        if (++bad < 2) return;
        bad = 0;
        restUntil = now + REST_MS;
        Journal.debug("engine: no packets for the shift light, visits for a while");
    }

    static void said(String f, List<int[]> answers, String trouble, long now) {
        if (f.equals(STOP)) {
            if (trouble == null) owesStop = false;
            return;
        }
        // only what comes to the order that is out leads on
        if (!in || step >= ORDERS.length || !f.equals(ORDERS[step])) return;
        boolean yes = trouble == null;
        if (f.startsWith("7E0 2C")) {
            yes = false;
            for (int[] a : answers) yes |= Fast.defined(f, a);
        }
        if (!yes) {
            fail(now);
            return;
        }
        if (++step < ORDERS.length) return;
        cameAt[0] = cameAt[1] = now;
        came[0] = came[1] = false;
        Asks.byThemselves(HAVE);
    }

    /** One packet. What the main thread has to do about it. */
    static List<Runnable> packet(int[] d, final long now) {
        ArrayList<Runnable> l = new ArrayList<Runnable>();
        // rpm in two bytes and the pedal; oil pressure and coolant
        int k = d.length >= 4 && d[0] == 0xFE ? 0 : d.length >= 3 && d[0] == 0xFD ? 1 : -1;
        if (!in || step < ORDERS.length || k < 0) return l;
        cameAt[k] = now;
        came[k] = true;
        if (came[0] && came[1]) bad = 0;
        if (k == 0) {
            rpm((d[1] << 8 | d[2]) / 4, now);
            foot = d[3];
            add(l, Asks.came(Engine.ASK, new int[]{d[1], d[2]}, now));
        } else {
            add(l, Asks.came("10 221470", new int[]{d[1]}, now));
            add(l, Asks.came("10 220005", new int[]{d[2]}, now));
            if (now - toldAt < TELL_MS) return l;
            toldAt = now;
            final int rpm = last(), oil = d[1], coolant = d[2];
            // the oil watch and the warnings hear it as well: the car's own messages do not come in meanwhile
            l.add(new Runnable() {
                @Override
                public void run() {
                    CarLink.engineSaid(rpm, oil, coolant);
                }
            });
        }
        return l;
    }

    private static void add(List<Runnable> l, Runnable r) {
        if (r != null) l.add(r);
    }

    /** Main thread, a few times a second: once after it, when nothing hurries, what the car may have said meanwhile is asked for. */
    static boolean calm(long now) {
        if (!looks || in || now - outAt < CALM_MS) return false;
        looks = false;
        return true;
    }
}
