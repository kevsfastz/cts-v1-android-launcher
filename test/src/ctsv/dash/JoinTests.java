package ctsv.dash;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/** What one part of the launcher has to know from another: made by different hands, so nobody's own tests look at it. */
final class JoinTests {
    private JoinTests() {
    }

    private static void check(String what, boolean ok) {
        Tests.check(what, ok);
    }

    private static void same(String what, Object want, Object got) {
        Tests.same(what, want, got);
    }

    static void all() throws Exception {
        cleared();
        fluids();
        fansRun();
        lights();
        vehicle();
        limits();
        units();
        demo();
        book();
        names();
        shift();
        trace();
        Car.demo = false;
        Units.metric = false;
        ThisCar.load(new FakePrefs());
        ServiceLog.load(new FakePrefs());
        Limits.load(new FakePrefs());
    }

    private static String kinds() {
        List<String> l = new ArrayList<String>();
        for (ServiceLog.Entry e : ServiceLog.entries()) l.add(e.kind() + (e.code().isEmpty() ? "" : " " + e.code()) + (e.kind().equals("clear") ? " " + e.note() : ""));
        return String.join(", ", l);
    }

    /** The engine of 2006 is cleared on its own network, where nobody hears "54": the service log has to be told there too. */
    private static void cleared() {
        for (int kind : new int[]{LinkTests.CABLE, LinkTests.BOX_AND_CABLE, LinkTests.OLD_BOX}) {
            Rig r = LinkTests.car(kind);
            // which engine this is was found out by somebody else before
            Asks.once(Engine.ASK, new LinkTests.Got());
            r.run(3000, true);
            ServiceLog.load(new FakePrefs());
            boolean own = kind != LinkTests.OLD_BOX;
            r.device.answers.put(Codes.READ_ALL, own ? "6C F1 28 59 00 00 FF" : "6C F1 10 59 03 00 52");
            if (own) LinkTests.ecu(r).codes.add("03000012");
            Codes.readAll();
            r.run(6000, true);
            same("the code of the engine stands in the log", "code P0300", kinds());
            if (!own) r.device.answers.put("6C 10 F1 14", "6C F1 10 54");
            check("cleared", Codes.clear("10"));
            r.run(2500, true);
            same("and that it was cleared", "clear Engine, code P0300", kinds());
            if (own) LinkTests.ecu(r).codes.add("03000012");
            Codes.readAll();
            r.run(6000, true);
            same("it is back: that is news", "code P0300, clear Engine, code P0300", kinds());
        }
    }

    /** What the launcher asks by itself has to be the thing the book has in that year. */
    private static void fluids() {
        String[] id = {"99.low_coolant", "28.fluid", "40.washer"};
        for (int y = 2004; y <= 2007; y++) {
            FakePrefs p = new FakePrefs();
            p.m.put("carYear", y);
            ThisCar.load(p);
            Fluids.load(p);
            Fluids.asks = Says.ASKER;
            Fluids.lost();
            Says.asked.clear();
            Says.says.clear();
            Fluids.engine(true);
            for (int i = 0; i < 1200; i++) {
                android.os.SystemClock.now += 100;
                android.os.Handler.run();
            }
            for (Fluids.Fluid f : Fluids.Fluid.values()) {
                Book.Value v = Book.of(y).value(id[f.ordinal()]);
                check(y + ": " + f + " is not asked where the book does not have it", Says.asked.contains(f.ask) == (f.on && v != null));
                if (v == null) continue;
                int[] low = new int[6], fine = new int[6];
                low[f.at] = f.mask;
                same(y + ": " + f + ", the same question", v.ask, f.ask);
                check(y + ": " + f + ", and the same answer: " + v.text(low, false) + ", " + v.text(fine, false), v.text(low, false).equals("Low") && !v.text(fine, false).equals("Low"));
            }
            Fluids.lost();
        }
        Fluids.asks = Fluids.ASKS;
    }

    /** The fans go on while he looks at other pages: a test of the engine that can't begin says what is in its way. */
    private static void fansRun() {
        for (int kind = 0; kind < 3; kind++) {
            Rig r = LinkTests.car(kind);
            Fans.start(Fans.LOW, 10);
            r.run(4000, true);
            same("the fans run", Fans.LOW, Fans.on());
            String on = Book.of(kind == LinkTests.OLD_BOX ? 2005 : 2006).test("10.do.fans_high").on;
            Trial.start(on, 10);
            r.run(500, true);
            same("the test says so, at once", Fans.BUSY, Trial.said);
            check("and they still run", Fans.on() == Fans.LOW && !Trial.on());
            Fans.end("");
            Trial.start(on, 10);
            r.run(3500, true);
            check("they are off: the test begins: " + Trial.said, Trial.on() && Trial.answered);
            Trial.stop("");
            r.run(1500, true);
            LinkTests.clean("fans and a test, ", r);
        }
    }

