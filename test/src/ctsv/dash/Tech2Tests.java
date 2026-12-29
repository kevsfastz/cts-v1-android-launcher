package ctsv.dash;

import static ctsv.dash.LinkTests.BOX_AND_CABLE;
import static ctsv.dash.LinkTests.CABLE;
import static ctsv.dash.LinkTests.KIND;
import static ctsv.dash.LinkTests.OLD_BOX;
import static ctsv.dash.LinkTests.car;
import static ctsv.dash.LinkTests.clean;
import static ctsv.dash.LinkTests.ecu;
import static ctsv.dash.LinkTests.on;
import static ctsv.dash.Tests.check;
import static ctsv.dash.Tests.same;

import android.os.Handler;
import android.os.SystemClock;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;

/** The Tech 2 pages, the tires and the fans, as far as they are no pictures: above all that whatever ends a page ends what it has switched on. */
final class Tech2Tests {
    private Tech2Tests() {
    }

    static void all() {
        FakePrefs p = new FakePrefs();
        ThisCar.load(p);
        Limits.load(p);
        book();
        search();
        troubles();
        care();
        for (int kind : new int[]{CABLE, BOX_AND_CABLE}) {
            currentCodes(kind);
            reads(kind);
            testRuns(kind);
            saidByTheCar(kind);
            valves(kind);
            bleed(kind);
            jobs(kind);
            options(kind);
            numbers(kind);
            rotate(kind);
            teach(kind);
        }
        testRuns(OLD_BOX);
        fans(CABLE);
        fans(OLD_BOX);
        taps();
        codex();
        picked();
        tape();
        tires();
        shelf();
        settings();
        demo();
        Job.shelf = null;
        Car.demo = false;
        Car.moves = false;
    }

    private static Book book(int year) {
        ThisCar.choose(year);
        Tech2.read();
        Book b = Tech2.book();
        check("the book of " + year, b != null && b.year == year);
        return b;
    }

    // ---------- the pages and the book ----------

    private static void book() {
        for (int year = 2004; year <= 2007; year++) {
            Book b = book(year);
            String w = year + ": ";
            HashSet<String> tiles = new HashSet<String>();
            for (String[] t : Tech2.TILES) for (int i = 1; i < t.length; i++) {
                tiles.add(t[i]);
                check(w + "a tile for something the book has: " + t[i], b.computer(t[i]) != null);
                check(w + "it has a name in a sentence: " + t[i], !Tech2.called(t[i]).isEmpty());
                if (t.length == 2) same(w + "the tile is called as the computer is", b.computer(t[i]).name, t[0]);
            }
            for (Book.Computer c : b.computers()) check(w + "every computer has a tile: " + c.name, tiles.contains(c.id));
            same(w + "sixteen", 16, Tech2.TILES.length);
            int way = year < 2006 ? Engine.BODY : Engine.CAN;
            for (Book.Test t : b.tests()) {
                boolean job = Job.forTest(t.on) != null, kind = Tech2.job(t) != null;
                check(w + "somebody can do this test: " + t.id + " " + t.on, job || TestList.find(t.on, way) != null);
                // a page with one button must not begin a job that asks something
                check(w + "a job has its own page: " + t.id, !job || kind || Job.forTest(t.on) instanceof ValveJob);
                check(w + "one line says what it does: " + t.id, t.does.endsWith(".") && t.does.length() < 130);
            }
            int options = 0;
            for (Book.Option o : b.options()) for (Book.Choice c : o.choices) {
                options++;
                check(w + "the car takes this choice from us: " + o.id + " " + c.name, CarOptions.choice(o.ask.substring(0, 2) + " " + o.ask.substring(5), o.mask, c.bits) != null);
                same(w + "and it is recognized: " + o.id, c.name, o.now(o.with(new int[]{0xFF, 0xFF, 0xFF, 0xFF, 0xFF, 0xFF}, c)).name);
            }
            check(w + "options: " + options, options > 80);
            int values = 0, tests = 0, setup = 0, jobs = 0;
            for (Book.Computer c : b.computers()) {
                for (Book.Value v : Tech2.values(b, c.id)) check(w + "it can be asked: " + v.id, AskList.not(v.ask) == null);
                values += Tech2.values(b, c.id).size();
                tests += Tech2.tests(b, c.id).size();
                setup += Tech2.setup(b, c.id).size();
                int part = 0;
                for (Book.Test t : Tech2.tests(b, c.id)) {
                    int is = !t.fitted ? 2 : t.forGm ? 1 : 0;
                    check(w + "what only GM needs comes late, and what this car does not have last: " + t.id, is >= part);
                    part = is;
                }
                part = 0;
                for (Book.Value v : Tech2.values(b, c.id)) {
                    int is = !v.fitted ? 2 : v.forGm ? 1 : 0;
                    check(w + "the same with the readings: " + v.id, is >= part);
                    part = is;
                }
                for (Object o : Tech2.setup(b, c.id)) check(w + "Setup has resets and options, no jobs: " + o, o instanceof Book.Option || (o instanceof Book.Test && Tech2.job((Book.Test) o) == null));
                jobs += Tech2.jobs(c.id).size();
            }
            same(w + "nothing of the air bags but its codes", "0 0 0", Tech2.values(b, "58").size() + " " + Tech2.tests(b, "58").size() + " " + Tech2.setup(b, "58").size());
            same(w + "nothing of the theft computer is changed", 0, Tech2.setup(b, "C0").size());
            int once = 0, asJob = 0;
            for (Book.Test t : b.tests()) {
                if (Tech2.job(t) != null) asJob++;
                else if (t.once) once++;
            }
            same(w + "every test of the book is on a page, once", b.tests().size(), tests + once + asJob);
            same(w + "and every option", b.options().size() + once, setup);
            same(w + "and every job", JobRun.Kind.values().length - (year < 2006 ? 1 : 0), jobs);
            check(w + "many values: " + values, values > 500);
        }
        for (JobRun.Kind k : JobRun.Kind.values()) check("a job of the book: " + k, k.test == null || book(2006).test(k.test) != null || k.test.startsWith("86"));
        Book b = book(2006);
        same("the row of the engine", "Reset what the car has learned", Tech2.setupLine(Tech2.setup(b, "10")));
        same("the row of the brakes", "Nothing to reset or to change here", Tech2.setupLine(Tech2.setup(b, "28")));
        same("step by step, the brakes", "Brake bleed, brake pedal, steering sensor, traction control, ABS self test", Tech2.jobsLine(Tech2.jobs("28")));
        same("step by step, all of them", "Brake bleed, brake pedal, steering sensor, oil life, crank relearn, key fobs, new tire sensors and more", Tech2.jobsLine(Tech2.jobs("")));
        same("the dash has none", "", Tech2.jobsLine(Tech2.jobs("40")));
        same("the row of the dash", "Options you can change", Tech2.setupLine(Tech2.setup(b, "40")));
        // the year: what the car says, or its engine, before anybody has said one
        ThisCar.load(new FakePrefs());
        same("no year yet", 2006, Tech2.year());
        check("another year is another book", Tech2.book() == null || Tech2.book().year == Tech2.year());
    }

    private static void search() {
        Book b = book(2006);
        Codes.found.clear();
        Codes.status.clear();
        Codes.found.put("10", new ArrayList<String>(Arrays.asList("P0455", "P0128")));
        Codes.status.put("10P0128", 0x02);
        // they were read, whatever the tests before this one have done
        Codes.reading = false;
        Codes.readAt = Math.max(1, SystemClock.now);
        List<Tech2.Hit> l = Tech2.search(b, "fan", Tech2.scan());
        check("fan: the tests come first: " + names(l), l.size() > 3 && l.get(0).kind.equals("TEST") && names(l).contains("Engine fans, high speed"));
        String order = "TEST STEP BY STEP SETUP LIVE DATA CODE COMPUTER";
        for (String w : new String[]{"fan", "dim", "brake", "tire", "oil", "pump", "sensor", "horn"}) {
            int at = 0;
            for (Tech2.Hit h : Tech2.search(b, w, Tech2.scan())) {
                // what is stored in this car stands before everything else
                if (at == 0 && h.kind.equals("CODE") && !((Tech2.Code) h.what).computer.isEmpty()) continue;
                int is = h.kind.equals("SETUP") || h.kind.equals("STEP BY STEP") ? order.indexOf("STEP") : order.indexOf(h.kind);
                check(w + ": " + h.kind + " in its place", is >= at);
                at = is;
                check(w + ": it leads somewhere: " + h.name, h.what != null && !h.name.isEmpty());
            }
        }
        check("GM's names find something too: DIM", names(Tech2.search(b, "DIM", Tech2.scan())).contains("Dash"));
        check("EBCM", names(Tech2.search(b, "EBCM", Tech2.scan())).contains("Brakes"));
        check("fan relay", names(Tech2.search(b, "fan relay", Tech2.scan())).contains("Fan relay 1"));
        l = Tech2.search(b, "bleed", Tech2.scan());
        check("bleed: " + names(l), !l.isEmpty() && l.get(0).what == JobRun.Kind.BLEED && l.get(0).kind.equals("STEP BY STEP") && l.get(0).where.equals("Brakes"));
        int oil = 0;
        for (Tech2.Hit h : Tech2.search(b, "oil life", Tech2.scan())) if (h.what == JobRun.Kind.OIL) oil++;
        same("the oil life has one way to its reset", 1, oil);
        check("key fobs", names(Tech2.search(b, "remote", Tech2.scan())).contains("Program key fobs"));
        l = Tech2.search(b, "P0455", Tech2.scan());
        check("a stored code: " + names(l), !l.isEmpty() && l.get(0).kind.equals("CODE") && l.get(0).where.equals("Engine") && ((Tech2.Code) l.get(0).what).computer.equals("10"));
        l = Tech2.search(b, "p0446", Tech2.scan());
        check("one that is not stored: " + names(l), l.size() == 1 && l.get(0).where.equals("Not stored") && ((Tech2.Code) l.get(0).what).computer.isEmpty());
        // the light in the dash is on: what is stored, and not a test that switches it on
        Codes.found.put("28", new ArrayList<String>(Arrays.asList("C0196")));
        for (String w : new String[]{"check engine light", "Check engine", "cel", "MIL", "service engine soon", "trouble codes", "codes"}) {
            l = Tech2.search(b, w, Tech2.scan());
            boolean asks = !w.equals("Check engine");
            int codes = 0, last = 0;
            for (Tech2.Hit h : l) if (h.kind.equals("CODE") && !((Tech2.Code) h.what).computer.isEmpty() && codes++ >= 0) last = l.indexOf(h);
            if (asks) check(w + ": the stored codes first: " + names(l), codes == 3 && last == 2 && ((Tech2.Code) l.get(0).what).code.equals("P0128"));
            int test = -1, live = -1;
            for (int i = 0; i < l.size(); i++) {
                if (l.get(i).kind.equals("TEST") && test < 0) test = i;
                if (l.get(i).kind.equals("LIVE DATA")) live = i;
            }
            if (asks) check(w + ": tests after the readings: " + names(l), test < 0 || live < test);
        }
        l = Tech2.search(b, "check engine light", empty(true));
        check("check engine light, nothing stored: " + l.get(0).name, l.get(0).kind.equals("CODES") && l.get(0).name.equals("No trouble codes stored"));
        l = Tech2.search(b, "check engine light", empty(false));
        same("and when nobody has read them", "Trouble codes, not read yet", l.get(0).name);
        l = Tech2.search(b, "P0300", empty(false));
        same("a code while nobody has read them", "Not read yet", l.get(0).where);
        Codes.found.remove("28");
        for (String no : new String[]{"", "  ", "%", "xyzzy", "?? !!"}) same("nothing for \"" + no + "\"", 0, Tech2.search(b, no, Tech2.scan()).size());
        for (Tech2.Hit h : Tech2.search(b, "airbag", Tech2.scan())) check("no live data of the air bags: " + h.name, !(h.what instanceof Book.Value) || !((Book.Value) h.what).computer.id.equals("58"));
    }

    /** Nothing is stored; all of them have answered, or nobody has read them. */
    private static Tech2.Scan empty(boolean read) {
        Tech2.Scan s = new Tech2.Scan(new java.util.LinkedHashMap<String, List<Tech2.Trouble>>(), read);
        if (read) for (String[] t : Tech2.TILES) for (int i = 1; i < t.length; i++) s.answered.add(t[i]);
        return s;
    }

    private static String names(List<Tech2.Hit> l) {
        StringBuilder s = new StringBuilder();
        for (Tech2.Hit h : l) s.append(h.name).append("; ");
        return s.toString();
    }

    private static void troubles() {
        Codes.found.clear();
        Codes.status.clear();
        Codes.reading = false;
        Codes.readAt = 0;
        same("not read yet", "Not read yet", Tech2.state("10").line);
        same("and nothing is said about all of them", "", Tech2.all());
        Codes.reading = true;
        same("while it reads", "Reading...", Tech2.state("10").line);
        Codes.reading = false;
        Codes.readAt = 1000;
        same("silent", Tech2.SILENT + " No answer", Tech2.state("10").kind + " " + Tech2.state("10").line);
        same("the radio too, as long as nobody answers", "No answer", Tech2.state("80").line);
        boolean parked = CarLink.parked;
        CarLink.parked = true;
        same("nobody has answered", "No computer has answered. Is the key on?", Tech2.all());
        CarLink.parked = parked;
        Codes.found.put("10", new ArrayList<String>());
        same("no codes", Tech2.NONE + " No codes", Tech2.state("10").kind + " " + Tech2.state("10").line);
        same("none in the only one that has answered", "No trouble codes, 18 did not answer", Tech2.all());
        same("others answer and the factory radio does not", Tech2.SILENT + " Taken out, The factory radio. It was taken out.", Tech2.state("80").kind + " " + Tech2.state("80").line + ", " + Tech2.about("80"));
        same("the amplifier may just be silent", "No answer", Tech2.state("81").line);
        Codes.found.put("28", new ArrayList<String>(Arrays.asList("C0196")));
        Codes.status.put("28C0196", 0x10);
        same("from before", Tech2.BEFORE + " 1 old code", Tech2.state("28").kind + " " + Tech2.state("28").line);
        same("one computer", "Engine: no codes. 1 other computer has old codes", Tech2.all());
        Codes.found.put("10", new ArrayList<String>(Arrays.asList("P0455", "P0128", "P0300")));
        Codes.status.put("10P0128", 0x12);
        Codes.status.put("10P0300", 0x02);
        same("now", Tech2.NOW + " 2 now, 1 old", Tech2.state("10").kind + " " + Tech2.state("10").line);
        same("two computers, the engine first", "Engine: 2 now, 1 old. 1 other computer has old codes", Tech2.all());
        same("those of now first", "P0128 P0300 P0455", Tech2.codes("10").get(0).code + " " + Tech2.codes("10").get(1).code + " " + Tech2.codes("10").get(2).code);
        same("about it", "The engine computer. It has 3 trouble codes.", Tech2.about("10"));
        same("about one that is silent", "The airbag computer. It does not answer.", Tech2.about("58"));
        String[] doors = {"A0", "A1", "A2", "A3", "A4"};
        for (String d : doors) Codes.found.put(d, new ArrayList<String>());
        same("the doors", "No codes in all 5", Tech2.state(doors).line);
        Codes.found.remove("A3");
        same("one door is silent", "1 of 5 did not answer", Tech2.state(doors).line);
        Codes.found.get("A0").add("B3832");
        Codes.found.get("A1").add("B3833");
        same("codes in two doors", "2 non-critical", Tech2.state(doors).line);
        Codes.found.clear();
        Codes.status.clear();
        Codes.readAt = 0;
    }

