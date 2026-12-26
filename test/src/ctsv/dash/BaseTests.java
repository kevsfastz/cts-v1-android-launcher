package ctsv.dash;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileReader;
import java.util.Arrays;
import java.util.List;
import java.util.Map;

/** Which car it is, its mileage, its limits, its fluids. */
final class BaseTests {
    private static void check(String what, boolean ok) {
        Tests.check(what, ok);
    }

    private static void same(String what, Object want, Object got) {
        Tests.same(what, want, got);
    }

    static void all() throws Exception {
        year();
        miles();
        today();
        fluids();
        limits();
        music();
        feedback();
        whoItIs();
        logWords();
        why();
        codesFirst();
        for (int kind = 0; kind < 3; kind++) saidOnce(kind);
    }

    // ---------- Performance and Vehicle: what the car says once ----------

    private static void says(float cool, float intake, float life) {
        Car.coolantF = cool;
        Car.intakeF = intake;
        Car.oilLife = life;
    }

    private static int asked(Rig r, String id) {
        int n = 0;
        for (String s : r.device.module instanceof Rig.Ls6 ? r.device.onBus : LinkTests.ecu(r).told) if (s.replace(" ", "").contains(id)) n++;
        return n;
    }

    /** the shift point the cable is told to watch for */
    private static int light() throws Exception {
        java.lang.reflect.Field f = Lane.class.getDeclaredField("at");
        f.setAccessible(true);
        return (Integer) f.get(null);
    }

    /** The page for so long, as the launcher looks at it: ten times a second. Returns whether it wanted the Book. */
    private static boolean page(Rig r, SaidOnce s, String[] page, GaugeValues v, int ms) {
        boolean book = false;
        for (int i = 0; i < ms / 100; i++) {
            book |= s.look(page, v, android.os.SystemClock.now);
            r.run(100, true);
        }
        return book;
    }

    /** The first real radio, 12/26: started with the key on, and "--" for what the car had said before. By cable alone, with a box, and on a 2004. */
    private static void saidOnce(int kind) throws Exception {
        String w = LinkTests.KIND[kind] + "said once: ";
        boolean old = kind == LinkTests.OLD_BOX;
        int year = old ? 2004 : 2006;
        Rig r = LinkTests.car(kind);
        ThisCar.load(new FakePrefs());
        ThisCar.choose(year);
        Map<String, String> module = old ? ((Rig.Ls6) r.device.module).values : LinkTests.ecu(r).values;
        // 10 and 11 degrees Celsius, 62 percent
        module.put("0005", "32");
        module.put("000F", "33");
        GaugeValues soon = GaugeValues.soon(year), v = new GaugeValues(Book.of(year));
        String life = v.find("life").ask;
        if (life != null) module.put(life.substring(life.length() - 4), "9E");
        SaidOnce s = new SaidOnce();

        // the usual start: the car says it in the first seconds
        says(Float.NaN, Float.NaN, Float.NaN);
        int n = asked(r, "0005");
        check(w + "nothing yet, and nobody is asked", !page(r, s, SaidOnce.PERFORMANCE, soon, 2500));
        says(196, 104, 62);
        check(w + "it has said it: no questions, and the Book is not read", !page(r, s, SaidOnce.PERFORMANCE, soon, 10000) && !s.asking() && asked(r, "0005") == n);
        same(w + "as the car says it", "196.0 104.0 62.0", s.now("cool", android.os.SystemClock.now) + " " + s.now("intake", android.os.SystemClock.now) + " " + s.now("life", android.os.SystemClock.now));

        // it was missed
        says(Float.NaN, Float.NaN, Float.NaN);
        s = new SaidOnce();
        check(w + "missed: now the Book is wanted", page(r, s, SaidOnce.PERFORMANCE, soon, 5000) && !s.asking());
        page(r, s, SaidOnce.PERFORMANCE, v, 6000);
        long t = android.os.SystemClock.now;
        same(w + "the coolant and the intake air", "50 52", Math.round(s.now("cool", t)) + " " + Math.round(s.now("intake", t)));
        if (life != null) same(w + "the oil life", 62, Math.round(s.now("life", t)));
        int gone = 0;
        n = asked(r, "0005");
        for (int i = 0; i < 100; i++) {
            page(r, s, SaidOnce.PERFORMANCE, v, 100);
            if (Float.isNaN(s.now("cool", android.os.SystemClock.now))) gone++;
        }
        same(w + "it does not come and go", 0, gone);
        check(w + "once a second at most: " + (asked(r, "0005") - n), asked(r, "0005") - n >= 5 && asked(r, "0005") - n <= 12);
        // the car says one of them
        Car.coolantF = 61;
        page(r, s, SaidOnce.PERFORMANCE, v, 2500);
        n = asked(r, "0005");
        page(r, s, SaidOnce.PERFORMANCE, v, 5000);
        same(w + "the car says it: that counts, and it is not asked for any more", "61.0 0", s.now("cool", android.os.SystemClock.now) + " " + (asked(r, "0005") - n));
        // the other page shows only one of them, and then neither is on the glass
        page(r, s, SaidOnce.VEHICLE, v, 1000);
        n = asked(r, "000F");
        page(r, s, SaidOnce.VEHICLE, v, 5000);
        same(w + "Vehicle has no intake air", n, asked(r, "000F"));

        // the light of Track has nothing to do with these pages
        ShiftLight.at = 6200;
        GaugeFeed track = new GaugeFeed();
        track.show(Arrays.asList(v.find(GaugeValue.RPM)), true);
        page(r, s, null, v, 500);
        same(w + "leaving this page does not switch the light off", 6200, light());
        check(w + "nobody looks: nothing is asked", !s.asking());
        track.stop();
        same(w + "leaving Track does", 0, light());
        says(Float.NaN, Float.NaN, Float.NaN);
        ThisCar.load(new FakePrefs());
        LinkTests.clean(w, r);
    }

    // ---------- which car ----------

    /** A VIN nobody has, in the messages the dash module sends. n = the item, 2 to 5. */
    private static int[] vin(String vin, int n) {
        int[] f = {0xA8, 0xFB, 0x40, n, 0, 0, 0, 0};
        for (int i = 0; i < 4; i++) f[4 + i] = vin.charAt(1 + (n - 2) * 4 + i);
        return f;
    }

    private static void say(String vin) {
        for (int n : new int[]{5, 2, 3, 4, 5}) ThisCar.heard(vin(vin, n));
    }

    /** made up: the last six are the same, no car has that */
    private static String car(String model, char engine, char year) {
        return "1G6" + model + "57" + engine + "0" + year + "0000000";
    }

