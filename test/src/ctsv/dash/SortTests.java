package ctsv.dash;

import static ctsv.dash.LinkTests.CABLE;
import static ctsv.dash.LinkTests.KIND;
import static ctsv.dash.LinkTests.OLD_BOX;
import static ctsv.dash.LinkTests.car;
import static ctsv.dash.LinkTests.clean;
import static ctsv.dash.LinkTests.ecu;
import static ctsv.dash.Tests.check;
import static ctsv.dash.Tests.same;

import android.os.SystemClock;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeSet;

/** Trouble codes by what matters, "Clear all", and what the warnings page says. */
final class SortTests {
    private SortTests() {
    }

    static void all() {
        FakePrefs p = new FakePrefs();
        ThisCar.load(p);
        ThisCar.choose(2006);
        Tech2.read();
        real();
        everyCode();
        radioOut();
        engine();
        words();
        lastRead();
        tiles();
        for (int kind = 0; kind < 3; kind++) {
            clears(kind);
            refused(kind);
            ends(kind);
            unsure(kind);
        }
        not();
        warnings();
        Codes.forget();
        Car.demo = false;
        Car.moves = false;
    }

    /** The real 2006 of 12/28/2026: 38 codes in 12 of 18 computers. "+" = there now. */
    static final String REAL = "81 | 10 | 28 | 42 | 40 | 60 | 86 B1327 U1016 | 89 U1000+ | 58 B0058 B0059 B0065 B0066 B0092 U1000 U1016 U1040 U1064 | 97 B2476 | 99 B1004 B1327 | A1 B1327 B3832 | A0 B1327 B3832 | A2 B1327"
            + " | A3 B1327 | A4 B1327 | A6 B1327 B1420 B1740 B1826 B1830 B1850+ B1851+ B2365 B2376 U1000 U1064 U1164 U1016 U1096 | C0 B1009 U1016";

    static Map<String, List<Tech2.Trouble>> car38() {
        return of(REAL);
    }

    static Map<String, List<Tech2.Trouble>> of(String said) {
        Map<String, List<Tech2.Trouble>> m = new LinkedHashMap<String, List<Tech2.Trouble>>();
        for (String c : said.split(" \\| ")) {
            String[] w = c.split(" ");
            List<Tech2.Trouble> l = new ArrayList<Tech2.Trouble>();
            for (int i = 1; i < w.length; i++) l.add(new Tech2.Trouble(w[i].substring(0, 5), w[i].endsWith("+")));
            m.put(w[0], l);
        }
        return m;
    }

    private static String lines(List<CodeSort.Line> l) {
        StringBuilder s = new StringBuilder();
        for (CodeSort.Line x : l) s.append(s.length() == 0 ? "" : " / ").append(TroubleWords.title(x)).append(" [").append(TroubleWords.under(x, true)).append("] ").append(x.reason == CodeSort.NONE ? String.join(" ", x.codes) : x.all.size());
        return s.toString();
    }

    private static void real() {
        Map<String, List<Tech2.Trouble>> m = car38();
        // the owner on 12/28: who cares about seat codes. Six of the airbag and the theft system are left to look at, and nothing happens now
        same("his car: happening now, from before, non-critical", "[0, 6, 32]", Arrays.toString(CodeSort.count(m)));
        CodeSort.Groups g = CodeSort.groups(m, true);
        check("the engine has nothing, and nothing is happening now", g.engine.isEmpty() && g.now.isEmpty());
        same("from before", "Right front seat belt tensioner [Airbag] B0058 B0059 / Left front seat belt tensioner [Airbag] B0065 B0066 / Passenger seat sensor [Airbag] B0092"
                + " / Memory of this computer [Anti-theft] B1009", lines(g.before));
        same("non-critical: what is there now first, then what many have, then the parts", "Seat position sensor, lumbar, forward and back [Seats, now] 2 / Satellite radio and OnStar [Now. The factory radio was taken out.] 2"
                + " / Low voltage, in 8 computers [A weak or disconnected battery leaves these.] 8 / Lost communication [Computers missed each other at some time. Not now.] 11"
                + " / Memory was reset, in Climate [GM: this is normal after the battery was disconnected.] 1"
                + " / Seats [Old, comfort only.] 6 / Front windows, one touch up [Driver door and passenger door, one code each] 2", lines(g.quiet));
        same("the seats of before: one line, and all of them in it", "B1420 B1740 B1826 B1830 B2365 B2376", String.join(" ", g.quiet.get(5).codes));
        same("a computer with only one such part keeps its name", "Mirror fold switch [Door switches] 1", lines(CodeSort.groups(of("A4 B1717"), true).quiet));
        same("on the page of the computer itself each one has its line", 3, CodeSort.groups(of("A4 B1717 B3142 B3527"), false).quiet.size());
        same("none is lost", "0 6 32", CodeSort.Groups.codes(g.now) + " " + CodeSort.Groups.codes(g.before) + " " + CodeSort.Groups.codes(g.quiet));
        check("whose car still has the factory radio hears another reason", !TroubleWords.under(g.quiet.get(1), false).contains("taken out"));
        // each of the doors that has the number says which window it means
        same("the window of one door", "Right front window, one touch up", CodeSort.groups(of("A1 B3832"), true).quiet.get(0).title);
        same("and of the other", "Left front window, one touch up", CodeSort.groups(of("A0 B3832"), true).quiet.get(0).title);
    }