    /** What the pages say about codes is what the car has now, and not what it once had. */
    private static void currentCodes(int kind) {
        String w = KIND[kind] + "codes: ";
        Rig r = car(kind);
        r.run(500, true);
        Codes.forget();
        check(w + "never read: they are due", Tech2.due(false) && !Tech2.known());
        final java.util.function.Consumer<String> before = r.device.module;
        final String[] has = {"01 96 10"};
        r.device.module = f -> {
            if (before != null) before.accept(f);
            if (f.equals(Codes.READ_ALL)) r.device.hear("6C F1 28 59 " + (has[0] == null ? "00 00 52" : "4" + has[0].substring(1)));
            if (f.equals("6C 28 F1 14")) {
                has[0] = null;
                r.device.hear("6C F1 28 54");
            }
        };
        same(w + "read", "", Tech2.readCodes(false));
        check(w + "not twice at once", !Tech2.due(true));
        r.run(12000, true);
        check(w + "there: " + Tech2.state("28").line, Tech2.known() && Tech2.state("28").codes == 1 && !Tech2.due(false) && !Tech2.due(true));
        same(w + "who has it", "28", Tech2.holds(Tech2.codes("28").get(0).code));
        long at = Codes.readAt;
        check(w + "cleared", Codes.clear("28"));
        r.run(1000, true);
        // back at once, before the page has read them again
        check(w + "the computer has confirmed it: its codes are gone here too: " + Tech2.state("28").line, Tech2.state("28").codes == 0 && Tech2.state("28").kind == Tech2.NONE);
        r.run(3000, true);
        check(w + "and whoever looks next reads what is left", Tech2.due(false));
        Tech2.readCodes(false);
        check(w + "it did", Codes.readAt > at);
        r.run(12000, true);
        check(w + "once", !Tech2.due(false));
        SystemClock.now += 61000;
        check(w + "a page that opens a minute later reads them again, one that is open does not", Tech2.due(true) && !Tech2.due(false));
        // another connection may be another car
        has[0] = "01 96 10";
        Codes.found.put("28", new ArrayList<String>(Arrays.asList("C0196")));
        Codes.forget();
        check(w + "a new connection: nothing of before is shown", Tech2.stored().isEmpty() && Tech2.state("28").kind == Tech2.UNREAD && Tech2.due(false));
        r.device.module = before;
        clean(w, r);
    }

    // ---------- readings ----------

    private static void reads(int kind) {
        String w = KIND[kind] + "readings: ";
        Rig r = car(kind);
        Book b = book(2006);
        Reads x = new Reads();
        List<Book.Value> two = Arrays.asList(b.value("10.coolant"), b.value("10.rpm"));
        same(w + "nothing is known", "-- --", x.text(two.get(0)) + " " + x.text(two.get(1)));
        x.want(two, 500);
        r.run(1500, true);
        same(w + "they came", "187", x.text(two.get(0)));
        check(w + "rpm " + x.text(two.get(1)), x.number(two.get(1)) == 825);
        same(w + "the unit", "°F", Reads.unit(two.get(0), x.text(two.get(0))));
        int n = x.news();
        x.want(two, 500);
        r.run(1000, true);
        check(w + "the same ones again begin nothing anew", x.news() > n);
        // one that this car's engine refuses
        Book.Value no = b.value("10.oil_volts");
        x.want(Arrays.asList(no), 500);
        r.run(3000, true);
        check(w + "refused: " + x.text(no) + " " + x.why(), x.text(no).equals("--") && !x.why().isEmpty() && Reads.unit(no, "--").isEmpty());
        x.stop();
        if (kind != OLD_BOX) early(w, r, b.value("10.outside"));
        // with the cable alone the launcher itself asks a few things again for a moment, see Again
        r.run(10000, true);
        check(w + "nobody asks any more", !Asks.any());
        r.run(9000, true);
        same(w + "what was said is too old by now", "--", x.text(two.get(0)));
        clean(w, r);
    }

    /** A real 2006 says 27 C with its engine off, in winter too, and 13 C, what it was, when it ran. */
    private static void early(String w, Rig r, Book.Value v) {
        Rig.Ecu e = ecu(r);
        GaugeValue g = new GaugeValues(book(2006)).find("10.outside");
        GaugeFeed f = new GaugeFeed();
        for (String[] x : new String[][]{{Rig.STANDS, "43", "Not known yet"}, {Rig.STANDS, "35", "55"}, {Rig.RUNS, "43", "81"}, {Rig.RUNS, "35", "55"}}) {
            Reads reads = new Reads();
            r.talk = x[0];
            r.device.answers.put(Sender.RPM, x[0]);
            e.values.put("0046", x[1]);
            reads.want(Arrays.asList(v), 500);
            f.show(Arrays.asList(g), false);
            r.run(4000, true);
            String how = w + "outside, engine " + (x[0].equals(Rig.RUNS) ? "on, " : "off, ") + x[1] + ": ", t = reads.text(v);
            same(how + "on the Tech 2 page", x[2], t);
            boolean known = Character.isDigit(t.charAt(0));
            same(how + "with its unit only behind a number", known ? "°F" : "", Reads.unit(v, t));
            same(how + "as a number, for a graph", known, !Double.isNaN(reads.number(v)));
            same(how + "on a gauge", known ? t : "--", g.text(f.now(g, SystemClock.now)));
            reads.stop();
            f.stop();
        }
    }

    private static void picked() {
        Book six = book(2006), four = book(2004);
        List<Book.Value> l = Reads.picked(six, "10.coolant 10.oil_temp nothing 10.coolant 28.relay_back 10.rpm 10.speed");
        same("picked: four at most, each once", "[10.coolant, 10.oil_temp, 28.relay_back, 10.rpm]", l.toString());
        same("picked: nothing yet", "[]", Reads.picked(six, "").toString());
        same("picked: nothing of the air bags", "[]", Reads.picked(six, "58.battery").toString());
        // a 2004 has no oil temperature: it does not get lost when something is picked there
        l = Reads.picked(four, "10.coolant 10.oil_temp");
        same("picked: another year", "[10.coolant]", l.toString());
        l.add(four.value("10.rpm"));
        same("picked: and back", "10.coolant 10.rpm 10.oil_temp", Reads.saved(four, l, "10.coolant 10.oil_temp"));
    }

    private static void tape() {
        Car.demo = true;
        Book b = book(2006);
        Reads r = new Reads();
        Tape t = new Tape(Arrays.asList(b.value("10.trim_short_1"), b.value("10.rpm")));
        check("tape: nothing yet", t.range(0) == null && Double.isNaN(t.point(0, Tape.POINTS - 1)));
        long now = SystemClock.now;
        check("tape: the first point", t.take(r, now) && !t.take(r, now + 400));
        t.start(now);
        for (int i = 0; i < 100; i++) {
            now += 100;
            SystemClock.now = now;
            t.take(r, now);
        }
        same("tape: one point a second", 11, t.filled());
        double[] range = t.range(1);
        check("tape: room above and below: " + range[0] + " " + range[1], range[0] < t.point(1, 60) && range[1] > t.point(1, 60));
        same("tape: the time", "0:10", Tape.clock(t.length(now)));
        // the page was away for four seconds: a gap, and no step
        now += 4000;
        SystemClock.now = now;
        t.take(r, now);
        check("tape: a gap", Double.isNaN(t.point(0, 58)) && !Double.isNaN(t.point(0, 60)) && !Double.isNaN(t.point(0, 56)));
        String[] csv = t.stop().split("\r\n");
        same("tape: the first line", "seconds,\"Fuel trim, short, bank 1 (%)\",RPM (rpm)", csv[0]);
        check("tape: a line for each second: " + csv.length + " " + csv[1], csv.length == 12 && csv[1].matches("1,-?[0-9.]+,[0-9]+") && !t.on());
        same("tape: stopped twice is nothing", "", t.stop());
        Car.demo = false;
        same("tape: what is not known is no number", "--", new Reads().text(b.value("10.rpm")));
    }

    // ---------- tests ----------

    private static void watch(final TestRun t, Rig r, long ms) {
        for (long i = 0; i < ms; i += 100) {
            r.run(100, true);
            t.look();
        }
    }

    /** The A/C relay from its page: to its end, stopped, left, with the key, the plug and a crash. */
    private static void testRuns(int kind) {
        String w = KIND[kind] + "a test: ", id = kind == OLD_BOX ? "01" : "20";
        Book b = book(kind == OLD_BOX ? 2005 : 2006);
        // this one is only for an engine that stands
        Rig r = car(kind).off();
        final String[] note = {null};
        Sender.onEngine = (what, k) -> {
            note[0] = what;
            if (k != null) k.run();
        };
        Book.Test ac = b.test("10.do.ac");
        TestRun t = new TestRun(ac);
        same(w + "before", TestRun.READY + " null 30", t.state() + " " + t.moves() + " " + t.seconds());
        check(w + "its readings: " + t.watch(b), t.watch(b).size() >= 2 && t.watch(b).size() <= 4 && t.watch(b).get(0).id.equals(ac.watch.get(0)));
        t.look();
        r.run(500, true);
        same(w + "looking at the page starts nothing", "", on(r, id));
        // some only while the car stands: the page says so before a tap, and it would not begin either. The others whenever he likes
        Car.moves = true;
        same(w + "not while it moves", Trial.MOVES, t.moves());
        t.tap(false);
        same(w + "a tap does nothing then", TestRun.READY, t.state());
        TestRun fans = new TestRun(b.test("10.do.fans_low"));
        check(w + "the fans run while it drives", fans.moves() == null);
        fans.start();
        watch(fans, r, 1500);
        same(w + "and they do", TestRun.RUNS, fans.state());
        fans.stop();
        watch(fans, r, 1500);
        Car.moves = false;
        watch(t, r, 1000);
        t.start();
        same(w + "it is asked first", TestRun.STARTS, t.state());
        watch(t, r, 1500);
        check(w + "it runs: " + t.state() + " " + t.left(), t.state() == TestRun.RUNS && !on(r, id).isEmpty() && t.left() > 27000 && t.share() > 0.9f && t.share() <= 1f);
        watch(t, r, 30000);
        same(w + "its time is up: given back, and the page is as before", TestRun.READY + " " + TestRun.BACK + " ", t.state() + " " + t.note + " " + on(r, id));

        t.start();
        watch(t, r, 1500);
        t.stop();
        check(w + "stopped: " + t.state(), t.state() == TestRun.ENDS || t.state() == TestRun.READY);
        watch(t, r, 1000);
        same(w + "and it is off only when the car has it back", TestRun.READY + " " + TestRun.BACK + "  true", t.state() + " " + t.note + " " + on(r, id) + " " + (note[0] == null));

        t.start();
        watch(t, r, 1500);
        check(w + "on: " + on(r, id), !on(r, id).isEmpty() && note[0] != null);
        t.left("the page was left");
        r.run(1000, true);
        check(w + "the page is left: given back: " + on(r, id), on(r, id).isEmpty() && note[0] == null);
        t.look();
        check(w + "and it says why: " + t.note, t.state() == TestRun.READY && t.note.contains("the page was left"));

        // left before it is even on
        t.start();
        t.left("the page was left");
        r.run(3000, true);
        t.look();
        same(w + "left in the same moment: it never comes on", TestRun.READY + " ", t.state() + " " + on(r, id));

        t.start();
        watch(t, r, 1500);
        r.parked = CarLink.parked = true;
        KeyOff.radio(true);
        r.run(700, true);
        t.look();
        check(w + "the key goes off: " + t.note, on(r, id).isEmpty() && t.state() == TestRun.READY && t.note.contains("the key is off"));
        r.parked = CarLink.parked = false;
        r.run(2500, true);

        if (kind != OLD_BOX) {
            ecu(r).refuses = true;
            t.start();
            watch(t, r, 2500);
            check(w + "refused: " + t.refused() + ", " + t.because(), t.state() == TestRun.REFUSED && t.refused().equals("The car said no") && t.because().equals("Not possible right now, the computer says."));
            ecu(r).refuses = false;
            t.start();
            watch(t, r, 1500);
            same(w + "and tried again", TestRun.RUNS, t.state());
            t.stop();
            watch(t, r, 1000);
        }

        // the plug is pulled
        t.start();
        watch(t, r, 1500);
        String owed = note[0];
        check(w + "on, and noted: " + owed, !on(r, id).isEmpty() && owed != null);
        if (kind == BOX_AND_CABLE) r.unplug("unplugged");
        else Sender.disconnected();
        r.run(500, true);
        t.look();
        check(w + "the plug is pulled: " + t.note, t.state() == TestRun.READY && t.note.startsWith("Stopped") && t.note.contains("lets go by itself") && owed.equals(note[0]));
        if (kind == BOX_AND_CABLE) r.plug(new Rig.Ecu());
        else Sender.connected();
        r.run(15000, true);
        check(w + "in again: given back, and nothing is owed: " + note[0], note[0] == null && on(r, id).isEmpty());
        check(w + "the page has not begun it again", t.state() == TestRun.READY);

        // the launcher is killed while it is on: the next one gives it back
        t.start();
        watch(t, r, 1500);
        owed = note[0];
        check(w + "on once more", owed != null && !on(r, id).isEmpty());
        Rig n = car(kind);
        Sender.disconnected();
        Sender.engineOwed(owed);
        Sender.connected();
        n.run(15000, true);
        List<String> told = kind == OLD_BOX ? n.device.onBus : ecu(n).told;
        String gives = kind == OLD_BOX ? owed.split("\\|")[0] : owed.split("\\|")[0].substring(4).replace(" ", "");
        check(w + "after a crash: given back at the next start: " + gives, told.contains(gives) && note[0] == null);
        Sender.onEngine = null;
        clean(w, n);
    }