    private static void year() {
        FakePrefs p = new FakePrefs();
        ThisCar.load(p);
        same("nothing said", "0 false  The car has not said its year yet.", ThisCar.year() + " " + ThisCar.known() + " " + ThisCar.engine() + " " + ThisCar.why());
        // the engine letter of 2004 is not the same in every source: only the year counts
        Object[][] cars = {{'P', '4', 2004, "LS6"}, {'S', '4', 2004, "LS6"}, {'S', '5', 2005, "LS6"}, {'U', '6', 2006, "LS2"}, {'U', '7', 2007, "LS2"}, {'Z', '7', 2007, "LS2"}};
        for (Object[] c : cars) {
            p = new FakePrefs();
            ThisCar.load(p);
            final int[] told = {0};
            ThisCar.onChange = new Runnable() {
                @Override
                public void run() {
                    told[0]++;
                }
            };
            String vin = car("DN", (Character) c[0], (Character) c[1]);
            say(vin);
            say(vin);
            same("a " + c[2], c[2] + " " + c[3] + " The car says it is a " + c[2] + ".", ThisCar.year() + " " + ThisCar.engine() + " " + ThisCar.why());
            same("told once", 1, told[0]);
            same("written once, and nothing but the year", "{carYearSeen=" + c[2] + "} 1", p.m + " " + p.writes);
            // the next start knows it before the car says it
            ThisCar.load(new FakePrefs(p.m));
            same("known at the next start", c[2], ThisCar.year());
        }
        ThisCar.onChange = null;

        // other cars, and a dash that has none
        for (String vin : new String[]{car("DM", '7', '6'), car("DP", '7', '6'), "1G1YY26U065000000", car("DN", 'U', '8'), car("DN", 'U', '3'), "\0\0\0\0\0\0\0\0\0\0\0\0\0\0\0\0\0"}) {
            p = new FakePrefs();
            ThisCar.load(p);
            say(vin);
            check("no year from another car", !ThisCar.known() && ThisCar.said() == 0 && p.writes == 0);
        }
        ThisCar.load(new FakePrefs());
        say(car("DM", '7', '6'));
        same("it says why", "The car says it is not a CTS-V. Pick the year yourself.", ThisCar.why());
        // only the year came through, the model was missed
        ThisCar.load(new FakePrefs());
        ThisCar.heard(vin(car("DN", 'U', '6'), 4));
        check("not without knowing that it is one", !ThisCar.known());
        ThisCar.heard(vin(car("DN", 'U', '6'), 2));
        same("in any order", 2006, ThisCar.year());

        // picked by hand
        p = new FakePrefs();
        p.edit().putInt("carYear", 2005).apply();
        ThisCar.load(p);
        say(car("DN", 'U', '6'));
        same("his own wins", "2005 LS6 You picked 2005. The car says it is a 2006.", ThisCar.year() + " " + ThisCar.engine() + " " + ThisCar.why());
        ThisCar.letCarSay();
        same("automatic again", "2006 LS2 true", ThisCar.year() + " " + ThisCar.engine() + " " + ThisCar.automatic());
        ThisCar.choose(2006);
        same("the same", "You picked 2006, and the car says the same.", ThisCar.why());
        ThisCar.choose(1999);
        same("no such car", 2006, ThisCar.year());
        ThisCar.load(p);
        same("picked, also after a start", "2006 false", ThisCar.year() + " " + ThisCar.automatic());
        for (Object bad : new Object[]{0, 1999, 2008, -1}) {
            p.m.put("carYear", bad);
            p.m.put("carYearSeen", bad);
            ThisCar.load(p);
            check("a damaged year is none: " + bad, !ThisCar.known());
        }

        // another year out of the blue: once is a mistake, twice is another dash
        p = new FakePrefs();
        ThisCar.load(p);
        say(car("DN", 'U', '6'));
        ThisCar.heard(vin(car("DN", 'S', '5'), 4));
        same("not at once", 2006, ThisCar.year());
        ThisCar.heard(vin(car("DN", 'U', '6'), 4));
        ThisCar.heard(vin(car("DN", 'S', '5'), 4));
        same("and not one now and one then", 2006, ThisCar.year());
        ThisCar.heard(vin(car("DN", 'S', '5'), 4));
        same("twice", 2005, ThisCar.year());

        // junk never ends in an error: the message could be in its words
        for (int[] f : new int[][]{{}, {0xA8}, {0xA8, 0xFB, 0x40, 4}, {0xA8, 0xFB, 0x40, 4, 0x36}, {0xA8, 0xFB, 0x40, 9, 1, 2, 3, 4}, {0xA8, 0xFB, 0x60, 4, 0x36, 0, 0, 0}}) ThisCar.heard(f);
        for (int n = 2; n <= 5; n++) check("all four are thrown away", Signals.isPrivate(vin(car("DN", 'U', '6'), n)));
        // the whole object, as an error report could see it: two small numbers and nothing of the letters
        for (java.lang.reflect.Field f : ThisCar.class.getDeclaredFields()) check("nothing in it can hold one: " + f.getName(), f.getType() != int[].class && (f.getType() != String.class || java.lang.reflect.Modifier.isFinal(f.getModifiers())));
    }

    // ---------- the odometer ----------

    private static int[] odometer(double miles) {
        long v = Math.round(miles * 1.609344 * 64);
        return new int[]{0xC8, 0x7B, 0x60, 0x01, (int) (v >> 24 & 255), (int) (v >> 16 & 255), (int) (v >> 8 & 255), (int) (v & 255)};
    }

    private static boolean near(double a, double b) {
        return Math.abs(a - b) < 0.02;
    }

    private static void miles() {
        FakePrefs p = new FakePrefs();
        Counters.load(new FakePrefs(), p);
        Miles.load(p);
        check("not heard yet", Double.isNaN(Miles.now()) && Double.isNaN(Miles.last()));
        android.os.SystemClock.now += Counters.EVERY_MS;
        // C8 7B 60 01 00 9C 40 00 = 10,240,000 / 64 = 160,000 km
        Miles.heard(new int[]{0xC8, 0x7B, 0x60, 0x01, 0x00, 0x9C, 0x40, 0x00});
        check("160,000 km are 99,419.4 miles: " + Miles.now(), near(Miles.now(), 99419.39));
        same("written down", 1, p.writes);
        for (int i = 1; i <= 30; i++) {
            android.os.SystemClock.now += 6000;
            Miles.heard(odometer(99419.39 + i / 10.0));
        }
        check("three miles on", near(Miles.now(), 99422.39));
        same("not written for every message, but every second time, after twelve seconds", 16, p.writes);
        Miles.heard(odometer(99422.39 + 0.1));
        Miles.heard(odometer(99422.39 + 0.2));
        Counters.settle();
        Counters.settle();
        same("and once more when the car goes to sleep", 17, p.writes);
        FakePrefs q = new FakePrefs(p.m);
        Miles.load(q);
        check("after a start it is known, but not as heard", Double.isNaN(Miles.now()) && near(Miles.last(), 99422.59));

        for (int[] f : new int[][]{{}, {0xC8, 0x7B, 0x60, 0x01}, {0xC8, 0x7B, 0x60, 0x01, 0, 0, 0, 0}, {0xC8, 0x7B, 0x60, 0x01, 255, 255, 255, 255}, {0xC9, 0x7B, 0x60, 0x01, 0, 0x9C, 0x40, 0},
                {0xC8, 0x7B, 0x10, 0x06, 0, 0x9C, 0x40, 0}, {0xC8, 0x7B, 0x60, 0x02, 0, 0x9C, 0x40, 0}, {0xC8, 0x7B, 0x60, 0x01, 0, 0x9C, 0x40}, {0xC8, 0x7B, 0x60, 0x01, 0, 0x9C, 0x40, 0, 0}}) Miles.heard(f);
        check("no reading at all", Double.isNaN(Miles.now()));
        Miles.heard(odometer(500000));
        check("a jump is not believed at once", Double.isNaN(Miles.now()));
        Miles.heard(odometer(99423));
        check("the right one is", near(Miles.now(), 99423));
        Miles.heard(odometer(50));
        check("backwards neither", near(Miles.now(), 99423));
        Miles.heard(odometer(50.1));
        check("another cluster says it again", near(Miles.now(), 50.1));
        q.m.put(Miles.KEY, -5L);
        Miles.load(q);
        check("damaged is none", Double.isNaN(Miles.last()));
        same("a name for the bus log, without the number", "odometer", Signals.name(odometer(99423)));
    }

