package ctsv.dash;

import android.graphics.Paint;
import android.os.Handler;
import android.os.SystemClock;
import android.view.MotionEvent;

import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/** The Tech 2 and tire pages and the fans as somebody uses them: opened, touched and left, and what stands on them is read. */
final class Tech2ScreenTests {
    private Tech2ScreenTests() {
    }

    static void all() {
        part("codes", Tech2ScreenTests::codes);
        part("cleared", Tech2ScreenTests::cleared);
        part("search", Tech2ScreenTests::search);
        part("the keyboard goes", Tech2ScreenTests::keyboard);
        part("still on after a test", Tech2ScreenTests::stays);
        part("another year", Tech2ScreenTests::year);
        part("recording", Tech2ScreenTests::record);
        part("fans", Tech2ScreenTests::fans);
        part("a finger that is down", Tech2ScreenTests::down);
        part("new sensors", Tech2ScreenTests::teach);
        part("rotated", Tech2ScreenTests::rotated);
        part("the whole block", Tech2ScreenTests::block);
        part("every page", Tech2ScreenTests::fits);
        part("soft edges", Tech2ScreenTests::edges);
        part("buttons of the jobs", Tech2ScreenTests::jobs);
        Car.demo = true;
        ThisCar.load(new FakePrefs());
    }

    private static void part(String name, Runnable p) {
        SystemClock.now += 600000;
        Handler.clear();
        Car.demo = false;
        ThisCar.load(new FakePrefs());
        ThisCar.choose(2006);
        Tech2.read();
        Codes.forget();
        try {
            p.run();
        } catch (Throwable e) {
            check(name + ": " + e, false);
            for (int i = 0; i < Math.min(6, e.getStackTrace().length); i++) System.out.println("      " + e.getStackTrace()[i]);
        }
        Codes.forget();
        Job.shelf = null;
    }

    private static void check(String what, boolean ok) {
        ScreenTests.check("Tech 2, " + what, ok);
    }

    private static Screen screen(Deck.Screen... first) {
        Screen s = new Screen(new FakePrefs());
        s.a.tech2.open(s.a.home, first);
        s.run(700);
        return s;
    }

    private static boolean says(Screen s, String what) {
        return s.says().contains(what);
    }