    /** The page says "off" when the car has said it, and never before; and "on" the same way. */
    private static void saidByTheCar(int kind) {
        String w = KIND[kind] + "said by the car: ";
        Book b = book(2006);
        Rig r = car(kind);
        r.run(1000, true);
        Rig.Ecu e = ecu(r);
        TestRun t = new TestRun(b.test("10.do.ac"));
        t.start();
        watch(t, r, 1500);
        // it says "not now" a few times to what gives it back
        e.offs = 4;
        t.stop();
        int early = 0;
        boolean ends = false;
        for (int i = 0; i < 100 && t.state() != TestRun.READY; i++) {
            ends |= t.state() == TestRun.ENDS;
            if (!on(r, "20").isEmpty() && (t.state() != TestRun.ENDS || !t.note.isEmpty())) early++;
            watch(t, r, 100);
        }
        same(w + "as long as it is on the page is switching off", "0 true", early + " " + ends);
        same(w + "then it is off: " + on(r, "20"), TestRun.BACK, t.note);
        // it says nothing at all any more: the page does not claim anything
        t.start();
        watch(t, r, 1500);
        check(w + "on again", t.state() == TestRun.RUNS);
        e.silent = true;
        t.stop();
        check(w + "silent: switching off", t.state() == TestRun.ENDS && t.note.isEmpty());
        watch(t, r, 5000);
        check(w + "silent: not off yet", t.state() == TestRun.ENDS || t.note.equals(TestRun.UNSAID));
        watch(t, r, 2000);
        check(w + "silent: and then what is true: " + t.note, t.state() == TestRun.READY && t.note.equals(TestRun.UNSAID));
        e.silent = false;
        r.run(8000, true);
        // the car has taken it back by itself, because it did not hear that we are here
        t.start();
        watch(t, r, 1500);
        e.deafTo = "3E";
        long left = t.left();
        watch(t, r, 9000);
        check(w + "the car has it back, and nothing counts down any more: " + t.note, t.state() == TestRun.READY && t.left() == 0 && t.note.startsWith("Stopped: ") && left > 20000);
        e.deafTo = "";
        r.run(8000, true);

        FanPick f = new FanPick(new FakePrefs());
        f.tap(Fans.LOW);
        f.start();
        boolean asked = false;
        for (int i = 0; i < 40 && !f.runs(); i++) {
            asked |= f.on() != Fans.OFF;
            r.run(50, true);
        }
        check(w + "fans: on when it has said so", asked && f.runs() && !on(r, "20").isEmpty());
        e.offs = 4;
        f.stop();
        check(w + "fans: switching off", f.ends() && !f.unsaid());
        f.start();
        check(w + "fans: and no start in between", f.on() == Fans.OFF);
        for (int i = 0; i < 100 && f.ends(); i++) {
            if (!on(r, "20").isEmpty()) early++;
            r.run(50, true);
        }
        check(w + "fans: then they are off", on(r, "20").isEmpty() && !f.unsaid());
        f.start();
        r.run(1500, true);
        e.silent = true;
        f.stop();
        for (int i = 0; i < 70; i++) {
            f.look();
            f.ends();
            r.run(100, true);
        }
        check(w + "fans: it says nothing: that is said", !f.ends() && f.unsaid());
        e.silent = false;
        r.run(8000, true);

        JobRun j = new JobRun(JobRun.Kind.CRANK);
        j.begin();
        until(j, r, "Full throttle", 12000);
        r.run(500, true);
        check(w + "a job: on", !on(r, "10").isEmpty());
        e.offs = 4;
        j.stop();
        String at = j.words().line;
        for (int i = 0; i < 200 && !on(r, "10").isEmpty(); i++) {
            if (j.words().line.contains("off again")) early++;
            r.run(50, true);
        }
        r.run(500, true);
        check(w + "a job: " + at + " / " + j.words().line, at.equals("Switching everything off...") && j.words().line.equals("Everything is off again."));
        same(w + "nothing was called off that was on", 4 * 0, early > 0 && !on(r, "10").isEmpty() ? early : 0);
        r.run(1000, true);
        clean(w, r);
    }

    private static void valves(int kind) {
        String w = KIND[kind] + "a brake valve: ";
        Book b = book(2006);
        JobTests.Bench x = new JobTests.Bench(kind);
        TestRun t = new TestRun(b.test("28.do.valve_lf_in"));
        check(w + "it needs a car that stands, and is on for five seconds", t.stands() && t.seconds() == 5 && t.moves() == null && t.needs().contains(Trial.MOVES));
        x.r.device.hear("88 29 10 02 03 00");
        x.r.run(100, true);
        same(w + "not while it moves", Trial.MOVES, t.moves());
        t.start();
        watch(t, x.r, 1000);
        check(w + "and it does not begin either: " + t.reason, t.state() == TestRun.REFUSED && x.m.told.isEmpty());
        x.r.device.hear("88 29 10 02 00 00");
        x.r.run(1000, true);
        for (int how = 0; how < 5; how++) {
            t = new TestRun(b.test("28.do.valve_lf_in"));
            t.start();
            for (int i = 0; i < 60 && t.state() != TestRun.RUNS; i++) watch(t, x.r, 100);
            check(w + "it is on: " + t.state() + t.reason, t.state() == TestRun.RUNS && !x.m.valves.isEmpty());
            if (how == 1) t.stop();
            else if (how == 2) t.left("the page was left");
            else if (how == 3) x.r.talk = "88 29 10 02 02 00";
            else if (how == 4) {
                x.r.parked = CarLink.parked = true;
                KeyOff.all(KeyOff.WHY);
            }
            watch(t, x.r, how == 0 ? 7000 : 900);
            check(w + how + ": given back: " + x.m.valves + t.note, x.m.valves.isEmpty() && t.state() == TestRun.READY && x.note[0] == null);
            check(w + how + ": and it says so: " + t.note, how == 0 ? t.note.contains("It was on") : how == 1 ? t.note.equals(TestRun.OFF) : t.note.contains(new String[]{"", "", "the page was left", "the car moves", "the key is off"}[how]));
            x.r.parked = CarLink.parked = false;
            x.r.talk = "88 29 10 02 00 00";
            x.r.run(500, true);
            x.r.off();
            x.r.run(3000, true);
        }
        x.over(w);
    }

    // ---------- step by step ----------

    /** Runs it until it waits for a button with this in large words, or is over. */
    private static boolean until(JobRun j, Rig r, String big, long most) {
        for (long t = 0; t < most; t += 100) {
            j.look();
            JobRun.Words w = j.words();
            said(j, w);
            if (w.big.contains(big)) return true;
            // it is over, and the page still waits for the car to say that everything is off
            if (j.state() >= JobRun.DONE && !w.big.equals("One moment")) break;
            r.run(100, true);
        }
        System.out.println("    waited for \"" + big + "\", the page says: " + j.words().big + ", " + j.words().line);
        return false;
    }

    private static final HashSet<String> seen = new HashSet<String>();

    /** Whatever step it is in, the page has something to say about it. */
    private static void said(JobRun j, JobRun.Words w) {
        if (j.state() == JobRun.BEFORE) return;
        String all = w.big + w.line + w.next + w.then;
        if (!seen.add(j.kind + all)) return;
        check(j.kind + ": words for this step: " + w.big, !w.big.isEmpty() && !w.line.isEmpty() && w.big.length() <= 40);
        check(j.kind + ": no long dash and nothing left open: " + all, all.indexOf('\u2014') < 0 && all.indexOf('\u2013') < 0 && !all.contains("null") && !all.contains("  "));
        check(j.kind + ": when it waits there is a button: " + w.big, j.job() == null || j.job().state != Job.WAITS || w.buttons.length > 0 || j.kind == JobRun.Kind.PEDAL || j.kind == JobRun.Kind.TEACH);
        check(j.kind + ": the bar is no longer than its time", w.left <= w.whole || w.left < 0);
    }

    private static void bleed(int kind) {
        String w = KIND[kind] + "the bleed page: ";
        JobTests.Bench x = new JobTests.Bench(kind);
        JobRun j = new JobRun(JobRun.Kind.BLEED);
        check(w + "six things before it begins, nothing is sent", j.before().length == 6 && j.state() == JobRun.BEFORE && x.m.told.isEmpty() && j.moves() == null);
        j.begin();
        String[] where = {"right rear", "left rear", "left front", "right front"};
        for (int i = 0; i < 4; i++) {
            check(w + "get ready", until(j, x.r, "Get ready", 8000));
            check(w + "pump", until(j, x.r, "Pump the brake pedal", 12000));
            same(w + "it waits until somebody pumps", "I'm pumping", j.words().buttons.length == 0 ? "" : j.words().buttons[0]);
            same(w + "which wheel", i + 1, j.step());
            check(w + "nothing is held while it waits", x.m.valves.isEmpty());
            j.choose(0);
            x.r.run(2000, true);
            j.look();
            JobRun.Words p = j.words();
            check(w + "the bar: " + p.left + " of " + p.whole, p.left > 20000 && p.left < 24000 && p.whole > 23000 && p.whole <= 24000 && p.line.contains("bar is empty") && p.then.contains(where[i]));
            check(w + "let go", until(j, x.r, "Let go of the pedal", 30000));
            check(w + "given back before he touches the screw", x.m.valves.isEmpty() && !Sender.holding());
            check(w + "the next screw: " + j.words().then, i == 3 ? j.words().then.equals("Then it is done") : j.words().then.contains(where[i + 1]));
            j.choose(0);
            if (i == 3) break;
            check(w + "close the screw", until(j, x.r, "Close the " + where[i], 15000));
            j.choose(0);
        }
        check(w + "all four", until(j, x.r, "All four wheels are done", 15000) && j.state() == JobRun.DONE);

        // ended at every step, in every way: what is held is given back
        for (int how = 0; how < 4; how++) for (int step = 0; step < 4; step++) {
            j = new JobRun(JobRun.Kind.BLEED);
            j.begin();
            boolean there = until(j, x.r, "Get ready", 8000);
            if (step > 0) there &= until(j, x.r, "Pump the brake pedal", 12000);
            if (step > 1) {
                j.choose(0);
                x.r.run(2500, true);
                there &= !x.m.valves.isEmpty() && x.note[0] != null;
            }
            if (step > 2) there &= until(j, x.r, "Let go of the pedal", 30000);
            check(w + "at step " + step, there && j.state() == JobRun.WORK);
            if (how == 0) j.stop();
            else if (how == 1) j.left("the page was left", false);
            else if (how == 2) j.left("something else came to the front", true);
            else {
                x.r.parked = CarLink.parked = true;
                KeyOff.all(KeyOff.WHY);
            }
            x.r.run(700, true);
            j.look();
            check(w + "ended " + how + " at step " + step + ": given back: " + x.m.valves + x.note[0], x.m.valves.isEmpty() && x.note[0] == null && j.state() == JobRun.STOPPED && !Job.busy());
            check(w + "and said: " + j.words().big + ", " + j.words().line, j.words().big.equals("The job was stopped") && !j.words().line.startsWith("Stopped"));
            x.r.parked = CarLink.parked = false;
            x.r.run(2500, true);
        }
        // it moves while the pump runs
        j = new JobRun(JobRun.Kind.BLEED);
        j.begin();
        until(j, x.r, "Get ready", 8000);
        until(j, x.r, "Pump the brake pedal", 12000);
        j.choose(0);
        x.r.run(2000, true);
        x.r.device.hear("88 29 10 02 02 00");
        x.r.run(600, true);
        check(w + "it moves: " + j.said() + j.moves(), x.m.valves.isEmpty() && j.state() == JobRun.STOPPED && j.said().contains("the car moves") && Trial.MOVES.equals(j.moves()));
        x.r.device.hear("88 29 10 02 00 00");
        x.r.run(1500, true);
        same(w + "and stands again", null + "", j.moves() + "");
        x.over(w);
    }

