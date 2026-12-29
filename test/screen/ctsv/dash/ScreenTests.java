package ctsv.dash;

import android.os.SystemClock;
import android.view.MotionEvent;
import android.view.View;

import java.awt.image.BufferedImage;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/** The gauge pages as somebody uses them: they are opened, touched, swiped and left, and what stands on them is read. */
final class ScreenTests {
    private ScreenTests() {
    }

    private static int good, bad;

    static void check(String what, boolean ok) {
        if (ok) good++;
        else {
            bad++;
            System.out.println("  FAILED: " + what);
        }
    }

    static void same(String what, Object want, Object got) {
        check(what + ": wanted " + want + ", got " + got, want.equals(got));
    }

    private interface Part {
        void go();
    }

    private static void part(String name, Part p) {
        SystemClock.now += 600000;
        GaugePast.forget();
        pictures();
        android.os.Handler.clear();
        demo();
        try {
            p.go();
        } catch (Throwable e) {
            bad++;
            System.out.println("  FAILED: " + name + ": " + e);
            for (int i = 0; i < Math.min(6, e.getStackTrace().length); i++) System.out.println("      " + e.getStackTrace()[i]);
        }
        demo();
    }

    /** The backgrounds are read by a thread of their own: until all of them are there. */
    private static void pictures() {
        try {
            java.lang.reflect.Field f = GaugeGround.class.getDeclaredField("coming");
            f.setAccessible(true);
            for (int i = 0; i < 1000 && !((java.util.Set<?>) f.get(null)).isEmpty(); i++) {
                Thread.sleep(5);
                android.os.Handler.run();
            }
        } catch (ReflectiveOperationException | InterruptedException e) {
            throw new IllegalStateException(e);
        }
    }

    /** A car that is warm and idles. */
    private static void demo() {
        Car.demo = true;
        Units.metric = false;
        Car.oilPsi = 42;
        Car.coolantF = 196;
        Car.transF = 148;
        Car.intakeF = 104;
        Car.lateralG = 0;
        Car.batteryV = 14.1f;
        Car.oilLife = 62;
        Car.rpm = 860;
        Car.speed = 0;
        Car.outsideF = 81;
        Car.fuelPct = 62;
        Car.rangeMi = 212;
        GaugeDemo.VALUE.put("10.oil_temp", 214.0);
        ShiftLight.load(new FakePrefs());
        WarmUp.load(new FakePrefs());
        TrackSet.load(new FakePrefs());
        Limits.load(new FakePrefs());
    }

    private static final float[] EDIT = {926, 44}, DONE = EDIT, PAGES = {798, 44}, BACK = {50, 40}, MORE = {926, 44}, NORMAL = {588, 386};

    private static void tap(Screen s, float[] at) {
        s.tap(at[0], at[1]);
    }

    private static Screen on(String page, FakePrefs p) {
        TrackSet.load(p);
        WarmUp.load(p);
        Screen s = new Screen(p);
        s.open(page);
        return s;
    }

    private static List<String> names(Screen s) {
        List<String> l = new ArrayList<>();
        for (GaugePages.Page p : s.a.mine.pages().pages()) l.add(p.name());
        return l;
    }

    private static GaugePages.Page own(Screen s, String name, String set, String... values) {
        GaugePages.Page p = s.a.mine.pages().add(name, set.isEmpty() ? "main" : set, values);
        p.set(set);
        s.a.mine.save();
        s.a.mine.to(p.id(), false);
        s.run(1500);
        return p;
    }

    /** The field for typing that is on the glass. */
    private static android.widget.EditText field(View v) {
        if (v instanceof android.widget.EditText) return v.isShown() ? (android.widget.EditText) v : null;
        if (v instanceof android.view.ViewGroup) for (int i = ((android.view.ViewGroup) v).getChildCount() - 1; i >= 0; i--) {
            android.widget.EditText e = field(((android.view.ViewGroup) v).getChildAt(i));
            if (e != null) return e;
        }
        return null;
    }

    public static void main(String[] words) {
        Screen.begin();
        part("the pages", ScreenTests::pages);
        part("a new page", ScreenTests::fresh);
        part("the summary", ScreenTests::summary);
        part("names", ScreenTests::long_);
        part("wideband", ScreenTests::wideband);
        part("the list of the widebands", ScreenTests::widebandList);
        part("the numbers in Edit", ScreenTests::editNumbers);
        part("what is on a page", ScreenTests::onPage);
        part("lowest and highest of the demo", ScreenTests::demoMost);
        part("the copy", ScreenTests::copy);
        part("back to normal", ScreenTests::back);
        part("how often it is drawn", ScreenTests::drawn);
        part("hands that glide", ScreenTests::glides);
        part("trying the light", ScreenTests::tries);
        part("swiping", ScreenTests::swipes);
        part("a name", ScreenTests::name);
        part("no page left", ScreenTests::none);
        part("words", ScreenTests::says);
        part("left", ScreenTests::left);
        part("the whole drive", ScreenTests::drive);
        part("the light is on time", ScreenTests::ahead);
        part("Track once more", ScreenTests::again);
        part("the light and what holds it back", ScreenTests::holds);
        part("Track comes up", ScreenTests::entrance);
        part("too hot", ScreenTests::hot);
        part("what the car has not said", ScreenTests::unsaid);
        part("wide screens", ScreenTests::wide);
        part("the light on wide screens", ScreenTests::lightWide);
        part("another year, another wideband", ScreenTests::books);
        part("a slow radio reads the Book", ScreenTests::slowBook);
        part("Track is only looked at", ScreenTests::peek);
        part("limits of one gauge", ScreenTests::ownLimits);
        part("limits with long numbers", ScreenTests::longLimits);
        part("the big gauge", ScreenTests::big);
        part("a deleted page", ScreenTests::deleted);
        part("the traction tag", ScreenTests::tag);
        part("a radio with 1 GB", ScreenTests::little);
        part("lists of the gauges fade", ScreenTests::fade);
        Tech2ScreenTests.all();
        CodeScreenTests.all();
        SettingsScreenTests.all();
        ButtonTests.all();
        part("the radar", RadarScreenTests::all);
        same("nothing was drawn at a place that is not a number", "[]", android.graphics.Canvas.odd.toString());
        System.out.println(bad == 0 ? "ALL " + good + " CHECKS PASSED" : bad + " OF " + (good + bad) + " CHECKS FAILED");
        System.exit(bad == 0 ? 0 : 1);
    }

    /** Each of them opens, shows its numbers, and nothing stands outside of the glass. */
    private static void pages() {
        String[] want = {"42", "196", "850", "850", "214", "+3.1"};
        for (int size = 0; size < 2; size++) {
            Screen.size(size == 0 ? 1024 : 1280, size == 0 ? 600 : 720);
            Screen s = on(null, new FakePrefs());
            List<GaugePages.Page> l = s.a.mine.pages().pages();
            for (int i = 0; i < l.size(); i++) {
                s.a.mine.to(l.get(i).id(), true);
                s.run(1500);
                check(l.get(i).name() + " shows " + want[i] + ": " + s.says(), s.says().contains(want[i]));
                for (Object[] t : s.texts()) {
                    float x = ((Number) t[1]).floatValue(), w = ((Number) t[3]).floatValue();
                    check(l.get(i).name() + ", on the glass: " + t[0], x >= Ui.ox - 1 && x + w <= Ui.W - Ui.ox + 1);
                }
            }
        }
        Screen.size(1024, 600);
        // without a car: one line says why
        Car.demo = false;
        Screen s = on(null, new FakePrefs());
        Sender.disconnected();
        s.run(2000);
        for (String id : new String[]{"main", "daily", "sport", "track", "warm", "tuning"}) {
            s.a.mine.to(id, true);
            s.run(1600);
            check(id + " says why there is nothing: " + s.says(), s.says().contains("The car isn't connected. Check the cable and turn the key on."));
        }
    }

    /** "New page" is followed by Edit of that page, and an empty place says what to do. */
    private static void fresh() {
        Screen s = on("main", new FakePrefs());
        tap(s, EDIT);
        tap(s, PAGES);
        s.tap(906, 44);
        s.tap(588, 190);
        String says = s.says();
        check("a new page opens in Edit: " + says, says.contains("Edit Page 7") && says.contains("Tap to add a gauge"));
        tap(s, DONE);
        same("and it is the one he is at then", "Page 7", s.a.mine.here().name());
        check("an empty page says so: " + s.says(), s.says().contains("Nothing here yet. Tap Edit to add a gauge."));
        // the second tap of a double tap
        s.wait = 60;
        tap(s, EDIT);
        tap(s, EDIT);
        s.run(1000);
        check("a double tap opens Edit and does not close it: " + s.says(), s.says().contains("Edit Page 7"));
    }

    /** A run ends while something is in the red, and the oil gets warm while its summary shows. */
    private static void summary() {
        Screen s = new Screen(new FakePrefs());
        Car.speed = 60;
        Car.rpm = 3000;
        s.open("track");
        s.run(6000);
        Car.coolantF = 256;
        s.run(1000);
        check("too hot: " + s.says(), s.says().contains("COOLANT TOO HOT"));
        check("no phone message may cover it", s.a.mine.trouble());
        Car.speed = 0;
        Car.rpm = 850;
        s.run(20000);
        check("the car stands, and it still says so: " + s.says(), s.says().contains("COOLANT TOO HOT") && !s.says().contains("Your last run"));
        Car.coolantF = 200;
        s.run(4000);
        check("all is well again, now comes the run: " + s.says(), s.says().contains("Your last run") && !s.a.mine.trouble());
        demo();
        GaugeDemo.VALUE.put("10.oil_temp", 150.0);
        for (int style = 0; style < 2; style++) {
            FakePrefs p = new FakePrefs();
            p.edit().putInt("shiftStyle", style).apply();
            s = new Screen(p);
            TrackSet.load(p);
            Car.speed = 40;
            Car.rpm = 2000;
            GaugeDemo.VALUE.put("10.oil_temp", 150.0);
            s.open("track");
            s.run(6000);
            Car.speed = 0;
            s.run(13000);
            check("the summary: " + s.says(), s.says().contains("Your last run"));
            GaugeDemo.VALUE.put("10.oil_temp", 165.0);
            View.count.clear();
            s.run(1000);
            Car.rpm = 2600;
            s.run(500);
            same("no light bar over it", 0, View.drawn("TrackPage$Bar"));
        }
    }

