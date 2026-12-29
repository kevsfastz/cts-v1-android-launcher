package ctsv.notify;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Date;
import java.util.List;
import java.util.Locale;

/** Sentences about the car and times, the same on the screen and in a notification. No Android in here. */
final class Words {
    private Words() {
    }

    static final int TRUNK = 16, DOORS = 15, ALL = 31;
    private static final String[] PART = {"Driver door", "Passenger door", "Left rear door", "Right rear door"};

    /** the phone's setting, looked up by the screen */
    static boolean hours24;

    static String clock(long at) {
        return new SimpleDateFormat(hours24 ? "HH:mm" : "h:mm a", Locale.US).format(new Date(at));
    }

    /** "today, 1:52 PM", "yesterday, 6:10 PM", "Dec 21, 6:10 PM" */
    static String when(long at, long now) {
        Calendar day = Calendar.getInstance(), today = Calendar.getInstance();
        day.setTimeInMillis(at);
        today.setTimeInMillis(now);
        String on = new SimpleDateFormat("MMM d", Locale.US).format(new Date(at));
        if (same(day, today)) on = "today";
        else {
            today.add(Calendar.DAY_OF_YEAR, -1);
            if (same(day, today)) on = "yesterday";
        }
        return on + ", " + clock(at);
    }

    private static boolean same(Calendar a, Calendar b) {
        return a.get(Calendar.YEAR) == b.get(Calendar.YEAR) && a.get(Calendar.DAY_OF_YEAR) == b.get(Calendar.DAY_OF_YEAR);
    }

    /** With the year: this one is copied and read somewhere else, later. */
    static String full(long at) {
        return new SimpleDateFormat("MMM d, yyyy", Locale.US).format(new Date(at)) + ", " + clock(at);
    }

    /** "Trunk and passenger door are open", or "" when nothing is. Bits as in the radio: driver 1, passenger 2, rear 4 and 8, trunk 16. */
    static String open(int mask) {
        List<String> doors = new ArrayList<String>();
        for (int i = 0; i < PART.length; i++) if ((mask & 1 << i) != 0) doors.add(PART[i]);
        boolean trunk = (mask & TRUNK) != 0;
        if (doors.isEmpty()) return trunk ? "Trunk is open" : "";
        if (doors.size() == 1) return trunk ? "Trunk and " + small(doors.get(0)) + " are open" : doors.get(0) + " is open";
        if (doors.size() == 2 && !trunk) return doors.get(0) + " and " + small(doors.get(1)) + " are open";
        return doors.size() + " doors " + (trunk ? "and the trunk " : "") + "are open";
    }

    private static String small(String s) {
        return s.substring(0, 1).toLowerCase(Locale.US) + s.substring(1);
    }

    /** What is closed, as far as the car has said it: a door that has not said anything is not called closed. */
    static String closed(int named, boolean past) {
        String are = past ? " were closed" : " are closed";
        if ((named & ALL) == ALL) return "Doors and trunk" + are;
        if ((named & DOORS) == DOORS) return "Doors" + are;
        if (named == TRUNK) return past ? "Trunk was closed" : "Trunk is closed";
        return "Doors and trunk: --";
    }

    /** The picture for what is open: the launcher's own names. */
    static String picture(int mask) {
        switch (mask) {
            case 1: return "open_lf";
            case 2: return "open_rf";
            case 4: return "open_lr";
            case 8: return "open_rr";
            case TRUNK: return "open_trunk";
            default: return mask <= 0 || mask > ALL ? null : String.format(Locale.US, "open_m%02d", mask);
        }
    }

    /** What the car does, for the line at the top; "" when nobody knows. no: why it can't be locked now, or null. */
    static String how(Seen now, String no) {
        if (!now.car) return no != null && no.startsWith("The car sleeps") ? "The car sleeps" : "";
        return now.how.equals(Seen.DRIVING) ? "Driving" : now.how.equals(Seen.ENGINE) ? "Engine on" : now.how.equals(Seen.PARKED) ? "Parked" : "";
    }

    static String minutes(long s) {
        return s / 60 + String.format(Locale.US, ":%02d", s % 60);
    }

    static final String PARKED = "Only while you're parked", NO_ANSWER = "No answer. Turn the key on and try again.", NO_CAR = "The car isn't connected. Check the cable and turn the key on.";
    /** one thing is said in one way: what the radio, or one with an older version, has other words for */
    private static final String[][] SAME = {{"Only while parked", PARKED}, {"Only while the car is parked", PARKED}, {"Only while the car stands still", PARKED},
            {"The car is not connected", NO_CAR}, {"Car not connected", NO_CAR}, {"The car didn't answer", NO_ANSWER}, {"The car did not answer", NO_ANSWER}, {"No answer from the car", NO_ANSWER}};

    /** The radio's reasons are sentences for its own screen: here they stand at the end of a line. */
    static String bare(String why) {
        String s = why == null ? "" : why.trim();
        if (s.endsWith(".") && s.indexOf(". ") < 0) s = s.substring(0, s.length() - 1);
        for (String[] w : SAME) if (w[0].equals(s)) return w[1];
        return s;
    }
}
