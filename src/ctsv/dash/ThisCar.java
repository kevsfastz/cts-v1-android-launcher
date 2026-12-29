package ctsv.dash;

import android.content.SharedPreferences;

/**
 * Which car this is: the year, and by it the engine. The dash module sends the VIN on the body network by itself, four letters in
 * each of four messages. Two of the four are looked at here, and of those only what they are looked at for: whether it is a CTS-V,
 * and the one digit of the year. The digit stays, the messages don't: the VIN itself, or a part of it, is never kept, shown,
 * logged or recorded, and nothing in here can put it into an error.
 *
 * A year the driver has picked himself wins until he chooses "automatic" again. The engine follows from the year alone: its own
 * letter in the VIN was not the same in 2004 and 2005. No Android in here but the settings' own interface. Main thread only.
 */
final class ThisCar {
    private ThisCar() {
    }

    /** the settings: the year he picked (0 or not there = automatic), and the one the car has said */
    static final String CHOSEN = "carYear", SEEN = "carYearSeen";
    static final int FIRST = 2004, LAST = 2007;

    /** function FB from the dash module: item 02 has the second to the fifth letter of the VIN, item 04 begins with the tenth */
    private static final int VIN = 0xFB, MODEL = 0x02, YEAR = 0x04;
    /** G6 = a Cadillac, D = a CTS, N = the V (M and P are the other CTS): NHTSA's decoder for 2004 to 2007 */
    private static final String CTS_V = "G6DN";

    private static final int NOT_SAID = 0, THIS_ONE = 1, ANOTHER = 2;

    private static SharedPreferences sp;
    private static int chosen, seen;
    /** on this connection: which model, the year's digit as a year, and one that is not the year from before */
    private static int model, year, doubt;
    /** the year is another one than before: whoever shows it */
    static Runnable onChange;

    static void load(SharedPreferences settings) {
        sp = settings;
        chosen = in(CHOSEN);
        seen = in(SEEN);
        forget();
    }

    private static int in(String name) {
        Object v = sp.getAll().get(name);
        return v instanceof Integer && (Integer) v >= FIRST && (Integer) v <= LAST ? (Integer) v : 0;
    }

    /** Every message with a part of the VIN, right before it is thrown away. */
    static void heard(int[] f) {
        if (f.length < 8 || f[1] != VIN || f[2] != Signals.DASH) return;
        if (f[3] == MODEL) {
            boolean same = true;
            for (int i = 0; i < 4; i++) {
                // a dash without a VIN in it sends something else: then nobody has said anything
                if (f[4 + i] <= ' ' || f[4 + i] > '~') return;
                same &= f[4 + i] == CTS_V.charAt(i);
            }
            model = same ? THIS_ONE : ANOTHER;
        } else if (f[3] == YEAR) year = f[4] >= '4' && f[4] <= '7' ? 2000 + f[4] - '0' : 0;
        else return;
        if (model != THIS_ONE || year == 0 || year == seen) {
            if (year == seen) doubt = 0;
            return;
        }
        // the year of a car does not change: another one has to be said twice, it may be another dash
        if (seen != 0 && doubt != year) {
            if (f[3] == YEAR) doubt = year;
            return;
        }
        int was = year();
        seen = year;
        doubt = 0;
        if (sp != null) sp.edit().putInt(SEEN, seen).apply();
        Journal.note("car: it says it is a " + seen);
        if (was != year() && onChange != null) onChange.run();
    }

    /** A new connection: it may be another car. */
    static void forget() {
        model = year = doubt = 0;
    }

    /** 2004 to 2007, or 0 when nobody knows it. */
    static int year() {
        return chosen != 0 ? chosen : seen;
    }

    static boolean known() {
        return year() != 0;
    }

    /** What the car itself says, 0 = nothing so far, or it is no CTS-V of these years. */
    static int said() {
        return model == ANOTHER ? 0 : seen;
    }

    static boolean automatic() {
        return chosen == 0;
    }

    /** "LS6", "LS2", or "" when the year is not known. */
    static String engine() {
        return year() == 0 ? "" : year() < 2006 ? "LS6" : "LS2";
    }

    /** What stands under the car's name when it is as it left the factory. */
    static String factory(int y) {
        return y + (y < 2006 ? ", 5.7 L LS6, 6-speed" : ", 6.0 L LS2, 6-speed");
    }

    /** He picks it himself. */
    static void choose(int y) {
        if (y < FIRST || y > LAST) return;
        chosen = y;
        if (sp != null) sp.edit().putInt(CHOSEN, y).apply();
        if (onChange != null) onChange.run();
    }

    /** "Automatic": the car says it again. */
    static void letCarSay() {
        chosen = 0;
        // the older version knows 0 as "not picked yet"
        if (sp != null) sp.edit().putInt(CHOSEN, 0).apply();
        if (onChange != null) onChange.run();
    }

    /** He has picked another year than the car says, or the car says that it is none: everything that hangs on the year may be wrong. */
    static boolean disagrees() {
        return model == ANOTHER || chosen != 0 && seen != 0 && seen != chosen;
    }

    /** Where the year is from, in a sentence for the page that shows it. */
    static String why() {
        if (chosen != 0) {
            if (model == ANOTHER) return "You picked " + chosen + ". The car says it is not a CTS-V.";
            if (seen == 0) return "You picked " + chosen + ".";
            return seen == chosen ? "You picked " + chosen + ", and the car says the same." : "You picked " + chosen + ". The car says it is a " + seen + ".";
        }
        if (model == ANOTHER) return "The car says it is not a CTS-V. Pick the year yourself.";
        if (seen != 0) return "The car says it is a " + seen + ".";
        return "The car has not said its year yet.";
    }
}
