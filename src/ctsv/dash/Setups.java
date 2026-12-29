package ctsv.dash;

import android.content.SharedPreferences;

import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;

/**
 * What the owner has set up for the fans and the tire sensors, and how the car's options were before the launcher touched them. The
 * shift light is in TrackSet, the wideband in WidebandSet. Only the keeping of it: what is done with it is somebody else's part. Each
 * value is looked at when it is read, so a damaged setting is the same as none. No Android in here but the settings' own interface.
 */
final class Setups {
    private Setups() {
    }

    private static int number(SharedPreferences sp, String name, int none, int from, int to) {
        Object v = sp.getAll().get(name);
        return v instanceof Integer && (Integer) v >= from && (Integer) v <= to ? (Integer) v : none;
    }

    private static String text(SharedPreferences sp, String name) {
        Object v = sp.getAll().get(name);
        return v instanceof String ? (String) v : "";
    }

    // ---------- the fans ----------

    static final class Fans {
        static final int LOW = 1, HIGH = 2, MOST_MINUTES = 30;
        int speed = HIGH, minutes = 10;

        /** What was picked last. */
        static Fans read(SharedPreferences sp) {
            Fans f = new Fans();
            f.speed = number(sp, "fanSpeed", HIGH, LOW, HIGH);
            f.minutes = number(sp, "fanMinutes", 10, 1, MOST_MINUTES);
            return f;
        }

        void save(SharedPreferences sp) {
            sp.edit().putInt("fanSpeed", speed).putInt("fanMinutes", minutes).apply();
        }
    }

    // ---------- how the car was ----------

    static final String BEFORE = "carBefore", TIRES = "tireSensors";

    /**
     * The choice one of the car's options had before the launcher changed it for the first time, for "put it back". The first one
     * stays, whatever is changed later. It is the option's name in the table and its own bits as the car had them (hexadecimal,
     * everything else in the block 0), never a message or a whole block: what goes to the car is made from the table and the block as
     * it is then, and only when these bits are one of the table's choices. One that has come with a file is marked, and whoever puts
     * it back asks first.
     */
    static final class Before {
        final String option;
        final String bits;
        final String day;
        final boolean fromFile;

        private Before(JSONObject o) {
            option = Lines.text(o, "option", 60);
            // one character more than there may be: a longer one is none, and not a short one
            String b = Lines.text(o, "bits", 17);
            bits = b.matches("([0-9A-F]{2}){1,8}") ? b : "";
            day = Lines.text(o, "day", 10);
            fromFile = o.optBoolean("file");
        }
    }

    static List<Before> before(SharedPreferences sp) {
        List<Before> l = new ArrayList<Before>();
        int own = 0;
        for (Object o : Lines.read(text(sp, BEFORE))) {
            if (!(o instanceof JSONObject)) continue;
            Before b = new Before((JSONObject) o);
            // what this radio has seen in the car itself stands before what a file says
            if (!b.option.isEmpty() && !b.bits.isEmpty()) l.add(b.fromFile ? l.size() : own++, b);
        }
        return l;
    }

    /** Before the first change of this option goes out. True when it is on the storage, also when it was already. */
    static boolean keep(SharedPreferences sp, String option, String bits, String day) {
        // one out of a file may be from another car: how this one is now is kept as well
        for (Before b : before(sp)) if (b.option.equals(option) && !b.fromFile) return true;
        JSONObject o = new JSONObject();
        Lines.put(o, "option", option);
        Lines.put(o, "bits", bits);
        Lines.put(o, "day", day);
        return !new Before(o).bits.isEmpty() && append(sp, BEFORE, o);
    }

    /** The numbers of the four tire sensors as the car had them, in GM's order: left front, right front, right rear, left rear. */
    static final class Tires {
        final String day;
        final double miles;
        /** six hexadecimal digits each */
        final String[] id = new String[4];
        final boolean fromFile;

        private Tires(JSONObject o) {
            day = Lines.text(o, "day", 10);
            miles = Lines.number(o, "miles");
            for (int i = 0; i < 4; i++) {
                String s = Lines.text(o, WHEEL[i], 7);
                id[i] = s.matches("[0-9A-F]{6}") ? s : "";
            }
            fromFile = o.optBoolean("file");
        }

        boolean whole() {
            for (String s : id) if (s.isEmpty()) return false;
            return true;
        }
    }

    private static final String[] WHEEL = {"lf", "rf", "rr", "lr"};

    /** The oldest first. */
    static List<Tires> tires(SharedPreferences sp) {
        List<Tires> l = new ArrayList<Tires>();
        for (Object o : Lines.read(text(sp, TIRES))) {
            Tires t = o instanceof JSONObject ? new Tires((JSONObject) o) : null;
            if (t != null && t.whole()) l.add(t);
        }
        return l;
    }

    /** Before new ones are taught, or two wheels change places. False: nothing may be changed, the old ones are not safe. */
    static boolean keep(SharedPreferences sp, String[] id, String day, double miles) {
        JSONObject o = new JSONObject();
        Lines.put(o, "day", day);
        Lines.put(o, "miles", miles);
        for (int i = 0; i < 4; i++) Lines.put(o, WHEEL[i], id[i]);
        if (!new Tires(o).whole()) return false;
        List<Tires> l = tires(sp);
        // the same four again say nothing new
        if (!l.isEmpty() && java.util.Arrays.equals(l.get(l.size() - 1).id, id)) return true;
        return append(sp, TIRES, o);
    }

    private static boolean append(SharedPreferences sp, String name, JSONObject o) {
        String was = text(sp, name);
        List<Object> l = Lines.read(was);
        l.add(o);
        String s = Lines.write(l);
        if (s.length() > AllSettings.LONGEST_LIST) return false;
        if (sp.edit().putString(name, s).commit()) return true;
        // in memory Android has it all the same: the next try would find it there and believe that it is safe
        sp.edit().putString(name, was.isEmpty() ? null : was).apply();
        return false;
    }

    /**
     * What is here stays as it is. What only the file has comes too, with its mark: also another value for the same option, because
     * nobody knows whether the file is from this car. What can't be used is left out.
     */
    static String join(String here, String file) {
        List<Object> l = Lines.read(here);
        int n = 0;
        for (Object o : Lines.read(file)) {
            if (!(o instanceof JSONObject)) continue;
            JSONObject f = (JSONObject) o;
            if (f.has("option") ? new Before(f).bits.isEmpty() : !new Tires(f).whole()) continue;
            boolean there = false;
            for (Object x : l) there |= x instanceof JSONObject && key((JSONObject) x).equals(key(f));
            if (there) continue;
            Lines.put(f, "file", Boolean.TRUE);
            l.add(n++, f);
        }
        return AllSettings.notTooLong(Lines.write(l));
    }

    private static String key(JSONObject o) {
        if (o.has("option")) return o.optString("option") + " " + o.optString("bits");
        StringBuilder b = new StringBuilder(o.optString("day"));
        for (String w : WHEEL) b.append(' ').append(o.optString(w));
        return b.toString();
    }
}
