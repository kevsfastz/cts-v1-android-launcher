package ctsv.dash;

import org.json.JSONObject;

import java.lang.management.ManagementFactory;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;

/** My gauges: what a gauge can show and how, the pages, the shift light, the warnings of the Track page, and the wideband. */
final class GaugeTests {
    private GaugeTests() {
    }

    private static final double NO = Double.NaN;

    private static void check(String what, boolean ok) {
        Tests.check(what, ok);
    }

    private static void same(String what, Object want, Object got) {
        Tests.same(what, want == null ? "nothing" : want, got == null ? "nothing" : got);
    }

    static void all() {
        Units.metric = false;
        Limits.load(new FakePrefs());
        ShiftLight.load(new FakePrefs());
        WarmUp.load(new FakePrefs());
        for (int year = 2004; year <= 2007; year++) values(year);
        for (int year = 2004; year <= 2007; year++) soon(year);
        for (int year = 2004; year <= 2007; year++) sameThing(year);
        numbers();
        styles();
        scales();
        places();
        ready();
        pages();
        fromBefore();
        past();
        bothSides();
        oilGoes();
        tooHot();
        lamp();
        asksAgain();
        underZero();
        sameNumber();
        twin();
        fourth();
        for (int kind = 0; kind < 3; kind++) feed(kind);
        for (int kind = 0; kind < 3; kind++) unsaid(kind);
        olderTurns();
        placeholder();
        for (int kind = 0; kind < 3; kind++) why(kind);
        light();
        warm();
        trouble();
        run();
        limits();
        wideband();
        settings();
        Units.metric = false;
        Limits.load(new FakePrefs());
    }

    private static GaugeValues of(int year) {
        return new GaugeValues(Book.of(year));
    }

    // ---------- what there is ----------

    private static void values(int year) {
        GaugeValues v = of(year);
        String w = year + ": ";
        check(w + "hundreds of them: " + v.count(), v.count() > 500);
        // the ids of 2.2.0 are in people's settings
        for (MyGauges.What x : MyGauges.What.values()) {
            check(w + "still there: " + x.id, v.find(x.id) != null && v.find(x.id).label.equals(x.label));
            check(w + "and without the book too: " + x.id, new GaugeValues(null).find(x.id) != null);
        }
        HashSet<String> faces = new HashSet<String>();
        int long_ = 0;
        for (GaugeValue g : v.all()) {
            check(w + "it has a name and a group: " + g.id, !g.label.isEmpty() && !g.face.isEmpty() && g.group != null && v.groups().contains(g.group));
            if (g.most && g.face.length() > 16) long_++;
            if (g.ask != null) same(w + "it may be asked: " + g.id, null, AskList.not(g.ask));
            faces.add(g.id);
        }
        same(w + "no id twice", v.count(), faces.size());
        same(w + "a common one fits under a gauge", 0, long_);
        // every value is in exactly one group besides the first
        int n = 0;
        for (String g : v.groups()) if (!g.equals(GaugeValues.MOST)) n += v.in(g).size();
        same(w + "in one group each", v.count(), n);
        same(w + "the first group", GaugeValues.MOST, v.groups().get(0));
        List<GaugeValue> first = v.in(GaugeValues.MOST);
        check(w + "about thirty common ones: " + first.size(), first.size() >= 25 && first.size() <= 40 && first.get(0).id.equals("oil"));
        // what the car says by itself and what it is asked for are one value
        same(w + "coolant is there once", "cool", v.find("10.coolant").id);
        check(w + "and could be asked", v.find("cool").ask.equals("10 220005"));
        check(w + "oil temperature only where the engine has it", (v.find(GaugeValue.OIL_TEMP) != null) == (year >= 2006));
        same(w + "nobody has it", null, v.find("10.nothing"));

        // what is only for GM stands last in its group
        int gm = 0;
        for (String g : v.groups()) if (!g.equals(GaugeValues.MOST)) {
            boolean last = false;
            for (GaugeValue x : v.in(g)) {
                if (x.forGm()) gm++;
                check(w + "for GM, so at the end: " + x.id, x.forGm() || !last);
                last = x.forGm();
            }
        }
        check(w + "there are some for GM: " + gm, gm > 0);
        units(w, v);

        // the search
        same(w + "oil", "oil", v.search("oil").get(0).id);
        check(w + "a word that is not finished", v.search("cool").get(0).id.equals("cool"));
        check(w + "what people say", ids(v.search("tranny temp")).contains("trans"));
        check(w + "GM's own name", ids(v.search("ECT")).contains("cool"));
        check(w + "by its group", v.search("spark").size() >= 2);
        check(w + "nothing", v.search("").isEmpty() && v.search("  ").isEmpty() && v.search("qqqq").isEmpty());
        for (String q : new String[]{"o", "oi", "tire", "temp", "fan", "bank 1", "wideband"}) {
            List<GaugeValue> l = v.search(q);
            check(w + "found once each: " + q + " " + l.size(), l.size() == new HashSet<GaugeValue>(l).size() && !l.isEmpty());
        }
        // it is in the list before anybody has set it up
        GaugeValue wide = v.find(Book.WIDEBAND);
        check(w + "a wideband that is not set up can't be asked", wide != null && wide.ask == null && wide.text(NO).equals("--"));
    }

    /** Until the Book has been read the launcher's own pages show the same names and scales as after it, only without a reading. */
    private static void soon(int year) {
        GaugeValues before = GaugeValues.soon(year), after = of(year);
        String w = year + ", before the book: ";
        check(w + "it says so", !before.read() && after.read());
        List<String> ids = new ArrayList<String>(Arrays.asList(WarmUp.VALUE));
        ids.addAll(Arrays.asList(GaugeValue.OIL, GaugeValue.OIL_TEMP, GaugeValue.COOLANT, GaugeValue.TRANS, GaugeValue.KNOCK, GaugeValue.RPM, "10.o2_1f", "10.o2_2f"));
        for (GaugePages.Page p : GaugeFace.ready(year)) for (GaugePages.Place x : p.places) ids.add(x.value());
        for (String id : ids) {
            GaugeValue a = before.find(id), b = after.find(id);
            if (id.equals(Book.WIDEBAND)) {
                same(w + "the wideband has its name", b.label, a.label);
                continue;
            }
            same(w + "there or not: " + id, b == null, a == null);
            if (a == null) continue;
            same(w + "the same: " + id, b.label + b.face + b.group + b.kind + b.lo + " " + b.hi + " " + b.digits + b.unit, a.label + a.face + a.group + a.kind + a.lo + " " + a.hi + " " + a.digits + a.unit);
            check(w + "not asked: " + id, a.ask == null && a.text(NO).equals("--"));
        }
        same(w + "one nobody knows yet has no name", "", before.place("10.tcc").label);
        same(w + "and after it the place says what is wrong", "Not in this car", after.place("10.nothing").label);
    }

    /** Every unit the Book has is known here too: a gauge shows the same number and the same unit as the Book does, in both kinds of units. */
    private static void units(String w, GaugeValues v) {
        HashSet<String> units = new HashSet<String>();
        for (GaugeValue g : v.all()) {
            if (g.book == null) continue;
            units.add(g.book.unit);
            for (int m = 0; m < 2; m++) {
                Units.metric = m == 1;
                String is = w + (m == 1 ? "metric: " : "US: ") + g.id + " in " + g.book.unit(m == 1);
                for (double x : new double[]{g.book.lo, g.book.hi, 10.5}) {
                    same(is + ", the number", (float) g.book.shown(x, m == 1), (float) g.shown(x));
                    check(is + ", and back", Math.abs(g.kept(g.shown(x)) - x) <= 1e-9 * Math.max(1, Math.abs(x)));
                }
                // the rpm, a ratio and a time say it by themselves
                if (!g.unitWord().isEmpty()) same(is + ", the unit", g.book.unit(m == 1), g.unitWord());
                else check(is + ", none", g.unit.isEmpty() || g.unit.equals("rpm") || g.unit.equals(":1") || g.unit.equals("time"));
                if (g.book.unit(false).startsWith("m") && g.book.unit(false).length() == 2 && !g.book.unit(false).equals("mi")) same(is + ", thousandths, not millions", g.book.unit(false), g.unit());
                if (!g.angle()) same(is + ", in capitals", g.unitWord().toUpperCase(java.util.Locale.US), g.unit().toUpperCase(java.util.Locale.US));
                String longest = "";
                if (g.kind == Book.Kind.WORD) for (int k = 0; k < 256; k++) if (g.text(k).length() > longest.length()) longest = g.text(k);
                check(is + ", its words fit: " + longest, longest.length() <= 20);
            }
            Units.metric = false;
        }
        check(w + "all kinds of units: " + units, units.containsAll(Arrays.asList("°F", "psi", "inHg", "inH2O", "mph", "%", "V")));
        GaugeValue map = v.find("10.map"), tank = v.find("10.tank_press");
        same(w + "manifold and tank", "10.0 inHg|2.0 inH2O", map.text(10) + " " + map.unitWord() + "|" + tank.text(2) + " " + tank.unitWord());
        Units.metric = true;
        same(w + "and metric", "34 kPa|0.50 kPa", map.text(10) + " " + map.unitWord() + "|" + tank.text(2) + " " + tank.unitWord());
        Units.metric = false;
        check(w + "a manifold at idle in the demo", GaugeDemo.now(map) >= 8 && GaugeDemo.now(map) <= 12);
    }

    private static List<String> ids(List<GaugeValue> l) {
        List<String> s = new ArrayList<String>();
        for (GaugeValue v : l) s.add(v.id);
        return s;
    }

    // ---------- how a number is written ----------

    private static void numbers() {
        GaugeValues v = of(2006);
        GaugeValue oil = v.find("oil"), batt = v.find("batt"), side = v.find("side"), rpm = v.find("rpm"), trim = v.find("10.trim_long_1"), knock = v.find("10.knock"), spark = v.find("10.spark");
        same("psi", "42", oil.text(41.7));
        same("volts", "14.2", batt.text(14.2));
        same("nobody knows it", "--", batt.text(NO));
        same("side g to the left, where nothing beside it says so", "−0.74 0.74 0.00", side.text(-0.74) + " " + side.text(0.74) + " " + side.text(-0.001));
        char[] on = new char[24];
        same("and on a gauge, whose bar says it", "0.74", new String(on, 0, side.write(-0.74, on)));
        same("rpm in steps of 50", "4,200 850 6,400", rpm.text(4212) + " " + rpm.text(866) + " " + rpm.text(6420));
        same("a trim has its sign", "+3.1 −3.1 0.0", trim.text(3.1) + " " + trim.text(-3.1) + " " + trim.text(0.04));
        same("degrees", "0.0° 2.5° 31°", knock.text(0) + " " + knock.text(2.5) + " " + spark.text(31));
        same("no minus in front of nothing", "0.0", trim.text(-0.04));
        same("a switch says its word", "On Off", v.find("10.fan_1").text(1) + " " + v.find("10.fan_1").text(0));
        same("units", "PSI|°F|V|G||%||MPH", oil.unit() + "|" + v.find("cool").unit() + "|" + batt.unit() + "|" + side.unit() + "|" + rpm.unit() + "|" + trim.unit() + "|" + knock.unit() + "|" + v.find("speed").unit());
        char[] c = new char[24];
        for (long n : new long[]{0, 7, -7, 42, 999, 1000, -1000, 12345, 1234567}) for (int places = 0; places < 4; places++) {
            String want = String.format(java.util.Locale.US, "%,." + places + "f", Math.abs(n) / Math.pow(10, places));
            same("written like everywhere", (n < 0 ? "−" : "") + want, new String(c, 0, GaugeValue.number(n, places, false, c)));
        }
        for (GaugeValue g : new GaugeValue[]{oil, batt, trim, v.find("cool")}) for (int i = 0; i < 5; i++) same("the lines of a graph", g.end(g.lo + (g.hi - g.lo) * i / 4), g.line(i));
        String cold = v.find("cool").line(0);
        Units.metric = true;
        check("and in the other units", !v.find("cool").line(0).equals(cold) && v.find("cool").line(0).equals(v.find("cool").end(v.find("cool").lo)));
        Units.metric = false;
        // while a gauge is drawn nothing new may be made, or the radio has to clean up behind it
        com.sun.management.ThreadMXBean m = (com.sun.management.ThreadMXBean) ManagementFactory.getThreadMXBean();
        long id = Thread.currentThread().getId();
        GaugeValue[] some = {oil, batt, side, rpm, trim, knock, v.find("cool")};
        long sum = 0, was = 0;
        for (int pass = 0; pass < 2; pass++) {
            was = m.getThreadAllocatedBytes(id);
            for (int i = 0; i < 50000; i++) {
                GaugeValue g = some[i % some.length];
                sum += g.write(i * 0.13 - 50, c) + g.step(i * 0.13);
            }
            was = m.getThreadAllocatedBytes(id) - was;
        }
        check("50,000 numbers make nothing new: " + was + " bytes " + (sum > 0), was < 5000);

        Units.metric = true;
        same("metric", "290 92 103", oil.text(42) + " " + v.find("cool").text(197.6) + " " + v.find("speed").text(64));
        same("metric units", "KPA °C KM/H KM", oil.unit() + " " + v.find("cool").unit() + " " + v.find("speed").unit() + " " + v.find("range").unit());
        for (GaugeValue g : v.all()) for (double x : new double[]{g.lo, g.hi, 33}) check("there and back: " + g.id, Math.abs(g.kept(g.shown(x)) - x) < 1e-6 * Math.max(1, Math.abs(x)));
        Units.metric = false;
    }

    // ---------- which style ----------

