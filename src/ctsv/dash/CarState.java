package ctsv.dash;

import java.util.ArrayList;
import java.util.BitSet;
import java.util.Locale;

/**
 * What the car has said, kept from its Class 2 frames. No Android in here, so test.py runs it on a PC against
 * recorded drives. The time is handed in (ms, any clock that only runs forward). One thread only.
 *
 * What goes stale and what does not:
 * - most signals are sent when they change, so a value holds while the bus is awake and is unknown after key off;
 * - battery, fuel level, oil life, outside and transmission temperature are kept through a key off as last known;
 * - economy is a stream: unknown again 5 s after it stops;
 * - side g is only sent on change, so it reads zero while the car stands.
 */
final class CarState {
    interface Events {
        void warning(String text, boolean on);

        /** the car went to sleep with this warning on: take it down, it is not "cleared" */
        void warningDropped(String text);

        void open(int part, boolean isOpen);

        void driver(int number);

        void traction(int state);

        void sideG(float g);

        void trip(double miles, double gallons);

        /** the key's position was reported as run, and as something else before that */
        void keyTurned();

        void keyOn();

        void lights(boolean night, int dimmer);

        void headlamps(boolean on);

        void satelliteTime(long utc);
    }

    static final int TRUNK = 4, PARTS = 5;
    static final int KEY_RUN = 0x07;

    private static final int ON = 0xA0, OFF = 0x20, STANDING = 0xFFFF;
    /** a counter jump larger than this is a gap in the recording, not driving */
    private static final int JUMP = 4000;
    private static final long AIR_BAG_CHECK_MS = 12000;
    private static final double KM_PER_MILE = 1.609344, MPG = 235.215;

    double rpm, coolantC, intakeC, transC, oilKpa, volts, fuelPct, oilLifePct, averageMpg, averageMph;
    long voltsAt, oilLifeAt, outsideAt;
    long frames, unknown;

    private final Events events;
    private double mph, outsideC;
    private float sideG;
    private long speedAt, frameAt, economyAt, sideAt, airBagAt;
    private int economyRaw;

    /** which module has which warning on: bit module x 256 + number. Several modules can send the same number. */
    private final BitSet warn = new BitSet(65536);
    private final ArrayList<String> ours = new ArrayList<String>();
    private final boolean[] open = new boolean[PARTS];
    private int driver, night, dimmer, tractionOff, traction, distance, fuel, key;
    /** the last position the car itself reported; a sleeping bus does not change it */
    private int reported = -1;
    private boolean tripSaid;

    CarState(Events events) {
        this.events = events;
        forgetValues();
        forgetKept();
        traction = 0;
    }

    double speedMph(long now) {
        return mph >= 0 && now - speedAt < 6000 ? mph : Double.NaN;
    }

    double economyMpg(long now) {
        if (economyRaw < 0 || now - economyAt >= 5000) return Double.NaN;
        if (economyRaw == STANDING) return 0;
        return economyRaw == 0 ? Double.NaN : Math.min(99.9, MPG * 256 / economyRaw);
    }

    double sideG() {
        return sideAt == 0 ? Double.NaN : mph > 0 ? sideG : 0;
    }

    double outsideC() {
        return outsideC;
    }

    boolean awake(long now) {
        return frameAt > 0 && now - frameAt < 5000;
    }

    /**
     * One frame, without its checksum. Returns its name for the bus log, or null when it is not known. Frames with the
     * car's position or VIN never come here (Signals.isPrivate).
     */
    String frame(int[] f, long now) {
        frames++;
        frameAt = now;
        if (mph >= 0) speedAt = now;
        if (airBagAt > 0 && now - airBagAt > AIR_BAG_CHECK_MS) say(Warn.AIR_BAG, true);
        String name = Signals.name(f);
        if (name == null) {
            unknown++;
            airBagLampOut(f);
            return null;
        }
        // a question carries no news
        return !Signals.report(f) || apply(f, now) ? name : null;
    }

