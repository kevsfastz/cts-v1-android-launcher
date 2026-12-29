package ctsv.dash;

import android.os.Handler;
import android.os.SystemClock;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Random;

/** The lists where something is set: every row that was there is there, all of it takes a finger, and rolling moves no slider. */
final class SettingsScreenTests {
    private SettingsScreenTests() {
    }

    static void all() {
        part("every row", SettingsScreenTests::rows);
        part("the finger", SettingsScreenTests::finger);
        part("whole rows", SettingsScreenTests::whole);
        part("sliders", SettingsScreenTests::sliders);
        part("no taps", SettingsScreenTests::aside);
        part("the car pictures", SettingsScreenTests::pictures);
        part("other sizes", SettingsScreenTests::sizes);
        part("other words", SettingsScreenTests::words);
        part("other rows", SettingsScreenTests::length);
        part("colors", SettingsScreenTests::colors);
        Screen.size(1024, 600);
        ThisCar.load(new FakePrefs());
    }

    private static void part(String name, Runnable p) {
        SystemClock.now += 600000;
        Handler.clear();
        Screen.size(1024, 600);
        ThisCar.load(new FakePrefs());
        Arrays.fill(CarPack.state, CarPack.THERE);
        try {
            p.run();
        } catch (Throwable e) {
            check(name + ": " + e, false);
            for (int i = 0; i < Math.min(8, e.getStackTrace().length); i++) System.out.println("      " + e.getStackTrace()[i]);
        }
    }

    private static void check(String what, boolean ok) {
        ScreenTests.check("Settings, " + what, ok);
    }

    private static void same(String what, Object want, Object got) {
        check(what + ": wanted " + want + ", got " + got, want.equals(got));
    }

    // ---------- the pages ----------

    static final String[] PAGES = {"sound", "locks", "display", "vehicle", "options", "system", "support", "phone"};
    /** what stood on the radio before there was one list: each with its id */
    private static final String[][] WAS = {
            {"bass Bass", "mid Mid", "treble Treble", "balance Balance", "fade Fade", "volume Amplifier volume", "nav Navigation voice", "field Sound field: Normal, Talk, Driver, Rear, Spacious", "auto Automatic volume",
                    "chimes Chimes: Normal, Louder", "reverse Audio in reverse: Muted, Uninterrupted", "awake Keep the first word of prompts"},
            {"delayed Delayed locking", "doors Unlock at key off: None, Driver door, All doors", "window Lock passenger window", "flashLock Lights flash at lock", "horn Horn sounds at lock", "flashUnlock Lights flash at unlock",
                    "lightsUnlock Exterior lights at unlock", "recall Recall: Off, At unlock, At exit, Key in", "autoExit Seat moves back to get out", "twilight Headlights stay on: Off, 0:15, 0:30, 1:00, 1:30, 2:00, 2:30, 3:00", "mirror Mirror tilts in reverse"},
            {"colors ", "bg Background", "night Night brightness", "demo Demo data", "show Start-up show: Play", "android Android settings: Open", "home Radio's own home screen", "about CTS-V launcher"},
            {"oilReset Oil life: Reset", "carMenu Locks, lights and seats: Open", "drl Daytime running lights: On, United States, On, Canada, Off", "cars ", "year Year: Automatic, 2004, 2005, 2006, 2007", "line Under the name: Edit"},
            {"mapApp Map button opens: Google Maps, Waze", "stormAlerts Storm alerts: All, Serious only, Off", "sweep Gauge needles sweep at start", "stayOn Radio stays on after key off: Off, 10 min, 20 min, 30 min", "report Something doesn't work: Report",
                    "going How's it going?: Tell me", "nodata No data from the car?: Help", "news What's new: Show"},
            {"version Launcher: Check, More", "phoneNotify Phone notifications", "phone Phone: Get the app, Options", "name1 Driver 1: Edit", "name2 Driver 2: Edit", "conn Connection: Help", "sending Sending to the car", "boxPower USB power", "unknown Car messages: Bus log",
                    "codes Troubleshooting: Open", "units Units: Miles, °F, Kilometers, °C", "wheel Steering wheel buttons: Fix", "zlink Phone link (ZLink)", "own1 Its own row", "restart This radio: Restart", "setup Set up this radio: Open"},
            {"now This version: Check", "beta Get beta versions", "before Previous version: Go back", "save Copy of your settings: Save, Restore", "radio This radio", "report Something doesn't work: Report", "going How's it going?: Tell me"},
            {"secs Pop-up time: 5 s, 8 s, 10 s, 15 s, 20 s, 30 s", "notifyHideDriving Hide text while driving", "notifyFavOnly Favorites only (messages)", "notifySound App sounds in the car", "notifyFollowSilent Quiet when phone is silent",
                    "get Get the phone app: Show", "pair Code for the phone app: New", "muted Muted: Unmute", "block Blocked words: Edit", "apps Apps"}};
    private static final int[] ALL = {1, CarMenu.DOORS_ALL, 0, 7, 1, 3, 30, 1};

