package ctsv.dash;

import java.util.HashSet;
import java.util.LinkedHashMap;

/**
 * Everything that can be switched in the car for a while and is given back afterwards: a Tech 2's own tests, byte for byte from its
 * tables. This list is all there is: what the book offers as a test, and nothing else. Each one has an end of its own, also the ones
 * that have none on a Tech 2.
 *
 * Left out: OnStar's phone call (its network is gone), the headlamp motors (not on this car), and the airbag computer altogether. The
 * valves and the pump of the brakes are ValveJob's, the spark retard and the engine speed control LevelJob's.
 */
final class TestList {
    private TestList() {
    }

    static final class Test {
        /** "10" and so on, and Engine.CAN, Engine.BODY for the engine computer, 0 for the others */
        final String computer;
        final int way;
        /** as they go out; back can be two, with a | in between */
        final String on, back;
        /** let go after so many seconds, whatever is asked for */
        final int most;
        /** switched in the car before, by us or by a Tech 2 while we recorded it */
        final boolean tried;
        /** only with an engine that is known to stand, and only in a car that is known to stand: Trial refuses it otherwise */
        final boolean engineOff, standing;
        /** it rests between two, see Rest, and is over the moment the engine runs by itself */
        final boolean starter;

        private Test(String computer, int way, String on, String back, int most, boolean tried, boolean engineOff, boolean standing) {
            this.computer = computer;
            this.way = way;
            this.on = on;
            this.back = back;
            this.most = most;
            this.tried = tried;
            this.engineOff = engineOff;
            this.standing = standing;
            starter = on.equals("7E0 " + STARTER);
        }

        boolean engine() {
            return way != 0;
        }
    }

    static final String FAN = "AE 20 00 00 00 C0 00", FANS = "AE 20 00 00 00 F0 00", FAN_LS6 = "AE 01 00 00 80 80 00 00", FANS_LS6 = "AE 01 00 00 C0 C0 00 00";
    private static final String STARTER = "AE 20 00 00 00 0C 00";
    /** "we are here": the engine computer gives control back about 5 s after the last one (seen on 12/25/2026), and so do the others */
    static final String HERE_CAN = "7E0 3E", HERE = "6C FE F1 3F";
    static final long HERE_MS = 2000L;

    private static final LinkedHashMap<String, Test> ALL = new LinkedHashMap<String, Test>();
    private static final HashSet<String> ON = new HashSet<String>(), OFF = new HashSet<String>();

    /** most: in seconds. flags: t tried, e only with the engine off, s only while the car stands. */
    private static void add(String computer, int way, String b, int most, String flags) {
        String head = way == Engine.CAN ? "7E0 " : "6C " + computer + " F1 ";
        // the same packet with nothing but zeros takes back all of it; where the Tech 2 does that with another packet, that one too
        String none = b.substring(5).replaceAll("[0-9A-F]", "0"), back = head + b.substring(0, 5) + none, gm = "AE " + packet(computer, way, b);
        if (b.startsWith("AE 01 82")) back = JobList.BRAKE_BACK;
        else if (b.startsWith("AE 01 02 02") && computer.equals("86")) back = JobList.TIRES_OFF;
        else if (!b.startsWith(gm)) back += "|" + head + gm + none;
        Test t = new Test(computer, way, head + b, back, most, flags.contains("t"), flags.contains("e"), flags.contains("s"));
        ALL.put(way + " " + computer + " " + b, t);
        ON.add(t.on);
        OFF.addAll(java.util.Arrays.asList(back.split("\\|")));
    }

    /** The packet the Tech 2 gives this back with. */
    private static String packet(String computer, int way, String b) {
        if (way == Engine.CAN) return b.startsWith("AE 18 00 00 20") || b.startsWith("AE 18 00 00 30") ? "10" : b.substring(3, 5);
        if (way == Engine.BODY) return b.startsWith("AE 02 04") ? "01" : b.substring(3, 5);
        return computer.equals("A2") || computer.equals("A3") ? "02" : "01";
    }

    private static void all(String computer, int way, int most, String flags, String... bytes) {
        for (String b : bytes) add(computer, way, b, most, flags);
    }