    /** A name of the Book in every kind of place: it stays in its place, and the number has room. */
    private static void long_() {
        Screen s = on("main", new FakePrefs());
        String[] v = {"28.wheel_lf", "28.wheel_rf", "10.coolant_start", "10.cruise_why_1", "10.crank_resync", "10.brake_pedal_far", "10.idle_want", "10.baro"};
        for (int year : new int[]{2004, 2006}) for (int m = 0; m < 2; m++) {
            Units.metric = m == 1;
            GaugeValues all = new GaugeValues(Book.of(year));
            Object[][] sets = {{"", 1}, {"", 2}, {"", 4}, {"", 6}, {"", 8}, {"equal", 6}, {"daily", 5}, {"sport", 4}, {"tuning", 6}};
            java.awt.image.BufferedImage im = new java.awt.image.BufferedImage(8, 8, 1);
            int out = 0, over = 0, small = 0, n = 0;
            String first = "";
            for (Object[] set : sets) for (GaugeSpot at : GaugeFace.spots((String) set[0], (Integer) set[1])) for (GaugeValue g : all.all()) for (GaugeStyle st : GaugeStyle.values()) {
                if (!GaugeStyle.fits(st, g) || !at.takes(st)) continue;
                n++;
                Gauge q = new Gauge(g, st, at, null, null);
                q.feed(g.switched() ? 1 : g.kind == Book.Kind.WORD ? 0 : g.hi, 2000);
                android.graphics.Canvas.texts = new ArrayList<>();
                android.graphics.Paint.sizeWrong = 0;
                android.graphics.Canvas c = new android.graphics.Canvas(im.createGraphics());
                q.still(c);
                int still = android.graphics.Canvas.texts.size();
                q.move(c, 1f);
                List<Object[]> t = android.graphics.Canvas.texts;
                android.graphics.Canvas.texts = null;
                for (int i = 0; i < t.size(); i++) {
                    float x = ((Number) t.get(i)[1]).floatValue(), w = ((Number) t.get(i)[3]).floatValue(), size = (Float) t.get(i)[4];
                    // the numbers around a large dial may stand a little beside its place: there is nothing
                    float rim = i > 0 && i < still && at.r >= 128f ? 26f : 12f;
                    boolean o = x < at.x0 - rim || x + w > at.x1 + rim, k = i >= still && size < 14f || android.graphics.Paint.sizeWrong > 0;
                    if (o) out++;
                    if (k) small++;
                    boolean ov = false;
                    for (int j = 0; j < i; j++) {
                        float ox = ((Number) t.get(j)[1]).floatValue(), ow = ((Number) t.get(j)[3]).floatValue(), y = ((Number) t.get(i)[2]).floatValue(), oy = ((Number) t.get(j)[2]).floatValue(), h = 0.7f * size, oh = 0.7f * (Float) t.get(j)[4];
                        ov |= x + 2 < ox + ow && ox + 2 < x + w && y - h + 2 < oy && oy - oh + 2 < y;
                    }
                    if (ov) over++;
                    if ((o || k || ov) && first.isEmpty()) first = g.id + " as " + st.name + " on " + set[0] + "/" + set[1] + ": \"" + t.get(i)[0] + "\"" + (o ? " out of its place" : k ? " too small" : " over another text");
                }
            }
            check(year + (m == 1 ? " metric" : "") + ", " + n + " gauges: " + out + " texts out of their place, " + over + " over each other, " + small + " too small, " + first, out + over + small == 0);
        }
        Units.metric = false;
        own(s, "Long", "", v);
        check("a name that is cut says so: " + s.says(), s.says().contains("…"));
    }

    /** The large place of the Tuning page without a wideband, and one that is set up from a place. */
    private static void wideband() {
        FakePrefs p = new FakePrefs();
        Screen s = on("tuning", p);
        check("the oxygen sensors: " + s.says(), s.says().contains("OXYGEN SENSORS"));
        tap(s, EDIT);
        s.tap(200, 220);
        check("there is no style to pick yet: " + s.says(), s.says().contains("No wideband gauge is set up yet.") && !s.says().contains("Number"));
        s.tap(150, 160);
        s.tap(926, 44);
        s.tap(884, 362);
        tap(s, DONE);
        tap(s, DONE);
        s.run(800);
        check("whatever he taps, the sensors are still there: " + s.says(), s.says().contains("OXYGEN SENSORS"));
        // set up from there: the styles come as soon as the Book has it
        tap(s, EDIT);
        s.tap(200, 220);
        s.tap(130, 245);
        check("its setup: " + s.says(), s.says().contains("Tell the launcher which wideband gauge you have."));
        s.tap(200, 188);
        tap(s, DONE);
        s.settle();
        s.run(1500);
        check("now it can be a graph: " + s.says(), s.says().contains("Graph") && s.says().contains("Number"));
        s.a.mine.closeAll();
        s.run(1000);
        // two points that say nothing
        p.edit().putString("wideband", "{\"gauge\":\"own\",\"p1\":0.5,\"p2\":8.5,\"p3\":0.6,\"p4\":18}").apply();
        s.a.mine.read();
        s.settle();
        s.a.mine.openSheet(new WidebandSheet(s.a.mine));
        s.run(1500);
        check("two points too close: " + s.says(), s.says().contains("The two points are too close together.") && !s.says().contains("No signal"));
        s.a.mine.closeAll();
        s.run(1000);
        // more volts than the scale has
        p.edit().putString("wideband", "{\"gauge\":\"aem\"}").apply();
        double was = GaugeDemo.volts;
        for (double[] x : new double[][]{{5.0, 1}, {0.0, 0}}) {
            GaugeDemo.volts = x[0];
            s.a.mine.read();
            s.settle();
            s.run(6000);
            check(x[0] + " volts: " + s.says(), s.says().contains(x[1] == 1 ? "Sensor error" : "No signal"));
            for (Object[] t : s.texts()) if (t[0].equals("Sensor error") || t[0].equals("No signal")) check("beside the numbers of the graph: " + t[0], ((Number) t[1]).floatValue() + ((Number) t[3]).floatValue() < 312);
        }
        GaugeDemo.volts = was;
    }

    /** The page of 2.2.0 and its copy look the same. */
    /** There are more widebands than fit: the last row is cut, a bar says where one is, and "My own" is not one of the list. */
    private static void widebandList() {
        Screen s = on("tuning", new FakePrefs());
        tap(s, EDIT);
        s.tap(200, 220);
        s.tap(130, 245);
        Object list = get(get(s.a.mine, "open", ((List<?>) get(s.a.mine, "open")).size() - 1), "list");
        android.widget.ListView l = (android.widget.ListView) get(list, "makers");
        View own = (View) get(list, "own");
        View last = l.getChildAt(l.getChildCount() - 1);
        float seen = (l.getHeight() - last.topAt()) / (float) last.getHeight();
        check("there are more than are seen: " + l.getChildCount() + " of " + l.getCount(), l.getChildCount() < l.getCount());
        check("the last one is cut in half: " + seen, seen > 0.35f && seen < 0.7f);
        // what is drawn of it: the 20 px above take the finger too
        int apart = own.topAt() + 20 - l.topAt() - l.getHeight();
        check("My own stands apart: " + apart, apart >= 30 && own.topAt() + own.getHeight() <= 408);
        check("and it says what for: " + s.says(), s.says().contains("NOT IN THE LIST?") && s.says().contains("My own"));
        // the bar: at the top, and further down when the list has been moved
        java.awt.image.BufferedImage i = s.picture();
        int x = 40 + 336 - 6;
        check("a bar at the upper end: " + light(i, x, 114) + " " + light(i, x, 400), light(i, x, 114) > 150 && light(i, x, 400) < 60);
        l.setSelection(l.getCount() - 5);
        i = s.picture();
        check("and at the lower one: " + light(i, x, 114) + " " + light(i, x, 380), light(i, x, 114) < 60 && light(i, x, 380) > 150);
        // the last maker can be picked, and so can his own
        // what was measured with the scale of the other one is gone with it, hunt 53
        GaugePast past = GaugePast.of(Book.WIDEBAND);
        past.lowest = 14.7f;
        past.highest = 15.2f;
        s.tap(130, 392);
        check("no lowest and no highest of another scale: " + GaugePast.of(Book.WIDEBAND).lowest, GaugePast.of(Book.WIDEBAND) != past && GaugePast.of(Book.WIDEBAND).lowest != 14.7f);
        same("the last of the makers", WidebandSet.ID[WidebandSet.ID.length - 2], WidebandSet.id(WidebandSet.read(Prefs.now)));
        s.tap(130, 486);
        same("his own", Wideband.OWN, WidebandSet.id(WidebandSet.read(Prefs.now)));
    }