    /** One page with its list, in front. */
    static Rows open(Screen s, String page, List<String> said) {
        final Rows l = new Rows(s.a);
        Rows.Fmt f = v -> v == 0 ? "Center" : v < 0 ? "Front " + -v : "+" + v;
        if (page.equals("sound")) SettingsRows.sound(l, f, f, f);
        else if (page.equals("locks")) {
            int[] has = new int[CarMenu.has.length];
            Arrays.fill(has, 1);
            has[CarMenu.LIGHTS] = CarMenu.FLASH_LOCK | CarMenu.FLASH_UNLOCK;
            SettingsRows.locks(l, has);
        } else if (page.equals("display")) SettingsRows.display(l, new ColorPicker(s.a, th -> said.add("color " + th.key)), Look.MAX, v -> v == 0 ? "Off" : "", v -> v + "%");
        else if (page.equals("vehicle")) {
            SettingsRows.vehicle(l);
            final CarPicker[] p = new CarPicker[1];
            p[0] = new CarPicker(s.a, new CarPicker.Host() {
                @Override
                public void carChanged(boolean color) {
                    said.add(color ? "car " + CarLook.color : "year");
                }

                @Override
                public void editLine() {
                    said.add("line 0");
                }
            }, l, true);
            l.change = (it, b) -> {
                if (!p[0].touched(it)) said.add(it.id + " " + b);
            };
        } else if (page.equals("options")) SettingsRows.options(l, true, true);
        else if (page.equals("system")) SettingsRows.system(l, true, () -> l.sw("own1", "Its own row"));
        else if (page.equals("support")) SettingsRows.support(l, true, true);
        else SettingsRows.phone(l, new String[]{"5 s", "8 s", "10 s", "15 s", "20 s", "30 s"});
        if (l.change == null) l.change = (it, b) -> said.add(it.id + " " + b);
        LauncherActivity.Page p = s.a.page("Settings");
        p.v.addView(l, Rows.place(Rows.TOP, Rows.SEEN));
        s.a.go(p);
        s.run(200);
        return l;
    }

    private static String one(Rows.Item it) {
        String[] more = it.kind == Rows.VALUE ? it.buttons : it.kind == Rows.SEG || it.kind == Rows.STEP ? it.choices : null;
        return it.id + " " + it.label + (more == null || more.length == 0 ? "" : ": " + String.join(", ", more));
    }

    private static void rows() {
        for (int i = 0; i < PAGES.length; i++) {
            Rows l = open(new Screen(new FakePrefs()), PAGES[i], new ArrayList<>());
            List<String> is = new ArrayList<>();
            for (Rows.Item it : l.items) is.add(one(it));
            same(PAGES[i] + ", every row in its order", Arrays.asList(WAS[i]), is);
        }
        // the car has answered to less: only that is there
        Rows l = new Rows(new Screen(new FakePrefs()).a);
        int[] none = new int[CarMenu.has.length];
        Arrays.fill(none, -1);
        SettingsRows.locks(l, none);
        same("a car that has said nothing", 0, l.items.size());
        none[CarMenu.HORN] = 1;
        SettingsRows.locks(l, none);
        same("only the horn", "horn Horn sounds at lock", one(l.items.get(0)));
        l.clear();
        none[CarMenu.LIGHTS] = CarMenu.FLASH_UNLOCK;
        SettingsRows.locks(l, none);
        same("GM: the horn only goes with the lights", "3 null", l.items.size() + " " + l.find("horn"));
    }