    private static void styles() {
        GaugeValues v = of(2006);
        String[] want = {"oil round", "cool round", "10.oil_temp round", "trans round", "batt round", "rpm number", "speed number", "fuel bar", "life bar", "10.throttle bar", "10.trim_long_1 zero",
                "10.trim_short_2 zero", "side zero", "10.knock graph", "10.spark graph", "10.o2_1f graph", "10.fan_1 light", "10.misfire number", "10.fuel_kind number", "10.maf number", "outside round"};
        for (String s : want) same("by itself: " + s, s.substring(s.indexOf(' ') + 1), GaugeStyle.byItself(v.find(s.substring(0, s.indexOf(' ')))).key);
        int n = 0;
        for (int year : new int[]{2004, 2006}) for (GaugeValue g : of(year).all()) {
            GaugeStyle s = GaugeStyle.byItself(g);
            n++;
            check("the one it comes with fits: " + g.id, GaugeStyle.fits(s, g));
            check("a number always fits: " + g.id, GaugeStyle.fits(GaugeStyle.NUMBER, g));
            check("a style nobody knows is the one it comes with", GaugeStyle.of("swirl", g) == s && GaugeStyle.of("", g) == s);
            for (GaugeStyle x : GaugeStyle.values()) {
                check("what fits is kept: " + g.id + " " + x.key, GaugeStyle.of(x.key, g) == (GaugeStyle.fits(x, g) ? x : s));
                if (GaugeStyle.fits(x, g) && x != GaugeStyle.NUMBER && x != GaugeStyle.LIGHT) check("it has a scale: " + g.id, g.hi > g.lo);
            }
        }
        check("looked at " + n, n > 1200);
        GaugeValue fan = v.find("10.fan_1"), oil = v.find("oil"), trim = v.find("10.trim_long_1"), maf = v.find("10.maf");
        check("a switch has no needle", !GaugeStyle.fits(GaugeStyle.NEEDLE, fan) && !GaugeStyle.fits(GaugeStyle.GRAPH, fan));
        check("oil pressure in all but the zero bar", !GaugeStyle.fits(GaugeStyle.ZERO, oil) && GaugeStyle.fits(GaugeStyle.REV, oil) && GaugeStyle.fits(GaugeStyle.LIGHT, oil));
        check("a trim grows from the middle", GaugeStyle.fits(GaugeStyle.ZERO, trim) && !GaugeStyle.fits(GaugeStyle.BAR, trim));
        check("a light without limits says nothing", !GaugeStyle.fits(GaugeStyle.LIGHT, maf));
        Limits.own(new FakePrefs(), maf.limits, new Limits.Range(NO, NO, 300, 350, ""));
        check("with his own limits it does", GaugeStyle.fits(GaugeStyle.LIGHT, maf));
        Limits.load(new FakePrefs());
    }

    private static void scales() {
        GaugeValues v = of(2006);
        same("oil", "0 20 40 60 80 100", marks(v.find("oil")));
        same("coolant", "100 140 180 220 260", marks(v.find("cool")));
        same("rpm", "0 1 2 3 4 5 6 7", marks(v.find("rpm")));
        same("speed", "0 40 80 120 160 200", marks(v.find("speed")));
        same("battery", "10 11 12 13 14 15 16 17", marks(v.find("batt")));
        for (int metric = 0; metric < 2; metric++) {
            Units.metric = metric == 1;
            for (GaugeValue g : v.all()) {
                if (!g.scale()) continue;
                double[] m = GaugeScale.marks(g, 7);
                check("two to eight numbers around it: " + g.id + " " + m.length, m.length >= 2 && m.length <= 8);
                for (int i = 0; i < m.length; i++) check("on the scale, one after the other: " + g.id, m[i] >= g.lo - 1e-6 * Math.abs(g.hi - g.lo) && m[i] <= g.hi + 1e-6 * Math.abs(g.hi - g.lo) && (i == 0 || m[i] > m[i - 1]));
            }
        }
        same("round numbers in bar's sister too", "0 100 200 300 400 500 600", marks(v.find("oil")));
        Units.metric = false;

        // GM's limits
        GaugeValue oil = v.find("oil"), cool = v.find("cool"), batt = v.find("batt"), tire = v.find("86.tire_lf");
        same("oil by the engine speed", "0 2 0 1 2 1", GaugeScale.level(oil, null, 3, 0) + " " + GaugeScale.level(oil, null, 5, 800) + " " + GaugeScale.level(oil, null, 30, 800) + " " + GaugeScale.level(oil, null, 19, 1500)
                + " " + GaugeScale.level(oil, null, 23, 4200) + " " + GaugeScale.level(oil, null, 85, 4200));
        same("coolant", "0 1 2", GaugeScale.level(cool, null, 243, 2000) + " " + GaugeScale.level(cool, null, 244, 2000) + " " + GaugeScale.level(cool, null, 254, 2000));
        same("battery", "2 1 0 0 2", GaugeScale.level(batt, null, 10.9, 0) + " " + GaugeScale.level(batt, null, 11.2, 0) + " " + GaugeScale.level(batt, null, 12, 0) + " " + GaugeScale.level(batt, null, 14.9, 0) + " " + GaugeScale.level(batt, null, 16.1, 0));
        same("a tire, out of the book", "2 1 0 1", GaugeScale.level(tire, null, 4, 0) + " " + GaugeScale.level(tire, null, 20, 0) + " " + GaugeScale.level(tire, null, 32, 0) + " " + GaugeScale.level(tire, null, 43, 0));
        for (String id : new String[]{"10.oil_temp", "intake", "outside", "side", "rpm", "10.knock", "10.spark", "10.maf", "10.trim_long_1", "speed", "range"})
            for (double x : new double[]{v.find(id).lo - 50, v.find(id).lo, v.find(id).hi, v.find(id).hi * 2}) same("GM names nothing, so it is white: " + id, 0, GaugeScale.level(v.find(id), null, x, 3000));
        same("nobody knows it: no color", 0, GaugeScale.level(cool, null, NO, 3000));
        // the quiet line
        same("normal", "190.0 221.0 NaN 30.0", GaugeScale.normal(cool, false, 0) + " " + GaugeScale.normal(cool, true, 0) + " " + GaugeScale.normal(oil, false, 2000) + " " + GaugeScale.normal(oil, false, 800));
        check("not while the engine stands", Double.isNaN(GaugeScale.normal(oil, false, 0)) && Double.isNaN(GaugeScale.normal(oil, false, NO)));
    }

    private static String marks(GaugeValue v) {
        StringBuilder b = new StringBuilder();
        for (double m : GaugeScale.marks(v, 7)) b.append(b.length() == 0 ? "" : " ").append(v.end(m));
        return b.toString();
    }

    // ---------- the places ----------

    private static void places() {
        for (String set : new String[]{"", "equal", "main", "daily", "sport", "tuning"}) for (int n : new int[]{1, 2, 4, 6, 8}) {
            GaugeSpot[] s = GaugeFace.spots(set, n);
            String w = "\"" + set + "\" with " + n + ": ";
            if (set.isEmpty()) same(w + "as many as asked for", n, s.length);
            for (int i = 0; i < s.length; i++) {
                check(w + "on the page: " + i, s[i].x0 >= 0 && s[i].x1 <= 1024 && s[i].y0 >= 76 && s[i].y1 <= 520 && s[i].x1 > s[i].x0 && s[i].y1 > s[i].y0);
                for (int k = 0; k < i; k++) check(w + "no two over each other: " + k + " " + i, s[i].x0 >= s[k].x1 || s[k].x0 >= s[i].x1 || s[i].y0 >= s[k].y1 - 2 || s[k].y0 >= s[i].y1 - 2);
                same(w + "a finger in its middle hits it", i, hit(s, (s[i].x0 + s[i].x1) / 2, (s[i].y0 + s[i].y1) / 2));
            }
        }
        GaugeValues v = of(2006);
        GaugeSpot strip = GaugeSpot.strip();
        same("the low line has no room for a dial", "BAR ZERO NUMBER LIGHT GRAPH", strip.style(GaugeStyle.ROUND, v.find("oil")) + " " + strip.style(GaugeStyle.NEEDLE, v.find("side")) + " "
                + strip.style(GaugeStyle.NUMBER, v.find("rpm")) + " " + strip.style(GaugeStyle.LIGHT, v.find("10.fan_1")) + " " + strip.style(GaugeStyle.GRAPH, v.find("10.knock")));
        for (GaugeValue g : v.all()) for (GaugeStyle s : GaugeStyle.values()) if (GaugeStyle.fits(s, g)) check("whatever is drawn there fits: " + g.id, GaugeStyle.fits(strip.style(s, g), g) && strip.takes(strip.style(s, g)));
    }

    private static int hit(GaugeSpot[] s, float x, float y) {
        for (int i = 0; i < s.length; i++) if (s[i].hit(x, y)) return i;
        return -1;
    }

    // ---------- the pages it comes with ----------

    private static String said(GaugePages g) {
        StringBuilder b = new StringBuilder();
        for (GaugePages.Page p : g.pages()) b.append(b.length() == 0 ? "" : ", ").append(p.name());
        return b.toString();
    }

    private static void ready() {
        for (int year : new int[]{0, 2004, 2005, 2006, 2007}) {
            GaugeValues v = of(year == 0 ? 2006 : year);
            GaugePages g = new GaugePages("");
            g.readyMade(GaugeFace.ready(year));
            same(year + ": after the install", "Main, Daily, Sport, Track, Warm-up, Tuning", said(g));
            for (GaugePages.Page p : g.pages()) {
                check("its look is one of the six", GaugeFace.of(p.look()).key.equals(p.look()));
                GaugeSpot[] s = GaugeFace.spots(GaugeFace.set(p), p.places.size());
                if (GaugeFace.fixed(p)) {
                    check("no places on " + p.name(), p.places.isEmpty());
                    continue;
                }
                same(p.name() + ": every place is filled", s.length, p.places.size());
                for (int i = 0; i < s.length; i++) {
                    GaugeValue x = v.find(p.places.get(i).value());
                    check(year + ", " + p.name() + ": this car has " + p.places.get(i).value(), x != null);
                    GaugeStyle t = GaugeFace.style(p, p.places.get(i), x);
                    if (!x.id.equals(Book.WIDEBAND)) same(p.name() + ": the style is one it can have", p.places.get(i).style(), t.key);
                    check(p.name() + ": and the place takes it", s[i].takes(t));
                }
            }
            // none of them has a thing the car can't say, and the red only where GM has it
            same("saved and read again", g.save(), new GaugePages(g.save()).save());
        }
        same("nobody has touched them: the car says it is a 2004", "trans", sport(2006, 2004));
    }

    /** The Sport page of a launcher that thought of another year first. */
    private static String sport(int before, int now) {
        GaugePages g = new GaugePages("");
        g.readyMade(GaugeFace.ready(before));
        GaugePages h = new GaugePages(g.save());
        h.readyMade(GaugeFace.ready(now));
        return h.find("sport").places.get(2).value();
    }

    private static void pages() {
        GaugePages g = new GaugePages("");
        g.readyMade(GaugeFace.ready(2006));
        GaugePages.Page p = g.twin(g.find("daily"));
        same("a copy stands right behind it", "Main, Daily, Daily 2, Sport, Track, Warm-up, Tuning", said(g));
        check("it looks the same and is a page of his own", p.look().equals("daily") && GaugeFace.set(p).equals("daily") && p.places.size() == 5 && p.id().startsWith("own"));
        p.places.get(0).value("oil");
        same("and has places of its own", "cool", g.find("daily").places.get(0).value());
        same("the next copy", "Daily 3", g.twin(p).name());
        p.name("Twelve lette");
        same("a long name still says which one", "Twelve let 2", g.twin(p).name());
        p = g.fresh();
        same("an empty page", "Page 10 4 main", p.name() + " " + p.places.size() + " " + p.look());
        for (GaugePages.Place x : p.places) same("nothing in it", "", x.value());
        same("another one", "Page 11", g.fresh().name());
        // from one of the launcher's own
        same("one more like Sport", "Sport 2", g.from(GaugeFace.ready("sport", 2006)).name());
        g.remove(g.find("sport"));
        check("away", !said(g).contains("Sport,"));
        same("and back by \"New page\"", "sport", g.from(GaugeFace.ready("sport", 2006)).id());
        // through an update nothing of it changes
        String before = said(g);
        GaugePages h = new GaugePages(g.save());
        h.readyMade(GaugeFace.ready(2006));
        same("all of them are still there", before, said(h));
        // a page he has changed keeps what he did when the year becomes known
        g = new GaugePages("");
        g.readyMade(GaugeFace.ready(0));
        g.find("sport").places.get(0).value("speed");
        g.find("sport").touch();
        g.readyMade(GaugeFace.ready(2004));
        same("his own page stays", "speed 10.oil_temp", g.find("sport").places.get(0).value() + " " + g.find("sport").places.get(2).value());
        int n = 0;
        while (g.fresh() != null) n++;
        check("there is an end to it: " + n, g.pages().size() == GaugePages.MOST_PAGES && g.twin(g.find("main")) == null);
        same("what stands beside a name", "6 gauges, Shift light, 3 bars, Empty", GaugeFace.what(g.find("main")) + ", " + GaugeFace.what(g.find("track")) + ", " + GaugeFace.what(g.find("warm")) + ", " + GaugeFace.what(g.pages().get(8)));
    }

