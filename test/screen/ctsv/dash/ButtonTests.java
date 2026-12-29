package ctsv.dash;

import android.os.Handler;
import android.os.SystemClock;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Every page there is on this bench, and everything on it that can be tapped: it takes a finger over at least 72 x 72 (15 mm on a radio of
 * ten inches), and no two of them lie over each other. With -Dbuttons=FILE the list of them is written there.
 */
final class ButtonTests {
    private ButtonTests() {
    }

    private static final Map<String, List<Spots.Spot>> SEEN = new LinkedHashMap<>();

    static void all() {
        SystemClock.now += 600000;
        Handler.clear();
        Screen.size(1024, 600);
        Car.demo = true;
        try {
            for (int[] size : new int[][]{{1280, 720}, {1920, 720}, {1024, 600}}) {
                Screen.size(size[0], size[1]);
                glass = size[0] == 1024 ? "" : " at " + size[0] + " x " + size[1];
                gauges();
                tech2();
                codes();
            }
            car();
            phone();
            bottom();
        } catch (Throwable e) {
            ScreenTests.check("buttons: " + e, false);
            for (int i = 0; i < Math.min(8, e.getStackTrace().length); i++) System.out.println("      " + e.getStackTrace()[i]);
        }
        ThisCar.load(new FakePrefs());
        Tech2.read();
        ScreenTests.check(SEEN.size() + " pages with something to tap", SEEN.size() > 40);
        String to = System.getProperty("buttons", "");
        if (to.isEmpty()) return;
        try (java.io.PrintWriter w = new java.io.PrintWriter(to, "UTF-8")) {
            for (Map.Entry<String, List<Spots.Spot>> e : SEEN.entrySet()) for (Spots.Spot p : e.getValue())
                w.printf(java.util.Locale.US, "%s\t%s\t%.0f x %.0f\t%.0f x %.0f\t%.0f,%.0f%n", e.getKey(), p.what, p.w, p.h, p.fw, p.fh, p.fx, p.fy);
        } catch (java.io.IOException e) {
            throw new IllegalStateException(e);
        }
    }

    /** the size of the glass, where it is not the radio's own */
    private static String glass = "";

    private static void look(Screen s, String page) {
        look(s, page, true);
    }

    /** apart: false where a button stands in a row that can be tapped itself; the button comes first there. */
    private static void look(Screen s, String page, boolean apart) {
        s.picture();
        page += glass;
        List<Spots.Spot> l = Measure.of(s.a.cur.v).all;
        SEEN.put(page, l);
        Measure.check(page + ": ", l, apart);
    }

    private static GaugeSheet front(Screen s) {
        List<?> open = (List<?>) SettingsScreenTests.get(s.a.mine, "open");
        return (GaugeSheet) open.get(open.size() - 1);
    }

    private static void sheet(Screen s, String name, GaugeSheet g) {
        s.a.mine.openSheet(g);
        s.run(700);
        look(s, "My gauges, " + name);
    }

    private static void gauges() {
        FakePrefs p = new FakePrefs();
        p.edit().putString("wideband", "{\"gauge\":\"aem\"}").apply();
        Screen s = new Screen(p);
        GaugePage g = s.a.mine;
        for (String id : new String[]{"main", "daily", "sport", "track", "warm", "tuning"}) {
            s.open(id);
            look(s, "My gauges, " + id);
            GaugePages.Page q = g.find(id);
            g.toEdit();
            s.run(900);
            look(s, "My gauges, " + id + ", Edit");
            g.closeAll();
            s.run(900);
        }
        s.open("main");
        g.toEdit();
        s.run(700);
        sheet(s, "a place", new StyleSheet(g, "main", 0));
        sheet(s, "a place, more", new LimitSheet(g, "main", 0));
        sheet(s, "a place, what it shows", new PickSheet(g, "main", 0));
        sheet(s, "the look of a page", new LookSheet(g, "main"));
        PagesSheet pages = new PagesSheet(g, "main");
        sheet(s, "Pages", pages);
        s.tap(906, 44);
        s.run(600);
        look(s, "My gauges, Pages, new");
        sheet(s, "the name of a page", new NameSheet(g, "main"));
        sheet(s, "Track, more", new TrackMoreSheet(g));
        sheet(s, "wideband", new WidebandSheet(g));
        for (String w : new String[]{"{}", "{\"gauge\":\"own\"}"}) {
            p.edit().putString("wideband", w).apply();
            sheet(s, "wideband " + (w.length() > 3 ? "with two points" : "without one"), new WidebandSheet(g));
        }
        g.closeAll();
        s.run(900);
        s.open("main");
        s.tap(512, 280);
        s.run(900);
        look(s, "My gauges, one of them big");
        // as many pages as there can be: the names do not all fit
        g.closeAll();
        for (String n : new String[]{"A", "Oil", "My own long name", "Another one", "The last one"}) g.pages().add(n, "main", "oil", "cool");
        g.save();
        s.open("sport");
        look(s, "My gauges, many pages");
    }