    private static void jobs(int kind) {
        String w = KIND[kind] + "job pages: ";
        JobTests.Bench x = new JobTests.Bench(kind);
        Job.shelf = new Kept(new FakePrefs());

        JobRun j = new JobRun(JobRun.Kind.FOBS);
        j.begin();
        check(w + "how many fobs", until(j, x.r, "How many", 1000) && j.words().buttons.length == 4 && !x.m.fobs);
        j.choose(1);
        check(w + "hold the buttons", until(j, x.r, "Hold LOCK", 5000) && x.m.fobs);
        x.m.fob();
        check(w + "the first one", until(j, x.r, "Fob 1 is learned", 3000) && until(j, x.r, "Take fob 2", 6000));
        j.choose(0);
        check(w + "the second one", until(j, x.r, "Hold LOCK", 1000));
        check(w + "not learned in time", until(j, x.r, "Nothing heard from fob 2", 32000) && j.words().buttons[0].equals("Try again"));
        j.choose(0);
        x.m.fob();
        check(w + "both", until(j, x.r, "All 2 fobs are learned", 8000) && x.m.taken == 2);
        x.r.run(500, true);
        check(w + "and the learning is over", !x.m.fobs && x.note[0] == null);
        j = new JobRun(JobRun.Kind.FOBS);
        j.begin();
        j.choose(0);
        until(j, x.r, "Hold LOCK", 5000);
        j.left("the page was left", false);
        x.r.run(700, true);
        check(w + "fobs: the page is left: the car learns nothing any more", !x.m.fobs && x.note[0] == null);
        // stopped after one of them was taken: something has changed, and that is what stands there
        j = new JobRun(JobRun.Kind.FOBS);
        j.begin();
        j.choose(1);
        until(j, x.r, "Hold LOCK", 5000);
        x.m.fob();
        until(j, x.r, "Take fob 2", 9000);
        j.stop();
        x.r.run(700, true);
        same(w + "22: fobs stopped after the first one", "Everything is off again. Only the fobs taught just now may work. Try every fob, or teach all of them again.", j.words().line);

        ServiceLog.load(new FakePrefs());
        j = new JobRun(JobRun.Kind.OIL);
        j.begin();
        check(w + "the oil life: " + j.words().big, until(j, x.r, "The oil life is 62%", 6000) && ecu(x.r).oil == 0x9E && !OilJob.kept() && !j.undo());
        j.choose(0);
        check(w + "reset", until(j, x.r, "The oil life is 100%", 6000) && ecu(x.r).oil == 0xFF && OilJob.kept() && j.undo());
        x.r.run(60000, true);
        j.look();
        check(w + "it stands in the service log, once: " + log(0), ServiceLog.entries().size() == 1 && log(0).startsWith("Oil life reset") && !log(0).contains("confirm"));
        // once more at 100 %: that is no number to go back to
        j = new JobRun(JobRun.Kind.OIL);
        j.begin();
        until(j, x.r, "The oil life is 100%", 6000);
        j.choose(0);
        for (int i = 0; i < 40 && j.state() == JobRun.WORK; i++) x.r.run(100, true);
        check(w + "reset twice, the old number stays: " + j.said(), j.undo());
        j.begin(OilJob.back());
        check(w + "put back is asked too, in words of its own: " + j.words().line, until(j, x.r, "The oil life is 100%", 6000) && j.words().buttons[0].equals("Set it back to 62%") && j.words().line.contains("before the last reset"));
        j.choose(0);
        check(w + "it is as it was", until(j, x.r, "The oil life is 62%", 6000) && ecu(x.r).oil == 0x9E);
        check(w + "and there is nothing more to put back", j.state() == JobRun.DONE && !j.undo());
        // it was right when it went out; from here on another number is the one to go back to
        LinkTests.written.add("3B6D9E");
        ecu(x.r).oil = 0xF8;
        j = new JobRun(JobRun.Kind.OIL);
        j.begin();
        until(j, x.r, "The oil life is 97%", 6000);
        j.choose(0);
        until(j, x.r, "The oil life is 100%", 6000);
        x.r.run(60000, true);
        j.look();
        same(w + "also a reset from 97 %, once", 2, ServiceLog.entries().size());

        // 22: Stop while it is being written: nobody has read it again, and the page does not say that nothing was changed
        ecu(x.r).oil = 0x9E;
        for (int wait : new int[]{20, 60, 200}) {
            JobRun half = new JobRun(JobRun.Kind.OIL);
            half.begin();
            until(half, x.r, "The oil life is ", 6000);
            half.choose(0);
            x.r.run(wait, true);
            boolean stopped = half.state() == JobRun.WORK;
            half.stop();
            x.r.run(1000, true);
            check(w + "22: stopped " + wait + " ms after the tap, the car has " + ecu(x.r).oil + ": " + half.words().line, !stopped || half.words().line.contains("It may be written already"));
        }
        // refused is refused, and nothing more is said about it
        ecu(x.r).notNow.add("3B");
        JobRun refused = new JobRun(JobRun.Kind.OIL);
        refused.begin();
        until(refused, x.r, "The oil life is ", 6000);
        refused.choose(0);
        for (int i = 0; i < 60 && refused.state() == JobRun.WORK; i++) x.r.run(100, true);
        check(w + "22: refused: " + refused.words().line, refused.state() != JobRun.STOPPED || !refused.words().line.contains("may be written"));
        ecu(x.r).notNow.clear();
        ecu(x.r).oil = 0xFF;

        j = new JobRun(JobRun.Kind.PEDAL);
        j.begin();
        check(w + "the pedal: key off", until(j, x.r, "Turn the key off", 5000));
        x.r.parked = CarLink.parked = true;
        KeyOff.radio(true);
        j.left("something else came to the front", true);
        x.r.run(500, true);
        check(w + "the radio goes dark with the key: the job goes on", j.state() == JobRun.WORK && until(j, x.r, "Key on after", 1000));
        x.r.run(13000, true);
        check(w + "a page that is opened anew takes it over", new JobRun(JobRun.Kind.PEDAL).state() == JobRun.WORK && new JobRun(JobRun.Kind.OIL).state() == JobRun.BEFORE);
        x.r.parked = CarLink.parked = false;
        Sender.newKey();
        check(w + "both steps", until(j, x.r, "Both steps are done", 60000));
        check(w + "the end of it was seen, and he leaves it", j.state() == JobRun.DONE);
        j.left("the page was left", false);
        check(w + "then it does not come back, and the next one begins anew", !JobRun.wantsBack() && new JobRun(JobRun.Kind.PEDAL).state() == JobRun.BEFORE);

        // the radio goes to its home page at every key off, and shows its start-up at every key on: neither ends this job
        j = new JobRun(JobRun.Kind.PEDAL);
        j.begin();
        until(j, x.r, "Turn the key off", 5000);
        check(w + "with the key still on nobody is brought back to it", !JobRun.wantsBack());
        j.left("the page was left", true);
        check(w + "the radio goes home before the car has said that the key is off", Job.busy());
        x.r.parked = CarLink.parked = true;
        KeyOff.radio(true);
        j.left("something else came to the front", true);
        x.r.run(13000, true);
        check(w + "the key is off, and nothing has ended it", Job.busy() && JobRun.wantsBack());
        x.r.parked = CarLink.parked = false;
        Sender.newKey();
        j.left("the start-up show", true);
        for (int i = 0; i < 300 && Job.busy(); i++) x.r.run(100, true);
        check(w + "it was done without a page", Job.now().state == Job.DONE && JobRun.wantsBack());
        j = new JobRun(JobRun.Kind.PEDAL);
        same(w + "and the page that comes back says so", "Both steps are done", j.words().big);
        j.look();
        j.left("another page was opened", true);
        check(w + "once", !JobRun.wantsBack() && new JobRun(JobRun.Kind.PEDAL).state() == JobRun.BEFORE);
        j = new JobRun(JobRun.Kind.PEDAL);
        j.begin();
        until(j, x.r, "Turn the key off", 5000);
        j.left("the page was left", false);
        check(w + "his own Back ends it", !Job.busy() && j.state() == JobRun.STOPPED);
        same(w + "and it says that half of it was done", "The page was left. Only the first step was done. Do both again from the start.", j.words().line);
        x.r.run(1500, true);

        j = new JobRun(JobRun.Kind.STEER);
        j.begin();
        x.r.run(1000, true);
        check(w + "steering: " + j.words().line, until(j, x.r, "all the way left", 1000) && j.words().line.contains("degrees"));
        j.choose(0);
        x.r.run(1000, true);
        check(w + "and right", until(j, x.r, "all the way right", 1000));
        j.choose(0);
        check(w + "both ends", until(j, x.r, "From one end to the other", 1000));

        String runs = "0CE4";
        ecu(x.r).values.put("000C", runs);
        x.r.run(1500, true);
        j = new JobRun(JobRun.Kind.CRANK);
        j.begin();
        check(w + "crank, the engine runs: at once to full throttle: " + j.words().big, until(j, x.r, "Full throttle", 12000));
        x.r.run(300, true);
        check(w + "crank: it is on", !ecu(x.r).on("10").isEmpty());
        j.left("the page was left", false);
        x.r.run(700, true);
        same(w + "crank: the page is left", "", ecu(x.r).on("10"));
        ecu(x.r).values.put("000C", "0000");
        x.r.run(1500, true);
        j = new JobRun(JobRun.Kind.CRANK);
        j.begin();
        check(w + "crank, the engine stands: " + j.words().big, until(j, x.r, "Start the engine", 12000));
        ecu(x.r).values.put("000C", runs);
        x.r.run(1500, true);
        j.look();
        same(w + "and it waits for him", "Start the engine", j.words().big);
        ecu(x.r).values.put("000C", "0000");
        x.r.run(1500, true);
        j.choose(0);
        check(w + "a tap while it stands says why it does not go on: " + j.note(), j.words().big.equals("Start the engine") && j.note().contains("has to run"));
        ecu(x.r).values.put("000C", runs);
        x.r.run(1500, true);
        j.choose(0);
        check(w + "then it goes on", until(j, x.r, "Full throttle", 3000));
        j.stop();
        x.r.run(700, true);

        // nothing begins while another one runs
        j = new JobRun(JobRun.Kind.FOBS);
        j.begin();
        JobRun two = new JobRun(JobRun.Kind.OIL);
        two.begin();
        check(w + "one at a time: " + two.words().line, two.state() == JobRun.STOPPED && two.words().line.contains("Program key fobs") && j.state() == JobRun.WORK);
        two.left("the page was left", false);
        same(w + "and the other one goes on", JobRun.WORK, j.state());
        j.stop();
        x.over(w);
        Job.shelf = null;
    }

    // ---------- setup ----------

    private static void look(OptionSet o, Rig r, long ms) {
        for (long i = 0; i < ms; i += 100) {
            r.run(100, true);
            o.look();
        }
    }

    /** Title and line of one entry of the service log, the newest is 0. */
    private static String log(int i) {
        List<ServiceLog.Entry> l = ServiceLog.entries();
        return i >= l.size() ? "none" : ServiceLog.title(l.get(i)) + ": " + ServiceLog.more(l.get(i));
    }

    private static void options(int kind) {
        String w = KIND[kind] + "options: ";
        Book b = book(2006);
        JobTests.Bench x = new JobTests.Bench(kind);
        FakePrefs p = new FakePrefs();
        Job.shelf = new Kept(p);
        OptionSet.forget();
        ServiceLog.load(p);
        Book.Option drl = b.option("40.set.drl"), fog = b.option("40.set.fog");
        OptionSet o = new OptionSet(drl, p);
        same(w + "not read yet", "--", OptionSet.word(drl));
        o.change(drl.choices.get(3));
        check(w + "without knowing what is there nothing is changed: " + o.said, !o.busy() && x.m.blocks.get("40 80").equals("FF FF 01 0E 93 00"));
        x.m.silent = true;
        OptionSet.ask(drl);
        x.r.run(4500, true);
        OptionSet.look(drl);
        same(w + "the car is silent", "No answer " + Same.NO_ANSWER_ON, OptionSet.word(drl) + " " + OptionSet.why(drl));
        x.m.silent = false;
        for (int i = 0; i < 40; i++) {
            x.r.run(100, true);
            OptionSet.look(drl);
        }
        same(w + "it is asked again while the page is there", "On, United States", OptionSet.word(drl));
        OptionSet.ask(drl);
        OptionSet.ask(fog);
        x.r.run(1000, true);
        same(w + "what the car has", "On, United States / United States", OptionSet.word(drl) + " / " + OptionSet.word(fog));
        check(w + "nothing to put back", o.before() == null);
        o.change(drl.choices.get(3));
        check(w + "it is on its way", o.busy());
        look(o, x.r, 4000);
        same(w + "changed, only its bits", "FF FF 01 0E 83 00", x.m.blocks.get("40 80"));
        same(w + "and it stands in the service log", "Daytime running lights: On, United States to Off", log(0));
        same(w + "and said after it was read again", "Changed. The car confirmed it. Off On, United States", o.said + " " + OptionSet.word(drl) + " " + o.before().name);
        // a second change, of it and of its neighbor: the first state stays the one to go back to
        o.change(drl.choices.get(1));
        look(o, x.r, 4000);
        same(w + "still the first one", "On, Canada On, United States", OptionSet.word(drl) + " " + o.before().name);
        OptionSet f = new OptionSet(fog, p);
        f.change(fog.choices.get(3));
        look(f, x.r, 4000);
        same(w + "two in one block", "FF FF 01 0E AF 00", x.m.blocks.get("40 80"));
        // after a restart of the launcher
        OptionSet.forget();
        OptionSet again = new OptionSet(drl, new FakePrefs(p.m));
        OptionSet.ask(drl);
        x.r.run(1000, true);
        same(w + "after a restart", "On, United States", again.before() == null ? "none" : again.before().name);
        o.change(o.before());
        look(o, x.r, 4000);
        same(w + "put back, and the neighbor keeps its own", "FF FF 01 0E 9F 00", x.m.blocks.get("40 80"));
        check(w + "then there is nothing to put back", o.before() == null && f.before() != null);
        // the car says yes and keeps the old; the car says no
        x.m.keeps = true;
        o.change(drl.choices.get(2));
        look(o, x.r, 4000);
        same(w + "it did not take it", "The car did not take it. Nothing was changed. On, United States", o.said + " " + OptionSet.word(drl));
        x.m.keeps = false;
        x.m.refuses = true;
        o.change(drl.choices.get(2));
        look(o, x.r, 5000);
        check(w + "refused: " + o.said, !o.changed && o.said.contains("locked") && OptionSet.word(drl).equals("On, United States"));
        same(w + "what the car did not take is not in the log", 4, ServiceLog.entries().size());
        x.m.refuses = false;
        // left in the middle of it: the page knows afterwards what the car has
        o.change(drl.choices.get(2));
        x.r.run(30, true);
        o.left("the page was left");
        check(w + "left: " + o.said, o.said.contains("the page was left") && !Job.busy());
        look(o, x.r, 1500);
        check(w + "and it is over", !o.busy());
        check(w + "and what it has is read again: " + OptionSet.word(drl), drl.now(Signals.bytes(x.m.blocks.get("40 80"))).name.equals(OptionSet.word(drl)));
        x.m.blocks.put("40 80", "FF FF 01 0E 9F 00");
        OptionSet.forget();
        OptionSet.ask(drl);
        x.r.run(1000, true);
        // a storage that takes nothing: nothing is changed
        FakePrefs broken = new FakePrefs();
        broken.full = true;
        OptionSet n = new OptionSet(drl, broken);
        n.change(drl.choices.get(3));
        look(n, x.r, 3000);
        check(w + "it can't be saved, so nothing is changed: " + n.said, n.said.contains("can't be saved") && x.m.blocks.get("40 80").equals("FF FF 01 0E 9F 00"));
        // the tire monitor
        Book.Option tpm = b.option("40.set.tpm");
        OptionSet.ask(tpm);
        x.r.run(1000, true);
        same(w + "the tire monitor", "Off", OptionSet.word(tpm));
        OptionSet m = new OptionSet(tpm, p);
        m.change(tpm.choices.get(0));
        look(m, x.r, 4000);
        same(w + "switched on", "FF FF 01 27 9B 00 On", x.m.blocks.get("40 82") + " " + OptionSet.word(tpm));
        x.over(w);
        oddOptions(kind);
        Job.shelf = null;
        OptionSet.forget();
    }

