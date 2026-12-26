package ctsv.dash;

import android.content.SharedPreferences;

import org.json.JSONObject;

import java.util.List;
import java.util.Locale;

/**
 * What the car had before a job changed it, on the radio's storage: only when it is safe there the job goes on. The four tire sensor
 * numbers go into the owner's settings (Setups), so they also come back with a saved copy. Everything else is only good for this one
 * car and stays on this radio. No Android in here but the settings' own interface.
 */
final class Kept implements Job.Shelf {
    static final String KEY = "_carShelf";
    private final SharedPreferences sp;
    /** the four out of a saved file that he has said are from this car */
    private static String sure = "";

    Kept(SharedPreferences sp) {
        this.sp = sp;
        // after a restart he is asked again
        sure = "";
    }

    /** The four sensor numbers of before that only came with a saved file: they may be another car's, so he is asked first. null = none. */
    static String[] fromFile(SharedPreferences sp) {
        Setups.Tires t = last(sp);
        return t == null || !asks(t) ? null : four(t);
    }

    private static boolean asks(Setups.Tires t) {
        return t.fromFile && !TireIds.joined(four(t)).equals(sure);
    }

    private static Setups.Tires last(SharedPreferences sp) {
        List<Setups.Tires> l = Setups.tires(sp);
        return l.isEmpty() ? null : l.get(l.size() - 1);
    }

    /** places as in TireIds.WHEEL */
    private static String[] four(Setups.Tires t) {
        return new String[]{t.id[0], t.id[1], t.id[3], t.id[2]};
    }

    /** He has said yes to these. Until then the car never gets them. */
    static void trust(String[] id) {
        sure = TireIds.joined(id);
    }

    static final String FILE = "These numbers come from a saved file. Are they from this car?";

    static String day() {
        return new java.text.SimpleDateFormat("yyyy-MM-dd", Locale.US).format(new java.util.Date());
    }

    @Override
    public String get(String name) {
        if (name.equals(TireIds.OLD)) {
            // read once: whose numbers these are and what they are belongs together
            Setups.Tires t = last(sp);
            return t == null || asks(t) ? null : TireIds.joined(four(t));
        }
        for (Object o : Lines.read(all())) if (o instanceof JSONObject && name.equals(((JSONObject) o).optString("n"))) return ((JSONObject) o).optString("v");
        return null;
    }

    private String all() {
        Object s = sp.getAll().get(KEY);
        return s instanceof String ? (String) s : "";
    }

    @Override
    public void put(String name, String value, Runnable kept) {
        if (name.equals(TireIds.OLD)) {
            String[] id = value.split(" ");
            // there they stand as GM counts them: left front, right front, right rear, left rear
            if (id.length != 4 || !Setups.keep(sp, new String[]{id[0], id[1], id[3], id[2]}, day(), Miles.last())) return;
            kept.run();
            return;
        }
        List<Object> l = Lines.read(all());
        for (int i = l.size() - 1; i >= 0; i--) if (l.get(i) instanceof JSONObject && name.equals(((JSONObject) l.get(i)).optString("n"))) l.remove(i);
        JSONObject o = new JSONObject();
        Lines.put(o, "n", name);
        Lines.put(o, "v", value);
        l.add(o);
        if (sp.edit().putString(KEY, Lines.write(l)).commit()) kept.run();
    }

    /** The four numbers of before the last change, places as in TireIds.WHEEL; null = nothing was changed yet. */
    static String[] tires(SharedPreferences sp) {
        Setups.Tires t = last(sp);
        return t == null ? null : four(t);
    }
}