    // ---------- the date ----------

    /** noon in UTC, so it is the same day in every time zone the tests may run in */
    static long noon(String day) {
        return Today.number(day) * 24 * 3600 * 1000L + 12 * 3600 * 1000L;
    }

    private static void today() {
        Today.pretend = noon("2027-03-14");
        same("a day", "2027-03-14 true", Today.day() + " " + Today.known());
        // what the radio says after its power was away
        for (String d : new String[]{"2018-07-31", "2026-11-30", "1990-01-01", "2089-01-01"}) {
            Today.pretend = noon(d);
            same("not a day to write down: " + d, " false", Today.day() + " " + Today.known());
        }
        Today.pretend = 0;
        for (String d : new String[]{"", null, "2027-02-30", "2027-13-01", "2027-1-1", "yesterday", "9999-01-01", "0000-00-00", "2027-00-10"}) check("no day: " + d, Today.number(d) == -1 && Today.later(d, 3).isEmpty() && Today.words(d).isEmpty());
        same("six months", "2027-06-30", Today.later("2026-12-31", 6));
        same("the last day of February", "2028-02-29", Today.later("2027-11-30", 3));
        same("sixty months", "2031-12-25", Today.later("2026-12-25", 60));
        same("one day more", 1, Today.number("2027-01-01") - Today.number("2026-12-31"));
        same("in words", "Dec 5, 2026", Today.words("2026-12-05"));
    }

    // ---------- the fluids ----------

    private static final String COOLANT = "99 2A0113", BRAKE = "28 2A0121", WASHER = "40 2A0111";

    private static void wait(int seconds) {
        for (int i = 0; i < seconds * 10; i++) {
            android.os.SystemClock.now += 100;
            android.os.Handler.run();
        }
    }

    private static void all(int coolant, int washer) {
        Says.says.clear();
        Says.says.put(COOLANT, new int[]{coolant, 0x36, 0x65, 0, 0, 0x51});
        Says.says.put(WASHER, new int[]{washer, 0, 0x0A, 0, 0, 3});
        // as the one car answered: "Low", with the red brake lamp off
        Says.says.put(BRAKE, new int[]{0, 6, 0, 0xC0, 0xA0, 0});
    }

    /** A new drive: what is said in it, and how much is asked. */
    private static String drive(int seconds) {
        Fluids.lost();
        Says.asked.clear();
        Warn.log.clear();
        Fluids.engine(true);
        wait(seconds);
        return Warn.log.toString();
    }

    private static void fluids() {
        Fluids.asks = Says.ASKER;
        Today.pretend = noon("2027-03-01");
        FakePrefs p = new FakePrefs();
        Fluids.load(p);
        // as the one car answered on 12/25
        all(0x50, 0xD0);
        same("all right", "[]", drive(120));
        same("and known", "0 -1 0", Fluids.is(Fluids.Fluid.COOLANT) + " " + Fluids.is(Fluids.Fluid.BRAKE) + " " + Fluids.is(Fluids.Fluid.WASHER));
        check("nothing about it is written down", p.writes == 0);
        check("the brake fluid is not even asked: " + Says.asked, !Says.asked.contains(BRAKE) && !Fluids.BRAKE_PROVEN);
        drive(8 * 3600);
        check("a few times in a drive, also in a long one: " + Says.asked.size(), Says.asked.size() <= 2 * (6 + 2) && Says.asked.size() >= 6);
        Fluids.lost();
        Says.asked.clear();
        wait(3600);
        same("not with the car asleep", 0, Says.asked.size());

        // low
        all(0x70, 0xD8);
        same("not at once", "[]", drive(54));
        wait(4);
        same("then once each", "[loud COOLANT LOW, loud WASHER FLUID LOW]", Warn.log.toString());
        wait(3600);
        same("and not again in this drive", 2, Warn.log.size());
        same("in the next one only in the list", "[list COOLANT LOW, list WASHER FLUID LOW]", drive(3600));
        Today.pretend = noon("2027-03-05");
        check("he has seen it", Fluids.dismiss("COOLANT LOW") && !Warn.on("COOLANT LOW") && !Fluids.dismiss("SERVICE ABS"));
        same("gone for the next drives", "[list WASHER FLUID LOW]", drive(3600));
        Fluids.load(new FakePrefs(p.m));
        same("also after the radio was off", "[list WASHER FLUID LOW]", drive(3600));
        Fluids.load(p);
        Today.pretend = noon("2027-03-12");
        same("a week is over", "[loud COOLANT LOW, loud WASHER FLUID LOW]", drive(3600));
        // filled up while the engine runs
        all(0x50, 0xD8);
        wait(1900);
        check("over: " + Warn.log, Warn.log.contains("over COOLANT LOW") && !Warn.on("COOLANT LOW"));
        all(0x70, 0xD8);
        check("low again after it was all right is news", drive(100).contains("loud COOLANT LOW"));
        Fluids.lost();
        check("the car sleeps: taken down", Warn.on.isEmpty() && Fluids.is(Fluids.Fluid.COOLANT) == -1);

        // a curve: low for one look, or in turns
        p = new FakePrefs();
        Fluids.load(p);
        all(0x70, 0xD0);
        same("low", "[]", drive(47));
        all(0x50, 0xD0);
        wait(60);
        same("in a curve is not low", "[]", Warn.log.toString());

        // no answer, half an answer, the engine off in between
        Says.says.clear();
        same("silence is nothing", "[] -1", drive(1000) + " " + Fluids.is(Fluids.Fluid.COOLANT));
        Says.says.put(COOLANT, new int[0]);
        Says.says.put(WASHER, null);
        same("neither is an empty answer", "[]", drive(1000));
        all(0x70, 0xD0);
        drive(48);
        Fluids.engine(false);
        wait(60);
        same("an engine that stops ends it", "[]", Warn.log.toString());

        // a radio that has lost the time
        Today.pretend = noon("2018-07-31");
        p = new FakePrefs();
        Fluids.load(p);
        all(0x70, 0xD0);
        same("said", "[loud COOLANT LOW]", drive(100));
        check("without a date: " + p.m, !String.valueOf(p.m.get(Fluids.KEY)).contains("day"));
        same("and not at every start", "[list COOLANT LOW]", drive(100));
        Today.pretend = noon("2027-03-20");
        same("nor when the time is back", "[list COOLANT LOW]", drive(100));
        Today.pretend = noon("2027-03-27");
        same("the week began then", "[loud COOLANT LOW]", drive(100));
        for (Object junk : new Object[]{5, "x\n{\"fluid\":5}", "{\"fluid\":\"COOLANT\",\"day\":\"x\"}"}) {
            p.m.put(Fluids.KEY, junk);
            check("a damaged note only costs one more warning: " + junk, drive(100).contains("COOLANT LOW"));
        }
        Fluids.lost();
        Today.pretend = 0;
    }