    /** Since the last look the log was told of a reset. */
    private static boolean logged() {
        try {
            java.lang.reflect.Field f = ServiceLog.class.getDeclaredField("oilAsked");
            f.setAccessible(true);
            boolean is = f.getBoolean(null);
            f.setBoolean(null, false);
            return is;
        } catch (ReflectiveOperationException e) {
            throw new RuntimeException(e);
        }
    }

    /** Settings, Vehicle while it is open: the car goes and comes back, and what stands there goes with it. Hunt 14 and 42. */
    private static void vehicle() {
        Rig r = LinkTests.car(LinkTests.CABLE);
        r.device.answers.put(Drl.READ, "6C F1 40 7C 80 FF FF 01 0E 13 00");
        Drl.read();
        r.run(1000, true);
        same("the car has", Drl.DOMESTIC, Drl.current());
        // the car says its oil life; one tap resets nothing
        r.car.oilLifePct = 94;
        Car.tick(0f);
        same("the oil life", "94%", OilReset.life());
        check("the first tap only asks", OilReset.tap() && OilReset.line().isEmpty());
        check("the second one", !OilReset.tap());
        same("it is on its way, and that is all", "Reset requested. false", OilReset.line() + " " + logged());
        r.run(1000, true);
        same("it went out", "Reset sent. true 1", OilReset.line() + " " + logged() + " " + Tests.count(r.device.onBus, Sender.OIL_RESET));
        r.run(9000, true);
        same("and that does not stay for ever", "", OilReset.line());
        // something else is held: it waits, and then he drives off, or the cable is gone
        for (int k = 0; k < 2; k++) {
            check("it can be held", Sender.hold(Traction.PRESS, Traction.LET_GO, 0, 1500, false) != null);
            OilReset.tap();
            OilReset.tap();
            r.run(1000, true);
            same("it waits", "Reset requested. false", OilReset.line() + " " + logged());
            if (k == 0) Car.moves = true;
            else Sender.disconnected();
            r.run(3000, true);
            if (k == 0) same("not while the car moves", Same.PARKED + " false", OilReset.line() + " " + logged());
            Car.moves = false;
            if (k == 0) continue;
            r.run(18000, true);
            same("no car any more: nothing was sent, and nothing is written down", "Did not work. Try again. false", OilReset.line() + " " + logged());
        }
        same("only the one", 1, Tests.count(r.device.onBus, Sender.OIL_RESET));
        r = LinkTests.car(LinkTests.CABLE);
        r.device.answers.put(Drl.READ, "6C F1 40 7C 80 FF FF 01 0E 13 00");
        Drl.read();
        r.run(1000, true);
        // sending is off: the cable is there, so nobody may say that the car isn't connected
        Sender.allow(false);
        OilReset.tap();
        OilReset.tap();
        same("the reason, not another one", "Sending to the car is off. It is in Settings, System.", OilReset.line());
        Sender.allow(true);
        r.run(30000, true);
        // the cable is pulled
        Sender.disconnected();
        Drl.forget(Same.NO_CAR);
        same("nobody knows what the car has now", "-1 " + Same.NO_CAR, Drl.current() + " " + Drl.status);
        for (int s : Drl.ORDER) {
            Drl.choose(s);
            same("and a tap does not say what it has", Same.NO_CAR, Drl.status);
        }
        OilReset.tap();
        OilReset.tap();
        same("no car, no reset", Same.NO_CAR, OilReset.line());
        Drl.look();
        same("still nothing to read", Same.NO_CAR, Drl.status);
        // and it is back
        r = LinkTests.car(LinkTests.CABLE);
        r.device.answers.put(Drl.READ, "6C F1 40 7C 80 FF FF 01 0E 23 00");
        Drl.look();
        r.run(1000, true);
        same("read again by itself", Drl.CANADIAN + " The car has \"On, Canada\".", Drl.current() + " " + Drl.status);
        int asked = java.util.Collections.frequency(r.device.onBus, Drl.READ);
        for (int i = 0; i < 20; i++) {
            Drl.look();
            r.run(1000, true);
        }
        same("once is enough", asked, java.util.Collections.frequency(r.device.onBus, Drl.READ));
        r.device.answers.remove(Drl.READ);
        Drl.forget("");
    }

