package ctsv.dash;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.Locale;

/**
 * The warnings that are on, and how loud each one is: STOP takes the whole screen, RED and AMBER drop down, LIGHT shows for
 * a moment, LIST only goes to the list.
 */
final class Warn {
    private Warn() {
    }

    static final int STOP = 0, RED = 1, AMBER = 2, LIGHT = 3, LIST = 4, HIDDEN = 5;

    /** the three the launcher asks for itself, see Fluids */
    static final String COOLANT = "COOLANT LOW", BRAKE_FLUID = "BRAKE FLUID LOW", WASHER = "WASHER FLUID LOW";

    private static final String[][] TABLE = {
            {"OIL PRESSURE LOW - STOP ENGINE", "ENGINE OVERHEATED - STOP ENGINE"},
            {"BATTERY NOT CHARGING", "CHECK COOLANT LEVEL", BRAKE_FLUID, "COOLANT HOT - IDLE ENGINE", "ENGINE HOT - A/C OFF", "ENGINE POWER REDUCED",
                    "TRANS HOT - IDLE ENGINE", "THEFT ATTEMPTED"},
            {COOLANT, "CHANGE ENGINE OIL", "CHECK OIL LEVEL", "VEHICLE OVERSPEED", "SERVICE VEHICLE SOON", "FUEL LEVEL LOW", "BATTERY VOLTAGE LOW",
                    "BATTERY VOLTAGE HIGH", "CHANGE TRANS FLUID", "SERVICE STABILITY SYS", "SERVICE AC SYSTEM", "SERVICE ELECTRICAL SYS",
                    "SERVICE FUEL SYSTEM", "SERVICE IDLE CONTROL", "TOP SPEED FUEL CUT OFF", "STARTING DISABLED - REMOVE KEY",
                    "STARTING DISABLED - THROTTLE", "SERVICE THEFT SYSTEM", "SERVICE STEERING SYS", "CHECK GAS CAP", "SERVICE TRANSMISSION"},
            {"TRACTION ENGAGED", "STABILITY SYS ENGAGED", WASHER},
            {"CHECK WASHER FLUID", "BATTERY SAVER ACTIVE", "TURN SIGNAL ON"},
            {},
    };

    static final String HEADLAMPS = "HEADLAMPS SUGGESTED", ICE = "ICE POSSIBLE", AIR_BAG = "SERVICE AIR BAG", BATTERY_LOW = "BATTERY LOW", ABS = "SERVICE ABS", STABILITY = "SERVICE STABILITY SYS", MODULE_WARNING = " MODULE WARNING ";

    static int kind(String text) {
        for (int k = 0; k < TABLE.length; k++) for (String t : TABLE[k]) if (t.equals(text)) return k;
        if (text.equals(HEADLAMPS) || text.equals(ICE) || text.equals(AIR_BAG) || text.equals(BATTERY_LOW) || text.equals(ABS) || text.contains(MODULE_WARNING)) return AMBER;
        return -1;
    }

    /** The brake computer has a fault: its codes say which part. */
    static boolean brakes(String text) {
        return text.equals(ABS) || text.equals(STABILITY);
    }

    static boolean on(String text) {
        for (Entry e : active) if (e.text.equals(text)) return true;
        return false;
    }

    static final class Entry {
        String text, detail = "";
        int kind;

        long since, until;

        boolean shown;
        /** a warning of the weather service: its key there, and all it says; null = one of the car's */
        String key;
        WeatherAlerts.Alert alert;
    }

    /** A warning of the weather service stands in the list like the car's own, once, and with its newest words. */
    static Entry weather(String key, String title, boolean serious, String until, WeatherAlerts.Alert a) {
        Entry e = null;
        for (Entry x : active) if (key.equals(x.key)) e = x;
        boolean news = e == null;
        if (news) {
            e = new Entry();
            e.key = key;
            e.since = System.currentTimeMillis();
            // it has its own way onto the glass
            e.shown = true;
            active.add(0, e);
        }
        int kind = serious ? RED : AMBER;
        news |= kind != e.kind || !until.equals(e.detail);
        e.text = title;
        e.kind = kind;
        e.detail = until;
        e.alert = a;
        if (news && listener != null) listener.changed();
        return e;
    }

    /** Only these are there still; the others go to the ones that are over. */
    static void weatherLeft(java.util.Collection<String> keys) {
        boolean any = false;
        for (int i = active.size() - 1; i >= 0; i--) {
            Entry e = active.get(i);
            if (e.key == null || keys.contains(e.key)) continue;
            active.remove(i);
            e.until = System.currentTimeMillis();
            cleared.add(0, e);
            any = true;
        }
        while (cleared.size() > 30) cleared.remove(cleared.size() - 1);
        if (any && listener != null) listener.changed();
    }

    static final ArrayList<Entry> active = new ArrayList<Entry>(), cleared = new ArrayList<Entry>();

    interface Listener {
        void came(Entry e);

        void changed();
    }

    static Listener listener;

    static void set(String text, boolean on, String detail) {
        set(text, on, detail, true);
    }

    /** It is on, and the driver has been told before: it only stands in the list. */
    static void list(String text, String detail) {
        set(text, true, detail, false);
    }

    private static void set(String text, boolean on, String detail, boolean aloud) {
        int k = kind(text);
        if (k < 0) return;
        Entry cur = null;
        for (Entry e : active) if (e.key == null && e.text.equals(text)) cur = e;
        if (on) {
            if (cur != null) {
                if (detail != null && detail.length() > 0 && !detail.equals(cur.detail)) {
                    cur.detail = detail;
                    if (listener != null) listener.changed();
                }
                return;
            }
            Entry e = new Entry();
            e.text = text;
            e.kind = k;
            e.detail = detail == null ? "" : detail;
            e.since = System.currentTimeMillis();
            e.shown = !aloud;

            // the lights come and go by themselves; washer fluid stays low until somebody fills it up
            if (k != LIGHT && k != HIDDEN || text.equals(WASHER)) active.add(0, e);
            if (listener != null) {
                if (k != HIDDEN && aloud) listener.came(e);
                listener.changed();
            }
        } else if (cur != null) {
            active.remove(cur);
            cur.until = System.currentTimeMillis();
            cleared.add(0, cur);
            while (cleared.size() > 30) cleared.remove(cleared.size() - 1);
            if (listener != null) listener.changed();
        }
    }

    static void drop(String text) {
        Entry cur = null;
        for (Entry e : active) if (e.text.equals(text)) cur = e;
        if (cur == null) return;
        active.remove(cur);
        if (listener != null) listener.changed();
    }

    static void clearAll() {
        for (Entry e : new ArrayList<Entry>(active)) if (e.key == null) set(e.text, false, "");
    }

    static int worst() {
        int w = -1;
        for (Entry e : active) if (w < 0 || e.kind < w) w = e.kind;
        return w;
    }

    static String clock(long ms) {
        return new SimpleDateFormat("h:mm a", Locale.US).format(new Date(ms)).toLowerCase(Locale.US);
    }
}
