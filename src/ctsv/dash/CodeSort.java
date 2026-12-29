package ctsv.dash;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Which trouble codes somebody has to look at. The question is whether a driver has to care: can it leave him standing, does it steer, brake,
 * charge, cool or shift, is it an airbag or the theft system that can stop the start, are the outside lights dead. Comfort is non-critical,
 * also when it happens now, and so is what a weak battery leaves behind. In doubt a code is important. Every code of the two lists was gone
 * through for that, by what GM's service manual says about it. No Android in here.
 */
final class CodeSort {
    private CodeSort() {
    }

    static final int NOW = 0, BEFORE = 1, QUIET = 2;

    /** why one is non-critical, in the order in which they stand there; NONE: it is not */
    static final int NONE = 0, VOLTS = 1, CONTACT = 2, OUT = 3, RADIO = 4, MEMORY = 5, COMFORT = 6;

    static final String ENGINE = CodeBook.ENGINE, AIR_BAG = "58", SATELLITE = "89", ONSTAR = "97";
    /**
     * GM on B1327: under 9 volts for 1.2 seconds, not while the engine is started; the dash module then tells all the others. The other codes
     * for low voltage are set while the car is driven or the engine runs, and that is the alternator: they are not in here.
     */
    private static final Set<String> LOW = set("B1327");
    /** GM: it is normal when the battery was disconnected, and from before it does nothing to the computer. */
    private static final Set<String> RESET = set("B1004");
    /**
     * Five seconds without a word on the wire that most computers share. Not in here: U0107, the throttle module of the engine; the fast
     * network of the engine and the transmission, for which the manual has no page; and the codes for the wire itself.
     */
    private static final Set<String> SILENT = set("U0016 U0040 U0064 U0066 U0088 U0096 U0128 U0129 U0134 U0135 U0144 U0151 U0153 U0160 U0161 U0162 U0163 U0164 U0166 U0192 "
            + "U1000 U1001 U1016 U1040 U1064 U1066 U1088 U1096 U1128 U1129 U1134 U1135 U1137 U1144 U1151 U1153 U1160 U1161 U1162 U1163 U1164 U1166 U1192 U1254 U1255");

    /**
     * No word from a part of the factory radio, and the computer that part is. This launcher sits where the radio was, so every car has these
     * all the time. The phone and the TV antenna went with it. Not the amplifier: without that one there is no music.
     */
    private static final String[][] PARTS = {{"U1128 U0128 U1135 U0135 U1144 U0144", Tech2.RADIO}, {"U1134 U0134", "87"}, {"U1137", SATELLITE}, {"U1151 U0151", ONSTAR}};

    private static Set<String> set(String codes) {
        return new HashSet<String>(Arrays.asList(codes.split(" ")));
    }

    /** Parts of comfort, whoever says so: heater and A/C, mirrors, seats, phone and GPS, dimmer, trunk switch, memory buttons, locks, windows, tire sensors. */
    private static final Set<String> COMFORTS = set("B0001 B0126 B0130 B0157 B0160 B0162 B0164 B0184 B0189 B0409 B0414 B0419 B0424 B1259 B1271 B1336 B1420 B1422 "
            + "B1586 B1591 B1697 B1702 B1707 B1712 B1717 "
            + "B1735 B1740 B1745 B1750 B1755 B1760 B1815 B1820 B1825 B1826 B1830 B1835 B1840 B1845 B1850 B1851 B1860 B1861 B2355 B2356 B2365 B2366 B2375 B2376 "
            + "B2455 B2462 B2470 B2476 B2482 B2483 B2484 B2556 B2646 B2732 B2757 B2762 B2767 B2772 "
            + "B3064 B3069 B3090 B3142 B3147 B3152 B3157 B3172 B3177 B3182 B3187 B3192 B3197 B3282 B3287 B3292 B3377 B3382 B3387 B3392 B3397 B3452 B3457 B3462 B3467 B3472 B3477 B3482 B3517 B3522 B3527 "
            + "B3832 B3833 C0750 C0755 C0760 C0765 U1500 U1713 U1714 U1715 U1716 U2153 "
            // no word from the radio and its parts, the amplifier, the climate control, a door, the seats
            + "U0128 U0129 U0134 U0135 U0144 U0151 U0153 U0160 U0161 U0162 U0163 U0164 U0166 U1128 U1129 U1134 U1135 U1137 U1144 U1151 U1153 U1160 U1161 U1162 U1163 U1164 U1166");
    /** What a computer says about itself, or that it misses somebody without knowing whom: that matters as much as the computer does. */
    private static final Set<String> ITSELF = set("B1000 B1001 B1004 B1007 B1009 B1013 B1014 U1000 U1001 U1254 U1255");
    /**
     * Computers that only have to do with comfort: amplifier, climate, seats, door switches, the factory radio and its antenna; and those that
     * have more than that, the doors and the one for key fobs and tires. A code nobody has words for counts as comfort only in the first ones.
     */
    private static final Set<String> ONLY = set("81 99 A6 A4 80 87"), ALSO = set("A0 A1 A2 A3 86");