    /** Whether a driver has to care: the two sides, by hand, so that a code that changes its side is seen here. */
    private static final String CARES = "B0051 B0065 B0077 B0092 B0100 B0665 B0996 B1015 B1016 B1328 B1372 B1390 B1513 B1514 B2575 B3031 B3055 B3060 B3410 B3420 B3903 B3935 B3976 U0100 U0101 U0107 U0121 U1100 U1300 U1305 U2100 U2102",
            COMFORT = "B0001 B0126 B0157 B0160 B0184 B0409 B1259 B1271 B1336 B1420 B1422 B1586 B1697 B1717 B1740 B1850 B1851 B2376 B2455 B2462 B2476 B2556 B2646 B2732 B2757 B2772 B3064 B3090 B3142 B3157 B3172 B3292 B3397 B3472 B3527 B3832 "
                    + "B3833 C0750 C0765 U1129 U1137 U1153 U1160 U1166 U1500 U1713 U1716 U2153";

    /** All codes that there are words for, in every computer, now and from before. */
    private static void everyCode() {
        int all = 0;
        TreeSet<String> before = new TreeSet<String>(), now = new TreeSet<String>(), everybody = new TreeSet<String>(Arrays.asList("80", "87"));
        for (String[] m : Codes.MODULES) everybody.add(m[0]);
        for (String c : CodeBook.codes()) for (String[] m : Codes.MODULES) {
            all++;
            boolean radio = m[0].equals("89") || m[0].equals("97");
            int is = CodeSort.group(m[0], c, true, everybody), was = CodeSort.group(m[0], c, false, everybody);
            if (radio) {
                check(c + " in " + m[1] + ": always non-critical", is == CodeSort.QUIET && was == CodeSort.QUIET);
                continue;
            }
            if (is == CodeSort.QUIET && was != CodeSort.QUIET) check(c + " in " + m[1] + ": from before it can't matter more than now", false);
            // the computers that matter: which code it is decides, not who says it
            if (!m[0].equals("40")) continue;
            if (is == CodeSort.QUIET) now.add(c);
            if (was == CodeSort.QUIET) before.add(c);
        }
        for (String c : now) check(c + ": a part of the engine is never non-critical", !c.startsWith("P"));
        for (String c : now) if (c.startsWith("C")) check(c + ": of the brakes and the steering only the tire sensors: " + CodeBook.title(c), CodeBook.title(c).endsWith("tire sensor"));
        for (String c : CARES.split(" ")) check(c + ": a driver cares, now and from before: " + CodeBook.title(c), !now.contains(c) && !before.contains(c));
        for (String c : COMFORT.split(" ")) check(c + ": comfort, now and from before: " + CodeBook.title(c), now.contains(c) && before.contains(c));
        same("so many are comfort", 133, now.size());
        TreeSet<String> over = new TreeSet<String>(before);
        over.removeAll(now);
        same("and these are only non-critical when they are over", "[B1004, B1327, U0016, U0040, U0064, U0066, U0088, U0096, U0192, U1000, U1001, U1016, U1040, U1064, U1066, U1088, U1096, U1192, U1254, U1255]", over.toString());
        // what a computer says about itself matters as much as the computer
        for (String c : new String[]{"B1000", "B1007", "B1009", "B1013", "U1000"}) {
            for (String m : new String[]{"10", "28", "58", "60", "40", "42", "C0"}) same(c + " in " + Codes.name(m), CodeSort.NOW, CodeSort.group(m, c, true, everybody));
            for (String m : new String[]{"81", "99", "A6", "A4", "A0", "A3", "86"}) same(c + " in " + Codes.name(m), CodeSort.QUIET, CodeSort.group(m, c, true, everybody));
        }
        // comfort or not: a battery that is empty now leaves him standing, whoever says it
        for (String m : new String[]{"28", "A6", "99", "A0"}) same("low voltage now, " + Codes.name(m), CodeSort.NOW, CodeSort.group(m, "B1327", true, everybody));
        same("the seats miss the engine computer now", CodeSort.NOW, CodeSort.group("A6", "U1016", true, everybody));
        // nobody has words for it: comfort only where there is nothing else
        same("an unknown code", "2 2 1 1", CodeSort.group("A6", "B1999", false, everybody) + " " + CodeSort.group("99", "B1999", true, everybody) + " " + CodeSort.group("A0", "B1999", false, everybody) + " " + CodeSort.group("42", "B1999", false, everybody));
        check("gone through: " + all, all > 30000);
    }