    static {
        String e = "10";
        int can = Engine.CAN, old = Engine.BODY;
        // 2006 and 2007: the fans, the check engine light
        all(e, can, 30, "t", FAN, FANS);
        all(e, can, 30, "", "AE 20 00 00 00 B0 00", "AE 20 00 00 00 80 00", "AE 20 C0 00 00 00 00", "AE 20 80 00 00 00 00");
        // the A/C relay on and off, skip shift, reverse lockout
        all(e, can, 30, "ts", "AE 20 30 00 00 00 00", "AE 20 00 0C 00 00 00", "AE 20 00 08 00 00 00");
        all(e, can, 30, "s", "AE 20 20 00 00 00 00", "AE 20 00 20 00 00 00", "AE 20 00 30 00 00 00");
        // alternator off, fuel trim learning off, open loop, and a 2007 learns the heaters of its oxygen sensors
        all(e, can, 30, "s", "AE 20 08 00 00 00 00", "AE 18 02 00 00 00 00", "AE 18 20 00 00 00 00", "AE 1E 08 00 00 00 00");
        // the fuel pump: that one stops by itself after 3 s
        add(e, can, "AE 18 00 00 08 00 FF", 3, "tes");
        // the main relay off, which stops the engine; EVAP purge and vent together, which pulls a vacuum on the tank; the throttle half open
        all(e, can, 10, "es", "AE 20 02 00 00 00 00", "AE 18 00 00 A0 80 00", "AE 14 80 80 00 00 00");
        // the starter turns the engine for as long as this is on. The two seconds are ours, the Tech 2 has no end for it
        all(e, can, 2, "es", STARTER, "AE 20 00 00 00 08 00");
        // EVAP vent, purge; the heaters of the oxygen sensors
        all(e, can, 30, "es", "AE 18 00 00 20 00 00", "AE 18 00 00 30 00 00", "AE 18 00 00 80 80 00", "AE 1E 80 FF 00 00 00", "AE 1E 40 00 FF 00 00", "AE 1E 20 00 00 FF 00", "AE 1E 10 00 00 00 FF");
        // fuel trims and learned idle, reset
        all(e, can, 5, "s", "AE 18 04 00 00 00 00", "AE 14 10 00 00 00 00");
        // one cylinder off, 1 to 8 in the order of the Tech 2: its injector does not open, so no fuel goes through unburned
        all(e, can, 10, "s", "AE 18 80 80 00 00 00", "AE 18 80 10 00 00 00", "AE 18 80 01 00 00 00", "AE 18 80 02 00 00 00", "AE 18 80 04 00 00 00", "AE 18 80 08 00 00 00",
                "AE 18 80 20 00 00 00", "AE 18 80 40 00 00 00");

        // 2004 and 2005: nothing of this was ever sent to a car by us. In the same order
        all(e, old, 30, "", FAN_LS6, FANS_LS6, "AE 01 00 00 40 40 00 00", "AE 01 00 00 C0 00 00 00", "AE 01 00 00 40 00 00 00", "AE 01 00 00 80 00 00 00", "AE 01 40 40 00 00 00 00",
                "AE 01 40 00 00 00 00 00", "AE 01 80 80 00 00 00 00", "AE 01 80 00 00 00 00 00");
        all(e, old, 30, "s", "AE 01 00 00 20 20 00 00", "AE 01 00 00 00 00 04 04", "AE 01 00 00 00 00 04 00", "AE 01 00 00 00 00 01 01", "AE 01 00 00 00 00 01 00", "AE 01 02 00 00 00 00 00",
                "AE 01 01 00 00 00 00 00");
        // one cylinder off, 1 to 8: the Tech 2's program for it has the same eight commands for both engines, in the same order
        all(e, old, 10, "s", "AE 02 00 00 E0 00 00 80", "AE 02 00 00 E0 00 00 10", "AE 02 00 00 E0 00 00 01", "AE 02 00 00 E0 00 00 02", "AE 02 00 00 E0 00 00 04", "AE 02 00 00 E0 00 00 08",
                "AE 02 00 00 E0 00 00 20", "AE 02 00 00 E0 00 00 40");
        // the pitch signal to the suspension, the fuel gauge
        all(e, old, 10, "s", "AE 01 00 00 00 00 20 20", "AE 01 00 00 00 00 20 00", "AE 02 40 80 00 00 00 00");
        // the fuel pump: on this one the Tech 2 itself ends it after 2 s
        all(e, old, 2, "es", "AE 01 00 00 04 04 00 00", "AE 01 00 00 04 00 00 00");
        // purge, alone and with the vent: the same message
        add(e, old, "AE 02 04 80 00 00 00 00", 10, "es");
        all(e, old, 30, "es", "AE 01 00 00 08 00 00 00", "AE 01 00 00 08 08 00 00", "AE 01 10 10 00 00 00 00", "AE 01 10 00 00 00 00 00");
        add(e, old, "AE 01 00 00 00 00 00 08", 5, "s");

        // The body's computers. "XX 00" is off while it is still in our hands, where the Tech 2 has that as a button of its own.
        // Dash: horn; high beams, fog, daytime lights, parking lights, hazards, low beams, key lock, control power
        all("40", 0, 2, "ts", "AE 01 01 01 00 00 00 00", "AE 01 01 00 00 00 00 00");
        for (String m : new String[]{"02", "04", "08", "10", "20"}) all("40", 0, 5, "ts", "AE 01 " + m + " " + m + " 00 00 00 00", "AE 01 " + m + " 00 00 00 00 00");
        for (String m : new String[]{"20", "40", "80"}) all("40", 0, 5, "ts", "AE 01 00 00 " + m + " " + m + " 00 00", "AE 01 00 00 " + m + " 00 00 00");
        // dash lights, cigarette lighter
        all("40", 0, 5, "t", "AE 01 00 00 00 00 80 FF", "AE 01 00 00 00 00 80 00", "AE 01 80 80 00 00 00 00", "AE 01 80 00 00 00 00 00");
        // rear: trunk; shifter lock, battery saver, power after key off, motion sensor, reverse and rear fog lights, the two power saving steps
        all("42", 0, 1, "ts", "AE 01 04 04 00 00 00 00", "AE 01 04 00 00 00 00 00");
        for (String m : new String[]{"01", "40", "80"}) all("42", 0, 5, "ts", "AE 01 " + m + " " + m + " 00 00 00 00", "AE 01 " + m + " 00 00 00 00 00");
        for (String m : new String[]{"02", "10", "20"}) all("42", 0, 5, "ts", "AE 01 00 00 " + m + " " + m + " 00 00", "AE 01 00 00 " + m + " 00 00 00");
        for (String m : new String[]{"40", "80"}) all("42", 0, 5, "ts", "AE 02 " + m + " " + m + " 00 00 00 00", "AE 02 " + m + " 00 00 00 00 00");
        // defogger, interior lights
        for (String m : new String[]{"02", "10", "20"}) all("42", 0, 5, "t", "AE 01 " + m + " " + m + " 00 00 00 00", "AE 01 " + m + " 00 00 00 00 00");
        // gauges, and their light
        all("60", 0, 5, "ts", "AE 01 60 60 00 00 00 00", "AE 01 60 00 00 00 00 00");
        add("60", 0, "AE 01 00 00 00 00 A0 FF", 5, "t");
        // seat: memory and exit places, then the motors both ways
        all("A6", 0, 5, "tes", "AE 01 01 01 00 00 00 00", "AE 01 01 02 00 00 00 00", "AE 01 01 03 00 00 00 00", "AE 01 01 04 00 00 00 00", "AE 01 01 00 00 00 00 00");
        for (String m : new String[]{"04", "10", "20", "40", "80"}) all("A6", 0, 5, "tes", "AE 01 00 00 " + m + " F0 00 00", "AE 01 00 00 " + m + " 0F 00 00");
        // climate: its lights, the coolant pump, the blower; the four doors to both ends
        all("99", 0, 5, "t", "AE 02 10 00 00 FF 00 00", "AE 02 10 00 00 00 00 00", "AE 02 20 00 FF 00 00 00", "AE 02 20 00 00 00 00 00", "AE 02 80 80 00 00 00 00", "AE 02 80 00 00 00 00 00",
                "AE 01 06 00 00 00 04 1F");
        all("99", 0, 20, "t", "AE 01 40 00 FF 00 00 00", "AE 01 40 00 00 00 00 00", "AE 01 80 FF 00 00 00 00", "AE 01 80 00 00 00 00 00", "AE 01 10 00 00 00 FF 00", "AE 01 10 00 00 00 00 00",
                "AE 01 20 00 00 FF 00 00", "AE 01 20 00 00 00 00 00");
        // doors: locks, windows, all the way down, the discharge, the switches' lights; and the mirrors of the front ones
        for (String d : new String[]{"A0", "A1", "A2", "A3"}) {
            all(d, 0, 1, "ts", "AE 02 80 80 00 00 00 00", "AE 02 40 40 00 00 00 00");
            all(d, 0, 5, "ts", "AE 02 20 20 00 00 00 00", "AE 02 10 10 00 00 00 00", "AE 02 02 02 00 00 00 00", "AE 02 02 FD 00 00 00 00", "AE 02 00 00 80 80 00 00", "AE 02 00 00 80 7F 00 00");
            all(d, 0, 5, "t", "AE 03 02 02 00 64 00 00", "AE 03 02 FD 00 00 00 00");
            if (d.equals("A2") || d.equals("A3")) continue;
            for (String m : new String[]{"04", "08", "10", "20", "40", "80"}) add(d, 0, "AE 01 " + m + " " + m + " 00 00 00 00", 5, "ts");
            all(d, 0, 5, "t", "AE 01 01 01 00 00 00 00", "AE 01 01 FE 00 00 00 00");
        }
        all("A1", 0, 5, "ts", "AE 01 02 02 00 00 00 00", "AE 01 02 FD 00 00 00 00");
        // factory amplifier (the plain one): chimes, one speaker at a time
        all("81", 0, 5, "", "AE 02 20 20 00 00 80 FF", "AE 02 40 40 40 40 00 00", "AE 02 40 40 80 80 00 00", "AE 02 20 20 00 00 00 00", "AE 02 80 80 40 40 00 00", "AE 02 80 80 80 80 00 00");
        for (String m : new String[]{"01", "02", "04", "08", "10", "20", "40", "80"}) add("81", 0, "AE 01 FF " + m + " 01 00 00 00", 5, "");
        // steering effort: most and least; tire sensors: learning mode, which is LearnJob's
        all("28", 0, 10, "s", "AE 01 82 00 00 00 00 00", "AE 01 82 00 00 FF 00 00");
        add("86", 0, "AE 01 02 02 00 00 00 00", 120, "s");
        // TV antennas, OnStar's two lights
        for (String m : new String[]{"00", "11", "22", "33", "44"}) add("87", 0, "AE 01 88 " + m + " 00 00 00 00", 10, "");
        for (String m : new String[]{"20", "40"}) all("97", 0, 5, "", "AE 01 " + m + " " + m + " 00 00 00 00", "AE 01 " + m + " 00 00 00 00 00");
        // "off while it is still in our hands" is also a part of giving something back, see Trial
        for (String[] t : BookSends.TESTS) if (!t[1].equals("10") && !t[4].isEmpty()) OFF.add("6C " + t[1] + " F1 " + Signals.spaced(t[4]));
    }

    /** The same in the form of a question: "10 AE20000000C000". */
    static Test find(String on, int way) {
        return on == null || on.length() < 5 || on.charAt(2) != ' ' ? null : find(on.substring(0, 2), Signals.spaced(on.substring(3)), way);
    }

    /** computer "10", bytes "AE 20 00 00 00 C0 00" as the Tech 2's tables have them; way is the engine's. null: not on the list. */
    static Test find(String computer, String bytes, int way) {
        return ALL.get(("10".equals(computer) ? way : 0) + " " + computer + " " + bytes);
    }

    static Iterable<Test> all() {
        return ALL.values();
    }

    static boolean isOn(String f) {
        return ON.contains(f);
    }

    static boolean isOff(String f) {
        return OFF.contains(f);
    }

    static boolean isHere(String f) {
        return HERE.equals(f) || HERE_CAN.equals(f) || JobList.isHere(f);
    }
}
