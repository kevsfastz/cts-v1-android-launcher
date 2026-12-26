package ctsv.notify;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.util.HashSet;

/** What the radio has said about the car, in one message, and the last of them that is kept. A value it does not have is NaN. */
final class Seen {
    static final String DRIVING = "driving", ENGINE = "engine", PARKED = "parked";

    /** the phone's clock when the car was heard last, 0 = never */
    long at;
    /** the car was awake and talking; without it the message says nothing about the car */
    boolean car;
    /** the key is off, the start-up show is over, kilometers */
    boolean off, up, metric, lamps;
    /** nobody has seen yet which way the windows go: the radio's own words for that stand on its page too */
    boolean untried;
    /** what is open, and which parts have said so at all */
    int open, named;
    double fuel = Double.NaN, range = Double.NaN, volts = Double.NaN, oil = Double.NaN;
    /** driving, engine (stands, but it runs), parked, or "" */
    String how = "";
    final HashSet<String> amber = new HashSet<String>();

    static Seen of(JSONObject j) {
        Seen s = new Seen();
        s.at = j.optLong("time");
        s.car = j.optBoolean("car");
        s.off = j.optBoolean("off");
        s.up = j.optBoolean("up");
        s.metric = j.optBoolean("metric");
        s.lamps = j.optBoolean("lamps");
        s.untried = j.optBoolean("untried");
        s.open = j.optInt("open") & Words.ALL;
        s.named = (j.optInt("named") | s.open) & Words.ALL;
        s.fuel = in(j.optDouble("fuel", Double.NaN), 0, 100);
        s.range = in(j.optDouble("range", Double.NaN), 0, 2000);
        s.volts = in(j.optDouble("volts", Double.NaN), 0, 30);
        s.oil = in(j.optDouble("oil", Double.NaN), 0, 100);
        s.how = j.optString("how");
        JSONArray a = j.optJSONArray("amber");
        for (int i = 0; a != null && i < a.length(); i++) s.amber.add(a.optString(i));
        return s;
    }

    private static double in(double v, double least, double most) {
        return v >= least && v <= most ? v : Double.NaN;
    }

    /** What an earlier message of the same drive had and this one does not. */
    void fill(Seen before) {
        if (Double.isNaN(fuel)) fuel = before.fuel;
        if (Double.isNaN(range)) range = before.range;
        if (Double.isNaN(volts)) volts = before.volts;
        if (Double.isNaN(oil)) oil = before.oil;
    }

    String save() {
        try {
            JSONObject j = new JSONObject().put("time", at).put("car", car).put("off", off).put("metric", metric).put("open", open).put("named", named).put("how", how);
            if (!Double.isNaN(fuel)) j.put("fuel", fuel);
            if (!Double.isNaN(range)) j.put("range", range);
            if (!Double.isNaN(volts)) j.put("volts", volts);
            if (!Double.isNaN(oil)) j.put("oil", oil);
            JSONArray a = new JSONArray();
            for (String s : amber) a.put(s);
            return j.put("amber", a).toString();
        } catch (JSONException e) {
            return null;
        }
    }

    // ---------- as it is shown ----------

    static String whole(double v) {
        return Double.isNaN(v) ? "--" : Long.toString(Math.round(v));
    }

    static String tenth(double v) {
        return Double.isNaN(v) ? "--" : String.format(java.util.Locale.US, "%.1f", v);
    }

    /** in the unit the radio is set to */
    String distance() {
        return whole(metric ? range * 1.609344 : range);
    }

    String unit() {
        return metric ? "km" : "mi";
    }
}