    /** The launcher sits where the factory radio was: nobody hears from it, now and all the time. A part that does answer is another thing. */
    private static void radioOut() {
        String gone = "U1128 U1134 U1135 U1137 U1144 U1151 U0128 U0134 U0135 U0144 U0151";
        for (String c : gone.split(" ")) {
            CodeSort.Groups g = CodeSort.groups(of("10 | 40 " + c + "+"), true);
            check(c + ": there now, and its part is out", g.now.isEmpty() && g.quiet.size() == 1 && TroubleWords.under(g.quiet.get(0), true).equals("Now. The factory radio was taken out."));
            check(c + ": its title says who: " + TroubleWords.title(g.quiet.get(0)), TroubleWords.title(g.quiet.get(0)).equals(CodeBook.title(c)));
            g = CodeSort.groups(of("10 | 80 | 87 | 89 | 97 | 40 " + c + "+"), true);
            check(c + ": its part answers: then nobody says that it is out", g.now.isEmpty() && TroubleWords.under(g.quiet.get(0), false).equals("Dash, now"));
        }
        same("the amplifier: comfort, and not taken out", "Dash, now", TroubleWords.under(CodeSort.groups(of("10 | 40 U1129+"), true).quiet.get(0), true));
        for (String c : new String[]{"U1016", "U1040", "U1000", "U1100", "U1064"}) check(c + ": happening now", CodeSort.groups(of("10 | 40 " + c + "+"), true).now.size() == 1);
        same("several in one line", "Lost communication with parts of the factory radio [Now. The factory radio was taken out.] 3", lines(CodeSort.groups(of("10 | 40 U1128+ U1144+ | 42 U1128+"), true).quiet));
        // the same on the pages of one computer
        put("10 | 40 U1128+");
        same("the tile of the dash", Tech2.QUIET + " 1 non-critical", Tech2.state("40").kind + " " + Tech2.state("40").line);
        Codes.forget();
        // the window that does not know where it is: GM has a way that costs nothing
        String todo = TroubleWords.todo(CodeSort.groups(of("A0 B3832"), true).quiet.get(0));
        check("what to do: " + todo, todo.contains("all the way down, and 3 seconds longer") && todo.contains("all the way up, and 3 seconds longer") && !todo.contains("both"));
        // c13: a door that has other codes as well does not bring them in with the windows
        same("a door with more than its window", "Driver door [Old, comfort only.] 2 / Right front window, one touch up [Passenger door] 1", lines(CodeSort.groups(of("A0 B3832 B3064 | A1 B3832"), true).quiet));
        check("both windows", TroubleWords.todo(CodeSort.groups(of("A0 B3832 | A1 B3832"), true).quiet.get(0)).endsWith("Do that with both windows."));
        same("nothing to do for the others", "", TroubleWords.todo(CodeSort.groups(of("A6 B1850+"), true).quiet.get(0)));
    }

    /** The engine always stands apart, whatever else there is. */
    private static void engine() {
        String said = "28 C0045+ C0281+ | 58 B0065+ | 10 P0128 P0300+ P0455 | 40 B1327 | A6 B1850+";
        CodeSort.Groups g = CodeSort.groups(of(said), true);
        same("the engine: what happens now first", "P0300 P0128 P0455", codes(g.engine));
        same("happening now elsewhere: the brakes, the airbag, and no seats", "C0045 C0281 B0065", codes(g.now));
        check("and nothing is counted twice", g.before.isEmpty() && codes(g.quiet).equals("B1850 B1327"));
        same("its row", "3 codes, 2 old codes, 1 code", TroubleWords.engine(of(said), 1, 2) + ", " + TroubleWords.engine(of(said), 0, 2) + ", " + TroubleWords.engine(of(said), 1, 0));
        same("on the engine's own page it is where the others are", "P0300 / P0128 P0455", codes(CodeSort.groups(of("10 P0300+ P0128 P0455"), false).now) + " / " + codes(CodeSort.groups(of("10 P0300+ P0128 P0455"), false).before));
        // brakes and airbag from before are nothing special, but they are not non-critical
        g = CodeSort.groups(of("58 B0065 | 28 C0045 | 10"), true);
        check("brakes and airbag from before are folded with the others", g.engine.isEmpty() && g.now.isEmpty() && codes(g.before).equals("C0045 B0065") && g.quiet.isEmpty());
        // the same code in two computers is one line
        g = CodeSort.groups(of("99 U1300 | 40 U1300 | 42 U1300 U1301"), true);
        same("one line, three computers", "4 [40, 42, 99]", g.before.get(0).all.size() + " " + g.before.get(0).computers);
        // codes nobody has words for stay apart
        same("two without words are two things", 2, CodeSort.groups(of("40 B1998 B1999"), true).before.size());
    }

    private static String codes(List<CodeSort.Line> l) {
        StringBuilder s = new StringBuilder();
        for (CodeSort.Line x : l) for (String c : x.codes) s.append(s.length() == 0 ? "" : " ").append(c);
        return s.toString();
    }

