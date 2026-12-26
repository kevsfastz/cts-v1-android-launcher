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

        /** the key's position, when it is another one than before */
        void key(int position);

        /** the engine begins to run or stops; first: it is only heard for the first time since the car woke up */
        void engine(boolean runs, boolean first);

        void lights(boolean night, int dimmer);

        void headlamps(boolean on);

        void satelliteTime(long utc);
    }

    static final int TRUNK = 4, PARTS = 5;
    static final int KEY_OFF = 0x03, KEY_RUN = 0x07, KEY_CRANK = 0x08;

    /** Off, accessory, run, start, and off with the power still on: all there are. */
    static boolean isKey(int position) {
        return position == KEY_OFF || position == 0x06 || position == KEY_RUN || position == KEY_CRANK || position == 0x09;
    }

    /** below this it stands: the car itself says 0 */
    private static final double STANDS_MPH = 0.5;
    /** the starter turns it with about 200 */
    private static final int RUNS_RPM = 400;

    private static final int ON = 0xA0, OFF = 0x20, STANDING = 0xFFFF;
    /** a counter jump larger than this is a gap in the recording, not driving */
    private static final int JUMP = 4000;
    private static final long AIR_BAG_CHECK_MS = 12000;
    /** the ABS lamp: at a key-on in between two others it was on for 1.6 seconds with nothing wrong */
    private static final long ABS_CHECK_MS = 5000;
    /**
     * GM, 2006 CTS-V, Charging System Description and Operation: "BATTERY VOLTAGE LOW ... when the IPC determines that the
     * system voltage is less than 11 volts". The starter pulls it under that for a second or two at every start, so it has
     * to stay there, and the first moments after the engine began to turn do not count.
     */
    static final double LOW_VOLTS = 11.0;
    private static final double FINE_VOLTS = 11.4;
    private static final long LOW_MS = 10000, STARTING_MS = 10000;
    /** the car says its voltage when it changes: with a weak battery every few seconds, in 99 of 100 recorded cases within 28 */
    private static final long LOW_GAP_MS = 30000;
    /** a start: the car says its voltage every half second, and the starter pulls hardest just before the engine speed comes up */
    private static final long START_BEFORE_MS = 2500, START_AFTER_MS = 2500;
    /** awake, the car says something every fraction of a second */
    private static final long GAP_MS = 3000;
    /**
     * The car says its speed ten times a second on the road, and in all recorded drives never less often than every 3.7 seconds. The
     * last word at a stop is a single "0", which gets lost when nobody listens in that moment: silence for this long means the same.
     */
    private static final long SPEED_GAP_MS = 4800;
    /** the car says something every few hundredths of a second: with nothing for so long the cable was somewhere else */
    private static final long DEAF_MS = 500;
    /** for so long after the key the cluster tries its lamps, and says the end of that only once */
    private static final long KEY_ON_MS = 3000;
    /** slower than this somebody may open a door */
    private static final double SLOW_MPH = 5;
    /** the engine computer says something every fraction of a second as long as it has its key */
    private static final long ENGINE_TALKS_MS = 1000;
    /** the engine computer says its speed about three times a second while it runs; 999 of 1000 times it came within this */
    private static final long ENGINE_GAP_MS = 5000;
    private static final double KM_PER_MILE = 1.609344, MPG = 235.215;

    double rpm, coolantC, intakeC, transC, oilKpa, volts, fuelPct, oilLifePct, averageMpg, averageMph;
    long voltsAt, oilLifeAt, outsideAt;
    long frames, unknown;

    private final Events events;
    private double mph, outsideC;
    private float sideG;
    private long speedAt, speedSaidAt, rpmAt, runAt, frameAt, economyAt, sideAt, airBagAt, absAt, turningAt, lowSince, lowAt;
    private int lowTimes;
    /** the voltages of the last few moments and when they were said, for the start that may come now */
    private final double[] lately = new double[32];
    private final long[] latelyAt = new long[32];
    private int latelyN;
    /** the lowest voltage at the last start that was heard from its beginning, or NaN */
    double startVolts = Double.NaN;
    long startAt;
    private int economyRaw;

    /** which module has which warning on: bit module x 256 + number. Several modules can send the same number. */
    private final BitSet warn = new BitSet(65536);
    private final ArrayList<String> ours = new ArrayList<String>();
    private final boolean[] open = new boolean[PARTS];
    private int driver, night, dimmer, tractionOff, traction, distance, fuel, key;
    /** the last position the car itself reported; a sleeping bus does not change it */
    private int reported = -1;
    private boolean tripSaid;
    /** 1 runs, 0 stands, -1 not said yet */
    private int engine = -1;
    /** the key was seen on start since the car woke up */
    private boolean cranked;
    /** and on off since it was on last */
    private boolean wasOff;
    private long tractionAt, buttonLast, pressAt;
    /** the last message of the button on the wheel was "pressed", and nobody has let go of it since */
    private boolean pressing;
    /** which of open[] the car has named since it woke up, one bit each */
    private int named;
    /** the headlamps: 1 on, 0 off, -1 not said yet */
    private int lamps;
    /** since when it is listened to without a gap, and when it moved last */
    private long listenAt, movedAt;
    /** the engine computer: when it said something last, and since when it does without a gap */
    private long engineSaidAt, engineSince;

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
        if (listenAt == 0 || now - frameAt >= GAP_MS) listenAt = now;
        // silence only counts while somebody listens
        if (frameAt > 0 && now - frameAt >= DEAF_MS) speedSaidAt += now - frameAt;
        frameAt = now;
        if (mph >= 0) speedAt = now;
        if (f.length > 3 && f[2] == Signals.ENGINE) {
            if (engineSaidAt == 0 || now - engineSaidAt >= ENGINE_GAP_MS) engineSince = now;
            engineSaidAt = now;
            if (mph >= STANDS_MPH && now - speedSaidAt >= SPEED_GAP_MS) speedSaid(true, now);
        }
        if (airBagAt > 0 && now - airBagAt > AIR_BAG_CHECK_MS) say(Warn.AIR_BAG, true);
        button(f, now);
        if (absAt > 0 && now - absAt > ABS_CHECK_MS) say(Warn.ABS, true);
        String name = Signals.name(f);
        if (name == null) {
            unknown++;
            echo(f, now);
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
        if (fn == 0xC7 && from >= 0xA0 && from <= 0xA3) names(from - 0xA0, set);
        else if (fn == 0xC7 && from == Signals.REAR) names(TRUNK, set);
        else if (fn == 0xDB && from == Signals.DASH && bare == Signals.LAMP_HEAD) {
            lamps = set ? 1 : 0;
            events.headlamps(set);
            if (set) headlampsNot(now);
        }
        else if (fn == 0xDF && from == Signals.DASH) lights(set, f.length > 4 ? f[4] : dimmer);
        else if (fn == 0x2B && from == Signals.BRAKES && f[0] == 0x88) {
            tractionOff = set ? 1 : 0;
            tractionAt = now;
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
                if (w < 0) break;
                if (w / 4 >= 50 && !(rpm >= 50)) {
                    // an engine that was running already when the first word came did not start now
                    startVolts = Double.isNaN(rpm) && w / 4 >= RUNS_RPM ? Double.NaN : lowestLately(now);
                    startAt = turningAt = now;
                    lowTimes = 0;
                }
                rpm = w / 4;
                rpmAt = now;
                if (engine != (rpm >= RUNS_RPM ? 1 : 0)) {
                    boolean first = engine < 0 && !cranked;
                    engine = rpm >= RUNS_RPM ? 1 : 0;
                    events.engine(engine == 1, first);
                }
                break;
            case Signals.SPEED:
                if (w < 0) break;
                boolean moved = mph >= STANDS_MPH;
                mph = w / 128.0 / KM_PER_MILE;
                speedAt = speedSaidAt = now;
                // also at the first word that it stands: the ten seconds count from there
                if (moved || mph >= STANDS_MPH) movedAt = now;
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
                oilAt = now;
                break;
            case Signals.BATTERY:
                if (w < 0) break;
                volts = w / 100.0;
                voltsAt = now;
                battery(now);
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
                cranked |= b == KEY_CRANK;
                // the lamp's own test ends with the key: no word that it went out
                if (b != KEY_RUN) airBagAt = absAt = 0;
                else if (key != KEY_RUN) {
                    // and begins again with it: what was on before the starter turned, and is not taken back now, is a fault
                    if (absAt == 0 && warn.get(Signals.BRAKES << 8 | Warnings.ABS_LAMP)) absAt = now;
                    if (airBagAt == 0 && warn.get(Signals.AIR_BAG << 8 | Warnings.AIR_BAG_LAMP)) airBagAt = now;
                }
                if ((b == KEY_RUN || b == KEY_CRANK) && key != b) runAt = now;
                else if (b != KEY_RUN && b != KEY_CRANK) headlampsNot(now);
                if (b == KEY_OFF) wasOff = true;
                else if (wasOff && (b == KEY_RUN || b == KEY_CRANK)) {
                    wasOff = false;
                    newStart(now);
                }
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

    private void battery(long now) {
        lately[latelyN & 31] = volts;
        latelyAt[latelyN++ & 31] = now;
        // without a word from right before the engine turned the lowest one may be missing: then there is no number at all
        if (turningAt != 0 && now - turningAt < START_AFTER_MS && !Double.isNaN(startVolts)) startVolts = Math.min(startVolts, volts);
        if (volts >= LOW_VOLTS) {
            lowTimes = 0;
            if (volts >= FINE_VOLTS) say(Warn.BATTERY_LOW, false);
        } else if (turningAt == 0 || now - turningAt >= STARTING_MS) {
            // only from what the car says about the voltage itself, at least twice, and nobody knows what was in a long silence
            if (lowTimes++ == 0 || now - lowAt >= LOW_GAP_MS) lowSince = now;
            lowAt = now;
            if (now - lowSince >= LOW_MS) say(Warn.BATTERY_LOW, true);
        }
    }

    /** The lowest voltage of the moments before the engine turned, or NaN when it said none. */
    private double lowestLately(long now) {
        double low = Double.NaN;
        for (int i = Math.max(0, latelyN - 32); i < latelyN; i++) if (now - latelyAt[i & 31] <= START_BEFORE_MS && !(lately[i & 31] >= low)) low = lately[i & 31];
        return low;
    }

    private void outside(double c, long now) {
        double shown = c >= 0 ? Math.floor(c + 0.5) : -Math.floor(0.5 - c);
        if (shown <= -40) return;
        outsideC = shown;
        outsideAt = now;
        if (c < 2.0) say(Warn.ICE, true);
        else if (c > 5.5) say(Warn.ICE, false);
    }

    /**
     * The key was off: the brake computer begins anew, with traction control on. It says so about two seconds later, but not every time
     * (once in four recorded starts it said nothing), and nobody says it twice.
     */
    private void newStart(long now) {
        tractionOff = -1;
        if (isOn(Warnings.TRACTION_OFF)) warning(Signals.BRAKES, OFF, Warnings.TRACTION_OFF, now);
        modeOver(Warnings.COMPETITIVE);
        modeOver(Warnings.STABILITY_OFF);
    }

    private void keyIs(int position) {
        boolean came = position == KEY_RUN && key != KEY_RUN, other = key != position;
        key = position;
        if (position != KEY_RUN && position != KEY_CRANK) offAt = frameAt;
        if (other) events.key(position);
        if (came) events.keyOn();
    }

    private void lights(boolean on, int level) {
        int n = on ? 1 : 0;
        if (n == night && level == dimmer) return;
        night = n;
        dimmer = level;
        events.lights(on, level);
    }

    private void names(int part, boolean isOpen) {
        named |= 1 << part;
        setOpen(part, isOpen);
    }

    /** The doors (bits 0 to 3) and the trunk (bit 4) that have said since the car woke up whether they are open. */
    int named() {
        return named;
    }

    boolean headlampsOn() {
        return lamps == 1;
    }

    /** It said a speed, and that was not zero. */
    boolean rolls() {
        return mph >= STANDS_MPH;
    }

    /** Somebody has asked the brake computer how fast the wheels turn, or nothing was said about it for so long that it stands. */
    void speedSaid(boolean stands, long now) {
        speedSaidAt = now;
        if (!stands || mph < STANDS_MPH) return;
        mph = 0;
        movedAt = now;
    }

    /** For how long nothing was said about the speed, in ms. */
    long speedSilent(long now) {
        return mph < 0 ? 0 : frameAt - speedSaidAt;
    }

    /** It stands, or nearly, or has not said how fast it is. */
    boolean slow() {
        return mph < SLOW_MPH;
    }

    /** The key is on, as far as anybody has said, and the engine computer, which has it too, is still heard. */
    boolean keyIsSure(long now) {
        return key == KEY_RUN && engineSaidAt > 0 && frameAt - engineSaidAt < ENGINE_TALKS_MS;
    }

    /** From the engine's own network, while nobody hears the body's: rpm, and the bytes of the oil pressure and the coolant, the same as there. */
    void engineSaid(int rpm, int oil, int coolant, long now) {
        if (engine == 1) {
            this.rpm = rpm;
            rpmAt = now;
        }
        oilKpa = oil * 4;
        oilAt = now;
        coolantC = coolant - 40;
    }

    /** The door's own computer was asked. */
    void looked(int part, boolean isOpen) {
        names(part, isOpen);
    }

    /** The rpm the engine computer has said since then, or NaN when it has not said any. */
    double rpmSince(long then) {
        return rpmAt > 0 && rpmAt >= then ? rpm : Double.NaN;
    }

    /** It has said that its speed is 0, or has said nothing about a speed for so long that it stands: nobody just hopes so. */
    boolean standsForSure(long now) {
        return stands(now) >= (mph >= 0 ? 1 : SPEED_GAP_MS);
    }

    boolean stabilityOff() {
        return isOn(Warnings.STABILITY_OFF);
    }

    /** The brake computer was asked, and has it on. */
    void stabilityOn(long now) {
        if (stabilityOff()) warning(Signals.BRAKES, OFF, Warnings.STABILITY_OFF, now);
    }

    boolean batteryLow() {
        return ours.contains(Warn.BATTERY_LOW);
    }

    boolean suggestsHeadlamps() {
        return warn.get(Signals.DASH << 8 | Warnings.HEADLAMPS);
    }

    /** Its lamps are being tried, and the end of that is said once by each computer, all of them within a moment. */
    boolean lampTest(long now) {
        return (runAt > 0 && now - runAt < KEY_ON_MS) || (airBagAt > 0 && now - airBagAt <= AIR_BAG_CHECK_MS) || (absAt > 0 && now - absAt <= ABS_CHECK_MS);
    }

    /** The suggestion ends with the headlamps and with the key, every time in the recorded drives: whichever of the messages was heard. */
    private void headlampsNot(long now) {
        if (suggestsHeadlamps()) warning(Signals.DASH, OFF, Warnings.HEADLAMPS, now);
    }

    /**
     * For how many ms the car has stood for certain, 0 when it moves or nobody knows. The engine computer says a speed when it
     * changes: ten times a second on the road, and in all recorded drives never less often than every 3.7 seconds, while a
     * standing car says zero once and then nothing. So silence about the speed counts for as long as that computer is heard
     * saying other things. With the engine off for certain it says nothing at all, and does not have to.
     */
    long stands(long now) {
        if (mph >= STANDS_MPH || listenAt == 0 || now - frameAt >= GAP_MS) return 0;
        long since = Math.max(listenAt, movedAt);
        if (engineOff()) return now - since;
        if (engineSaidAt == 0 || now - engineSaidAt >= ENGINE_GAP_MS) return 0;
        return now - Math.max(since, engineSince);
    }

    /**
     * The engine is off for certain: the key is on nothing that lets it run, or the engine computer has said that it stands.
     * The parking brake is not in here: no message for it is known.
     */
    boolean engineOff() {
        return key >= 0 && key != KEY_RUN ? key != KEY_CRANK : engine == 0;
    }

    /** when the key was last on nothing that lets the engine run, and when the oil pressure was last said */
    private long offAt, oilAt;

    /**
     * The engine speed and the oil pressure for the screens. When the key goes off the car never says 0: what it said last, 800 rpm and
     * 28 psi, would stand there for as long as the network is awake, and again when the key is back on. What was said before the key went
     * off is no reading any more.
     */
    double rpmShown() {
        return offAt > 0 && rpmAt <= offAt ? Double.NaN : rpm;
    }

    double oilShown() {
        return offAt > 0 && oilAt <= offAt ? Double.NaN : oilKpa;
    }

    boolean engineRuns() {
        return !engineOff() && engine == 1;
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
        // the key went over "start" while the ABS lamp was on: it is still on, and its time begins again
        if (on && id == Warnings.ABS_LAMP && from == Signals.BRAKES && absAt == 0 && lampCounts()) absAt = now;
        if (on && id == Warnings.AIR_BAG_LAMP && from == Signals.AIR_BAG && airBagAt == 0 && lampCounts()) airBagAt = now;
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
        if (id == Warnings.TRACTION_OFF || id == Warnings.COMPETITIVE || id == Warnings.STABILITY_OFF) {
            // it says the same twice, this one second: when the first one was not heard this one counts for both
            if (id == Warnings.TRACTION_OFF && tractionOff >= 0) tractionOff = on ? 1 : 0;
            tractionAt = now;
            tractionNow();
        }
        if (text != null) {
            if (is != was) events.warning(text, is);
        } else if (id == Warnings.AIR_BAG_LAMP && from == Signals.AIR_BAG) {
            // lit for a few seconds at every key-on as a bulb check: a fault only when it stays
            if (!on) {
                airBagAt = 0;
                say(Warn.AIR_BAG, false);
            }
        } else if (id == Warnings.ABS_LAMP && from == Signals.BRAKES) {
            if (!on) {
                absAt = 0;
                say(Warn.ABS, false);
            }
        } else if (!Warnings.lamp(id)) say(unnamed(from, id), on);
        return text != null;
    }

    /** A lamp that is on while the key is on start, or off, says nothing about a fault. */
    private boolean lampCounts() {
        return key < 0 || key == KEY_RUN;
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

    /** The cluster says in a message of its own what it has done with a lamp: a second chance when the first one was not heard. */
    private void echo(int[] f, long now) {
        if (f.length < 5 || f[1] != 0xEB || f[2] != Signals.CLUSTER) return;
        boolean on = (f[3] & 0x80) != 0;
        if (f[4] == Warnings.TRACTION_OFF || (f[4] == Warnings.ABS_LAMP && !on && warn.get(Signals.BRAKES << 8 | Warnings.ABS_LAMP))) {
            warning(Signals.BRAKES, on ? ON : OFF, f[4], now);
            return;
        }
        if (f[4] != Warnings.AIR_BAG_LAMP || on || (airBagAt == 0 && !warn.get(Signals.AIR_BAG << 8 | Warnings.AIR_BAG_LAMP))) return;
        airBagAt = 0;
        // the module itself did not say so: its next word counts as new
        warn.clear(Signals.AIR_BAG << 8 | Warnings.AIR_BAG_LAMP);
        say(Warn.AIR_BAG, false);
    }

    static String unnamed(int from, int id) {
        return Signals.module(from).toUpperCase(Locale.US) + Warn.MODULE_WARNING + Signals.hex(id);
    }

    /** A warning of our own making (ice, airbag, a number without a text). */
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

    /**
     * The traction button on the wheel. The brake computer answers every press within a tenth of a second and only once, and a
     * cable that was sending at that moment has missed it. So from a press on nobody knows the mode, until the car says it.
     * Also with a press that was itself missed, and only the "let go" of it was heard. Held for five seconds it turns stability
     * off, which the car says again: when nothing of that was heard, the mode is not known any more either.
     */
    private void button(int[] f, long now) {
        if (pressing && now - pressAt >= HELD_MS + 1000 && tractionAt < pressAt + HELD_MS) tractionAt = 0;
        if (f.length < 4 || f[0] != 0x88 || f[1] != 0x2B || f[2] != Signals.CLUSTER) return;
        boolean down = (f[3] & 0x80) != 0;
        // both are said again: "pressed" for as long as it is held, "let go" for a few seconds after it
        boolean again = now - buttonLast <= 1500 && down == pressing;
        if (!again && (down || !pressing || (now - pressAt >= HELD_MS && tractionAt < pressAt + HELD_MS))) tractionAt = 0;
        if (down && !again) pressAt = now;
        pressing = down;
        buttonLast = now;
    }

    /** a little less than what the car needs to turn stability off */
    private static final long HELD_MS = 4500;

    /** The launcher itself has pressed the button: the mode is what the car says from now on. */
    void tractionDoubt() {
        tractionAt = 0;
    }

    /** The car has said its traction mode since it woke up, nothing was missed after that, and its two ways to say it agree. */
    boolean tractionKnown() {
        return tractionAt > 0 && (tractionOff < 0 || (tractionOff == 1) == isOn(Warnings.TRACTION_OFF));
    }

    /** when it said that last, 0 = not known */
    long tractionSaidAt() {
        return tractionKnown() ? tractionAt : 0;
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
        sideAt = airBagAt = absAt = turningAt = 0;
        lowTimes = latelyN = 0;
        driver = distance = fuel = tractionOff = key = engine = lamps = -1;
        named = 0;
        listenAt = movedAt = engineSaidAt = engineSince = speedSaidAt = rpmAt = runAt = offAt = oilAt = 0;
        cranked = pressing = wasOff = false;
        tractionAt = pressAt = 0;
        buttonLast = -10000;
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
