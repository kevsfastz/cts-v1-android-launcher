package ctsv.dash;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;

/**
 * The search in the book. It finds what people type: "trans temp", "tires", "fan", "ect", a word that is not finished yet, and a
 * word with a wrong letter when nothing fits as it stands. No Android in here, so the tests can play it.
 */
final class Find {
    /** what people say, and the word the book has for it */
    private static final String[][] ALSO = {
            {"trans", "transmission"}, {"tranny", "transmission"}, {"temp", "temperature"}, {"temps", "temperature"}, {"hot", "temperature"}, {"psi", "pressure"}, {"press", "pressure"},
            {"volt", "voltage"}, {"volts", "voltage"}, {"battery", "charge"}, {"afr", "wideband"}, {"lambda", "oxygen"}, {"o2", "oxygen"}, {"o2s", "oxygen"}, {"ho2s", "oxygen"},
            {"tach", "rpm"}, {"rev", "rpm"}, {"speedo", "speed"}, {"mph", "speed"}, {"water", "coolant"}, {"antifreeze", "coolant"}, {"ect", "coolant"}, {"iat", "intake"},
            {"maf", "airflow"}, {"boost", "manifold"}, {"vacuum", "manifold"}, {"advance", "timing"}, {"ignition", "timing"}, {"spark", "timing"}, {"ping", "knock"}, {"detonation", "knock"},
            {"tyre", "tire"}, {"wheel", "tire"}, {"tpms", "tire"}, {"tpm", "tire"}, {"tps", "throttle"}, {"cel", "check"}, {"mil", "check"}, {"ses", "check"}, {"gas", "fuel"}, {"petrol", "fuel"},
            {"accelerator", "pedal"}, {"app", "pedal"}, {"boot", "trunk"}, {"bonnet", "hood"}, {"lamp", "light"}, {"headlamp", "headlight"}, {"blinker", "signal"}, {"hazard", "hazards"},
            {"aircon", "ac"}, {"cat", "converter"}, {"alt", "alternator"}, {"gen", "alternator"}, {"generator", "alternator"}, {"drl", "daytime"}, {"remote", "fob"}, {"keyless", "fob"},
            {"miss", "misfires"}, {"skip", "misfires"}, {"stereo", "radio"}, {"xm", "satellite"}, {"defrost", "defogger"}, {"defrosters", "defogger"}, {"window", "windows"}, {"seat", "seats"},
            {"fan", "blower"}, {"blower", "fan"}, {"cooling", "fans"}, {"vapor", "evap"}, {"canister", "evap"}, {"lock", "locks"}, {"theft", "alarm"}, {"afr", "ratio"}, {"fob", "key"}, {"heater", "blend"},
            {"barometer", "barometric"}, {"baro", "barometric"}, {"ambient", "outside"}, {"stopwatch", "time"}, {"crank", "starter"}};

    private static final class Entry {
        final Object what;
        /** 0 tests, 1 options, 2 values, 3 computers */
        final int kind;
        final boolean fitted, most, last;
        final String[] name, gm, other;
        final int length;

        Entry(Object what, int kind, boolean fitted, boolean most, boolean last, String name, String gm, String other) {
            this.what = what;
            this.kind = kind;
            this.fitted = fitted;
            this.most = most;
            this.last = last;
            this.name = split(name);
            this.gm = split(gm);
            this.other = split(other);
            length = name.length();
        }
    }

    private static final class Hit {
        final Entry e;
        final int score;
        /** every word is in the name itself */
        final boolean close;

        Hit(Entry e, int score, boolean close) {
            this.e = e;
            this.score = score;
            this.close = close;
        }
    }

    private final List<Entry> entries = new ArrayList<Entry>();

    Find(List<Book.Test> tests, List<Book.Option> options, List<Book.Value> values, List<Book.Computer> computers) {
        for (Book.Test t : tests) entries.add(new Entry(t, 0, t.fitted, false, t.forGm, t.name, t.gm, t.does + " " + t.computer.name));
        for (Book.Option o : options) entries.add(new Entry(o, 1, o.fitted, false, false, o.name, o.gm, o.does + " " + o.computer.name));
        for (Book.Value v : values) entries.add(new Entry(v, 2, v.fitted, v.most, v.forGm, v.name, v.gm, v.group + " " + v.computer.name));
        for (Book.Computer c : computers) entries.add(new Entry(c, 3, c.fitted, false, false, c.name, c.gm, c.does));
    }

    static String[] split(String s) {
        String t = s.toLowerCase(Locale.US).replace("a/c", "ac").replaceAll("[^a-z0-9]+", " ").trim();
        return t.isEmpty() ? new String[0] : t.split(" ");
    }

