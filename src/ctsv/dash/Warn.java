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

    private static final String[][] TABLE = {
            {"OIL PRESSURE LOW - STOP ENGINE", "ENGINE OVERHEATED - STOP ENGINE"},
            {"BATTERY NOT CHARGING", "CHECK COOLANT LEVEL", "COOLANT HOT - IDLE ENGINE", "ENGINE HOT - A/C OFF", "ENGINE POWER REDUCED",
                    "TRANS HOT - IDLE ENGINE", "THEFT ATTEMPTED"},
            {"CHANGE ENGINE OIL", "CHECK OIL LEVEL", "VEHICLE OVERSPEED", "SERVICE VEHICLE SOON", "FUEL LEVEL LOW", "BATTERY VOLTAGE LOW",
                    "BATTERY VOLTAGE HIGH", "CHANGE TRANS FLUID", "SERVICE STABILITY SYS", "SERVICE AC SYSTEM", "SERVICE ELECTRICAL SYS",
                    "SERVICE FUEL SYSTEM", "SERVICE IDLE CONTROL", "TOP SPEED FUEL CUT OFF", "STARTING DISABLED - REMOVE KEY",
                    "STARTING DISABLED - THROTTLE", "SERVICE THEFT SYSTEM", "SERVICE STEERING SYS", "CHECK GAS CAP", "SERVICE TRANSMISSION"},
            {"TRACTION ENGAGED", "STABILITY SYS ENGAGED"},
            {"CHECK WASHER FLUID", "BATTERY SAVER ACTIVE", "TURN SIGNAL ON"},
            {},
    };

    static final String HEADLAMPS = "HEADLAMPS SUGGESTED", ICE = "ICE POSSIBLE", AIR_BAG = "SERVICE AIR BAG", MODULE_WARNING = " MODULE WARNING ";

    static int kind(String text) {
        for (int k = 0; k < TABLE.length; k++) for (String t : TABLE[k]) if (t.equals(text)) return k;
        if (text.equals(HEADLAMPS) || text.equals(ICE) || text.equals(AIR_BAG) || text.contains(MODULE_WARNING)) return AMBER;
        return -1;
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
    }

    static final ArrayList<Entry> active = new ArrayList<Entry>(), cleared = new ArrayList<Entry>();

    interface Listener {
        void came(Entry e);

        void changed();
    }

    static Listener listener;

    static void set(String text, boolean on, String detail) {
        int k = kind(text);
        if (k < 0) return;
        Entry cur = null;
        for (Entry e : active) if (e.text.equals(text)) cur = e;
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

            if (k != LIGHT && k != HIDDEN) active.add(0, e);
            if (listener != null) {
                if (k != HIDDEN) listener.came(e);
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
        while (!active.isEmpty()) set(active.get(0).text, false, "");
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