    // ---------- the limits ----------

    /** the value, the engine speed, and what color GM's own pages make of it */
    private static void level(String what, double v, double rpm, int want) {
        same(what + " " + v + " at " + rpm + " rpm", want, Limits.level(what, v, rpm));
    }

    private static void limits() {
        double no = Double.NaN;
        Limits.load(new FakePrefs());
        // coolant: above 243 F the car says A/C off, above 253 F stop engine
        for (double[] x : new double[][]{{190, 0}, {221, 0}, {243, 0}, {244, 1}, {253, 1}, {254, 2}, {268, 2}, {-40, 0}}) level(Limits.COOLANT, x[0], no, (int) x[1]);
        for (double[] x : new double[][]{{160, 0}, {265, 0}, {266, 1}, {290, 1}, {291, 2}}) level(Limits.TRANS, x[0], no, (int) x[1]);
        // up to 14.9 V are normal when it is cold, and between that and 16 V GM says nothing
        for (double[] x : new double[][]{{10.9, 2}, {11, 1}, {11.4, 1}, {11.5, 0}, {14.9, 0}, {15.9, 0}, {16, 0}, {16.1, 2}}) level(Limits.BATTERY, x[0], no, (int) x[1]);
        // 2.5 gallons of 17.5
        for (double[] x : new double[][]{{0, 1}, {14, 1}, {15, 0}, {100, 0}}) level(Limits.FUEL, x[0], no, (int) x[1]);
        for (double[] x : new double[][]{{0, 2}, {4, 2}, {5, 1}, {24, 1}, {25, 0}, {42, 0}, {43, 1}}) level(Limits.TIRE, x[0], no, (int) x[1]);
        level(Limits.MISFIRE, 0, no, 0);
        level(Limits.MISFIRE, 1, no, 1);
        // oil pressure: red under 6 / 18 / 24 at 1000 / 2000 / 4000, yellow under 20 and over 80
        for (double[] x : new double[][]{{30, 700, 0}, {20, 700, 0}, {19, 700, 1}, {6, 700, 1}, {5.9, 700, 2}, {6, 1000, 1}, {17.9, 2000, 2}, {18, 2000, 1}, {21, 2000, 0}, {23.9, 4000, 2}, {24, 6500, 0}, {80, 3000, 0},
                {81, 3000, 1}, {0, 0, 0}, {0, 399, 0}, {0, no, 0}, {no, 3000, 0}}) level(Limits.OIL, x[0], x[1], (int) x[2]);
        // GM names no number: no color, whatever it says
        for (String s : new String[]{"221154", "intake", "outside", "side", "rpm", "wideband", "knock", "x"}) for (double v : new double[]{-1000, 0, 1e6, no}) level(s, v, 3000, 0);
        for (String s : new String[]{Limits.OIL, Limits.COOLANT, Limits.TRANS, Limits.BATTERY, Limits.FUEL, Limits.TIRE, Limits.MISFIRE}) check(s + " says where it is from", Limits.gm(s, 3000).source.matches("(OM page \\d-\\d+.*|SM, .+)"));

        // the owner's own
        FakePrefs p = new FakePrefs();
        Limits.load(p);
        Limits.own(p, Limits.COOLANT, new Limits.Range(no, no, 220, 230, ""));
        Limits.own(p, "221154", new Limits.Range(no, no, 280, no, ""));
        Limits.own(p, Limits.BATTERY, new Limits.Range(no, no, no, no, ""));
        Limits.own(p, Limits.OIL, new Limits.Range(30, 35, no, no, ""));
        Limits.load(p);
        level(Limits.COOLANT, 225, no, 1);
        level(Limits.COOLANT, 231, no, 2);
        level("221154", 281, no, 1);
        level(Limits.BATTERY, 5, no, 0);
        level(Limits.OIL, 29, 700, 2);
        level(Limits.OIL, 29, 0, 0);
        level(Limits.TRANS, 266, no, 1);
        same("one gauge's own count before that", 0, Limits.level(new Limits.Range(no, no, 240, 250, ""), Limits.COOLANT, 231, no));
        same("the chime goes by GM", 18f, OilWatch.least(2000));
        same("the arcs", "[220.0, 230.0, 230.0, 260.0]", Arrays.toString(Limits.arcs(Limits.COOLANT, 260)));
        Limits.own(p, Limits.COOLANT, null);
        same("back to normal", "[243.0, 253.0, 253.0, 260.0]", Arrays.toString(Limits.arcs(Limits.COOLANT, 260)));
        check("nothing of it is left", !p.getString(Limits.KEY, "").contains("\"cool\""));
        level(Limits.COOLANT, 225, no, 0);
        same("no arc where nothing is", "[NaN, 260.0, NaN, 260.0]", Arrays.toString(Limits.arcs(Limits.BATTERY, 260)));
        Limits.own(p, Limits.COOLANT, new Limits.Range(no, no, 300, 280, ""));
        same("limits beyond the gauge, and the wrong way round", "[NaN, 260.0, NaN, 260.0]", Arrays.toString(Limits.arcs(Limits.COOLANT, 260)));
        Limits.load(new FakePrefs());
        // the gauges of My gauges have the same names
        for (MyGauges.What w : new MyGauges.What[]{MyGauges.What.OIL, MyGauges.What.COOLANT, MyGauges.What.BATTERY, MyGauges.What.FUEL}) check(w.id, Limits.gm(w.id, 700) != null);
        same("low fuel is yellow there", 1, MyGauges.What.FUEL.level(10f));
    }