    List<Object> what(String words, boolean all) {
        String[] q = split(words == null ? "" : words);
        List<Object> found = new ArrayList<Object>();
        // the first letter of the next word: nothing yet
        if (q.length > 1 && q[q.length - 1].length() == 1 && !Character.isDigit(q[q.length - 1].charAt(0))) q = Arrays.copyOf(q, q.length - 1);
        if (q.length == 0) return found;
        // a word nobody has as it stands is taken as misspelled. One letter alone fits too much
        boolean[] loose = new boolean[q.length];
        for (int i = 0; i < q.length; i++) {
            loose[i] = q[i].length() >= 4;
            for (Entry e : entries) if (loose[i] && (all || e.fitted) && fits(q[i], e, false) > 0) loose[i] = false;
        }
        List<Hit> hits = new ArrayList<Hit>();
        for (Entry e : entries) {
            if (!all && !e.fitted) continue;
            int sum = 0;
            boolean close = true;
            for (int i = 0; i < q.length && sum >= 0; i++) {
                int s = fits(q[i], e, loose[i]);
                if (s == 0) sum = -1;
                else sum += s;
                close &= s >= CLOSE;
            }
            if (sum > 0) hits.add(new Hit(e, sum / q.length + (e.most ? 15 : e.last ? -40 : 0) - Math.min(e.length, 60) / 6, close));
        }
        Collections.sort(hits, new Comparator<Hit>() {
            @Override
            public int compare(Hit a, Hit b) {
                if (a.close != b.close) return a.close ? -1 : 1;
                return a.e.kind != b.e.kind ? a.e.kind - b.e.kind : b.score - a.score;
            }
        });
        for (Hit h : hits) found.add(h.e.what);
        return found;
    }

    /** from here on a word is in the name */
    private static final int CLOSE = 45;

    /** 0 = not at all, 110 = the first word of the name */
    private static int fits(String q, Entry e, boolean loose) {
        int best = one(q, e, loose);
        for (String[] a : ALSO) if (a[0].equals(q) || a[0].equals(singular(q))) best = Math.max(best, one(a[1], e, false) * 9 / 10);
        return best;
    }

    private static int one(String q, Entry e, boolean loose) {
        int best = 0;
        for (int i = 0; i < e.name.length; i++) best = Math.max(best, like(q, e.name[i], loose) + (i == 0 && like(q, e.name[i], loose) > 0 ? 10 : 0));
        if (best >= CLOSE) return best;
        for (String w : e.gm) best = Math.max(best, like(q, w, loose) * 4 / 10);
        for (String w : e.other) best = Math.max(best, like(q, w, loose) * 3 / 10);
        return best;
    }

    private static int like(String q, String w, boolean loose) {
        if (q.equals(w)) return 100;
        String a = singular(q), b = singular(w);
        if (a.equals(b)) return 95;
        if (q.length() >= 2 && w.startsWith(q)) return 80;
        // "switches" is longer than "switch"
        if (w.length() >= 4 && a.startsWith(b) && a.length() - b.length() <= 2) return 75;
        if (q.length() >= 4 && w.contains(q)) return 60;
        return loose && close(a, b) ? 50 : 0;
    }

    static String singular(String w) {
        if (w.length() > 4 && w.endsWith("ies")) return w.substring(0, w.length() - 3) + "y";
        return w.length() > 3 && w.endsWith("s") && !w.endsWith("ss") ? w.substring(0, w.length() - 1) : w;
    }

    /** One wrong, missing or additional letter, or two that changed places; two of these in a long word. */
    private static boolean close(String a, String b) {
        int most = a.length() >= 8 ? 2 : 1;
        // the word may not be finished yet
        if (b.length() > a.length() + most) b = b.substring(0, a.length());
        if (Math.abs(a.length() - b.length()) > most || a.charAt(0) != b.charAt(0) && a.length() < 6) return false;
        int[] before = new int[b.length() + 1], last = new int[b.length() + 1], now = new int[b.length() + 1];
        for (int j = 0; j <= b.length(); j++) last[j] = j;
        for (int i = 1; i <= a.length(); i++) {
            now[0] = i;
            for (int j = 1; j <= b.length(); j++) {
                int same = a.charAt(i - 1) == b.charAt(j - 1) ? 0 : 1;
                now[j] = Math.min(Math.min(now[j - 1], last[j]) + 1, last[j - 1] + same);
                if (i > 1 && j > 1 && a.charAt(i - 1) == b.charAt(j - 2) && a.charAt(i - 2) == b.charAt(j - 1)) now[j] = Math.min(now[j], before[j - 2] + 1);
            }
            System.arraycopy(last, 0, before, 0, last.length);
            System.arraycopy(now, 0, last, 0, now.length);
        }
        return last[b.length()] <= most;
    }

    @Override
    public String toString() {
        return entries.size() + " " + Arrays.asList(ALSO).size();
    }
}