    private static void words() {
        Map<String, List<Tech2.Trouble>> all = car38(), some = car38();
        same("no codes", "No codes / 18 computers answered", TroubleWords.engine(all, 0, 0) + " / " + TroubleWords.answered(all));
        some.remove("28");
        same("the one that is silent is named", "No codes / No answer: Brakes", TroubleWords.engine(some, 0, 0) + " / " + TroubleWords.answered(some));
        some.remove("97");
        same("two", "No answer: Brakes, OnStar", TroubleWords.answered(some));
        some.remove("10");
        same("the engine did not answer: nobody says that it has none", "No answer / No answer: Brakes, OnStar", TroubleWords.engine(some, 0, 0) + " / " + TroubleWords.answered(some));
        same("only non-critical ones", "Only non-critical", TroubleWords.engine(of("10 U1040"), 0, 0));
        same("read before: nobody says now", "There when it was read", TroubleWords.now(true));
        same("not connected", "Not read yet/" + Same.NO_CAR, String.join("/", TroubleWords.nobody(false, Same.NO_CAR, false)));
        same("the key is off", Sender.KEY_OFF, TroubleWords.nobody(false, Sender.KEY_OFF, true)[1]);
        same("asked, nobody answered", "No computer has answered", TroubleWords.nobody(false, null, true)[0]);
        same("asking", "Asking every computer...", TroubleWords.nobody(true, null, true)[0]);
        CodeSort.Line seats = CodeSort.groups(all, true).quiet.get(0);
        same("two codes of one part: what both say, and then each its own", "It tells the memory seat where the seat is./Its voltage is too low or too high./The motor runs one way, but the signal goes the other way.",
                String.join("/", TroubleWords.shared(TroubleWords.each(seats))));
        same("the sentence under the large one", "It tells the memory seat where the seat is.", TroubleWords.about(seats));
        same("one code: all of it", CodeBook.means("P0128"), TroubleWords.about(CodeSort.groups(of("10 P0128+"), true).engine.get(0)));
        same("nobody has words for it", TroubleWords.UNKNOWN, TroubleWords.about(CodeSort.groups(of("40 B1999+"), true).now.get(0)));
        same("many computers", "5 computers", TroubleWords.where(Arrays.asList("10", "28", "58", "40", "42")));
        same("three", "Engine, brakes and OnStar", TroubleWords.where(Arrays.asList("10", "28", "97")));
        // c7: nobody says that a computer has no codes when it has not answered
        same("all the others have none", "All other computers, No codes", String.join(", ", TroubleWords.others(all)));
        same("some did not answer", "Other computers that answered, No codes", String.join(", ", TroubleWords.others(some)));
        same("none of them did", "All other computers, No answer", String.join(", ", TroubleWords.others(of("10"))));
        // c12: the first code has no explanation, a later one has two sentences
        same("codes with and without an explanation", "[, , A computer waits for a message and does not know from whom. GM: look at the other codes first.]",
                TroubleWords.shared(Arrays.asList(new String[]{"A6", "B1999"}, new String[]{"10", "U1000"})).toString());
        for (String s : new String[]{TroubleWords.UNKNOWN, TroubleWords.nobody(true, null, true)[1]}) check("a whole sentence: " + s, s.endsWith("."));
    }

    /** While they are read again the last list stays, and another car has none. */
    private static void lastRead() {
        Codes.forget();
        World.anew();
        check("nothing yet", CodeSort.read().isEmpty());
        Codes.found.put("10", new ArrayList<String>(Arrays.asList("P0300")));
        Codes.status.put("10P0300", 0x02);
        Codes.readAt = 5;
        Map<String, List<Tech2.Trouble>> m = CodeSort.read();
        check("there", m.get("10").get(0).now && CodeSort.read() == m);
        Codes.reading = true;
        Codes.found.clear();
        check("it reads again: the last ones stay", CodeSort.read() == m);
        Codes.found.put("10", new ArrayList<String>(Arrays.asList("P0300")));
        Codes.reading = false;
        check("the same again: the same list, nothing is put together anew", CodeSort.read() == m);
        Codes.status.put("10P0300", 0x10);
        check("not there now any more: another one", CodeSort.read() != m && !CodeSort.read().get("10").get(0).now);
        // c11: two lists that are not the same and have the same number
        for (String s : new String[]{"B1000 B1001", "B1001 B1000"}) {
            Codes.found.clear();
            Codes.found.put("A0", new ArrayList<String>(Arrays.asList(s.substring(0, 5))));
            Codes.found.put("A2", new ArrayList<String>(Arrays.asList(s.substring(6))));
            same("the codes of now", s, CodeSort.read().get("A0").get(0).code + " " + CodeSort.read().get("A2").get(0).code);
        }
        Codes.found.clear();
        Codes.found.put("10", new ArrayList<String>(Arrays.asList("P0300")));
        Codes.reading = true;
        World.anew();
        check("another car: nothing of the last one", CodeSort.read().isEmpty());
        Codes.reading = false;
        check("and its own when it is through", CodeSort.read().containsKey("10"));
        Codes.forget();
        check("forgotten", CodeSort.read().isEmpty());
    }

    private static void put(String said) {
        Codes.forget();
        for (Map.Entry<String, List<Tech2.Trouble>> e : of(said).entrySet()) {
            List<String> l = new ArrayList<String>();
            for (Tech2.Trouble t : e.getValue()) {
                l.add(t.code);
                Codes.status.put(e.getKey() + t.code, t.now ? 0x02 : 0x10);
            }
            Codes.found.put(e.getKey(), l);
        }
        Codes.readAt = SystemClock.now;
    }

    /** The home page of the Tech 2: what is non-critical is not counted. */
    private static void tiles() {
        put(REAL);
        same("the note", "Engine: no codes. 2 others have old codes", Tech2.all());
        same("the satellite radio", Tech2.QUIET + " 1 non-critical", Tech2.state("89").kind + " " + Tech2.state("89").line);
        same("the seats light nothing", Tech2.QUIET + " 14 non-critical", Tech2.state("A6").kind + " " + Tech2.state("A6").line);
        same("the airbag", Tech2.BEFORE + " 5 old codes", Tech2.state("58").kind + " " + Tech2.state("58").line);
        same("the engine", Tech2.NONE + " No codes", Tech2.state("10").kind + " " + Tech2.state("10").line);
        same("key fobs", Tech2.QUIET + " 2 non-critical", Tech2.state("86").kind + " " + Tech2.state("86").line);
        same("about the satellite radio", "The satellite radio. Its code is non-critical.", Tech2.about("89"));
        put("10 | 28 | 89 U1000+");
        check("nothing but the satellite radio: " + Tech2.all(), Tech2.all().startsWith("Only non-critical codes, ") && Tech2.all().endsWith(" did not answer"));
        put("28 C0045+");
        same("the engine is silent, and that is said", "Engine: no answer. 1 other computer has codes now", Tech2.all());
        put("10 P0455 | 28");
        same("the engine alone", "Engine: 1 old code", Tech2.all());
        Codes.forget();
    }