    // ---------- the music after going home ----------

    private static final int PLAYS = MusicStays.PLAYS, SILENT = MusicStays.SILENT, GONE = MusicStays.GONE, BLIND = MusicStays.CANT_TELL;

    /** As the second tester measured it on a radio with 992 MB: 104 and 152 MB free when home came up and the player was ended, and one with room. */
    private static final MusicStays.Memory PLENTY = new MusicStays.Memory(613, 992, 96, false, false), GONE_104 = new MusicStays.Memory(104, 992, 96, false, false), GONE_152 = new MusicStays.Memory(152, 992, 96, false, true);

    /** What is seen every half second, one after the other; the last one stays. "s" behind it = there is a sound. */
    private static String home(String pkg, int... players) {
        MusicStays.Trip t = new MusicStays.Trip(pkg, 0, PLENTY);
        long now = 0;
        for (int i = 0; i < 400; i++) {
            now += t.pause(now);
            int p = players[Math.min(i, players.length - 1)];
            // 8 = its player is gone, and it plays on
            int w = t.look(p & 3, p < 4 && p != GONE || p == GONE + 8, now);
            if (w >= 0) return MusicStays.WORDS[w] + " " + now / 1000.0;
        }
        return "never";
    }

    /** The music ends at that second after going home: "" = he is told nothing. player: what is seen of it from then on, or BLIND with no sound. */
    private static String ends(double second, int player) {
        MusicStays.Trip t = new MusicStays.Trip("com.spotify.music", 5000, PLENTY);
        long now = 5000;
        int looks = 0;
        while (true) {
            now += t.pause(now);
            looks++;
            boolean over = now - 5000 >= second * 1000;
            int w = t.look(over ? player : player == BLIND ? BLIND : PLAYS, !over || player == SILENT, now);
            if (w < 0) continue;
            check("not looked at all the time: " + looks, looks <= 60);
            return MusicStays.tell(new FakePrefs(), t, w, false) ? "told after " + Math.round((now - 5000) / 1000.0 - second) + " s" : "";
        }
    }

    private static void music() {
        same("it goes on", "went on 112.0", home("a.b", PLAYS));
        same("closed", "was closed 3.0", home("a.b", PLAYS, PLAYS, PLAYS, GONE));
        same("it takes its player away and plays on", "went on 112.0", home("a.b", PLAYS, GONE + 8));
        same("and is closed later", "was closed 4.0", home("a.b", PLAYS, GONE + 8, GONE + 8, GONE + 8, GONE + 8, GONE));
        same("gone for a moment: the next song", "went on 112.0", home("a.b", PLAYS, GONE, GONE, PLAYS));
        same("paused", "was paused 3.5", home("a.b", PLAYS, SILENT));
        same("nobody may see it, and it is quiet", "ended 3.5", home("a.b", BLIND, BLIND + 4));
        same("nobody may see it, and it sounds", "went on 112.0", home("a.b", BLIND));
        same("two seconds between two songs", "went on 112.0", home("a.b", BLIND, BLIND + 4, BLIND + 4, BLIND + 4, BLIND + 4, BLIND));

        // the times that were measured, with Android showing the player and without
        for (double at : new double[]{0.5, 9, 59, 62, 65}) {
            check("closed at " + at + ": " + ends(at, GONE), ends(at, GONE).matches("told after [0-6] s"));
            check("only the sound is known, " + at + ": " + ends(at, BLIND), ends(at, BLIND).matches("told after [0-6] s"));
        }
        same("low memory may close it at any time", true, ends(33, GONE).startsWith("told"));
        same("paused by hand at 30 s", "/", ends(30, SILENT) + "/" + ends(30, BLIND));
        same("the last song ends at 40 s", "/", ends(40, SILENT) + "/" + ends(40, BLIND));
        same("it goes on for two minutes", "went on 112.0", home("a.b", PLAYS));

        FakePrefs p = new FakePrefs();
        java.util.Map<String, Long> there = new java.util.TreeMap<String, Long>();
        there.put("com.spotify.music", 5L);
        there.put("com.sirius", 7L);
        there.put("x; reboot", 9L);
        java.util.Set<String> none = new java.util.HashSet<String>(), one = new java.util.HashSet<String>(Arrays.asList("com.sirius"));
        same("all that need it, and no name that is a command", "[com.sirius, com.spotify.music]", MusicStays.need(p, there, none, "R1").toString());
        same("not one that has it", "[com.spotify.music]", MusicStays.need(p, there, one, "R1").toString());
        MusicStays.given(p, Arrays.asList("com.sirius", "com.spotify.music"), there, "R1");
        same("once: he may have taken it away", "[]", MusicStays.need(p, there, none, "R1").toString());
        same("the radio was updated", "[com.sirius, com.spotify.music]", MusicStays.need(p, there, none, "R2").toString());
        there.put("com.sirius", 8L);
        same("the app was installed again", "[com.sirius]", MusicStays.need(p, there, none, "R1").toString());
        String s = MusicStays.script(Arrays.asList("com.sirius", "a.b; rm x"));
        check("only what is a name goes to the helper: " + s, s.contains("for p in com.sirius; do") && !s.contains("rm x"));
        for (String bad : new String[]{null, "", "a", "a b.c", "a.b;c", "$(x).y", "a.b\nc", "../a.b", "1.2"}) check("no name: " + bad, !MusicStays.isName(bad));
        same("the players it knows", "[com.b.c, com.x.y, com.z.a]", MusicStays.players(" com.x.y  com.b.c ", Arrays.asList("com.z.a", "?")).toString());

        MusicStays.Trip t = new MusicStays.Trip("com.spotify.music", 0, PLENTY);
        check("paused is his own business, and so is one that goes on", !MusicStays.tell(p, t, MusicStays.PAUSED, false) && !MusicStays.tell(p, t, MusicStays.GOES_ON, false));
        check("allowed already: then it is something else", !MusicStays.tell(p, t, MusicStays.CLOSED, true));
        check("to be told", MusicStays.tell(p, t, MusicStays.CLOSED, false));
        check("one card for it, not two", !MusicStays.tell(p, t, MusicStays.CLOSED, false));
        same("the key went off before the card was there: it is still owed after the next start", "[com.spotify.music]", MusicStays.owed(new FakePrefs(p.m)).toString());
        MusicStays.told(p, "com.spotify.music");
        same("he has seen it", "[]", MusicStays.owed(p).toString());
        check("once", !MusicStays.tell(p, t, MusicStays.CLOSED, false) && !MusicStays.tell(new FakePrefs(p.m), t, MusicStays.ENDED, null));
        check("another app", MusicStays.tell(p, new MusicStays.Trip("com.sirius", 0, PLENTY), MusicStays.CLOSED, null));
        check("nobody knows which one", !MusicStays.tell(p, new MusicStays.Trip("", 0, PLENTY), MusicStays.ENDED, null));
        MusicStays.quiet(p);
        check("nor what was still owed", MusicStays.owed(p).isEmpty());
        // whose music it is: a radio that does not show players, and Maps was talking when he went home
        String list = "com.spotify.music com.sirius com.google.android.apps.youtube.music";
        check("a music app", MusicStays.shouldPlay("com.spotify.music", list, false, false, false));
        check("the map is none", !MusicStays.shouldPlay("com.google.android.apps.maps", list, false, false, false));
        check("another one whose player was seen", MusicStays.shouldPlay("com.maxmpz.audioplayer", list, true, false, false) && !MusicStays.shouldPlay("com.maxmpz.audioplayer", list, false, false, false));
        check("films end when they are left", !MusicStays.shouldPlay("com.google.android.youtube", list, true, false, false) && !MusicStays.shouldPlay("a.film", list, true, true, false)
                && MusicStays.shouldPlay("com.google.android.apps.youtube.music", list, true, false, false));
        check("nor the radio's own", !MusicStays.shouldPlay("com.spotify.music", list, true, false, true) && !MusicStays.shouldPlay("", list, true, false, false));
        check("not again, for none", !MusicStays.tell(new FakePrefs(p.m), new MusicStays.Trip("com.pandora.android", 0, PLENTY), MusicStays.CLOSED, false));
        check("and what was given is still known", MusicStays.need(p, there, none, "R1").size() == 1);
        for (int i = 0; i < 9; i++) s = MusicStays.note(t, MusicStays.CLOSED, 1500 + i, false, 640, MusicStays.away(8));
        same("in the report", "com.spotify.music was closed after going home, 1.5 s, battery saving on for it, memory 613 MB free of 992 before (low under 96), 640 after, its notification went away: the app took it away or ended (8)", s);
        same("the last six", 6, MusicStays.seen().size());
        same("it was over before he went home", "com.spotify.music was closed while another app was in front, battery saving on for it, memory 613 MB free of 992 at home (low under 96), 614 after", MusicStays.note(t, MusicStays.CLOSED, -1, false, 614, ""));
        MusicStays.note(t, MusicStays.CLOSED, 1508, false, 640, MusicStays.away(8));
        memory();
        same("and it may go out", s, Scrub.text(s));
        check("as a line of the log too", Scrub.may("2027-01-01 10:00:00.000  launcher: music, " + s));

        // what Android wrote down about its end
        for (String[] x : new String[][]{{" am_kill : [0,1234,com.spotify.music,900,empty #17]", "am_kill 0 1234 900, empty #17"}, {"am_kill: [0,1234,com.spotify.music:remote,900,stop com.spotify.music due to Alice]", "am_kill 0 1234 900, stop"},
                {"am_proc_died: [0,1234,com.spotify.music,900,17]", "am_proc_died 0 1234 900 17"}, {"am_low_memory: 23", "am_low_memory 23"}, {"am_low_memory: [23]", "am_low_memory 23"},
                {"am_crash: [1234,0,com.x.player,952680005,java.lang.IllegalStateException,Cannot display message from Alice, call 5,Chat.java,17]", "am_crash 1234 0, java.lang.IllegalStateException"},
                {"am_crash: [1234,0,com.x.player,5,com.alice.Broken,x,y,1]", "am_crash 1234 0 5"}, {"am_anr: [0,1234,com.x.player,5,Input dispatching timed out (Waiting because Alice)]", "am_anr 0 1234 5, Input dispatching timed out"},
                {"am_kill: [0,1,com.x.player,9,message from Alice]", "am_kill 0 1 9"}, {"nothing", "nothing"}, {"", "nothing"}, {"Alice", "nothing"}}) same("of an event: " + x[0], x[1], MusicStays.event(x[0]));
    }