    static Object get(Object o, String name) {
        try {
            Class<?> k = o.getClass();
            while (true) try {
                java.lang.reflect.Field f = k.getDeclaredField(name);
                f.setAccessible(true);
                return f.get(o);
            } catch (NoSuchFieldException e) {
                k = k.getSuperclass();
            }
        } catch (IllegalAccessException e) {
            throw new IllegalStateException(e);
        }
    }

    private static float y(Rows l) {
        return (Float) get(l, "y");
    }

    private static int most(Rows l) {
        int n = 0;
        for (Rows.Item it : l.items) n += it.high;
        return Math.max(0, n - Rows.SEEN);
    }

    // ---------- what takes the finger ----------

    /** Every button on every page: large enough, not over another one, and a tap at each corner of it does what it says. */
    private static void finger() {
        int n = 0;
        for (int[] size : new int[][]{{1024, 600}, {1280, 720}, {1920, 720}}) {
            Screen.size(size[0], size[1]);
            for (String page : PAGES) {
                List<String> said = new ArrayList<>();
                Screen s = new Screen(new FakePrefs());
                s.wait = 0;
                Rows l = open(s, page, said);
                String w = page + " at " + size[0] + " x " + size[1] + ", ";
                for (int row = 0; row <= most(l); row++) {
                    l.to(row);
                    fits(w + "from row " + row, s, l);
                    Spots at = Measure.of(s.a.cur.v);
                    Measure.check(w + row + ", ", at.all, true);
                    if (size[0] != 1024 && row > 0) continue;
                    for (Spots.Spot p : at.all) {
                        Rows.Item it = null;
                        for (Rows.Item x : l.items) if (!x.label.isEmpty() && (p.what.equals(x.label) || p.what.startsWith(x.label + ": "))) it = x;
                        if (it == null) continue;
                        n++;
                        for (int k = 0; k < 4; k++) {
                            it.value = it.kind == Rows.STEP ? 2 : it.kind == Rows.SLIDER ? it.min : -1;
                            l.again();
                            s.picture();
                            said.clear();
                            s.tap(k % 2 == 0 ? p.fx + 1.5f : p.fx + p.fw - 1.5f, k < 2 ? p.fy + 1.5f : p.fy + p.fh - 1.5f);
                            int choice = it.choices == null ? -1 : Arrays.asList(it.choices).indexOf(p.what.substring(Math.min(p.what.length(), it.label.length() + 2)));
                            String does = it.id + " " + (it.kind == Rows.VALUE ? Arrays.asList(it.buttons).indexOf(p.what.substring(it.label.length() + 2)) : it.kind == Rows.STEP ? p.what.endsWith("minus") ? -1 : 1 : 0);
                            if (it.id.equals("year")) does = "year";
                            // the left end of a slider is what it stands on already
                            if (it.kind == Rows.SLIDER && k % 2 == 0) check(w + p.what + " at its left end says nothing new: " + said, said.isEmpty());
                            else check(w + p.what + ", corner " + k + ": " + said, said.size() == 1 && said.get(0).equals(does) && (it.kind != Rows.SEG || it.id.equals("year") || it.value == choice));
                        }
                    }
                }
            }
        }
        check(n + " buttons", n > 200);
    }

    /** On a larger glass everything stands where it stands on the radio's own, only larger: also what lies in a list with views of its own. */
    private static void sizes() {
        for (String page : PAGES) {
            List<Object[]> own = null;
            for (int[] size : new int[][]{{1024, 600}, {1280, 720}, {1920, 720}}) {
                Screen.size(size[0], size[1]);
                Screen s = new Screen(new FakePrefs());
                open(s, page, new ArrayList<>());
                s.run(500);
                List<Object[]> t = s.texts();
                if (own == null) {
                    own = t;
                    continue;
                }
                String bad = own.size() == t.size() ? "" : own.size() + " and " + t.size() + " texts";
                for (int i = 0; i < Math.min(own.size(), t.size()); i++) {
                    float x = (((Number) t.get(i)[1]).floatValue() - Ui.ox) / Ui.s, y = (((Number) t.get(i)[2]).floatValue() - Ui.oy) / Ui.s;
                    if (Math.abs(x - ((Number) own.get(i)[1]).floatValue()) > 2f || Math.abs(y - ((Number) own.get(i)[2]).floatValue()) > 2f) bad += ", " + t.get(i)[0] + " at " + Math.round(x) + "," + Math.round(y) + " and not at " + own.get(i)[1] + "," + own.get(i)[2];
                }
                check(page + " at " + size[0] + " x " + size[1] + " as on the radio's own glass: " + bad, bad.isEmpty());
            }
        }
    }

