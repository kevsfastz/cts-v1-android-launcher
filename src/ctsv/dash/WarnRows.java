package ctsv.dash;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.Date;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;

/** What the warnings page says: what is on, the worst first, and what came and went again, one line for each message. No Android in here. */
final class WarnRows {
    private WarnRows() {
    }

    static final int CAR = 0, STORM = 1, MINOR = 2;

    /** The car's warnings, the storm alerts, or what is not critical: the worst first, and otherwise as they came. */
    static List<Warn.Entry> on(List<Warn.Entry> active, int part) {
        List<Warn.Entry> on = new ArrayList<Warn.Entry>();
        for (Warn.Entry e : active) if (part == (e.key != null ? STORM : Warn.warning(e.kind) ? CAR : MINOR)) on.add(e);
        Collections.sort(on, new Comparator<Warn.Entry>() {
            @Override
            public int compare(Warn.Entry a, Warn.Entry b) {
                return a.kind - b.kind;
            }
        });
        return on;
    }

    /** "On since 4:12 PM", with what else there is to say. */
    static String since(Warn.Entry e) {
        // the connection was lost meanwhile: the car has not said it again yet
        if (e.detail != null && e.detail.startsWith("was on at ")) return "W" + e.detail.substring(1).replace(" am", " AM").replace(" pm", " PM");
        String s = "on since " + clock(Warn.wall(e.since), false);
        s = e.detail == null || e.detail.isEmpty() ? s : e.detail + ", " + s;
        return Character.toUpperCase(s.charAt(0)) + s.substring(1);
    }

    /** One message that came and went. */
    static final class Gone {
        final String text;
        int times;
        /** "3:58 to 4:12 PM, and 3:46 to 3:49 PM" */
        String when = "";
        private int kind;

        private Gone(String text) {
            this.text = text;
        }
    }

    static String warnings(int n) {
        return n == 1 ? "1 warning" : n + " warnings";
    }

    static String times(int n) {
        return n == 1 ? "1 time" : n + " times";
    }

    /** "Earlier today", when all of them were today. */
    static String title(List<Warn.Entry> cleared, long now) {
        for (Warn.Entry e : cleared) if (!sameDay(Warn.wall(e.until), now)) return "Earlier";
        return "Earlier today";
    }

    /** cleared: the newest first. What says that something is broken stands before what only says that it is dark. */
    static List<Gone> gone(List<Warn.Entry> cleared, long now) {
        LinkedHashMap<String, Gone> m = new LinkedHashMap<String, Gone>();
        LinkedHashMap<String, List<Warn.Entry>> of = new LinkedHashMap<String, List<Warn.Entry>>();
        for (Warn.Entry e : cleared) {
            Gone g = m.get(e.text);
            if (g == null) {
                m.put(e.text, g = new Gone(e.text));
                g.kind = e.kind;
                of.put(e.text, new ArrayList<Warn.Entry>());
            }
            g.times++;
            of.get(e.text).add(e);
        }
        List<Gone> l = new ArrayList<Gone>(m.values());
        for (Gone g : l) g.when = when(of.get(g.text), now);
        Collections.sort(l, new Comparator<Gone>() {
            @Override
            public int compare(Gone a, Gone b) {
                return rank(a) - rank(b);
            }

            private int rank(Gone g) {
                return 2 * g.kind + (WhyWords.of(g.text).codes ? 0 : 1);
            }
        });
        return l;
    }

    private static String when(List<Warn.Entry> l, long now) {
        // the same minute more than once is one thing that is said with a number
        LinkedHashMap<String, Integer> at = new LinkedHashMap<String, Integer>();
        boolean twice = false, spans = false;
        for (Warn.Entry e : l) {
            boolean day = !sameDay(Warn.wall(e.until), now);
            String from = clock(Warn.wall(e.since), day), to = clock(Warn.wall(e.until), day && !sameDay(Warn.wall(e.since), Warn.wall(e.until))), s;
            if (clock(Warn.wall(e.since), true).equals(clock(Warn.wall(e.until), true))) s = "at " + from;
            else {
                spans = true;
                // "3:58 to 4:12 PM": AM or PM only once
                s = (sameDay(Warn.wall(e.since), Warn.wall(e.until)) && from.endsWith(to.substring(to.length() - 2)) ? from.substring(0, from.length() - 3) : from) + " to " + to;
            }
            Integer n = at.get(s);
            twice |= n != null;
            at.put(s, n == null ? 1 : n + 1);
        }
        StringBuilder b = new StringBuilder();
        int i = 0, rest = at.size() > 3 ? at.size() - 2 : 0;
        for (java.util.Map.Entry<String, Integer> e : at.entrySet()) {
            if (rest > 0 && i == 2) break;
            int n = e.getValue();
            String s = e.getKey();
            if (twice) s = (n == 1 ? "once " : n == 2 ? "twice " : n + " times ") + (s.startsWith("at ") ? s : "from " + s);
            else if (!spans && i > 0) s = s.substring(3);
            b.append(i == 0 ? "" : twice || rest > 0 || i < at.size() - 1 ? ", " : spans ? ", and " : " and ").append(s);
            i++;
        }
        if (rest > 0) b.append(", and more");
        return Character.toUpperCase(b.charAt(0)) + b.substring(1);
    }

    private static boolean sameDay(long a, long b) {
        SimpleDateFormat f = new SimpleDateFormat("yyyyMMdd", Locale.US);
        return f.format(new Date(a)).equals(f.format(new Date(b)));
    }

    private static String clock(long ms, boolean day) {
        return new SimpleDateFormat(day ? "MMM d, h:mm a" : "h:mm a", Locale.US).format(new Date(ms));
    }
}