    /** false when the frame turned out to mean nothing we know after all */
    private boolean apply(int[] f, long now) {
        int fn = f[1], from = f[2], item = f[3], bare = item & 0x7F;
        boolean set = (item & 0x80) != 0;
        if (fn == 0xEA) return warning(from, item, f[4], now);
        if (fn == 0xC7 && from >= 0xA0 && from <= 0xA3) setOpen(from - 0xA0, set);
        else if (fn == 0xC7 && from == Signals.REAR) setOpen(TRUNK, set);
        else if (fn == 0xDB && from == Signals.DASH && bare == Signals.LAMP_HEAD) events.headlamps(set);
        else if (fn == 0xDF && from == Signals.DASH) lights(set, f.length > 4 ? f[4] : dimmer);
        else if (fn == 0x2B && from == Signals.BRAKES && f[0] == 0x88) {
            tractionOff = set ? 1 : 0;
            tractionNow();
        } else if (fn == 0xE9 && from == Signals.ONSTAR) {
            long utc = satelliteTime(f);
            if (utc > 0) events.satelliteTime(utc);
        } else if (fn == 0xFF && item == 0x03) {
            // the engine computer only speaks with the key on: enough when the key position itself was missed
            if (key < 0 && from == Signals.ENGINE) keyIs(KEY_RUN);
        } else value(f, now);
        return true;
    }

    private void value(int[] f, long now) {
        if (f.length < 5) return;
        int b = f[4], w = Signals.word(f, 4);
        switch (Signals.key(f[1], f[2], f[3])) {
            case Signals.RPM:
                if (w >= 0) rpm = w / 4;
                break;
            case Signals.SPEED:
                if (w < 0) break;
                mph = w / 128.0 / KM_PER_MILE;
                speedAt = now;
                break;
            case Signals.COOLANT:
                coolantC = b - 40;
                break;
            case Signals.INTAKE_AIR:
                intakeC = b - 40;
                break;
            case Signals.TRANS_TEMP:
                transC = b - 40;
                break;
            case Signals.OIL_PRESSURE:
                oilKpa = b * 4;
                break;
            case Signals.BATTERY:
                if (w < 0) break;
                volts = w / 100.0;
                voltsAt = now;
                break;
            case Signals.FUEL_LEVEL:
                fuelPct = Math.round(b * 100f / 255);
                break;
            case Signals.OIL_LIFE:
                oilLifePct = Math.round(b * 100f / 255);
                oilLifeAt = now;
                break;
            case Signals.ECONOMY_NOW:
                economyRaw = w;
                economyAt = now;
                break;
            case Signals.ECONOMY_AVERAGE:
                averageMpg = w < 256 ? Double.NaN : MPG * 256 / w;
                break;
            case Signals.SPEED_AVERAGE:
                if (w >= 0) averageMph = w / 128.0 / KM_PER_MILE;
                break;
            case Signals.OUTSIDE:
                outside(b / 2.0 - 40, now);
                break;
            case Signals.SIDE_G:
                sideG = (byte) b * 0.01f;
                sideAt = now;
                if (mph > 0) events.sideG(sideG);
                break;
            case Signals.POWER_MODE:
                if (b == KEY_RUN && reported >= 0 && reported != KEY_RUN) events.keyTurned();
                reported = b;
                // the lamp's own test ends with the key: no word that it went out
                if (b != KEY_RUN) airBagAt = 0;
                keyIs(b);
                break;
            case Signals.DRIVER:
                if ((b == 1 || b == 2) && b != driver) {
                    driver = b;
                    events.driver(b);
                }
                break;
            case Signals.DISTANCE:
                distance = count(distance, w, Signals.COUNTS_PER_MILE, true);
                break;
            case Signals.FUEL_USED:
                fuel = count(fuel, w, Signals.COUNTS_PER_GALLON, false);
                break;
            default:
                break;
        }
    }

