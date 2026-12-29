package ctsv.dash;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;

/**
 * The values one page looks at. It says which ones it needs, and only those are asked for, as often as it wants them; many of them come
 * in one answer. What the car does not say is "--". Main thread only, no Android in here.
 */
final class Reads {
    /** the setting: the ids of the ones that were picked to watch */
    static final String PICKED = "tech2Watch";

    static List<Book.Value> picked(Book b, String saved) {
        List<Book.Value> l = new ArrayList<Book.Value>();
        for (String id : saved.split(" ")) {
            Book.Value v = b.value(id);
            if (v != null && !l.contains(v) && l.size() < Tape.MOST && AskList.not(v.ask) == null) l.add(v);
        }
        return l;
    }

    /** was: what stood there. A value that only another year has stays in it. */
    static String saved(Book b, List<Book.Value> l, String was) {
        StringBuilder s = new StringBuilder();
        for (Book.Value v : l) s.append(s.length() == 0 ? "" : " ").append(v.id);
        for (String id : was.split(" ")) if (!id.isEmpty() && b.value(id) == null) s.append(s.length() == 0 ? "" : " ").append(id);
        return s.toString();
    }

    /** so long an answer still counts when no new one comes */
    private static final long OLD_MS = 6000L;

    private static final class Said {
        int[] data;
        long at;
        /** the engine was running when it came */
        boolean runs;
        /** too old by now, and that was news already */
        boolean old;
    }

    private final HashMap<String, Said> said = new HashMap<String, Said>();
    private final HashMap<String, String> why = new HashMap<String, String>();
    private Asks.Sub sub;
    private String[] asks = {};
    private int every;
    private int news;

    /** Goes up with everything new; also when an answer has become too old and "--" stands there from now on. */
    int news() {
        for (Said s : said.values()) if (!s.old && old(s)) {
            s.old = true;
            news++;
        }
        return news;
    }

    private boolean old(Said s) {
        return android.os.SystemClock.elapsedRealtime() - s.at > Math.max(OLD_MS, every * 4L);
    }

    /** What was said so far does not count any more. */
    void forget() {
        stop();
        said.clear();
        why.clear();
        news++;
    }

    /** From now on these, every so many ms. The same ones again change nothing, so it can be said at every look. */
    void want(Collection<Book.Value> values, int every) {
        LinkedHashSet<String> l = new LinkedHashSet<String>();
        if (!Car.demoNow()) for (Book.Value v : values) l.add(v.ask);
        String[] now = l.toArray(new String[0]);
        if (now.length == 0) {
            stop();
            return;
        }
        if (sub != null && every == this.every && Arrays.equals(now, asks)) return;
        stop();
        asks = now;
        this.every = every;
        sub = Asks.watch(now, every, new Asks.Heard() {
            @Override
            public void answer(String ask, int[] data, long at) {
                Said s = said.get(ask);
                if (s == null) said.put(ask, s = new Said());
                s.data = data;
                s.at = at;
                s.runs = CarLink.engineRuns();
                s.old = false;
                why.remove(ask);
                news++;
            }

            @Override
            public void no(String ask, String no) {
                said.remove(ask);
                why.put(ask, no);
                news++;
            }
        });
    }

    /** Nobody looks any more. What was said stays for the way back, until it is too old. */
    void stop() {
        if (sub != null) sub.stop();
        sub = null;
        asks = new String[0];
    }

    private int[] data(Book.Value v) {
        Said s = said.get(v.ask);
        return s == null || old(s) ? null : s.data;
    }

    /** It was that number when it came: an engine that has started since does not make it a measured one. */
    private boolean wasEarly(Book.Value v, int[] data) {
        return v.early(data) && !said.get(v.ask).runs;
    }

    /** Stands there in place of a number that nobody has measured. */
    static final String EARLY = "Not known yet";

    /** The engine computer has some numbers that mean nothing until the engine runs. For an answer that has just come. */
    static boolean early(Book.Value v, int[] data) {
        return v.early(data) && !CarLink.engineRuns();
    }

    double number(Book.Value v) {
        if (Car.demoNow()) return Pretend.number(v);
        int[] d = data(v);
        return d == null || wasEarly(v, d) ? Double.NaN : v.number(d);
    }

    String text(Book.Value v) {
        if (Car.demoNow()) return Pretend.text(v);
        int[] d = data(v);
        if (d != null && wasEarly(v, d)) return EARLY;
        return signed(v, d == null ? Book.NONE : v.text(d, Units.metric), d == null ? Double.NaN : v.number(d));
    }

    /** What goes both ways says so. */
    static String signed(Book.Value v, String text, double n) {
        return v.kind == Book.Kind.MIDDLE_BAR && n > 0 && !text.matches("[0.]+") ? "+" + text : text;
    }

    /** The unit, and nothing behind a word or behind "--". */
    static String unit(Book.Value v, String text) {
        if (v.kind == Book.Kind.SWITCH || v.kind == Book.Kind.WORD || text.equals(EARLY)) return "";
        // "--", or a word that stands in the place of a number: "Not ready" of a wideband
        for (int i = 0; i < text.length(); i++) if (Character.isDigit(text.charAt(i))) return v.unit(Units.metric);
        return "";
    }

    /** Why it does not come, in words, or "". */
    String why(Book.Value v) {
        String w = why.get(v.ask);
        return w == null ? "" : w;
    }

    /** Why none of them comes, when it is the same for all, or "". */
    String why() {
        String one = "";
        for (String a : asks) {
            String w = why.get(a);
            if (w == null || (!one.isEmpty() && !one.equals(w))) return "";
            one = w;
        }
        return one;
    }
}
