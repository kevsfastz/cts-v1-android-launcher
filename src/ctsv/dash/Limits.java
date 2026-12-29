package ctsv.dash;

import android.content.SharedPreferences;

import org.json.JSONObject;

import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * When a value is yellow and when it is red. Only GM's own numbers for this car are in here, each with the page it is from. Where
 * GM gives none there is no color, until the owner sets a limit; his always count before GM's. OilWatch, which rings the chime,
 * goes by GM's minimum alone. No Android in here but the settings' own interface.
 *
 * OM = owner's manual of the 2006 CTS and CTS-V, SM = GM's service manual for the 2006 CTS-V.
 */
final class Limits {
    private Limits() {
    }

    /** the setting: one line for each value that has limits of the owner's */
    static final String KEY = "limits";

    /** Under the low ones and over the high ones; NaN = there is none. In psi, Fahrenheit, volts, percent, miles, as Car has them. */
    static final class Range {
        final double yellowLow, redLow, yellowHigh, redHigh;
        /** where the numbers are from; "" = the owner's own */
        final String source;

        Range(double redLow, double yellowLow, double yellowHigh, double redHigh, String source) {
            this.redLow = redLow;
            this.yellowLow = yellowLow;
            this.yellowHigh = yellowHigh;
            this.redHigh = redHigh;
            this.source = source;
        }

        /** 0 normal, 1 yellow, 2 red */
        int level(double v) {
            if (Double.isNaN(v)) return 0;
            if (v < redLow || v > redHigh) return 2;
            return v < yellowLow || v > yellowHigh ? 1 : 0;
        }

        static Range read(JSONObject o) {
            if (!o.optBoolean("own")) return null;
            Range r = new Range(Lines.number(o, "rl"), Lines.number(o, "yl"), Lines.number(o, "yh"), Lines.number(o, "rh"), "");
            // whatever wrote that: with the low ones over the high ones every reading would be red
            return least(r.redHigh, r.yellowHigh) <= most(r.redLow, r.yellowLow) ? null : r;
        }

        static void write(JSONObject o, Range r) {
            Lines.put(o, "own", r == null ? null : Boolean.TRUE);
            Lines.put(o, "rl", r == null ? null : r.redLow);
            Lines.put(o, "yl", r == null ? null : r.yellowLow);
            Lines.put(o, "yh", r == null ? null : r.yellowHigh);
            Lines.put(o, "rh", r == null ? null : r.redHigh);
        }
    }

    /** The lower and the higher one of two, of which one or both may not be there. */
    static double least(double a, double b) {
        return Double.isNaN(a) ? b : Double.isNaN(b) ? a : Math.min(a, b);
    }

    static double most(double a, double b) {
        return Double.isNaN(a) ? b : Double.isNaN(b) ? a : Math.max(a, b);
    }

    static final String OIL = "oil", COOLANT = "cool", TRANS = "trans", BATTERY = "batt", FUEL = "fuel", TIRE = "tire", MISFIRE = "misfire";

    /**
     * What the limits of one of the Book's values are called. The four tires have one, and so has the same thing said by two computers
     * and the misfires of the eight cylinders: what the owner sets for it on a gauge counts on every page.
     */
    static String name(String id) {
        if (id.startsWith("86.tire_")) return TIRE;
        if (id.equals("99.coolant")) return COOLANT;
        if (id.equals("40.battery")) return BATTERY;
        return id.equals("10.misfire") || id.matches("10\\.miss_[1-8]") ? MISFIRE : id;
    }

    /** OM page 5-114; the same in the owner's manuals of 2004, 2005 and 2007 */
    static final double TANK_GALLONS = 17.5;

    /** The ends of the yellow and the red arc at the upper end of a gauge: yellow from, to, red from, to. NaN = none of it. */
    static float[] arcs(String value, float end) {
        Range r = of(value, NO);
        float y = r == null || !(r.yellowHigh < end) ? Float.NaN : (float) r.yellowHigh, d = r == null || !(r.redHigh < end) ? Float.NaN : (float) r.redHigh;
        return new float[]{y >= d ? Float.NaN : y, Float.isNaN(d) ? end : d, d, end};
    }

    private static final double NO = Double.NaN;
    private static final Map<String, Range> GM = new HashMap<String, Range>();

    static {
        // "Engine hot - A/C OFF" above 243 F, "Engine overheated - stop engine" above 253 F
        GM.put(COOLANT, new Range(NO, NO, 243, 253, "SM, Coolant Warning Messages"));
        GM.put(TRANS, new Range(NO, NO, 265, 290, "OM page 3-50"));
        // up to 14.9 V are normal while it is cold, so there is no yellow above
        GM.put(BATTERY, new Range(11, 11.5, NO, 16, "SM, data list, Battery Voltage Low and High"));
        // the cluster says it under 2.5 gallons; here it is percent of the tank
        GM.put(FUEL, new Range(NO, 2.5 / TANK_GALLONS * 100, NO, NO, "SM, Low Fuel"));
        GM.put(TIRE, new Range(5, 25, 42, NO, "OM page 3-52"));
        // GM's data list has 0 for all eight
        GM.put(MISFIRE, new Range(NO, NO, 0, NO, "SM, data list"));
    }