    /** The running lights can be changed in the settings and on the Tech 2 page: whichever it was, both know it. */
    private static void lights() {
        Rig r = LinkTests.car(LinkTests.CABLE);
        FakePrefs p = new FakePrefs();
        ServiceLog.load(p);
        Drl.sp = p;
        r.device.answers.put(Drl.READ, "6C F1 40 7C 80 FF FF 01 0E 13 00");
        String wrote = "6C 40 F1 3B 80 FF FF 01 0E 03 00";
        r.device.answers.put(wrote, "6C F1 40 7B 80");
        Drl.read();
        r.run(1000, true);
        same("the car has", Drl.DOMESTIC, Drl.current());
        Drl.choose(Drl.NONE);
        same("one tap changes nothing", 0, Setups.before(p).size());
        Drl.choose(Drl.NONE);
        r.run(300, true);
        check("written", r.device.onBus.contains(wrote));
        r.device.answers.put(Drl.READ, "6C F1 40 7C 80 FF FF 01 0E 03 00");
        r.run(3000, true);
        check("saved: " + Drl.status, Drl.status.startsWith("Saved"));
        Book.Option o = Book.of(2006).option(Drl.OPTION);
        same("the same name there", o.name, Drl.TITLE);
        for (int i = 0; i < 4; i++) same("and the same words", Drl.NAMES[i], o.now(new int[]{0, 0, 0, 0, i == Drl.NORWAY ? 0x40 : i << 4, 0}).name);
        OptionSet set = new OptionSet(o, p);
        OptionSet.forget();
        OptionSet.ask(o);
        r.run(2000, true);
        same("the Tech 2 page has the new one", "Off", OptionSet.word(o));
        check("and can put the old one back", set.before() != null && set.before().name.equals("On, United States"));
        ServiceLog.Entry e = ServiceLog.entries().get(0);
        same("it stands in the log like every other option", "Daytime running lights / On, United States to Off", ServiceLog.title(e) + " / " + ServiceLog.more(e));
        // nothing is changed when the old one can't be kept
        p.full = true;
        p.m.remove(Setups.BEFORE);
        int out = r.device.onBus.size();
        Drl.choose(Drl.CANADIAN);
        Drl.choose(Drl.CANADIAN);
        r.run(2000, true);
        check("a full storage: " + Drl.status, Drl.status.contains("nothing was changed"));
        for (String f : r.device.onBus.subList(out, r.device.onBus.size())) check("nothing is written: " + f, !f.startsWith("6C 40 F1 3B"));
        Drl.sp = null;
        r.device.answers.remove(Drl.READ);
        OptionSet.forget();
    }

    /** Yellow and red are the same numbers on a gauge, on the performance page and in the book. */
    private static void limits() {
        Limits.load(new FakePrefs());
        // his own number for a tire, set on a gauge, counts on the page Tires, and the other way around
        FakePrefs p = new FakePrefs();
        GaugeValues all = new GaugeValues(Book.of(2006));
        String[][] same = {{"86.tire_lf", Limits.TIRE}, {"86.tire_rr", Limits.TIRE}, {"40.battery", Limits.BATTERY}, {"99.coolant", Limits.COOLANT}, {"cool", Limits.COOLANT}, {"batt", Limits.BATTERY}, {"10.miss_3", Limits.MISFIRE}};
        for (String[] s : same) {
            GaugeValue v = all.find(s[0]);
            check("a gauge for " + s[0], v != null);
            Limits.own(p, v.limits, new Limits.Range(Double.NaN, 11, 12, Double.NaN, ""));
            check(s[0] + ": his own limit is there for every page", Limits.level(s[1], 13, 2000) == 1 && Limits.level(s[1], 11.5, 2000) == 0 && GaugeScale.level(v, null, 13, 2000) == 1);
            Limits.own(p, v.limits, null);
        }
        same("a misfire is yellow, as GM has it", 1, GaugeScale.level(all.find("10.misfire"), null, 1, 2000));
        String[][] both = {{Limits.OIL, "10.oil_press"}, {Limits.COOLANT, "10.coolant"}, {Limits.COOLANT, "99.coolant"}, {Limits.TRANS, "10.trans_temp"}, {Limits.BATTERY, "10.battery"}, {Limits.BATTERY, "40.battery"},
                {Limits.FUEL, "10.fuel"}, {Limits.TIRE, "86.tire_lf"}, {Limits.TIRE, "86.tire_rr"}};
        for (int y = 2004; y <= 2007; y++) for (String[] b : both) {
            Book.Value v = Book.of(y).value(b[1]);
            if (v == null) continue;
            check(y + " " + b[1] + " has limits in the book", v.limits != null);
            for (double rpm : new double[]{0, 700, 1000, 1500, 2000, 3000, 4000, 6000}) for (double x = -20; x < 330; x += 0.25)
                if (v.limits.level(x, rpm) != Limits.level(b[0], x, rpm)) {
                    check(y + " " + b[1] + " at " + x + ", " + rpm + " rpm: the book says " + v.limits.level(x, rpm) + ", the gauges " + Limits.level(b[0], x, rpm), false);
                    break;
                }
        }
    }