    /** Troubleshooting with its groups open, and the warnings. */
    private static void codes() {
        Screen s = new Screen(new FakePrefs());
        s.a.trouble.open(s.a.home);
        s.run(600);
        look(s, "Troubleshooting", false);
        for (float y = 480f; y > 100f; y -= 72f) {
            s.tap(400, (int) y);
            s.run(700);
            look(s, "Troubleshooting, tapped at " + (int) y, false);
            s.a.trouble.open(s.a.home);
            s.run(600);
        }
        Warn.active.clear();
        Warn.cleared.clear();
        for (String t : new String[]{Warn.COOLANT, Warn.ABS, Warn.AMP, "CHECK GAS CAP", Warn.WASHER}) {
            Warn.set(t, true, "");
            WarnPage w = new WarnPage(s.a, (e, button) -> {
            });
            LauncherActivity.Page p = s.a.page("Warnings");
            p.v.addView(w.list, Ui.at(0f, Folds.TOP, 1024f, Folds.HIGH));
            w.home();
            s.a.go(p);
            s.run(400);
            look(s, "Warnings, " + Warn.active.size(), false);
            s.tap(400, 480);
            s.run(600);
            look(s, "Warnings, " + Warn.active.size() + ", opened", false);
        }
        Warn.active.clear();
        Warn.cleared.clear();
    }

    private static void tech2() {
        Car.demo = true;
        for (int year : new int[]{2006, 2004}) {
            ThisCar.load(new FakePrefs());
            ThisCar.choose(year);
            Tech2.read();
            Book b = Tech2.book();
            Screen s = new Screen(new FakePrefs());
            List<Deck.Screen> l = new ArrayList<>(Arrays.asList(new Tech2Start(), new TirePages(), new TireSetup(), new TireRotate(), new TireRotate.ByWheel(), new TireTeach()));
            for (Book.Computer c : b.computers()) {
                l.add(new Tech2Computer(c.id));
                l.add(new Tech2Live(c.id, null));
                l.add(new Tech2Setup(c.id));
                l.add(new Tech2Setup.Steps(c.id));
                l.add(new Tech2Test.All(c.id));
            }
            for (JobRun.Kind k : Tech2.jobs("")) l.add(Tech2Setup.job(k));
            l.add(new Tech2Test(b.tests().get(0)));
            for (Book.Option o : b.options()) if (o == b.options().get(0) || o.id.length() % 7 == 0) l.add(new Tech2Option(o));
            for (Deck.Screen x : l) {
                Deck d = x.getClass().getSimpleName().startsWith("Tire") ? s.a.tires : s.a.tech2;
                d.open(s.a.home, x);
                s.run(400);
                String name = d.page.name + " " + year + ", " + x.getClass().getSimpleName() + ": " + x.title;
                look(s, name);
                if (!(x instanceof Tech2Start)) continue;
                ((SearchBox) SettingsScreenTests.get(x, "search")).set("fan");
                for (int i = 0; i < 40 && ((List<?>) SettingsScreenTests.get(x, "hits")).isEmpty(); i++) {
                    s.run(100);
                    pause();
                }
                look(s, name + ", searched");
            }
        }
    }

    /** The search runs beside the screen, in real time. */
    private static void pause() {
        try {
            Thread.sleep(10);
        } catch (InterruptedException e) {
            throw new IllegalStateException(e);
        }
    }