    /** A 16-bit counter that runs over: the new count, and the step since the last one goes to the trip. */
    private int count(int last, int now, double perUnit, boolean miles) {
        if (now < 0) return last;
        int step = last < 0 ? 0 : now - last & 0xFFFF;
        if (last >= 0 && step <= JUMP && (step > 0 || !tripSaid)) {
            tripSaid = true;
            events.trip(miles ? step / perUnit : 0, miles ? 0 : step / perUnit);
        }
        return now;
    }

    private void outside(double c, long now) {
        double shown = c >= 0 ? Math.floor(c + 0.5) : -Math.floor(0.5 - c);
        if (shown <= -40) return;
        outsideC = shown;
        outsideAt = now;
        if (c < 2.0) say(Warn.ICE, true);
        else if (c > 5.5) say(Warn.ICE, false);
    }

    private void keyIs(int position) {
        boolean came = position == KEY_RUN && key != KEY_RUN;
        key = position;
        if (came) events.keyOn();
    }

    private void lights(boolean on, int level) {
        int n = on ? 1 : 0;
        if (n == night && level == dimmer) return;
        night = n;
        dimmer = level;
        events.lights(on, level);
    }

    private void setOpen(int part, boolean isOpen) {
        if (open[part] == isOpen) return;
        open[part] = isOpen;
        events.open(part, isOpen);
    }

    // ---------- warnings ----------

    private boolean warning(int from, int state, int id, long now) {
        if (state != ON && state != OFF) return false;
        boolean on = state == ON;
        String text = Warnings.text(id);
        int bit = from << 8 | id;
        // a warning repeats several times a second while it is on: only a change is news
        if (warn.get(bit) == on) return text != null;
        boolean was = text != null ? textOn(text) : isOn(id);
        warn.set(bit, on);
        // the other two modes only exist on top of this one, and after a new start nobody says that they are over
        if (id == Warnings.TRACTION_OFF && !on) {
            modeOver(Warnings.COMPETITIVE);
            modeOver(Warnings.STABILITY_OFF);
        }
        boolean is = text != null ? textOn(text) : isOn(id);
        Journal.note("car: warning " + Signals.hex(id) + (on ? " on" : " off") + (text != null ? " " + text : "") + " from " + Signals.module(from));
        if (id == Warnings.TRACTION_OFF || id == Warnings.COMPETITIVE || id == Warnings.STABILITY_OFF) tractionNow();
        if (text != null) {
            if (is != was) events.warning(text, is);
        } else if (id == Warnings.AIR_BAG_LAMP && from == Signals.AIR_BAG) {
            // lit for a few seconds at every key-on as a bulb check: a fault only when it stays
            airBagAt = on ? now : 0;
            if (!on) say(Warn.AIR_BAG, false);
        } else if (!Warnings.lamp(id)) say(unnamed(from, id), on);
        return text != null;
    }

    private void modeOver(int id) {
        if (!isOn(id)) return;
        for (int k = warn.nextSetBit(0); k >= 0; k = warn.nextSetBit(k + 1)) if ((k & 0xFF) == id) warn.clear(k);
        events.warning(Warnings.text(id), false);
    }

    private boolean isOn(int id) {
        for (int k = warn.nextSetBit(0); k >= 0; k = warn.nextSetBit(k + 1)) if ((k & 0xFF) == id) return true;
        return false;
    }

    /** the same text can belong to two numbers */
    private boolean textOn(String text) {
        for (int k = warn.nextSetBit(0); k >= 0; k = warn.nextSetBit(k + 1)) if (text.equals(Warnings.text(k & 0xFF))) return true;
        return false;
    }

    /** The cluster reports the air bag lamp out in a frame of its own. */
    private void airBagLampOut(int[] f) {
        if (airBagAt == 0 || f.length < 5 || f[1] != 0xEB || f[2] != Signals.CLUSTER) return;
        if (f[4] != Warnings.AIR_BAG_LAMP || (f[3] & 0x80) != 0) return;
        airBagAt = 0;
        // the module itself did not say so: its next word counts as new
        warn.clear(Signals.AIR_BAG << 8 | Warnings.AIR_BAG_LAMP);
        say(Warn.AIR_BAG, false);
    }