    /** One value, the same number and the same unit on a gauge as on the Tech 2 pages. */
    private static void units() {
        Book b = Book.of(2006);
        GaugeValues all = new GaugeValues(b);
        for (int m = 0; m < 2; m++) {
            Units.metric = m == 1;
            int n = 0, times = 0;
            for (GaugeValue v : all.all()) {
                if (v.unit.equals("time")) {
                    same(v.id + ": a time is written as one", "1:02:03", v.text(3723));
                    check(v.id + ": and has no needle", !v.scale() && v.unitWord().isEmpty() && v.unit().isEmpty());
                    times++;
                }
                if (v.book == null || v.switched() || v.kind == Book.Kind.WORD || v.unit.equals("time") || v.id.equals(Book.WIDEBAND)) continue;
                n++;
                String u = v.book.unit(Units.metric);
                // the engine speed and the air/fuel ratio have none on a gauge, everybody knows them
                check(v.id + ": the unit is " + u + " and " + v.unitWord(), u.equals(v.unitWord()) || v.unitWord().isEmpty() && (u.equals("rpm") || u.equals(":1") || u.equals("°")));
                for (double k : new double[]{0.1, 0.35, 0.5, 0.75, 0.9}) {
                    double x = v.lo + k * (v.hi - v.lo);
                    String g = v.text(x).replace(",", "").replace("+", "").replace("−", "-").replace("°", ""), t = v.book.show(x, Units.metric).replace(",", "").replace("+", "");
                    double wants = Double.parseDouble(t), has = Double.parseDouble(g), step = Math.pow(10, -Math.min(places(g), places(t)));
                    check(v.id + ": " + g + " on the gauge, " + t + " on the Tech 2 page", Math.abs(Math.abs(wants) - Math.abs(has)) <= (v.id.equals(GaugeValue.RPM) ? 50 : step + 1e-6));
                }
            }
            check("all of them were looked at: " + n + " and " + times + " times", n > 200 && times >= 4);
        }
        Units.metric = false;
    }

    private static int places(String s) {
        return s.indexOf('.') < 0 ? 0 : s.length() - s.indexOf('.') - 1;
    }

    /** Demo data: who goes from My gauges to the Tech 2 sees the same car. */
    private static void demo() {
        Car.demo = true;
        Car.oilPsi = 42;
        Car.coolantF = 196;
        Car.intakeF = 104;
        Car.batteryV = 14.1f;
        Car.rpm = 860;
        Car.speed = 0;
        Car.fuelPct = 62;
        Car.oilLife = 62;
        Car.outsideF = 81;
        Car.transF = 148;
        Car.lateralG = 0;
        Book b = Book.of(2006);
        b.wideband(Wideband.ALL[0], false);
        GaugeFeed f = new GaugeFeed();
        Reads r = new Reads();
        int n = 0;
        for (GaugeValue v : new GaugeValues(b).all()) {
            if (v.book == null) continue;
            n++;
            double g = f.now(v, android.os.SystemClock.now), t = r.number(v.book);
            check("demo: " + v.id + " is " + g + " on a gauge and " + t + " on the Tech 2 page", g == t || Double.isNaN(g) && Double.isNaN(t) || Math.abs(g - t) <= 0.05 * (v.hi - v.lo));
        }
        check("demo: all of them: " + n, n > 500);
        same("demo: one battery", r.number(b.value("10.battery")), r.number(b.value("40.battery")));
        Car.oilPsi = Car.coolantF = Car.intakeF = Car.batteryV = Car.rpm = Car.speed = Car.fuelPct = Car.oilLife = Car.outsideF = Car.transF = Car.lateralG = Float.NaN;
        Car.demo = false;
        b.wideband(null, false);
    }