    /** The page people have put together in 2.2.0 is there after the update, in front, and looks as it did. */
    private static void fromBefore() {
        for (int count : new int[]{4, 6}) {
            FakePrefs sp = new FakePrefs();
            sp.edit().putString("myGauges", "rpm,speed,outside,fuel,range,life").putInt("myGaugesCount", count).apply();
            AllSettings.into(sp.edit(), AllSettings.steps(sp.getAll())).commit();
            GaugePages g = new GaugePages(sp.getString(GaugePages.KEY, ""));
            g.readyMade(GaugeFace.ready(2006));
            same(count + " gauges of 2.2.0", "My gauges, Main, Daily, Sport, Track, Warm-up, Tuning", said(g));
            GaugePages.Page p = g.pages().get(0);
            String[] want = {"rpm", "speed", "outside", "fuel", "range", "life"};
            GaugeValues v = of(2006);
            GaugeSpot[] s = GaugeFace.spots(GaugeFace.set(p), p.places.size());
            same("as many as he had", count, p.places.size());
            float[][] at = count == 4 ? new float[][]{{158f, 286f}, {394f, 286f}, {630f, 286f}, {866f, 286f}} : new float[][]{{197f, 186f}, {512f, 186f}, {827f, 186f}, {197f, 399f}, {512f, 399f}, {827f, 399f}};
            for (int i = 0; i < count; i++) {
                same("place " + i, want[i], p.places.get(i).value());
                same("round, as all of them were there", GaugeStyle.ROUND, GaugeFace.style(p, p.places.get(i), v.find(want[i])));
                check("where it was: " + i, s[i].cx == at[i][0] && s[i].cy == at[i][1] && s[i].r == (count == 4 ? 92f : 82f));
            }
            // he changes one, and the rest stays
            p.places.get(1).style("needle");
            p.places.get(2).value("10.oil_temp");
            p.touch();
            AllSettings.into(sp.edit(), g.changes(sp.getAll())).commit();
            AllSettings.into(sp.edit(), AllSettings.steps(sp.getAll())).commit();
            g = new GaugePages(sp.getString(GaugePages.KEY, ""));
            g.readyMade(GaugeFace.ready(2006));
            p = g.pages().get(0);
            same("after the next start", "rpm speed/needle 10.oil_temp fuel", p.places.get(0).value() + " " + p.places.get(1).value() + "/" + p.places.get(1).style() + " " + p.places.get(2).value() + " " + p.places.get(3).value());
            same("and it is still the page of 2.2.0", GaugeFace.EQUAL, GaugeFace.set(p));
            check("settled", AllSettings.steps(sp.getAll()).isEmpty());
        }
        FakePrefs nobody = new FakePrefs();
        AllSettings.into(nobody.edit(), AllSettings.steps(nobody.getAll())).commit();
        GaugePages g = new GaugePages(nobody.getString(GaugePages.KEY, ""));
        g.readyMade(GaugeFace.ready(2006));
        same("who never touched it gets the new pages alone", "Main", g.pages().get(0).name());
    }

    // ---------- the last minutes ----------

    private static void past() {
        GaugePast.forget();
        GaugePast p = GaugePast.of("oil");
        float[] l = new float[5];
        p.last(l, 5, 100000);
        check("nothing yet", p.empty() && Float.isNaN(l[4]) && Float.isNaN(p.lowest));
        long t = 100000;
        for (int i = 0; i < 100; i++, t += 100) p.heard(40 + i / 10, t);
        p.last(l, 5, t - 100);
        same("one point every two seconds, the newest of them", "[41.0, 43.0, 45.0, 47.0, 49.0]", Arrays.toString(l));
        same("lowest and highest", "40.0 49.0", p.lowest + " " + p.highest);
        // nobody looked for a while
        t += 6000;
        p.heard(20, t);
        p.last(l, 5, t);
        same("a gap stays a gap", "[49.0, NaN, NaN, NaN, 20.0]", Arrays.toString(l));
        p.heard(NO, t + 2000);
        p.last(l, 3, t + 2000);
        same("nobody knows it: no point", "NaN", String.valueOf(l[2]));
        same("and no lowest", "20.0", String.valueOf(p.lowest));
        p.again();
        check("start over", Float.isNaN(p.lowest));
        p.heard(33, t + 2100);
        same("from the reading now", "33.0 33.0", p.lowest + " " + p.highest);
        // a quarter of an hour, and no more
        for (int i = 0; i < 2000; i++) p.heard(i, t += 2000);
        float[] all = new float[GaugePast.KEPT];
        p.last(all, all.length, t);
        same("fifteen minutes", "1550.0 1999.0", all[0] + " " + all[all.length - 1]);
        p.heard(5, t += 4000000L);
        p.last(all, all.length, t);
        check("after a long time nothing old is left", Float.isNaN(all[0]) && Float.isNaN(all[448]) && all[449] == 5f);
        // the engine starts
        GaugePast.engine(0, false, t);
        p.heard(9, t);
        GaugePast.engine(NO, false, t);
        GaugePast.engine(850, false, t);
        same("a start: nothing is known of this drive yet", "NaN NaN", p.lowest + " " + p.highest);
        p.heard(10, t += 1000);
        same("the starter's battery and the oil that is still on its way do not count", "NaN NaN", p.lowest + " " + p.highest);
        GaugePast r = GaugePast.of("rpm");
        r.heard(1400, t);
        same("the engine speed counts at once", "1400.0", String.valueOf(r.highest));
        p.heard(60, t += 5000);
        p.heard(55, t += 1000);
        GaugePast.engine(NO, false, t);
        GaugePast.engine(900, false, t += 1000);
        same("a reading that is missing is no start", "55.0 60.0", p.lowest + " " + p.highest);
        // the key goes off, and the engine that stands has no oil pressure
        GaugePast.engine(NO, true, t += 1000);
        p.heard(0, t += 1000);
        same("after the drive its numbers stay", "55.0 60.0", p.lowest + " " + p.highest);
        // or it says 0 first, and only then that it is off
        GaugePast.engine(800, false, t += 3000);
        p.heard(40, t += 6000);
        GaugePast.engine(810, false, t);
        GaugePast.engine(0, false, t += 100);
        p.heard(0, t += 100);
        GaugePast.engine(0, true, t += 100);
        p.heard(0, t += 1000);
        same("a stop that is said in two steps", "40.0 40.0", p.lowest + " " + p.highest);
        // straight to start: nobody has heard an engine speed of 0
        GaugePast.engine(800, false, t += 3000);
        same("the next start, also when the car never said 0", "NaN NaN", p.lowest + " " + p.highest);
        p.heard(44, t += 6000);
        GaugePast.engine(820, false, t);
        // the radio slept, and wakes up an hour later with the engine running
        GaugePast.engine(810, false, t += 3600000);
        same("and one nobody saw", "NaN NaN", p.lowest + " " + p.highest);
        GaugePast.forget();
        keyOff();
        cable();
        lowest();
        shown();
        starting();
        refused();
        behind();
        line();
    }

    /** One second of driving, ten readings of the engine speed and of the oil pressure. */
    private static long drive(GaugePast p, long t, double rpm, double psi, int seconds) {
        for (int i = 0; i < 10 * seconds; i++) {
            GaugePast.engine(rpm, false, t += 100);
            p.heard(psi, t);
        }
        return t;
    }

    /** The cable is pulled out, or loses the car, while the engine runs: that is no new drive, and no red one is forgotten. The key is: outside review d3. */
    private static void cable() {
        GaugeValue cool = new GaugeValues(null).find("cool");
        for (int how = 0; how < 6; how++) {
            GaugePast.forget();
            GaugePast p = GaugePast.of("cool");
            TrackRun run = new TrackRun();
            long t = drive(p, 100000, 2000, 262, 10);
            run.started(GaugePast.started(), GaugePast.rested());
            run.heard(new double[]{2000, 40, 0, 200, 262, 150}, new int[]{0, 0, 0, 0, 2, 0}, 60, t);
            // nothing is heard for ten minutes, and the page goes on looking
            if (how == 1) GaugePast.left();
            for (int i = 0; i < 600; i++) {
                GaugePast.engine(NO, how == 2 && i == 3, t += 1000);
                p.heard(NO, t);
            }
            if (how == 3) t += 3600000L;
            // the starter is heard: it stood
            if (how == 4) GaugePast.engine(0, false, t);
            // the key was off for ten seconds, and long before the cable
            if (how == 5) {
                t = drive(p, t, 2000, 190, 2);
                GaugePast.left();
                t = drive(p, t + 10000, 2000, 190, 2);
                for (int i = 0; i < 600; i++) GaugePast.engine(NO, false, t += 1000);
            }
            t = drive(p, t, 2000, 200, 10);
            run.started(GaugePast.started(), GaugePast.rested());
            boolean same = how == 0 || how == 5;
            String w = new String[]{"the cable was out", "the key was off", "the car said so", "for more than an hour", "the engine is started", "the cable, and a key long before it"}[how] + ": ";
            same(w + "the highest", same ? "262.0 2" : "200.0 0", p.highest + " " + GaugeScale.highest(cool, null, p));
            same(w + "the run", same ? "262.0 true" : "NaN false", run.most[TrackRun.COOLANT] + " " + run.red[TrackRun.COOLANT]);
        }
        GaugePast.forget();
    }

    /** The gauge was red for longer than a tap on the gas can make it, and is not any more: the lowest says so, however soon it was over: outside review d4. */
    private static void shown() {
        long was = android.os.SystemClock.now;
        GaugeValue oil = new GaugeValues(null).find("oil");
        for (int ms : new int[]{300, 700, 1200, 1400, 1800}) for (int from = 0; from < 1000; from += 100) {
            GaugePast.forget();
            OilWatch.reset();
            GaugePast p = GaugePast.of("oil");
            android.os.SystemClock.now = 3000000;
            for (int i = -9000 - from; i < 9000; i += 100) {
                long t = android.os.SystemClock.now += 100;
                double rpm = i < 0 ? 800 : 3500, psi = i < 0 ? 21.5 : i < ms ? 21 : 48;
                OilWatch.look(psi, rpm);
                GaugePast.engine(rpm, false, t);
                p.heard(psi, t);
            }
            same("21 psi at 3,500 rpm for " + ms + " ms, " + from, ms > 1000 ? 2 : 0, GaugeScale.lowest(oil, null, p));
        }
        OilWatch.reset();
        GaugePast.forget();
        android.os.SystemClock.now = was;
    }

    /** The lowest oil pressure keeps the color it had at its moment, with the engine speed of then: hunt 16. */
    private static void lowest() {
        GaugePast.forget();
        GaugeValue oil = new GaugeValues(null).find("oil");
        GaugePast p = GaugePast.of("oil");
        long t = drive(p, 100000, 800, 40, 6);
        t = drive(p, t, 800, 22, 5);
        t = drive(p, t, 3500, 48, 5);
        same("22 psi at idle was fine, and stays it at 3,500 rpm", "22.0 0", p.lowest + " " + GaugeScale.lowest(oil, null, p));
        // the gas is tapped: the engine speed is there before the oil pressure is
        t = drive(p, t, 800, 22, 3);
        GaugePast.engine(3500, false, t += 100);
        p.heard(21.9, t);
        t = drive(p, t, 3500, 48, 2);
        same("a moment of the old pressure with the new engine speed is no low one", 0, GaugeScale.lowest(oil, null, p));
        t = drive(p, t, 3000, 12, 3);
        same("12 psi at 3,000 rpm is red", 2, GaugeScale.lowest(oil, null, p));
        t = drive(p, t, 800, 11, 5);
        same("and stays it at idle, also under a lower one that is fine there", "11.0 2", p.lowest + " " + GaugeScale.lowest(oil, null, p));
        GaugePast.engine(0, false, t += 100);
        same("and with the engine off", 2, GaugeScale.lowest(oil, null, p));
        p.again();
        t = drive(p, drive(p, t, 850, 30, 7), 850, 28, 3);
        same("start over, and a new start", "28.0 0", p.lowest + " " + GaugeScale.lowest(oil, null, p));
        same("the highest one", "30.0 0", p.highest + " " + GaugeScale.highest(oil, null, p));
        drive(p, t, 5000, 60, 3);
        same("the highest is not judged with another engine speed", 0, GaugeScale.highest(oil, null, p));
        GaugeValue cool = new GaugeValues(null).find("cool");
        GaugePast c = GaugePast.of("cool");
        c.heard(190, t);
        c.heard(262, t);
        same("what has nothing to do with the engine speed is judged as before", "0 2", GaugeScale.lowest(cool, null, c) + " " + GaugeScale.highest(cool, null, c));
        GaugePast.forget();
    }

    /** No red for the oil and the battery while the starter turns and for five seconds after it, as the chime waits: hunt 26. */
    private static void starting() {
        GaugePast.forget();
        long was = android.os.SystemClock.now;
        GaugeValue oil = new GaugeValues(null).find("oil"), batt = new GaugeValues(null).find("batt"), cool = new GaugeValues(null).find("cool");
        android.os.SystemClock.now = 500000;
        GaugePast.engine(0, false, 500000);
        same("key on, the engine is off, the battery is low: red", 2, Limits.level("batt", 10, 0));
        GaugePast.engine(180, false, android.os.SystemClock.now += 200);
        same("the starter turns", "0 0", Limits.level("batt", 9.4, 180) + " " + GaugeScale.level(batt, null, 9.4, 180));
        GaugePast.engine(1100, false, android.os.SystemClock.now += 600);
        String s = "";
        for (int i = 0; i <= 6; i++) {
            GaugePast.engine(1100, false, android.os.SystemClock.now);
            s += Limits.level("oil", 0, 1100) + "" + GaugeScale.level(oil, null, 0, 1100) + Limits.level("batt", 10, 1100) + GaugeScale.level(batt, null, 10, 1100) + GaugeScale.level(cool, null, 262, 1100) + " ";
            android.os.SystemClock.now += 1000;
        }
        same("five seconds without a color, and from then on red; the coolant at once", "00002 00002 00002 00002 00002 22222 22222 ", s);
        // the engine stalls: red comes at once with the next start only after its own five seconds
        GaugePast.engine(300, false, android.os.SystemClock.now += 100);
        same("an engine that dies is no start", 2, Limits.level("batt", 10, 300));
        GaugePast.forget();
        android.os.SystemClock.now = was;
    }

