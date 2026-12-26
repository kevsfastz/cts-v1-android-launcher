package ctsv.dash;

import android.content.SharedPreferences;

import org.json.JSONException;
import org.json.JSONObject;

/**
 * The owner's wideband gauge, as it is kept: which one, on which input of the engine computer, and for "My own" the two points. One
 * line of JSON; what a newer version has written into it stays in there. Offered are all gauges of Wideband, each with the scale out
 * of its maker's manual, and for every other one the owner's own two points. No Android in here but the settings' own interface.
 */
final class WidebandSet {
    private WidebandSet() {
    }

    static final String KEY = "wideband";
    /** what is in the list: none, the makers' gauges, and his own two points */
    static final String[] ID = new String[Wideband.ALL.length + 2], NAME = new String[ID.length];

    static {
        ID[0] = "";
        NAME[0] = "None";
        for (int i = 0; i < Wideband.ALL.length; i++) {
            ID[i + 1] = Wideband.ALL[i].id;
            NAME[i + 1] = Wideband.ALL[i].name;
        }
        ID[ID.length - 1] = Wideband.OWN;
        NAME[ID.length - 1] = "My own";
    }

    /** "0.00 V is 7.35, 5.00 V is 22.39": the scale as the maker has it in his manual. */
    static String scale(Wideband.Gauge g) {
        // the lowest and highest voltage that counts lies a hair beside the end of some scales
        double a = g.lo < 0.3 ? 0 : g.lo, b = g.hi > 4.9 ? 5 : Math.floor(g.hi * 10) / 10;
        return point(g, a) + ", " + point(g, b);
    }

    private static String point(Wideband.Gauge g, double v) {
        String s = String.format(java.util.Locale.US, "%.2f", g.k * v + g.c);
        return String.format(java.util.Locale.US, "%.2f V is %s", v, s.endsWith("0") ? s.substring(0, s.length() - 1) : s);
    }
    /** the two points "My own" begins with: volts, air/fuel, volts, air/fuel */
    static final double[] POINTS = {0.0, 10.0, 5.0, 20.0};

    static JSONObject read(SharedPreferences sp) {
        try {
            return new JSONObject(sp.getString(KEY, "{}"));
        } catch (JSONException e) {
            return new JSONObject();
        }
    }

    static void write(SharedPreferences sp, JSONObject o) {
        sp.edit().putString(KEY, o.toString()).apply();
    }

    static String id(JSONObject o) {
        return Lines.text(o, "gauge", 30);
    }

    static boolean ac(JSONObject o) {
        return Lines.text(o, "input", 10).equals("ac");
    }

    static double[] points(JSONObject o) {
        double[] p = POINTS.clone();
        for (int i = 0; i < 4; i++) {
            double x = Lines.number(o, "p" + (i + 1));
            if (!Double.isNaN(x)) p[i] = x;
        }
        return p;
    }

    static Wideband.Gauge gauge(JSONObject o) {
        String id = id(o);
        if (!id.equals(Wideband.OWN)) return Wideband.find(id);
        double[] p = points(o);
        return Wideband.own(p[0], p[1], p[2], p[3]);
    }

    /** What the Book has to know: the gauge or null, and whether it is on the A/C pressure input. */
    static Object[] gauge(SharedPreferences sp) {
        JSONObject o = read(sp);
        return new Object[]{gauge(o), ac(o)};
    }

    // ---------- what the page says ----------

    static final int NONE = 0, WAITING = 1, READING = 2, WARMING = 3, SILENT = 4;
    private static final long SILENT_MS = 3000, HEATS_MS = 60000;
    private static final double OVER = 0.05, DEAD = 0.02;

    /** So far over the scale it still counts: the engine computer's steps are 0.02 volts. Where the maker says that more is an error, only half a step. */
    private static double over(Wideband.Gauge g) {
        return g.hi + (g.over.equals(Wideband.ERROR) ? 0.01 : OVER);
    }

    /** There is next to nothing on the wire. That is never a reading, also when the scale begins at 0 volts. */
    static boolean dead(double volts) {
        return volts < DEAD;
    }

    /** The air/fuel ratio at this voltage, not a number when it is under or over the scale. */
    static double afr(Wideband.Gauge g, double volts) {
        return g == null || dead(volts) || !(volts <= over(g)) ? Double.NaN : g.afr(Math.min(volts, g.hi));
    }

    /**
     * What the voltage means. Under the lowest one of the gauge's scale the sensor is still heating, unless there is next to nothing on
     * the wire; that, or more than the scale has, counts only after three seconds.
     */
    static final class State {
        private long badSince = -1;
        int now = WAITING;

        int look(Wideband.Gauge g, double volts, boolean heard, long t) {
            if (g == null) return now = NONE;
            if (!heard || Double.isNaN(volts)) {
                badSince = -1;
                return now = WAITING;
            }
            // a scale that begins at 0 volts can say so little; and the last step of the engine computer's numbers may lie a hair over the top
            boolean dead = volts < (g.lo > 0 ? 0.1 : DEAD) || volts > over(g);
            if (!dead) {
                badSince = -1;
                return now = volts < g.lo ? WARMING : READING;
            }
            if (badSince < 0) badSince = t;
            // some makers give nothing at all while the sensor heats
            boolean heats = g.lo > 0 && g.lo < 0.1 && volts < g.lo;
            if (t - badSince >= (heats ? HEATS_MS : SILENT_MS)) now = SILENT;
            else if (heats) now = WARMING;
            else if (now == WAITING) now = WARMING;
            return now;
        }
    }
}