    /** there: the computers that have answered. Who is among them is in the car, and who is not when others are is not. */
    static int reason(String computer, String code, boolean now, Set<String> there) {
        if (computer.equals(SATELLITE) || computer.equals(ONSTAR)) return RADIO;
        if (!now) {
            int over = LOW.contains(code) ? VOLTS : SILENT.contains(code) ? CONTACT : RESET.contains(code) ? MEMORY : NONE;
            if (over != NONE) return over;
        } else if (!there.isEmpty()) for (String[] p : PARTS) if (p[0].contains(code) && !there.contains(p[1])) return OUT;
        if (COMFORTS.contains(code)) return COMFORT;
        boolean only = ONLY.contains(computer);
        if (ITSELF.contains(code)) return only || ALSO.contains(computer) ? COMFORT : NONE;
        // what it says about the battery, the wire of the whole car or another computer is not about itself
        return only && code.startsWith("B") && !CodeBook.known(code) ? COMFORT : NONE;
    }

    static int group(String computer, String code, boolean now, Set<String> there) {
        return reason(computer, code, now, there) != NONE ? QUIET : now ? NOW : BEFORE;
    }

    /** One line of a page: one thing that is wrong, with all codes that say so, and every computer that has them. */
    static final class Line {
        final int group, reason;
        /** the part, or for the non-critical ones what they have in common */
        final String title;
        /** each one once, in the order in which they stand there */
        final List<String> codes = new ArrayList<String>(), computers = new ArrayList<String>();
        /** {computer, code}: as many as the car has */
        final List<String[]> all = new ArrayList<String[]>();
        /** one of them is there now */
        boolean now;
        /** several parts of comfort of one computer, from before: nobody has to read each of them */
        boolean whole;

        Line(int group, int reason, String title) {
            this.group = group;
            this.reason = reason;
            this.title = title;
        }

        void add(String computer, String code) {
            all.add(new String[]{computer, code});
            if (!codes.contains(code)) codes.add(code);
            if (!computers.contains(computer)) computers.add(computer);
        }

        private void add(Line l) {
            now |= l.now;
            for (String[] c : l.all) add(c[0], c[1]);
        }
    }

    /** The codes of a car or of one computer as a page shows them. */
    static final class Groups {
        /** engine: all that is important there, when it stands apart, first what happens now */
        final List<Line> engine = new ArrayList<Line>(), now = new ArrayList<Line>(), before = new ArrayList<Line>(), quiet = new ArrayList<Line>();

        static int codes(List<Line> l) {
            int n = 0;
            for (Line x : l) n += x.all.size();
            return n;
        }
    }

    /** As everywhere: the engine first, then the brakes, the airbag and the others. */
    static int rank(String computer) {
        for (int i = 0; i < Codes.MODULES.length; i++) if (Codes.MODULES[i][0].equals(computer)) return i;
        return Codes.MODULES.length;
    }

    /** apart: the engine is not among the others. */
    static Groups groups(Map<String, List<Tech2.Trouble>> found, boolean apart) {
        return groups(found, apart, found.keySet());
    }

    /** Only some of the computers; there: all that have answered. */
    static Groups groups(Map<String, List<Tech2.Trouble>> found, boolean apart, Set<String> there) {
        Groups g = new Groups();
        for (String computer : order(found.keySet())) {
            // two codes of one part of the same computer are one thing
            List<Line> own = new ArrayList<Line>();
            for (Tech2.Trouble t : ordered(found.get(computer))) {
                int reason = reason(computer, t.code, t.now, there), group = group(computer, t.code, t.now, there);
                String title = named(reason) ? title(computer, t.code) : "";
                Line to = null;
                for (Line l : own) if (l.group == group && l.reason == reason && l.title.equals(title) && !title.equals(CodeBook.NO_WORDS) && (l.now == t.now || !named(reason))) to = l;
                if (to == null) own.add(to = new Line(group, reason, title));
                to.now |= t.now;
                to.add(computer, t.code);
            }
            if (apart) own = folded(computer, own);
            for (Line l : own) join(l.group != QUIET && apart && computer.equals(ENGINE) ? g.engine : l.group == NOW ? g.now : l.group == BEFORE ? g.before : g.quiet, l);
        }
        Collections.sort(g.engine, new java.util.Comparator<Line>() {
            @Override
            public int compare(Line a, Line b) {
                return a.group - b.group;
            }
        });
        Collections.sort(g.quiet, new java.util.Comparator<Line>() {
            @Override
            public int compare(Line a, Line b) {
                // what is there now first, then what many computers have, and the single parts of before at the end
                return a.now != b.now ? a.now ? -1 : 1 : a.now ? rest(a) - rest(b) : a.reason - b.reason;
            }

            private int rest(Line l) {
                return l.reason == COMFORT ? 0 : l.reason;
            }
        });
        return g;
    }

    /** What a computer had of comfort before is one line with its name. A single part keeps its own, and so does what is there now. */
    private static List<Line> folded(String computer, List<Line> own) {
        Line all = new Line(QUIET, COMFORT, Codes.name(computer));
        List<Line> out = new ArrayList<Line>();
        int parts = 0;
        for (Line l : own) if (l.reason == COMFORT && !l.now) {
            all.add(l);
            parts++;
        } else out.add(l);
        if (parts < 2) return own;
        all.whole = true;
        out.add(all);
        return out;
    }