    /** Another app is in front for a long time: it is still the same drive, and the car's own words go on counting: hunt 27. */
    private static void behind() {
        GaugePast.forget();
        boolean demo = Car.demo;
        Car.demo = false;
        CarState c = Rig.car;
        Rig.car = new CarState(new DriveTests.Told());
        GaugePast p = GaugePast.of("batt");
        long t = 900000;
        GaugePast.engine(800, false, t);
        Rig.car.volts = 14.2;
        for (int i = 0; i < 100; i++) GaugeFeed.past(800, t += 100);
        p.heard(12.1, t);
        // five minutes with the music in front: nobody looks at a page, but the car goes on talking
        for (int i = 0; i < 3000; i++) {
            if (i == 1500) Rig.car.volts = 15.4;
            if (i == 1520) Rig.car.volts = 14.2;
            GaugeFeed.past(1800, t += 100);
        }
        GaugePast.engine(1800, false, t += 100);
        p.heard(14.2, t);
        same("lowest and highest of the whole drive", "12.1 15.4", p.lowest + " " + p.highest);
        // and a real start in the time nobody looked
        GaugeFeed.past(0, t += 100);
        for (int i = 0; i < 100; i++) GaugeFeed.past(900, t += 100);
        same("a new start is noticed there too", "14.2 14.2", p.lowest + " " + p.highest);
        Rig.car = c;
        Car.demo = demo;
        GaugePast.forget();
    }

    /** What stands under the gauges of Performance: hunt 2. */
    private static void line() {
        same("a warning is on, and the gauges are fine", "1 WARNING ON", Limits.line(1, 0, 800, true));
        same("two", "2 WARNINGS ON", Limits.line(2, 1, 800, true));
        same("red goes first", "CHECK GAUGES", Limits.line(1, 2, 800, true));
        same("yellow", "WATCH GAUGES", Limits.line(0, 1, 800, true));
        same("the engine is off", "ENGINE OFF", Limits.line(0, 0, 0, true));
        same("all is well", "ALL SYSTEMS NORMAL", Limits.line(0, 0, 800, true));
        same("nobody knows yet", "WAITING FOR THE ENGINE", Limits.line(0, 0, Double.NaN, false));
    }

    /** The key goes off while the engine runs. The car never says that its engine speed is 0. */
    private static void keyOff() {
        CarState c = new CarState(new DriveTests.Told());
        long t = 100000;
        int[][] runs = {{0x88, 0xFF, 0x40, 0x06, CarState.KEY_RUN}, {0x88, 0x1B, 0x10, 0x10, 0x0C, 0x80}, {0x88, 0x4B, 0x10, 0x11, 48}};
        for (int[] f : runs) c.frame(f, t += 50);
        same("it runs", "800.0 192.0", c.rpmShown() + " " + c.oilShown());
        c.frame(new int[]{0x88, 0xFF, 0x40, 0x06, CarState.KEY_OFF + 2}, t += 1000);
        same("the key is on accessory: no engine speed and no oil pressure", "NaN NaN", c.rpmShown() + " " + c.oilShown());
        c.frame(runs[0], t += 1000);
        same("the key is back on: the numbers of before do not come back", "NaN NaN", c.rpmShown() + " " + c.oilShown());
        c.frame(new int[]{0x88, 0x1B, 0x10, 0x10, 0, 0}, t += 50);
        same("the engine computer says it stands", 0.0, c.rpmShown());
        c.frame(runs[1], t += 1000);
        c.frame(runs[2], t += 50);
        same("and it runs again", "800.0 192.0", c.rpmShown() + " " + c.oilShown());
    }

    // ---------- asking the car ----------

    /** Only what is on the glass is asked for, and nothing any more once it is gone. */
    private static void feed(int kind) {
        String w = LinkTests.KIND[kind];
        Rig r = LinkTests.car(kind);
        GaugeValues v = of(kind == LinkTests.OLD_BOX ? 2004 : 2006);
        GaugePages g = new GaugePages("");
        g.readyMade(GaugeFace.ready(kind == LinkTests.OLD_BOX ? 2004 : 2006));
        GaugeFeed f = new GaugeFeed();
        final int[] fast = {0};
        f.fast = (x, y, at) -> fast[0]++;
        List<GaugeValue> l = new ArrayList<GaugeValue>();
        for (GaugePages.Place p : g.find("main").places) l.add(v.find(p.value()));
        said(true);
        f.show(l, false);
        check(w + "the main page needs no questions once the car has said all of it by itself", !f.asking());
        said(false);
        l.clear();
        for (GaugePages.Place p : g.find("tuning").places) if (v.find(p.value()).ask != null) l.add(v.find(p.value()));
        int before = out(r);
        f.show(l, false);
        r.run(6000, true);
        check(w + "the Tuning page asks", f.asking() && out(r) > before);
        double known = 0;
        for (GaugeValue x : l) if (!Double.isNaN(f.now(x, android.os.SystemClock.now))) known++;
        // the older engine of the tests knows its speed and its oil life only
        check(w + "and hears: " + known + " of " + l.size(), kind == LinkTests.OLD_BOX || known >= 2);
        // the page is asked for once more, with one of the next page: what is known stays until the next answer
        String knew = "";
        for (GaugeValue x : l) knew += x.text(f.now(x, android.os.SystemClock.now)) + " ";
        l.add(v.find("cool"));
        f.show(l, false);
        l.remove(l.size() - 1);
        String knows = "";
        for (GaugeValue x : l) knows += x.text(f.now(x, android.os.SystemClock.now)) + " ";
        same(w + "going to the next page empties no gauge", knew, knows);
        // another page: only its own values go on
        l.clear();
        l.add(v.find("rpm"));
        l.add(v.find("oil"));
        l.add(v.find("cool"));
        f.show(l, true);
        fast[0] = 0;
        r.run(4000, true);
        double rpm = f.now(v.find("rpm"), android.os.SystemClock.now);
        check(w + "rpm as fast as it goes: " + fast[0] / 4.0 + " a second, " + rpm, fast[0] >= (kind == LinkTests.BOX_AND_CABLE ? 100 : 20) && rpm > 100);
        List<String> asked = new ArrayList<String>(kind == LinkTests.OLD_BOX ? r.device.onBus : LinkTests.ecu(r).told);
        int from = asked.size();
        r.run(2000, true);
        asked = new ArrayList<String>(kind == LinkTests.OLD_BOX ? r.device.onBus : LinkTests.ecu(r).told);
        for (String s : asked.subList(from, asked.size())) check(w + "nothing of the page before is asked: " + s, !s.contains("22 11 A6") && !s.contains("2211A6"));
        f.stop();
        r.run(300, true);
        from = out(r);
        fast[0] = 0;
        r.run(6000, true);
        same(w + "it goes away: not one question more", from, out(r));
        same(w + "and nothing is told", 0, fast[0]);
        check(w + "what was heard is old now", Double.isNaN(f.now(v.find("10.knock"), android.os.SystemClock.now)));
        // the cable is gone, or the key is off: not the last number for ever
        l.clear();
        l.add(v.find("10.knock"));
        f.show(l, false);
        r.run(3000, true);
        GaugeValue k = v.find("10.knock");
        boolean was = !Double.isNaN(f.now(k, android.os.SystemClock.now));
        check(w + "a number that does not come any more is none", !was || Double.isNaN(f.now(k, android.os.SystemClock.now + 2000)));
        f.stop();
        // what the car says by itself
        Car.oilPsi = 44;
        same(w + "by itself", 44.0, f.now(v.find("oil"), android.os.SystemClock.now));
        Car.oilPsi = Float.NaN;
        check(w + "never a 0 for what nobody knows", Double.isNaN(f.now(v.find("oil"), android.os.SystemClock.now)) && Double.isNaN(f.now(v.find("fuel"), 0)) == Float.isNaN(Car.fuelPct));
        LinkTests.clean(w, r);
    }

    /** The car has said everything, or nothing yet. */
    private static void said(boolean is) {
        Car.oilPsi = is ? 42 : Float.NaN;
        Car.coolantF = is ? 196 : Float.NaN;
        Car.transF = is ? 148 : Float.NaN;
        Car.intakeF = is ? 104 : Float.NaN;
        Car.batteryV = is ? 14.1f : Float.NaN;
        Car.outsideF = is ? 81 : Float.NaN;
        Car.fuelPct = is ? 62 : Float.NaN;
        Car.oilLife = is ? 62 : Float.NaN;
        Car.speed = Car.rpm = is ? 0 : Float.NaN;
        Car.lateralG = is ? 0 : Float.NaN;
    }

    /** How often the engine was asked for that so far. */
    private static int asked(Rig r, String id) {
        int n = 0;
        for (String s : r.device.module instanceof Rig.Ls6 ? r.device.onBus : LinkTests.ecu(r).told) if (s.replace(" ", "").contains("22" + id)) n++;
        return n;
    }

    /**
     * 3.0.0 on a 2006, key on, engine off: "--" for the transmission on Track and Warm-up. The car had said it when the key was turned
     * on, and nobody asked. What the car has not said is asked for, on every page, until the car says it.
     */
    private static void unsaid(int kind) {
        String w = LinkTests.KIND[kind] + ", not said: ";
        Rig r = LinkTests.car(kind);
        boolean old = kind == LinkTests.OLD_BOX;
        ThisCar.load(new FakePrefs());
        ThisCar.choose(old ? 2004 : 2006);
        java.util.Map<String, String> module = old ? ((Rig.Ls6) r.device.module).values : LinkTests.ecu(r).values;
        // 12 degrees Celsius
        module.put("1940", "34");
        module.put("0005", "32");
        GaugeValues v = of(old ? 2004 : 2006);
        GaugeValue trans = v.find("trans"), cool = v.find("cool");
        said(false);
        GaugeFeed f = new GaugeFeed();
        for (int page = 0; page < 3; page++) {
            // Warm-up, Track, and one with nothing else on it
            List<GaugeValue> l = new ArrayList<GaugeValue>();
            for (String id : page == 0 ? new String[]{GaugeValue.OIL_TEMP, "cool", "trans"} : page == 1 ? new String[]{"rpm", "oil", GaugeValue.OIL_TEMP, "cool", "trans", GaugeValue.KNOCK} : new String[]{"trans"}) if (v.find(id) != null) l.add(v.find(id));
            f.stop();
            r.run(6000, true);
            f.show(l, page == 1);
            check(w + "nobody knows it yet, " + page, Double.isNaN(f.now(trans, android.os.SystemClock.now)));
            int gone = 0;
            for (int i = 0; i < 40; i++) {
                r.run(200, true);
                if (i % 5 == 0) f.unsaid();
                if (i >= 15 && Double.isNaN(f.now(trans, android.os.SystemClock.now))) gone++;
            }
            same(w + "as on the Tech 2 page, " + page, "54", trans.text(f.now(trans, android.os.SystemClock.now)));
            same(w + "and it does not come and go, " + page, 0, gone);
            if (page < 2) same(w + "the coolant too, " + page, "50", cool.text(f.now(cool, android.os.SystemClock.now)));
            int n = asked(r, "1940");
            r.run(5000, true);
            check(w + "once a second at most: " + (asked(r, "1940") - n), asked(r, "1940") - n >= 2 && asked(r, "1940") - n <= 7);
        }
        // now the car says it: that counts from the same moment on, and nobody asks any more
        Car.transF = 55;
        same(w + "the car's word is the newer one", 55.0, f.now(trans, android.os.SystemClock.now));
        f.unsaid();
        same(w + "also right after the last answer", 55.0, f.now(trans, android.os.SystemClock.now));
        r.run(2500, true);
        same(w + "the car says it", 55.0, f.now(trans, android.os.SystemClock.now));
        int n = asked(r, "1940");
        r.run(5000, true);
        same(w + "and is not asked any more", n, asked(r, "1940"));
        check(w + "nothing at all", !f.asking());
        // the key was turned off and on, and it was missed again
        Car.transF = Float.NaN;
        f.unsaid();
        r.run(2500, true);
        same(w + "missed once more", "54", trans.text(f.now(trans, android.os.SystemClock.now)));
        // the page is left: not one question more
        f.stop();
        r.run(500, true);
        n = asked(r, "1940");
        r.run(5000, true);
        same(w + "nobody looks", n, asked(r, "1940"));
        ThisCar.load(new FakePrefs());
        LinkTests.clean(w, r);
    }

    /** Track on a 2004: ten answers a second for everything. What the car has not said takes a part of them, and gives it back when the car says it. */
    private static void olderTurns() {
        Rig r = LinkTests.car(LinkTests.OLD_BOX);
        ThisCar.load(new FakePrefs());
        ThisCar.choose(2004);
        java.util.Map<String, String> module = ((Rig.Ls6) r.device.module).values;
        for (String x : "11A6 115C 1940 0005 000F".split(" ")) module.put(x, "80");
        ClimbTests.set(r, LinkTests.OLD_BOX, 3000);
        GaugeValues v = of(2004);
        List<GaugeValue> l = new ArrayList<GaugeValue>();
        for (String id : new String[]{"rpm", "oil", "intake", "cool", "trans", GaugeValue.KNOCK}) l.add(v.find(id));
        String[] missed = {"1940", "0005", "000F"};
        said(false);
        final int[] rpm = {0};
        GaugeFeed f = new GaugeFeed();
        f.fast = (x, y, at) -> rpm[0]++;
        f.show(l, true);
        double[] rate = new double[2];
        for (int is = 0; is < 2; is++) {
            for (int i = 0; i < 6; i++) {
                if (i % 2 == 0) f.unsaid();
                r.run(500, true);
            }
            rpm[0] = 0;
            int[] was = {asked(r, missed[0]), asked(r, missed[1]), asked(r, missed[2])};
            for (int i = 0; i < 20; i++) {
                if (i % 2 == 0) f.unsaid();
                r.run(500, true);
            }
            rate[is] = rpm[0] / 10.0;
            for (int i = 0; i < 3; i++) {
                int n = asked(r, missed[i]) - was[i];
                if (is == 0) check("2004, Track: " + missed[i] + " is asked for while the car has not said it: " + n, n >= 5 && n <= 12);
                else same("2004, Track: " + missed[i] + " is not asked for any more once the car has said it", 0, n);
            }
            if (is == 0) check("2004, Track: and they stand there", !Double.isNaN(f.now(v.find("cool"), android.os.SystemClock.now)) && !Double.isNaN(f.now(v.find("intake"), android.os.SystemClock.now)));
            said(true);
        }
        check("2004, Track: the engine speed gets its answers back: " + rate[0] + " a second, then " + rate[1], rate[1] >= rate[0] + 1.5);
        // near the shift point nothing but the engine speed, also when the car has not said something, and the number stays meanwhile
        said(false);
        f.unsaid();
        r.run(3000, true);
        f.near(true, android.os.SystemClock.now);
        r.run(200, true);
        int[] was = {asked(r, missed[0]), asked(r, missed[1]), asked(r, missed[2])};
        int gone = 0;
        for (int i = 0; i < 6; i++) {
            f.unsaid();
            r.run(500, true);
            if (Double.isNaN(f.now(v.find("trans"), android.os.SystemClock.now))) gone++;
        }
        for (int i = 0; i < 3; i++) same("2004, Track: " + missed[i] + " waits near the shift point", 0, asked(r, missed[i]) - was[i]);
        same("2004, Track: and its number stays", 0, gone);
        f.near(false, android.os.SystemClock.now);
        r.run(3000, true);
        for (int i = 0; i < 3; i++) check("2004, Track: " + missed[i] + " goes on after it", asked(r, missed[i]) > was[i]);
        f.stop();
        r.run(500, true);
        int n = asked(r, missed[0]);
        r.run(3000, true);
        same("2004, Track is left", n, asked(r, missed[0]));
        ThisCar.load(new FakePrefs());
        LinkTests.clean("2004, Track: ", r);
    }