    static Object get(Object of, String name) {
        try {
            Field f = of.getClass().getDeclaredField(name);
            f.setAccessible(true);
            return f.get(of);
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
    }

    static void set(Object of, String name, Object to) {
        try {
            Field f = of.getClass().getDeclaredField(name);
            f.setAccessible(true);
            f.set(of, to);
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
    }

    private static void found(String computer, String... codes) {
        Codes.found.put(computer, new ArrayList<String>(Arrays.asList(codes)));
        Codes.readAt = SystemClock.now;
    }

    // ---------- the codes ----------

    private static void codes() {
        found("10", "P0128", "P0300");
        Screen s = screen(new Tech2Computer("10"), new Tech2Codes("10"));
        check("the codes: " + s.says(), says(s, "2 codes in the engine computer") && says(s, "Clear engine codes") && !says(s, "P0128"));
        s.tap(400, 120);
        check("opened: " + s.says(), says(s, "P0128") && says(s, "P0300"));
        s.tap(906, 44);
        check("24: asked", says(s, "Tap again to clear all 2 codes."));
        // it is read again, and there are two others now
        found("10", "P0128", "P0455");
        s.run(800);
        check("24: that was about others", !says(s, "Tap again"));
        s.tap(906, 44);
        check("24: so this is the first tap again, and nothing was sent: " + s.says(), says(s, "Tap again to clear all 2 codes.") && !says(s, Sender.why()));
        s.run(5000);
        Codes.reading = true;
        s.run(300);
        s.tap(906, 44);
        check("24: not while they are being read", !says(s, "Tap again"));
        Codes.reading = false;
        Codes.readAt = SystemClock.now;
        s.run(300);
        // 30: to a code and back to all of them, again and again
        for (int i = 0; i < 6; i++) {
            s.tap(400, 190);
            check("30: a code: " + s.says(), says(s, "GM calls it: ") && says(s, "In the engine computer.") && s.a.tech2.front() instanceof TroublePart);
            s.a.onBack();
            s.run(700);
            check("30: all of them, still open: " + s.says(), says(s, "Old") && says(s, "P0455"));
        }
        s.a.onBack();
        s.run(700);
        check("30: one step back is one step back: " + s.says(), says(s, "Live data") && says(s, "Step by step"));
        // 31: far down in a long list, and then only one is left
        found("10", "P0101", "P0113", "P0118", "P0128", "P0300", "P0455", "P0446", "P0442", "P0327", "P0506");
        s.tap(400, 220);
        s.tap(400, 120);
        for (int i = 0; i < 6; i++) drag(s, 500, 480, 120);
        check("31: at its end: " + s.says(), !says(s, "P0101"));
        found("10", "P0300");
        s.run(700);
        check("31: the one that is left can be seen: " + s.says(), says(s, "P0300") && says(s, "Misfire") && says(s, "1 code in the engine computer"));
        // 12: a code nobody has, and its computer does not say anything
        Codes.forget();
        found("28");
        s = screen(new Tech2Codes.One("P0300", ""));
        check("12: silent: " + s.says(), says(s, "Its computer did not answer") && !says(s, "Not stored"));
        found("10");
        s.run(700);
        check("12: it has answered: " + s.says(), says(s, "Not stored in the car"));
    }

    static void drag(Screen s, float x, float from, float to) {
        s.a.root.touch(new MotionEvent(0, x, from));
        s.run(32);
        for (int i = 1; i <= 6; i++) {
            s.a.root.touch(new MotionEvent(2, x, from + (to - from) * i / 6));
            s.run(16);
        }
        s.a.root.touch(new MotionEvent(1, x, to));
        s.run(500);
    }

    private static void cleared() {
        found("10", "P0128", "P0300");
        Tech2Codes page = new Tech2Codes("10");
        Screen s = screen(page);
        // the computer says yes to it, and what is left is read a moment later
        set(get(page, "clear"), "clearing", true);
        set(get(page, "clear"), "world", World.now());
        Codes.cleared.put("10", "Cleared");
        Codes.found.put("10", new ArrayList<String>());
        Codes.clearedAt = SystemClock.now + 1;
        s.run(1000);
        check("13: nobody knows yet what is left: " + s.says(), says(s, "Cleared. Reading them again...") && !says(s, "what is left"));
        SystemClock.now += 100;
        Codes.cleared.clear();
        found("10", "P0300");
        s.run(500);
        check("13: now it does: " + s.says(), says(s, "This is what is left.") && says(s, "1 code in the engine computer"));
    }

    // ---------- the search ----------

    /** It runs on a thread of its own. */
    private static void find(Screen s) {
        // until it has not run for a while: how long it takes depends on what else this PC does
        for (int i = 0, quiet = 0; i < 4000 && quiet < 14; i++) {
            s.run(50);
            boolean runs = false;
            for (Thread t : Thread.getAllStackTraces().keySet()) runs |= t.getName().equals("search");
            quiet = runs ? 0 : quiet + 1;
            try {
                Thread.sleep(2);
            } catch (InterruptedException e) {
                return;
            }
        }
    }

    private static void search() {
        found("10", "P0300");
        Tech2Start start = new Tech2Start();
        Screen s = screen(start);
        ((SearchBox) get(start, "search")).set("P0300");
        find(s);
        check("found: " + s.says(), says(s, "P0300, ") && says(s, "Engine") && !says(s, "Not stored"));
        // 25: a finger is on it, and another reading brings another list
        s.a.root.touch(new MotionEvent(0, 400, 165));
        s.run(32);
        found("10");
        find(s);
        check("26: read again: the same words find something else: " + s.says(), says(s, "Not stored"));
        s.a.root.touch(new MotionEvent(1, 400, 165));
        s.run(700);
        check("25: what came under the finger is not opened", s.a.tech2.front() == start);
        s.tap(400, 165);
        check("25: a tap of its own does", s.a.tech2.front() instanceof Tech2Codes.One);
        // 26: read again while the search is covered
        found("10", "P0300");
        s.a.onBack();
        find(s);
        check("26: on the way back it is searched again: " + s.says(), s.a.tech2.front() == start && !says(s, "Not stored"));
        Car.demo = true;
        find(s);
        check("26: the demo has codes of its own: " + s.says(), !says(s, "Not stored"));
        Car.demo = false;
    }

    /** The car says that it is still on: then the page does not say that it stops by itself. */
    private static void stays() {
        for (String id : new String[]{"42.do.inside", "42.do.trunk"}) {
            Tech2Test page = new Tech2Test(Tech2.book().test(id));
            Screen s = screen(page);
            check(id + ", before: " + s.says(), says(s, "It stops by itself after ") && says(s, "Start"));
            TestRun run = (TestRun) get(page, "run");
            try {
                Field f = TestRun.class.getDeclaredField("stays");
                f.setAccessible(true);
                f.set(run, true);
            } catch (ReflectiveOperationException e) {
                throw new IllegalStateException(e);
            }
            run.note = TestRun.STILL;
            s.run(500);
            check(id + ", still on: " + s.says(), !says(s, "stops by itself") && says(s, TestRun.SWITCH_OFF) && says(s, TestRun.STILL));
        }
    }

    /** Back takes the keyboard away. With nothing typed the tiles are there again, and what was typed stays. */
    private static void keyboard() {
        Car.demo = true;
        Tech2Start start = new Tech2Start();
        Screen s = screen(start);
        SearchBox box = (SearchBox) get(start, "search");
        android.widget.EditText text = (android.widget.EditText) get(box, "text");
        s.tap(400, 107);
        check("the box is in use: " + s.says(), box.inUse() && !says(s, "Gauge cluster"));
        check("Back was for the keyboard", text.onKeyPreIme(android.view.KeyEvent.KEYCODE_BACK, new android.view.KeyEvent()));
        s.run(700);
        check("and the tiles are there again: " + s.says(), !box.inUse() && says(s, "Gauge cluster") && says(s, "Read again"));
        s.tap(400, 107);
        box.set("fan");
        find(s);
        String found = s.says();
        text.onKeyPreIme(android.view.KeyEvent.KEYCODE_BACK, new android.view.KeyEvent());
        s.run(700);
        check("what was found stays: " + s.says(), found.contains(" found") && s.says().equals(found));
    }

    /** 27: the car says its year while a list is open. */
    private static void year() {
        Screen s = screen(new Tech2Setup.Steps("10"));
        check("27: a 2006 has it: " + s.says(), says(s, "Take out timing"));
        Screen t = screen(new Tech2Test.All("10"));
        Tech2Test.All all = (Tech2Test.All) t.a.tech2.front();
        int many = ((List<?>) get(all, "tests")).size();
        ThisCar.choose(2004);
        Tech2.read();
        t.run(1200);
        s.a.tech2.look();
        s.run(1200);
        List<?> now = (List<?>) get(all, "tests");
        check("27: a 2004 does not: " + s.says(), !says(s, "Take out timing") && says(s, "Crank relearn"));
        boolean own = !now.isEmpty();
        for (Object o : now) own &= Tech2.book().tests().contains(o);
        check("27: its own tests: " + many + " " + now.size(), own && now.size() != many);
    }

    /** From Start to the end of every job, each button tapped as it comes: none of them sticks to the words over or under it. */
    private static void jobs() {
        Car.demo = true;
        for (JobRun.Kind k : Tech2.jobs("")) {
            Screen s = screen(new Tech2Start());
            s.a.tech2.push(Tech2Setup.job(k));
            s.run(700);
            // the two of the tires have pages of their own, and no end that is the same for both
            JobRun run = s.a.tech2.front() instanceof Tech2Job ? (JobRun) get(s.a.tech2.front(), "run") : null;
            java.util.TreeSet<String> seen = new java.util.TreeSet<String>();
            for (int i = 0; i < (run == null ? 12 : 400) && (run == null || run.state() <= JobRun.WORK); i++) {
                Widgets.Pill next = null;
                for (Widgets.Pill p : apart(s, k.name)) if (p.topAt() > 100 * Ui.s) {
                    seen.add(p.text);
                    if (next == null) next = p;
                }
                if (next != null) s.tap(next.leftAt() + 30, next.topAt() + 30);
                s.run(700);
            }
            check(k.name + " came to its end, by " + seen + ": " + s.says(), !seen.isEmpty() && (run == null || run.state() == JobRun.DONE));
        }
    }

    /** The buttons on the page, and how far the words over and under them are. */
    static List<Widgets.Pill> apart(Screen s, String where) {
        List<Widgets.Pill> l = new ArrayList<Widgets.Pill>();
        Deck d = s.a.cur == s.a.trouble.page ? s.a.trouble.deck : s.a.tech2;
        if (d.front() == null || s.a.cur != d.page) return l;
        android.widget.FrameLayout v = d.front().v;
        for (int i = 0; i < v.getChildCount(); i++) if (v.getChildAt(i) instanceof Widgets.Pill && v.getChildAt(i).getVisibility() == android.view.View.VISIBLE) l.add((Widgets.Pill) v.getChildAt(i));
        for (Object[] t : s.texts()) for (Widgets.Pill p : l) {
            double left = (Double) t[1], base = (Double) t[2], over = p.topAt() - base, under = base - 0.72 * (Float) t[4] - p.getBottom();
            if ((Float) t[7] < 0.02f || left > p.getRight() || left + (Double) t[3] < p.getLeft() || t[0].equals(p.text)) continue;
            if (over < 16 && under < 10) check(where + ": \"" + t[0] + "\" is too close to the button \"" + p.text + "\": " + Math.round(over) + " over it, " + Math.round(under) + " under it", false);
        }
        return l;
    }

    /** A list is dark where it goes on, and only there, by a shade of our own: with Android's one the launcher ended on Android 9 while it was rolled. */
    private static void edges() {
        Screen s = screen(new Tech2Test.All("10"));
        Sheet.Roll l = (Sheet.Roll) get(s.a.tech2.front(), "list");
        ScreenTests.same("tests, at the top", "0 484 1024 512 down, ", ScreenTests.shades(s));
        l.to(10f);
        ScreenTests.same("tests, a little further", "0 96 1024 106 up, 0 484 1024 512 down, ", ScreenTests.shades(s));
        l.to(300f);
        ScreenTests.same("tests, in the middle", "0 96 1024 124 up, 0 484 1024 512 down, ", ScreenTests.shades(s));
        l.to(9999f);
        ScreenTests.same("tests, at the end", "0 96 1024 124 up, ", ScreenTests.shades(s));
        // two lists beside each other
        s = screen(new Tech2Live("10", null));
        String two = ScreenTests.shades(s);
        check("groups and values: " + two, two.split(", ").length == 2 && !two.contains("up"));
        // four choices are no longer than the page
        for (Book.Option o : Tech2.book().options()) if (o.choices.size() <= 4) {
            ScreenTests.same("all of it is there: " + o.name, "", ScreenTests.shades(screen(new Tech2Option(o))));
            break;
        }
    }

    // ---------- fans, recording, fingers ----------

    /** 29: Android asks whether the storage may be used, and he is somewhere else when he says yes. */
    private static void record() {
        Car.demo = true;
        Book b = Tech2.book();
        Screen s = screen(new Tech2Watch(Arrays.asList(b.value("10.rpm"), b.value("10.coolant"))));
        s.a.storageAsks = true;
        s.tap(884, 44);
        check("29: it waits: " + s.says(), !says(s, "Recording"));
        s.a.go(s.a.home);
        s.run(300);
        Keep.files.clear();
        s.a.whenAllowed.run();
        s.run(500);
        s.a.go(s.a.tech2.page);
        s.run(500);
        check("29: nothing was recorded behind another page: " + s.says(), Keep.files.isEmpty() && !says(s, "Recording") && says(s, "Record"));
        s.a.storageAsks = false;
        s.tap(884, 44);
        check("29: with him there it does", says(s, "Recording"));
        Keep.files.clear();
        s.a.go(s.a.home);
        check("and it is saved when he leaves", Keep.files.size() == 1);
    }

    private static void fans() {
        Car.demo = true;
        Screen s = new Screen(new FakePrefs());
        FanPanel f = s.a.controls.fans;
        s.a.go(s.a.controls.page);
        f.pick.tap(Fans.LOW);
        f.look();
        s.run(700);
        s.tap(742, 402);
        f.look();
        s.run(700);
        check("2: they run: " + s.says(), f.pick.on() == Fans.LOW && says(s, "Stop"));
        // the time runs out, the fans are off, and the button has not heard of it yet
        SystemClock.now += 700000;
        f.pick.look();
        s.tap(742, 412);
        check("2: Stop does not start them again", f.pick.on() == Fans.OFF);
        f.look();
        s.run(700);
        check("2: Start stands there: " + s.says(), says(s, "Start"));
        f.pick.stop();
        // the year is another one than when the launcher started: every engine has its own minutes
        Car.demo = false;
        ThisCar.choose(2004);
        Engine.year = 2004;
        Screen other = new Screen(new FakePrefs());
        FanPanel old = other.a.controls.fans;
        ThisCar.choose(2006);
        Engine.year = 2006;
        Car.demo = true;
        other.a.go(other.a.controls.page);
        old.pick.tap(Fans.LOW);
        old.look();
        int many = 0;
        for (Widgets.Pill q : (Widgets.Pill[]) get(old, "quick")) if (q.getVisibility() == 0) many++;
        check("fans: started as a 2004, and now it is a 2006: " + many + " of " + FanPick.quick().length, many == FanPick.quick().length && many == 5);
        // rest 17: the page fades away, another one is in front
        s.a.cur = s.a.home;
        s.tap(742, 402);
        check("17: a tap on a page that is going does nothing", f.pick.on() == Fans.OFF);
        s.a.cur = s.a.controls.page;
        s.tap(742, 402);
        check("17: on the one that is there it does", f.pick.on() == Fans.LOW);
        f.pick.stop();
    }

    /** rest 7: the finger is on "Stop" when the time of the test runs out. */
    private static void down() {
        Car.demo = true;
        Book.Test t = Tech2.book().test("10.do.fuel_pump");
        Tech2Test page = new Tech2Test(t);
        Screen s = screen(page);
        TestRun run = (TestRun) get(page, "run");
        s.tap(250, 412);
        check("7: it runs", run.state() == TestRun.RUNS);
        SystemClock.now += run.left() - 100;
        s.a.root.touch(new MotionEvent(0, 250, 412));
        s.run(700);
        Widgets.Pill go = (Widgets.Pill) get(page, "go");
        check("7: over meanwhile: " + go.text, run.state() == TestRun.READY && go.text.equals("Start"));
        s.a.root.touch(new MotionEvent(1, 250, 412));
        s.run(100);
        check("7: nothing starts, and the button is not held down", run.state() == TestRun.READY && !go.isPressed());
        // the two taps of a double tap on a list: the second one falls on the page that has just come
        s = screen(new Tech2Test.All("10"));
        s.wait = 60;
        s.tap(250, 412);
        s.tap(250, 412);
        s.wait = 520;
        s.run(700);
        check("a double tap opens a test and starts none", s.a.tech2.front() instanceof Tech2Test && ((TestRun) get(s.a.tech2.front(), "run")).state() == TestRun.READY);
    }

    /** 3 and 32. */
    private static void teach() {
        Car.demo = true;
        TireTeach page = new TireTeach();
        Screen s = screen(page);
        s.tap(190, 464);
        check("3: the left front: " + s.says(), says(s, "Wake up the left front"));
        // the car hears it itself, and right after that he taps for the same wheel
        SystemClock.now += 7000 - 600;
        s.a.root.touch(new MotionEvent(0, 190, 464));
        s.run(400);
        s.a.root.touch(new MotionEvent(1, 190, 464));
        s.run(300);
        check("3: one wheel further and not two: " + s.says(), says(s, "Wake up the right front"));
        s.tap(926, 44);
        check("32: stopped half way: " + s.says(), says(s, "Put the air back"));
        s = screen(new TireTeach());
        s.tap(190, 464);
        for (int i = 0; i < 40 && !says(s, "The car has all four"); i++) s.run(1000);
        check("32: done: " + s.says(), says(s, "The car has all four") && says(s, "Put the air back"));
    }

    /** 19: a rotation went on behind the page. */
    private static void rotated() {
        TirePages page = new TirePages();
        Screen s = screen(page);
        try {
            Class<?> said = Class.forName("ctsv.dash.Reads$Said");
            java.lang.reflect.Constructor<?> c = said.getDeclaredConstructor();
            c.setAccessible(true);
            @SuppressWarnings("unchecked") java.util.Map<String, Object> m = (java.util.Map<String, Object>) get(get(page, "reads"), "said");
            Object one = c.newInstance();
            Field at = said.getDeclaredField("at");
            at.setAccessible(true);
            at.set(one, SystemClock.now);
            m.put("before", one);
            s.a.tires.open(s.a.vehicle, page);
            s.run(300);
            check("19: opened again without a rotation it still has them", m.containsKey("before"));
            Field now = Job.class.getDeclaredField("now");
            now.setAccessible(true);
            now.set(null, new RotateJob(Tires.FROM[0]));
            s.a.tires.open(s.a.vehicle, page);
            s.run(300);
            check("19: after a rotation they are gone", !m.containsKey("before"));
            now.set(null, null);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
    }

    // ---------- what stands there can be read ----------

    /** 7: everything that goes back with it stands there with its whole name. */
    private static void block() {
        Book b = Tech2.book();
        Book.Option drl = b.option("40.set.drl");
        StringBuilder also = new StringBuilder();
        List<String> names = new ArrayList<String>();
        for (Book.Option o : b.options()) if (o.ask.equals(drl.ask) && o != drl) {
            also.append(also.length() == 0 ? "" : ", ").append(o.name);
            names.add(o.name);
        }
        Tech2Option page = new Tech2Option(drl);
        Screen s = screen(page);
        set(page, "wanted", new OptionSet.Way(null, OptionSet.AS_IT_WAS, false, also.toString()));
        s.run(500);
        String all = s.says().replace(" | ", " ");
        for (String n : names) check("7: it says " + n + ": " + all, all.contains(n));
        check("7: and nothing is cut", !all.contains("…"));
    }

    /** Every test, option and job of an old and a new one: nothing is cut off, and nothing falls over. */
    private static void fits() {
        Car.demo = true;
        for (int year : new int[]{2004, 2006}) {
            ThisCar.choose(year);
            Tech2.read();
            Book b = Tech2.book();
            Screen s = screen(new Tech2Start());
            List<Deck.Screen> l = new ArrayList<Deck.Screen>();
            for (Book.Test t : b.tests()) l.add(new Tech2Test(t));
            for (Book.Option o : b.options()) l.add(new Tech2Option(o));
            for (JobRun.Kind k : Tech2.jobs("")) l.add(Tech2Setup.job(k));
            for (Book.Computer c : b.computers()) {
                l.add(new Tech2Computer(c.id));
                l.add(new Tech2Codes(c.id));
                l.add(new Tech2Setup(c.id));
                l.add(new Tech2Setup.Steps(c.id));
                l.add(new Tech2Test.All(c.id));
            }
            for (Book.Computer c : b.computers()) {
                Tech2Live live = new Tech2Live(c.id, null);
                s.a.tech2.open(s.a.home, live);
                s.run(500);
                String says = s.says().replace(" | ", " ");
                @SuppressWarnings("unchecked") List<String> groups = (List<String>) get(live, "groups");
                for (int row = 0; row < groups.size(); row += 4) {
                    ((Sheet.Roll) get(live, "topics")).to(row * Spots.FINGER);
                    s.run(100);
                    says += " " + s.says().replace(" | ", " ");
                }
                for (int i = 0; i < groups.size(); i++) check(year + " " + c.name + ": the whole name of the group " + groups.get(i), says.contains(groups.get(i)));
            }
            for (String g : b.groups()) check(year + ": in one line or two: " + g, Ink.lines(g, 18f, 400, 100, 176f - Ink.wide("119", 18f, 300, 100), 9).length <= 2);
            Paint.whole = true;
            for (String g : b.groups()) for (int wide = 100; wide < 176; wide++)
                if (Ink.wide(g, 17f, 300, 100) <= wide) check(year + ": " + g + " in " + wide + " is made smaller, not cut", Ink.wide(g, Ink.fits(g, 21f, 17f, 300, 100, wide), 300, 100) <= wide);
            Paint.whole = false;
            l.add(new TirePages());
            l.add(new TireSetup());
            l.add(new TireRotate.ByWheel());
            for (Deck.Screen p : l) {
                s.a.tech2.open(s.a.home, p);
                s.run(120);
                String says = s.says();
                check(year + " " + p.title + ": nothing is cut: " + says, !says.contains("…"));
                apart(s, year + " " + p.title);
                check(year + " " + p.title + ": it has a title and says that it is the demo", !p.title.isEmpty() && says.toLowerCase().contains("demo data"));
                for (Object[] t : s.texts()) {
                    double left = (Double) t[1], right = left + (Double) t[3];
                    if ((Float) t[7] > 0.02f && (left < -1 || right > 1025)) check(year + " " + p.title + ": off the glass: " + t[0], false);
                }
            }
        }
        ThisCar.choose(2006);
        Tech2.read();
    }
}