    /** Oil pressure hangs on the engine speed: red under GM's minimum for it, yellow outside of the 20 to 80 psi of the owner's manual. */
    private static Range oil(double rpm) {
        return new Range(OilWatch.least((float) rpm), 20, 80, NO, "OM page 3-51, SM, Oil Pressure Low");
    }

    /** GM's limits for this value, or null when there are none. rpm: only oil pressure asks for it. */
    static Range gm(String value, double rpm) {
        return value.equals(OIL) ? oil(Double.isNaN(rpm) ? 0 : rpm) : GM.get(value);
    }

    private static final LinkedHashMap<String, JSONObject> own = new LinkedHashMap<String, JSONObject>();
    private static final java.util.ArrayList<Object> strange = new java.util.ArrayList<Object>();

    static void load(SharedPreferences sp) {
        own.clear();
        strange.clear();
        Object s = sp.getAll().get(KEY);
        for (Object l : Lines.read(s instanceof String ? (String) s : "")) {
            String v = l instanceof JSONObject ? Lines.text((JSONObject) l, "v", 40) : "";
            // a second line for the same value never counted, and would when the first one is taken back
            if (v.isEmpty()) strange.add(l);
            else if (!own.containsKey(v)) own.put(v, (JSONObject) l);
        }
    }

    /** The owner's own limits, or null: then GM's count. */
    static Range own(String value) {
        JSONObject o = own.get(value);
        return o == null ? null : Range.read(o);
    }

    /** Sets them; null = back to normal. All four NaN = no color at all for this one. */
    static void own(SharedPreferences sp, String value, Range r) {
        JSONObject o = own.get(value);
        if (r == null) own.remove(value);
        else {
            if (o == null) own.put(value, o = new JSONObject());
            Lines.put(o, "v", value);
            Range.write(o, r);
        }
        java.util.ArrayList<Object> l = new java.util.ArrayList<Object>(own.values());
        l.addAll(strange);
        sp.edit().putString(KEY, Lines.write(l)).apply();
    }

    /** Back to normal for all of them. */
    static void clear(SharedPreferences sp) {
        own.clear();
        java.util.ArrayList<Object> l = new java.util.ArrayList<Object>(strange);
        sp.edit().putString(KEY, Lines.write(l)).apply();
    }

    /** What counts: the owner's, or GM's, or null. */
    static Range of(String value, double rpm) {
        Range r = own(value);
        return r != null ? at(r, value, rpm) : gm(value, rpm);
    }

    /** He has set only the upper side of the oil pressure: under it GM's minimum goes on with the engine speed. */
    static boolean goes(Range own) {
        return own == null || Double.isNaN(own.redLow) && Double.isNaN(own.yellowLow) && !(Double.isNaN(own.redHigh) && Double.isNaN(own.yellowHigh));
    }

    static Range at(Range own, String value, double rpm) {
        if (!value.equals(OIL) || !goes(own)) return own;
        Range gm = gm(OIL, rpm);
        return new Range(gm.redLow, gm.yellowLow, own.yellowHigh, own.redHigh, own.source);
    }

    /** 0 normal, 1 yellow, 2 red. A value nobody knows, and the oil pressure of an engine that does not run, have no color. */
    static int level(String value, double v, double rpm) {
        return level(null, value, v, rpm);
    }

    /** While the starter turns and for five seconds after it the battery and the oil pressure have no color either, as the chime waits so long. */
    static boolean settles(String value) {
        return (value.equals(OIL) || value.equals(BATTERY)) && GaugePast.settles(android.os.SystemClock.elapsedRealtime());
    }

    /** The line under the two gauges of Performance. warnings: how many of the car's are on; worst: of what stands on the page. */
    static String line(int warnings, int worst, double rpm, boolean known) {
        return worst == 2 ? "CHECK GAUGES" : warnings > 0 ? warnings + (warnings == 1 ? " WARNING ON" : " WARNINGS ON") : worst == 1 ? "WATCH GAUGES" : rpm < 400 ? "ENGINE OFF"
                : known ? "ALL SYSTEMS NORMAL" : "WAITING FOR THE ENGINE";
    }

    /** The same for one gauge that may have limits of its own: they count first. */
    static int level(Range here, String value, double v, double rpm) {
        if (Double.isNaN(v) || settles(value) || (value.equals(OIL) && !(rpm >= 400))) return 0;
        Range r = here != null ? at(here, value, rpm) : of(value, rpm);
        return r == null ? 0 : r.level(v);
    }
}