    // ---------- clear all ----------

    /** All of the car with its codes: what is there now comes back at once when it is cleared. */
    private static final class Whole {
        final Rig r;
        final Map<String, List<Tech2.Trouble>> has = car38();
        /** "7F": says no; "": says nothing; "lost": does it, and its answer gets lost */
        final Map<String, String> instead = new HashMap<String, String>();
        final List<String> cleared = new ArrayList<String>();
        /** they are silent when they are asked for their codes */
        final TreeSet<String> mute = new TreeSet<String>();

        Whole(int kind) {
            r = car(kind);
            Codes.forget();
            World.anew();
            final java.util.function.Consumer<String> before = r.device.module;
            r.device.module = f -> {
                if (before != null) before.accept(f);
                if (f.equals(Codes.READ_ALL)) for (Map.Entry<String, List<Tech2.Trouble>> e : has.entrySet()) {
                    if (mute.contains(e.getKey())) continue;
                    for (Tech2.Trouble t : e.getValue()) r.device.hear("6C F1 " + e.getKey() + " 59 " + bytes(t.code) + (t.now ? " 02" : " 10"));
                    r.device.hear("6C F1 " + e.getKey() + " 59 00 00 FF");
                }
                if (f.matches("6C .. F1 14")) {
                    String c = f.substring(3, 5), how = instead.get(c);
                    cleared.add(c);
                    if (how == null || how.equals("lost")) {
                        List<Tech2.Trouble> left = new ArrayList<Tech2.Trouble>();
                        for (Tech2.Trouble t : has.get(c)) if (t.now) left.add(t);
                        has.put(c, left);
                        if (how == null) r.device.hear("6C F1 " + c + " 54");
                    } else if (!how.isEmpty()) r.device.hear("6C F1 " + c + " 7F 14 00 00 00 11");
                }
            };
            check("read", Codes.readAll());
            until(() -> !Codes.reading, 20000);
        }

        void until(java.util.function.BooleanSupplier b, long most) {
            for (long t = 0; t < most && !b.getAsBoolean(); t += 50) r.run(50, true);
        }

        void end() {
            Car.moves = false;
            r.parked = CarLink.parked = false;
            r.run(4000, true);
        }
    }

    private static String bytes(String code) {
        int hi = "PCBU".indexOf(code.charAt(0)) << 6 | (code.charAt(1) - '0') << 4 | Character.digit(code.charAt(2), 16);
        return String.format("%02X %s", hi, code.substring(3));
    }

    private static final String ORDER = "[58, 99, 97, 89, 86, A6, A4, A0, A1, A2, A3, C0]";

    private static void clears(int kind) {
        String w = KIND[kind] + "clear all: ";
        Whole x = new Whole(kind);
        if (kind != OLD_BOX) ecu(x.r).codes.add("04550010");
        if (kind != OLD_BOX) {
            Codes.readAll();
            x.until(() -> !Codes.reading, 20000);
        }
        Map<String, List<Tech2.Trouble>> found = CodeSort.read();
        same(w + "his codes", kind == OLD_BOX ? "[0, 6, 32]" : "[0, 7, 32]", Arrays.toString(CodeSort.count(found)));
        String[] q = ClearAll.question(found);
        same(w + "the question", kind == OLD_BOX ? "Clear all 38 codes?" : "Clear all 39 codes?", q[0]);
        same(w + "and what it says", "In " + (kind == OLD_BOX ? 12 : 13) + " computers, the non-critical ones too.\nCodes that are really there come back.\n" + Same.PARKED, q[1]);
        same(w + "it begins", "null", "" + ClearAll.start());
        check(w + "not twice", ClearAll.on() && ClearAll.clears() && Codes.taken());
        x.r.run(300, true);
        // a warning about the brakes comes on, or the phone asks for the codes: that is not in between
        int reads = count(x.r, Codes.READ_ALL);
        check(w + "who wants the codes read gets them after it", Codes.readAll() && !Codes.reading);
        x.until(() -> !ClearAll.on(), 60000);
        same(w + "read once more, after all of them, and once: asked as often as ever", true, count(x.r, Codes.READ_ALL) > reads && count(x.r, Codes.READ_ALL) <= reads + 3);
        same(w + "through", ClearAll.DONE + " ", ClearAll.state + " " + ClearAll.ended);
        same(w + "one after the other, the airbag too", ORDER, x.cleared.toString());
        if (kind != OLD_BOX) check(w + "the engine on its own network", ecu(x.r).codes.isEmpty() && ClearAll.took().get(0).equals("10"));
        same(w + "who took it", (kind == OLD_BOX ? "All 12" : "All 13") + " computers took the clear", ClearAll.title());
        same(w + "what is gone", (kind == OLD_BOX ? "35 codes are gone: 6" : "36 codes are gone: 7") + " old and 29 non-critical.", ClearAll.says());
        same(w + "what came back", "3 came straight back, so they are really there", ClearAll.back());
        same(w + "as lines", "B1850 B1851 U1000", codes(CodeSort.groups(ClearAll.left(), false).quiet));
        same(w + "the airbag has none any more", 0, CodeSort.read().get("58").size());
        ClearAll.forget();
        same(w + "seen", ClearAll.IDLE, ClearAll.state);
        x.end();
        clean(w, x.r);
    }