    /** What the car has is none of the choices, before or after; and what comes out of a saved file. */
    private static void oddOptions(int kind) {
        String w = KIND[kind] + "options: ";
        Book b = book(2006);
        Book.Option drl = b.option("40.set.drl"), fog = b.option("40.set.fog"), tpm = b.option("40.set.tpm");
        JobTests.Bench x = new JobTests.Bench(kind);
        FakePrefs p = new FakePrefs();
        Job.shelf = new Kept(p);
        OptionSet.forget();
        ServiceLog.load(p);
        // bits 70 of byte 5: 7 is on no list
        x.m.blocks.put("40 80", "FF FF 01 0E F3 00");
        OptionSet.ask(drl);
        x.r.run(1500, true);
        OptionSet o = new OptionSet(drl, p);
        check(w + "none of the choices, and the page says why none is marked: " + OptionSet.why(drl), OptionSet.word(drl).equals("Something else") && OptionSet.why(drl).contains("none of these"));
        o.change(drl.choices.get(3));
        look(o, x.r, 4000);
        same(w + "changed", "FF FF 01 0E 83 00 true", x.m.blocks.get("40 80") + " " + o.changed);
        same(w + "and there is a way back to what is none of the choices", "Something else (as it was) / The car gets back what it had before the first change.", o.before() == null ? "none" : o.before().name + " / " + o.before().line(""));
        OptionSet f = new OptionSet(fog, p);
        f.change(fog.choices.get(3));
        look(f, x.r, 4000);
        same(w + "with it goes what else is in that block, and that is said", "These go back with it: " + fog.name + ".", o.before() == null ? "none" : o.before().line(""));
        if (o.before() != null) o.change(o.before());
        look(o, x.r, 4000);
        same(w + "all of it is as it was", "FF FF 01 0E F3 00 Something else", x.m.blocks.get("40 80") + " " + OptionSet.word(drl));
        // on another radio only the owner's own list is there: what is none of the choices can't be made again
        Job.shelf = new Kept(new FakePrefs());
        OptionSet far = new OptionSet(drl, p);
        x.m.blocks.put("40 80", "FF FF 01 0E 93 00");
        OptionSet.forget();
        OptionSet.ask(drl);
        x.r.run(1500, true);
        check(w + "without the block there is no way back, and none is offered", far.before() == null);
        Job.shelf = new Kept(p);

        // the car makes something of its own out of what it was told
        OptionSet.ask(tpm);
        x.r.run(1500, true);
        String was = x.m.blocks.get("40 82");
        final java.util.function.Consumer<String> m = x.r.device.module;
        x.r.device.module = q -> {
            m.accept(q);
            if (q.startsWith("6C 40 F1 3B 82")) x.m.blocks.put("40 82", "FF FF 01 27 80 00");
        };
        OptionSet t = new OptionSet(tpm, p);
        t.change(tpm.choices.get(OptionSet.now(tpm) == tpm.choices.get(0) ? 1 : 0));
        look(t, x.r, 5000);
        same(w + "neither the old nor the new is there", "Not saved: the car has something else now. You can put it back. false", t.said + " " + t.changed);
        x.r.device.module = m;
        check(w + "and the way back is there", t.before() != null);
        if (t.before() != null) t.change(t.before());
        look(t, x.r, 4000);
        same(w + "it is as it was", was + " true", x.m.blocks.get("40 82") + " " + t.changed);
        check(w + "then there is nothing more to put back", t.before() == null);
        // the answer to it got lost, but the car has it
        x.r.device.module = q -> {
            if (!q.startsWith("6C 40 F1 3B 82")) m.accept(q);
            else x.m.blocks.put("40 82", q.substring(15));
        };
        t.change(tpm.choices.get(OptionSet.now(tpm) == tpm.choices.get(0) ? 1 : 0));
        look(t, x.r, 9000);
        same(w + "nothing was heard, but it is there", "Changed. The car confirmed it.", t.said);
        x.r.device.module = m;
        // one that is too short
        OptionSet.forget();
        x.m.blocks.put("40 82", "FF FF 01");
        OptionSet.ask(tpm);
        x.r.run(1500, true);
        check(w + "a block that is too short has no way back, and nothing falls over", t.before() == null && OptionSet.word(tpm) != null);
        t.change(tpm.choices.get(0));
        same(w + "and is not written", "FF FF 01", x.m.blocks.get("40 82"));

        // the rear body computer of a real car keeps a block that is shorter than six bytes: what is in it can be read
        OptionSet.forget();
        for (String[] y : new String[][]{{"tap", "Does not have it"}, {"siren", "Does not have it"}, {"tilt", "Does not have it"}, {"motion", "Does not have it"},
                {"locks_1", "Lock, all doors unlock at key off"}, {"locks_2", "Lock, all doors unlock at key off"}}) {
            Book.Option real = b.option("42.set." + y[0]);
            OptionSet.ask(real);
            x.r.run(1500, true);
            same(w + "the real 2006, a manual without siren and tilt sensor: " + real.name, y[1], OptionSet.word(real));
            same(w + "and only the whole blocks can be changed: " + real.name, !y[0].startsWith("locks"), OptionSet.onlyLook(real));
        }
        for (String[] y : new String[][]{{x.m.blocks.get("42 80"), "Does not have it", "Does not have it", "Does not have it", "Does not have it"}, {"00 00 0A", "Does not have it", "Does not have it", "Has it", "Does not have it"}, {"01 00 40 00", "Has it", "Has it", "Does not have it", "Has it"},
                {"01 00", "Not in this car", "Not in this car", "Not in this car", "Has it"}, {"00 00 42 00 00 00", "Does not have it", "Has it", "Does not have it", "Does not have it"}}) {
            x.m.blocks.put("42 80", y[0]);
            OptionSet.forget();
            Book.Option tap = b.option("42.set.tap");
            OptionSet.ask(tap);
            x.r.run(1500, true);
            String[] id = {"tap", "siren", "tilt", "motion"};
            for (int i = 0; i < 4; i++) same(w + "42 80 = " + y[0] + ", " + id[i], y[i + 1], OptionSet.word(b.option("42.set." + id[i])));
            boolean six = y[0].length() == 17;
            check(w + "42 80 = " + y[0] + ": " + OptionSet.why(tap), OptionSet.onlyLook(tap) != six && OptionSet.why(tap).isEmpty() == six && !OptionSet.why(tap).contains("none of these"));
            if (six) continue;
            OptionSet t2 = new OptionSet(tap, p);
            for (Book.Choice c : tap.choices) t2.change(c);
            x.r.run(3000, true);
            check(w + "and nothing is written into it: " + t2.said, !t2.busy() && !t2.changed && x.m.blocks.get("42 80").equals(y[0]));
        }

        // out of a saved file
        x.m.blocks.put("40 80", "FF FF 01 0E 93 00");
        OptionSet.forget();
        OptionSet.ask(drl);
        x.r.run(1500, true);
        FakePrefs saved = new FakePrefs();
        Setups.keep(saved, "40.set.drl", "000000000000", "2026-01-01");
        FakePrefs from = new FakePrefs();
        from.m.put(Setups.BEFORE, Setups.join("", (String) saved.m.get(Setups.BEFORE)));
        OptionSet s = new OptionSet(drl, from);
        check(w + "from a file: it is asked first", s.before() != null && s.before().file && s.before().line("").equals(OptionSet.FILE) && s.before().line("").endsWith("?"));
        check(w + "one of this radio is not asked about", !o.before().file);
        for (String bits : new String[]{"0000000000", "00000000000000", "00000000000000000000", "00000000001G", "000000000010000", "0000000000100000F"}) {
            from.m.put(Setups.BEFORE, "{\"option\":\"40.set.drl\",\"bits\":\"" + bits + "\",\"day\":\"2026-01-01\",\"file\":true}");
            check(w + "from a file: another length or form is none: " + bits, s.before() == null);
        }
        x.over(w);
    }

    // ---------- tires ----------

    /** The page and the car, until it is over. */
    private static void swap(TireSwap t, Rig r) {
        t.look();
        for (int i = 0; i < 300 && t.busy(); i++) {
            r.run(100, true);
            t.look();
        }
        for (int i = 0; i < 20; i++) {
            r.run(100, true);
            t.look();
        }
    }

    private static TireSwap ready(TireSwap t, Rig r) {
        t.ids.ask();
        for (int i = 0; i < 30; i++) {
            r.run(100, true);
            t.look();
        }
        return t;
    }

    private static String ids(JobTests.Bench x) {
        return String.join(" ", x.m.ids).replace(" ", "");
    }

    private static String four(String[] id) {
        return id == null ? "none" : String.join("", id);
    }

    private static final String FOUR = "112233445566778899AABBCC";

    private static void rotate(int kind) {
        String w = KIND[kind] + "rotated: ";
        for (int way = 0; way < Tires.FROM.length; way++) {
            JobTests.Bench x = new JobTests.Bench(kind);
            FakePrefs p = new FakePrefs();
            Job.shelf = new Kept(p);
            String[] was = x.m.ids.clone();
            TireSwap t = ready(new TireSwap(Tires.FROM[way], null, false), x.r);
            check(w + "the question: " + t.big() + " " + t.line(), t.big().equals("Is this right?") && t.can() && t.line().contains("saved first"));
            String promised = four(t.shows());
            t.write();
            swap(t, x.r);
            check(w + Tires.WAY[way] + ": " + t.line(), t.good() && t.big().equals("The car knows it now"));
            for (int i = 0; i < 4; i++) same(w + Tires.WAY[way] + ", the wheel " + Tires.NAME[i], was[Tires.FROM[way][i]], x.m.ids[i]);
            same(w + "as the page said, and the page shows what the car has now", promised + " " + promised, ids(x) + " " + four(t.shows()));
            String[] kept = Kept.tires(p);
            for (int i = 0; i < 4; i++) same(w + "the old numbers are kept", was[i].replace(" ", ""), kept[i]);
            // a second time, half a year later: the way back leads to what was there before that one
            String then = ids(x);
            t = ready(new TireSwap(Tires.FROM[1], null, false), x.r);
            t.write();
            swap(t, x.r);
            same(w + "kept anew", then, four(Kept.tires(p)));
            String over = ids(x);
            t = ready(new TireSwap(null, TireIds.old(), false), x.r);
            t.write();
            swap(t, x.r);
            check(w + "back: " + t.line(), t.good());
            same(w + "as before the last change", then, ids(x));
            same(w + "and what that wrote over can come back too", over, four(TireIds.old()));
            x.over(w);
        }
        brokenOff(kind);
        Job.shelf = null;
    }

    /** One block is refused, the page is left in between, nothing can be read, or the numbers are out of a file. */
    private static void brokenOff(int kind) {
        String w = KIND[kind] + "rotation broken off: ";
        int[] way = Tires.FROM[0];
        for (int until : new int[]{1, 5, 1000}) {
            JobTests.Bench x = new JobTests.Bench(kind);
            FakePrefs p = new FakePrefs();
            Job.shelf = new Kept(p);
            final java.util.function.Consumer<String> m = x.r.device.module;
            final int[] no = {until};
            final boolean[] all = {false};
            x.r.device.module = f -> {
                // 1: the rear one once. 1000: from the first refusal on nothing is taken any more
                if (f.startsWith("6C 86 F1 3B 9") && (all[0] || (f.startsWith("6C 86 F1 3B 9D") && no[0]-- > 0))) {
                    all[0] = until == 1000;
                    x.r.device.hear("6C F1 86 7F 3B 9D 31");
                    return;
                }
                m.accept(f);
            };
            TireSwap t = ready(new TireSwap(way, null, false), x.r);
            t.write();
            swap(t, x.r);
            String has = ids(x), is = w + until + ": ";
            check(is + "it says that it did not work: " + t.line(), t.over() && !t.good() && t.big().equals("It did not work"));
            check(is + "the page shows what the car has now: " + has, four(t.shows()).equals(has));
            check(is + "no word about a button that is not there: " + t.line(), !t.line().contains("Put back"));
            if (until == 1000) {
                check(is + "half of it stands in the car, and that is said", !has.equals(FOUR) && (t.line().contains("could not be put back") || t.line().contains("may have some of")));
                same(is + "the old four are offered", FOUR, four(TireIds.old()));
            } else if (has.equals(FOUR)) check(is + "the car has the old ones: " + t.line(), t.line().contains("old numbers"));
            // "Try again", as often as he likes, never turns them twice and never loses one
            all[0] = false;
            no[0] = 0;
            t.write();
            swap(t, x.r);
            check(is + "Try again: " + t.line(), t.good());
            same(is + "each wheel where he said", "778899AABBCC112233445566", ids(x));
            same(is + "and the first four are the way back", FOUR, four(TireIds.old()));
            t = ready(new TireSwap(null, TireIds.old(), false), x.r);
            t.write();
            swap(t, x.r);
            same(is + "back", FOUR, ids(x));
            x.r.device.module = m;
            x.over(is);
        }
        // the page is left, or reverse gear, between the two writes
        JobTests.Bench x = new JobTests.Bench(kind);
        FakePrefs p = new FakePrefs();
        Job.shelf = new Kept(p);
        TireSwap t = ready(new TireSwap(way, null, false), x.r);
        t.write();
        for (int i = 0; i < 2000 && ids(x).startsWith("112233"); i++) x.r.run(10, true);
        check(w + "the front ones are written", ids(x).startsWith("778899") && ids(x).endsWith("778899AABBCC"));
        t.left("the car is in reverse");
        swap(t, x.r);
        same(w + "left between the two: the car has its old ones, whole", FOUR, ids(x));
        check(w + "and the page that comes back says so: " + t.line(), t.over() && t.line().contains("old numbers"));
        // one that can't even read: what is kept stays the way back
        t.write();
        swap(t, x.r);
        String now = ids(x);
        check(w + "a good one", t.good() && !now.equals(FOUR));
        x.m.silent = true;
        t = new TireSwap(Tires.FROM[1], null, false);
        // which connection this is has been looked at before the numbers count
        t.ids.look();
        t.ids.id = Kept.tires(p);
        t.write();
        swap(t, x.r);
        x.m.silent = false;
        check(w + "nothing could be read: " + t.line(), t.over() && !t.good() && ids(x).equals(now));
        same(w + "the old ones are still offered", FOUR, four(TireIds.old()));
        t = ready(new TireSwap(null, TireIds.old(), false), x.r);
        t.write();
        swap(t, x.r);
        same(w + "and go back", FOUR, ids(x));
        // two wheels with one number: nobody can say which is where
        x.m.ids[2] = x.m.ids[0];
        t = ready(new TireSwap(way, null, false), x.r);
        check(w + "two with one number: " + t.big(), !t.can() && t.big().startsWith("Two wheels"));
        t.write();
        check(w + "then nothing is written", !t.busy() && !t.over());
        x.over(w);

        // out of a saved file of another car
        x = new JobTests.Bench(kind);
        FakePrefs f = new FakePrefs();
        String file = "{\"day\":\"2026-01-01\",\"lf\":\"DE0001\",\"rf\":\"DE0002\",\"rr\":\"DE0003\",\"lr\":\"DE0004\"}";
        f.m.put(Setups.TIRES, Setups.join("", file));
        Job.shelf = new Kept(f);
        check(w + "from a file: no job gets them by itself", TireIds.old() == null && Kept.fromFile(f) != null);
        Job j = Job.begin(RotateJob.back());
        x.until(j, Job.STOPPED, 15000);
        same(w + "and nothing went to the car", FOUR, ids(x));
        t = ready(new TireSwap(null, Kept.fromFile(f), true), x.r);
        check(w + "the page asks: " + t.line(), t.line().endsWith("Are they from this car?") && t.big().endsWith("?") && t.can());
        t.write();
        swap(t, x.r);
        same(w + "after his yes they go", "DE0001DE0002DE0004DE0003 true", ids(x) + " " + t.good());
        same(w + "and what the car had is kept", FOUR, four(TireIds.old()));
        for (String bad : new String[]{"DE001", "DE00011", "DE000G", "de0001", ""}) {
            f.m.put(Setups.TIRES, Setups.join("", file.replace("DE0001", bad)));
            check(w + "from a file: a number of another length or form is none: " + bad, Kept.fromFile(f) == null && TireIds.old() == null);
        }
        x.over(w);
    }

    /** The page was opened with the key off, and then the key goes on. */
    private static void numbers(int kind) {
        String w = KIND[kind] + "sensor numbers: ";
        JobTests.Bench x = new JobTests.Bench(kind);
        x.m.silent = true;
        Tires.Ids n = new Tires.Ids();
        n.ask();
        for (int i = 0; i < 40; i++) {
            x.r.run(100, true);
            n.look();
        }
        check(w + "nothing comes, and the page says why: " + n.why, n.id == null && !n.why.isEmpty());
        x.m.silent = false;
        for (int i = 0; i < 80 && n.id == null; i++) {
            x.r.run(100, true);
            n.look();
        }
        same(w + "then they are there by themselves", "[112233, 445566, 778899, AABBCC]", Arrays.toString(n.id));
        x.m.ids[2] = "01 02 03";
        n.anew();
        check(w + "after something was written the old ones do not count", n.id == null);
        x.r.run(2000, true);
        same(w + "and the new ones come", "010203", n.id == null ? "none" : n.id[2]);
        x.over(w);
        Job.shelf = null;
    }

    private static void teach(int kind) {
        String w = KIND[kind] + "new sensors: ";
        JobTests.Bench x = new JobTests.Bench(kind);
        FakePrefs p = new FakePrefs();
        Job.shelf = new Kept(p);
        JobRun j = new JobRun(JobRun.Kind.TEACH);
        same(w + "what has to be so", 3, j.before().length);
        j.begin();
        LearnJob l = (LearnJob) j.job();
        for (int i = 0; i < 100 && !l.listens(); i++) x.r.run(100, true);
        check(w + "it listens, and the old numbers are safe", l.listens() && x.m.learns && TireIds.old() != null && x.note[0] != null);
        x.m.ids[0] = "01 02 03";
        x.r.run(2500, true);
        same(w + "the first wheel", "true false 010203", l.learned(0) + " " + l.learned(1) + " " + l.id(0));
        x.m.ids[1] = "04 05 06";
        x.r.run(2500, true);
        check(w + "the second one", l.learned(1) && !l.learned(2) && !l.learned(3));
        j.left("the page was left", false);
        x.r.run(700, true);
        check(w + "the page is left: the learning is over", !x.m.learns && x.note[0] == null && j.state() == JobRun.STOPPED);
        same(w + "the way back", "112233", Kept.tires(p)[0]);
        j = new JobRun(JobRun.Kind.TEACH);
        j.begin();
        for (int i = 0; i < 100 && !((LearnJob) j.job()).listens(); i++) x.r.run(100, true);
        l = (LearnJob) j.job();
        // the car takes them in its own order. The first two are the sensors it knew already: only the horn says that it heard them
        same(w + "it waits for the left front", 0, l.wheel());
        j.next(0);
        x.r.run(1500, true);
        j.next(1);
        x.r.run(1500, true);
        check(w + "the driver has heard the horn twice: the right rear", l.wheel() == 3 && l.has(0) && l.has(1) && !l.learned(0));
        x.m.ids[3] = "0A 0B 0C";
        x.r.run(2500, true);
        same(w + "a new number leads on by itself", "2 true", l.wheel() + " " + l.learned(3));
        j.next(3);
        same(w + "a tap for the wheel the car has just heard itself skips nothing", 2, l.wheel());
        j.next(2);
        x.r.run(300, true);
        check(w + "after the last one it ends itself: " + j.said(), j.state() == JobRun.DONE && j.said().contains("right rear"));
        x.r.run(1500, true);
        check(w + "and the car learns no more", !x.m.learns);
        same(w + "what was kept is what was there before this one", "010203 AABBCC", Kept.tires(p)[0] + " " + Kept.tires(p)[3]);
        x.over(w);
        Job.shelf = null;
    }