    /** Over every place stands its number, and never over a letter of the gauge. */
    private static void editNumbers() {
        int n = 0;
        for (int way = 0; way < 13; way++) {
            FakePrefs p = new FakePrefs();
            if (way == 1) p.edit().putString("wideband", "{\"gauge\":\"aem\"}").apply();
            Screen s = on(way < 2 ? "tuning" : way == 2 ? "main" : way == 3 ? "daily" : "sport", p);
            // the wide place with something else in it, in every style
            GaugePages.Page of = s.a.mine.here();
            if (way >= 4) {
                String[] v = {"10.o2_1f", "10.trim_long_1", "rpm", "cool", "10.knock", "10.loop", "batt", "oil", "10.map"};
                of = own(s, "Wide", "tuning", v[way - 4], "cool", "oil", "batt", "fuel", "rpm");
            }
            for (GaugeStyle st : way < 4 ? new GaugeStyle[]{null} : GaugeStyle.values()) {
                if (st != null) {
                    GaugeValue g = s.a.mine.values().find(of.places.get(0).value());
                    if (g == null || !GaugeStyle.fits(st, g)) continue;
                    of.places.get(0).style(st.key);
                    s.a.mine.save();
                }
                tap(s, EDIT);
                s.run(400);
                List<Object[]> t = s.texts();
                int places = GaugeFace.spots(GaugeFace.set(of), of.places.size()).length, seen = 0;
                for (int k = 1; k <= places; k++) {
                    // the numbers of the places are drawn after everything of the gauges
                    Object[] num = null;
                    for (Object[] o : t) if (o[0].equals(String.valueOf(k)) && ((Float) o[4] == 22f || (Float) o[4] == 18f)) num = o;
                    if (num == null) continue;
                    seen++;
                    for (Object[] o : t) {
                        if (o == num || (Float) o[7] < 0.02f || !over(num, o)) continue;
                        check(of.name() + (st == null ? "" : " " + of.places.get(0).value() + " as " + st.name) + ": the " + k + " stands on \"" + o[0] + "\"", false);
                    }
                    n++;
                }
                same(of.name() + ": every place has its number", places, seen);
                tap(s, DONE);
                s.run(400);
            }
        }
        check(n + " numbers", n > 60);
    }

    /** Two texts, as high as their capitals, with a hair of room between them. */
    private static boolean over(Object[] a, Object[] b) {
        float ax = ((Number) a[1]).floatValue(), aw = ((Number) a[3]).floatValue(), ay = ((Number) a[2]).floatValue(), ah = 0.72f * (Float) a[4];
        float bx = ((Number) b[1]).floatValue(), bw = ((Number) b[3]).floatValue(), by = ((Number) b[2]).floatValue(), bh = 0.72f * (Float) b[4];
        return ax < bx + bw + 1f && bx < ax + aw + 1f && ay - ah < by + 1f && by - bh < ay + 1f;
    }

    /** The line under the name of a page: short names, and it ends with a whole one. */
    private static void onPage() {
        Screen s = on("tuning", new FakePrefs());
        tap(s, EDIT);
        tap(s, PAGES);
        PagesSheet l = (PagesSheet) get(s.a.mine, "open", ((List<?>) get(s.a.mine, "open")).size() - 1);
        android.widget.TextView what = (android.widget.TextView) get(l, "what");
        check("Tuning: " + what.getText(), what.getText().toString().startsWith("Air / fuel · Long trim 1 · Long trim 2 · Knock · Timing"));
        for (int year = 2004; year <= 2007; year += 2) {
            List<GaugeValue> all = new GaugeValues(Book.of(year)).all();
            FakePrefs f = new FakePrefs();
            ThisCar.load(f);
            ThisCar.choose(year);
            s = on("main", f);
            s.settle();
            for (int from = 0; from < all.size(); from += 5) {
                List<String> v = new ArrayList<>(), names = new ArrayList<>();
                for (int k = 0; k < 8; k++) {
                    GaugeValue g = all.get((from + 7 * k) % all.size());
                    v.add(g.id);
                    names.add(s.a.mine.values().find(g.id).brief());
                }
                GaugePages.Page p = new GaugePages.Page("x", "X", "main");
                for (String x : v) p.places.add(new GaugePages.Place(x));
                String t = line(s, p);
                int cut = t.lastIndexOf(" and "), more = 0;
                if (t.endsWith(" more")) {
                    more = Integer.parseInt(t.substring(cut + 5, t.length() - 5));
                    t = t.substring(0, cut);
                }
                String want = String.join(" · ", names.subList(0, 8 - more));
                // one that is longer than the line by itself is the only one that may be cut
                if (more == 7 && Ink.wide(want + " and 7 more", 20f, 300, 100) > 528f) check("cut and counted: " + t, t.endsWith("…") && want.startsWith(t.substring(0, t.length() - 1)));
                else same("whole names", want, t);
                check("the next one had no room: " + t, more == 0 || Ink.wide(String.join(" · ", names.subList(0, 9 - more)) + (more > 1 ? " and " + (more - 1) + " more" : ""), 20f, 300, 100) > 528f);
                float w = Ink.wide(t + (more > 0 ? " and " + more + " more" : ""), 20f, 300, 100);
                check("it fits: " + w + " " + t, w <= 530f);
            }
        }
        ThisCar.load(new FakePrefs());
        Object[][] short_ = {{"10.trim_long_1", "Long trim 1"}, {"10.o2_1f", "O2 bank 1"}, {"trans", "Trans temp"}, {"rpm", "RPM"}, {"side", "Side g"}, {"10.ac_press", "A/C pressure"}, {"86.tire_lf", "Tire left front"}, {"10.wideband", "Air / fuel"}};
        GaugeValues all = new GaugeValues(Book.of(2006));
        for (Object[] x : short_) same("the short name", x[1], all.find((String) x[0]).brief());
    }

