package ctsv.dash;

import java.util.Arrays;
import java.util.HashSet;

/**
 * Every message of the step-by-step jobs, byte for byte from the Tech 2's own tables: what is held (isHold) and what gives it back
 * (isOff), and what is said once (isBody on the body network, isEngine on the engine's own). A setting is written only with exactly
 * the bits that were picked, in a block the car has just said itself: CarOptions, TireIds and OilJob look at every single byte.
 */
final class JobList {
    private JobList() {
    }

    // ---------- brakes ----------

    /** which trouble codes the brake computer has now; and "take back control", at the end of everything that was held there */
    static final String BRAKE_CODES = "6C 28 F1 19 02 FF 00", BRAKE_BACK = "6C 28 F1 20";
    private static final String BLEED = "4C 28 F1 AE 01 ";
    /** the wheels in the order they are bled, the four steps of a round each: right rear, left rear, left front, right front */
    static final String[][] ROUND = {
            {BLEED + "C5 00 50 00 FF 00", BLEED + "C5 40 50 00 FF 00", BLEED + "C5 C2 50 00 FF 00", BLEED + "C5 02 00 00 FF 00"},
            {BLEED + "C5 00 A0 00 FF 00", BLEED + "C5 10 A0 00 FF 00", BLEED + "C5 38 A0 00 FF 00", BLEED + "C5 08 00 00 FF 00"},
            {BLEED + "C5 00 50 00 FF 00", BLEED + "C5 01 50 00 FF 00", BLEED + "C5 83 50 00 FF 00", BLEED + "C5 80 00 00 FF 00"},
            {BLEED + "C5 00 A0 00 FF 00", BLEED + "C5 04 A0 00 FF 00", BLEED + "C5 2C A0 00 FF 00", BLEED + "C5 20 00 00 FF 00"}};
    /** and how long each of the four takes, in ms */
    static final int[] ROUND_MS = {2000, 1000, 1000, 2000};

    private static final String VALVE = "6C 28 F1 AE 01 85 ";
    static final String VALVES_OFF = VALVE + "00 00 00 00 00", VALVES_BACK = VALVES_OFF + "|" + BRAKE_BACK;
    /** an outlet closes the inlet of its wheel as well */
    static final String[][] VALVES = {{"Left front inlet", "01 00 00 00 00"}, {"Left front outlet", "03 00 00 00 00"}, {"Right front inlet", "04 00 00 00 00"},
            {"Right front outlet", "0C 00 00 00 00"}, {"Left rear inlet", "10 00 00 00 00"}, {"Left rear outlet", "30 00 00 00 00"}, {"Right rear inlet", "40 00 00 00 00"},
            {"Right rear outlet", "C0 00 00 00 00"}, {"Traction, front isolation", "00 20 00 00 00"}, {"Traction, rear isolation", "00 10 00 00 00"},
            {"Traction, front prime", "00 80 00 00 00"}, {"Traction, rear prime", "00 40 00 00 00"}, {"Pump", "00 00 00 FF 00"}};

    static String valve(int i) {
        return VALVE + VALVES[i][1];
    }

    /** the four valves of the traction control and the pump at once: its test */
    static final String TRACTION = VALVE + "00 F0 00 FF 00";
    /** the brake computer's own test: control taken with nothing on, and later the engine computer's message about its speed, 1,000 rpm */
    static final String SELF_TAKE = "6C 28 F1 AE 01 00 00 00 00 00 00", SELF_TEST = "88 1B 10 10 0F A0";

    /** the two steps that teach the brake computer where the pedal is when nobody touches it */
    static final String PEDAL_1 = "6C 28 F1 AE 02 00 04 00 AC F0 00", PEDAL_2 = "6C 28 F1 AE 02 00 08 00 00 00 00";

    // ---------- keyless entry and tires (86) ----------