    /** The car's own pages: Service with all that it opens, and Traction. */
    private static void car() {
        Car.demo = true;
        // five choices, each as wide as a finger: all of them stand in their view
        android.widget.FrameLayout five = new android.widget.FrameLayout(new Screen(new FakePrefs()).a);
        Seg how = GaugeParts.seg(five, 984f, 128f, 300f, null, "1", "2", "4", "6", "8");
        ScreenTests.check("all five have room", how.getLayoutParams().width >= Ui.px(how.wide()) - 1);
        // the line under Start on the fan page: smaller letters before its end is cut off
        for (String t : new String[]{Care.FANS + " They stop by themselves.", "The car has not said that they're off. It lets go by itself after 5 seconds.", TestRun.UNTRIED, FanPanel.FOUR})
            ScreenTests.check("whole on the fan page: " + t, Ink.cut(t, Ink.fits(t, 20f, 18f, 300, 100, 484f), 300, 100, 484f).equals(t));
        for (int[] size : new int[][]{{1024, 600}, {1280, 720}, {1920, 720}}) {
            Screen.size(size[0], size[1]);
            String at = size[0] == 1024 ? "" : " at " + size[0] + " x " + size[1];
            ServiceLog.load(new FakePrefs());
            Screen s = new Screen(new FakePrefs());
            ServicePage p = new ServicePage(s.a);
            Miles.load(new FakePrefs());
            Counters.load(new FakePrefs(), new FakePrefs());
            p.open();
            service(s, p, "Service" + at);
            // nobody has heard the car's miles yet: no number, and no 0
            ScreenTests.check("no miles yet: " + s.says(), s.says().contains(ServicePage.NO_MILES) && !s.says().contains("0 miles"));
            // the cluster says them, and the page that is open shows them, also while nothing has ever been entered
            long km64 = Math.round(172163.4 * 64 * 1.609344);
            Miles.heard(new int[]{0xC8, 0x7B, Signals.CLUSTER, 0x01, (int) (km64 >> 24) & 255, (int) (km64 >> 16) & 255, (int) (km64 >> 8) & 255, (int) km64 & 255});
            p.feed();
            s.run(100);
            ScreenTests.check("the car's miles: " + s.says(), s.says().contains("172,163 miles") && !s.says().contains(ServicePage.NO_MILES) && s.says().contains("Tap what you have done. The car fills in the date and the miles."));
            Units.metric = true;
            p.shown(s.a.cur);
            s.run(100);
            ScreenTests.check("and in kilometers: " + s.says(), s.says().contains("277,070 km") && !s.says().contains("miles |"));
            Units.metric = false;
            // beside the title, and it ends before the tag of the traction mode begins (417); on a wide glass the page stands further to the right
            if (size[0] == 1024) for (Object[] a : s.texts()) if (a[0].equals("277,070 km") || a[0].equals("172,163 miles") || a[0].equals(ServicePage.NO_MILES))
                ScreenTests.check("the miles stand left of the tag", ((Number) a[1]).floatValue() + ((Number) a[3]).floatValue() < 405f * Ui.s);
            for (Object[] a : s.texts()) if (a[0].equals("277,070 km") || a[0].equals("172,163 miles")) for (Object[] b : s.texts()) {
                if (a[0].equals(b[0]) || (Float) b[7] < 0.02f) continue;
                float ax = ((Number) a[1]).floatValue(), ay = ((Number) a[2]).floatValue(), bx = ((Number) b[1]).floatValue(), by = ((Number) b[2]).floatValue(), aw = ((Number) a[3]).floatValue(), bw = ((Number) b[3]).floatValue();
                ScreenTests.check("the miles and \"" + b[0] + "\" are apart", ax + aw + 8 < bx || bx + bw + 8 < ax || ay - 0.74f * (Float) a[4] * Ui.s > by + 2 || by - 0.74f * (Float) b[4] * Ui.s > ay + 2);
            }
            for (ServiceLog.Item i : ServiceLog.sorted()) {
                if (!i.id.equals(ServiceLog.sorted().get(0).id)) continue;
                call(p, "openItem", ServiceLog.Item.class, i);
                service(s, p, "Service, one thing" + at);
                call(p, "openChange", ServiceLog.Item.class, i);
                service(s, p, "Service, how often" + at);
            }
            call(p, "openChange", ServiceLog.Item.class, null);
            service(s, p, "Service, a new one" + at);
            ServiceLog.Item own = ServiceLog.add("Belt", 60000, 48);
            call(p, "openChange", ServiceLog.Item.class, own);
            service(s, p, "Service, his own" + at);
            ServiceLog.done(own, "2026-03-04", 77000, "Done by me", "K060841", "38");
            ServiceLog.done(own, "2026-06-04", 79000, "Again", "", "");
            call(p, "openItem", ServiceLog.Item.class, ServiceLog.item(own.id));
            service(s, p, "Service, done twice" + at);
            s.tap(200, 270);
            service(s, p, "Service, an entry" + at);
            s.a.go((LauncherActivity.Page) SettingsScreenTests.get(p, "history"));
            service(s, p, "Service, the history" + at);

            s = new Screen(new FakePrefs());
            TractionPage t = new TractionPage(s.a);
            t.open();
            t.shown();
            s.run(200);
            look(s, "Traction" + at);
        }
        Screen.size(1024, 600);
    }

