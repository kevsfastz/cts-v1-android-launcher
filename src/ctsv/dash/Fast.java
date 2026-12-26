package ctsv.dash;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Engine values as fast as they go: packets the engine computer sends by itself, for the rpm on the track page. Tried in the car on
 * 12/25/2026: 40 a second of each of two packets, the longest wait 28 ms. It stops 4.9 s after the last "we are here".
 *
 * Only with an adapter that belongs to the engine alone, next to a box on the body network. With the cable alone the visits come
 * faster with questions: a packet would have to be waited for over there, and the filters set every time. Only near the shift point the
 * cable stays there for a few seconds and takes packets too: shift(), see Lane.
 *
 * Which values: what Asks is asked for as fast as it goes, up to four. Two go into one packet, that is the form that was tried. They
 * are switched off again as soon as nobody wants them, and end by themselves when the launcher or the cable is gone. The reader's
 * thread of that adapter only.
 */
final class Fast {
    private Fast() {
    }

    private static final String[] ID = {"FE", "FD"};
    private static final String STOP = "7E0 AA 00", ONE = "7E0 AA 04 FE", BOTH = "7E0 AA 04 FE FD";
    private static final Pattern DEFINE = Pattern.compile("7E0 2C F[ED] ([0-9A-F]{2}) ([0-9A-F]{2}) ([0-9A-F]{2}) ([0-9A-F]{2})");
    /** goes along when an odd number of values is wanted: rpm with the timing is the packet that was tried */
    private static final String[] WITH = {"10 22000E", "10 220005"};
    private static final int MOST = 4;
    private static final long REST_MS = 10000L, GAP_MS = 700L, CALM_MS = 5000L;

    private static List<String> have = Collections.emptyList(), making = Collections.emptyList();
    private static boolean on;
    private static int step, bad, torn;
    private static long hereAt, onAt, restUntil;
    /** when each of the two came last: one that goes on coming does not speak for the other one */
    private static final long[] cameAt = new long[2];

    /**
     * Main thread: a page with a shift light is there, and this is its shift point in rpm; 0 when it goes. Nothing else to do: the values
     * come through Asks as always, faster near that point. With a box next to the cable they are that fast anyway.
     */
    static void shift(int rpm) {
        Lane.shift(rpm);
    }

    /** Only these orders, and only with numbers the 2006 engine has. */
    static boolean isOrder(String f) {
        if (STOP.equals(f) || ONE.equals(f) || BOTH.equals(f) || TestList.HERE_CAN.equals(f)) return true;
        Matcher m = f == null ? null : DEFINE.matcher(f);
        return m != null && m.matches() && AskList.length("10 22" + m.group(1) + m.group(2)) + AskList.length("10 22" + m.group(3) + m.group(4)) <= 7
                && AskList.length("10 22" + m.group(1) + m.group(2)) > 0 && AskList.length("10 22" + m.group(3) + m.group(4)) > 0;
    }

    static void fresh() {
        off();
        making = Collections.emptyList();
        step = bad = torn = 0;
        restUntil = 0;
    }

    private static void off() {
        on = false;
        have = Collections.emptyList();
        making = Collections.emptyList();
        Asks.byThemselves(have);
    }

    static boolean on() {
        return on;
    }

    private static List<String> filled(List<String> l) {
        if (l.size() % 2 == 0) return l;
        ArrayList<String> a = new ArrayList<String>(l);
        a.add(l.contains(WITH[0]) ? WITH[1] : WITH[0]);
        return a;
    }

    /** What has to be said now, or null. wanted: false = it has to end, whoever looks. */
    static String next(boolean wanted, long now) {
        List<String> want = wanted && now >= restUntil ? filled(Asks.forPackets(MOST)) : Collections.<String>emptyList();
        if (on) {
            if (!want.equals(have)) return STOP;
            // it began anew, or the cable did: once more from the beginning. When that does not help either, single questions
            if (now - Math.min(cameAt[0], have.size() > 2 ? cameAt[1] : now) >= GAP_MS) {
                torn = now - onAt >= CALM_MS ? 1 : torn + 1;
                if (torn < 3) off();
                else rest(now);
                if (now < restUntil) return null;
            } else return now - hereAt >= TestList.HERE_MS ? TestList.HERE_CAN : null;
        }
        if (want.isEmpty()) return null;
        if (!want.equals(making)) {
            making = want;
            step = 0;
        }
        if (step * 2 < making.size()) return "7E0 2C " + ID[step] + " " + Signals.spaced(making.get(step * 2).substring(5)) + " " + Signals.spaced(making.get(step * 2 + 1).substring(5));
        return making.size() > 2 ? BOTH : ONE;
    }

    /** What came of the last one. */
    static void said(String f, List<int[]> answers, String trouble, long now) {
        if (f.equals(TestList.HERE_CAN)) {
            hereAt = now;
            return;
        }
        if (f.equals(STOP)) {
            off();
            return;
        }
        if (f.startsWith("7E0 2C")) {
            boolean yes = false;
            for (int[] a : answers) yes |= defined(f, a);
            if (yes) {
                step++;
                bad = 0;
            } else if (++bad >= 2) rest(now);
            return;
        }
        if (trouble != null) {
            rest(now);
            return;
        }
        on = true;
        have = making;
        hereAt = onAt = cameAt[0] = cameAt[1] = now;
        Asks.byThemselves(have);
    }

    /** "I know this packet now", and it means the one of this order. */
    static boolean defined(String f, int[] a) {
        return a.length > 2 && a[1] == 0x6C && a[2] == Integer.parseInt(f.substring(7, 9), 16);
    }

    /** It does not work now: single questions for a while. */
    private static void rest(long now) {
        off();
        bad = step = torn = 0;
        restUntil = now + REST_MS;
        Journal.debug("engine: no packets, single questions for a while");
    }

    /** One packet. What the main thread has to do about it. */
    static List<Runnable> packet(int[] d, long now) {
        ArrayList<Runnable> l = new ArrayList<Runnable>();
        int k = d[0] == 0xFE ? 0 : d[0] == 0xFD ? 2 : -1;
        if (!on || k < 0 || k + 1 >= have.size()) return l;
        // only a whole one is one
        if (d.length < 1 + AskList.length(have.get(k)) + AskList.length(have.get(k + 1))) return l;
        cameAt[k / 2] = now;
        int at = 1;
        for (int i = k; i < k + 2; i++) {
            int n = AskList.length(have.get(i));
            Runnable r = Asks.came(have.get(i), java.util.Arrays.copyOfRange(d, at, at + n), now);
            if (r != null) l.add(r);
            at += n;
        }
        return l;
    }
}
