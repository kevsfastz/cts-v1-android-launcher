package ctsv.dash;

import java.util.Locale;

/**
 * The four tires: what their sensors say, in a word and a color for each wheel, and which wheel went where. Places everywhere as in
 * TireIds.WHEEL: left front, right front, left rear, right rear. No Android in here.
 */
final class Tires {
    private Tires() {
    }

    static final String[] ID = {"lf", "rf", "lr", "rr"}, NAME = {"Left front", "Right front", "Left rear", "Right rear"};
    /** nobody hears its sensor, fine, yellow, red */
    static final int QUIET = 0, FINE = 1, AMBER = 2, RED = 3;

    static final class Wheel {
        int state = QUIET;
        /** "32", or "--"; and what stands under it, "" = nothing */
        String text = Book.NONE, note = "";
        /** the car has said something about it */
        boolean known, battery;
    }

    static java.util.List<Book.Value> values(Book b) {
        java.util.List<Book.Value> l = new java.util.ArrayList<Book.Value>();
        for (String w : ID) for (String v : new String[]{"tire_", "sensor_", "mode_"}) if (b.value("86." + v + w) != null) l.add(b.value("86." + v + w));
        return l;
    }

    static Wheel wheel(Book b, Reads r, int i) {
        Wheel w = new Wheel();
        Book.Value psi = b.value("86.tire_" + ID[i]), sensor = b.value("86.sensor_" + ID[i]), mode = b.value("86.mode_" + ID[i]);
        if (psi == null) return w;
        double v = r.number(psi), fault = sensor == null ? Double.NaN : r.number(sensor);
        w.known = !Double.isNaN(fault) || !Double.isNaN(v);
        if (Double.isNaN(v)) {
            w.note = w.known ? "No signal yet" : "";
            return w;
        }
        w.text = psi.show(v, Units.metric);
        w.battery = mode != null && r.text(mode).toLowerCase(Locale.US).contains("batter");
        int level = Limits.level(Limits.TIRE, v, Double.NaN);
        w.state = level == 2 ? RED : level == 1 ? AMBER : FINE;
        Limits.Range l = Limits.of(Limits.TIRE, Double.NaN);
        if (level > 0 && l != null) {
            if (v < l.redLow && l.source.length() > 0) w.note = "Flat";
            else if (v < l.redLow) w.note = "Under " + psi.show(l.redLow, Units.metric);
            else if (v > l.redHigh) w.note = "Over " + psi.show(l.redHigh, Units.metric);
            else w.note = v < l.yellowLow ? "Under " + psi.show(l.yellowLow, Units.metric) : "Over " + psi.show(l.yellowHigh, Units.metric);
        } else if (w.battery) w.note = "Sensor battery low";
        return w;
    }

    /** All four in one sentence: the worst first, then how many more. */
    static String line(Wheel[] w) {
        int known = 0, quiet = 0, n = 0;
        for (Wheel x : w) {
            if (x.known) known++;
            if (x.known && x.state == QUIET) quiet++;
        }
        if (known == 0) return "";
        if (quiet == 4) return "No sensor has answered. Drive a few minutes and look again.";
        String first = "";
        for (int what = 0; what < 5; what++) for (int i = 0; i < 4; i++) {
            String s = says(w[i], what, NAME[i].toLowerCase(Locale.US));
            if (s == null) continue;
            if (n++ == 0) first = s;
        }
        if (known < 4 && n == 0) return "";
        return n == 0 ? "All four are fine." : first + (n > 1 ? ", and " + (n - 1) + " more." : ".");
    }

    /** the worst first: flat, low, high, silent, its battery */
    private static String says(Wheel w, int what, String where) {
        if (!w.known) return null;
        if (what == 0) return w.state == RED ? w.note.equals("Flat") ? "The " + where + " is flat" : "The " + where + (w.note.startsWith("Over") ? " is very high" : " is very low") : null;
        if (what == 1) return w.state == AMBER && w.note.startsWith("Under") ? "The " + where + " is low" : null;
        if (what == 2) return w.state == AMBER && w.note.startsWith("Over") ? "The " + where + " is too high" : null;
        if (what == 3) return w.state == QUIET ? "No signal from the " + where + " sensor" : null;
        return w.state == FINE && w.battery ? "The battery of the " + where + " sensor is low" : null;
    }

    // ---------- the four sensor numbers ----------

    /** The numbers the car has now, for a page: asked again as long as one is missing, perhaps the key is on by then. */
    static final class Ids {
        static final String[] PRETEND = {"4A1F2C", "5D08A1", "7C220E", "19B463"};
        private static final long AGAIN_MS = 5000L;
        /** places as in TireIds.WHEEL; null = not known */
        String[] id;
        String why = "";
        private long askedAt;
        private int turn, world;

        /** Once more: the ones of a moment ago stay until the new ones are there. */
        void ask() {
            why = "";
            if (world != World.now()) id = null;
            world = World.now();
            if (Car.demoNow()) {
                id = PRETEND.clone();
                return;
            }
            askedAt = android.os.SystemClock.elapsedRealtime();
            // an answer to a question from before does not count any more
            final int mine = ++turn;
            final String[][] half = new String[2][];
            Asks.Heard to = new Asks.Heard() {
                @Override
                public void answer(String ask, int[] d, long at) {
                    if (mine != turn) return;
                    String[] two = TireIds.said(d);
                    if (two == null) {
                        why = "The car sent something I can't read. Try again.";
                        return;
                    }
                    half[ask.equals(TireIds.FRONT) ? 0 : 1] = two;
                    if (half[0] == null || half[1] == null) return;
                    id = new String[]{half[0][0], half[0][1], half[1][0], half[1][1]};
                    why = "";
                }

                @Override
                public void no(String ask, String no) {
                    if (mine == turn) why = no;
                }
            };
            Asks.once(TireIds.FRONT, to);
            Asks.once(TireIds.REAR, to);
        }

        /** Something was written: what stood there is not what the car has any more. */
        void anew() {
            id = null;
            ask();
        }

        /** As often as wanted while the page is there. */
        void look() {
            // another car, or the real one after the demo: what stands there is not its own
            if (world != World.now()) ask();
            else if (id == null && android.os.SystemClock.elapsedRealtime() - askedAt >= AGAIN_MS) ask();
        }
    }

    // ---------- which wheel went where ----------

    /** Name, line, and where the wheel that is on each place now came from. */
    static final String[] WAY = {"Front to back", "Crossed", "Rears forward"},
            WAY_LINE = {"Each side swapped front and rear", "Every wheel went to the far corner", "Rear tires straight to the front, front tires crossed to the back"};
    static final int[][] FROM = {{2, 3, 0, 1}, {3, 2, 1, 0}, {2, 3, 1, 0}};

    /** The other way around: to[0] = 2, the wheel that was left front is on the left rear now. */
    static int[] turned(int[] from) {
        int[] to = new int[4];
        for (int i = 0; i < 4; i++) to[from[i]] = i;
        return to;
    }

    /** The order in which the car learns new sensors: left front, right front, right rear, left rear. */
    static final int[] LEARNED = {0, 1, 3, 2};

    /** "4A1F2C" as people read it. */
    static String spaced(String id) {
        return id == null || id.length() != 6 ? Book.NONE : id.substring(0, 2) + " " + id.substring(2, 4) + " " + id.substring(4);
    }
}