    /** Nothing on the page is cut, nothing is over something else, and no word is too small to be read while driving. */
    private static void fits(String w, Screen s, Rows l) {
        l.again();
        List<Object[]> t = s.texts();
        float left = Ui.ox + 40f * Ui.s, right = Ui.ox + 984f * Ui.s, top = Ui.oy + Rows.TOP * Ui.s, bottom = top + Rows.SEEN * Rows.ROW * Ui.s;
        String bad = "";
        for (int i = 0; i < t.size(); i++) {
            Object[] a = t.get(i);
            float x = ((Number) a[1]).floatValue(), y = ((Number) a[2]).floatValue(), wide = ((Number) a[3]).floatValue(), size = (Float) a[4];
            if (((String) a[0]).isEmpty() || y < top || y - 0.7f * size * Ui.s > bottom) continue;
            if (x < left || x + wide > right || y - 0.74f * size * Ui.s < top || y + 0.2f * size * Ui.s > bottom + 1f) bad += " cut: " + a[0];
            if (size < 18f || ((String) a[0]).endsWith("…")) bad += " small or cut: " + a[0] + " " + size;
            for (int j = 0; j < i; j++) {
                Object[] b = t.get(j);
                float bx = ((Number) b[1]).floatValue(), by = ((Number) b[2]).floatValue(), bw = ((Number) b[3]).floatValue(), bs = (Float) b[4];
                if (x < bx + bw && bx < x + wide && y - 0.72f * size * Ui.s < by && by - 0.72f * bs * Ui.s < y) bad += " over each other: " + a[0] + " and " + b[0];
            }
        }
        check(w + bad, bad.isEmpty());
    }

    // ---------- it rolls ----------

    private static void touch(Screen s, int what, float x, float y) {
        s.a.root.touch(new MotionEvent(what, Ui.ox + x * Ui.s, Ui.oy + y * Ui.s));
    }

    /** A finger that goes its way in steps of a sixtieth of a second. */
    private static void drag(Screen s, float x0, float y0, float x1, float y1, int steps) {
        touch(s, 0, x0, y0);
        for (int i = 1; i <= steps; i++) {
            s.run(16);
            touch(s, 2, x0 + (x1 - x0) * i / steps, y0 + (y1 - y0) * i / steps);
        }
        touch(s, 1, x1, y1);
    }

    private static void whole() {
        Random r = new Random(5);
        for (String page : PAGES) {
            Screen s = new Screen(new FakePrefs());
            s.wait = 0;
            Rows l = open(s, page, new ArrayList<>());
            String was = values(l);
            boolean moved = false;
            for (int i = 0; i < 40; i++) {
                float x = 60 + r.nextInt(900), from = 100 + r.nextInt(390), to = 100 + r.nextInt(390);
                if (Math.abs(to - from) < 30) continue;
                float before = y(l);
                drag(s, x, from, x + r.nextInt(20) - 10, to, 3 + r.nextInt(20));
                s.run(900);
                check(page + ", " + from + " to " + to + ": it stands on a whole row, " + y(l), Math.abs(y(l) / Rows.ROW - Math.round(y(l) / Rows.ROW)) < 0.001f && y(l) >= 0 && y(l) <= most(l) * Rows.ROW);
                if (most(l) > 0 && (to < from ? before < most(l) * Rows.ROW : before > 0)) {
                    check(page + ", " + from + " to " + to + ": it went that way, " + before + " " + y(l), to < from ? y(l) >= before : y(l) <= before);
                    moved |= y(l) != before;
                }
            }
            check(page + ": it rolls when there is more than can be seen", moved == most(l) > 0);
            same(page + ": and no slider, switch or choice is another one", was, values(l));
            // nothing is drawn anew while it moves
            if (most(l) == 0) continue;
            l.home();
            s.run(500);
            View.count.clear();
            drag(s, 100, 450, 100, 120, 12);
            s.run(1200);
            int[] n = View.count.get("ctsv.dash.Rows$Body");
            check(page + ": the rows are not drawn again while they roll: " + (n == null ? 0 : n[1]), n == null || n[1] <= 1);
            // a finger on a list that rolls stops it, and taps nothing
            List<String> said = new ArrayList<>();
            l.change = (it, b) -> said.add(it.id);
            l.to(most(l));
            drag(s, 100, 120, 100, 180, 3);
            s.run(60);
            check(page + ": it still rolls", !((android.widget.Scroller) get(l, "roll")).isFinished());
            s.tap(900, 300);
            s.run(600);
            check(page + ": a tap that stops it does nothing else: " + said, said.isEmpty() && Math.abs(y(l) / Rows.ROW - Math.round(y(l) / Rows.ROW)) < 0.001f);
        }
    }