    private static Tires.Wheel[] wheels(Book b, Rig r, String packet, String modes) {
        final String a = packet, m = modes;
        r.device.module = f -> {
            if (f.equals("6C 86 F1 2A 01 19")) r.device.hear("6C F1 86 6A 19 " + a);
            if (f.equals("6C 86 F1 2A 01 1A")) r.device.hear("6C F1 86 6A 1A " + m);
        };
        Reads x = new Reads();
        x.want(Tires.values(b), 500);
        r.run(2500, true);
        Tires.Wheel[] w = new Tires.Wheel[4];
        for (int i = 0; i < 4; i++) w[i] = Tires.wheel(b, x, i);
        x.stop();
        r.run(100, true);
        return w;
    }

    private static String all(Tires.Wheel[] w) {
        StringBuilder s = new StringBuilder();
        for (Tires.Wheel x : w) s.append(x.state).append(' ').append(x.text).append(' ').append(x.note).append("; ");
        return s + Tires.line(w);
    }

    private static void tires() {
        Book b = book(2006);
        Rig r = car(CABLE);
        // 7 kPa a step: 32 = 224 kPa = 32 psi. In the car's order: left front, right front, right rear, left rear
        same("tires: fine", "1 32 ; 1 32 ; 1 31 ; 1 32 ; All four are fine.", all(wheels(b, r, "20 20 20 1F", "00 00 00 00")));
        same("tires: one is low", "1 32 ; 1 32 ; 2 21 Under 25; 1 32 ; The left rear is low.", all(wheels(b, r, "20 20 20 15", "00 00 00 00")));
        same("tires: too much", "2 45 Over 42; 1 32 ; 1 32 ; 1 32 ; The left front is too high.", all(wheels(b, r, "2C 20 20 20", "00 00 00 00")));
        same("tires: flat, and one is silent", "3 0 Flat; 0 -- No signal yet; 1 32 ; 1 32 ; The left front is flat, and 1 more.", all(wheels(b, r, "00 80 20 20", "00 00 00 00")));
        same("tires: this car, 12/25/2026", "0 -- No signal yet; 0 -- No signal yet; 0 -- No signal yet; 0 -- No signal yet; No sensor has answered. Drive a few minutes and look again.", all(wheels(b, r, "80 80 80 80", "00 00 00 00")));
        r.device.module = null;
        Reads x = new Reads();
        Tires.Wheel[] none = new Tires.Wheel[4];
        for (int i = 0; i < 4; i++) none[i] = Tires.wheel(b, x, i);
        same("tires: nothing was said yet", "0 -- ; 0 -- ; 0 -- ; 0 -- ; ", all(none));
        // the owner's own limits count before GM's
        FakePrefs p = new FakePrefs();
        Limits.load(p);
        Limits.own(p, Limits.TIRE, new Limits.Range(10, 34, 50, Double.NaN, ""));
        same("tires: his own limit", "2 32 Under 34; ", all(wheels(b, r, "20 24 24 24", "00 00 00 00")).substring(0, 15));
        Limits.load(new FakePrefs());
        r.device.module = null;
        for (int[] from : Tires.FROM) {
            int[] s = from.clone();
            Arrays.sort(s);
            check("tires: every wheel comes from one place", Arrays.equals(s, new int[]{0, 1, 2, 3}));
            check("tires: there and back", Arrays.equals(Tires.turned(Tires.turned(from)), from));
        }
        same("tires: he taps where they went", "[1, 2, 3, 0]", Arrays.toString(Tires.turned(new int[]{3, 0, 1, 2})));
        same("tires: a number as people read it", "4A 1F 2C --", Tires.spaced("4A1F2C") + " " + Tires.spaced(null));
    }

    private static void shelf() {
        FakePrefs p = new FakePrefs();
        Kept k = new Kept(p);
        final int[] done = {0};
        k.put("oilLife", "9E", () -> done[0]++);
        k.put("option 40 80", "FF FF 01 0E 93 00", () -> done[0]++);
        k.put("oilLife", "40", () -> done[0]++);
        same("shelf: kept", "3 40 FF FF 01 0E 93 00 null", done[0] + " " + k.get("oilLife") + " " + k.get("option 40 80") + " " + k.get("option 40 82"));
        same("shelf: after a restart", "40", new Kept(new FakePrefs(p.m)).get("oilLife"));
        for (String junk : new String[]{"", "{", "[]", "x\ny", "{\"n\":5}"}) {
            p.m.put(Kept.KEY, junk);
            check("shelf: damaged: " + junk, k.get("oilLife") == null);
            k.put("oilLife", "11", () -> done[0]++);
            same("shelf: and it goes on", "11", k.get("oilLife"));
        }
        k.put(TireIds.OLD, "112233 445566 778899", () -> done[0] = 100);
        check("shelf: three numbers are none", done[0] < 100 && k.get(TireIds.OLD) == null);
        k.put(TireIds.OLD, "112233 445566 778899 AABBCC", () -> done[0] = 100);
        same("shelf: the four numbers, places as they were", "100 112233 445566 778899 AABBCC", done[0] + " " + k.get(TireIds.OLD));
        same("shelf: in the owner's settings in GM's order", "AABBCC 778899", Setups.tires(p).get(0).id[2] + " " + Setups.tires(p).get(0).id[3]);
        k.put(TireIds.CHANGE, "112233 445566 778899 AABBCC 778899 AABBCC 112233 445566", () -> done[0] = 200);
        check("shelf: a change that is under way", done[0] == 200 && k.get(TireIds.CHANGE) != null && new Kept(new FakePrefs(p.m)).get(TireIds.CHANGE).endsWith("445566"));
        k.put(TireIds.CHANGE, "", () -> done[0] = 300);
        check("shelf: and is over", done[0] == 300 && (k.get(TireIds.CHANGE) == null || k.get(TireIds.CHANGE).isEmpty()));
    }

    // ---------- the fans ----------

    private static void fans(int kind) {
        String w = KIND[kind] + "fans: ", id = kind == OLD_BOX ? "01" : "20", low = kind == OLD_BOX ? "000080800000" : "00000000C000", high = kind == OLD_BOX ? "0000C0C00000" : "00000000F000";
        low = kind == OLD_BOX ? low : low.substring(2);
        high = kind == OLD_BOX ? high : high.substring(2);
        // nobody knows the year: only the engine computer says how long they may run
        ThisCar.load(new FakePrefs());
        Engine.year = 0;
        Rig r = car(kind);
        FakePrefs p = new FakePrefs();
        FanPick f = new FanPick(p);
        same(w + "the first time", 10, f.minutes);
        f.tap(Fans.HIGH);
        r.run(1000, true);
        check(w + "a tap only opens it", f.open == Fans.HIGH && on(r, id).isEmpty());
        f.tap(Fans.HIGH);
        same(w + "the same again closes it", Fans.OFF, f.open);
        f.tap(Fans.LOW);
        f.minutes(0);
        same(w + "at least one", 1, f.minutes);
        f.minutes(31);
        same(w + "at most thirty", Fans.most(), f.minutes);
        for (int m : FanPick.quick()) check(w + "the minutes that take one tap are ones it may run", m >= Fans.LEAST && m <= Fans.most());
        same(w + "and the last of them is the most", Fans.most(), FanPick.quick()[FanPick.quick().length - 1]);
        f.minutes(5);
        f.start();
        r.run(2000, true);
        f.look();
        check(w + "they run: " + on(r, id) + Fans.said, on(r, id).equals(low) && f.on() == Fans.LOW && f.left() > (kind == LinkTests.OLD_BOX ? 235000 : 295000) && f.left() <= Fans.most() * 60000L && f.share() > 0.97f);
        f.left("the page was left");
        r.run(60000, true);
        check(w + "they go on while other pages are open", on(r, id).equals(low) && f.open == Fans.LOW);
        // 6: what is only played is another pair of fans
        Car.demo = true;
        FanPick played = new FanPick(new FakePrefs());
        check(w + "6: the demo does not show the real ones", played.on() == Fans.OFF);
        played.tap(Fans.HIGH);
        played.start();
        played.tap(Fans.LOW);
        played.stop();
        Car.demo = false;
        r.run(500, true);
        check(w + "6: and does nothing to them: " + on(r, id), on(r, id).equals(low) && f.on() == Fans.LOW);
        long left = f.left();
        f.tap(Fans.HIGH);
        r.run(1500, true);
        f.look();
        check(w + "the other speed, the same time: " + left + " " + f.left() + " " + on(r, id), on(r, id).equals(high) && f.on() == Fans.HIGH && Math.abs(left - f.left()) < 2500);
        f.stop();
        r.run(1000, true);
        f.look();
        check(w + "stopped, and the panel asks for the time again", on(r, id).isEmpty() && f.on() == Fans.OFF && f.open == Fans.HIGH);
        f.left("the page was left");
        same(w + "left with nothing running: the car is back", Fans.OFF, f.open);
        same(w + "the last time is remembered", "5 " + Fans.LOW, new FanPick(new FakePrefs(p.m)).minutes + " " + Setups.Fans.read(p).speed);
        f.tap(Fans.LOW);
        f.minutes(1);
        f.start();
        r.run(62000, true);
        f.look();
        check(w + "the time is up: " + Fans.said, on(r, id).isEmpty() && f.on() == Fans.OFF && Fans.said.isEmpty());
        f.start();
        r.run(2000, true);
        r.parked = CarLink.parked = true;
        KeyOff.radio(true);
        r.run(700, true);
        check(w + "the key: " + Fans.said, on(r, id).isEmpty() && f.on() == Fans.OFF);
        r.parked = CarLink.parked = false;
        r.run(1000, true);
        clean(w, r);
    }

    // ---------- what can do harm ----------

    private static void care() {
        int with = 0, without = 0, lines = 0;
        for (int year = 2004; year <= 2007; year++) {
            Book b = book(year);
            for (Book.Test t : b.tests()) {
                String c = Care.of(t);
                if (c.isEmpty()) without++;
                else with++;
                boolean own = t.id.endsWith(".oil_reset");
                check("care: " + year + " what the book calls careful has a warning or a line of its own: " + t.id, !t.careful || !c.isEmpty() || !Care.note(t).isEmpty() || own);
                check("care: not both: " + t.id, c.isEmpty() || Care.note(t).isEmpty());
                if (!Care.note(t).isEmpty()) lines++;
                TestRun x = new TestRun(t);
                Car.demo = true;
                x.tap(x.state() == TestRun.RUNS);
                check("care: " + t.id + (c.isEmpty() ? " starts at once" : " asks first, and nothing is on yet"), c.isEmpty() ? x.state() == TestRun.RUNS && !x.asks() : x.state() == TestRun.READY && x.asks() && x.sure() == 1f);
                x.tap(x.state() == TestRun.RUNS);
                check("care: " + t.id + ", the second tap", c.isEmpty() ? x.state() == TestRun.READY : x.state() == TestRun.RUNS && !x.asks());
                x.left("the page was left");
                Car.demo = false;
            }
            for (Book.Option o : b.options()) check("care: " + year + " option " + o.id, o.careful != Care.of(o).isEmpty());
            for (String s : year < 2006 ? new String[]{"28.do.pump", "28.do.valve_lf_in", "40.do.low", "42.do.trunk", "a1.do.win_up", "a6.do.memory_1"} : new String[]{"10.do.starter", "10.do.throttle", "10.do.main_relay", "10.do.crank_learn", "28.do.pump", "40.do.low"})
                check("care: " + year + " one for " + s, b.test(s) != null && !Care.of(b.test(s)).isEmpty());
            for (String s : new String[]{"10.do.fans_low", "10.do.ac", "10.do.fuel_pump", "10.do.seal", "10.do.rev_lock", "28.do.ves_firm"}) check("care: a line, and one tap: " + s, Care.of(b.test(s)).isEmpty() && !Care.note(b.test(s)).isEmpty());
            for (String s : new String[]{"60.do.sweep", "40.do.high", "40.do.horn", "a0.do.lock", "a0.do.win_down", "a0.do.win_peak", "a6.do.lumbar_in"}) check("care: nothing for " + s, (Care.of(b.test(s)) + Care.note(b.test(s))).isEmpty());
        }
        check("care: most have none: " + with + " with a warning, " + lines + " with a line, " + without, with + lines < without / 2);
        for (JobRun.Kind k : JobRun.Kind.values()) same("care: job " + k, k == JobRun.Kind.BLEED || k == JobRun.Kind.CRANK || k.ordinal() >= JobRun.Kind.TRACTION.ordinal(), !Care.of(k).isEmpty());
        Car.demo = true;
        JobRun j = new JobRun(JobRun.Kind.CRANK);
        j.tap();
        check("care: a job asks as well", j.state() == JobRun.BEFORE && j.asks());
        SystemClock.now += Care.SURE_MS;
        check("care: not for ever", !j.asks() && j.sure() == 0f);
        j.tap();
        check("care: then it is the first one again", j.state() == JobRun.BEFORE && j.asks());
        j.left("the page was left", true);
        j.tap();
        check("care: and after the page was left too", j.state() == JobRun.BEFORE);
        j.tap();
        same("care: the second one starts it", JobRun.WORK, j.state());
        // one cylinder at a time, and the next one when the engine runs smoothly again
        Book b = book(2006);
        TestRun one = new TestRun(b.test("10.do.cyl_1")), two = new TestRun(b.test("10.do.cyl_2"));
        one.tap(one.state() == TestRun.RUNS);
        one.look();
        same("care: a cylinder takes one tap", TestRun.RUNS, one.state());
        SystemClock.now += 3000;
        one.look();
        one.tap(one.state() == TestRun.RUNS);
        check("care: the next one has to wait: " + two.rest(), two.rest() > 4000 && two.rest() <= TestRun.SMOOTH_MS);
        two.tap(false);
        same("care: and does not start before that", TestRun.READY, two.state());
        SystemClock.now += TestRun.SMOOTH_MS;
        two.tap(false);
        same("care: then it does", TestRun.RUNS, two.state());
        two.left("the page was left");
        check("care: other tests do not wait for it", new TestRun(b.test("10.do.ac")).rest() == 0);
        SystemClock.now += TestRun.SMOOTH_MS;
        Car.demo = false;
    }

    // ---------- what the finger finds ----------

