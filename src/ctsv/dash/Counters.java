package ctsv.dash;

import android.content.SharedPreferences;
import android.os.SystemClock;

import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * What the car counts, and the few values it says seldom: the trips, the fuel, the odometer. On the road they change all the time, and
 * for every change Android writes the whole file it is in. So they have a small one of their own, written every ten seconds at
 * most, when the car goes to sleep and when the key goes off: a radio that loses its power on the road loses a quarter of a mile at 60 mph
 * and no more, together with the five seconds CarLink collects.
 *
 * The settings still have them under their old names, as of the last time the key went off: there an older version finds them after "Go
 * back", and the copy on the radio's storage is made from there. Whoever has written there since, that older version or a copy that came
 * back, counts: that is what WAS is for. Main thread only. No Android in here but the clock and the settings' own interface.
 */
final class Counters {
    private Counters() {
    }

    static final String TRIP_A = "tripA", TRIP_B = "tripB", FUEL = "fuelUsed", FED = "tripFed", FUEL_LEFT = "c2_fuelPct", MPG = "c2_mpgAvg", MPH = "c2_avgMph";
    private static final String[] NAMES = {TRIP_A, TRIP_B, FUEL, FED, FUEL_LEFT, MPG, MPH, Miles.KEY};
    /** in front of a name, in the small file: what the settings have of it */
    private static final String WAS = "was ";
    static final long EVERY_MS = 10000L;

    private static SharedPreferences settings, own;
    private static final HashMap<String, Object> now = new HashMap<String, Object>(), was = new HashMap<String, Object>();
    private static boolean news;
    private static long wroteAt;

    /** Once, before anybody asks for one of them. What is only in the settings comes over: from a version that had no small file yet. */
    static void load(SharedPreferences settings, SharedPreferences own) {
        Counters.settings = settings;
        Counters.own = own;
        now.clear();
        was.clear();
        news = false;
        Map<String, ?> all = settings.getAll(), mine = own.getAll();
        for (String n : NAMES) {
            Object there = good(n, all.get(n)), here = good(n, mine.get(n)), last = good(n, mine.get(WAS + n));
            Object v = here == null || there != null && !there.equals(last) ? there : here;
            if (v != null) now.put(n, v);
            if (there != null) was.put(n, there);
            news |= v != null && !v.equals(here) || there != null && !there.equals(last);
        }
        write(false);
    }

    /** One of another kind is none. */
    private static Object good(String name, Object v) {
        return v != null && AllSettings.kind(v) == AllSettings.find(name).kind ? v : null;
    }

    /** NaN = not known. */
    static float number(String name) {
        Object v = now.get(name);
        return v instanceof Float ? (Float) v : Float.NaN;
    }

    static boolean yes(String name) {
        return Boolean.TRUE.equals(now.get(name));
    }

    /** It is written down with the next look(). */
    static void put(String name, Object v) {
        news |= !v.equals(now.put(name, v));
    }

    /** After every change: at most every ten seconds it goes to the storage. */
    static void look() {
        if (SystemClock.elapsedRealtime() - wroteAt >= EVERY_MS) write(false);
    }

    /** The car goes to sleep, or the driver has set one to zero: at once. */
    static void settle() {
        write(false);
    }

    /**
     * The settings were damaged and come out of their second copy, which may be older than what the car has counted since. They get what the
     * small file knows of them: so it does not look as if somebody else had written there, and the small file counts.
     */
    static Map<String, Object> asLast(Map<String, Object> settings, Map<String, ?> own) {
        for (String n : NAMES) {
            Object last = good(n, own.get(WAS + n));
            // without a count of its own the small file has nothing to put in its place
            if (last != null && good(n, own.get(n)) != null) settings.put(n, last);
        }
        return settings;
    }

    private static void write(boolean surely) {
        if (!news || own == null) return;
        news = false;
        wroteAt = SystemClock.elapsedRealtime();
        LinkedHashMap<String, Object> to = new LinkedHashMap<String, Object>();
        for (String n : NAMES) {
            to.put(n, now.get(n));
            to.put(WAS + n, was.get(n));
        }
        SharedPreferences.Editor e = AllSettings.into(own.edit(), to);
        // when the storage takes nothing it stays news: the settings have them, and the next look() tries again
        if (surely) news = !e.commit();
        else e.apply();
    }

    /**
     * The settings get them as well: the key goes off, a copy is made, or an older version comes. First there and then here: the other way
     * round a radio that loses its power in between would believe that the old ones there were written by somebody else. surely: it waits
     * until they are on the storage, and says whether they are.
     */
    static boolean toSettings(boolean surely) {
        if (settings == null) return true;
        LinkedHashMap<String, Object> to = new LinkedHashMap<String, Object>();
        for (String n : NAMES) if (now.containsKey(n) && !now.get(n).equals(was.get(n))) to.put(n, now.get(n));
        // surely also with nothing new: it brings to the storage what could not be written before
        if (!to.isEmpty() || surely) {
            SharedPreferences.Editor e = AllSettings.into(settings.edit(), to);
            if (!surely) e.apply();
            else if (!e.commit()) return false;
            was.putAll(to);
            news |= !to.isEmpty();
        }
        write(surely);
        return true;
    }
}