    /** What the engine computer says in place of a number nobody has measured does not become one because the engine starts. */
    private static void placeholder() {
        Rig r = LinkTests.car(LinkTests.CABLE);
        Rig.Ecu e = LinkTests.ecu(r);
        Book.Value v = Book.of(2006).value("10.outside");
        Reads reads = new Reads();
        r.talk = Rig.STANDS;
        r.device.answers.put(Sender.RPM, Rig.STANDS);
        e.values.put("0046", "43");
        // one answer, and the next one not before a minute has gone by
        reads.want(java.util.Arrays.asList(v), 60000);
        r.run(4000, true);
        same("engine off", Reads.EARLY, reads.text(v));
        r.talk = Rig.RUNS;
        r.device.answers.put(Sender.RPM, Rig.RUNS);
        r.run(3000, true);
        check("it runs", CarLink.engineRuns());
        same("the engine runs, and it is still the answer of before", Reads.EARLY + " NaN", reads.text(v) + " " + reads.number(v));
        // asked again it is a number, the same one too, and stays it when the engine is switched off
        reads.stop();
        reads.want(java.util.Arrays.asList(v), 60001);
        r.run(3000, true);
        same("measured", "81", reads.text(v));
        r.talk = Rig.STANDS;
        r.device.answers.put(Sender.RPM, Rig.STANDS);
        r.run(3000, true);
        check("it stands", !CarLink.engineRuns());
        same("that was measured", "81", reads.text(v));
        reads.stop();
        r.run(500, true);
        LinkTests.clean("the placeholder: ", r);
    }

    /** What the car says by itself and what it answers mean the same, in the same unit: the gauge does not jump when one takes over from the other. */
    private static void sameThing(int year) {
        GaugeValues v = of(year);
        // the bytes of the answer, what the launcher makes of the car's own message, and how far apart they may be
        Object[][] x = {{"trans", new int[]{0x34}, 53.6, 1.0}, {"cool", new int[]{0x7D}, 185.0, 1.0}, {"intake", new int[]{0x33}, 51.8, 1.0}, {"speed", new int[]{100}, 62.1, 0.5}, {"fuel", new int[]{0xE8}, 91.0, 0.5},
                {"life", new int[]{0x9E}, 62.0, 0.5}, {"batt", new int[]{124}, 12.4, 0.05}};
        for (Object[] o : x) {
            GaugeValue g = v.find((String) o[0]);
            if (g.ask == null) continue;
            double is = g.book.number((int[]) o[1]);
            check(year + " " + o[0] + " " + g.ask + ": " + is, Math.abs(is - (Double) o[2]) <= (Double) o[3]);
            check(year + " " + o[0] + " may be asked", AskList.not(g.ask) == null);
        }
    }

    /** A page without readings says why, in one line. */
    private static void why(int kind) {
        String w = LinkTests.KIND[kind] + ", why: ";
        Rig r = LinkTests.car(kind);
        GaugeValues v = of(kind == LinkTests.OLD_BOX ? 2004 : 2006);
        List<GaugeValue> main = new ArrayList<GaugeValue>(), tuning = new ArrayList<GaugeValue>();
        for (GaugePages.Place p : GaugeFace.ready("main", 2006).places) main.add(v.find(p.value()));
        for (GaugePages.Place p : GaugeFace.ready("tuning", 2006).places) if (v.find(p.value()) != null) tuning.add(v.find(p.value()));
        GaugeWhy y = new GaugeWhy();
        r.run(3000, true);
        same(w + "all is well", null, y.look(main, android.os.SystemClock.now));
        same(w + "the engine as well", Engine.not(), y.look(tuning, android.os.SystemClock.now));
        // whoever has switched the sending off still sees what the car says by itself: nothing is said on those pages
        Sender.allowed = false;
        same(w + "sending is off, and nothing needs it", null, y.look(main, android.os.SystemClock.now));
        check(w + "sending is off, and something does", String.valueOf(y.look(tuning, android.os.SystemClock.now)).contains("Settings, System"));
        Sender.allowed = true;
        LinkTests.clean(w, r);
        // it has got something back that it did not expect: nothing is asked for a while, and nobody can do anything about it here. Hunt 54
        for (int i = 0; i < 4; i++) {
            broken();
            same(w + "not for ten seconds", null, y.look(tuning, android.os.SystemClock.now));
            r.run(9000, true);
            same(w + "nor after nine", null, y.look(tuning, android.os.SystemClock.now));
            r.run(i == 0 ? 8000 : 2000, true);
            // the first time it is over by then; after that it takes a minute, then five, and then the next key
            same(w + "it goes on by itself, but not for ever, " + i, i == 0 ? Engine.not() : i < 3 ? GaugeWhy.GOES_ON : GaugeWhy.UNTIL_KEY, y.look(tuning, android.os.SystemClock.now));
            same(w + "what the car says by itself comes all the same", null, y.look(main, android.os.SystemClock.now));
            r.run(i == 1 ? 55000 : i == 2 ? 295000 : 0, true);
            y.look(tuning, android.os.SystemClock.now);
        }
        Sender.disconnected();
        same(w + "no cable", "The car isn't connected. Check the cable and turn the key on.", y.look(main, android.os.SystemClock.now));
        Car.demo = true;
        same(w + "with demo data there are readings", null, y.look(main, android.os.SystemClock.now));
        Car.demo = false;
    }