    /** It is one part, with a name of its own; the others are what many computers have for the same reason. */
    static boolean named(int reason) {
        return reason == NONE || reason == COMFORT;
    }

    private static final String WINDOW = "B3832", BOTH = "Front windows, one touch up";

    /** The part. GM has one number for the window of both front doors: the door that says it is the one it is about. */
    static String title(String computer, String code) {
        return code.equals(WINDOW) && computer.equals("A1") ? CodeBook.title("B3833", computer) : CodeBook.title(code, computer);
    }

    /** The same code in another computer is the same thing once more, and what is non-critical for the same reason is one line. */
    private static void join(List<Line> all, Line l) {
        for (int i = 0; i < all.size(); i++) {
            Line x = all.get(i);
            // only the windows: a door with other codes as well has a line of its own
            boolean window = window(x) && window(l);
            if (x.group != l.group || x.reason != l.reason) continue;
            if (named(l.reason) && (x.now != l.now || !(window || x.title.equals(l.title)) || Collections.disjoint(x.codes, l.codes))) continue;
            if (window && !x.title.equals(l.title)) {
                Line both = new Line(x.group, x.reason, BOTH);
                both.now = x.now;
                both.add(x);
                all.set(i, x = both);
            }
            x.add(l);
            return;
        }
        all.add(l);
    }

    private static boolean window(Line l) {
        return !l.whole && l.codes.size() == 1 && l.codes.contains(WINDOW);
    }

    /** What only points at another code stands behind those that name a part. */
    private static List<Tech2.Trouble> ordered(List<Tech2.Trouble> l) {
        List<Tech2.Trouble> out = new ArrayList<Tech2.Trouble>();
        for (int pass = 0; pass < 2; pass++) for (Tech2.Trouble t : l) if (Brakes.points(t.code) == (pass == 1)) out.add(t);
        return out;
    }

    /** As they stand everywhere, see rank(). */
    static List<String> order(Set<String> computers) {
        List<String> l = new ArrayList<String>(computers);
        Collections.sort(l, new java.util.Comparator<String>() {
            @Override
            public int compare(String a, String b) {
                int d = rank(a) - rank(b);
                return d != 0 ? d : a.compareTo(b);
            }
        });
        return l;
    }

    /** How many codes there are in each of the three groups. */
    static int[] count(Map<String, List<Tech2.Trouble>> found) {
        int[] n = new int[3];
        for (Map.Entry<String, List<Tech2.Trouble>> e : found.entrySet()) for (Tech2.Trouble t : e.getValue()) n[group(e.getKey(), t.code, t.now, found.keySet())]++;
        return n;
    }

    // ---------- what they said last ----------

    private static Map<String, List<Tech2.Trouble>> last = new LinkedHashMap<String, List<Tech2.Trouble>>();
    /** what it was made of, itself and not a number for it: two lists can have the same one. null = demo data */
    private static Map<String, List<String>> lastFound = new LinkedHashMap<String, List<String>>();
    private static Map<String, Integer> lastStatus = new LinkedHashMap<String, Integer>();
    private static int lastWorld;
    private static boolean lastWhole = true, lastHalf;

    /** The engine's own list was not all read when they were through, see Tech2.half(). */
    static boolean half(String computer) {
        read();
        return lastHalf && computer.equals(ENGINE);
    }

    /**
     * What every computer that answered has, as it was when they were through: while they are asked again that stays, so that no page is empty
     * for three seconds. The same list as long as nothing in it is another one. Main thread.
     */
    static Map<String, List<Tech2.Trouble>> read() {
        boolean demo = Car.demoNow(), reads = Codes.reading && !demo;
        int world = World.now();
        boolean half = Tech2.half(ENGINE), same = demo ? lastFound == null : Codes.found.equals(lastFound) && Codes.status.equals(lastStatus) && half == lastHalf;
        if (world == lastWorld && (reads || lastWhole && same)) return last;
        LinkedHashMap<String, List<Tech2.Trouble>> m = new LinkedHashMap<String, List<Tech2.Trouble>>();
        if (!reads) for (String c : computers(demo)) {
            List<Tech2.Trouble> l = Tech2.codes(c);
            if (l != null) m.put(c, l);
        }
        last = m;
        lastHalf = half;
        lastFound = demo ? null : new LinkedHashMap<String, List<String>>();
        lastStatus = new LinkedHashMap<String, Integer>(Codes.status);
        if (!demo) for (Map.Entry<String, List<String>> e : Codes.found.entrySet()) lastFound.put(e.getKey(), new ArrayList<String>(e.getValue()));
        lastWorld = world;
        lastWhole = !reads;
        return m;
    }

    private static Iterable<String> computers(boolean demo) {
        if (!demo) return new ArrayList<String>(Codes.found.keySet());
        List<String> l = new ArrayList<String>();
        for (String[] m : Codes.MODULES) l.add(m[0]);
        return l;
    }
}
