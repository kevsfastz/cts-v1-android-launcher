package ctsv.dash;

import android.os.SystemClock;

import java.util.HashMap;
import java.util.LinkedHashMap;

/**
 * The settings a dealer changes with a Tech 2: which block of which computer they are in, which bits, and which values there are.
 * The table is the Tech 2's own, 39 options in 17 blocks.
 *
 * A block holds many settings. So it is always read first, only the picked one's bits are changed, all of it is written, and read
 * again. What it was before the first change is kept for "put it back". mayWrite() is the last look before anything goes out: a
 * block is only written when the car has said it a moment ago, and when nothing but one option's bits is different.
 */
final class CarOptions {
    private CarOptions() {
    }

    /** "40 80", then the choices: "5:70=10" = byte 5, bits 70, value 10. A choice can have several parts. */
    private static final String[][] TABLE = {
            // running lights, front fog lamps, headlamp type, the one without a name, reverse lamps with the approach lights, seat memory, where it was sold, automatic headlamps
            {"40 80", "5:70=00", "5:70=10", "5:70=20", "5:70=40"}, {"40 80", "5:0C=00", "5:0C=04", "5:0C=08", "5:0C=0C"}, {"40 80", "3:01"}, {"40 80", "5:02"}, {"40 80", "5:80"}, {"40 80", "4:06"},
            {"40 80", "6:0F=00", "6:0F=01", "6:0F=02", "6:0F=03", "6:0F=04", "6:0F=05", "6:0F=06", "6:0F=07", "6:0F=08", "6:0F=09", "6:0F=0A", "6:0F=0B", "6:0F=0C", "6:0F=0D", "6:0F=0E"}, {"40 80", "5:01"},
            // siren, tilt sensor and intrusion sensor (each in both computers), right hand drive, tire monitor, theft alarm, horn, panic, steering effort
            {"42 80", "3:40"}, {"40 82", "4:20"}, {"42 80", "3:08"}, {"40 82", "4:10"}, {"42 80", "1:01"}, {"40 82", "4:08"}, {"40 82", "5:02"}, {"40 82", "5:08"},
            {"40 82", "4:01"}, {"40 82", "4:02"}, {"40 82", "4:04"}, {"40 82", "5:01"},
            // the front doors: which car, SRX or CTS
            {"A0 80", "3:01=00", "3:01=01"}, {"A1 80", "3:01=00", "3:01=01"},
            // how the car answers the fob, for driver 1 and 2; approach lights for driver 1, 2, and 3 with 4
            {"40 83", "1:30=00 4:80=00", "1:30=10 4:80=00", "1:30=20 4:80=00", "1:30=30 4:80=00", "1:30=20 4:80=80", "1:30=30 4:80=80"},
            {"40 83", "2:30=00 5:80=00", "2:30=10 5:80=00", "2:30=20 5:80=00", "2:30=30 5:80=00", "2:30=20 5:80=80", "2:30=30 5:80=80"}, {"40 83", "1:40"}, {"40 83", "2:40"}, {"40 83", "3:40"},
            // doors that lock by themselves, for driver 1 and 2; tap shift
            {"42 8A", "1:F0=00 3:F0=00 5:F0=00", "1:F0=00 3:F0=00 5:F0=F0", "1:F0=00 3:F0=80 5:F0=F0", "1:F0=00 3:F0=F0 5:F0=F0", "1:F0=80 3:F0=00 5:F0=F0", "1:F0=F0 3:F0=00 5:F0=F0"},
            {"42 8B", "1:F0=00 3:F0=00 5:F0=00", "1:F0=00 3:F0=00 5:F0=F0", "1:F0=00 3:F0=80 5:F0=F0", "1:F0=00 3:F0=F0 5:F0=F0", "1:F0=80 3:F0=00 5:F0=F0", "1:F0=F0 3:F0=00 5:F0=F0"}, {"42 80", "3:02"},
            // the factory radio: dimming, export, language, long wave, what is built in, region, traffic seek, which car
            {"80 AE", "4:1F=00", "4:1F=05", "4:1F=0A", "4:1F=0F", "4:1F=14", "4:1F=19", "4:1F=1E"}, {"80 80", "2:10"}, {"80 80", "1:07=00", "1:07=01", "1:07=02", "1:07=04", "1:07=06"}, {"80 93", "2:08"},
            {"80 83", "1:40"}, {"80 83", "1:80"}, {"80 83", "5:20"}, {"80 83", "5:10"}, {"80 83", "5:08"}, {"80 95", "1:02"}, {"80 95", "1:04"}, {"80 95", "1:08"}, {"80 95", "1:80"},
            {"80 81", "1:07=00", "1:07=01", "1:07=02", "1:07=03", "1:07=04"}, {"80 96", "1:07=00", "1:07=03", "1:07=04", "1:07=05"}, {"80 93", "2:40"}, {"80 95", "5:01=00", "5:01=01"},
            // OnStar: which phone network, its list, language
            {"97 5B", "1:0F=00", "1:0F=01", "1:0F=02", "1:0F=03", "1:0F=04", "1:0F=05", "1:0F=06", "1:0F=07", "1:0F=08", "1:0F=09", "1:0F=0A", "1:0F=0B", "1:0F=0C"}, {"97 5B", "5:80"},
            {"97 56", "1:0F=00", "1:0F=01", "1:0F=02"}};