    private static String values(Rows l) {
        StringBuilder b = new StringBuilder();
        for (Rows.Item it : l.items) b.append(it.id).append('=').append(it.value).append(' ');
        return b.toString();
    }

    private static void sliders() {
        for (int angle = 0; angle < 360; angle += 15) {
            List<String> said = new ArrayList<>();
            Screen s = new Screen(new FakePrefs());
            s.wait = 0;
            Rows l = open(s, "sound", said);
            l.to(2);
            String was = values(l);
            double a = Math.toRadians(angle);
            float dx = 150f * (float) Math.cos(a), dy = 150f * (float) Math.sin(a);
            drag(s, 600, 300, 600 + dx, 300 + dy, 12);
            s.run(900);
            boolean up = Math.abs(Math.sin(a)) >= Math.abs(Math.cos(a)) - 1e-6;
            if (up) check("a finger that goes " + angle + " degrees from a slider rolls the list: " + y(l), values(l).equals(was) && y(l) != 2 * Rows.ROW);
            else check("one that goes " + angle + " degrees moves the slider: " + said, !values(l).equals(was) && y(l) == 2 * Rows.ROW);
        }
        Screen s = new Screen(new FakePrefs());
        s.wait = 0;
        List<String> said = new ArrayList<>();
        Rows l = open(s, "sound", said);
        // once it is a slider it stays one, wherever the finger goes, and the other way round
        touch(s, 0, 600, 120);
        touch(s, 2, 640, 122);
        touch(s, 2, 640, 420);
        touch(s, 2, 300, 420);
        touch(s, 1, 300, 420);
        same("to its left end", -6, l.find("bass").value);
        same("and nothing rolled", 0f, y(l));
        said.clear();
        touch(s, 0, 600, 420);
        touch(s, 2, 602, 380);
        touch(s, 2, 900, 380);
        touch(s, 1, 900, 380);
        s.run(900);
        check("it rolls, and no slider goes along: " + said, said.isEmpty());
        l.home();
        // every step of the way is said, as before: the amplifier follows the finger
        said.clear();
        drag(s, 364, 120, 836, 120, 60);
        same("all twelve steps from one end to the other", 12, said.size());
        same("the right end", 6, l.find("bass").value);
        // a tap on the line
        said.clear();
        s.tap(600, 192);
        same("a tap sets it to where the finger is", 0, l.find("mid").value);
        s.tap(400, 192);
        check("also far from the knob: " + l.find("mid").value, l.find("mid").value < -4);
        // a tap on the name does nothing
        said.clear();
        s.tap(100, 192);
        check("the name is no slider: " + said, said.isEmpty());
        // Android takes the finger away in the middle of it
        touch(s, 0, 600, 420);
        touch(s, 2, 602, 330);
        touch(s, 3, 602, 330);
        s.run(600);
        check("taken away while it rolls: a whole row, " + y(l), y(l) % Rows.ROW == 0);
    }

