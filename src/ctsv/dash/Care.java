package ctsv.dash;

import android.os.SystemClock;

/**
 * What the Tech 2 pages say about things that can hurt somebody or the car, before the first tap. All of it stands here, so it can be
 * read through in one go. The few that can really do harm are of(): a yellow line, and they take a second tap to start. note() is one
 * plain line, and one tap starts it. Everything else has neither: a warning on what does no harm is one nobody reads. "" = none.
 */
final class Care {
    static final String STARTER = "The engine turns over and may start. Out of gear, parking brake on, nobody near the engine.",
            THROTTLE = "The throttle snaps open. Keep fingers and tools out of it.",
            MAIN_RELAY = "A running engine dies. Only with the engine off.",
            CRANK = "The engine revs up until it cuts out by itself. Only with a warm engine, out of gear, parking brake on.",
            BLEED = "Don't drive until the pedal is firm.",
            VALVES = "The pedal can move and the brakes can let go. Parking brake on, foot off the pedal.",
            PUMP = "The brake pedal can move. Take your foot off.",
            TRACTION = "The car presses its own rear brakes. Drive wheels off the ground, car safe on jack stands, hands away from the wheels.",
            SELF_TEST = "Foot off the pedal. The RPM needle may jump to 1,000 for a moment, that's normal.",
            SPEED = "Out of gear, parking brake on, outside, never in a garage.",
            TIMING = "The exhaust gets hot. One minute at most, then let it idle.",
            MOVES = "Keep hands and heads clear.",
            LOW_BEAMS = "Don't switch them on and off over and over. It wears the xenon bulbs.",
            OPTION = "The wrong choice can switch things off that your car has. Your old setting is saved, and you can put it back.";
    static final String FANS = "Keep your hands away from the fans.",
            AC = "Not with an empty A/C system.",
            FUEL = "Not with an open fuel line.",
            HOT = "They get very hot.",
            VAPOR = "Engine off, or it pulls a vacuum in the fuel tank.",
            CYLINDER = "The engine shakes and may die. Parking brake on.",
            LOCKOUT = "It may let go of reverse. Only while you're parked.",
            STEERING = "The steering changes in your hands.",
            SHIFTER = "The car can roll. Parking brake on.";

    /** What the button says for the second tap, and for how long it waits for it. */
    static final String AGAIN = "Tap again to start";
    static final long SURE_MS = Traction.SURE_MS;

    private Care() {
    }

    static String of(Book.Test t) {
        String id = id(t);
        switch (t.computer.id) {
            case "10":
                return id.equals("starter") ? STARTER : id.equals("throttle") ? THROTTLE : id.equals("main_relay") ? MAIN_RELAY : id.equals("crank_learn") ? CRANK : "";
            case "28":
                return id.equals("pump") ? PUMP : id.startsWith("valve_") ? VALVES : "";
            case "40":
                return id.equals("low") ? LOW_BEAMS : "";
            case "42":
                return id.equals("trunk") ? MOVES : "";
            case "A0":
            case "A1":
            case "A2":
            case "A3":
                return id.equals("win_up") ? MOVES : "";
            case "A6":
                return id.startsWith("lumbar") ? "" : MOVES;
            default:
                return "";
        }
    }

    private static String id(Book.Test t) {
        return t.id.substring(t.id.indexOf(".do.") + 4);
    }

    static String note(Book.Test t) {
        String id = id(t);
        if (t.computer.id.equals("28")) return id.startsWith("ves_") ? STEERING : "";
        if (t.computer.id.equals("42")) return id.equals("shift_lock") ? SHIFTER : "";
        if (!t.computer.id.equals("10")) return "";
        return id.startsWith("fans_") ? FANS : id.equals("ac") ? AC : id.equals("fuel_pump") ? FUEL : id.equals("heat") || id.startsWith("heat_1") || id.startsWith("heat_2") ? HOT
                : id.equals("seal") ? VAPOR : id.startsWith("cyl_") ? CYLINDER : id.equals("rev_lock") ? LOCKOUT : "";
    }

    static String of(JobRun.Kind k) {
        switch (k) {
            case BLEED:
                return BLEED;
            case CRANK:
                return CRANK;
            case TRACTION:
                return TRACTION;
            case SELF_TEST:
                return SELF_TEST;
            case SPEED:
                return SPEED;
            case TIMING:
                return TIMING;
            default:
                return "";
        }
    }

    static String of(Book.Option o) {
        return o.careful ? OPTION : "";
    }

    /** Two taps where there is a warning, one where there is none. Both for the same car: one tap in the demo is none for the real one. */
    static final class Twice {
        private long at;
        private int world;

        /** Whether this tap starts it. */
        boolean tap(String care) {
            boolean go = care.isEmpty() || waits();
            at = go ? 0 : SystemClock.elapsedRealtime();
            world = World.now();
            return go;
        }

        /** The first tap was there, and the second one still counts. */
        boolean waits() {
            return at > 0 && world == World.now() && SystemClock.elapsedRealtime() - at < SURE_MS;
        }

        /** How long it still does, 1 to 0. */
        float left() {
            return waits() ? 1f - (SystemClock.elapsedRealtime() - at) / (float) SURE_MS : 0f;
        }

        void off() {
            at = 0;
        }
    }
}