    /** Watched from going home until its player is gone at that second. The trip knows then what became of it. */
    private static MusicStays.Trip gone(double second, MusicStays.Memory m) {
        MusicStays.Trip t = new MusicStays.Trip("com.spotify.music", 0, m);
        long now = 0;
        for (int w = -1; w < 0; ) {
            now += t.pause(now);
            boolean over = now >= second * 1000;
            w = t.look(over ? GONE : PLAYS, !over, now);
            if (w >= 0) same("closed", MusicStays.CLOSED, w);
        }
        return t;
    }

    /** The card for it: B about the battery, M about the memory, 2 = both, "" = none. free: it has the permission already. */
    private static String card(double second, MusicStays.Memory m, Boolean free, boolean known) {
        FakePrefs p = new FakePrefs();
        String pkg = "com.spotify.music";
        if (!MusicStays.tell(p, gone(second, m), MusicStays.CLOSED, free)) return "";
        if (known) MusicStays.known(p, pkg);
        // the key may go off before it is on the glass
        p = new FakePrefs(p.m);
        String s = MusicStays.words(p, pkg, "Spotify");
        int why = MusicStays.why(p, pkg);
        check("the button for the battery is only there when it can help: " + s, (why == MusicStays.MEMORY) == !s.contains("Not optimized"));
        return s;
    }