    /** A finger that goes over a row, whichever way, is no tap, except on a slider; one that only shakes is one. And what comes up under it takes none. */
    private static void aside() {
        int n = 0;
        for (String page : PAGES) {
            List<String> said = new ArrayList<>();
            Screen s = new Screen(new FakePrefs());
            s.wait = 0;
            Rows l = open(s, page, said);
            for (int row = 0; row <= most(l); row++) {
                l.to(row);
                s.picture();
                for (Spots.Spot p : Measure.of(s.a.cur.v).all) {
                    Rows.Item it = null;
                    for (Rows.Item x : l.items) if (!x.label.isEmpty() && (p.what.equals(x.label) || p.what.startsWith(x.label + ": "))) it = x;
                    if (it != null && it.kind == Rows.SLIDER) continue;
                    n++;
                    float x = p.fx + p.fw / 2f, y = p.fy + p.fh / 2f;
                    String was = values(l);
                    said.clear();
                    for (int to : new int[]{-300, -40, -30, 30, 40, 300}) {
                        drag(s, x, y, x + to, y + 5, 12);
                        drag(s, x, y, x + to, y, 1);
                        // there and back again
                        touch(s, 0, x, y);
                        touch(s, 2, x + to, y);
                        touch(s, 2, x, y);
                        touch(s, 1, x, y);
                    }
                    check(page + ", " + p.what + ": a finger that goes over it is no tap: " + said, said.isEmpty() && values(l).equals(was));
                    if (it == null || it.kind != Rows.SWITCH) continue;
                    drag(s, x, y, x + 15, y - 6, 3);
                    check(page + ", " + p.what + ": one that shakes is one: " + said, said.size() == 1);
                }
            }
        }
        check(n + " places", n > 60);
        // a list that has nothing to roll
        Screen s = new Screen(new FakePrefs());
        s.wait = 0;
        List<String> said = new ArrayList<>();
        Rows l = open(s, "support", said);
        while (l.items.size() > 3) l.items.remove(l.items.size() - 1);
        l.again();
        s.picture();
        drag(s, 500, 84 + 72 + 20, 500, 84 + 72 + 55, 6);
        check("up and down neither: " + said, said.isEmpty() && l.find("beta").value == 0);
        // the button is another one before the finger is up
        touch(s, 0, 900, 120);
        l.buttons("now", "Update");
        touch(s, 1, 900, 120);
        check("he meant Check, and it says Update by now: " + said, said.isEmpty());
        s.tap(900, 120);
        same("the next tap means it", "[now 0]", said.toString());
        said.clear();
        touch(s, 0, 900, 120);
        l.buttons("now", "Update");
        l.text("now", "3.0.2, 3.0.3 is out");
        touch(s, 1, 900, 120);
        same("the same button is the same", "[now 0]", said.toString());
        l = open(s, "system", said);
        l.buttons("conn", "Help", "Car test");
        l.to((Integer) get(l.find("conn"), "at"));
        s.picture();
        Spots.Spot help = null;
        for (Spots.Spot p : Measure.of(s.a.cur.v).all) if (p.what.equals("Connection: Help")) help = p;
        said.clear();
        touch(s, 0, help.fx + help.fw - 5f, help.fy + 36f);
        l.buttons("conn", "Car test");
        touch(s, 1, help.fx + help.fw - 5f, help.fy + 36f);
        check("Help is gone, and Car test is in its place: " + said, said.isEmpty());
        // and a switch that was set by somebody else
        l.to((Integer) get(l.find("sending"), "at"));
        l.set("sending", true);
        s.picture();
        float y = 120f + 72f * ((Integer) get(l.find("sending"), "at") - l.top());
        touch(s, 0, 900, y);
        l.set("sending", false);
        touch(s, 1, 900, y);
        check("a switch that went over by itself is not switched back: " + said, said.isEmpty() && l.find("sending").value == 0);
    }

    /** Somebody goes to the Vehicle page and away, again and again: the pictures are read once for the last time, and not by five at once. */
    private static void pictures() {
        Screen s = new Screen(new FakePrefs());
        Rows l = open(s, "vehicle", new ArrayList<>());
        java.util.concurrent.atomic.AtomicInteger n = android.content.res.AssetManager.opened;
        quiet(n);
        l.setVisibility(View.INVISIBLE);
        int was = n.get();
        for (int i = 0; i < 9; i++) l.setVisibility(i % 2 == 0 ? View.VISIBLE : View.INVISIBLE);
        quiet(n);
        check("eight pictures, and at most the one each of the others was at: " + (n.get() - was), n.get() - was >= 8 && n.get() - was <= 12);
    }

    private static void quiet(java.util.concurrent.atomic.AtomicInteger n) {
        for (int was = -1, same = 0; same < 20; was = n.get()) {
            same = was == n.get() ? same + 1 : 0;
            try {
                Thread.sleep(15);
            } catch (InterruptedException e) {
            }
        }
        Handler.run();
    }

    // ---------- what changes ----------