    private static String line(Screen s, GaugePages.Page p) {
        try {
            java.lang.reflect.Method m = PagesSheet.class.getDeclaredMethod("on", GaugePages.Page.class);
            m.setAccessible(true);
            return (String) m.invoke(new PagesSheet(s.a.mine, "main"), p);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
    }

    /** The line of the demo goes up and down, so its lowest and highest are not both the reading of now. */
    private static void demoMost() {
        for (String id : new String[]{"main", "daily"}) {
            Screen s = on(id, new FakePrefs());
            s.tap(id.equals("main") ? 512 : 250, 290);
            s.run(7000);
            BigSheet b = (BigSheet) get(s.a.mine, "open", 0);
            GaugeValue v = ((GaugeValue[]) get(b, "all"))[(Integer) get(b, "at")];
            GaugePast p = GaugePast.of(v.id);
            float[] line = new float[GaugePast.KEPT];
            p.last(line, line.length, SystemClock.now);
            float lo = 9999f, hi = -9999f;
            for (float x : line) if (!Float.isNaN(x)) {
                lo = Math.min(lo, x);
                hi = Math.max(hi, x);
            }
            check(v.id + ": " + p.lowest + " to " + p.highest + ", now " + v.text(GaugeDemo.now(v)), p.lowest < GaugeDemo.now(v) && p.highest > GaugeDemo.now(v));
            same("those of the line", lo + " " + hi, p.lowest + " " + p.highest);
            check("and so it says: " + s.says(), s.says().contains(v.text(p.lowest)) && s.says().contains(v.text(p.highest)));
            s.tap(170, 479);
            same("from now on", p.lowest, p.highest);
        }
    }

    private static void copy() {
        FakePrefs p = new FakePrefs();
        p.edit().putString("myGauges", "rpm,speed,oil,fuel,cool,batt").putInt("myGaugesCount", 6).apply();
        AllSettings.into(p.edit(), AllSettings.steps(p.getAll())).commit();
        Screen s = on(null, p);
        String was = s.says();
        tap(s, EDIT);
        tap(s, PAGES);
        s.tap(856, 242);
        tap(s, BACK);
        tap(s, DONE);
        s.run(1500);
        same("he is at the copy", "My gauges 2", s.a.mine.here().name());
        same("and it looks the same", after(was), after(s.says()));
    }

    /** What stands on the page itself, without the row of names. */
    private static String after(String says) {
        return says.substring(says.indexOf("| Edit") + 6);
    }

    /** "Back to normal" for Track and for Warm-up, from the list of pages. */
    private static void back() {
        FakePrefs p = new FakePrefs();
        p.edit().putInt("shiftRpm", 6500).putInt("shiftColor", 6).putInt("shiftStyle", 2).putInt("warmOil", 200).apply();
        Screen s = on("track", p);
        for (String id : new String[]{"track", "warm"}) {
            s.a.mine.to(id, false);
            s.run(600);
            tap(s, EDIT);
            tap(s, PAGES);
            tap(s, NORMAL);
            tap(s, NORMAL);
            s.a.mine.closeAll();
            s.run(1000);
        }
        check("Track the way it came", ShiftLight.normal() && !p.contains("shiftRpm"));
        check("Warm-up the way it came", WarmUp.normal() && !p.contains("warmOil"));
    }

    /** One value that is another one five times a second: a number, a lamp and a graph have nothing to draw in between. */
    private static void drawn() {
        for (GaugeStyle st : new GaugeStyle[]{GaugeStyle.NUMBER, GaugeStyle.LIGHT, GaugeStyle.GRAPH}) {
            Screen s = on("main", new FakePrefs());
            GaugePages.Page p = own(s, st.name, "", "oil");
            p.places.get(0).style(st.key);
            s.a.mine.save();
            s.run(3000);
            final long[] at = {0};
            s.car = () -> {
                if (SystemClock.now - at[0] < 200) return;
                at[0] = SystemClock.now;
                Car.oilPsi = Car.oilPsi == 41 ? 47 : 41;
            };
            View.count.clear();
            s.run(10000);
            int n = View.drawn("GaugeBoard$Hand");
            check(st.name + " is drawn " + n + " times in ten seconds for 50 readings", n > 30 && n <= 70);
            s.car = () -> {
            };
            Car.oilPsi = 42;
        }
        Screen s = on("main", new FakePrefs());
        s.run(4000);
        for (String id : new String[]{"main", "daily", "sport", "track", "warm"}) {
            s.a.mine.to(id, false);
            s.run(4000);
            long was = s.drew;
            s.run(3000);
            same(id + ": nothing changes, nothing is drawn", 0L, s.drew - was);
        }
    }

    /** A hand is drawn when it has gone a pixel. It is where it belongs as soon as before, and then it stands still. */
    private static void glides() {
        float most = 0f;
        for (float tau : new float[]{0.12f, 0.25f, 0.4f}) for (float left = 1.01f; left < 700f; left *= 1.07f) {
            long ms = Glide.rest(left, tau);
            check("rests " + ms + " ms with " + left + " pixels to go", ms >= 0 && ms <= Glide.MOST_MS);
            if (ms > 0) most = Math.max(most, left * Gauges.ease(ms / 1000f, tau));
        }
        check("while it rests it would have gone " + most + " pixels", most > 0.9f && most <= Glide.STEP + 0.001f);
        for (long now = 1000; now < 1100; now++) for (long ms = 17; ms <= Glide.MOST_MS; ms++) {
            long b = Glide.beat(now, ms);
            check("a beat at " + now + " for " + ms + ": " + b, b >= 17 && b <= ms && (b == ms || (now + b) % 33 == 0));
        }
        same("almost there: no hurry", (long) Glide.MOST_MS, Glide.rest(0.3f, 0.4f));
        same("far to go: the very next picture", 0L, Glide.rest(300f, 0.4f));
        for (GaugeStyle st : new GaugeStyle[]{GaugeStyle.ROUND, GaugeStyle.NEEDLE, GaugeStyle.BAR}) {
            Screen s = on("main", new FakePrefs());
            GaugePages.Page p = own(s, "Hand " + st.name, "", "oil");
            p.places.get(0).style(st.key);
            s.a.mine.save();
            s.run(4000);
            final long[] at = {SystemClock.now};
            s.car = () -> {
                if (SystemClock.now - at[0] < 1000) return;
                at[0] = SystemClock.now;
                Car.oilPsi = Car.oilPsi == 41 ? 42 : 41;
            };
            View.count.clear();
            s.run(10000);
            int n = View.drawn("GaugeBoard$Hand");
            check(st.name + " goes one psi up and down, drawn " + n + " times in ten seconds", n > 40 && n < 260);
            s.car = () -> {
            };
            Car.oilPsi = 70;
            s.run(1300);
            View.count.clear();
            s.run(3500);
            check(st.name + " comes to rest: " + View.drawn("GaugeBoard$Hand"), View.drawn("GaugeBoard$Hand") < 40);
            long was = s.drew;
            s.run(2000);
            same(st.name + " stands: nothing is drawn", 0L, s.drew - was);
            Car.oilPsi = 42;
        }
    }

    /** While the light is tried a finger changes nothing. */
    private static void tries() {
        Screen s = on("track", new FakePrefs());
        tap(s, EDIT);
        s.tap(894, 400);
        s.run(400);
        s.swipe(700, 400, 300);
        s.run(100);
        check("a swipe while it plays: " + s.says(), !s.says().contains("Warming") && !s.says().contains("Transmission |"));
        s.tap(130, 450);
        s.tap(490, 40);
        s.run(3500);
        check("back in its setup: " + s.says(), s.says().contains("Track: the shift light"));
        tap(s, DONE);
        same("and still on Track", "Track", s.a.mine.here().name());
    }

    private static void touch(Screen s, int what, float x, float y) {
        s.a.root.touch(new MotionEvent(what, x, y));
        s.run(16);
    }

    private static void swipes() {
        // Edit is of the page that is coming, not of the one that goes
        Screen s = on("main", new FakePrefs());
        s.run(1000);
        touch(s, 0, 700, 300);
        touch(s, 2, 600, 300);
        touch(s, 2, 500, 300);
        touch(s, 1, 400, 300);
        s.run(60);
        tap(s, EDIT);
        s.run(600);
        check("a swipe to Daily, and Edit while it still moves: " + s.says(), s.says().contains("Edit Daily"));
        s.a.mine.closeAll();
        s.run(1000);
        // a finger holds Track aside, and now the engine is in trouble, or it is time to shift
        for (int k = 0; k < 2; k++) {
            demo();
            s = on("track", new FakePrefs());
            Car.rpm = 3000;
            s.run(6000);
            touch(s, 0, 600, 300);
            touch(s, 2, 570, 300);
            touch(s, 2, 530, 300);
            touch(s, 2, 500, 300);
            check("the page goes along with the finger", find(s.a.root, "TrackPage").getTranslationX() < -20f);
            if (k == 0) Car.oilPsi = 10;
            else Car.rpm = 6300;
            s.run(600);
            check("it comes back by itself: " + s.says(), s.says().contains(k == 0 ? "OIL PRESSURE LOW" : "SHIFT"));
            touch(s, 1, 500, 300);
            s.run(600);
        }
        demo();
        // many quick ones, to both sides
        s = on("main", new FakePrefs());
        s.run(1000);
        String[] n = {"Main", "Daily", "Sport", "Track", "Warm-up", "Tuning"};
        java.util.Random r = new java.util.Random(5);
        int at = 0;
        for (int i = 0; i < 120; i++) {
            int by = r.nextInt(3) == 0 ? -1 : 1;
            at = (at + by + 6) % 6;
            float x = by > 0 ? 700 : 300;
            touch(s, 0, x, 300);
            for (int k = 1; k <= 3; k++) touch(s, 2, x - by * 110 * k, 300);
            touch(s, 1, x - by * 330, 300);
            s.run(r.nextInt(300));
            check("never more than three pages have a picture", pictures(s) <= 3);
        }
        s.run(1500);
        same("120 quick swipes", n[at], s.a.mine.here().name());
    }

    private static View find(View v, String name) {
        if (v.getClass().getSimpleName().equals(name) && v.isShown()) return v;
        if (v instanceof android.view.ViewGroup) for (int i = 0; i < ((android.view.ViewGroup) v).getChildCount(); i++) {
            View f = find(((android.view.ViewGroup) v).getChildAt(i), name);
            if (f != null) return f;
        }
        return null;
    }

    private static int pictures(Screen s) {
        int n = 0;
        for (Object c : ((Map<?, ?>) get(s.a.mine, "made")).values()) if (((GaugeContent) c).still().getLayerType() != View.LAYER_TYPE_NONE) n++;
        return n;
    }

    private static Object get(Object o, String field) {
        try {
            java.lang.reflect.Field f = o.getClass().getDeclaredField(field);
            f.setAccessible(true);
            return f.get(o);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
    }

    /** A name that was typed is kept, whichever way he leaves. */
    private static void name() {
        for (int way = 0; way < 3; way++) {
            Screen s = on("main", new FakePrefs());
            tap(s, EDIT);
            tap(s, PAGES);
            s.tap(588, 242);
            field(s.a.root).setText("Road trip");
            if (way == 0) s.a.go(s.a.home);
            else if (way == 1) s.a.onBack();
            else field(s.a.root).enter();
            s.run(800);
            check("the name typed, way " + way + ": " + names(s), names(s).contains("Road trip"));
        }
    }

    /** A file from somewhere hides every page. */
    private static void none() {
        GaugePages g = new GaugePages("");
        g.readyMade(GaugeFace.ready(2006));
        for (GaugePages.Page p : g.pages()) p.hidden(true);
        FakePrefs p = new FakePrefs();
        p.edit().putString(GaugePages.KEY, g.save()).apply();
        Screen s = on(null, p);
        same("Main is always there", "[Main]", names(s).toString());
        tap(s, EDIT);
        check("and can be changed: " + s.says(), s.says().contains("Edit Main"));
    }

    private static void says() {
        // everything that is written on a dial can be read: nothing is cut off at the rim of its view
        Screen s = new Screen(new FakePrefs());
        Car.rpm = 3000;
        s.open("track");
        s.run(6000);
        Car.coolantF = 256;
        s.run(1500);
        for (Object[] t : s.texts()) if (t[0].equals("180")) check("180 is whole over the red dial: it begins " + t[8] + " under the rim", ((Number) t[8]).floatValue() >= 0f);
        demo();
        // a switch and a word
        s = on("main", new FakePrefs());
        own(s, "Fans", "", "10.fan_1", "10.fuel_kind", "", "");
        s.tap(512, 280);
        s.run(600);
        check("on and off has no lowest: " + s.says(), !s.says().contains("LOWEST") && !s.says().contains("Start over"));
        s.a.mine.closeAll();
        s.run(1000);
        tap(s, EDIT);
        s.tap(512, 280);
        tap(s, MORE);
        check("and no yellow: " + s.says(), !s.says().contains("Yellow over") && s.says().contains("This one has no numbers"));
        s.a.mine.closeAll();
        s.run(1000);
        // sentences and titles that are longer than their place
        String longest = "oil";
        for (GaugeValue v : s.a.mine.values().all()) if (v.label.length() > s.a.mine.values().find(longest).label.length()) longest = v.id;
        for (String id : new String[]{"oil", longest}) {
            GaugePages.Page p = own(s, id, "", id);
            tap(s, EDIT);
            s.tap(512, 280);
            tap(s, MORE);
            if (id.equals("oil")) s.tap(960, 136);
            else check("a title that is cut says so: " + s.says(), s.says().contains("…"));
            for (Object[] t : s.texts()) {
                float x = ((Number) t[1]).floatValue(), w = ((Number) t[3]).floatValue(), l = ((Number) t[5]).floatValue(), r = ((Number) t[6]).floatValue();
                check(id + ", whole: " + t[0] + " from " + x + ", " + w + " wide, seen from " + l + " to " + r, x >= l - 2 && x + w <= r + 2);
            }
            s.a.mine.closeAll();
            s.run(1000);
        }
    }

    /** The engine pulls through the shift point: the light stands on the glass when it is there, and the number is still the reading. */
    private static void ahead() {
        for (int k = 0; k < 2; k++) {
            demo();
            Screen s = on("track", new FakePrefs());
            // the second time the car stands and is only revved up: no gear is in
            Car.speed = k == 0 ? 60 : 0;
            Car.rpm = 3000;
            s.run(6000);
            GaugeValue v = s.a.mine.values().find("rpm");
            Object track = get(s.a.mine, "now");
            double rpm = 3000;
            boolean lit = false;
            while (rpm < 7000 && !lit) {
                rpm += 2.5 * 16;
                Car.rpm = (float) rpm;
                s.a.mine.feed.fast.came(v, rpm, SystemClock.now);
                s.run(16);
                lit = ((ShiftLight) get(track, "light")).now();
            }
            // the picture was begun 16 ms after the reading
            double glass = rpm + 2.5 * (16 + Climb.GLASS_MS);
            if (k == 0) {
                check("the light comes with the engine at " + glass, glass >= 6195 && glass <= 6262);
                check("the reading is not there yet, and the number says so: " + s.says(), rpm < 6200 && s.says().contains("SHIFT") && !s.says().contains("6,250") && (s.says().contains("| 5,9") || s.says().contains("| 6,")));
            } else check("a car that stands: by the reading, " + rpm, rpm >= 6200);
        }
    }

    /** The soft ends of the lists on the glass now: left, top, right, bottom, which end, and whether the rows fade by themselves. */
    static String shades(Screen s) {
        android.graphics.Canvas.shades = new ArrayList<>();
        s.picture();
        StringBuilder b = new StringBuilder();
        for (float[] x : android.graphics.Canvas.shades) b.append(String.format(java.util.Locale.US, "%.0f %.0f %.0f %.0f %s%s, ", x[0], x[1], x[2], x[3], x[4] == 0f ? "up" : "down", x[5] == 0f ? "" : " by itself"));
        android.graphics.Canvas.shades = null;
        return b.toString();
    }

    /** Their lower end is dark while there is more, and never goes through a layer: Android 9 ended the launcher there. */
    private static void fade() {
        Screen s = on("daily", new FakePrefs());
        PickSheet pick = new PickSheet(s.a.mine, "daily", 0);
        s.a.mine.openSheet(pick);
        s.run(1500);
        same("groups and readings go on below, on a picture", "40 484 332 512 down by itself, 356 484 1008 512 down by itself, ", shades(s));
        android.widget.AbsListView cells = (android.widget.AbsListView) get(pick, "cells"), groups = (android.widget.AbsListView) get(pick, "groups");
        cells.setSelection(cells.getCount() - 1);
        same("the end of the readings", "40 484 332 512 down by itself, ", shades(s));
        groups.setSelection(groups.getCount() - 1);
        same("the end of the groups", "", shades(s));
        same("no layer of their own", android.view.View.LAYER_TYPE_NONE + " " + android.view.View.LAYER_TYPE_NONE, cells.getLayerType() + " " + groups.getLayerType());
        s.a.mine.closeAll();
        s.run(1000);
        s.a.mine.openSheet(new PickSheet(s.a.mine, "main", 0));
        s.run(1500);
        same("on black it is a shade", "40 484 332 512 down, 356 484 1008 512 down, ", shades(s));
        s.a.mine.closeAll();
        s.run(1000);
        PagesSheet pages = new PagesSheet(s.a.mine, "daily");
        s.a.mine.openSheet(pages);
        s.run(1500);
        android.widget.AbsListView rows = (android.widget.AbsListView) get(pages, "rows");
        boolean more = rows.getChildAt(rows.getChildCount() - 1).getBottom() > rows.getHeight();
        same("pages, " + rows.getCount(), more ? "40 484 420 512 down, " : "", shades(s));
        s.a.mine.closeAll();
        s.run(1000);
        s.a.mine.openSheet(new WidebandSheet(s.a.mine));
        s.run(1500);
        check("the makers of a wideband go on below: " + shades(s), shades(s).endsWith(" down, "));
        s.a.mine.closeAll();
        s.run(1000);
    }

    /** Track is left with the light on. When it comes back the engine idles, and the light of before is not there, not even for one picture. */
    /** Nothing is prepared there that nobody has asked for, and every page comes all the same. */
    private static void little() {
        for (boolean little : new boolean[]{false, true}) {
            Room.little = little;
            Screen s = on("daily", new FakePrefs());
            pictures();
            s.run(4000);
            pictures();
            check("backgrounds, little memory " + little + ": " + GaugeGround.kept(), little ? GaugeGround.kept() == 1 : GaugeGround.kept() > 1);
            check("pictures of pages, little memory " + little + ": " + pictures(s), little ? pictures(s) <= 1 : pictures(s) > 1);
            if (!little) continue;
            List<String> names = names(s);
            for (int i = names.indexOf("Daily") + 1; i < names.size(); i++) {
                s.swipe(700, 200, 300);
                pictures();
                s.run(2500);
                pictures();
                same("one page on with a finger", names.get(i), s.a.mine.here().name());
                check(names.get(i) + " has its background and not more than that: " + GaugeGround.kept(), GaugeGround.kept() <= 1 && GaugeGround.here(GaugeFace.of(s.a.mine.here().look())));
                check(names.get(i) + " is there: " + s.says(), s.says().length() > 40);
            }
        }
        Room.little = false;
    }

    /** It stands where "My gauges" does, so that goes, and the names of the pages begin to the right of it. */
    private static void tag() {
        Screen s = on("sport", new FakePrefs());
        for (int i = 0; i < 6; i++) own(s, "Page " + i, "", "10.rpm");
        for (String page : new String[]{"main", "track", s.a.mine.pages().pages().get(8).id()}) {
            s.a.mine.to(page, false);
            s.run(1500);
            check(page + " has its title", s.says().contains("My gauges"));
            s.a.mine.tag(true);
            check(page + " makes room for the tag", !s.says().contains("My gauges"));
            BufferedImage p = s.picture();
            int lit = 0;
            for (int x = Math.round(40 * Ui.s); x < Math.round(210 * Ui.s); x++) for (int y = Math.round(21 * Ui.s); y < Math.round(61 * Ui.s); y++) if ((p.getRGB(x, y) & 0xff) > 150) lit++;
            same(page + ": nothing else stands there", 0, lit);
            s.a.mine.tag(false);
            check(page + " has it back", s.says().contains("My gauges"));
        }
        check("nothing is open", !s.a.mine.covered());
        tap(s, EDIT);
        s.run(1500);
        check("Edit is", s.a.mine.covered());
        tap(s, DONE);
        s.run(1500);
        check("and is not any more", !s.a.mine.covered());
    }

    private static void again() {
        for (int style = 0; style < 3; style++) {
            demo();
            FakePrefs p = new FakePrefs();
            p.edit().putInt("shiftStyle", style).apply();
            Screen s = on("track", p);
            Car.speed = 60;
            Car.rpm = 6300;
            s.run(2000);
            Object track = get(s.a.mine, "now");
            check("it is lit", ((ShiftLight) get(track, "light")).now());
            s.a.go(s.a.home);
            s.run(3000);
            Car.rpm = Float.NaN;
            s.a.mine.open("track");
            check("the light of before is gone", ((ShiftLight) get(get(s.a.mine, "now"), "light")).grown() == 0f);
            s.run(48);
            // and it is there at once when the engine turns that fast while the page comes
            s.a.mine.to("main", false);
            Car.rpm = 5600;
            s.run(2000);
            s.a.mine.to("track", true);
            check("it grows from the first picture on, style " + style, ((ShiftLight) get(get(s.a.mine, "now"), "light")).grown() > 0f);
            s.picture();
            same("and is drawn where it belongs, style " + style, "[]", android.graphics.Canvas.odd.toString());
            s.run(2000);
        }
    }

    private static ShiftLight light(Screen s) {
        return (ShiftLight) get(get(s.a.mine, "now"), "light");
    }

    /** The engine speed stays where it is, and something else changes: the engine gets warm, a warning comes and goes. */
    private static void holds() {
        GaugeDemo.VALUE.put("10.oil_temp", 150.0);
        Screen s = on("track", new FakePrefs());
        Car.speed = 60;
        Car.rpm = 6400;
        s.run(7000);
        check("cold: no light", !light(s).now());
        GaugeDemo.VALUE.put("10.oil_temp", 200.0);
        s.run(300);
        check("warm now, at the same engine speed: light", light(s).now());
        Car.coolantF = 256;
        s.run(300);
        check("something is in the red: no light", light(s).grown() == 0f);
        Car.coolantF = 200;
        s.run(3000);
        check("and again", light(s).now());
        // only looked ahead, and it did not come
        Car.rpm = 5000;
        s.run(500);
        GaugeValue v = s.a.mine.values().find("rpm");
        double rpm = 5000;
        while (rpm < 6090) {
            rpm += 40;
            Car.rpm = (float) rpm;
            s.a.mine.feed.fast.came(v, rpm, SystemClock.now);
            s.run(16);
        }
        check("he is close", light(s).now());
        s.run(600);
        check("he has lifted: it is out, and the engine speed is the same", !light(s).now());
    }

    /** Track is opened with the foot down: what comes while the page itself still comes up is not lost. */
    private static void entrance() {
        Screen s = new Screen(new FakePrefs());
        GaugeValue v = s.a.mine.values().find("rpm");
        Car.speed = 60;
        double rpm = 4300, grows = 0;
        Car.rpm = (float) rpm;
        s.a.mine.open("track");
        int ms = 0;
        while (!light(s).now() && ms < 2000) {
            rpm += 4 * 16;
            ms += 16;
            Car.rpm = (float) rpm;
            s.a.mine.feed.fast.came(v, rpm, SystemClock.now);
            s.run(16);
            if (grows == 0 && light(s).grown() > 0f) grows = rpm;
        }
        check("4,000 rpm a second from the first moment on: the light grows from " + grows + ", SHIFT at " + rpm, grows > 0 && grows <= 5000 && rpm <= 6260);
        demo();
        s = new Screen(new FakePrefs());
        Car.rpm = 3000;
        s.a.mine.open("main");
        s.run(7000);
        Car.oilPsi = 5;
        s.a.go(s.a.home);
        s.a.mine.open("track");
        s.run(120);
        check("and a warning does not wait for the page either: " + s.says(), s.says().contains("OIL PRESSURE LOW"));
        // the highest one comes and goes between two looks
        demo();
        s = on("track", new FakePrefs());
        Car.speed = 60;
        s.run(1000);
        s.a.mine.feed.fast.came(v, 5432, SystemClock.now);
        s.a.mine.feed.fast.came(v, 3000, SystemClock.now + 20);
        check("the highest of the run", ((TrackRun) get(get(s.a.mine, "now"), "run")).most[TrackRun.RPM] >= 5432);
    }

    /** The backgrounds on wide screens: no line where the page ends. And every sample of the styles stays on its tile. */
    private static void wide() {
        for (int[] size : new int[][]{{1024, 600}, {1280, 720}, {1920, 720}, {1040, 768}}) {
            Screen.size(size[0], size[1]);
            for (String id : new String[]{"sport", "warm", "tuning"}) {
                Screen s = on(id, new FakePrefs());
                pictures();
                s.run(500);
                java.awt.image.BufferedImage i = s.picture();
                int left = Math.round(Ui.ox), y = size[1] * 2 / 5, top = Math.round(Ui.oy);
                check(id + " at " + size[0] + " x " + size[1] + ", the corner is not black", light(i, 2, size[1] - 4) > 0 && light(i, size[0] - 3, size[1] - 4) > 0);
                if (left > 2) check(id + " at " + size[0] + ", no edge: " + about(i, left - 21, y) + " " + about(i, left + 1, y), Math.abs(about(i, left - 21, y) - about(i, left + 1, y)) < 9);
                if (top > 2) check(id + " at " + size[1] + ", no edge on top: " + about(i, 700, top - 21) + " " + about(i, 700, top + 1), Math.abs(about(i, 700, top - 21) - about(i, 700, top + 1)) < 9);
            }
        }
        Screen.size(1024, 600);
        Screen s = on("main", new FakePrefs());
        tap(s, EDIT);
        s.tap(512, 280);
        GaugeBoard b = (GaugeBoard) get(get(s.a.mine, "open", 1), "board");
        for (int i = 0; i < b.gauges.length; i++) {
            Object ring = get(b.gauges[i], "ring");
            if (ring == null || b.gauges[i].style != GaugeStyle.ROUND) continue;
            float up = (Float) get(b.gauges[i], "cy") - (Float) get(ring, "r") - (Float) get(ring, "major");
            check("the marks of the round one are on its tile: " + up + ", the tile begins at " + b.spots[i].y0, up >= b.spots[i].y0 + 2);
        }
    }

    /** The light of the Track page comes from the edges of the screen, not of the page: no style has a border beside or above the page, and the red light neither. */
    private static void lightWide() {
        int[] bytes = new int[3];
        for (int[] size : new int[][]{{1024, 600}, {1280, 720}, {1920, 720}, {1040, 768}}) {
            Screen.size(size[0], size[1]);
            String at = " at " + size[0] + " x " + size[1];
            for (int style = 0; style < 3; style++) for (int rpm : new int[]{5000, 5900, 6250}) {
                demo();
                java.awt.image.BufferedImage i = track(style, 0, 0);
                Screen s = track;
                Car.rpm = rpm;
                s.run(1000);
                java.awt.image.BufferedImage lit = s.picture();
                String what = ShiftLight.STYLES[style] + at + ", " + rpm;
                check(what + ": it is lit", light(s).grown() > 0.3f && light(s).now() == rpm > 6200);
                smooth(what, lit);
                // at the edge it is at least as light as where the page begins
                int x = Math.round(Ui.ox) + 3, y = Math.round(Ui.oy) + 3, my = style == ShiftLight.BAR ? rpm > 6200 ? 0 : Math.round(Ui.oy + 100f * Ui.s) : size[1] * 45 / 100;
                if (style != ShiftLight.RING) check(what + ": from the left " + about(lit, 0, my) + " " + about(lit, x, my) + ", from the right " + about(lit, size[0] - 20, my), about(lit, 0, my) > about(i, 0, my) + 60 && about(lit, 0, my) > about(lit, x, my) - 9 && Math.abs(about(lit, 0, my) - about(lit, size[0] - 20, my)) < 9);
                if (rpm > 6200 && style != ShiftLight.RING) check(what + ": from the top " + about(lit, size[0] / 2, 0) + " " + about(lit, size[0] / 2, y) + ", from the bottom " + about(lit, size[0] / 2, size[1] - 20), about(lit, size[0] / 2, 0) > 300 && about(lit, size[0] / 2, 0) > about(lit, size[0] / 2, y) - 9 && about(lit, size[0] / 2, size[1] - 20) > 300);
                int n = ((Glow) get(get(s.a.mine, "now"), "glow")).bytes();
                if (size[0] == 1024) bytes[style] = Math.max(bytes[style], n);
                else check(what + ": no larger pictures than on the usual screen, " + n + " and " + bytes[style], n > 0 && n <= bytes[style]);
            }
            for (int look = 0; look < 2; look++) {
                demo();
                track(0, look, 0);
                Car.coolantF = 256;
                track.run(9000);
                check("the red light" + at + ": " + track.says(), track.says().contains("COOLANT TOO HOT"));
                smooth("the red light " + look + at, track.picture());
            }
        }
        Screen.size(1024, 600);
        ShiftLight.load(new FakePrefs());
        TrackSet.load(new FakePrefs());
    }

    private static Screen track;

    /** The Track page of a car that drives slowly along, and its picture. */
    private static java.awt.image.BufferedImage track(int style, int look, float speed) {
        FakePrefs p = new FakePrefs();
        p.edit().putInt("shiftStyle", style).putInt("troubleLook", look).apply();
        ShiftLight.load(p);
        Car.speed = speed;
        Car.rpm = 3000;
        track = on("track", p);
        pictures();
        track.run(300);
        return track.picture();
    }

    /** From the edges of the screen to a little inside the page nothing jumps from one line of points to the next. */
    private static void smooth(String what, java.awt.image.BufferedImage i) {
        int w = i.getWidth(), h = i.getHeight(), left = Math.round(Ui.ox + 14f * Ui.s), top = Math.round(Ui.oy + 8f * Ui.s), most = 0, x = 0, y = 0;
        for (int band : new int[]{0, h * 13 / 100, h * 45 / 100, h * 66 / 100}) for (int k = 0; k < left; k++) for (int side = 0; side < 2; side++) {
            int a = side == 0 ? k : w - 1 - k, b = side == 0 ? k + 1 : w - 2 - k, j = 0;
            for (int n = 0; n < 20; n++) j += light(i, a, band + n) - light(i, b, band + n);
            if (Math.abs(j) / 20 <= most) continue;
            most = Math.abs(j) / 20;
            x = a;
            y = band;
        }
        for (int band : new int[]{w * 30 / 100, w * 52 / 100, w * 60 / 100}) for (int k = 0; k < top; k++) for (int side = 0; side < 2; side++) {
            int a = side == 0 ? k : h - 1 - k, b = side == 0 ? k + 1 : h - 2 - k, j = 0;
            for (int n = 0; n < 20; n++) j += light(i, band + n, a) - light(i, band + n, b);
            if (Math.abs(j) / 20 <= most) continue;
            most = Math.abs(j) / 20;
            x = band;
            y = a;
        }
        check(what + ": no border, the largest jump is " + most + " at " + x + ", " + y, most < 20);
    }

    /** How light it is here, 20 by 20: the fine lines of some backgrounds do not count. */
    private static int about(java.awt.image.BufferedImage i, int x, int y) {
        int all = 0;
        for (int a = 0; a < 20; a++) for (int b = 0; b < 20; b++) all += light(i, x + a, y + b);
        return all / 400;
    }

    private static int light(java.awt.image.BufferedImage i, int x, int y) {
        int c = i.getRGB(x, y);
        return (c >> 16 & 255) + (c >> 8 & 255) + (c & 255);
    }

    /** Track and Warm-up, and the car has not said how warm the transmission is: the page asks, and stops when the car says it. */
    private static void unsaid() {
        for (String id : new String[]{"warm", "track"}) {
            demo();
            Screen s = on(id, new FakePrefs());
            Car.demo = false;
            Car.rpm = 0;
            Car.transF = Float.NaN;
            s.run(2500);
            java.util.Map<?, ?> asks = (java.util.Map<?, ?>) get(s.a.mine.feed, "unsaid");
            check(id + " asks for it, and for nothing the car has said: " + asks.keySet(), asks.keySet().toString().equals("[trans]"));
            check(id + ": nobody knows it: " + s.says(), !s.says().contains("54"));
            ((Asks.Heard) get(s.a.mine.feed, "heard")).answer("10 221940", new int[]{0x34}, SystemClock.now);
            s.run(300);
            check(id + ": 54 degrees, as on the Tech 2 page: " + s.says(), s.says().contains("54"));
            Car.transF = 55;
            s.run(3000);
            check(id + ": the car has said it: " + asks.keySet() + " " + s.says(), asks.isEmpty() && s.says().contains("55"));
            s.a.go(s.a.home);
            s.run(1500);
            check(id + " is left: nothing is asked", !s.a.mine.feed.asking());
            Car.demo = true;
        }
    }

    private static void hot() {
        Screen s = on("warm", new FakePrefs());
        check("ready: " + s.says(), s.says().contains("Ready"));
        Car.coolantF = 256;
        s.run(300);
        check("too hot is not ready: " + s.says(), !s.says().contains("Ready") && s.says().contains("Too hot") && s.says().contains("Coolant is over its limit."));
    }

    /** The year or the wideband is changed while the Book is read, and after it. */
    private static void books() {
        FakePrefs p = new FakePrefs();
        ThisCar.load(p);
        ThisCar.choose(2006);
        Screen s = on("main", p);
        s.settle();
        check("2006 knows its oil temperature", s.a.mine.values().find("10.oil_temp").book != null);
        s.a.go(s.a.home);
        ThisCar.choose(2004);
        s.a.mine.open("main");
        s.settle();
        s.run(1500);
        check("2004 does not, once My gauges has been opened again", s.a.mine.values().find("10.oil_temp") == null);
        ThisCar.choose(2006);
        s.a.mine.read();
        ThisCar.choose(2005);
        for (int i = 0; i < 20; i++) {
            s.settle();
            s.run(100);
        }
        check("changed while it was read: the last one counts", s.a.mine.values().find("10.oil_temp") == null);
        ThisCar.choose(2006);
        s.a.mine.read();
        p.edit().putString("wideband", "{\"gauge\":\"aem\",\"input\":\"ac\"}").apply();
        s.a.mine.read();
        for (int i = 0; i < 20; i++) {
            s.settle();
            s.run(100);
        }
        same("a wideband set up meanwhile", "10 221144", String.valueOf(s.a.mine.values().find(Book.WIDEBAND).ask));
        ThisCar.load(new FakePrefs());
        // demo data and real ones are not mixed
        GaugePast.of("cool").heard(222, SystemClock.now - 4000);
        Car.demo = false;
        s.a.mine.keep();
        float[] line = new float[60];
        GaugePast.of("cool").last(line, 60, SystemClock.now);
        boolean pretended = false;
        for (float x : line) pretended |= x == 222f;
        check("the made-up line is gone with the demo", !pretended);
    }

    /** A slow radio: reading the Book takes seconds. The page looks for it every second, and that is no reason to begin again. */
    private static void slowBook() {
        for (int year = 0; year < 2; year++) {
            FakePrefs p = new FakePrefs();
            ThisCar.load(p);
            ThisCar.choose(2006);
            Screen s = year == 0 ? new Screen(p, false) : on("main", p);
            if (year == 1) {
                s.settle();
                s.a.go(s.a.home);
                ThisCar.choose(2005);
            }
            // what the thread has read is handed over only after three seconds of the radio's time
            android.os.Handler.wait = 3000;
            int was = android.os.Handler.posted;
            s.a.mine.open("main");
            for (int i = 0; i < 100 && android.os.Handler.posted == was; i++) nap();
            for (int i = 0; i < 12; i++) {
                s.run(500);
                nap();
            }
            android.os.Handler.wait = 0;
            same("the Book is read once, " + year, 1, android.os.Handler.posted - was);
            check("and is there", s.a.mine.values().read() && (year == 0) == (s.a.mine.values().find("10.oil_temp") != null));
            ThisCar.load(new FakePrefs());
        }
    }

    private static void nap() {
        try {
            Thread.sleep(20);
        } catch (InterruptedException e) {
            throw new IllegalStateException(e);
        }
    }

    /** A run has just ended, Track is dragged in half and let go: the page he is on keeps its button. */
    private static void peek() {
        Screen s = on("track", new FakePrefs());
        Car.speed = 60;
        s.run(3000);
        s.a.mine.to("sport", false);
        s.run(500);
        Car.speed = 0;
        for (int i = 0; i < 3; i++) {
            touch(s, 0, 600, 300);
            touch(s, 2, 560, 300);
            touch(s, 2, 540, 300);
            touch(s, 1, 580, 300);
            s.run(11000);
        }
        check("still Sport, and still Edit: " + s.says(), s.a.mine.here().name().equals("Sport") && s.says().contains("| Edit") && !s.says().contains("New run"));
    }

    private static void ownLimits() {
        // a gauge that has come with limits of its own: what he changes there is this gauge's, and only its
        Screen s = on("main", new FakePrefs());
        GaugePages.Page p = own(s, "Mine", "", "cool");
        p.places.get(0).limits(new Limits.Range(Double.NaN, Double.NaN, 210, 220, ""));
        s.a.mine.save();
        s.run(300);
        tap(s, EDIT);
        s.tap(512, 280);
        tap(s, MORE);
        check("its own numbers stand there: " + s.says(), s.says().contains("210") && s.says().contains("220"));
        check("and nothing is asked for them", ((GaugeSheet) get(s.a.mine, "open", 2)).values().isEmpty());
        s.tap(951, 254);
        same("one more, only here", "221.0 null", s.a.mine.find(p.id()).places.get(0).limits().redHigh + " " + Limits.own("cool"));
        // GM's numbers for this one gauge, and his own again: the limits of the value, which every other gauge has, are not touched
        Limits.own(Prefs.now, "cool", new Limits.Range(Double.NaN, Double.NaN, 230, 240, ""));
        s.tap(735, 136);
        same("GM's here, 240 everywhere else", "253.0 240.0", GaugeScale.range(s.a.mine.values().find("cool"), s.a.mine.find(p.id()).places.get(0).limits(), 2000).redHigh + " " + Limits.own("cool").redHigh);
        s.tap(860, 136);
        s.tap(951, 254);
        same("his own are still there, and one more", "222.0 240.0", s.a.mine.find(p.id()).places.get(0).limits().redHigh + " " + Limits.own("cool").redHigh);
        s.a.mine.closeAll();
        s.run(1000);
        // a look at the other side
        s = on("main", new FakePrefs());
        own(s, "Two", "", "cool");
        tap(s, EDIT);
        s.tap(512, 280);
        tap(s, MORE);
        s.tap(850, 136);
        s.tap(100, 254);
        check("the other side has no number yet: " + s.says(), s.says().contains("Yellow under") && s.says().contains("--"));
        s.a.go(s.a.home);
        s.run(500);
        same("and leaving there sets none", 0, Limits.level("cool", 70, 900));
        // the wideband on Tuning has his limits as well
        FakePrefs w = new FakePrefs();
        w.edit().putString("wideband", "{\"gauge\":\"aem\"}").apply();
        Limits.load(w);
        s = on("tuning", w);
        s.settle();
        Limits.own(w, Book.WIDEBAND, new Limits.Range(Double.NaN, Double.NaN, 13, 14, ""));
        s.run(1500);
        same("14.7 over his 14: red", 2, ((GaugeContent) get(s.a.mine, "now")).level());
        Limits.load(new FakePrefs());
    }

    /** Every value of the book, its longest number on both sides, US and metric: the number and its unit stand between the minus and the plus. */
    private static void longLimits() {
        java.awt.image.BufferedImage im = new java.awt.image.BufferedImage(8, 8, 1);
        for (int year = 2004; year <= 2007; year++) {
            ThisCar.choose(year);
            Screen s = on("main", new FakePrefs());
            s.settle();
            GaugePages.Page p = own(s, "Long", "", "cool");
            for (int m = 0; m < 2; m++) {
                Units.metric = m == 1;
                int n = 0, bad = 0;
                float least = 99f;
                String first = "";
                for (GaugeValue v : s.a.mine.values().all()) {
                    if (!v.scale()) continue;
                    double x = longest(v);
                    for (int low = 0; low < 2; low++) {
                        n++;
                        GaugePages.Place at = p.places.get(0);
                        at.value(v.id);
                        at.limits(low == 1 ? new Limits.Range(x, x, Double.NaN, Double.NaN, "") : new Limits.Range(Double.NaN, Double.NaN, x, x, ""));
                        LimitSheet l = new LimitSheet(s.a.mine, p.id(), 0);
                        l.place(0, 0, 1024, 600);
                        android.graphics.Canvas.texts = new ArrayList<>();
                        l.drawNow(new android.graphics.Canvas(im.createGraphics()), true);
                        List<Object[]> t = new ArrayList<>();
                        for (Object[] o : android.graphics.Canvas.texts) if (Math.abs(((Number) o[2]).floatValue() - 262f) < 14f) t.add(o);
                        android.graphics.Canvas.texts = null;
                        t.sort((c, d) -> Float.compare(((Number) c[1]).floatValue(), ((Number) d[1]).floatValue()));
                        String why = t.size() == (v.unit().isEmpty() ? 4 : 6) ? "" : t.size() + " texts";
                        // what may not touch: the words, the minus, the number, its unit, the plus, twice
                        List<float[]> row = new ArrayList<>();
                        for (Object[] o : t) {
                            float a = ((Number) o[1]).floatValue(), z = a + ((Number) o[3]).floatValue();
                            row.add(new float[]{a, z});
                            if (a < ((Number) o[5]).floatValue() || z > ((Number) o[6]).floatValue()) why = "cut: " + o[0];
                            if (o[0].equals(v.text(x))) least = Math.min(least, (Float) o[4]);
                        }
                        for (String side : new String[]{"yellowAt", "redAt"}) for (String b : new String[]{"less", "more"}) {
                            View w = (View) get(l, side), q = (View) get(w, b);
                            // as it is drawn: a finger finds it also a little beside it
                            float round = (Float) get(q, "around");
                            row.add(new float[]{w.leftAt() + q.leftAt() + round, w.leftAt() + q.leftAt() + q.getWidth() - round});
                        }
                        row.sort((c, d) -> Float.compare(c[0], d[0]));
                        for (int i = 1; i < row.size(); i++) if (row.get(i)[0] < row.get(i - 1)[1] + 4f) why += " " + Math.round(row.get(i - 1)[1]) + " to " + Math.round(row.get(i)[0]);
                        if (row.get(row.size() - 1)[1] > 984.5f) why += " over the edge";
                        if (why.isEmpty()) continue;
                        bad++;
                        if (first.isEmpty()) first = ", " + v.id + " " + GaugeValue.with(v.text(x), v.unit()) + ": " + why;
                    }
                }
                check(year + (m == 1 ? " metric" : "") + ", " + n + " limits, " + bad + " do not fit" + first, n > 300 && bad == 0);
                check(year + ", large enough to read: " + least, least >= 20f);
            }
            Units.metric = false;
        }
        ThisCar.load(new FakePrefs());
    }

    /** Of all the numbers somebody can set there, the one that is the widest. */
    private static double longest(GaugeValue v) {
        double best = v.hi, step = OwnLimits.step(v), a = Math.min(v.shown(v.lo), v.shown(v.hi)), z = Math.max(v.shown(v.lo), v.shown(v.hi));
        float most = 0f;
        for (double k = Math.ceil(a / step - 1e-9); k * step <= z + 1e-9; k++) {
            float w = 0f;
            String t = v.text(v.kept(k * step));
            for (int i = 0; i < t.length(); i++) w += letters[t.charAt(i) < 128 ? t.charAt(i) : 0] > 0f ? letters[t.charAt(i) < 128 ? t.charAt(i) : 0] : letter(t.charAt(i));
            if (w <= most) continue;
            most = w;
            best = v.kept(k * step);
        }
        return best;
    }

    private static final float[] letters = new float[128];

    private static float letter(char c) {
        float w = Ink.wide(String.valueOf(c), 30f, 300, 118);
        if (c < 128) letters[c] = w;
        return w;
    }

    private static Object get(Object o, String list, int i) {
        return ((List<?>) get(o, list)).get(i);
    }

    /** The color of the largest text that says this. */
    private static String color(Screen s, String says) {
        String is = "nowhere in " + s.says();
        float size = 0;
        for (Object[] t : s.texts()) if (t[0].equals(says) && (Float) t[7] > 0.02f && (Float) t[4] > size) {
            size = (Float) t[4];
            is = Integer.toHexString((Integer) t[9]);
        }
        return is;
    }

    private static void big() {
        Screen s = on("main", new FakePrefs());
        s.tap(512, 280);
        s.run(600);
        check("the oil pressure: " + s.says(), s.says().contains("| 42 |") && s.says().contains("Oil pressure"));
        // right after the next one has come
        s.a.root.touch(new MotionEvent(0, 994, 300));
        s.a.root.touch(new MotionEvent(1, 994, 300));
        check("the next one never has the number of the one before: " + s.says(), s.says().contains("Coolant") && !s.says().contains("| 42 |"));
        s.run(600);
        check("and then its own: " + s.says(), s.says().contains("196"));
        s.a.mine.closeAll();
        s.run(1000);
        // the pull to one side has its sign there, also when nothing else of the number changes
        s = on("main", new FakePrefs());
        own(s, "Side", "", "side");
        Car.lateralG = 0.02f;
        s.tap(512, 280);
        s.run(600);
        check("to one side: " + s.says(), s.says().contains("0.02") && !s.says().contains("−0.02"));
        Car.lateralG = -0.02f;
        s.run(300);
        check("and to the other: " + s.says(), s.says().contains("−0.02"));
        Car.lateralG = 0;
        s.a.mine.closeAll();
        s.run(1000);
        // the engine is started while it stands there: its reading is judged with the engine speed of now, not with the one the page was opened at
        s = on("main", new FakePrefs());
        Car.rpm = 0;
        Car.oilPsi = 0;
        s.run(400);
        s.tap(512, 280);
        s.run(600);
        same("0 psi of an engine that is off is no trouble", Integer.toHexString(Ui.WHITE), color(s, "0"));
        Car.rpm = 850;
        s.run(400);
        Car.oilPsi = 3;
        s.run(6000);
        same("3 psi at idle is red", Integer.toHexString(Car.HOT_RED), color(s, "3"));
        Car.rpm = 0;
        s.run(400);
        same("and white again once the engine is off", Integer.toHexString(Ui.WHITE), color(s, "3"));
        // the lowest keeps the color it had: 22 psi were fine at idle, and at 3,500 rpm the oil has 48
        Car.rpm = 850;
        Car.oilPsi = 40;
        s.run(7000);
        GaugePast.of("oil").again();
        Car.oilPsi = 22;
        s.run(3000);
        Car.oilPsi = 48;
        Car.rpm = 3500;
        s.run(3000);
        same("the lowest of an idling engine at 3,500 rpm: " + s.says(), Integer.toHexString(Ui.WHITE), color(s, "22"));
        Car.oilPsi = 12;
        s.run(3000);
        Car.oilPsi = 25;
        Car.rpm = 850;
        s.run(3000);
        same("and a low one at speed stays red at idle: " + s.says(), Integer.toHexString(Car.HOT_RED), color(s, "12"));
        Car.oilPsi = 42;
        s.a.mine.closeAll();
        s.run(1000);
        // the reading goes: no point says that this is now
        s = on("main", new FakePrefs());
        GaugePages.Page p = own(s, "Line", "", "cool");
        p.places.get(0).style("graph");
        s.a.mine.save();
        s.run(3000);
        Gauge g = ((GaugePlaces) get(s.a.mine, "now")).board.gauges[0];
        check("it is live", (Boolean) get(get(g, "trace"), "live"));
        Car.coolantF = Float.NaN;
        s.run(200);
        check("and is not any more", !(Boolean) get(get(g, "trace"), "live"));
        // the minimum of the oil moves while its reading stays
        demo();
        s = new Screen(new FakePrefs());
        Car.rpm = 5000;
        Car.speed = 60;
        s.open("track");
        s.run(6000);
        Car.oilPsi = 12;
        s.run(3000);
        View.count.clear();
        Car.rpm = 2000;
        s.run(500);
        check("the red part of the dial goes with it", View.drawn("TroubleView$Dial") > 0);
        // nothing keeps the launcher when it is gone; the pictures come from a thread of their own
        s.a.go(s.a.home);
        s.run(3000);
        pictures();
        try {
            for (String[] f : new String[][]{{"GaugeParts", "NONE"}, {"GaugeGround", "waiting"}}) {
                java.lang.reflect.Field x = Class.forName("ctsv.dash." + f[0]).getDeclaredField(f[1]);
                x.setAccessible(true);
                same("nothing left in " + f[0] + " " + x.get(null), 0, ((List<?>) x.get(null)).size());
            }
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
    }

    /** What was in the places of a page that is gone does not come back on a new one, and a long name is not cut by looking at it. */
    private static void deleted() {
        Screen s = on("main", new FakePrefs());
        GaugePages.Page p = own(s, "Eight", "", "oil", "cool", "batt", "fuel", "rpm", "speed", "side", "trans");
        tap(s, EDIT);
        s.a.mine.places(p, 4);
        s.a.mine.pages().remove(p);
        GaugePages.Page n = s.a.mine.pages().fresh();
        s.a.mine.places(n, 8);
        int full = 0;
        for (GaugePages.Place x : n.places) if (!x.value().isEmpty()) full++;
        same("a new page is empty, " + p.id() + " and " + n.id(), 0, full);
        s = on("main", new FakePrefs());
        p = own(s, "A name of 21 letters.", "", "oil");
        tap(s, EDIT);
        tap(s, PAGES);
        s.tap(588, 242);
        s.a.onBack();
        s.run(600);
        check("opened and closed: " + names(s), names(s).contains("A name of 21 letters."));
    }

    /** Track is on the glass the whole time, and what stands on the other pages is heard all the same. */
    private static void drive() {
        Screen s = new Screen(new FakePrefs());
        check("the list for the search is made while the Book is read, not under his first letter", get(Book.of(Tech2.year()), "find") != null);
        Car.demo = false;
        s.open("track");
        s.run(8000);
        Car.batteryV = 12.9f;
        Car.fuelPct = 61;
        s.run(3000);
        Car.batteryV = 14.2f;
        s.run(3000);
        GaugePast b = GaugePast.of("batt");
        same("lowest and highest battery of a drive on Track", "12.9 14.2", b.lowest + " " + b.highest);
    }

    /** Another page of the launcher, or another app: nothing goes on, and no picture is kept. */
    private static void left() {
        for (int way = 0; way < 2; way++) {
            demo();
            Screen s = new Screen(new FakePrefs());
            Car.rpm = 3000;
            Car.speed = 60;
            s.open("track");
            s.run(6000);
            Car.coolantF = 256;
            s.run(1000);
            if (way == 0) s.a.go(s.a.home);
            else {
                s.a.resumed = false;
                View.window = View.INVISIBLE;
                s.a.mine.look();
            }
            s.run(1500);
            View.count.clear();
            s.run(5000);
            int[] n = View.count.get("ctsv.dash.TroubleView$Shine");
            same("the red light does not breathe where nobody sees it, " + way, 0, n == null ? 0 : n[2]);
            s.a.mine.trim();
            same("no backgrounds, " + way, 0, GaugeGround.kept());
            same("no pictures of pages, " + way, 0, pictures(s));
            View.window = View.VISIBLE;
            s.a.resumed = true;
            s.a.mine.open("track");
            s.run(1500);
            check("and all of it is there again: " + s.says(), s.says().contains("RPM"));
        }
    }
}