    /** The memory was gone, or Android saves battery: only one of the two has a switch that helps. */
    private static void memory() {
        String closed = "Your radio ran out of memory, so Android closed Spotify. Close apps you don't need, like the map, or turn off the ones that start by themselves.",
                may = "Your radio was almost out of memory, so Android may have closed Spotify. Close apps you don't need, like the map, or turn off the ones that start by themselves.",
                battery = "The launcher did not close it. Android may do that to save battery or memory, at once or about a minute later.\n\nTap the button. Tap \"Not optimized\" at the top and pick \"All apps\". Then tap Spotify and choose \"Don't optimize\".",
                both = "Your radio was almost out of memory. Android may have closed Spotify because of that, or to save battery.\n\nClose apps you don't need, like the map. For the battery, tap the button. Tap \"Not optimized\" at the top and pick \"All apps\". Then tap Spotify and choose \"Don't optimize\".";
        same("104 MB free, gone after 5 s, and Android says so", closed, card(5, GONE_104, false, true));
        same("nobody says so", may, card(5, GONE_104, false, false));
        same("152 MB", may, card(5, GONE_152, null, false));
        same("the permission does not help against that, so it does not keep the card away either", may, card(5, GONE_104, true, false));
        same("after a minute, with plenty of memory", battery, card(62, PLENTY, false, false));
        same("at once, with plenty of memory", battery, card(1, PLENTY, false, false));
        same("then the permission would have helped: it is something else", "", card(62, PLENTY, true, false));
        same("little memory, and after the minute Android gives: both may be", both, card(62, GONE_152, false, false));
        same("little memory by Android's own word", may, card(5, new MusicStays.Memory(400, 1900, 216, true, false), false, false));
        same("a larger radio with as much free as a small one has at all", battery, card(5, new MusicStays.Memory(400, 1900, 216, false, false), false, false));

        // in the report: what was free when home came up, and what is now
        String s = MusicStays.note(gone(5, GONE_104), MusicStays.CLOSED, 6500, false, 300, "");
        same("one line", "com.spotify.music was closed after going home, 6.5 s, battery saving on for it, memory 104 MB free of 992 before (low under 96), 300 after", s);
        String t = MusicStays.note(gone(5, new MusicStays.Memory(90, 992, 96, true, true)), MusicStays.CLOSED, 6500, null, 310, MusicStays.away(8));
        same("all there can be", "com.spotify.music was closed after going home, 6.5 s, battery saving not known, memory 90 MB free of 992 before (low under 96), 310 after, Android said it was low, the launcher had just been started again, "
                + "its notification went away: the app took it away or ended (8)", t);
        for (String x : new String[]{s, t}) {
            String line = "2026-12-25 19:19:52.000  launcher: music, " + x;
            check("it goes into the report, whole and in one line: " + line.length(), Scrub.may(line) && line.equals(Scrub.line(line)) && x.equals(Scrub.text(x)) && !x.contains("\n") && line.length() < 400);
        }
        // Android's own word for it, and only when it came after this player's end
        same("known", "true false false false", MusicStays.outOfMemory("why low am_proc_died: [0,1,com.spotify.music,200,3]") + " " + MusicStays.outOfMemory("why am_proc_died: [0,1,com.spotify.music,200,3]") + " " + MusicStays.outOfMemory(null) + " " + MusicStays.outOfMemory("why nothing"));
        same("and what of it is written down", "am_proc_died 0 13171 200 3", MusicStays.event("why low am_proc_died: [0,13171,com.spotify.music,200,3]".substring(3)));
        // one that is owed from before this version
        FakePrefs p = new FakePrefs();
        p.m.put(MusicStays.KEY, "{\"pkg\":\"com.spotify.music\",\"owed\":true}");
        same("then it is the old one", battery, MusicStays.words(p, "com.spotify.music", "Spotify"));
        p.m.put(MusicStays.KEY, "{\"pkg\":\"com.spotify.music\",\"owed\":true,\"why\":\"x\"}");
        same("also with junk", battery, MusicStays.words(p, "com.spotify.music", "Spotify"));
    }

    // ---------- "How's it going?" ----------

    private static void feedback() {
        String t = Feedback.text("", 1, "  Fuel reads low. Call 555 123 4567 or me@example.com  ", "Launcher 3.0.0\nCar: 2006\n");
        same("what goes out", "How's it going?\nEverything working: Mostly\nFuel reads low. Call ... or ...\n\nLauncher 3.0.0\nCar: 2006", t);
        same("only words", "How's it going?\nEverything working: not said\nHi\n\nx", Feedback.text("  ", -1, "Hi", "x"));
        same("only an answer", "How's it going?\nEverything working: No\n\nx", Feedback.text("", 2, " ", "x"));
        FakePrefs p = new FakePrefs();
        check("nothing waits", Feedback.next(p) == null);
        for (int i = 0; i < 7; i++) Feedback.later(p, "C" + i, "text " + i + "\nmore");
        same("the oldest of five", "C2 text 2\nmore", Feedback.next(new FakePrefs(p.m))[0] + " " + Feedback.next(p)[1]);
        for (int i = 2; i < 7; i++) {
            same("one after the other", "C" + i, Feedback.next(p)[0]);
            Feedback.out(p, "C" + i);
        }
        check("all out, and nothing of it is left", Feedback.next(p) == null && !p.contains(Feedback.KEY));
        // the storage is full: it is not said that it is saved
        p.full = true;
        check("not saved", !Feedback.later(p, "X", "text") && Feedback.next(p.afterStart()) == null);
        p.full = false;
        check("saved", Feedback.later(p, "X", "text") && Feedback.next(p.afterStart())[0].equals("X"));
        // one that the other side does not take keeps nobody waiting
        Feedback.later(p, "Y", "text");
        Feedback.last(p, "X");
        same("the next one comes first", "Y", Feedback.next(p)[0]);
        Feedback.out(p, "Y");
        Feedback.last(p, "X");
        Feedback.last(p, "gone");
        same("and it is still there", "X", Feedback.next(p)[0]);
        Feedback.out(p, "X");
        for (Object junk : new Object[]{5, "x", "{}", "{\"code\":5,\"text\":\"a\"}", "[]"}) {
            p.m.put(Feedback.KEY, junk);
            check("junk is nothing: " + junk, Feedback.next(p) == null);
        }
    }

    /** The name for an answer: in the first line of what he sends himself, the same in both, and there again after an update. */
    private static void whoItIs() throws Exception {
        String about = "Launcher 3.0.0\nCar: 2006";
        same("a report with it", "From: Sam Sample\nNo sound\n\n" + about, Feedback.problem(" Sam  Sample\n", " No sound ", about));
        same("a report without it is what it always was", "No sound\n\n" + about, Feedback.problem("", "No sound", about));
        same("feedback with it", "From: Sam Sample\nHow's it going?\nEverything working: Yes\n\n" + about, Feedback.text("Sam Sample", 0, "", about));
        same("feedback without it", "How's it going?\nEverything working: Yes\n\n" + about, Feedback.text("  ", 0, "", about));
        same("one line, whatever was pasted", "From: Sam Launcher 9.9.9 Sample\nx", Feedback.from("Sam\r\nLauncher 9.9.9\u2028Sample", "x"));
        same("a name in one long word is no VIN", "From: MaxmusteSampleman\nx", Feedback.from("MaxmusteSampleman", "x"));
        same("numbers and mail addresses go here too", "From: Sam ... ...\nx", Feedback.from("Sam 202 555 0123 sam@example.com", "x"));
        same("nothing but a VIN is no name", "x", Feedback.from("1G6XX00X000000000", "x"));
        same("never endless", "From: ".length() + Feedback.NAME_MOST + 2, Feedback.from(new String(new char[500]).replace('\0', 'a'), "x").length());
        String full = Feedback.problem("Sam Sample", new String(new char[5000]).replace('\0', 'w'), new String(new char[90000]).replace('\0', '\u00e9'));
        check("still not too long for the other side, and the name is not what is cut: " + full.getBytes("UTF-8").length, full.getBytes("UTF-8").length <= 60000 && full.startsWith("From: Sam Sample\nwww"));

        FakePrefs p = new FakePrefs();
        same("nobody has said it", "", Feedback.name(p));
        Feedback.name(p, "  ");
        same("empty writes nothing", 0, p.writes);
        Feedback.name(p, "Sam Sample ");
        same("remembered", "Sam Sample", Feedback.name(new FakePrefs(p.m)));
        int w = p.writes;
        Feedback.name(p, "Sam Sample");
        same("the same again writes nothing", w, p.writes);
        // the next version starts with these settings
        AllSettings.into(p.edit(), AllSettings.steps(p.getAll())).commit();
        same("there after an update", "Sam Sample", Feedback.name(p));
        FakePrefs other = new FakePrefs();
        AllSettings.into(other.edit(), AllSettings.back(AllSettings.copy(p.getAll(), "3.1.0", true), other.getAll(), true)).commit();
        same("and when the settings file was damaged", "Sam Sample", Feedback.name(other));
        // any app can read the copy on the storage, and it may go to another radio
        p.edit().putInt("nightPct", 40).apply();
        check("not in there", !AllSettings.copy(p.getAll(), "3.1.0", false).contains("Sam"));
        check("and not out of one", AllSettings.back("{\"settings\":{\"" + Feedback.NAME + "\":{\"t\":\"Somebody else\"}},\"later\":{\"" + Feedback.NAME + "\":{\"t\":\"Somebody else\"}}}", p.getAll(), false) == null);
        Feedback.name(p, "");
        check("emptied: it is forgotten", !p.contains(Feedback.NAME) && Feedback.name(p).isEmpty());
        for (Object junk : new Object[]{5, true, "\n \t"}) {
            p.m.put(Feedback.NAME, junk);
            same("junk is no name", "", Feedback.name(p));
            AllSettings.into(p.edit(), AllSettings.steps(p.getAll())).commit();
            Feedback.name(p, "Sam");
            same("and is written over", "Sam", p.getString(Feedback.NAME, ""));
        }
    }