    private static void broken() {
        try {
            java.lang.reflect.Method m = Sender.class.getDeclaredMethod("fault", String.class);
            m.setAccessible(true);
            m.invoke(null, "a test");
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
    }

    /** The engine does not have the transmission's temperature: the large gauge says so, and Warm-up does not wait for it. Hunt 44. */
    private static void refused() {
        Rig r = LinkTests.car(LinkTests.CABLE);
        GaugeValues v = of(2006);
        GaugeValue trans = v.find("trans"), oil = v.find(GaugeValue.OIL_TEMP);
        LinkTests.ecu(r).values.remove(trans.ask.substring(5));
        GaugeFeed f = new GaugeFeed();
        f.show(Arrays.asList(trans, oil), false);
        same("nobody has said anything yet", "null false", f.why(trans, android.os.SystemClock.now) + " " + f.never(trans));
        for (int i = 0; i < 10; i++) {
            r.run(1000, true);
            f.unsaid();
        }
        long now = android.os.SystemClock.now;
        same("the reason, in words", "The car does not have this. true", f.why(trans, now) + " " + f.never(trans));
        same("what comes has none", "null false", f.why(oil, now) + " " + f.never(oil));
        same("and what is not on the page", null, f.why(v.find("cool"), now));
        boolean[] gives = {true, true, !f.never(trans)};
        check("the other two are warm: ready", WarmUp.ready(new double[]{212, 197, NO}, gives));
        same("and it says which", "Oil and coolant are warm.", WarmUp.says(new double[]{212, 197, NO}, gives));
        same("one alone", "Coolant is warm.", WarmUp.says(new double[]{NO, 197, NO}, new boolean[]{false, true, false}));
        check("nothing at all is not ready", !WarmUp.ready(new double[]{NO, NO, NO}, new boolean[3]));
        // nothing on the wire for a moment is no refusal
        LinkTests.ecu(r).values.put(trans.ask.substring(5), "78");
        f.stop();
        r = LinkTests.car(LinkTests.CABLE);
        LinkTests.ecu(r).silent = true;
        f.show(Arrays.asList(oil), false);
        r.run(8000, true);
        check("no answer: a reason, but nobody gives it up: " + f.why(oil, android.os.SystemClock.now), f.why(oil, android.os.SystemClock.now) != null && !f.never(oil));
        f.stop();
        LinkTests.ecu(r).silent = false;
    }

    /** How many questions for the engine have gone out. */
    private static int out(Rig r) {
        if (r.device.module instanceof Rig.Ls6) {
            int n = 0;
            for (String s : r.device.onBus) if (s.startsWith("6C 10 F1 22")) n++;
            return n;
        }
        return LinkTests.ecu(r).told.size();
    }

    /** What only looks at the other side of a limit sets nothing there. */
    private static void bothSides() {
        FakePrefs sp = new FakePrefs();
        Limits.load(sp);
        GaugeValues v = of(2006);
        OwnLimits o = new OwnLimits(v.find("cool"));
        o.choose(OwnLimits.OWN);
        same("his own begins with GM's", "NaN NaN 243.0 253.0", four(o.range()).replace("242.0", "243.0").replace("252.0", "253.0").replace("254.0", "253.0"));
        String was = four(o.range());
        o.side(true);
        same("now he looks at under: there is no number, and none is set", was + " true true", four(o.range()) + " " + Double.isNaN(o.yellow()) + " " + Double.isNaN(o.red()));
        o.side(false);
        same("a look at under and back", was, four(o.range()));
        same("and a cold start is not in the red", 0, o.range().level(70));
        // a number he has set himself stays when he turns to the other side
        o.side(true);
        o.step(false, 1);
        check("the first tap puts one there: " + o.yellow(), o.yellow() > 120 && o.yellow() < 145 && Double.isNaN(o.red()));
        String low = o.redLow + " " + o.yellowLow;
        o.side(false);
        same("what he has set stays", low, o.range().redLow + " " + o.range().yellowLow);
        Limits.own(sp, "cool", o.range());
        same("also the next time", four(o.range()), four(new OwnLimits(v.find("cool")).range()));
        // the battery has both sides from GM
        o = new OwnLimits(v.find("batt"));
        o.choose(OwnLimits.OWN);
        Limits.Range gm = Limits.gm("batt", 0);
        boolean first = o.low;
        o.step(false, first ? 1 : -1);
        same("the other side stays with GM", first ? gm.yellowHigh + " " + gm.redHigh : gm.redLow + " " + gm.yellowLow, first ? o.range().yellowHigh + " " + o.range().redHigh : o.range().redLow + " " + o.range().yellowLow);
        // the two sides never cross, or every reading would be red
        Limits.load(new FakePrefs());
        o = new OwnLimits(v.find("cool"));
        o.choose(OwnLimits.OWN);
        for (int i = 0; i < 53; i++) o.step(true, -1);
        check("red over 200: " + o.red(), Math.abs(o.red() - 200) < 1.5);
        o.side(true);
        for (int i = 0; i < 200; i++) o.step(true, 1);
        check("red under stays below it: " + o.red(), o.red() < o.range().yellowHigh && o.range().level(o.red() + 0.5) < 2);
        FakePrefs cross = new FakePrefs();
        cross.edit().putString("limits", "{\"v\":\"cool\",\"own\":true,\"rl\":210,\"rh\":200}").apply();
        Limits.load(cross);
        same("and a file with crossed ones does not count", 0, GaugeScale.level(v.find("cool"), null, 195, 2000));
        // two lines for one value: the second one never comes to life
        FakePrefs two = new FakePrefs();
        two.edit().putString("limits", "{\"v\":\"oil\",\"own\":true,\"rl\":5}\n{\"v\":\"oil\",\"own\":true,\"rl\":70}\n{\"new\":1}").apply();
        Limits.load(two);
        Limits.own(two, "oil", null);
        Limits.load(new FakePrefs(new HashMap<String, Object>(two.getAll())));
        check("back to normal stays that way: " + two.getString("limits", ""), Limits.own("oil") == null && two.getString("limits", "").contains("new"));
        Limits.load(new FakePrefs());
    }

    /** He sets only the upper side of the oil pressure: under it GM's minimum still goes with the engine speed. */
    private static void oilGoes() {
        FakePrefs sp = new FakePrefs();
        Limits.load(sp);
        GaugeValue oil = of(2006).find("oil");
        OwnLimits o = new OwnLimits(oil);
        o.choose(OwnLimits.OWN);
        o.side(false);
        for (int i = 0; i < 10; i++) o.step(false, -1);
        Limits.own(sp, oil.limits, o.range());
        for (int again = 0; again < 2; again++) {
            for (double[] x : new double[][]{{900, 12}, {900, 4}, {5000, 21}, {5000, 26}, {5000, 72}})
                same("at " + x[0] + " rpm, " + x[1] + " psi", x[1] == 72 ? 1 : Limits.gm("oil", x[0]).level(x[1]), GaugeScale.level(oil, null, x[1], x[0]));
            check("the scale moves", Limits.goes(Limits.own("oil")));
            Limits.load(new FakePrefs(new HashMap<String, Object>(sp.getAll())));
        }
        Trouble t = new Trouble();
        GaugeValue[] five = {oil, null, null, null, null};
        t.look(five, new double[]{40, NO, NO, NO, NO}, 5000, 1000);
        t.look(five, new double[]{15, NO, NO, NO, NO}, 5000, 9000);
        same("whose number it is", "GM minimum 24 PSI at this RPM", t.line(15, 5000));
        // set by him, it stands still
        o = new OwnLimits(oil);
        o.side(true);
        for (int i = 0; i < 3; i++) o.step(true, 1);
        Limits.own(sp, oil.limits, o.range());
        check("his own minimum counts at every speed", !Limits.goes(Limits.own("oil")) && GaugeScale.level(oil, null, o.red() - 1, 900) == 2 && GaugeScale.level(oil, null, o.red() - 1, 5000) == 2);
        Limits.load(new FakePrefs());
    }

    private static String four(Limits.Range r) {
        return r.redLow + " " + r.yellowLow + " " + r.yellowHigh + " " + r.redHigh;
    }

    /** In Celsius a scale can go under zero that does not in Fahrenheit. */
    private static void underZero() {
        Units.metric = true;
        GaugeValues v = of(2006);
        for (String id : new String[]{"outside", "intake"}) {
            GaugeValue g = v.find(id);
            for (double m : GaugeScale.marks(g, 7)) {
                double c = g.shown(m);
                same(id + " at " + c, (c < -0.05 ? "−" : "") + (Math.abs(c - Math.rint(c)) < 0.05 ? String.format("%.0f", Math.abs(c)) : String.format("%.1f", Math.abs(c))), g.end(m));
            }
            same(id + ", the lowest end", "−17.8", g.line(0));
        }
        Units.metric = false;
        same("a trim keeps its signs", "−25 0 +25", v.find("10.trim_long_1").end(-25) + " " + v.find("10.trim_long_1").end(0) + " " + v.find("10.trim_long_1").end(25));
    }

    /** What shows the same number as its mark is warm. */
    private static void sameNumber() {
        WarmUp.load(new FakePrefs());
        ShiftLight.load(new FakePrefs());
        double c71 = 71 * 9 / 5.0 + 32, c43 = Math.floor(43 * 9 / 5.0 + 32);
        check("160 on the screen, 160 the mark", !WarmUp.cold(WarmUp.OIL, c71) && !ShiftLight.waits(c71, 196));
        check("and 159 is cold", WarmUp.cold(WarmUp.OIL, 159.4) && ShiftLight.waits(159.4, 196));
        Units.metric = true;
        check("43 on the screen, 43 the mark", !WarmUp.cold(WarmUp.TRANS, c43));
        check("and 42 is cold", WarmUp.cold(WarmUp.TRANS, 42 * 9 / 5.0 + 32));
        Units.metric = false;
        check("nobody knows it: cold for the page, but the light waits for nothing", WarmUp.cold(WarmUp.OIL, NO) && !ShiftLight.waits(NO, NO) && ShiftLight.waits(NO, 100));
    }

    /** Warm is not ready when something is too hot. */
    private static void tooHot() {
        same("coolant", "Coolant is over its limit.", WarmUp.hot(new boolean[]{false, true, false}));
        same("two of them", "Coolant and transmission are over their limits.", WarmUp.hot(new boolean[]{false, true, true}));
        same("none", null, WarmUp.hot(new boolean[3]));
    }

    /** What was only looked ahead goes out again when it does not come. */
    private static void lamp() {
        ShiftLight.load(new FakePrefs());
        ShiftLight l = new ShiftLight();
        l.rpm(6210, 6100, 1000, false);
        check("lit by looking ahead", l.now());
        l.rpm(6190, 6110, 1016, false);
        check("it does not tremble", l.now());
        l.rpm(6110, 6110, 1100, false);
        check("he has lifted before he was there: it goes out", !l.now());
        l.rpm(6210, 6205, 2000, false);
        l.rpm(6100, 6100, 2100, false);
        check("he was there: it stays until 150 under it", l.now());
        l.rpm(6040, 6040, 2200, false);
        check("and goes out then", !l.now());
        // a jump in the last reading alone is no gear either
        Climb c = new Climb();
        long t = 1000;
        for (double x : new double[]{5650, 5700, 6100}) c.heard(x, t += 50);
        same("400 rpm in 50 ms", 6100.0, c.now(6100, t));
    }

    /** What a page knows, and what it must not go on knowing. */
    private static void asksAgain() {
        Rig r = LinkTests.car(LinkTests.CABLE);
        Rig.Ecu e = LinkTests.ecu(r);
        ThisCar.load(new FakePrefs());
        ThisCar.choose(2006);
        e.values.put("0032", "E000");
        e.values.put("1144", "80");
        Book b = Book.of(2006);
        GaugeFeed f = new GaugeFeed();
        final List<Double> came = new ArrayList<Double>();
        f.fast = (x, y, at) -> came.add(y);
        // the wideband moves to another input: the bytes of the old one say nothing there
        GaugeValue tank = new GaugeValue(b.wideband(Wideband.find("innovate"), false), "", "", Book.Kind.GRAPH), ac = new GaugeValue(b.wideband(Wideband.find("innovate"), true), "", "", Book.Kind.GRAPH);
        f.show(Arrays.asList(tank), false);
        r.run(3000, true);
        check("it reads: " + f.volts(tank, android.os.SystemClock.now), f.volts(tank, android.os.SystemClock.now) > 0);
        f.show(Arrays.asList(ac), false);
        check("the other input has not said anything yet", Double.isNaN(f.volts(ac, android.os.SystemClock.now)) && Double.isNaN(f.now(ac, android.os.SystemClock.now)));
        r.run(3000, true);
        check("now it has: " + f.volts(ac, android.os.SystemClock.now), f.volts(ac, android.os.SystemClock.now) > 2);
        // the wire is dead: 0 volts are no very rich engine
        e.values.put("1144", "00");
        r.run(1500, true);
        check("0 volts", f.volts(ac, android.os.SystemClock.now) == 0 && Double.isNaN(f.now(ac, android.os.SystemClock.now)));
        // the question fails
        e.values.put("1144", "80");
        r.run(1500, true);
        ((Asks.Heard) field(f, "heard")).no(ac.ask, "");
        check("a question that fails leaves no volts", Double.isNaN(f.volts(ac, android.os.SystemClock.now)));
        // Track: the engine speed fails, and it is said at once
        GaugeValues v = new GaugeValues(b);
        GaugeValue rpm = v.find("rpm"), oil = v.find("oil");
        ClimbTests.set(r, LinkTests.CABLE, 3000);
        e.values.put("1470", "80");
        f.show(Arrays.asList(rpm, oil), true);
        r.run(2000, true);
        Car.rpm = 2900;
        came.clear();
        ((Asks.Heard) field(f, "heard")).no(rpm.ask, "");
        check("whoever follows the engine speed hears that it failed: " + came, came.size() == 1 && Double.isNaN(came.get(0)));
        same("and what the car says by itself counts", 2900.0, f.now(rpm, android.os.SystemClock.now));
        r.run(1000, true);
        long t = android.os.SystemClock.now;
        same("an engine speed is old after half a second", "true true", (f.now(rpm, t) == 3000) + " " + (f.now(rpm, t + 900) == 2900));
        // the oil pressure is asked for and said: an answer of a while ago does not hide what the car says now
        Car.oilPsi = 11;
        check("the answer first: " + f.now(oil, t), f.now(oil, t) != 11);
        same("but not for five seconds", 11.0, f.now(oil, t + 2500));
        Car.oilPsi = Car.rpm = Float.NaN;
        f.stop();
        b.wideband(null, false);
        LinkTests.clean("asks again: ", r);
        // the older engine: near the shift point nothing but its speed, and it ends by itself when no speed comes any more
        r = LinkTests.car(LinkTests.OLD_BOX);
        ThisCar.choose(2004);
        for (String x : "11A6 115C".split(" ")) ((Rig.Ls6) r.device.module).values.put(x, "80");
        v = of(2004);
        ClimbTests.set(r, LinkTests.OLD_BOX, 5000);
        f = new GaugeFeed();
        f.show(Arrays.asList(v.find("rpm"), v.find("oil"), v.find("10.knock")), true);
        r.run(3000, true);
        f.near(true, android.os.SystemClock.now);
        r.device.onBus.clear();
        r.run(2000, true);
        check("quiet: only its speed", !String.join(" ", r.device.onBus).contains("11 5C") && String.join(" ", r.device.onBus).contains("00 0C"));
        r.run(5000, true);
        check("after four seconds the others are asked for again, without another word", String.join(" ", r.device.onBus).contains("11 5C") || String.join(" ", r.device.onBus).contains("11 A6"));
        f.stop();
        ThisCar.load(new FakePrefs());
        LinkTests.clean("the older one: ", r);
    }

    private static Object field(Object o, String name) {
        try {
            java.lang.reflect.Field x = o.getClass().getDeclaredField(name);
            x.setAccessible(true);
            return x.get(o);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
    }

    /** The page of 2.2.0 had four gauges, here it has one now. There the fourth one is changed: it does not become the second one here. */
    private static void fourth() {
        FakePrefs p = new FakePrefs();
        p.edit().putString("myGauges", "rpm,speed,oil,fuel,cool,batt").putInt("myGaugesCount", 4).apply();
        AllSettings.into(p.edit(), AllSettings.steps(p.getAll())).commit();
        GaugePages g = new GaugePages(p.getString(GaugePages.KEY, ""));
        GaugePages.Page m = g.pages().get(0);
        while (m.places.size() > 1) m.places.remove(1);
        AllSettings.into(p.edit(), g.changes(p.getAll())).commit();
        String[] six = p.getString("myGauges", "").split(",", -1);
        six[3] = "outside";
        p.edit().putString("myGauges", String.join(",", six)).commit();
        AllSettings.into(p.edit(), AllSettings.steps(p.getAll())).commit();
        m = new GaugePages(p.getString(GaugePages.KEY, "")).pages().get(0);
        same("it stays the fourth", 4, m.places.size());
        if (m.places.size() == 4) same("what it shows", "||outside", m.places.get(1).value() + "|" + m.places.get(2).value() + "|" + m.places.get(3).value());
        // a setting of another kind never gets as far as the pages
        FakePrefs odd = new FakePrefs();
        odd.edit().putString("shiftRpm", "6200").putInt("gaugePages", 5).putString("warmOil", "x").putInt("wideband", 1).putString("troubleLook", "1").apply();
        AllSettings.into(odd.edit(), AllSettings.steps(odd.getAll())).commit();
        ShiftLight.load(odd);
        TrackSet.load(odd);
        WarmUp.load(odd);
        same("settings of the wrong kind are put right at the start", "6200 160 null", ShiftLight.at + " " + WarmUp.mark(0) + " " + WidebandSet.gauge(odd)[0]);
        check("also the pages", new GaugePages(odd.getString(GaugePages.KEY, "")).pages().isEmpty());
    }

    /** The copy of the page of 2.2.0 is laid out like it. */
    private static void twin() {
        FakePrefs p = new FakePrefs();
        p.edit().putString("myGauges", "rpm,speed,oil,fuel,cool,batt").putInt("myGaugesCount", 6).apply();
        AllSettings.into(p.edit(), AllSettings.steps(p.getAll())).commit();
        GaugePages g = new GaugePages(p.getString(GaugePages.KEY, ""));
        g.readyMade(GaugeFace.ready(2006));
        for (GaugePages.Page of : new ArrayList<GaugePages.Page>(g.pages())) {
            GaugePages.Page two = g.twin(of);
            same("the copy of " + of.name() + " is laid out like it", GaugeFace.set(of), GaugeFace.set(two));
        }
    }

    // ---------- the shift light ----------

    private static void light() {
        FakePrefs sp = new FakePrefs();
        TrackSet.load(sp);
        same("how it comes", "6200 amber edges warm big", ShiftLight.at + " " + ShiftLight.NAME[ShiftLight.col].toLowerCase() + " " + ShiftLight.STYLES[ShiftLight.style].toLowerCase() + (ShiftLight.warm ? " warm" : "") + (TrackSet.look == Trouble.BIG ? " big" : ""));
        check("that is normal", TrackSet.normal());
        ShiftLight l = new ShiftLight();
        double[][] grows = {{4399, 0}, {4400, 0}, {4850, 0.25}, {5300, 0.5}, {6110, 0.95}, {5300, 0.5}, {900, 0}};
        for (double[] g : grows) {
            l.rpm(g[0], 1000, false);
            check("it goes with the engine, up and down: " + g[0] + " " + l.grown(), Math.abs(l.grown() - g[1]) < 0.001 && !l.now());
        }
        l.rpm(6200, 5000, false);
        check("shift now, at once and at full strength", l.now() && l.grown() == 1f && l.beat(5000) == 1f);
        same("four pulses a second: full, then down to 55 %", "1.0 1.0 0.77 0.55 1.0", r2(l.beat(5000)) + " " + r2(l.beat(5089)) + " " + r2(l.beat(5170)) + " " + r2(l.beat(5249)) + " " + r2(l.beat(5250)));
        l.rpm(6300, 5100, false);
        check("the pulse does not begin again", r2(l.beat(5170)).equals("0.77"));
        l.rpm(6051, 5300, false);
        check("a little under it still counts", l.now());
        l.rpm(6049, 5400, false);
        check("150 under it is over, and it follows the engine again", !l.now() && l.grown() > 0.9f && l.beat(5400) == 0f);
        l.rpm(6500, 5500, true);
        check("held back: dark, whatever the engine does", !l.now() && l.grown() == 0f);
        l.rpm(6500, 5600, false);
        l.rpm(NO, 5700, false);
        check("nobody knows the rpm: dark", !l.now() && l.grown() == 0f);

        // cold
        check("the oil is cold", ShiftLight.waits(159, 200) && !ShiftLight.waits(160, 100));
        check("2004 and 2005: the coolant says it", ShiftLight.waits(NO, 169) && !ShiftLight.waits(NO, 170));
        check("nobody knows either: it is not held back for ever", !ShiftLight.waits(NO, NO));
        TrackSet.warm(sp, false);
        check("he does not want to wait", !ShiftLight.waits(60, 60));

        // what he sets
        for (int i = 0; i < 100; i++) TrackSet.rpm(sp, 1);
        same("not over the end", 7000, ShiftLight.at);
        for (int i = 0; i < 100; i++) TrackSet.rpm(sp, -1);
        same("nor under it", 3000, ShiftLight.at);
        TrackSet.style(sp, ShiftLight.RING);
        TrackSet.color(sp, ShiftLight.RED);
        TrackSet.look(sp, Trouble.CARD);
        ShiftLight.at = ShiftLight.col = ShiftLight.style = TrackSet.look = 0;
        TrackSet.load(sp);
        same("after the next start", "3000 6 2 false 1", ShiftLight.at + " " + ShiftLight.col + " " + ShiftLight.style + " " + ShiftLight.warm + " " + TrackSet.look);
        TrackSet.back(sp);
        check("back to normal", TrackSet.normal() && ShiftLight.at == 6200);
        FakePrefs junk = new FakePrefs();
        junk.edit().putInt("shiftRpm", 99999).putInt("shiftColor", -3).putInt("shiftStyle", 17).putInt("troubleLook", 9).apply();
        TrackSet.load(junk);
        check("numbers that can't be are the normal ones", TrackSet.normal());
        TrackSet.load(new FakePrefs());
        same("a mark for each color", ShiftLight.COLOR.length, ShiftLight.MARK.length);
        same("a name for each color", ShiftLight.COLOR.length, ShiftLight.NAME.length);
    }

    private static String r2(float f) {
        String s = String.format(java.util.Locale.US, "%.2f", f);
        return s.endsWith("0") ? s.substring(0, 3) : s;
    }

    // ---------- warm ----------

    private static void warm() {
        FakePrefs sp = new FakePrefs();
        WarmUp.load(sp);
        boolean[] all = {true, true, true}, old = {false, true, true};
        same("two are cold", "Oil and transmission are still cold.", WarmUp.says(new double[]{118, 174, 84}, all));
        same("one is", "Oil is still cold.", WarmUp.says(new double[]{118, 174, 150}, all));
        same("all three", "Oil, coolant and transmission are still cold.", WarmUp.says(new double[]{70, 70, 70}, all));
        same("warm", "Oil, coolant and transmission are warm.", WarmUp.says(new double[]{212, 197, 131}, all));
        same("2004 and 2005", "Coolant and transmission are warm.", WarmUp.says(new double[]{NO, 197, 131}, old));
        check("ready", WarmUp.ready(new double[]{160, 170, 110}, all) && !WarmUp.ready(new double[]{159, 170, 110}, all) && WarmUp.ready(new double[]{NO, 170, 110}, old));
        check("what was not heard is not warm", !WarmUp.ready(new double[]{NO, 200, 200}, all));
        check("and not called cold", !WarmUp.says(new double[]{NO, NO, NO}, all).contains("cold") && !WarmUp.says(new double[]{NO, 200, 200}, all).contains("cold"));
        WarmUp.step(sp, WarmUp.OIL, 1);
        WarmUp.step(sp, WarmUp.TRANS, -2);
        WarmUp.load(new FakePrefs());
        WarmUp.load(sp);
        same("his own marks after the next start", "165 170 100", WarmUp.mark(0) + " " + WarmUp.mark(1) + " " + WarmUp.mark(2));
        for (int i = 0; i < 100; i++) WarmUp.step(sp, WarmUp.OIL, 1);
        check("on the scale of the page", WarmUp.mark(0) < WarmUp.HI[0]);
        Units.metric = true;
        WarmUp.back(sp);
        WarmUp.step(sp, WarmUp.COOLANT, 1);
        same("five degrees of what is on the screen", 80, Math.round(Units.temp(WarmUp.mark(1))));
        Units.metric = false;
        check("not normal", !WarmUp.normal());
        WarmUp.back(sp);
        check("back to normal", WarmUp.normal() && !sp.contains("warmOil"));
        sp.edit().putInt("warmOil", 9999).apply();
        WarmUp.load(sp);
        same("a mark that can't be", 160, WarmUp.mark(0));
        WarmUp.load(new FakePrefs());
    }

    // ---------- trouble ----------

    private static void trouble() {
        GaugeValues v = of(2006);
        GaugeValue[] five = {v.find("oil"), v.find(GaugeValue.OIL_TEMP), v.find("cool"), v.find("trans"), v.find("10.knock")};
        Trouble t = new Trouble();
        double[] x = {58, 236, 203, 171, 0};
        long now = 100000;
        t.look(five, x, 5000, now);
        check("all is well", t.what == null);
        x[0] = 4;
        Trouble start = new Trouble();
        start.look(five, x, 700, now);
        start.look(five, x, 900, now + 4900);
        check("the pressure of an engine that has just started is no trouble", start.what == null);
        start.look(five, x, 900, now + 5100);
        check("after five seconds it is", start.what == five[0]);
        x[0] = 23;
        t.look(five, x, 5000, now += 6000);
        same("under GM's minimum: at once", five[0], t.what);
        same("in words", "OIL PRESSURE LOW|GM minimum 24 PSI at this RPM", t.says(x[0], 5000) + "|" + t.line(x[0], 5000));
        same("the minimum goes with the engine", "GM minimum 18 PSI at this RPM", t.line(12, 2000));
        x[0] = 30;
        t.look(five, x, 5000, now += 1900);
        check("it does not flicker at the edge", t.what == five[0]);
        t.look(five, x, 5000, now += 200);
        check("two seconds later it is over", t.what == null);
        x[2] = 254;
        t.look(five, x, 5000, now += 100);
        same("coolant", "COOLANT TOO HOT|GM: overheated from 253 °F", t.says(x[2], 5000) + "|" + t.line(x[2], 5000));
        x[3] = 291;
        t.look(five, x, 5000, now += 100);
        same("the one that shows stays", five[2], t.what);
        x[0] = 10;
        t.look(five, x, 5000, now += 100);
        same("but oil pressure goes first", five[0], t.what);
        x[0] = 60;
        t.look(five, x, 5000, now += 2100);
        same("and then the next one", five[2], t.what);
        x[2] = 200;
        t.look(five, x, 5000, now += 2100);
        same("transmission", "TRANSMISSION TOO HOT|GM's limit is 290 °F", t.says(x[3], 5000) + "|" + t.line(x[3], 5000));
        x[3] = 171;
        t.look(five, x, 5000, now += 2100);
        check("over", t.what == null);
        // the engine speed is missing again and again: the five seconds do not begin again
        Trouble gaps = new Trouble();
        double[] y = {40, 210, 200, 170, 0};
        gaps.look(five, y, 5000, now);
        for (int i = 0; i < 8; i++) gaps.look(five, y, i % 2 == 0 ? NO : 5000, now += 1000);
        y[0] = 10;
        gaps.look(five, y, 5000, now += 100);
        same("low oil pressure after a gap in the engine speed", five[0], gaps.what);
        // the battery has a red on both sides: while it recovers the words do not turn around
        GaugeValue[] battery = {of(2006).find("batt")};
        Trouble b = new Trouble();
        b.look(battery, new double[]{10.5}, 2000, now);
        same("too low", "BATTERY TOO LOW", b.says(10.5, 2000));
        b.look(battery, new double[]{13.8}, 2000, now += 500);
        same("it recovers", "BATTERY TOO LOW|GM's limit is 11.0 V", b.says(13.8, 2000) + "|" + b.line(13.8, 2000));
        // his own limit
        FakePrefs sp = new FakePrefs();
        x[1] = 262;
        t.look(five, x, 5000, now += 100);
        check("GM names none for the oil temperature", t.what == null);
        Limits.own(sp, five[1].limits, new Limits.Range(NO, NO, 250, 260, ""));
        t.look(five, x, 5000, now += 100);
        same("his own", "OIL TEMP TOO HIGH|Your limit is 260 °F", t.says(x[1], 5000) + "|" + t.line(x[1], 5000));
        x[1] = NO;
        t.look(five, x, 5000, now += 2100);
        check("a reading that is gone is no trouble", t.what == null);
        Limits.load(new FakePrefs());
        float lo = 2, hi = 0;
        for (int ms = 0; ms < 5000; ms += 10) {
            lo = Math.min(lo, Trouble.breath(ms));
            hi = Math.max(hi, Trouble.breath(ms));
        }
        check("the red light breathes and never goes out: " + lo + " " + hi, Math.abs(lo - 0.62f) < 0.001 && Trouble.breath(0) == 1f && hi == 1f);
    }

    private static void run() {
        TrackRun r = new TrackRun();
        long t = 1000;
        int[] fine = new int[6], red = {0, 2, 0, 0, 0, 0};
        r.heard(new double[]{850, 2, 0, 200, 190, 150}, fine, 0, t);
        check("the first seconds of the engine are no lowest pressure", Double.isNaN(r.most[TrackRun.OIL]));
        for (int i = 0; i < 600; i++) r.heard(new double[]{3000 + i * 5, 60 - i / 30.0, i == 300 ? 2.5 : 0, 230, 200 + i / 25.0, 180}, fine, 60, t += 1000);
        r.heard(new double[]{6420, 20, 0, 262, 224, 201}, red, 60, t += 1000);
        check("while it drives", !r.over());
        for (int i = 0; i < 9; i++) r.heard(new double[]{900, 35, 0, 240, 210, 190}, fine, 0, t += 1000);
        check("not at once", !r.over());
        r.heard(new double[]{900, 35, 0, 240, 210, 190}, fine, 0, t += 2000);
        check("it stands for ten seconds", r.over());
        same("ten minutes", "Your last run, 10 minutes", r.title());
        same("what it was like", "[6420.0, 20.0, 2.5, 262.0, 224.0, 201.0]", Arrays.toString(r.most));
        same("the pressure was in the red", "[false, true, false, false, false, false]", Arrays.toString(r.red));
        r.rpm(6480, 0);
        same("a peak between two looks", 6480.0, r.most[TrackRun.RPM]);
        r.most[TrackRun.RPM] = 6420;
        r.heard(new double[]{2500, 50, 0, 240, 210, 190}, fine, 20, t += 1000);
        check("it goes on, and the run with it", !r.over() && r.most[0] == 6420);
        r.again();
        check("a new run", Double.isNaN(r.most[0]) && !r.red[1]);
        for (int i = 0; i < 60; i++) r.heard(new double[]{850, 40, 0, 200, 190, 150}, fine, 0, t += 1000);
        check("a car that has not moved had no run", !r.over());
        for (int i = 0; i < 60; i++) r.heard(new double[]{850, 40, 0, 200, 190, 150}, fine, NO, t += 1000);
        check("nor one whose speed nobody knows", !r.over());
        // a short stop, and then it creeps, or nobody knows the speed: that is no ten seconds
        for (double mph : new double[]{2, NO}) {
            r = new TrackRun();
            r.heard(new double[]{2000, 40, 0, 200, 190, 150}, fine, 30, t += 1000);
            r.heard(new double[]{900, 40, 0, 200, 190, 150}, fine, 0, t += 1000);
            for (int i = 0; i < 30; i++) r.heard(new double[]{1000, 40, 0, 200, 190, 150}, fine, mph, t += 1000);
            check("a short stop, then " + mph + " mph", !r.over());
            for (int i = 0; i < 9; i++) r.heard(new double[]{900, 40, 0, 200, 190, 150}, fine, 0, t += 1000);
            check("the ten seconds begin when it stands", !r.over());
            for (int i = 0; i < 3; i++) r.heard(new double[]{900, 40, 0, 200, 190, 150}, fine, 0, t += 1000);
            check("and then it is over", r.over());
        }
        // the key goes off right after he has stopped, and the page stands there the next morning: hunt 18
        r = new TrackRun();
        r.started(t, true);
        for (int i = 0; i < 1080; i++) r.heard(new double[]{3000, 40, 0, 200, 190, 150}, fine, 60, t += 1000);
        r.heard(new double[]{900, 40, 0, 200, 190, 150}, fine, 0, t += 1000);
        r.heard(new double[]{NO, NO, NO, NO, NO, NO}, fine, NO, t += 1000);
        t += 46800000L;
        for (int i = 0; i < 15; i++) r.heard(new double[]{0, 0, 0, 70, 70, 70}, fine, 0, t += 1000);
        same("the night does not belong to it", "Your last run, 18 minutes", r.title());
        r.started(t += 1000, true);
        check("and the next drive is another run", !r.over() && Double.isNaN(r.most[0]));
        for (int i = 0; i < 300; i++) r.heard(new double[]{2000, 40, 0, 200, 190, 150}, fine, 40, t += 1000);
        r.started(t += 20000, false);
        for (int i = 0; i < 12; i++) r.heard(new double[]{900, 40, 0, 200, 190, 150}, fine, 0, t += 1000);
        same("a stall in between ends nothing", "2000.0 Your last run, 5 minutes", r.most[0] + " " + r.title());
        // the page was away, and has not seen that the engine stood: the first oil pressure after a start is still none
        for (boolean rested : new boolean[]{true, false}) {
            for (int i = 0; i < 10; i++) r.heard(new double[]{2000, 40, 0, 200, 190, 150}, fine, 40, t += 1000);
            r.started(t += 600000, rested);
            r.heard(new double[]{1100, 3, 0, 200, 190, 150}, fine, 0, t += 1000);
            check("the oil pressure of a start is no lowest one: " + r.most[TrackRun.OIL], !(r.most[TrackRun.OIL] <= 3));
            for (int i = 0; i < 6; i++) r.heard(new double[]{900, 35, 0, 200, 190, 150}, fine, 0, t += 1000);
            same("five seconds later it counts", 35.0, r.most[TrackRun.OIL]);
        }
    }

    // ---------- his own limits ----------

    private static void limits() {
        GaugeValues v = of(2006);
        FakePrefs sp = new FakePrefs();
        Limits.load(sp);
        GaugeValue oil = v.find("oil"), cool = v.find("cool"), temp = v.find(GaugeValue.OIL_TEMP), batt = v.find("batt"), tire = v.find("86.tire_lf");
        same("GM on oil pressure", "GM: red under its minimum for the RPM, yellow under 20 or over 80 PSI.", OwnLimits.says(oil));
        same("on coolant", "GM: red over 253, yellow over 243 °F.", OwnLimits.says(cool));
        same("on the battery", "GM: red under 11.0 or over 16.0, yellow under 11.5 V.", OwnLimits.says(batt));
        same("on fuel", "GM: yellow under 14%.", OwnLimits.says(v.find("fuel")));
        same("on a tire", "GM: red under 5, yellow under 25 or over 42 PSI.", OwnLimits.says(tire));
        same("on oil temperature", "GM has no limits for this one. Set your own if you like.", OwnLimits.says(temp));
        OwnLimits o = new OwnLimits(oil);
        check("oil pressure is bad when it is low", o.low && o.choice == OwnLimits.GM && o.range() == null);
        check("coolant when it is high", !new OwnLimits(cool).low);
        o = new OwnLimits(temp);
        check("no numbers of GM's: it comes as off", o.choice == OwnLimits.OFF && !o.low && o.range() == null);
        o.choose(OwnLimits.OWN);
        Limits.own(sp, temp.limits, o.range());
        check("and has something to begin with: " + o.yellow() + " " + o.red(), o.yellow() > 200 && o.red() > o.yellow() && o.red() <= temp.hi);

        // his own oil pressure: what GM has on the other side stays
        o = new OwnLimits(oil);
        o.choose(OwnLimits.OWN);
        for (int i = 0; i < 5; i++) o.step(false, 1);
        for (int i = 0; i < 3; i++) o.step(true, -1);
        Limits.own(sp, oil.limits, o.range());
        same("under 25 yellow, under 15 red, over 80 still yellow", "2 1 0 1", GaugeScale.level(oil, null, 14, 3000) + " " + GaugeScale.level(oil, null, 24, 3000) + " " + GaugeScale.level(oil, null, 26, 3000) + " " + GaugeScale.level(oil, null, 81, 3000));
        Limits.load(new FakePrefs(new HashMap<String, Object>(sp.getAll())));
        OwnLimits again = new OwnLimits(oil);
        same("after the next start", "1 25.0 15.0 true", again.choice + " " + again.yellow() + " " + again.red() + " " + again.low);
        for (int i = 0; i < 30; i++) again.step(true, 1);
        check("red takes yellow along: " + again.red() + " " + again.yellow(), again.red() == 45 && again.yellow() == 45);
        for (int i = 0; i < 300; i++) again.step(true, 1);
        check("not over the end of the scale", again.red() <= oil.hi);
        again.side(false);
        check("the other side: GM has a yellow there and no red", again.yellow() == 80 && Double.isNaN(again.red()));
        // off
        again.choose(OwnLimits.OFF);
        Limits.own(sp, oil.limits, again.range());
        same("off: no color at all", 0, GaugeScale.level(oil, null, 1, 3000));
        same("and it is remembered as off", OwnLimits.OFF, new OwnLimits(oil).choice);
        Limits.own(sp, oil.limits, null);
        same("back to GM's", 2, GaugeScale.level(oil, null, 1, 3000));
        Limits.clear(sp);
        check("all back to normal", Limits.own(temp.limits) == null && new OwnLimits(temp).choice == OwnLimits.OFF);
        Units.metric = true;
        o = new OwnLimits(cool);
        o.choose(OwnLimits.OWN);
        double was = cool.shown(o.red());
        o.step(true, 1);
        check("one tap is one step of what is on the screen: " + was + " " + cool.shown(o.red()), Math.abs(cool.shown(o.red()) - Math.rint(cool.shown(o.red()))) < 1e-6 && cool.shown(o.red()) > was);
        Units.metric = false;
        for (GaugeValue g : v.all()) {
            if (!g.scale()) continue;
            o = new OwnLimits(g);
            o.choose(OwnLimits.OWN);
            o.step(false, 1);
            o.step(true, 1);
            double a = o.yellow(), s = OwnLimits.step(g);
            check("steps that can be seen: " + g.id + " " + s, s > 0 && g.step(g.kept(g.shown(g.lo) + 10 * s)) != g.step(g.lo));
            o.step(false, 1);
            o.step(false, -1);
            check("both numbers are there and on the scale: " + g.id, a >= g.lo && a <= g.hi && !Double.isNaN(o.red()));
        }
        Limits.load(new FakePrefs());
    }

    // ---------- the wideband ----------

    private static void wideband() {
        same("none, all makers of the book, his own", Wideband.ALL.length + 2, WidebandSet.ID.length);
        check("in this order", WidebandSet.ID[0].isEmpty() && WidebandSet.ID[1].equals("aem") && WidebandSet.ID[WidebandSet.ID.length - 1].equals(Wideband.OWN) && WidebandSet.NAME[0].equals("None"));
        for (String n : WidebandSet.NAME) check("a name for each", !n.isEmpty());
        FakePrefs sp = new FakePrefs();
        same("it comes switched off", null, WidebandSet.gauge(sp)[0]);
        JSONObject o = WidebandSet.read(sp);
        Lines.put(o, "gauge", "aem");
        Lines.put(o, "later", "what a newer version has written");
        WidebandSet.write(sp, o);
        Wideband.Gauge aem = (Wideband.Gauge) WidebandSet.gauge(sp)[0];
        same("AEM, on the fuel tank pressure", "aem false", aem.id + " " + WidebandSet.gauge(sp)[1]);
        same("its scale in the maker's words", "0.50 V is 8.5, 4.50 V is 18.0", WidebandSet.scale(aem));
        same("Innovate's", "0.00 V is 7.35, 5.00 V is 22.39", WidebandSet.scale(Wideband.find("innovate")));
        same("AutoMeter's", "0.00 V is 10.0, 4.00 V is 17.0", WidebandSet.scale(Wideband.find("autometer_street")));
        check("AFR = 2.375 x V + 7.3125", Math.abs(WidebandSet.afr(aem, 3.11) - (2.375 * 3.11 + 7.3125)) < 1e-9);
        check("the last step of the input over the top is still the top", Math.abs(WidebandSet.afr(aem, 4.51) - 18.0) < 1e-9 && Double.isNaN(WidebandSet.afr(aem, 4.6)) && Double.isNaN(WidebandSet.afr(aem, 0.3)));
        check("but what the maker calls an error is no reading", Double.isNaN(WidebandSet.afr(aem, 4.53)));
        for (Wideband.Gauge g : Wideband.ALL) check("a dead wire is no reading: " + g.id, Double.isNaN(WidebandSet.afr(g, 0)) && Double.isNaN(WidebandSet.afr(g, 0.019)));
        Lines.put(o, "input", "ac");
        Lines.put(o, "gauge", Wideband.OWN);
        Lines.put(o, "p1", 0.5);
        Lines.put(o, "p2", 9.0);
        Lines.put(o, "p3", 4.5);
        Lines.put(o, "p4", 19.0);
        WidebandSet.write(sp, o);
        Object[] own = WidebandSet.gauge(new FakePrefs(new HashMap<String, Object>(sp.getAll())));
        check("his own two points, on the A/C pressure", Math.abs(((Wideband.Gauge) own[0]).afr(2.5) - 14.0) < 1e-9 && (Boolean) own[1]);
        check("what a newer version wrote is still there", sp.getString("wideband", "").contains("newer version"));
        Lines.put(o, "p3", 0.6);
        same("two points on one spot are no scale", null, WidebandSet.gauge(o));
        for (String junk : new String[]{"", "x", "[]", "{\"gauge\":5}", "{\"gauge\":\"nobody\"}"}) {
            sp.edit().putString("wideband", junk).apply();
            same("junk is none: " + junk, null, WidebandSet.gauge(sp)[0]);
        }

        // what the voltage means
        WidebandSet.State s = new WidebandSet.State();
        long t = 1000;
        same("no gauge", WidebandSet.NONE, s.look(null, 3, true, t));
        same("the car has not said it yet", WidebandSet.WAITING, s.look(aem, NO, false, t));
        same("it reads", WidebandSet.READING, s.look(aem, 3.1, true, t));
        // 15 seconds after the start of a real one
        same("0.22 volts: it heats", WidebandSet.WARMING, s.look(aem, 0.22, true, t));
        same("nothing on the wire: not at once", WidebandSet.WARMING, s.look(aem, 0.0, true, t += 1000));
        same("but after three seconds", WidebandSet.SILENT, s.look(aem, 0.0, true, t += 3000));
        same("it is back", WidebandSet.READING, s.look(aem, 2, true, t += 100));
        same("over the scale for a moment", WidebandSet.READING, s.look(aem, 4.9, true, t += 100));
        same("and for longer", WidebandSet.SILENT, s.look(aem, 4.9, true, t += 3100));
        // plain air with the engine off, as the real one said it
        same("4.49 volts is a reading", WidebandSet.READING, s.look(aem, 4.49, true, t += 100));
        Wideband.Gauge inno = Wideband.find("innovate");
        s = new WidebandSet.State();
        s.look(inno, 0, true, t);
        same("this one gives nothing while it heats", WidebandSet.WARMING, s.look(inno, 0, true, t += 30000));
        same("but not for ever", WidebandSet.SILENT, s.look(inno, 0, true, t += 40000));
        for (Wideband.Gauge g : Wideband.ALL) {
            s = new WidebandSet.State();
            same("in the middle of its scale it reads: " + g.id, WidebandSet.READING, s.look(g, (g.lo + g.hi) / 2, true, 0));
            check("and gives a number that can be", WidebandSet.afr(g, (g.lo + g.hi) / 2) > 9 && WidebandSet.afr(g, (g.lo + g.hi) / 2) < 17);
        }
        // as a value like all others
        Book b = Book.of(2006);
        b.wideband(aem, false);
        GaugeValue v = new GaugeValues(b).find(Book.WIDEBAND);
        same("on a page", "14.7 graph 10 220032", v.text(14.7) + " " + GaugeStyle.byItself(v).key + " " + v.ask);
        same("no color of GM's", 0, GaugeScale.level(v, null, 10.5, 5000));
        b.wideband(null, false);
    }

    // ---------- every setting ----------

    /** Every setting of these pages is still there after an update, on the way back, and in the copy. */
    private static void settings() {
        HashMap<String, Object> mine = new HashMap<String, Object>();
        mine.put("shiftRpm", 6400);
        mine.put("shiftColor", 3);
        mine.put("shiftStyle", 2);
        mine.put("shiftWarm", false);
        mine.put("troubleLook", 1);
        mine.put("warmOil", 175);
        mine.put("warmCoolant", 165);
        mine.put("warmTrans", 120);
        mine.put("wideband", "{\"gauge\":\"aem\",\"input\":\"ac\"}");
        mine.put("limits", "{\"v\":\"oil\",\"own\":true,\"yl\":25,\"rl\":12}");
        GaugePages g = new GaugePages("");
        g.readyMade(GaugeFace.ready(2006));
        g.find("daily").places.get(1).style("rev");
        g.find("daily").look("sport");
        g.find("daily").touch();
        g.fresh().places.get(2).value("10.knock");
        g.move(g.find("track"), 0);
        g.remove(g.find("warm"));
        FakePrefs sp = new FakePrefs(new HashMap<String, Object>(mine));
        AllSettings.into(sp.edit(), g.changes(sp.getAll())).commit();
        mine.put(GaugePages.KEY, sp.getString(GaugePages.KEY, ""));
        for (String k : mine.keySet()) check("on the list, and it belongs into the copy: " + k, AllSettings.find(k) != null && AllSettings.find(k).copy && AllSettings.kind(mine.get(k)) == AllSettings.find(k).kind);
        // the next version starts
        AllSettings.into(sp.edit(), AllSettings.steps(sp.getAll())).commit();
        for (Map.Entry<String, Object> e : mine.entrySet()) same("after an update: " + e.getKey(), e.getValue(), sp.getAll().get(e.getKey()));
        // into a file, and back on a radio that has nothing
        try {
            String file = AllSettings.copy(sp.getAll(), "3.0.0", false);
            FakePrefs other = new FakePrefs();
            AllSettings.into(other.edit(), AllSettings.back(file, other.getAll(), false)).commit();
            for (Map.Entry<String, Object> e : mine.entrySet()) same("from the copy: " + e.getKey(), e.getValue(), other.getAll().get(e.getKey()));
            TrackSet.load(other);
            WarmUp.load(other);
            Limits.load(other);
            same("and that is what counts", "6400 3 2 false 1 175 165 120 12.0 aem true", ShiftLight.at + " " + ShiftLight.col + " " + ShiftLight.style + " " + ShiftLight.warm + " " + TrackSet.look + " " + WarmUp.mark(0) + " "
                    + WarmUp.mark(1) + " " + WarmUp.mark(2) + " " + Limits.own("oil").redLow + " " + ((Wideband.Gauge) WidebandSet.gauge(other)[0]).id + " " + WidebandSet.gauge(other)[1]);
            GaugePages back = new GaugePages(other.getString(GaugePages.KEY, ""));
            back.readyMade(GaugeFace.ready(2006));
            same("the pages in his order", "Track, Main, Daily, Sport, Tuning, Page 7", said(back));
            same("with his looks", "rev sport 10.knock", back.find("daily").places.get(1).style() + " " + back.find("daily").look() + " " + back.pages().get(5).places.get(2).value());
        } catch (org.json.JSONException e) {
            check("the copy: " + e, false);
        }
        TrackSet.load(new FakePrefs());
        WarmUp.load(new FakePrefs());
        Limits.load(new FakePrefs());
    }
}