    private static int count(Rig r, String frame) {
        int n = 0;
        for (String f : r.device.onBus) if (f.equals(frame)) n++;
        return n;
    }

    private static void refused(int kind) {
        String w = KIND[kind] + "clear all, not everybody takes it: ";
        Whole x = new Whole(kind);
        x.instead.put("99", "7F");
        x.instead.put("A6", "");
        same(w + "it begins", "null", "" + ClearAll.start());
        // one that took it is silent when all are read again
        x.until(() -> ClearAll.state == ClearAll.WAITS, 60000);
        x.mute.add("C0");
        x.has.get("A0").add(new Tech2.Trouble("U1064", false));
        x.until(() -> !ClearAll.on(), 60000);
        same(w + "all were asked all the same", ORDER, x.cleared.toString());
        same(w + "how many took it", "10 of 12 computers took the clear", ClearAll.title());
        // 38 without climate's 2, the seats' 14, anti-theft's 2 and U1000
        same(w + "only what is really not there any more is gone, and the others are named",
                "19 codes are gone: 5 old and 14 non-critical. Refused: Climate. No answer: Seats. Not read again: Anti-theft.", ClearAll.says());
        same(w + "one is new", "1 came straight back, and 1 is new", ClearAll.back());
        x.end();
        clean(w, x.r);

        // nobody says anything afterwards
        x = new Whole(kind);
        ClearAll.start();
        x.until(() -> ClearAll.state == ClearAll.WAITS, 60000);
        x.mute.addAll(x.has.keySet());
        if (kind != OLD_BOX) ecu(x.r).silent = true;
        x.until(() -> !ClearAll.on(), 60000);
        same(w + "silent afterwards: nothing is said to be gone", "What is left was not read.", ClearAll.says());
        check(w + "and nothing came back: " + ClearAll.back(), ClearAll.after == null && ClearAll.back().isEmpty());
        if (kind != OLD_BOX) ecu(x.r).silent = false;
        x.end();
        clean(w, x.r);
    }

    /** Whatever ends it: nothing more goes out after that. */
    private static void ends(int kind) {
        String[] how = {"it begins to roll", "the key goes off", "the page is left", "another connection", "something else begins", "the plug is pulled"};
        for (int i = 0; i < how.length; i++) {
            String w = KIND[kind] + "clear all, " + how[i] + ": ";
            Whole x = new Whole(kind);
            // the fourth one takes its time
            x.instead.put("89", "");
            same(w + "it begins", "null", "" + ClearAll.start());
            x.until(() -> x.cleared.size() == 4, 20000);
            if (i == 0) Car.moves = true;
            else if (i == 1) x.r.parked = CarLink.parked = true;
            else if (i == 2) ClearAll.stop("the page was left");
            else if (i == 3) World.anew();
            else if (i == 4) CarDo.start(CarDo.LOCK);
            else Sender.disconnected();
            x.r.run(300, true);
            check(w + "over: " + ClearAll.ended, ClearAll.state == ClearAll.DONE && !ClearAll.ended.isEmpty() && Character.isUpperCase(ClearAll.ended.charAt(0)));
            Car.moves = false;
            x.r.parked = CarLink.parked = false;
            if (i < 5) x.r.run(15000, true);
            same(w + "nothing more went out", "[58, 99, 97, 89]", x.cleared.toString());
            same(w + "what is known is said, and no more", "3 of 12 computers took the clear", ClearAll.title());
            check(w + "nothing is said to be gone: " + ClearAll.says(), !ClearAll.says().contains("gone") && ClearAll.says().contains("Sent, result not known: Satellite radio. Not asked: Key fobs and tires, Seats, Door switches and 5 others."));
            if (i == 5) {
                Rig.fresh();
                continue;
            }
            x.end();
            CarDo.stop("over");
            x.r.run(3000, true);
            clean(w, x.r);
        }
    }

