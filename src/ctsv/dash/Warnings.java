package ctsv.dash;

/**
 * The factory's warning messages by number, as the modules send them (frame .. EA module A0|20 number: A0 on, 20 off).
 * Only numbers that were really seen on the bus are in here. A number that is not in the list still shows, as
 * "ENGINE MODULE WARNING 9C": nothing the car says is swallowed.
 */
final class Warnings {
    private Warnings() {
    }

    static final int CHANGE_OIL = 0x82, TRACTION_OFF = 0x9B, STABILITY_ENGAGED = 0xC2, HEADLAMPS = 0xCE, COMPETITIVE = 0xE8, STABILITY_OFF = 0xED;

    private static final String[] TEXT = new String[256];

    static {
        add(0x82, "CHANGE ENGINE OIL");
        add(0x83, "OIL PRESSURE LOW - STOP ENGINE");
        add(0x84, "CHECK OIL LEVEL");
        add(0x85, "ENGINE OVERHEATED - STOP ENGINE");
        add(0x8F, "SERVICE VEHICLE SOON");
        add(0x9B, "TRACTION CONTROL OFF");
        add(0x9D, "COOLANT HOT - IDLE ENGINE");
        add(0xB3, "BATTERY SAVER ACTIVE");
        add(0xB4, "ENGINE HOT - A/C OFF");
        add(0xB8, "SERVICE STABILITY SYS");
        add(0xC2, "STABILITY SYS ENGAGED");
        add(0xC6, "STARTING DISABLED - REMOVE KEY");
        add(0xC7, "SERVICE THEFT SYSTEM");
        add(0xC9, "SERVICE STEERING SYS");
        add(0xCE, "HEADLAMPS SUGGESTED");
        add(0xD4, "STABILITY SYS READY");
        add(0xE8, "COMPETITIVE DRIVING MODE");
        add(0xED, "STABILITY SYS OFF");
        Addon.get().warnings();
    }

    /** Also for the private folder: numbers not yet seen on the car go in there. */
    static void add(int id, String text) {
        TEXT[id] = text;
    }

    static String text(int id) {
        return TEXT[id];
    }

    /** telltales the cluster lights by itself: never a message of ours */
    private static final int[] LAMPS = {0x7D, 0x88, 0x8C, 0x90, 0x94, 0x95, 0x9E, 0xA2, 0xE2, 0xEE};

    static boolean lamp(int id) {
        for (int l : LAMPS) if (l == id) return true;
        return false;
    }

    static final int AIR_BAG_LAMP = 0x94, ABS_LAMP = 0x95;

    /** what is over in a moment, or is asked for: the traction mode, the headlamps, "engaged", "ready" and the battery saver */
    static boolean passes(int id) {
        return id == TRACTION_OFF || id == COMPETITIVE || id == STABILITY_OFF || id == HEADLAMPS || id == STABILITY_ENGAGED || id == 0xD4 || id == 0xB3;
    }
}