    static String unnamed(int from, int id) {
        return Signals.module(from).toUpperCase(Locale.US) + Warn.MODULE_WARNING + Signals.hex(id);
    }

    /** A warning of our own making (ice, air bag, a number without a text). */
    private void say(String text, boolean on) {
        if (on == ours.contains(text)) return;
        if (on) ours.add(text);
        else ours.remove(text);
        Journal.note("car: " + text + (on ? " on" : " off"));
        events.warning(text, on);
    }

    private ArrayList<String> warningsOn() {
        ArrayList<String> on = new ArrayList<String>();
        for (int k = warn.nextSetBit(0); k >= 0; k = warn.nextSetBit(k + 1)) {
            String text = Warnings.text(k & 0xFF);
            if (text != null && !on.contains(text)) on.add(text);
        }
        return on;
    }

    private void tractionNow() {
        boolean off = isOn(Warnings.TRACTION_OFF) || tractionOff == 1;
        int t = isOn(Warnings.STABILITY_OFF) ? Car.STABILITY_OFF : isOn(Warnings.COMPETITIVE) ? Car.COMPETITIVE
                : off ? Math.max(traction, Car.TC_OFF) : Car.TC_ON;
        if (t == traction) return;
        traction = t;
        events.traction(t);
    }

    // ---------- forgetting ----------

    /** The bus went to sleep: the key is off. */
    void quiet() {
        ArrayList<String> on = warningsOn();
        on.addAll(ours);
        ours.clear();
        warn.clear();
        for (String text : on) events.warningDropped(text);
        for (int i = 0; i < PARTS; i++) setOpen(i, false);
        forgetValues();
        tractionNow();
    }

    /** A new connection or a recording: nothing said so far counts. */
    void forget() {
        quiet();
        reported = -1;
        forgetKept();
    }

    private void forgetValues() {
        rpm = coolantC = oilKpa = intakeC = Double.NaN;
        mph = -1;
        sideG = 0;
        sideAt = airBagAt = 0;
        driver = distance = fuel = tractionOff = key = -1;
    }

    private void forgetKept() {
        transC = volts = fuelPct = oilLifePct = averageMpg = averageMph = outsideC = Double.NaN;
        economyRaw = night = dimmer = -1;
        frameAt = speedAt = voltsAt = oilLifeAt = outsideAt = 0;
    }

    /** Says everything that is on once more (after the launcher cleared its own list). */
    void again() {
        for (String text : warningsOn()) events.warning(text, true);
        for (String text : ours) events.warning(text, true);
        for (int i = 0; i < PARTS; i++) if (open[i]) events.open(i, true);
        if (driver > 0) events.driver(driver);
        if (traction != Car.TC_ON) events.traction(traction);
    }

    /** OnStar passes on the satellites' clock: year since 1980, month, day, hour, minute, second in BCD. 0 = not a time. */
    static long satelliteTime(int[] f) {
        if (f.length < 10) return 0;
        int[] v = new int[6];
        for (int i = 0; i < 6; i++) {
            int b = f[4 + i];
            if (b >> 4 > 9 || (b & 15) > 9) return 0;
            v[i] = (b >> 4) * 10 + (b & 15);
        }
        if (v[1] < 1 || v[1] > 12 || v[2] < 1 || v[2] > 31 || v[3] > 23 || v[4] > 59 || v[5] > 59) return 0;
        java.util.Calendar c = java.util.Calendar.getInstance(java.util.TimeZone.getTimeZone("UTC"), Locale.US);
        c.clear();
        c.setLenient(false);
        c.set(1980 + v[0], v[1] - 1, v[2], v[3], v[4], v[5]);
        try {
            return c.getTimeInMillis();
        } catch (IllegalArgumentException e) {
            return 0;       // there is no such day
        }
    }
}
