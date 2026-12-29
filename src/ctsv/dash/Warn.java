package ctsv.dash;

import android.os.SystemClock;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.Locale;

/**
 * What the car and the launcher have to say, sorted by one question: does the driver have to do something about the car, or he is stranded,
 * breaks something or is less safe? Only that is a warning. STOP takes the whole screen, RED and AMBER drop down, and all three stand on the
 * bell and under "On now". LIGHT is a line for a moment and stands nowhere. MINOR is a plain line once with each key, and then only in a closed
 * group on the page. What stands in NOTHING is not said at all. The owner about "headlamps suggested", 12/28/2026: it can pop up, but there is
 * no record of it among the warnings.
 */
final class Warn {
    private Warn() {
    }

    static final int STOP = 0, RED = 1, AMBER = 2, LIGHT = 3, MINOR = 4;

    /** the three the launcher asks for itself, see Fluids */
    static final String COOLANT = "COOLANT LOW", BRAKE_FLUID = "BRAKE FLUID LOW", WASHER = "WASHER FLUID LOW";
    static final String HEADLAMPS = "HEADLAMPS SUGGESTED", ICE = "ICE POSSIBLE", AIR_BAG = "SERVICE AIR BAG", BATTERY_LOW = "BATTERY LOW", ABS = "SERVICE ABS", STABILITY = "SERVICE STABILITY SYS", MODULE_WARNING = " MODULE WARNING ";
    /** nobody has heard whether that lamp went out after the key, and its computer did not answer: he has to look himself */
    static final String AIR_BAG_LIGHT = "CHECK AIR BAG LIGHT ON DASH";
    /** the factory amplifier stays off, see Amp */
    static final String AMP = "NO SOUND - AMPLIFIER STUCK";

    static final String[][] TABLE = {
            {"OIL PRESSURE LOW - STOP ENGINE", "ENGINE OVERHEATED - STOP ENGINE"},
            {"BATTERY NOT CHARGING", "CHECK COOLANT LEVEL", BRAKE_FLUID, "CHECK BRAKE FLUID", "COOLANT HOT - IDLE ENGINE", "ENGINE HOT - A/C OFF", "ENGINE POWER REDUCED",
                    "TRANS HOT - IDLE ENGINE", "THEFT ATTEMPTED"},
            {COOLANT, "CHECK OIL LEVEL", "SERVICE VEHICLE SOON", "FUEL LEVEL LOW", "BATTERY VOLTAGE LOW", "BATTERY VOLTAGE HIGH", BATTERY_LOW, AIR_BAG, ABS, STABILITY,
                    "SERVICE ELECTRICAL SYS", "SERVICE FUEL SYSTEM", "SERVICE IDLE CONTROL", "STARTING DISABLED - REMOVE KEY", "STARTING DISABLED - THROTTLE",
                    "SERVICE THEFT SYSTEM", "SERVICE STEERING SYS", "SERVICE TRANSMISSION", AMP},
            {"TRACTION ENGAGED", "STABILITY SYS ENGAGED", "TURN SIGNAL ON", HEADLAMPS, AIR_BAG_LIGHT},
            {"CHANGE ENGINE OIL", "CHANGE TRANS FLUID", WASHER, "CHECK WASHER FLUID", "CHECK GAS CAP", "SERVICE AC SYSTEM", ICE, "BATTERY SAVER ACTIVE",
                    "VEHICLE OVERSPEED", "TOP SPEED FUEL CUT OFF"},
    };

    /** What is right again, and the traction mode, which has the tag over the pages. */
    static final String[] NOTHING = {"STABILITY SYS READY", "TRACTION CONTROL OFF", "COMPETITIVE DRIVING MODE", "STABILITY SYS OFF"};

    /** -1 = nothing at all. A text nobody has sorted is a warning, like the number of a computer that has no text: better one too many. */
    static int kind(String text) {
        for (int k = 0; k < TABLE.length; k++) for (String t : TABLE[k]) if (t.equals(text)) return k;
        for (String t : NOTHING) if (t.equals(text)) return -1;
        return AMBER;
    }

    static boolean warning(int kind) {
        return kind >= STOP && kind <= AMBER;
    }

    /** the plain lines that were said since the key was turned */
    private static final java.util.HashSet<String> told = new java.util.HashSet<String>();

    static void newKey() {
        told.clear();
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

        /** SystemClock.elapsedRealtime() */
        long since, until;

        boolean shown;
        /** a warning of the weather service: its key there, and all it says; null = one of the car's */
        String key;
        WeatherAlerts.Alert alert;
    }

    /** A warning of the weather service stands on the page too, in a part of its own, once, and with its newest words. */
    static Entry weather(String key, String title, boolean serious, String until, WeatherAlerts.Alert a) {
        Entry e = null;
        for (Entry x : active) if (key.equals(x.key)) e = x;
        boolean news = e == null;
        if (news) {
            e = new Entry();
            e.key = key;
            e.since = SystemClock.elapsedRealtime();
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

    /** Only these are there still. */
    static void weatherLeft(java.util.Collection<String> keys) {
        boolean any = false;
        for (int i = active.size() - 1; i >= 0; i--) {
            Entry e = active.get(i);
            if (e.key == null || keys.contains(e.key)) continue;
            // it is not among the car's that are over either
            active.remove(i);
            any = true;
        }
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

    /** The car suggests the headlamps right now: the large card with the car stands as long. It is in no list. */
    static boolean lamps;

    private static void set(String text, boolean on, String detail, boolean aloud) {
        int k = kind(text);
        if (k < 0) return;
        if (text.equals(HEADLAMPS)) {
            if (lamps == on) return;
            lamps = on;
            if (!on && listener != null) listener.changed();
        }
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
            e.since = SystemClock.elapsedRealtime();
            if (k == MINOR && !told.add(text)) aloud = false;
            e.shown = !aloud;
            // the lights come and go by themselves
            if (k != LIGHT) active.add(0, e);
            if (listener != null) {
                if (aloud) listener.came(e);
                listener.changed();
            }
        } else if (cur != null) {
            active.remove(cur);
            if (warning(cur.kind)) {
                cur.until = SystemClock.elapsedRealtime();
                cleared.add(0, cur);
                while (cleared.size() > 30) cleared.remove(cleared.size() - 1);
            }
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
        set(HEADLAMPS, false, "");
    }

    /** How many of the car's own warnings are on: without the weather, and without what is not critical. */
    static int count() {
        int n = 0;
        for (Entry e : active) if (e.key == null && warning(e.kind)) n++;
        return n;
    }

    /** The worst of those, -1 = none. */
    static int worstOfCar() {
        int w = -1;
        for (Entry e : active) if (e.key == null && warning(e.kind) && (w < 0 || e.kind < w)) w = e.kind;
        return w;
    }

    /** For the dot on the bell: the worst warning of the car, or a storm alert that is serious; -1 = there is none. */
    static int worst() {
        int w = -1;
        for (Entry e : active) if ((e.key == null ? warning(e.kind) : e.kind == RED) && (w < 0 || e.kind < w)) w = e.kind;
        return w;
    }

    /** When that was, by the radio's clock as it stands now: it may only have been set right since then. at: SystemClock.elapsedRealtime() */
    static String clock(long at) {
        return new SimpleDateFormat("h:mm a", Locale.US).format(new Date(wall(at))).toLowerCase(Locale.US);
    }

    static long wall(long at) {
        return Today.now() - (SystemClock.elapsedRealtime() - at);
    }
}