    private static void service(Screen s, ServicePage p, String name) {
        p.shown(s.a.cur);
        s.run(300);
        look(s, name);
    }

    private static void call(Object o, String name, Class<?> of, Object with) {
        try {
            java.lang.reflect.Method m = o.getClass().getDeclaredMethod(name, of);
            m.setAccessible(true);
            m.invoke(o, with);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(name + ": " + e.getCause(), e);
        }
    }

    private static PhoneNote note(String app, boolean all) {
        try {
            org.json.JSONObject j = new org.json.JSONObject().put("key", "k").put("pkg", "p").put("app", app).put("title", "Somebody with a rather long name").put("text", "Are we still on for tonight? Call me when you can, I am at the shop until six.").put("cat", "msg");
            if (all) j.put("canReply", true).put("canRead", true).put("phones", new org.json.JSONArray().put("5550100")).put("links", new org.json.JSONArray().put("https://example.com/a"));
            return PhoneNote.from(j, null);
        } catch (org.json.JSONException e) {
            throw new IllegalStateException(e);
        }
    }

    /** What the phone brings: the pop-up, the list, the message with every button it can have, and the words over a page. */
    private static void phone() {
        for (int[] size : new int[][]{{1024, 600}, {1280, 720}, {1920, 720}}) {
            Screen.size(size[0], size[1]);
            String at = size[0] == 1024 ? "" : " at " + size[0] + " x " + size[1];
            for (int all = 0; all < 2; all++) {
                Screen s = new Screen(new FakePrefs());
                LauncherActivity.Page p = s.a.page("Phone");
                NotifyCard card = new NotifyCard(s.a);
                card.setNote(note("Messages", all == 1));
                p.v.addView(card, Ui.at(162f, 8f, NotifyCard.W, NotifyCard.H));
                s.a.go(p);
                s.run(200);
                look(s, "The pop-up" + (all == 1 ? ", every button" : "") + at);
                List<String> did = new ArrayList<>();
                card.tap = new NotifyCard.Tap() {
                    @Override
                    public void on(String what) {
                        did.add(what);
                    }

                    @Override
                    public void swiped() {
                    }
                };
                s.wait = 0;
                for (Spots.Spot q : Measure.of(s.a.cur.v).all) for (int k = 0; k < 4; k++) {
                    did.clear();
                    s.tap(k % 2 == 0 ? q.fx + 1.5f : q.fx + q.fw - 1.5f, k < 2 ? q.fy + 1.5f : q.fy + q.fh - 1.5f);
                    String want = q.what.equals("cross") ? "x" : "";
                    for (String[] b : card.buttons) if (b[1].equals(q.what)) want = b[0];
                    ScreenTests.check("the pop-up, " + q.what + ", corner " + k + ": " + did, did.toString().equals("[" + want + "]"));
                }

                PhoneSheet sheet = new PhoneSheet(s.a);
                sheet.note = card.note;
                LauncherActivity.Page q = s.a.page("Message");
                q.v.addView(sheet, new android.widget.FrameLayout.LayoutParams(Ui.W, Ui.H));
                s.a.go(q);
                for (int mode : new int[]{PhoneSheet.MESSAGE, PhoneSheet.REPLY, PhoneSheet.LISTEN, PhoneSheet.CONFIRM, PhoneSheet.MUTE}) {
                    sheet.mode = mode;
                    sheet.words = mode == PhoneSheet.CONFIRM ? "Yes, see you at six" : "";
                    sheet.muteY = 188f;
                    sheet.invalidate();
                    s.run(50);
                    // it says its places without those of the glass around it
                    look(s, "A message, " + new String[]{"read", "reply", "listen", "confirm", "mute"}[mode] + (all == 1 ? ", every button" : "") + at);
                    if (mode == PhoneSheet.MESSAGE && all == 1) for (String b : new String[]{"Reply", "Call", "Mute", "Open link", "Mark as read"}) ScreenTests.check("a message has room for " + b + ": " + s.says(), s.says().contains(b));
                }
            }
            Screen s = new Screen(new FakePrefs());
            LauncherActivity.Page p = s.a.page("Phone");
            PhoneNotes.list.clear();
            for (int i = 0; i < 7; i++) PhoneNotes.list.add(note("Messages", false));
            p.v.addView(new PhoneList(s.a), Ui.at(40f, 104f, 944f, 400f));
            Choice c = new Choice(s.a, 1.44f, i -> {
            }, "My order", "A to Z");
            p.v.addView(c, Ui.at(852f - c.wide(), 8f, c.wide(), Spots.FINGER));
            s.a.go(p);
            s.run(200);
            look(s, "The messages" + at);
            PhoneNotes.list.clear();
            p = s.a.page("Words");
            p.v.addView(new InfoCard(s.a, "What this is", "A few words about it.", () -> {
            }, false, "OK, got it", null, "Another one", null), Ui.full());
            s.a.go(p);
            s.run(200);
            look(s, "A few words" + at);
            p = s.a.page("Amplifier");
            p.v.addView(new InfoCard(s.a, "No sound: the car's amplifier is stuck", Amp.steps(), () -> {
            }, true, true, new Object[]{"Got it", null}), Ui.full());
            s.a.go(p);
            s.run(200);
            look(s, "The stuck amplifier" + at);
            ScreenTests.check("all of what helps stands there" + at + ": " + s.says(), s.says().contains("1\u00a0minute") && s.says().contains("start again.") && s.says().contains("Got it"));
            p = s.a.page("Name");
            android.widget.FrameLayout on = new android.widget.FrameLayout(s.a);
            p.v.addView(on, Ui.full());
            new Parts.Name(s.a, on, on, 148f, 203f, 728f, 42f, 330f, 18f);
            s.a.go(p);
            s.run(200);
            for (Spots.Spot f : Measure.of(s.a.cur.v).all) ScreenTests.check("the name in a report" + at + ": " + Math.round(f.fw) + " x " + Math.round(f.fh), f.fw >= 71.4f && f.fh >= 71.4f);
            android.view.View field = on.getChildAt(1);
            ScreenTests.check("the cross takes no tap on the name" + at + ": " + field.getPaddingRight() / Ui.s, field instanceof android.widget.EditText && field.getPaddingRight() / Ui.s >= Spots.FINGER - 0.6f);
            ScreenTests.check("nor on the words over it" + at + ": " + (field.topAt() - Ui.oy) / Ui.s, (field.topAt() - Ui.oy) / Ui.s >= 92f + 96f - 0.6f);
        }
        Screen.size(1024, 600);
    }