    /** A computer of the car has one name, in Troubleshooting, the service log and the phone as in the Tech 2 pages. */
    private static void names() {
        Book b = Book.of(2006);
        for (String[] m : Codes.MODULES) same("the name of " + m[0], Tech2.name(b, m[0]), m[1].replace(" and ", ", "));
        for (String[] t : Tech2.TILES) if (t.length == 2) for (String[] m : Codes.MODULES) if (m[0].equals(t[1])) same("and on its tile", t[0], m[1].replace(" and ", ", "));
    }

    /** The Track page tells the cable where its shift point is, and only while it is there: near it the rpm comes fast, and the other numbers stay. */
    private static void shift() {
        for (int page = 0; page < 2; page++) {
            Rig r = LinkTests.car(LinkTests.CABLE);
            r.talk = Rig.DRIVES;
            LaneTests.rpm(r, 2500);
            ShiftLight.at = 6200;
            GaugeValues v = new GaugeValues(Book.of(2006));
            GaugeFeed f = new GaugeFeed();
            final int[] fast = {0};
            f.fast = (x, y, at) -> fast[0]++;
            List<GaugeValue> l = Arrays.asList(v.find("rpm"), v.find("oil"), v.find("cool"), v.find(GaugeValue.OIL_TEMP));
            f.show(l, page == 0);
            r.run(4000, true);
            boolean in = false;
            int gone = 0, came = 0;
            for (double x = 2500; x < 6200; x += 1500.0 * r.step / 1000) {
                LaneTests.rpm(r, x);
                r.device.answers.put(Sender.RPM, Rig.RUNS);
                if (x < 4300) fast[0] = 0;
                r.run(r.step, android.os.SystemClock.now % 100 < r.step);
                in |= Lane.in();
                if (page == 0) for (GaugeValue g : l) if (Double.isNaN(f.now(g, android.os.SystemClock.now))) gone++;
            }
            came = fast[0];
            same(page == 0 ? "Track: the cable stays with the engine near the shift point" : "another page: it does not", page == 0, in);
            if (page == 0) check("Track: the rpm comes fast there: " + came, came >= 38);
            same("Track: no number goes away meanwhile", 0, gone);
            f.stop();
            r.run(1000, true);
            check("the page is gone: back on the body network", !Lane.in());
            LaneTests.rpm(r, 5500);
            r.run(1000, true);
            LaneTests.rpm(r, 6000);
            r.run(500, true);
            check("and it stays there", !Lane.in());
            ShiftLight.at = ShiftLight.NORMAL;
        }
    }

    /** What went out and what came back after a tap is for whoever reads a report: it goes into one, with all of its bytes. */
    private static void trace() {
        for (String s : new String[]{"Lock: +0 OUT 8A C5 A4 A0 22; +84 6A C4 42 8A 00; +151 88 2B 28 07;", "All windows down: +0 OUT 6C A0 F1 AE 02 10 10 00 00 00 00; +31 6C F1 A0 EE 02 E1; +1502 OUT 6C A0 F1 AE 02 00 00 00 00 00 00;",
                "traction: +0 OUT 88 2B 60 A0; +78 88 2B 28 87; +81 8A EA 28 A0 9B 00; +2950 OUT 88 2B 60 20;"}) {
            String l = "2026-12-26 08:03:14.000  " + Trace.WORDS + s;
            check("it may go into a report: " + l, Scrub.may(l));
            same("with all of its bytes", l, Scrub.line(l));
        }
    }

    /** There is one book: a wideband set up for the gauges is live data of the engine too. */
    private static void book() {
        FakePrefs p = new FakePrefs();
        p.m.put("carYear", 2006);
        ThisCar.load(p);
        Tech2.read();
        Book b = Tech2.book();
        check("the same one for both", b != null && b == Book.of(2006));
        b.wideband(Wideband.ALL[0], false);
        check("the wideband stands with the live data", Tech2.values(b, "10").contains(b.value(Book.WIDEBAND)));
        check("and can be found there", b.search("wideband").contains(b.value(Book.WIDEBAND)));
        same("and watched", Arrays.asList(b.value(Book.WIDEBAND)), Reads.picked(b, Book.WIDEBAND));
        b.wideband(null, false);
        // before the car has said its year, everybody takes the same one
        ThisCar.load(new FakePrefs());
        Engine.fresh(true);
        same("no year yet", 2006, Tech2.year());
        Engine.heard(false, true, false, 0);
        same("an engine on the body network is an older one", 2005, Tech2.year());
        Engine.fresh(true);
    }
}