    /** by block, all choices there are in it; a bare "4:20" is a switch, so it is there as 00 and as 20 */
    private static final LinkedHashMap<String, java.util.LinkedHashSet<String>> CHOICES = new LinkedHashMap<String, java.util.LinkedHashSet<String>>();

    static {
        for (String[] t : TABLE) {
            java.util.LinkedHashSet<String> l = CHOICES.get(t[0]);
            if (l == null) CHOICES.put(t[0], l = new java.util.LinkedHashSet<String>());
            for (int i = 1; i < t.length; i++) {
                if (t[i].contains("=")) l.add(t[i]);
                else {
                    l.add(t[i] + "=00");
                    l.add(t[i] + "=" + t[i].substring(2));
                }
            }
        }
    }

    static final long FRESH_MS = 15000L;
    private static final int LENGTH = 6;

    /** Another connection may be another car. */
    static synchronized void forget() {
        said.clear();
    }

    private static final class Said {
        int[] data;
        long at;
    }

    private static final HashMap<String, Said> said = new HashMap<String, Said>();

    static String choice(int at, int mask, int bits) {
        return at + ":" + Signals.hex(mask) + "=" + Signals.hex(bits);
    }

    /** The choice that sets exactly these bits under this mask, both for the whole block; null when there is none like it. */
    static String choice(String block, int[] mask, int[] bits) {
        if (mask != null && bits != null && CHOICES.containsKey(block)) for (String c : CHOICES.get(block)) {
            int[] m = new int[mask.length], b = new int[mask.length];
            for (String p : c.split(" ")) {
                int at = p.charAt(0) - '1';
                if (at >= m.length) continue;
                m[at] = Integer.parseInt(p.substring(2, 4), 16);
                b[at] = Integer.parseInt(p.substring(5), 16);
            }
            if (java.util.Arrays.equals(m, mask) && java.util.Arrays.equals(b, bits)) return c;
        }
        return null;
    }

    static boolean known(String block, String choice) {
        return CHOICES.containsKey(block) && CHOICES.get(block).contains(choice);
    }

    /** "40 82" as a question. */
    static String ask(String block) {
        return block.substring(0, 2) + " 3C" + block.substring(3);
    }

    /** The car has just said this block. */
    static synchronized void said(String block, int[] data, long at) {
        // the Tech 2 knows them with six bytes. A 2006 has only three in 42 80 (12/26/2026): that one can be looked at, and is not written
        if (data.length != LENGTH) {
            said.remove(block);
            return;
        }
        Said s = new Said();
        s.data = data.clone();
        s.at = at;
        said.put(block, s);
    }

    /** The block with only this choice's bits changed, or null when the block is too short for it. */
    static int[] with(int[] data, String choice) {
        int[] d = data.clone();
        for (String p : choice.split(" ")) {
            int at = p.charAt(0) - '1', mask = Integer.parseInt(p.substring(2, 4), 16), v = Integer.parseInt(p.substring(5), 16);
            if (at >= d.length || (v & ~mask) != 0) return null;
            d[at] = (d[at] & ~mask) | v;
        }
        return d;
    }

    /** The car has this choice. */
    static boolean has(int[] data, String choice) {
        int[] d = with(data, choice);
        return d != null && java.util.Arrays.equals(d, data);
    }

    static String frame(String block, int[] data) {
        return "6C " + block.substring(0, 2) + " F1 3B " + block.substring(3) + " " + Signals.hex(data);
    }

    /** What the block was before we changed it the first time, or null. */
    static int[] old(String block) {
        String s = Job.shelf == null ? null : Job.shelf.get("option " + block);
        return s == null ? null : Signals.bytes(s);
    }

    static synchronized boolean mayWrite(String f) {
        if (f.length() < 17 || !f.startsWith("6C ") || !f.startsWith(" F1 3B ", 5)) return false;
        String block = f.substring(3, 5) + " " + f.substring(12, 14);
        java.util.LinkedHashSet<String> choices = CHOICES.get(block);
        Said s = said.get(block);
        int[] d = Signals.bytes(f.substring(15));
        if (choices == null || s == null || d == null || SystemClock.elapsedRealtime() - s.at > FRESH_MS || d.length != s.data.length) return false;
        for (String c : choices) if (java.util.Arrays.equals(with(s.data, c), d)) return true;
        return java.util.Arrays.equals(old(block), d);
    }
}