    /** Everything that can stand in a row has room there. */
    private static void words() {
        String[] told = {""};
        String on = "\"On, United States\"";
        String[][] all = {
                {"vehicle", "drl", "The car has \"On, Canada\".", "Reading from the car...", "Saving " + on + ", one moment...", Same.PARKED, "The car already has " + on + ".", "Tap " + on + " again to save it to the car.",
                        "The old setting can't be saved on the radio, so nothing was changed.", "Saved, but the dash module did not answer the read-back. Open this page again to see it.",
                        "No answer to the save (it may not have gone out). Nothing changed that we know of.", "The dash module did not answer.", "Saved: " + on + ". Now turn the key off for 10 s, then on.",
                        "Saved, but it could not be read back (car not connected now).", Same.NO_CAR, "The car has \"Norway\". It can only be changed in Tech 2, Dash."},
                {"vehicle", "year", "You picked 2005. The car says it is not a CTS-V.", "You picked 2005, and the car says the same.", "You picked 2005. The car says it is a 2006.", "The car says it is not a CTS-V. Pick the year yourself.", "The car says it is a 2006.",
                        "The car has not said its year yet."},
                {"options", "mapApp", MapButton.note(0, false, true), MapButton.note(1, true, false), MapButton.note(0, false, false), MapButton.note(1, false, false)},
                {"display", "night", SettingsRows.NIGHT_NOT}, {"sound", "reverse", Same.NOT_ALLOWED, "Did not work. Try again."}, {"system", "restart", Same.NOT_ALLOWED, "Did not work. Try again."},
                {"vehicle", "oilReset", "Reset requested.", "Reset sent.", "Did not work. Try again.", Same.PARKED, Same.NO_CAR, "The car sleeps. Turn the key on.", "Sending to the car is off. It is in Settings, System.", "The key is off.", Sender.NOT_READY},
                {"display", "home", "First make CTS-V the home screen: Settings, System, Set up this radio."},
                {"display", "about", "Last start-up: sounds 1.2 s late, picture 0.8 s, 14 of 15 parts."}};
        for (String[] x : all) {
            Screen s = new Screen(new FakePrefs());
            Rows l = open(s, x[0], new ArrayList<>());
            l.tell = it -> told[0] = it.label + ": " + it.sub;
            for (int i = 2; i < x.length; i++) {
                l.sub(x[1], x[i]);
                // one line: what is longer stands there in short, and all of it comes after a tap on it
                String small = SettingsRows.brief(x[i]), shown = "";
                for (int row = 0; row <= most(l); row++) {
                    l.to(row);
                    fits(x[1] + ": " + x[i], s, l);
                    shown = s.says();
                    if (("| " + shown + " |").contains("| " + x[i] + " |") || ("| " + shown + " |").contains("| " + small + " |")) break;
                }
                boolean whole = ("| " + shown + " |").contains("| " + x[i] + " |");
                Rows.Item it = l.find(x[1]);
                check("it stands there in one line: " + x[i] + " or " + small + ", in " + shown, whole || ("| " + shown + " |").contains("| " + small + " |"));
                check("a small arrow says that there is more: " + x[i], it.more == !whole);
                told[0] = "";
                l.to(Math.max(0, (Integer) get(it, "at") - 2));
                for (Spots.Spot p : Measure.of(s.a.cur.v).all) if (p.what.equals(it.label + ", all of it")) s.tap(p.fx + 10f, p.fy + 10f);
                same("a tap tells all of it", whole ? "" : it.label + ": " + x[i], told[0]);
            }
        }
        // values and buttons
        String[][] v = {{"system", "version", "3.0.2, no internet"}, {"system", "version", "3.0.2, 10.10.10-rc10 is out"}, {"system", "conn", "OBDLink EX r2.5.1"}, {"system", "unknown", "999,999, 99,999 unknown"}, {"system", "wheel", "Not for this radio"},
                {"system", "phone", "Connected, Samsung Galaxy S23"}, {"support", "save", "Dec 28, 5:15 PM"}, {"vehicle", "oilReset", "The car isn't connected"}, {"vehicle", "line", "2006, 6.0 L LS2, 6-speed"}, {"phone", "pair", "565K-89LV-D2V9"}, {"display", "home", "One moment"}};
        for (String[] x : v) {
            Screen s = new Screen(new FakePrefs());
            Rows l = open(s, x[0], new ArrayList<>());
            l.text(x[1], x[2]);
            String seen = "";
            for (int row = 0; row <= most(l); row++) {
                l.to(row);
                fits(x[1] + ": " + x[2], s, l);
                seen += s.says();
            }
            check(x[2] + " stands there", seen.contains(x[2]));
        }
        Screen s = new Screen(new FakePrefs());
        List<String> said = new ArrayList<>();
        Rows l = open(s, "vehicle", said);
        s.wait = 0;
        s.tap(900, 120);
        l.buttons("oilReset", "Tap again");
        s.picture();
        s.tap(900, 120);
        same("the second tap at the same place", "[oilReset 0, oilReset 0]", said.toString());
        l.buttons("oilReset");
        s.picture();
        s.tap(900, 120);
        same("a row without a button takes none", 2, said.size());
        // a value and two buttons that are very long still leave the name alone
        l = open(s, "system", said);
        l.text("version", "3.0.2, a very long word that nobody has thought of when this was made, and more of it");
        s.picture();
        check("cut, and with dots: " + s.says(), s.says().contains("Launcher | ") && s.says().contains("…"));
    }

