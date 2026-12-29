package ctsv.dash;

import android.os.Handler;
import android.os.SystemClock;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Troubleshooting, the codes of one computer, "Clear all" and the warnings as somebody uses them. */
final class CodeScreenTests {
    private CodeScreenTests() {
    }

    static void all() {
        part("his car", CodeScreenTests::his);
        part("no codes", CodeScreenTests::none);
        part("one now", CodeScreenTests::one);
        part("five now", CodeScreenTests::five);
        part("a computer that is silent", CodeScreenTests::silent);
        part("what the engine had before", CodeScreenTests::engine);
        part("clear all", CodeScreenTests::clear);
        part("nobody to ask", CodeScreenTests::nobody);
        part("read again", CodeScreenTests::again);
        part("one computer", CodeScreenTests::computer);
        part("what is told", CodeScreenTests::told);
        part("every code", CodeScreenTests::every);
        part("the warnings", CodeScreenTests::warnings);
        part("fingers", CodeScreenTests::fingers);
        Car.demo = true;
    }

    private static void part(String name, Runnable p) {
        SystemClock.now += 600000;
        Handler.clear();
        // what was posted is gone, so the asking has to begin anew
        try {
            java.lang.reflect.Field f = Asks.class.getDeclaredField("looking");
            f.setAccessible(true);
            f.set(null, false);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
        Car.demo = false;
        ThisCar.load(new FakePrefs());
        ThisCar.choose(2006);
        Tech2.read();
        Codes.forget();
        World.anew();
        ClearAll.state = ClearAll.IDLE;
        CarLink.open = true;
        // somebody hears it
        Rig.carAt = SystemClock.now + 100000000L;
        try {
            p.run();
        } catch (Throwable e) {
            check(name + ": " + e, false);
            for (int i = 0; i < Math.min(6, e.getStackTrace().length); i++) System.out.println("      " + e.getStackTrace()[i]);
        }
        Codes.forget();
        ClearAll.state = ClearAll.IDLE;
        CarLink.startVolts = Float.NaN;
        Rig.carAt = 0;
        Warn.active.clear();
        Warn.cleared.clear();
    }

    private static void check(String what, boolean ok) {
        ScreenTests.check("codes, " + what, ok);
    }

    /** "10 P0300+ P0128 | 28": what they say, and when they are through. */
    private static void put(String said) {
        Codes.found.clear();
        Codes.status.clear();
        for (String c : said.split(" \\| ")) {
            String[] w = c.split(" ");
            List<String> l = new ArrayList<String>();
            for (int i = 1; i < w.length; i++) {
                l.add(w[i].substring(0, 5));
                Codes.status.put(w[0] + w[i].substring(0, 5), w[i].endsWith("+") ? 0x02 : 0x10);
            }
            Codes.found.put(w[0], l);
        }
        Codes.readAt = SystemClock.now;
        Codes.reading = false;
    }

    /** The real 2006 of 12/28/2026, see SortTests. */
    private static final String HIS = "81 | 10 | 28 | 42 | 40 | 60 | 86 B1327 U1016 | 89 U1000+ | 58 B0058 B0059 B0065 B0066 B0092 U1000 U1016 U1040 U1064 | 97 B2476 | 99 B1004 B1327 | A1 B1327 B3832 | A0 B1327 B3832"
            + " | A2 B1327 | A3 B1327 | A4 B1327 | A6 B1327 B1420 B1740 B1826 B1830 B1850+ B1851+ B2365 B2376 U1000 U1064 U1164 U1016 U1096 | C0 B1009 U1016";
    private static final String ALL = "10 | 28 | 58 | 60 | 40 | 42 | 99 | 97 | 89 | 81 | 86 | A6 | A4 | A0 | A1 | A2 | A3 | C0";

    /** One computer of ALL says something else. */
    private static String but(String... said) {
        String s = ALL;
        for (String c : said) s = s.replace(c.substring(0, 2) + (s.endsWith(c.substring(0, 2)) ? "" : " |"), c + (s.endsWith(c.substring(0, 2)) ? "" : " |"));
        return s;
    }

    private static Screen open(String said) {
        Screen s = new Screen(new FakePrefs());
        s.a.trouble.open(s.a.home);
        // nobody can be asked here: what was read a moment later counts
        SystemClock.now += 10;
        put(said);
        s.run(1200);
        return s;
    }

    private static boolean says(Screen s, String... what) {
        String all = s.says();
        for (String w : what) if (!all.contains(w)) return false;
        return true;
    }

    /** Where this stands now, from the top of the glass, or -1: it can't be seen. */
    private static double y(Screen s, String what) {
        for (Object[] t : s.texts()) if (t[0].equals(what) && (Float) t[7] > 0.02f) return ((Double) t[2] - Ui.oy) / Ui.s;
        return -1;
    }

    private static double size(Screen s, String what) {
        for (Object[] t : s.texts()) if (t[0].equals(what)) return (Float) t[4] / Ui.s;
        return -1;
    }

    /** Nothing is cut off, nothing is off the glass, and nothing lies over something else. */
    private static void whole(Screen s, String what) {
        String all = s.says();
        check(what + ": nothing is cut: " + all, !all.contains("…"));
        for (Object[] t : s.texts()) {
            double left = (Double) t[1], right = left + (Double) t[3];
            if ((Float) t[7] > 0.02f && (left < -1 || right > Ui.W + 1)) check(what + ": off the glass: " + t[0], false);
        }
        Tech2ScreenTests.apart(s, what);
    }

    private static void his() {
        Car.batteryV = 12.5f;
        CarLink.startVolts = 9.4f;
        CarLink.startVoltsAt = System.currentTimeMillis();
        Screen s = open(HIS);
        check("the engine first, and it has nothing: " + s.says(), says(s, "Engine", "No codes", "Old", "6 codes", "Non-critical", "32 codes") && !says(s, "Happening now"));
        check("in that order", y(s, "Engine") > 84 && y(s, "Engine") < 140 && y(s, "Engine") < y(s, "Old") && y(s, "Old") < y(s, "Non-critical") && y(s, "Non-critical") < y(s, "18 computers answered"));
        check("seats are nothing to care about, and the groups are closed", !says(s, "Seat") && !says(s, "Low voltage") && !says(s, "seat belt"));
        check("who has answered, and the battery, quiet and at the end", says(s, "18 computers answered", "Battery 12.5 V, lowest 9.4 V while starting") && size(s, "18 computers answered") <= 20 && y(s, "18 computers answered") < 516);
        for (String gone : new String[]{"Look at this first", "NO CODES", "Tap again", "Clear codes"}) check("not any more: " + gone, !says(s, gone));
        check("both buttons", says(s, "Read again", "Clear all"));
        whole(s, "his car");
        s.shot("trouble-his");
        // non-critical
        s.tap(400, y(s, "Non-critical"));
        check("opened: " + s.says(), says(s, "Seat position sensor, lumbar, forward and back", "Seats, now", "B1850", "B1851", "Satellite radio and OnStar", "Now. The factory radio was taken out.", "Low voltage, in 8 computers", "8 codes"));
        check("what is there now stands first", y(s, "Non-critical") < y(s, "Seats, now") && y(s, "Seats, now") < y(s, "Low voltage, in 8 computers"));
        whole(s, "non-critical");
        s.shot("trouble-quiet");
        s.tap(400, y(s, "Low voltage, in 8 computers"));
        check("one of them: " + s.says(), says(s, "Non-critical", "B1327", "GM calls it: Device Power Circuit Low", "In: Climate, Key fobs and tires, Seats, Door switches") && !says(s, "Clear"));
        whole(s, "low voltage");
        s.a.onBack();
        s.run(700);
        check("back: it is still open, and stands where it stood", says(s, "Low voltage, in 8 computers", "Seats, now"));
        s.tap(400, y(s, "Seats, now"));
        check("the seats: " + s.says(), says(s, "Seats", "Non-critical, happening now", "It tells the memory seat where the seat is.", "Its voltage is too low or too high.", "The motor runs one way, but the signal goes the other way.",
                "GM calls it: Seat Lumbar Horizontal Position Sensor Circuit", "In the seat computer. GM calls it the Memory Seat Module (MSM).", "Clear seat codes"));
        whole(s, "the part");
        s.shot("trouble-part");
        s.tap(900, 40);
        check("asked, with how many: " + s.says(), says(s, "Tap again", "Tap again to clear all 14 codes."));
        whole(s, "the part, asked");
        s.run(4500);
        check("too late", !says(s, "Tap again"));
        // c1: another code comes between the two taps, and the page has not looked since: that is another question
        s.tap(900, 40);
        put(HIS.replace("A6 B1327", "A6 B1324 B1327"));
        s.tap(900, 40);
        check("others by now: asked once more: " + s.says(), says(s, "Tap again to clear all 15 codes."));
        put(HIS);
        s.run(4500);
        // it was cleared, and is not there any more
        put(HIS.replace("B1850+ B1851+ ", ""));
        s.run(700);
        check("gone while the page is open: " + s.says(), says(s, "Not there any more") && !says(s, "happening now"));
        put(HIS);
        s.a.onBack();
        s.run(700);
        for (int i = 0; i < 4; i++) Tech2ScreenTests.drag(s, 500, 480, 200);
        check("the seats of before are one line: " + s.says(), says(s, "Old, comfort only.", "6 codes") && !says(s, "Seat switch"));
        s.shot("trouble-quiet-end");
        s.tap(400, y(s, "Old, comfort only."));
        check("a tap shows all of them: " + s.says(), says(s, "Seats", "Non-critical", "6 old codes", "B1420", "Power of the driver seat switch", "B1740", "Clear seat codes"));
        whole(s, "the seats of before");
        s.shot("trouble-seats");
        s.a.onBack();
        s.run(700);
        s.tap(400, y(s, "Front windows, one touch up"));
        check("the windows: what to do: " + s.says(), says(s, "B3832", "What to do", "all the way down, and 3 seconds longer", "both windows."));
        whole(s, "the windows");
        s.shot("trouble-window");
        s.a.onBack();
        s.run(700);
        for (int i = 0; i < 5; i++) Tech2ScreenTests.drag(s, 500, 200, 480);
        s.tap(400, y(s, "Non-critical"));
        check("closed again", !says(s, "Low voltage"));
        // from before
        s.tap(400, y(s, "Old"));
        check("from before: " + s.says(), says(s, "Right front seat belt tensioner", "B0058", "B0059", "Airbag", "Passenger seat sensor"));
        whole(s, "from before");
        s.shot("trouble-before");
        // the page is left and opened again: everything is closed
        s.a.go(s.a.home);
        s.run(500);
        s.a.trouble.open(s.a.home);
        SystemClock.now += 10;
        Codes.readAt = SystemClock.now;
        s.run(1200);
        check("opened again: everything is closed: " + s.says(), !says(s, "seat belt") && says(s, "6 codes", "32 codes") && y(s, "Engine") > 84);
        s.a.onBack();
        check("and back to where it came from", s.a.cur == s.a.home);
    }

    private static void none() {
        Screen s = open(ALL);
        check("none: " + s.says(), says(s, "Engine", "No codes", "All other computers", "18 computers answered") && !says(s, "Old") && !says(s, "Non-critical") && !says(s, "Clear all") && !says(s, "Happening"));
        whole(s, "none");
        s.shot("trouble-none");
    }

    private static void one() {
        Screen s = open(but("28 C0045+"));
        check("one, of the brakes: " + s.says(), says(s, "Engine", "No codes", "Happening now", "1 code", "Left rear wheel speed sensor", "Brakes", "C0045", "Clear all") && !says(s, "Old"));
        check("the engine stands above it all the same", y(s, "Engine") < y(s, "Happening now") && size(s, "Left rear wheel speed sensor") >= 34);
        whole(s, "one");
        s.shot("trouble-one");
        s.tap(400, y(s, "Left rear wheel speed sensor"));
        check("it opens: " + s.says(), says(s, "C0045", "Clear brake codes"));
    }

    private static void five() {
        Screen s = open(but("58 B0065+ B1327", "28 C0045+ C0281+", "10 P0300+ P0128", "A6 B1850+ B1851+"));
        double misfire = y(s, CodeBook.title("P0300"));
        check("the engine first, open, and what it has now large: " + s.says(), y(s, "Engine") < 140 && says(s, "2 codes", "P0300") && misfire > y(s, "Engine") && misfire < 220 && size(s, CodeBook.title("P0300")) >= 34);
        check("what it had before in one line, and that says so", y(s, "Coolant temperature") > misfire && size(s, "Coolant temperature") <= 25 && y(s, "P0128") > 0 && says(s, "Old"));
        whole(s, "five");
        s.shot("trouble-five");
        Tech2ScreenTests.drag(s, 500, 480, 200);
        double brakes = y(s, "Left rear wheel speed sensor"), airbag = y(s, "Left front seat belt tensioner");
        check("then happening now: the brakes, the airbag, one line each: " + s.says(), brakes > y(s, "Coolant temperature") && airbag > brakes && size(s, "Left rear wheel speed sensor") <= 25);
        check("and no seats in it", !says(s, "Seat position sensor"));
        for (int i = 0; i < 3; i++) Tech2ScreenTests.drag(s, 500, 200, 480);
        s.tap(400, y(s, "Engine"));
        check("the engine can be closed: " + s.says(), !says(s, "Misfire") && says(s, "2 codes"));
        // no engine code: the engine still stands first, and the brakes are the large ones
        s = open(but("58 B0065+", "28 C0045+ C0281+", "40 B1000+", "A6 B1850+ B1851+"));
        check("the engine first, whatever else there is: " + s.says(), y(s, "Engine") < 140 && says(s, "No codes") && size(s, "Left rear wheel speed sensor") >= 34 && y(s, "Left rear wheel speed sensor") > y(s, "Engine"));
        whole(s, "five without the engine");
        s.shot("trouble-five-other");
    }

    private static void silent() {
        Screen s = open(but("58 B0065").replace("28 | ", ""));
        check("the brakes are silent, and that is said: " + s.says(), says(s, "Engine", "No codes", "No answer: Brakes"));
        whole(s, "silent brakes");
        s = open(but("58 B0065").replace("10 | ", "").replace("97 | ", ""));
        check("the engine is silent: nobody says that it has no codes: " + s.says(), says(s, "Engine", "No answer", "No answer: OnStar") && !says(s, "No codes"));
        whole(s, "silent engine");
        s.shot("trouble-silent");
        s = open("10");
        check("only the engine is there: " + s.says(), says(s, "No codes", "All other computers", "No answer", "No answer: Brakes and 16 others") && s.says().split("No codes", -1).length == 2);
        whole(s, "only the engine");
        // c12: seat codes, and the first one is one that nobody has words for
        s = open("10 | A6 B1999 B1826");
        s.tap(400, y(s, "Non-critical"));
        s.tap(400, y(s, "Seats"));
        check("a line that begins with an unknown code opens: " + s.says(), says(s, "2 old codes", "B1999", TroubleWords.UNKNOWN.substring(0, 20), "B1826"));
        // c6: an old one that nobody has to care about is there now, while its page is open
        s = open("10 | 28 U1016 | 40 U1016");
        s.tap(400, y(s, "Non-critical"));
        s.tap(400, y(s, "Lost communication"));
        check("old: " + s.says(), says(s, "Non-critical", "Lost communication", "Not now.", "U1016"));
        put("10 | 28 U1016+ | 40 U1016");
        s.run(700);
        check("there now: " + s.says(), says(s, "Happening now", "Lost communication", "U1016") && !says(s, "Not now.") && s.says().split("Non-critical", -1).length <= 2);
        whole(s, "lost communication, now");
        put("10 | 28 U1016 | 40 U1016");
        s.run(700);
        check("and old again: " + s.says(), says(s, "Not now.") && !says(s, "Happening now"));
        // c8, c9: the brakes are silent today, and yesterday they said something. It stands there, and with the time of then
        FakePrefs p = new FakePrefs();
        long then = Today.now() - 26 * 3600000L;
        p.edit().putString(Brakes.LAST, "C0196-").putLong(Brakes.LAST_AT, then).commit();
        s = new Screen(p);
        put(but("58 B0065").replace("28 | ", ""));
        s.a.trouble.open(s.a.home);
        s.run(700);
        check("the brakes are silent: what they said last: " + s.says(), says(s, "Old", "Brakes, read ", "1 code", "No answer: Brakes"));
        whole(s, "silent brakes that said something");
        same("and since when", then, p.getLong(Brakes.LAST_AT, 0L));
        put("10 | 28 C0045");
        s.a.trouble.changed();
        SystemClock.now += 3 * 3600000L;
        s.a.trouble.open(s.a.home);
        s.run(700);
        // the clock on the wall stands still in here
        long ago = Today.now() - p.getLong(Brakes.LAST_AT, 0L);
        check("opened three hours later: they were read three hours ago, not now: " + ago, Math.abs(ago - 3 * 3600000L) < 5000L);
    }

    private static void engine() {
        Screen s = open(but("10 P0128 P0455", "58 B0065", "28 C0045 C0281", "89 U1000+"));
        check("open, one line each: " + s.says(), says(s, "Engine", "2 old codes", "Coolant temperature", "P0128", "Large EVAP leak", "P0455", "3 codes", "Non-critical", "1 code") && !says(s, "Happening now"));
        check("and those lines say that they are from before", y(s, "Coolant temperature") > y(s, "Engine") && y(s, "Coolant temperature") < y(s, "Non-critical"));
        whole(s, "engine from before");
        s.shot("trouble-engine");
        s.tap(300, y(s, "Coolant temperature"));
        check("a tap opens one: " + s.says(), says(s, "Engine", "Old", "Coolant temperature", "P0128", "GM calls it: ", "Clear engine codes"));
        whole(s, "one of the engine's codes");
        s.shot("trouble-engine-open");
    }

    private static void state(int state, String[] took, String[] refused, String before, String after) {
        ClearAll.before = map(before);
        ClearAll.todo = ClearAll.computers(ClearAll.before);
        ClearAll.how.clear();
        for (String c : took) ClearAll.how.put(c, ClearAll.CLEARED);
        for (String c : refused) ClearAll.how.put(c, ClearAll.REFUSED);
        ClearAll.at = ClearAll.how.size();
        ClearAll.after = after == null ? null : map(after);
        ClearAll.ended = "";
        ClearAll.state = state;
    }

    private static Map<String, List<Tech2.Trouble>> map(String said) {
        put(said);
        return new LinkedHashMap<String, List<Tech2.Trouble>>(CodeSort.read());
    }

    private static void clear() {
        Screen s = open(HIS);
        s.tap(908, 40);
        check("it asks first: " + Arrays.toString(s.a.asked), s.a.asked != null && s.a.asked[0].equals("Clear all 38 codes?") && !s.a.asked[1].contains("irbag") && s.a.asked[1].contains(Same.PARKED) && !ClearAll.on());
        s.a.yes.run();
        s.run(300);
        check("nobody is there: it says why, and no page comes: " + s.says(), !ClearAll.on() && s.a.trouble.deck.front() instanceof TroublePage.All && s.a.told.equals("Not now: " + Sender.sendNot()));
        // the codes are others than he was asked about
        s.tap(908, 40);
        put(HIS + " B1000");
        s.a.yes.run();
        s.run(300);
        check("others than he was asked about: " + s.a.told, s.a.told.equals("Not now: The codes have changed. Look at them again."));

        // the key was off and on again while the page was open: nobody is blamed, and it is read as soon as it can be
        Codes.forget();
        World.anew();
        s.run(700);
        check("7: after a new key: " + s.says(), says(s, "Not read yet", Sender.sendNot()) && !says(s, "No computer has answered"));
        put(HIS);
        s.run(700);
        // while it goes on
        String[] took = {"58", "99", "97", "89", "86"};
        state(ClearAll.CLEARS, took, new String[0], HIS, null);
        s.a.trouble.deck.push(new TroubleClear());
        s.run(400);
        check("while it goes on: " + s.says(), says(s, "Clearing 6 of 12", "Seats", "Stop"));
        whole(s, "clearing");
        s.shot("clear-going");
        s.tap(200, 340);
        check("Stop ends it: " + s.says(), !ClearAll.on() && says(s, "You stopped it.", "5 of 12 computers took the clear", "Not asked: Seats, ", "OK"));
        whole(s, "stopped");
        // leaving the page ends it: another page, another app, Back
        for (int i = 0; i < 3; i++) {
            s = open(HIS);
            state(ClearAll.CLEARS, took, new String[0], HIS, null);
            s.a.trouble.deck.push(new TroubleClear());
            s.run(400);
            check("it goes on " + i, ClearAll.on());
            if (i == 0) s.a.go(s.a.home);
            else if (i == 1) s.a.front(false);
            else s.a.onBack();
            check("left, and it ends " + i, !ClearAll.on());
            s.a.resumed = true;
        }

        // one refused, the others took it; what is there now came back
        s = open(HIS);
        String[] all = {"58", "97", "89", "86", "A6", "A4", "A0", "A1", "A2", "A3", "C0"};
        state(ClearAll.DONE, all, new String[]{"99"}, HIS, "81 | 10 | 28 | 42 | 40 | 60 | 86 | 89 U1000+ | 58 | 97 | 99 B1004 B1327 | A1 | A0 | A2 | A3 | A4 | A6 B1850+ B1851+ | C0");
        s.a.trouble.deck.push(new TroubleClear());
        s.run(700);
        check("what came of it: " + s.says(), says(s, "11 of 12 computers took the clear", "33 codes are gone: 6 old and 27 non-critical.", "Refused: Climate.", "3 came straight back, so they are really there",
                "Seat position sensor, lumbar, forward and back", "Seats. Non-critical, happening now.", "B1850", "Lost communication with another computer", "Satellite radio. Non-critical: the factory radio was taken out.", "U1000", "OK"));
        whole(s, "refused");
        s.shot("clear-refused");
        s.tap(400, y(s, "Seat position sensor, lumbar, forward and back"));
        check("one of them opened", says(s, "Clear seat codes", "B1850"));
        s.a.onBack();
        s.run(700);
        s.tap(918, 40);
        check("OK, and the page has what is left: " + s.says(), s.a.trouble.deck.front() instanceof TroublePage.All && says(s, "Engine", "No codes", "Non-critical", "5 codes") && !says(s, "Old"));
        // all took it, and nothing came back
        s = open(HIS);
        state(ClearAll.DONE, new String[]{"58", "99", "97", "89", "86", "A6", "A4", "A0", "A1", "A2", "A3", "C0"}, new String[0], HIS, ALL);
        s.a.trouble.deck.push(new TroubleClear());
        s.run(700);
        check("all gone: " + s.says(), says(s, "All 12 computers took the clear", "38 codes are gone") && !says(s, "came straight back"));
        whole(s, "all gone");
        s.shot("clear-all-gone");
        // with demo data it says so
        Car.demo = true;
        s = new Screen(new FakePrefs());
        s.a.trouble.open(s.a.home);
        s.run(700);
        check("demo: " + s.says(), says(s, "DEMO DATA", "Engine", "3 codes", "Happening now", "P0128", "P0300", "P0455", "Old"));
        whole(s, "demo");
        s.tap(908, 40);
        s.a.yes.run();
        s.run(300);
        check("demo: nothing goes to the car: " + s.a.told, s.a.told.equals("Not now: Demo data is on: nothing goes to the car."));
        Car.demo = false;
    }

    private static void nobody() {
        CarLink.open = false;
        Codes.forget();
        FakePrefs p = new FakePrefs();
        p.edit().putString(Brakes.LAST, "C0196- C0045+").putLong(Brakes.LAST_AT, System.currentTimeMillis()).commit();
        Screen s = new Screen(p);
        s.a.trouble.open(s.a.home);
        s.run(1200);
        check("no car: " + s.says(), says(s, "Not read yet", Same.NO_CAR, "Engine", "Brakes, read ", "2 codes") && !says(s, "Clear all") && !says(s, "C0196"));
        check("and nobody says when nothing was read", !says(s, ", not now"));
        whole(s, "no car");
        s.shot("trouble-nobody");
        s.tap(400, y(s, "2 codes"));
        check("the brakes of the last drive: " + s.says(), says(s, "C0196", "C0045", "There when it was read"));
        whole(s, "the brakes of the last drive");
        // the car was read, and then the key went off: nobody says "now" about it
        CarLink.open = true;
        s = new Screen(new FakePrefs());
        put(HIS);
        s.run(5000);
        s.a.trouble.open(s.a.home);
        s.run(1200);
        check("read before: " + s.says(), says(s, "6 codes", ", not now"));
        whole(s, "read before");
        Codes.forget();
        World.anew();
        Codes.reading = true;
        s.a.trouble.open(s.a.home);
        s.run(700);
        check("the first time: " + s.says(), says(s, "Asking every computer...", "Reading..."));
        whole(s, "asking");
        s.shot("trouble-asking");
        // it takes longer than two seconds, so something has to move
        long drew = s.drew;
        s.run(1000);
        check("something moves while they are read: " + (s.drew - drew), s.drew - drew >= 15);
        Codes.reading = false;
    }

    /** 10, 30, 32, 48: what stands beside a button, and why there is nothing. */
    private static void told() {
        put("10 P0128 | 28");
        Screen s = new Screen(new FakePrefs());
        Tech2Codes page = new Tech2Codes("10");
        s.a.tech2.open(s.a.home, page);
        s.run(700);
        Tech2ScreenTests.set(Tech2ScreenTests.get(page, "clear"), "clearing", true);
        Tech2ScreenTests.set(Tech2ScreenTests.get(page, "clear"), "world", World.now());
        Codes.cleared.put("10", "No answer");
        s.run(700);
        Codes.cleared.clear();
        s.run(5000);
        check("30: a clear that failed says so for longer than a moment: " + s.says(), says(s, "No answer."));
        Said.newKey();
        s.run(700);
        check("10: the next start: nothing of before: " + s.says(), !says(s, "No answer."));
        Codes.forget();
        World.anew();
        s.run(700);
        check("32: not read, and why: " + s.says(), says(s, "Not read yet", Sender.sendNot()));
        whole(s, "not read");
        s.a.tech2.open(s.a.home, new Tech2Test(Tech2.book().test("42.do.inside")));
        s.run(2500);
        check("48: nothing comes, and why: " + s.says(), says(s, "THE CAR REPORTS", "The car isn't connected."));
        whole(s, "a test without a car");
    }

    /** While they are read again nothing flickers, and the page stands where it stood. */
    private static void again() {
        Screen s = open(HIS);
        s.tap(400, y(s, "Non-critical"));
        for (int i = 0; i < 2; i++) Tech2ScreenTests.drag(s, 500, 480, 200);
        String was = s.says();
        long drew = s.drew;
        Codes.reading = true;
        Codes.found.clear();
        Codes.status.clear();
        s.run(1500);
        same("while it reads the list stays", was, s.says().replace("Reading...", "Read again"));
        put(HIS);
        s.run(1500);
        same("the same codes again: the same place", was, s.says());
        // the battery says something else: only its words are new
        drew = s.drew;
        Car.batteryV = 12.6f;
        s.run(600);
        check("the battery", s.drew - drew <= 2);
        // a page that stands still draws nothing
        drew = s.drew;
        s.run(5000);
        check("nothing new, nothing drawn: " + (s.drew - drew), s.drew - drew <= 1);
    }

    private static void same(String what, Object want, Object got) {
        check(what + ": wanted " + want + ", got " + got, want.equals(got));
    }

    private static void computer() {
        put(HIS);
        Screen s = new Screen(new FakePrefs());
        s.a.tech2.open(s.a.home, new Tech2Start(), new Tech2Computer("A6"), new Tech2Codes("A6"));
        s.run(1200);
        check("the seats: " + s.says(), says(s, "Seat codes", "Non-critical", "14 codes", "14 codes in the seat computer", "GM calls it the Memory Seat Module (MSM).", "Clear seat codes") && !says(s, "B1740") && !says(s, "Happening now") && !says(s, "Engine"));
        whole(s, "the seats");
        s.shot("tech2-seats");
        s.tap(400, y(s, "Non-critical"));
        check("opened: " + s.says(), says(s, "Seats, now", "B1850", "Low voltage, in Seats"));
        whole(s, "the seats, non-critical");
        s.a.onBack();
        s.run(700);
        check("the row of the computer", says(s, "Live data", "14"));
        s.tap(400, 220);
        check("opened again: closed", says(s, "Seat codes") && !says(s, "Seats, now"));
        s.a.tech2.open(s.a.home, new Tech2Start());
        s.run(700);
        check("the home page: " + s.says(), says(s, "14 non-critical", "1 non-critical", "5 old codes", "Engine: no codes. 2 others have old codes") && !says(s, " now"));
        whole(s, "the home page");
        s.shot("tech2-home");
        s.a.tech2.open(s.a.home, new Tech2Codes("89"));
        s.run(700);
        check("the satellite radio: " + s.says(), says(s, "1 code in the satellite radio", "Non-critical") && !says(s, "Happening now"));
        whole(s, "the satellite radio");
        put("28 C0045+ C0121 | 10");
        s.a.tech2.open(s.a.home, new Tech2Codes("28"));
        s.run(700);
        check("the brakes: " + s.says(), says(s, "Happening now", "Left rear wheel speed sensor", "Old", "1 code", "2 codes in the brake computer") && size(s, "Left rear wheel speed sensor") >= 34 && !says(s, "Engine"));
        whole(s, "the brakes");
        s.shot("tech2-brakes");
        put(HIS);
        s.a.tech2.open(s.a.home, new Tech2Codes("80"));
        s.run(700);
        check("the factory radio: " + s.says(), says(s, "Taken out", "This radio is in its place.") && !says(s, "Clear"));
        whole(s, "the factory radio");
    }

    /** Every code there are words for, large, in a line and opened: nothing is cut, whichever it is. */
    private static void every() {
        Screen s = open(ALL);
        int n = 0;
        for (String c : CodeBook.codes()) {
            // the general list is long, and all of them are made the same way
            if (CodeBook.of(c).general && n++ % 9 != 0) continue;
            String in = CodeBook.of(c).general || c.startsWith("P") ? "10" : c.startsWith("C") ? "28" : "42";
            // "Lost communication with the transmission computer" is the longest kind there is
            if (c.startsWith("U")) check(c + " in one line: " + CodeBook.title(c, in), Folds.line(CodeBook.title(c, in), "Rear body", java.util.Collections.singletonList(c), "", false, null, Folds.NOTHING).high <= 72f);
            Folds f = new Folds(s.a);
            f.place(0, 0, 1024, 432);
            CodeSort.Groups g = CodeSort.groups(map(in + " " + c + "+ | 40 " + c), false);
            List<Folds.Row> l = new ArrayList<Folds.Row>();
            List<CodeSort.Line> lines = new ArrayList<CodeSort.Line>();
            TroublePage.nowRows(l, g.now.isEmpty() ? g.quiet : g.now, false, true, lines, true);
            TroublePage.group(l, g.before, Folds.BEFORE, "Old", true, -1, lines, true);
            TroublePage.group(l, g.quiet, Folds.QUIET, "Non-critical", true, -2, lines, true);
            f.set(l);
            android.graphics.Canvas.texts = new ArrayList<Object[]>();
            f.draw(new android.graphics.Canvas(new java.awt.image.BufferedImage(1024, 600, 1).createGraphics()), 0f, 2000f);
            for (Object[] t : android.graphics.Canvas.texts) if (t[0].toString().contains("…")) check(c + " is cut: " + t[0], false);
            android.graphics.Canvas.texts = null;
        }
        check("every code: " + n, n > 1000);
    }

    // ---------- the warnings ----------

    private static Warn.Entry warning(String text, int kind) {
        Warn.Entry e = new Warn.Entry();
        e.text = text;
        e.kind = kind;
        e.since = android.os.SystemClock.elapsedRealtime();
        e.until = e.since;
        return e;
    }

    private static void warnings() {
        Rig.carAt = 0;
        Screen s = new Screen(new FakePrefs());
        final List<String> did = new ArrayList<String>();
        WarnPage w = new WarnPage(s.a, (e, button) -> did.add(e.text + " " + button));
        s.a.vehicle.v.addView(w.list, Ui.at(0f, Folds.TOP, 1024f, Folds.HIGH));
        w.home();
        s.a.go(s.a.vehicle);
        s.run(500);
        check("nobody hears the car: nobody says that there are none: " + s.says(), says(s, "The car isn't heard now", "The car sleeps. Turn the key on.") && !says(s, "No warnings"));
        CarLink.open = false;
        w.home();
        s.run(300);
        check("without the cable: " + s.says(), says(s, "The car isn't heard now", Same.NO_CAR));
        CarLink.open = true;
        Rig.carAt = SystemClock.now + 1000000;
        w.look();
        s.run(300);
        check("none: " + s.says(), says(s, "No warnings right now", "Check engine light on? Tap Troubleshooting."));
        whole(s, "no warnings");
        Warn.active.add(warning(Warn.BATTERY_LOW, Warn.AMBER));
        for (int i = 0; i < 3; i++) Warn.cleared.add(warning("FUEL LEVEL LOW", Warn.AMBER));
        for (int i = 0; i < 2; i++) Warn.cleared.add(warning(Warn.AIR_BAG, Warn.AMBER));
        w.home();
        s.run(300);
        check("one is on, the others are closed: " + s.says(), says(s, "On now", "1 warning", Warn.BATTERY_LOW, "On since ", "Why?", "Earlier", "5 warnings") && !says(s, Warn.AIR_BAG));
        whole(s, "one warning");
        s.shot("warnings-one");
        s.tap(890, 200);
        s.tap(300, 200);
        same("the button, and the row", "[BATTERY LOW true, BATTERY LOW false]", did.toString());
        s.tap(400, 315);
        check("opened: " + s.says(), says(s, Warn.AIR_BAG, "2 times", "3 times"));
        whole(s, "earlier");
        s.shot("warnings-gone");
        Warn.active.add(warning("OIL PRESSURE LOW - STOP ENGINE", Warn.STOP));
        w.fill();
        s.run(300);
        check("the worst one is the large one: " + s.says(), size(s, "OIL PRESSURE LOW - STOP ENGINE") > 30 && says(s, "2 warnings"));
        whole(s, "two warnings");
        s.shot("warnings-two");
        // what is not critical: no warning, a closed group that looks as on Troubleshooting, and a storm alert in a part of its own
        Warn.active.clear();
        w.home();
        for (String t : new String[]{"CHANGE ENGINE OIL", Warn.WASHER, "CHECK GAS CAP"}) Warn.active.add(warning(t, Warn.kind(t)));
        w.home();
        s.run(300);
        check("nothing is wrong with the car: " + s.says(), says(s, "No warnings right now", "Earlier", TroubleWords.QUIET, "3 messages") && !says(s, "On now") && !says(s, "Change engine oil"));
        whole(s, "not critical, closed");
        s.shot("warnings-quiet");
        s.tap(400, y(s, TroubleWords.QUIET));
        s.run(500);
        check("opened: " + s.says(), says(s, "Change engine oil", "Washer fluid low", "Check gas cap", "OK") && !says(s, "Why?"));
        whole(s, "not critical, open");
        s.shot("warnings-quiet-open");
        did.clear();
        s.tap(890, y(s, "Washer fluid low"));
        s.tap(400, y(s, "Check gas cap"));
        same("the fluid is put away with its own button, the others say more", "[WASHER FLUID LOW true, CHECK GAS CAP false]", did.toString());
        Warn.Entry storm = warning("TORNADO WARNING", Warn.RED);
        storm.key = "a";
        storm.detail = "until 5:15 PM";
        Warn.active.add(storm);
        w.home();
        s.run(300);
        check("a storm alert is no warning of the car: " + s.says(), says(s, "No warnings right now", "Storm alert", "TORNADO WARNING", "Until 5:15 PM"));
        whole(s, "a storm alert");
        s.shot("warnings-storm");
        w.home();
        s.run(300);
        check("opened again: closed", !says(s, Warn.AIR_BAG));
        Rig.carAt = 0;
    }

    /** 15 mm for a finger, 20 for Stop, also where the button is drawn smaller; and what stands there itself comes first. */
    private static void fingers() {
        put(HIS);
        Screen s = new Screen(new FakePrefs());
        s.a.tech2.open(s.a.home, new Tech2Start(), new Tech2Live("10", null));
        s.run(1200);
        Prefs.of(s.a);
        // "Watch" is 46 high and can't be tapped with nothing picked; one value picked, then 12 over it and under it
        s.tap(600, 130);
        s.tap(900, 10);
        check("over the button is the button: " + s.says(), s.a.tech2.front() instanceof Tech2Watch);
        s.a.onBack();
        s.run(700);
        s.tap(900, 78);
        check("under it as well", s.a.tech2.front() instanceof Tech2Watch);
        s.a.onBack();
        s.run(700);
        s.tap(900, 90);
        check("but not further", !(s.a.tech2.front() instanceof Tech2Watch));
        // the first row of the list begins right under it: that is the row
        s.tap(600, 108);
        check("a row is a row", s.a.tech2.front() instanceof Tech2Live);
        // the tiles of the home page have no gap in which nothing happens
        s.a.tech2.open(s.a.home, new Tech2Start());
        s.run(700);
        s.tap(100, 213);
        check("between two tiles is one of them", s.a.tech2.front() instanceof Tech2Computer);
        for (int[] size : new int[][]{{1280, 720}, {1920, 720}, {1024, 600}}) {
            Screen.size(size[0], size[1]);
            s = open(HIS);
            whole(s, size[0] + "x" + size[1]);
            s.shot("trouble-" + size[0]);
            s.tap(400, y(s, "Non-critical"));
            check(size[0] + ": opened: " + s.says(), says(s, "Seats, now"));
        }
    }
}