    /** The bar at the bottom, which is there on every page. Its signs are 58 apart: there is no more room between the edge and the song. */
    private static void bottom() {
        Screen s = new Screen(new FakePrefs());
        LauncherActivity.Page p = s.a.page("Bottom");
        Widgets.Dock dock = new Widgets.Dock(s.a);
        Widgets.Status status = new Widgets.Status(s.a);
        status.set("12:58", "104°");
        status.setWho("K");
        p.v.addView(dock, Ui.at(0f, Widgets.Dock.TOP, 440f, 600f - Widgets.Dock.TOP));
        p.v.addView(status, Ui.at(998f - Widgets.Status.W, 557f - Widgets.Status.MID, Widgets.Status.W, 2f * Widgets.Status.MID));
        s.a.go(p);
        s.run(200);
        s.picture();
        List<Spots.Spot> l = Measure.of(s.a.cur.v).all, bar = new ArrayList<>(), rest = new ArrayList<>();
        SEEN.put("The bottom bar", l);
        for (Spots.Spot q : l) (q.what.startsWith("bar ") ? bar : rest).add(q);
        ScreenTests.check(bar.size() + " signs in the bar", bar.size() == 6);
        for (Spots.Spot q : bar) ScreenTests.check(q.what + " is 58 wide and as high as the bar", q.fw >= 57.4f && q.fh >= 72f);
        Measure.check("The bottom bar: ", rest, true);
    }
}