    private static final int[] START = {40, 376, 460, 448}, CORNER = {868, 21, 984, 67};

    private static boolean tap(Taps t, float x, float y, long at) {
        return t.takes(Taps.DOWN, x, y, at) & t.takes(Taps.UP, x, y, at + 50);
    }

    private static void taps() {
        Taps t = new Taps();
        check("taps: nothing is on the screen yet", !tap(t, 100, 400, 1000000));
        t.shows(5000);
        t.place("go", "Start", START, 5000);
        t.place("stop", "Stop", CORNER, 5000);
        // the first tap has opened the page, the second one of the same finger was meant for the list that was there
        for (long at : new long[]{4700, 5000, 5150, 5399}) {
            check("taps: the second one of a double tap is not for the new page: " + at, !t.takes(Taps.DOWN, 100, 400, at));
            check("taps: and its end is not either, whenever it comes", !t.takes(Taps.UP, 100, 400, at + 700));
        }
        check("taps: after a moment it is", tap(t, 100, 400, 5400));
        t.shows(5500);
        t.place("go", "Start", START, 5500);
        check("taps: the same buttons are no news", tap(t, 100, 400, 5510));
        // a finger is down on "Start" when it becomes "Stop": that touch is over
        check("taps: down on Start", t.takes(Taps.DOWN, 100, 400, 6000));
        t.place("go", "Stop", START, 6020);
        check("taps: something else came under the finger: this touch is over", !t.takes(2, 100, 400, 6030) && !t.takes(Taps.UP, 100, 400, 6040));
        check("taps: another word on the button is another button", !tap(t, 100, 400, 6300) && tap(t, 100, 400, 6420));
        // it is about that place only: Stop in its corner works whatever changes elsewhere
        t.place("go", "Next", START, 7000);
        check("taps: the corner works all the time", tap(t, 900, 40, 7010));
        check("taps: down in the corner", t.takes(Taps.DOWN, 900, 40, 7600));
        t.place("go", "Done", START, 7610);
        check("taps: and that touch goes on", t.takes(Taps.UP, 900, 40, 7650));
        // gone, or somewhere else: what stands there now has just come too
        t.place("go", null, START, 9000);
        check("taps: where a button has just gone", !tap(t, 100, 400, 9100) && tap(t, 100, 400, 9400));
        t.place("go", "Done", new int[]{500, 100, 600, 200}, 9900);
        check("taps: where it has just come", !tap(t, 550, 150, 9950) && tap(t, 550, 150, 10300));
        t.takes(Taps.DOWN, 100, 100, 12000);
        t.news(12010);
        check("taps: a new page ends every touch", !t.takes(Taps.UP, 100, 100, 12050) && !tap(t, 900, 40, 12100) && tap(t, 900, 40, 12500));
    }

    /** 23: a job that went well has nothing of the engine any more only when the engine has said so. */
    private static void released(int kind) {
        String w = KIND[kind] + "23: ";
        JobTests.Bench x = new JobTests.Bench(kind);
        ecu(x.r).values.put("000C", "0CE4");
        x.r.device.hear("88 29 10 02 00 00");
        x.r.run(6000, true);
        // it hears the end of it at once, the second time, or only after so long that the page has given up on it
        for (int deaf : new int[]{0, 1, 4}) {
            JobRun j = new JobRun(JobRun.Kind.TIMING);
            j.tap();
            j.tap();
            check(w + "it runs", until(j, x.r, "Spark 1 degree later", 12000));
            int early = 0;
            for (int i = 0; i < 900 && j.state() == JobRun.WORK; i++) {
                if (j.job().left() < 500) ecu(x.r).offs = Math.max(ecu(x.r).offs, deaf);
                x.r.device.hear("88 29 10 02 00 00");
                x.r.run(100, true);
                j.look();
                if (j.job().left() < 500) deaf = 0;
            }
            boolean gaveUp = j.state() == JobRun.STOPPED;
            check(w + "its time is up: " + j.said(), j.state() == JobRun.DONE || j.said().contains("does not answer"));
            for (int i = 0; i < 80; i++) {
                if (!on(x.r, "10").isEmpty() && (j.words().big.contains("back to normal") || j.words().line.contains("off again"))) early++;
                x.r.run(50, true);
            }
            same(w + "\"back to normal\" while the engine still has it: so often", 0, early);
            check(w + "and then it is: " + on(x.r, "10") + j.words().line, on(x.r, "10").isEmpty() && (gaveUp ? j.words().line.contains("Everything is off again.") : j.words().big.contains("back to normal")));
            j.left("the page was left", false);
            x.r.run(1500, true);
        }
        x.over(w);
    }

    // ---------- one car, and then another one ----------

    /** What Codex has found in 3.0.0, by its numbers: demo data that ends while a page is open, and things said that nobody knows. */
    private static void codex() {
        Book b = book(2006);
        // 1: the first tap in the demo, the second one with the real car
        Car.demo = true;
        TestRun t = new TestRun(b.test("28.do.pump"));
        JobRun j = new JobRun(JobRun.Kind.CRANK);
        t.tap(false);
        j.tap();
        check("1: both ask", t.asks() && j.asks());
        Car.demo = false;
        check("1: the demo is over, and so is the question", !t.asks() && !j.asks());
        t.tap(false);
        j.tap();
        check("1: the next tap is the first one again", t.state() == TestRun.READY && t.asks() && j.state() == JobRun.BEFORE && j.asks());
        World.anew();
        check("1: another connection too", !t.asks() && !j.asks());

        // 2: "Stop" stands on the button, and the time has run out right before the tap
        Car.demo = true;
        FakePrefs p = new FakePrefs();
        TestRun fans = new TestRun(b.test("10.do.fans_low"));
        fans.start();
        SystemClock.now += fans.seconds() * 1000L + 10;
        fans.look();
        fans.tap(true);
        same("2: a button that says Stop starts nothing", TestRun.READY, fans.state());
        // 6: fans that are only played never touch the real ones
        FanPick f = new FanPick(p);
        f.tap(Fans.LOW);
        f.start();
        f.stop();
        check("6: played, stopped", f.on() == Fans.OFF && Fans.said.isEmpty());

        // 4: nobody gives full throttle because of demo data
        j = new JobRun(JobRun.Kind.CRANK);
        j.begin();
        for (int i = 0; i < 100 && !j.words().buttons.equals("") && !(j.words().big.contains("full throttle")); i++) {
            SystemClock.now += 500;
            j.look();
            if (j.words().big.equals("Start the engine")) j.choose(0);
        }
        check("4: " + j.words().big + " / " + j.words().line, j.words().big.contains("would") && j.words().line.contains("leave the gas pedal alone"));

        // 20: what was only played is no result of the real car
        for (JobRun.Kind k : new JobRun.Kind[]{JobRun.Kind.OIL, JobRun.Kind.TEACH, JobRun.Kind.SELF_TEST}) {
            j = new JobRun(k);
            j.begin();
            for (int i = 0; i < 400 && j.state() == JobRun.WORK; i++) {
                SystemClock.now += 500;
                j.look();
                if (k == JobRun.Kind.OIL && j.words().buttons.length > 0) j.choose(0);
            }
            check("20: played to its end: " + k, j.state() == JobRun.DONE);
            Car.demo = false;
            j.look();
            check("20: the real car is there: no result of the demo: " + k + " " + j.words().big, j.state() == JobRun.BEFORE);
            Car.demo = true;
        }

        // 20: neither is what a test or an option has said in the demo
        fans = new TestRun(b.test("10.do.fuel_pump"));
        fans.start();
        SystemClock.now += fans.seconds() * 1000L + 10;
        fans.look();
        Book.Option drl = b.option("40.set.drl");
        OptionSet only = new OptionSet(drl, p);
        only.change(drl.choices.get(OptionSet.now(drl) == drl.choices.get(1) ? 2 : 1));
        only.look();
        check("20: said in the demo: " + fans.note + " " + only.said, fans.note.contains("off again") && only.changed && only.said.contains("only here"));
        Car.demo = false;
        fans.look();
        only.look();
        same("20: and gone with it", "//false", fans.note + "/" + only.said + "/" + only.changed);
        Car.demo = true;
        only.change(only.before());

        // 21: the four made-up numbers are not offered to the real car
        TireSwap swap = new TireSwap(Tires.FROM[0], null, false);
        swap.ids.ask();
        swap.look();
        check("21: made up, for the demo", swap.can());
        Car.demo = false;
        swap.look();
        check("21: with the real car they are gone", swap.ids.id == null && !swap.can());
        swap.ids.id = new String[]{"112233", "445566", "778899", "AABBCC"};
        World.anew();
        swap.write();
        check("21: and those of another connection as well", !swap.busy() && swap.ids.id == null);

        // 11, 12: only who has answered knows that he has none
        Codes.forget();
        Codes.readAt = SystemClock.now;
        Codes.found.put("28", new ArrayList<String>());
        check("11: some have not answered: " + Tech2.all(), Tech2.all().startsWith("No trouble codes, ") && Tech2.all().endsWith(" did not answer"));
        List<Tech2.Hit> l = Tech2.search(b, "P0300", Tech2.scan());
        same("12: the engine computer is silent", "No answer", l.get(l.size() - 1).where);
        l = Tech2.search(b, "check engine light", Tech2.scan());
        same("12: and nobody says that nothing is stored", "The engine computer did not answer", l.get(0).name);
        same("12: a code of the brakes", "Not stored", Tech2.absent("C0196", Tech2.scan()));
        same("12: a body code can be anywhere", "Not found", Tech2.absent("B2645", Tech2.scan()));
        for (String[] c : Tech2.TILES) for (int i = 1; i < c.length; i++) if (!c[i].equals("80")) Codes.found.put(c[i], new ArrayList<String>());
        same("11: all but the one that was taken out", "No trouble codes", Tech2.all());
        // 26: another car, another year or another reading is another search
        String one = Tech2.state(b);
        Codes.readAt += 1000;
        check("26: read again", !one.equals(Tech2.state(b)));
        one = Tech2.state(b);
        World.anew();
        check("26: another connection", !one.equals(Tech2.state(b)));
        check("26: another year", !Tech2.state(b).equals(Tech2.state(book(2004))));
        book(2006);
        Codes.forget();

        // his own: what has the word in its name comes first
        l = Tech2.search(b, "fan", Tech2.scan());
        check("fan: engine fans before the blower: " + names(l), l.get(0).name.startsWith("Engine fans") && names(l).indexOf("Engine fans, high") < names(l).indexOf("Blower motor"));

        // 17: in the packet the bit of the fault is part of the pressure, and with it the book has no number
        Rig r = car(CABLE);
        same("17: fault and an old number", "1 32 ; 0 -- No signal yet; 1 32 ; 1 32 ; No signal from the right front sensor.", all(wheels(b, r, "20 A0 20 20", "00 00 00 00")));
        // 18, 19: an answer that is too old is news too, and one of before counts for nothing
        r.device.module = q -> {
            if (q.equals("6C 86 F1 2A 01 19")) r.device.hear("6C F1 86 6A 19 20 20 20 20");
        };
        Reads x = new Reads();
        x.want(Arrays.asList(b.value("86.tire_lf")), 500);
        r.run(1500, true);
        same("18: there", "32", x.text(b.value("86.tire_lf")));
        x.stop();
        int n = x.news();
        same("18: nothing new", n, x.news());
        SystemClock.now += 6100;
        check("18: too old, and the list is drawn again", x.news() == n + 1 && x.news() == n + 1 && x.text(b.value("86.tire_lf")).equals("--"));
        x.want(Arrays.asList(b.value("86.tire_lf")), 500);
        r.run(1500, true);
        x.forget();
        same("19: the wheels have changed places", "--", x.text(b.value("86.tire_lf")));
        r.device.module = null;
        clean("codex", r);
        for (int kind : new int[]{CABLE, BOX_AND_CABLE}) {
            blocks(kind);
            released(kind);
        }

        // 8: whose numbers they are and what they are is read in one go
        final String his = "{\"day\":\"2026-01-01\",\"lf\":\"DE0001\",\"rf\":\"DE0002\",\"rr\":\"DE0003\",\"lr\":\"DE0004\"}";
        final int[] reads = {0};
        // a saved copy is put back in between: the first time it is this car's own list, from then on the one out of the file
        android.content.SharedPreferences two = (android.content.SharedPreferences) java.lang.reflect.Proxy.newProxyInstance(Tech2Tests.class.getClassLoader(),
                new Class<?>[]{android.content.SharedPreferences.class}, (q, m, a) -> {
            HashMap<String, Object> all = new HashMap<String, Object>();
            all.put(Setups.TIRES, reads[0]++ == 0 ? his : Setups.join("", his.replace("DE000", "CC000")));
            return all;
        });
        String got = new Kept(two).get(TireIds.OLD);
        check("8: no number out of the file goes through as his own: " + got, got == null || !got.contains("CC"));
        ThisCar.load(new FakePrefs());
    }

    /** 5, 7, 14, 15, 16, 28: the options, when the car or the answer is another one than the page thinks. */
    private static void blocks(int kind) {
        String w = KIND[kind] + "options once more: ";
        Book b = book(2006);
        Book.Option drl = b.option("40.set.drl"), fog = b.option("40.set.fog");
        JobTests.Bench x = new JobTests.Bench(kind);
        FakePrefs p = new FakePrefs();
        Job.shelf = new Kept(p);
        OptionSet.forget();
        ServiceLog.load(p);
        // 28: nobody has asked on this connection yet
        OptionSet.look(drl);
        x.r.run(1500, true);
        same(w + "28: a page that stays open asks by itself", "On, United States", OptionSet.word(drl));
        // 16: asked, then another connection, and only then the answer
        OptionSet.ask(drl);
        OptionSet.forget();
        x.r.run(1500, true);
        same(w + "16: an answer of before says nothing", "--", OptionSet.word(drl));
        // 14: it had one, and now it does not answer any more
        OptionSet.ask(drl);
        x.r.run(1500, true);
        x.m.silent = true;
        OptionSet.ask(drl);
        x.r.run(4500, true);
        same(w + "14: the old one is not \"Now\"", "No answer", OptionSet.word(drl));
        x.m.silent = false;
        SystemClock.now += 5000;
        OptionSet.look(drl);
        x.r.run(1500, true);
        // 15: its neighbor in the block is changed by somebody else, then this one here
        OptionSet o = new OptionSet(drl, p);
        same(w + "15: before", "On, United States United States", OptionSet.word(drl) + " " + OptionSet.word(fog));
        x.m.blocks.put("40 80", "FF FF 01 0E 9F 00");
        String other = fog.now(Signals.bytes("FF FF 01 0E 9F 00")).name;
        o.change(drl.choices.get(3));
        look(o, x.r, 4000);
        same(w + "15: the block as the car has it", "FF FF 01 0E 8F 00", x.m.blocks.get("40 80"));
        same(w + "15: and the page says the same", "Off " + other, OptionSet.word(drl) + " " + OptionSet.word(fog));
        // 5: "put it back" stood there in the demo or for another car
        OptionSet.Way way = o.before();
        check(w + "5: there is one", way != null && way.counts());
        Car.demo = true;
        check(w + "5: not in the demo", !way.counts());
        Car.demo = false;
        World.anew();
        o.change(way);
        x.r.run(1500, true);
        check(w + "5: not for another car", !o.busy() && x.m.blocks.get("40 80").equals("FF FF 01 0E 8F 00"));
        // 7: all of the block goes back: without the book nobody can say what that is
        x.m.blocks.put("40 80", "FF FF 01 0E F3 00");
        p = new FakePrefs();
        Job.shelf = new Kept(p);
        OptionSet.forget();
        OptionSet.ask(drl);
        x.r.run(1500, true);
        o = new OptionSet(drl, p);
        o.change(drl.choices.get(3));
        look(o, x.r, 4000);
        for (Book.Option q : b.options()) if (q.ask.equals(drl.ask) && q != drl) {
            OptionSet s = new OptionSet(q, p);
            Book.Choice now = OptionSet.now(q);
            for (Book.Choice c : q.choices) if (c != now) {
                s.change(c);
                look(s, x.r, 4000);
                break;
            }
        }
        way = o.before();
        int n = 0;
        for (Book.Option q : b.options()) if (q.ask.equals(drl.ask) && q != drl) {
            check(w + "7: it is named: " + q.name, way != null && way.also.contains(q.name));
            n++;
        }
        check(w + "7: " + n + " others, and one of them is careful", n > 4 && way != null && way.careful && way.choice == null);
        ThisCar.choose(2004);
        check(w + "7: while the book is read again none is offered", Tech2.book() != null || o.before() == null);
        book(2006);
        check(w + "7: then it is", o.before() != null);
        x.over(w);
        Job.shelf = null;
        OptionSet.forget();
    }