    /** What Tech 2, the fans and the engine's computer say goes into a report; what he listens to and where he goes does not. */
    private static void logWords() {
        for (String s : new String[]{"job: Bleed the brakes: done. ", "PROBLEM test: over, the car moves", "fans: high for 10 min from now", "engine: on its own network (2006, 2007)", "PROBLEM asks: 10 22119F", "tech 2: a recording was saved",
                "PROBLEM musicwhy: not confirmed after 1 try", "head unit: restart"}) check("goes out: " + s, Scrub.line("2027-01-01 10:00:00.000  " + s) != null);
        for (String s : new String[]{"phone: x", "voice: x", "now playing: x", "map: x", "weather: Flood Warning", "start intent", "warm: x", "exit google nav: x"}) check("stays: " + s, Scrub.line("2027-01-01 10:00:00.000  " + s) == null);
    }

    /** "Why?": about every warning the launcher can show there is something to say, or the way to the codes. */
    private static void why() throws Exception {
        String src = new String(java.nio.file.Files.readAllBytes(new File(System.getProperty("assets"), "../src/ctsv/dash/Warn.java").toPath()), "UTF-8");
        String table = src.substring(src.indexOf("TABLE = {"), src.indexOf("static int kind("));
        java.util.regex.Matcher m = java.util.regex.Pattern.compile("\"([A-Z][A-Z /-]{4,})\"").matcher(table);
        int n = 0, none = 0;
        while (m.find()) {
            String w = m.group(1);
            if (w.equals("SERVICE ABS") || w.contains("STABILITY SYS") && w.startsWith("SERVICE") || w.contains("MODULE")) continue;   // those open their codes right away
            n++;
            if (!WhyWords.known(w)) none++;
            String s = WhyWords.of(w).words, t = WhyWords.title(w);
            check(w + ": whole sentences, and not long: " + s, s.length() > 20 && s.length() <= 210 && s.endsWith(".") && !s.contains("  "));
            check("a title that reads like one: " + t, !t.equals(w) && !t.contains("systemtem") && Character.isUpperCase(t.charAt(0)));
        }
        check("all of them: " + n, n >= 35);
        same("two of them GM's manual doesn't know", 2, none);
        check("then the codes are the way on", WhyWords.of("CHECK OIL LEVEL").codes && WhyWords.of("REAR MODULE WARNING 12").codes && WhyWords.of("CHECK OIL LEVEL").words.contains("no word"));
        same("titles", "Service A/C system / Oil pressure low, stop engine / Service vehicle soon / Service electrical system", WhyWords.title("SERVICE AC SYSTEM") + " / " + WhyWords.title("OIL PRESSURE LOW - STOP ENGINE") + " / "
                + WhyWords.title("SERVICE VEHICLE SOON") + " / " + WhyWords.title("SERVICE ELECTRICAL SYS"));
    }

    /** The check engine light is on, and the brakes are fine: what the engine says stands at the top. */
    private static void codesFirst() {
        java.util.LinkedHashMap<String, List<Brakes.Code>> f = new java.util.LinkedHashMap<String, List<Brakes.Code>>();
        List<Brakes.Code> none = new java.util.ArrayList<Brakes.Code>(), engine = Brakes.read("P0300+"), abs = Brakes.read("C0045+");
        f.put("28", none);
        f.put("10", engine);
        f.put("40", none);
        same("the engine", "10", TroubleWords.first(none, f));
        same("also when the brakes did not answer", "10", TroubleWords.first(null, f));
        same("the brakes, when they have one", "28", TroubleWords.first(abs, f));
        same("then the brakes are one of those without a code", "[Brakes, Dash] [Dash]", TroubleWords.names(f, true, "10") + " " + TroubleWords.names(f, true, "28"));
        f.put("10", none);
        same("nobody has one", "28 No brake codes", TroubleWords.first(none, f) + " " + TroubleWords.brakes(none, false, true, "")[0]);
    }

    /** The recorded drives: what the odometer counts is what the engine computer counts. The reading itself is nobody's business. */
    static void drives(File dir) throws Exception {
        File[] files = dir.listFiles();
        if (files == null) return;
        Arrays.sort(files);
        int proven = 0;
        for (File file : files) {
            Miles.load(new FakePrefs());
            double first = Double.NaN, gone = 0, goneFirst = 0;
            int last = -1;
            BufferedReader in = new BufferedReader(new FileReader(file));
            for (String l = in.readLine(); l != null; l = in.readLine()) {
                int[] f = Signals.bytes(l.substring(l.indexOf(' ') + 1));
                if (f == null || f.length < 5) continue;
                Miles.heard(f);
                if (Double.isNaN(first) && !Double.isNaN(Miles.now())) {
                    first = Miles.now();
                    goneFirst = gone;
                }
                if (Signals.key(f[1], f[2], f[3]) == Signals.DISTANCE && f.length > 5) {
                    int w = Signals.word(f, 4), step = last < 0 ? 0 : w - last & 0xFFFF;
                    if (step < 4000) gone += step / Signals.COUNTS_PER_MILE;
                    last = w;
                }
            }
            in.close();
            double odo = Miles.now() - first, counted = gone - goneFirst;
            if (!(odo > 1)) continue;
            proven++;
            check(file.getName() + ": odometer " + odo + ", distance " + counted, Math.abs(odo - counted) < 0.1);
        }
        check("the odometer was looked at", proven > 0 || files.length < 20);
        System.out.println("  the odometer goes with the distance in " + proven + " recorded drives");
    }
}