    private static void length() {
        Screen s = new Screen(new FakePrefs());
        s.wait = 0;
        List<String> said = new ArrayList<>();
        Rows l = open(s, "locks", said);
        l.to(5);
        same("at its end", 5, l.top());
        int[] has = new int[CarMenu.has.length];
        Arrays.fill(has, 1);
        // the car is asked again, and the same rows are made anew: it stays where it is
        l.clear();
        SettingsRows.locks(l, has);
        s.picture();
        check("made anew, it stays there: " + l.top(), l.top() >= 4);
        has[CarMenu.SEAT] = has[CarMenu.TWILIGHT] = has[CarMenu.MIRROR] = has[CarMenu.HORN] = -1;
        l.clear();
        SettingsRows.locks(l, has);
        s.picture();
        same("fewer rows: from the beginning", 0, l.top());
        same("six of them", 6, l.items.size());
        l.clear();
        s.picture();
        l.note("", "No answer. Turn the key on and open this page again.", "");
        fits("nothing but words", s, l);
        s.tap(500, 120);
        check("and nothing to tap: " + said, said.isEmpty());
        // while a finger is down the rows are made anew
        l.clear();
        SettingsRows.locks(l, has);
        s.picture();
        touch(s, 0, 900, 120);
        l.clear();
        SettingsRows.locks(l, has);
        touch(s, 1, 900, 120);
        check("the row of before is not the one of now: " + said, said.isEmpty());
    }

    private static void colors() {
        Arrays.fill(CarPack.state, CarPack.NOT_YET);
        CarPack.state[0] = CarPack.THERE;
        CarPack.state[3] = CarPack.LOADING;
        CarPack.state[5] = CarPack.FAILED;
        CarPack.percent = 37;
        List<String> said = new ArrayList<>();
        Screen s = new Screen(new FakePrefs());
        s.wait = 0;
        CarLook.color = 0;
        Rows l = open(s, "vehicle", said);
        check("every state in words: " + s.says(), s.says().contains("37%") && s.says().contains("Failed, tap again") && s.says().contains("Download, 4 MB"));
        fits("the colors", s, l);
        CarPack.state[3] = CarPack.NOT_YET;
        l.to(2);
        // the block has its place by now: from the second row that can be seen on
        s.tap(66 + 225.5f + 100, 84 + 72 + 50);
        same("one that is on the radio", "[car 1]", said.toString());
        CarPack.got = -1;
        s.tap(66 + 3 * 225.5f + 100, 84 + 72 + 150);
        same("one that has to come first", 7, CarPack.got);
        same("and the car waits for it", 1, said.size());
        // a finger that rolls the list from there picks nothing
        CarPack.got = -1;
        drag(s, 400, 200, 400, 420, 10);
        s.run(900);
        check("rolled, and nothing picked: " + said + " " + CarPack.got, said.size() == 1 && CarPack.got == -1 && y(l) < 2 * Rows.ROW);
        Arrays.fill(CarPack.state, CarPack.THERE);
        CarLook.color = 0;
        said.clear();
        l = open(s, "display", said);
        for (int i = 0; i < Theme.ALL.length; i++) s.tap(66 + 180.8f * i + 80, 84 + 120);
        same("the colors of the screens", "[color silver, color red, color blue, color violet, color bronze]", said.toString());
    }
}