    /** c2 to c4 of the outside review: nothing is claimed that nobody has seen. */
    private static void unsure(int kind) {
        String w = KIND[kind] + "clear all, not sure: ";
        // the engine's own list does not come again afterwards: what it had may still be there
        if (kind != OLD_BOX) {
            Whole x = new Whole(kind);
            ecu(x.r).codes.add("04550010");
            Codes.readAll();
            x.until(() -> !Codes.reading, 20000);
            ClearAll.start();
            x.until(() -> ClearAll.state == ClearAll.WAITS, 60000);
            ecu(x.r).silent = true;
            x.until(() -> !ClearAll.on(), 60000);
            same(w + "half of the engine: it is not said to be gone", "35 codes are gone: 6 old and 29 non-critical. " + Tech2.HALF, ClearAll.says());
            check(w + "and the row of the engine says so too", TroubleWords.engine(CodeSort.read(), 0, 0).equals("Not all read"));
            Codes.readAll();
            x.r.run(300, true);
            check(w + "also while they are read again", Codes.reading && TroubleWords.engine(CodeSort.read(), 0, 0).equals("Not all read"));
            ecu(x.r).silent = false;
            x.end();
            clean(w, x.r);
        }
        // the clear was done, and the word about it got lost
        Whole x = new Whole(kind);
        x.instead.put("C0", "lost");
        x.instead.put("99", "");
        ClearAll.start();
        x.until(() -> !ClearAll.on(), 60000);
        same(w + "the answer got lost, and the codes are gone", "11 of 12 computers took the clear", ClearAll.title());
        same(w + "only the other one did not answer", "33 codes are gone: 6 old and 27 non-critical. No answer: Climate.", ClearAll.says());
        for (String how : new String[]{"7F", ""}) {
            for (List<Tech2.Trouble> l : x.has.values()) l.clear();
            x.has.get("28").add(new Tech2.Trouble("C0045", false));
            x.instead.clear();
            x.instead.put("28", how);
            Codes.readAll();
            x.until(() -> !Codes.reading, 20000);
            ClearAll.start();
            x.until(() -> !ClearAll.on(), 60000);
            same(w + "one, and it still has its code", how.isEmpty() ? "Brakes did not confirm the clear/No code is gone. No answer: Brakes." : "Brakes did not take the clear/No code is gone. Refused: Brakes.", ClearAll.title() + "/" + ClearAll.says());
        }
        // two of them can't be told, and nobody can say why
        x.instead.clear();
        x.has.put("F5", new ArrayList<Tech2.Trouble>(Arrays.asList(new Tech2.Trouble("C0045", false))));
        x.has.put("F6", new ArrayList<Tech2.Trouble>(Arrays.asList(new Tech2.Trouble("C0045", false))));
        Codes.readAll();
        x.until(() -> !Codes.reading, 20000);
        ClearAll.start();
        x.until(() -> !ClearAll.on(), 60000);
        same(w + "two could not be told: it comes to its end", "false/1 of 3 computers took the clear/1 code is gone: 1 old. Not asked: Module F5, Module F6.", ClearAll.on() + "/" + ClearAll.title() + "/" + ClearAll.says());
        ClearAll.stop("over");
        x.end();
        clean(w, x.r);
    }

    /** When it does not begin, and why. */
    private static void not() {
        String w = "clear all, not now: ";
        Whole x = new Whole(CABLE);
        Car.demo = true;
        same(w + "demo data", "Demo data is on: nothing goes to the car.", ClearAll.start());
        Car.demo = false;
        Car.moves = true;
        same(w + "it moves", Same.PARKED, ClearAll.start());
        Car.moves = false;
        x.r.parked = CarLink.parked = true;
        same(w + "the key", Sender.sendNot(), ClearAll.start());
        x.r.parked = CarLink.parked = false;
        // a warning came, and two seconds later the codes are read for it: not into any of this
        check(w + "nothing is in the way of a read", !Codes.taken());
        Codes.clear("40");
        check(w + "a clear that has no answer yet is", Codes.taken());
        x.r.run(4000, true);
        check(w + "until it is over: " + Codes.cleared, !Codes.taken());
        x.cleared.clear();
        Codes.readAll();
        check(w + "they are being read: " + ClearAll.not(), ClearAll.start().startsWith("The codes are being read"));
        x.until(() -> !Codes.reading, 20000);
        Trial.start("40 AE01080800000000", 20);
        x.r.run(1500, true);
        if (Trial.on()) check(w + "a test is on: " + ClearAll.not(), ClearAll.start().startsWith("Something else") && Codes.taken());
        else check(w + "a test is on", false);
        Trial.stop("over");
        x.r.run(3000, true);
        Job j = Job.begin(new BleedJob());
        check(w + "a job: " + ClearAll.not(), !Job.busy() || ClearAll.start().startsWith("Something else"));
        check(w + "the job was there", Job.busy() && Codes.taken());
        j.stop("over");
        x.r.run(4000, true);
        check(w + "and all of it is over", !Codes.taken());
        same(w + "nothing was sent for any of that", "[]", x.cleared.toString());
        for (List<Tech2.Trouble> l : x.has.values()) l.clear();
        Codes.readAll();
        x.until(() -> !Codes.reading, 20000);
        same(w + "no codes", "No codes to clear.", ClearAll.start());
        // only the airbag has some
        x.has.get("58").add(new Tech2.Trouble("B0065", false));
        Codes.readAll();
        x.until(() -> !Codes.reading, 20000);
        same(w + "only the airbag has some: the question", "Clear 1 code?/In Airbag.\nCodes that are really there come back.\n" + Same.PARKED, String.join("/", ClearAll.question(CodeSort.read())));
        same(w + "and it is told", "null", "" + ClearAll.start());
        x.until(() -> !ClearAll.on(), 30000);
        same(w + "it took it", "Airbag took the clear/1 code is gone: 1 old.", ClearAll.title() + "/" + ClearAll.says());
        ClearAll.forget();
        // one computer alone
        x.has.get("28").add(new Tech2.Trouble("C0045", false));
        Codes.readAll();
        x.until(() -> !Codes.reading, 20000);
        same(w + "one code: the question", "Clear 1 code?/In Brakes.\nCodes that are really there come back.\n" + Same.PARKED, String.join("/", ClearAll.question(CodeSort.read())));
        same(w + "one computer", "null", "" + ClearAll.start());
        x.until(() -> !ClearAll.on(), 30000);
        same(w + "took it", "Brakes took the clear/1 code is gone: 1 old.", ClearAll.title() + "/" + ClearAll.says());
        x.end();
        clean(w, x.r);
    }