    // ---------- the settings, and demo data ----------

    private static void settings() {
        HashMap<String, Object> have = new HashMap<String, Object>();
        FakePrefs p = new FakePrefs(have);
        Kept k = new Kept(p);
        k.put("oilLife", "9E", () -> { });
        k.put(TireIds.OLD, "112233 445566 778899 AABBCC", () -> { });
        Setups.keep(p, "40.set.drl", "000000001000", "2026-12-25");
        new FanPick(p).start();
        FanPick f = new FanPick(p);
        f.open = Fans.LOW;
        f.minutes(17);
        Car.demo = true;
        f.start();
        Car.demo = false;
        p.edit().putString("tech2Watch", "10.coolant 28.v_lf_in").apply();
        Map<String, ?> before = p.getAll();
        Map<String, Object> to = AllSettings.steps(before);
        Map<String, Object> after = AllSettings.with(before, to);
        for (String s : new String[]{"tech2Watch", Kept.KEY, Setups.TIRES, Setups.BEFORE, "fanMinutes", "fanSpeed"}) {
            check("settings: " + s + " is there", before.containsKey(s));
            same("settings: an update leaves it: " + s, before.get(s), after.get(s));
        }
        try {
            String copy = AllSettings.copy(before, "2.3.0", false);
            Map<String, Object> back = AllSettings.back(copy, new HashMap<String, Object>(), false);
            for (String s : new String[]{"tech2Watch", "fanMinutes", "fanSpeed"}) same("settings: a copy brings it back: " + s, before.get(s), back.get(s));
            check("settings: the sensor numbers come back, marked", String.valueOf(back.get(Setups.TIRES)).contains("112233") && Setups.tires(new FakePrefs(back)).get(0).fromFile);
            check("settings: how the car's options were too", Setups.before(new FakePrefs(back)).size() == 1);
            check("settings: whole blocks of this one car never leave it", !copy.contains(Kept.KEY) && !copy.contains("9E"));
            String own = AllSettings.copy(before, "2.3.0", true);
            same("settings: the launcher's own second copy has them", before.get(Kept.KEY), AllSettings.back(own, new HashMap<String, Object>(), true).get(Kept.KEY));
        } catch (org.json.JSONException e) {
            check("settings: " + e, false);
        }
    }

    /** All readings of the demo are of one car at one moment: it stands, is warm and idles, and it has the codes the demo shows. */
    /** The demo is a CTS-V with a manual for the United States: steering wheel on the left, and it does not have what this car never had. */
    private static void demoSetup(Book b) {
        int not = 0;
        for (Book.Option o : b.options()) {
            // as it is before somebody changes something there
            Book.Choice c = Pretend.set(o);
            same("demo, " + b.year + ": it says what it is set to, " + o.id, c.name, o.now(o.with(new int[o.mask.length], c)).name);
            String want = o.id.equals("40.set.rhd") ? "Left" : o.id.endsWith(".set.car") ? "CTS" : o.id.equals("40.set.country") ? "United States" : o.id.equals("80.set.export") ? "No" : null;
            boolean has = o.choices.get(0).name.equals("Has it");
            if (has) want = o.fitted ? "Has it" : "Does not have it";
            if (has && !o.fitted) not++;
            if (want != null) same("demo, " + b.year + ": " + o.name, want, c.name);
        }
        check("demo, " + b.year + ": tap shift, siren, tilt and motion sensor: " + not, not == (b.year >= 2006 ? 7 : 6));
        Book.Option wheel = b.option("40.set.rhd");
        OptionSet.forget();
        same("demo, " + b.year + ": and the page says it", "Left", OptionSet.word(wheel));
    }

    /** Troubleshooting shows the same car as Tech 2: the same codes, now or from before. */
    private static void demoCodes() {
        Map<String, List<Tech2.Trouble>> there = CodeSort.read();
        int with = 0;
        for (Book.Computer c : book(2006).computers()) {
            List<Tech2.Trouble> l = Tech2.codes(c.id);
            if (l != null && !l.isEmpty()) with++;
            java.util.TreeSet<String> here = new java.util.TreeSet<String>(), other = new java.util.TreeSet<String>();
            if (l != null) for (Tech2.Trouble t : l) here.add(t.code + (t.now ? " now" : " old"));
            if (there.containsKey(c.id)) for (Tech2.Trouble x : there.get(c.id)) other.add(x.code + (x.now ? " now" : " old"));
            same("demo, codes of " + c.name + " on both pages", here, other);
        }
        check("demo: " + with + " computers have codes", with > 1);
    }

    private static void demoCar() {
        demoCodes();
        for (int year = 2004; year <= 2007; year++) demoSetup(book(year));
        for (int year = 2004; year <= 2007; year++) {
            Book b = book(year);
            HashMap<String, Double> n = new HashMap<String, Double>();
            // "Shows" of a gauge has the same car: what nobody knows is not 0 there
            GaugeValues shows = new GaugeValues(b);
            for (Book.Value v : b.values()) {
                GaugeValue g = AskList.not(v.ask) != null ? null : shows.find(v.id);
                // the ones the launcher hears by itself have their numbers from Car.tick(), which stands still here
                if (g == null || g.book == null || GaugeFeed.alone(g)) continue;
                String t = Pretend.text(v), there = g.text(GaugeDemo.now(g));
                same("demo, " + year + ", " + v.id + ": Tech 2 says " + t + ", Shows " + there, t.equals("--"), there.equals("--"));
            }
            for (int when = 0; when < 5; when++) {
                SystemClock.now += 1700;
                double rpm = Pretend.number(b.value("10.rpm"));
                for (Book.Value v : b.values()) {
                    // the airbag computer is asked for nothing but its codes
                    if (AskList.not(v.ask) != null && !v.id.equals(Book.WIDEBAND)) continue;
                    double x = Pretend.number(v);
                    String t = Pretend.text(v), w = "demo, " + year + ", " + v.id + " = " + t + ": ";
                    n.put(v.id, x);
                    boolean silent = Tech2.codes(v.computer.id) == null;
                    if (silent) {
                        same(w + "its computer does not answer", "--", t);
                        continue;
                    }
                    boolean word = v.kind == Book.Kind.WORD || v.kind == Book.Kind.SWITCH;
                    if (word) check(w + "one of its words", v.says().isEmpty() ? t.equals("--") : v.says().contains(t));
                    else if (!v.id.equals(Book.WIDEBAND) && !v.id.startsWith("86.tire_")) check(w + "somebody has thought about it", !Double.isNaN(x) && !t.equals("--") && x >= Math.min(0, v.lo) - 1e-9 && x <= v.hi + 1e-9 || v.kind == Book.Kind.COUNT);
                    if (v.unit.equals("mph") && !v.id.startsWith("28.f")) same(w + "it stands", "0", t);
                    if (v.name.startsWith("Battery voltage")) check(w + "the alternator charges", x >= 13.9 && x <= 14.3);
                    if (v.name.startsWith("Ignition voltage")) check(w + "and so does this one", x >= 13.7 && x <= 14.3);
                    if (v.id.endsWith(".id_year")) same(w + "the year of the car", String.valueOf(year), t);
                    if (v.id.endsWith("key_on")) same(w + "the key is on", "On", t);
                    if (v.name.startsWith("RPM")) check(w + "one engine speed", Math.abs(x - rpm) < 40);
                    if (v.name.startsWith("Wiring,")) same(w + "nothing is broken", "OK", t);
                }
                for (String[] two : new String[][]{{"10.coolant", "99.coolant"}, {"10.outside", "99.outside"}, {"10.ac_press", "99.ac_press"}, {"10.torque", "28.torque"}}) if (n.containsKey(two[0]) && n.containsKey(two[1]))
                    check("demo, " + year + ": " + two[0] + " " + n.get(two[0]) + " and " + two[1] + " " + n.get(two[1]) + " are the same thing", Math.abs(n.get(two[0]) - n.get(two[1])) < 1.5);
                for (String zero : new String[]{"10.pedal", "10.pedal_avg", "10.knock", "10.shaft", "28.press", "28.pedal_way", "28.pump_volts", "28.yaw", "28.side_g", "a0.window_amps", "a6.amps"})
                    if (n.containsKey(zero)) check("demo, " + year + ": " + zero + " is 0 in a car that stands: " + n.get(zero), Math.abs(n.get(zero)) < 1e-9);
                if (n.containsKey("10.vacuum")) check("demo, " + year + ": the vacuum is what the outside has more than the intake", Math.abs(n.get("10.baro") - n.get("10.map") - n.get("10.vacuum")) < 0.8);
                check("demo, " + year + ": the codes of now, and the light", Pretend.text(b.value("10.mil")).equals("On") && (!n.containsKey("10.misfire") || n.get("10.misfire") > 0));
                check("demo, " + year + ": idling closed loop with the parking brake on", Pretend.text(b.value("10.loop")).equals("Closed loop") && Pretend.text(b.value("60.park_brake")).equals("On"));
            }
        }
        book(2006);
    }

    /** With demo data on every page works, and nothing of it reaches the car or the owner's settings. */
    private static void demo() {
        Rig r = car(CABLE);
        Rig.Ecu e = ecu(r);
        Book b = book(2006);
        FakePrefs p = new FakePrefs();
        Job.shelf = new Kept(p);
        r.run(1000, true);
        Car.demo = true;
        int bus = r.device.onBus.size(), engine = e.told.size();
        same("demo: the codes", "Engine: 2 now, 1 old. 1 other computer has old codes", Tech2.all());
        for (Book.Test t : b.tests()) {
            TestRun x = new TestRun(t);
            x.start();
            check("demo: it runs: " + t.id, x.state() == TestRun.RUNS && x.moves() == null);
            if (t.id.equals("10.do.fans_low")) same("demo: and the reading shows it", "On", new Reads().text(b.value("10.fan_1")));
            SystemClock.now += x.seconds() * 1000L + 10;
            x.look();
            check("demo: and ends: " + t.id, x.state() == TestRun.READY && x.note.contains(t.once ? "only here" : "off again"));
            SystemClock.now += TestRun.SMOOTH_MS;
        }
        for (JobRun.Kind k : JobRun.Kind.values()) {
            if (k == JobRun.Kind.ROTATE) continue;
            for (int fobs = 0; fobs < (k == JobRun.Kind.FOBS ? 4 : 1); fobs++) {
                JobRun j = new JobRun(k);
                j.begin();
                int steps = 0;
                while (j.state() == JobRun.WORK && steps++ < 2000) {
                    j.look();
                    JobRun.Words w = j.words();
                    if (k != JobRun.Kind.TEACH) said(j, w);
                    if (w.buttons.length > 0) j.choose(Math.min(fobs, w.buttons.length - 1));
                    SystemClock.now += 500;
                }
                check("demo: to its end: " + k + " " + steps, j.state() == JobRun.DONE);
            }
            JobRun j = new JobRun(k);
            j.begin();
            j.left("the page was left", false);
            same("demo: left: " + k, JobRun.STOPPED, j.state());
        }
        for (Book.Option o : b.options()) {
            OptionSet x = new OptionSet(o, p);
            String was = OptionSet.word(o);
            // another one than it has
            Book.Choice other = o.choices.get(o.choices.get(1).name.equals(was) ? 0 : 1);
            x.change(other);
            same("demo: changed, " + o.id, other.name + ", before " + was, OptionSet.word(o) + ", before " + (x.before() == null ? "nothing" : x.before().name));
            x.change(x.before());
            check("demo: and back: " + o.id + ", " + was + ", " + OptionSet.word(o) + ", " + (x.before() == null ? "" : x.before().name), x.before() == null && OptionSet.word(o).equals(was));
        }
        TestRun half = new TestRun(b.test("10.do.fans_low"));
        half.start();
        JobRun job = new JobRun(JobRun.Kind.BLEED);
        job.begin();
        Car.demo = false;
        half.look();
        job.look();
        check("demo: the car is there: nothing made up goes on", half.state() == TestRun.READY && job.state() == JobRun.STOPPED && !Job.busy());
        Car.demo = true;
        FanPick f = new FanPick(new FakePrefs());
        f.tap(Fans.HIGH);
        f.start();
        f.tap(Fans.LOW);
        check("demo: the fans", f.on() == Fans.LOW && f.left() == 600000);
        SystemClock.now += 600001;
        f.look();
        same("demo: their time is up", Fans.OFF, f.on());
        for (Book.Value v : b.values()) {
            String t = Pretend.text(v);
            check("demo: a reading for " + v.id + ": " + t, t != null && !t.isEmpty() && !t.contains("NaN"));
        }
        demoCar();
        HashSet<String> lines = new HashSet<String>();
        for (int i = 0; i < 4; i++) {
            Pretend.tires = i;
            Tires.Wheel[] w = new Tires.Wheel[4];
            for (int k = 0; k < 4; k++) w[k] = Tires.wheel(b, new Reads(), k);
            lines.add(Tires.line(w));
        }
        check("demo: four kinds of tires: " + lines, lines.size() == 4 && lines.contains("The left rear is low.") && lines.contains("No signal from the right front sensor, and 1 more."));
        Pretend.tires = -1;
        Handler.run();
        check("demo: nothing is waiting to go out", Trial.state != Trial.ON && !Job.busy() && Fans.on() == Fans.OFF && !Sender.holding());
        Car.demo = false;
        r.run(3000, true);
        for (String x : r.device.onBus.subList(bus, r.device.onBus.size())) check("demo: nothing of it went out: " + x, !x.contains(" AE ") && !x.contains(" 3B ") && !x.contains(" F1 14"));
        for (String x : e.told.subList(engine, e.told.size())) check("demo: nothing went to the engine: " + x, !x.startsWith("AE") && !x.startsWith("3B"));
        check("demo: and nothing of it stays in the owner's settings: " + p.m.keySet(), p.m.isEmpty());
        Job.shelf = null;
    }
}