    static final String FOBS = "6C 86 F1 AE 01 80 80 00 00 00 00", FOBS_OFF = "6C 86 F1 AE 01 80 00 00 00 00 00";
    /** "we are here" for that computer alone, as its program says it, every 2.5 s */
    static final String FOBS_HERE = "6C 86 F1 3F";
    static final String TIRES = "6C 86 F1 AE 01 02 02 00 00 00 00", TIRES_OFF = "6C 86 F1 AE 01 02 00 00 00 00 00";

    // ---------- engine ----------

    static final String CRANK = "7E0 AE 10 40 00 00 00 00", CRANK_OFF = "7E0 AE 10 00 00 00 00 00",
            CRANK_LS6 = "6C 10 F1 AE 01 00 00 00 00 08 00", CRANK_LS6_OFF = "6C 10 F1 AE 01 00 00 00 00 00 00";
    static final String SPEED_OFF = "7E0 AE 14 00 00 00 00 00", SPEED_LS6_OFF = "6C 10 F1 AE 02 00 00 00 00 00 00";

    /** The engine is held at so many rpm: an eighth of it goes out, as the Tech 2 works it out. */
    static String speed(int rpm, boolean can) {
        return (can ? "7E0 AE 14 40 00 " : "6C 10 F1 AE 02 02 00 00 ") + Signals.hex(rpm / 8) + " 00 00";
    }

    /** The spark comes so many degrees later. */
    static String spark(int degrees) {
        return "7E0 AE 10 20 00 " + Signals.hex((degrees * 284 + 50) / 100) + " 00 00";
    }

    /** all trouble codes with any state, one answer for each; and clearing them */
    static final String CODES = "7E0 A9 81 FF", CLEAR = "7E0 04";

    private static final HashSet<String> HOLD = new HashSet<String>(Arrays.asList(FOBS, TIRES, CRANK, CRANK_LS6, TRACTION)),
            OFF = new HashSet<String>(Arrays.asList(BRAKE_BACK, VALVES_OFF, FOBS_OFF, TIRES_OFF, CRANK_OFF, CRANK_LS6_OFF, SPEED_OFF, SPEED_LS6_OFF)),
            BODY = new HashSet<String>(Arrays.asList(BRAKE_CODES, BRAKE_BACK, PEDAL_1, PEDAL_2, SELF_TAKE, SELF_TEST)), ENGINE = new HashSet<String>(Arrays.asList(CODES, CLEAR));

    static {
        for (String[] w : ROUND) HOLD.addAll(Arrays.asList(w));
        for (int i = 0; i < VALVES.length; i++) HOLD.add(valve(i));
        for (int r = LevelJob.SPEED_LEAST; r <= LevelJob.SPEED_MOST; r += LevelJob.SPEED_STEP) {
            HOLD.add(speed(r, true));
            HOLD.add(speed(r, false));
        }
        for (int g = 1; g <= LevelJob.SPARK_MOST; g++) HOLD.add(spark(g));
    }

    /** Stays on until its counterpart in isOff() takes it back. */
    static boolean isHold(String f) {
        return HOLD.contains(f);
    }

    static boolean isOff(String f) {
        return OFF.contains(f);
    }

    static boolean isHere(String f) {
        return FOBS_HERE.equals(f);
    }

    static boolean isBody(String f) {
        return f != null && (BODY.contains(f) || OilJob.mayWrite(f, false) || CarOptions.mayWrite(f) || TireIds.mayWrite(f));
    }

    /** The brake computer is taught or tested with it: only while the car stands, also when it was tapped before that. */
    static boolean standing(String f) {
        return PEDAL_1.equals(f) || PEDAL_2.equals(f) || SELF_TAKE.equals(f) || SELF_TEST.equals(f);
    }

    /**
     * An option or the oil life is written: not on the road, as with everything else that is saved in the car. Not the numbers of the tire
     * sensors: they go out in two halves, and the second one, or the way back, has to get there.
     */
    static boolean changes(String f) {
        return OilJob.mayWrite(f, false) || CarOptions.mayWrite(f);
    }

    static boolean isEngine(String f) {
        return f != null && (ENGINE.contains(f) || OilJob.mayWrite(f, true));
    }
}