    // ---------- the warnings page ----------

    /** The times of the warnings are kept by the clock that only runs on: this moment on it. */
    private static long ran(long wall) {
        return wall - Today.now() + android.os.SystemClock.elapsedRealtime();
    }

    private static Warn.Entry warning(String text, int kind, String from, String to) {
        Warn.Entry e = new Warn.Entry();
        e.text = text;
        e.kind = kind;
        try {
            java.text.SimpleDateFormat f = new java.text.SimpleDateFormat("yyyy-MM-dd HH:mm:ss", java.util.Locale.US);
            e.since = ran(f.parse("2027-01-0" + from).getTime());
            e.until = to == null ? 0 : ran(f.parse("2027-01-0" + to).getTime());
        } catch (java.text.ParseException x) {
            throw new IllegalStateException(x);
        }
        return e;
    }

    private static void warnings() {
        Warn.Entry red = warning("BATTERY NOT CHARGING", Warn.RED, "2 16:12:00", null), storm = warning("Storm", Warn.RED, "2 16:00:00", null), fuel = warning("FUEL LEVEL LOW", Warn.AMBER, "2 16:12:05", null),
                low = warning(Warn.WASHER, Warn.MINOR, "2 15:00:00", null);
        storm.key = "w";
        storm.detail = "until 5 PM";
        red.detail = "11.8 V";
        List<Warn.Entry> on = WarnRows.on(Arrays.asList(storm, low, fuel, red), WarnRows.CAR);
        same("the worst first, and only what is wrong with the car", "2 BATTERY NOT CHARGING, FUEL LEVEL LOW", on.size() + " " + on.get(0).text + ", " + on.get(1).text);
        same("since when", "11.8 V, on since 4:12 PM/Until 5 PM, on since 4:00 PM/On since 4:12 PM", WarnRows.since(red) + "/" + WarnRows.since(storm) + "/" + WarnRows.since(fuel));
        fuel.detail = "was on at 4:12 pm";
        same("kept over a lost connection", "Was on at 4:12 PM", WarnRows.since(fuel));
        // his car on 12/28: the newest first
        List<Warn.Entry> over = new ArrayList<Warn.Entry>(Arrays.asList(warning("FUEL LEVEL LOW", Warn.AMBER, "2 16:12:30", "2 16:12:50"), warning("FUEL LEVEL LOW", Warn.AMBER, "2 16:12:05", "2 16:12:20"),
                warning(Warn.AIR_BAG, Warn.AMBER, "2 15:58:00", "2 16:12:00"), warning("FUEL LEVEL LOW", Warn.AMBER, "2 16:05:00", "2 16:05:30"), warning(Warn.AIR_BAG, Warn.AMBER, "2 15:46:00", "2 15:49:00")));
        long now = Warn.wall(warning("", 0, "2 16:21:00", null).since);
        same("one line for each message, what is broken first", "SERVICE AIR BAG 2 times, 3:58 to 4:12 PM, and 3:46 to 3:49 PM / FUEL LEVEL LOW 3 times, Twice at 4:12 PM, once at 4:05 PM", gone(over, now));
        same("today", "Earlier today", WarnRows.title(over, now));
        same("the next day that is not today", "Earlier", WarnRows.title(over, now + 86400000L));
        check("and the day stands there: " + gone(over, now + 86400000L), gone(over, now + 86400000L).startsWith("SERVICE AIR BAG 2 times, Jan 2, 3:58 to 4:12 PM"));
        same("before and after noon", "SERVICE ABS 1 time, 11:58 AM to 12:12 PM", gone(Arrays.asList(warning(Warn.ABS, Warn.AMBER, "2 11:58:00", "2 12:12:00")), now));
        same("once", "SERVICE ABS 1 time, At 4:12 PM", gone(Arrays.asList(warning(Warn.ABS, Warn.AMBER, "2 16:12:00", "2 16:12:10")), now));
        same("twice, short", "SERVICE ABS 2 times, At 4:12 PM and 4:10 PM", gone(Arrays.asList(warning(Warn.ABS, Warn.AMBER, "2 16:12:00", "2 16:12:10"), warning(Warn.ABS, Warn.AMBER, "2 16:10:00", "2 16:10:10")), now));
        List<Warn.Entry> many = new ArrayList<Warn.Entry>();
        for (int i = 0; i < 9; i++) many.add(warning(Warn.ABS, Warn.AMBER, "2 1" + i + ":00:00", "2 1" + i + ":10:00"));
        same("many", "SERVICE ABS 9 times, 10:00 to 10:10 AM, 11:00 to 11:10 AM, and more", gone(many, now));
    }

    private static String gone(List<Warn.Entry> l, long now) {
        StringBuilder s = new StringBuilder();
        for (WarnRows.Gone g : WarnRows.gone(l, now)) s.append(s.length() == 0 ? "" : " / ").append(g.text).append(' ').append(WarnRows.times(g.times)).append(", ").append(g.when);
        return s.toString();
    }
}
