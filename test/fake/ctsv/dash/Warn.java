package ctsv.dash;

final class Warn {
    static final int STOP = 0, RED = 1, AMBER = 2, LIGHT = 3, LIST = 4, HIDDEN = 5;
    static final String HEADLAMPS = "HEADLAMPS SUGGESTED", ICE = "ICE POSSIBLE", AIR_BAG = "SERVICE AIR BAG", BATTERY_LOW = "BATTERY LOW", ABS = "SERVICE ABS", MODULE_WARNING = " MODULE WARNING ",
            COOLANT = "COOLANT LOW", BRAKE_FLUID = "BRAKE FLUID LOW", WASHER = "WASHER FLUID LOW";
    static final java.util.HashSet<String> on = new java.util.HashSet<String>();
    /** what happened, in words: "loud", "list", "over", "gone" and the text */
    static final java.util.ArrayList<String> log = new java.util.ArrayList<String>();

    static final class Entry {
        String text = "", key;
        int kind;
    }

    static boolean on(String text) {
        return on.contains(text);
    }

    static void set(String text, boolean is, String detail) {
        if (is ? on.add(text) : on.remove(text)) log.add((is ? "loud " : "over ") + text);
    }

    static void list(String text, String detail) {
        if (on.add(text)) log.add("list " + text);
    }

    static void drop(String text) {
        if (on.remove(text)) log.add("gone " + text);
    }
}
