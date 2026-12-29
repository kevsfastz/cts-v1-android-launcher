package ctsv.dash;

import org.json.JSONException;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

/** Everything people have set up is still there after every update, after going back, and after a copy came back. */
final class SettingsTests {
    private static void check(String what, boolean ok) {
        Tests.check(what, ok);
    }

    private static void same(String what, Object want, Object got) {
        Tests.same(what, want, got);
    }

    static void all() throws Exception {
        for (Old v : new Old[]{V21, V22}) {
            update(v);
            throughAFile(v);
            back(v);
        }
        pages();
        pagesBackAndForth();
        damaged();
        newer();
        secondCopy();
        junk();
        setups();
        joined();
        fullStorage();
        tooLong();
        copyOfTheOlder();
        deep();
        counters();
        firstStart();
    }

    private static final String NEWS = "_newsSeen", OF = "3.0";

    /** What comes by itself: "now" = Setup right at the start, "news", "later" = Setup on the home screen, in the order they come. */
    private static String comes(FakePrefs p, boolean home, boolean language, boolean missing, boolean updated) {
        return comes(p, home, language, missing, updated, "7");
    }

    private static String comes(FakePrefs p, boolean home, boolean language, boolean missing, boolean updated, String boot) {
        if (SetupWhen.now(p, home, language, boot)) return "now";
        return (SetupWhen.news(p, NEWS, OF, updated) ? "news " : "") + (SetupWhen.later(p, missing) ? "later" : "");
    }

    private static FakePrefs with(Old v, Object... what) {
        FakePrefs p = new FakePrefs(v == null ? new HashMap<String, Object>() : v.full());
        for (String n : new String[]{SetupWhen.DONE, SetupWhen.STARTED, SetupWhen.GIVEN, NEWS}) p.m.remove(n);
        for (int i = 0; i < what.length; i += 2) p.m.put((String) what[i], what[i + 1]);
        start(p);
        return p;
    }

    /** Every way to a launcher that has its rights or not. */
    private static void firstStart() {
        // a new radio
        same("opened from the list of apps", "now", comes(with(null), false, false, true, false));
        FakePrefs p = with(null);
        same("Android asked for the home app, and he has picked it: it comes a little later, and no news", "later", comes(p, true, false, true, false));
        same("at the next start still, as long as he has said nothing", "later", comes(new FakePrefs(p.m), true, false, true, false));
        same("the radio's helper has given everything meanwhile", "", comes(p, true, false, false, false));
        p.m.put(SetupWhen.GIVEN, true);
        same("everything was there, and he has taken one away again", "", comes(p, true, false, true, false));
        same("the radio asks for a language at every start", "now", comes(with(null), true, true, false, false));
        same("the key went off in the middle of it", "now", comes(with(null, SetupWhen.STARTED, true), true, false, false, false));
        p = with(null);
        p.m.put(SetupWhen.DONE, true);
        same("closed: never again, home app or not, with rights or without", "news /news ", comes(p, true, false, true, false) + "/" + comes(p, false, true, true, false));

        // an update from each of the versions people have; 2.0.1 kept the same two names
        for (Old v : new Old[]{null, V21, V22}) for (boolean home : new boolean[]{true, false}) for (boolean missing : new boolean[]{true, false}) {
            String who = (v == null ? "2.0.1" : v.version) + (home ? ", home app" : "") + (missing ? ", without rights" : "");
            same(who + ", went through it: only the news", "news ", comes(with(v, SetupWhen.DONE, true, SetupWhen.STARTED, true), home, false, missing, true));
            same(who + ", said \"Not now\": only the news", "news ", comes(with(v, SetupWhen.DONE, true), home, false, missing, true));
            p = with(v);
            same(who + ", never saw it", !home ? "now" : missing ? "news later" : "news ", comes(p, home, false, missing, true));
            // he has read the news
            p.m.put(NEWS, OF);
            same(who + ", and after the news", !home ? "now" : missing ? "later" : "", comes(p, home, false, missing, true));
            p.m.put(SetupWhen.DONE, true);
            same(who + ", and closed", "", comes(p, home, false, missing, true));
        }
        // he picks CTS-V on Android's page before the permissions are given, or presses Home: Android opens a new launcher, and that one goes on with Setup
        p = with(null, SetupWhen.STARTED, true, SetupWhen.DONE, true);
        same("Set up is through, the home app is not picked yet", "news ", comes(p, false, false, true, false));
        SetupWhen.Open gone = new SetupWhen.Open(3, 3, "7", true, "Not possible on this radio", "the radio did not\ntake the question");
        p.m.put(SetupWhen.OPEN, gone.line());
        p = new FakePrefs(p.m);
        same("something is left to do, and there is a new launcher: Setup comes again", "now", comes(p, true, false, true, false));
        SetupWhen.Open b = SetupWhen.Open.of(p);
        same("as he left it", "3 3 7 true Not possible on this radio/the radio did not take the question", b.zone + " " + b.wheel + " " + b.restart + " " + b.todo + " " + b.said + "/" + b.noHelp);
        same("the helper did its part", "0//", (b = SetupWhen.Open.of(with(null, SetupWhen.OPEN, new SetupWhen.Open(0, 2, "", true, "", "").line()))).zone + "/" + b.said + "/" + b.noHelp);
        p.m.put(SetupWhen.OPEN, "");
        same("Done tapped, or nothing left to do: not again at the next start", "news ", comes(p, true, false, true, false));
        for (Object junk : new Object[]{"", "x", 1, true, "9\n1", "-1\n3\n7\ntrue\na\nb", "11\n3\n7\ntrue\na\nb", "1\n3\n-1\ntrue\na\nb", "1\n3\n7\ntrue\na\nb\nc", "3\n3\ntrue\na\nb"}) check("no way back from \"" + junk + "\"", SetupWhen.Open.of(with(null, SetupWhen.OPEN, junk)) == null);

        // every line is green, but the wheel buttons need a restart of the radio: that is not lost, and it goes away with the restart, whoever did it
        p = with(null, SetupWhen.STARTED, true, SetupWhen.DONE, true, NEWS, OF, SetupWhen.OPEN, new SetupWhen.Open(0, 2, "7", false, "Fixed, works after the restart", "").line());
        same("a new launcher before the restart: it is still said", "now", comes(p, true, false, false, false, "7"));
        same("the radio was restarted", "", comes(p, true, false, false, false, "8"));
        same("a radio that does not know any more", "", comes(p, true, false, false, false, "-1"));
        check("restart open, then done", SetupWhen.Open.of(p).restarts("7") && !SetupWhen.Open.of(p).restarts("8"));
        p.m.put(SetupWhen.OPEN, new SetupWhen.Open(0, 2, "7", true, "Fixed, works after the restart", "").line());
        same("with a line left to do it comes after the restart too", "now", comes(p, true, false, true, false, "8"));
        check("but does not ask for another one", !SetupWhen.Open.of(p).restarts("8"));
        SetupWhen.Open blind = new SetupWhen.Open(0, 2, "-1", true, "Fixed, works after the restart", "");
        check("a radio that never numbers its starts is not asked for ever", !blind.restarts("-1") && SetupWhen.Open.of(with(null, SetupWhen.OPEN, blind.line())).todo);
        for (Object junk : new Object[]{"x", 1}) same("junk under the names", "later", comes(new FakePrefs(java.util.Collections.singletonMap(SetupWhen.DONE, junk)), true, false, true, false));
    }

    // ---------- the two released versions, as they were ----------

    /** Written down here as the tags have it, and not to be changed: these are on people's radios. */
    private static final class Old {
        final String version;
        final Map<String, String> copy = new HashMap<String, String>(), here = new HashMap<String, String>();

        Old(String version) {
            this.version = version;
        }

        Old copy(String kind, String names) {
            for (String n : names.split(" ")) copy.put(n, kind);
            return this;
        }

        Old here(String kind, String names) {
            for (String n : names.split(" ")) here.put(n, kind);
            return this;
        }

        /** Every setting it has, each with a value of its own. */
        HashMap<String, Object> full() {
            HashMap<String, Object> m = new HashMap<String, Object>();
            TreeMap<String, String> l = new TreeMap<String, String>(copy);
            l.putAll(here);
            int n = 1;
            for (Map.Entry<String, String> e : l.entrySet()) {
                n++;
                String k = e.getValue();
                m.put(e.getKey(), k.equals("b") ? (Object) (n % 2 == 0) : k.equals("i") ? (Object) (n * 3) : k.equals("l") ? (Object) (1766600000000L + n)
                        : k.equals("f") ? (Object) (n + 0.1f) : (Object) ("text \"" + n + "\"\nof " + e.getKey() + " \u00e4\\"));
            }
            m.put("carYear", 2005);
            m.put("carColor", "infrared");
            m.put("carLine", "2005, 5.7 L LS6, supercharged");
            m.put("driver", 2);
            m.put("muteApps", "{\"com.example.chat\":\"Chat\"}");
            if (copy.containsKey("myGauges")) {
                m.put("myGauges", "rpm,speed,oil,fuel,range,life");
                m.put("myGaugesCount", 4);
                m.put("startTraction", AtStart.LEAVE);
                m.put("mapApp", 1);
                m.put("appsOrder", "com.example.radio/com.example.radio.Main\ncom.example.map/.Start\n");
            }
            return m;
        }

        /** Its own way to write the copy. */
        String save(Map<String, ?> prefs) throws JSONException {
            JSONObject all = new JSONObject();
            for (Map.Entry<String, ?> e : prefs.entrySet()) {
                Object v = e.getValue();
                String k = v instanceof Boolean ? "b" : v instanceof Integer ? "i" : v instanceof Long ? "l" : v instanceof Float ? "f" : "t";
                if (v == null || !k.equals(copy.get(e.getKey()))) continue;
                all.put(e.getKey(), new JSONObject().put(k, v instanceof Float ? Double.valueOf(((Float) v).doubleValue()) : v));
            }
            return new JSONObject().put("launcher", version).put("settings", all).toString();
        }

        /** Its own way to bring it back. */
        void restore(String file, Map<String, Object> prefs) throws JSONException {
            JSONObject all = new JSONObject(file).optJSONObject("settings");
            for (Iterator<String> i = all.keys(); i.hasNext(); ) {
                String k = i.next(), kind = copy.get(k);
                JSONObject one = all.optJSONObject(k);
                if (kind == null || one == null || !one.has(kind)) continue;
                if (kind.equals("b")) prefs.put(k, one.optBoolean("b"));
                else if (kind.equals("i")) prefs.put(k, one.optInt("i"));
                else if (kind.equals("l")) prefs.put(k, one.optLong("l"));
                else if (kind.equals("f")) prefs.put(k, (float) one.optDouble("f"));
                else if (one.getString("t").length() <= 20000) prefs.put(k, one.getString("t"));
            }
        }
    }

    private static final String SOUND = "s_balance s_fade s_field s_nav s_preset s_volume s_tone00 s_tone01 s_tone02 s_tone10 s_tone11 s_tone12 s_tone20 s_tone21 s_tone22";

    private static final Old V21 = new Old("2.1.0")
            .copy("b", "audioAwake boxPower metric notifyFavOnly notifyFollowSilent notifyHideDriving notifySound phoneNotify sending tripFed updateBeta s_auto s_chimes zlink mineA mineB")
            .copy("i", "carYear bg driver nightPct notifySecsIx " + SOUND)
            .copy("l", "notifyMuteUntil")
            .copy("f", "bestG fuelUsed tripA tripB c2_avgMph c2_fuelPct c2_mpgAvg")
            .copy("t", "carColor carLine hidden name1 name2 notifyApps notifyBlock notifyOff theme theme1 theme2 updateSkip")
            .here("b", "boxSeen demo displayOff headlampsOn homeGuard rightsGiven setupDone setupStarted wakeshow s_chimesDue")
            .here("i", "bootSeen wakeBoot")
            .here("l", "updateLater updateLooked wakeE wakeSlept wakeU")
            .here("t", "bgCache lastBoot leavingVersion previousVersion muteApps muteConvs pairCode pairKey phoneIp");

    private static final Old V22 = new Old("2.2.0")
            .copy("b", "appsMine startSweep audioAwake boxPower metric notifyFavOnly notifyFollowSilent notifyHideDriving notifySound phoneNotify sending tripFed updateBeta s_auto s_chimes zlink mineA mineB")
            .copy("i", "startTraction stayOnMin carYear bg driver mapApp myGaugesCount nightPct notifySecsIx " + SOUND)
            .copy("l", "notifyMuteUntil")
            .copy("f", "bestG fuelUsed tripA tripB c2_avgMph c2_fuelPct c2_mpgAvg")
            .copy("t", "appsOrder myGauges carColor carLine hidden name1 name2 notifyApps notifyBlock notifyOff theme theme1 theme2 updateSkip")
            .here("b", "boxSeen demo displayOff headlampsOn homeGuard rightsGiven setupDone setupStarted wakeshow startTractionAsk s_chimesDue")
            .here("i", "bootSeen wakeBoot startHad")
            .here("l", "updateLater updateLooked wakeE wakeSlept wakeU brakeCodesAt startVoltsAt")
            .here("f", "startVolts")
            .here("t", "bgCache lastBoot leavingVersion previousVersion muteApps muteConvs pairCode pairKey phoneIp brakeCodes");

    /** What Prefs does at the start. */
    static void start(FakePrefs p) {
        AllSettings.into(p.edit(), AllSettings.steps(p.getAll())).commit();
    }

    private static int lost(String what, Map<String, ?> want, Map<String, ?> got) {
        int n = 0;
        for (Map.Entry<String, ?> e : want.entrySet()) if (!e.getValue().equals(got.get(e.getKey()))) {
            n++;
            same(what + ": " + e.getKey(), e.getValue(), String.valueOf(got.get(e.getKey())));
        }
        return n;
    }

    /** The new version is put over the old one: the file is the same. */
    private static void update(Old v) {
        HashMap<String, Object> full = v.full();
        check(v.version + " to the brim: " + full.size(), full.size() == v.copy.size() + v.here.size() && full.size() > 60);
        FakePrefs p = new FakePrefs(full);
        start(p);
        same(v.version + ": nothing lost in the update", 0, lost(v.version + " updated", full, p.getAll()));
        same(v.version + ": it is written down what they are now", AllSettings.VERSION, p.getInt(AllSettings.AT, 0));
        int writes = p.writes;
        check(v.version + ": the next start has nothing to do", AllSettings.steps(p.getAll()).isEmpty());
        same("and writes nothing", writes, p.writes);
        // every one of them can be read as what it is
        for (Map.Entry<String, Object> e : full.entrySet()) check(v.version + ": known " + e.getKey(), AllSettings.find(e.getKey()) != null && AllSettings.find(e.getKey()).kind == AllSettings.kind(e.getValue()));
    }

    /** Saved with the old version, the radio changed or wiped, restored with the new one; and saved and restored with the new one. */
    private static void throughAFile(Old v) throws Exception {
        HashMap<String, Object> full = v.full(), want = new HashMap<String, Object>(full);
        want.keySet().retainAll(v.copy.keySet());
        FakePrefs p = new FakePrefs();
        start(p);
        AllSettings.into(p.edit(), AllSettings.back(v.save(full), p.getAll(), false)).commit();
        start(p);
        same(v.version + ": its own copy, all of it", 0, lost(v.version + " copy", want, p.getAll()));
        // whether "Everything off" needs its second tap is made new with every copy
        for (String n : v.here.keySet()) check(v.version + ": stays on its own radio: " + n, !p.contains(n) || (n.equals(Restored.ASK) && !p.getBoolean(n, true)));

        FakePrefs now = new FakePrefs(full);
        start(now);
        String file = AllSettings.copy(now.getAll(), "3.0.0", false);
        now.m.put(Feedback.NAME, "of _replyName ");
        file = AllSettings.copy(now.getAll(), "3.0.0", false);
        for (String n : new String[]{"pairKey", "pairCode", "phoneIp", "muteConvs", "_replyName"}) check("not in the file: " + n, !file.contains("\"" + n + "\"") && !file.contains("of " + n + " "));
        FakePrefs fresh = new FakePrefs();
        start(fresh);
        AllSettings.into(fresh.edit(), AllSettings.back(file, fresh.getAll(), false)).commit();
        start(fresh);
        same(v.version + " updated, then through a copy", 0, lost(v.version + " new copy", want, fresh.getAll()));
        same("which apps are muted is in it too", full.get("muteApps"), fresh.m.get("muteApps"));
    }

    /** "Go back a version": the old launcher finds all of its own, also in a copy the new one made; and forward again nothing of the new is gone. */
    private static void back(Old v) throws Exception {
        HashMap<String, Object> full = v.full(), want = new HashMap<String, Object>(full);
        FakePrefs p = new FakePrefs(full);
        start(p);
        HashMap<String, Object> mine = brim(p);
        same(v.version + ": the old one finds its own", 0, lost(v.version + " back", want, p.getAll()));
        // it reads the file the new one made
        want.keySet().retainAll(v.copy.keySet());
        HashMap<String, Object> old = new HashMap<String, Object>();
        String file = AllSettings.copy(p.getAll(), "3.0.0", false);
        check("the old one takes no longer file: " + file.length(), file.getBytes("UTF-8").length < 1000000);
        v.restore(file, old);
        same(v.version + ": the old one reads the new one's copy", 0, lost(v.version + " restore", want, old));
        // it goes on for a while, changes something of its own, and then the update comes again
        p.edit().putInt("nightPct", 33).putString("name1", "Somebody else").apply();
        start(p);
        same("changed there, and kept", "33 Somebody else", p.getInt("nightPct", 0) + " " + p.getString("name1", ""));
        same(v.version + ": and forward again", 0, lost(v.version + " forward", mine, p.getAll()));
        // saved with the old version, then restored with the new one: what is not in the file stays as it is
        AllSettings.into(p.edit(), AllSettings.back(v.save(full), p.getAll(), false)).commit();
        start(p);
        same(v.version + ": an old copy takes nothing away", 0, lost(v.version + " old copy", mine, p.getAll()));
    }

    /** Everything the new version can hold, filled. Returns what was put there. */
    static HashMap<String, Object> brim(FakePrefs p) {
        HashMap<String, Object> was = new HashMap<String, Object>(p.m);
        GaugePages g = new GaugePages(p.getString(GaugePages.KEY, ""));
        GaugePages.Page a = g.add("Track day", "track", "rpm", "oil", "22114E", "trans"), b = g.add("Sunday", "tour", "speed");
        a.places.get(1).style("BAR");
        a.places.get(1).limits(new Limits.Range(10, 25, 75, Double.NaN, ""));
        g.move(b, 0);
        AllSettings.into(p.edit(), g.changes(p.getAll())).commit();
        Limits.load(p);
        Limits.own(p, Limits.COOLANT, new Limits.Range(Double.NaN, Double.NaN, 230, 240, ""));
        Limits.own(p, "221154", new Limits.Range(Double.NaN, Double.NaN, 280, 300, ""));
        TrackSet.load(p);
        TrackSet.rpm(p, 3);
        TrackSet.style(p, ShiftLight.RING);
        TrackSet.color(p, 4);
        TrackSet.warm(p, false);
        TrackSet.look(p, Trouble.CARD);
        WarmUp.load(p);
        for (int i = 0; i < 3; i++) WarmUp.step(p, i, i + 1);
        p.edit().putString(Reads.PICKED, "10.rpm 10.coolant").apply();
        Setups.Fans f = new Setups.Fans();
        f.speed = Setups.Fans.LOW;
        f.minutes = 7;
        f.save(p);
        wideband(p, Wideband.OWN, 0, 10, 5, 20);
        Setups.keep(p, "Headlamp delay", "000000002000", "2026-12-20");
        Setups.keep(p, new String[]{"0A1B2C", "0A1B2D", "0A1B2E", "0A1B2F"}, "2026-12-21", 1234.5);
        ThisCar.load(p);
        ServiceLog.load(p);
        ServiceLog.every(ServiceLog.item(ServiceLog.REAR), 30000, 24);
        ServiceLog.Item own = ServiceLog.add("Supercharger oil", 0, 12);
        ServiceLog.done(own, "2026-12-20", 1234, "4 oz", "12345", "$20");
        ServiceLog.done(ServiceLog.item(ServiceLog.PLUGS), "2026-12-21", 1240, "", "", "");
        p.edit().putInt("weatherAlerts", 1).apply();
        Feedback.name(p, "Sam Sample");
        HashMap<String, Object> mine = new HashMap<String, Object>();
        for (Map.Entry<String, Object> e : p.m.entrySet()) if (!e.getValue().equals(was.get(e.getKey()))) mine.put(e.getKey(), e.getValue());
        return mine;
    }

    /** The way its page writes it: which gauge, and for "My own" two points of its scale. */
    private static void wideband(FakePrefs p, String gauge, double... points) {
        JSONObject o = WidebandSet.read(p);
        Lines.put(o, "gauge", gauge);
        for (int i = 0; i < points.length; i++) Lines.put(o, "p" + (i + 1), points[i]);
        WidebandSet.write(p, o);
    }

    private static double ratio(FakePrefs p, double volts) {
        return WidebandSet.afr((Wideband.Gauge) WidebandSet.gauge(p)[0], volts);
    }

    // ---------- gauge pages ----------

    private static String said(GaugePages g) {
        StringBuilder b = new StringBuilder();
        for (GaugePages.Page p : g.pages()) {
            b.append(b.length() == 0 ? "" : " / ").append(p.name()).append(':');
            for (GaugePages.Place x : p.places) b.append(' ').append(x.value().isEmpty() ? "-" : x.value());
        }
        return b.toString();
    }

    private static void pages() {
        FakePrefs p = new FakePrefs();
        start(p);
        check("nobody had a page: none is made up", !p.contains(GaugePages.KEY));
        p.edit().putString("myGauges", "rpm,speed,oil,fuel,range,life").putInt("myGaugesCount", 4).apply();
        start(p);
        GaugePages g = new GaugePages(p.getString(GaugePages.KEY, ""));
        same("the page of 2.2.0", "My gauges: rpm speed oil fuel", said(g));
        GaugePages.Page a = g.add("Track", "track", "rpm", "oil"), b = g.add("  A name that is far too long for any page\n", "", "batt");
        same("a name has its length", GaugePages.NAME, b.name().length());
        a.places.get(0).style("BAR");
        a.places.get(0).limits(new Limits.Range(Double.NaN, Double.NaN, 6000, 6400, ""));
        g.move(a, 0);
        g = new GaugePages(g.save());
        same("order, places", "Track: rpm oil / My gauges: rpm speed oil fuel / " + b.name() + ": batt", said(g));
        same("look, gauge", "track BAR", g.pages().get(0).look() + " " + g.pages().get(0).places.get(0).style());
        GaugePages.Place x = g.pages().get(0).places.get(0);
        same("its own limits", "0 1 2", x.limits().level(5999) + " " + x.limits().level(6001) + " " + x.limits().level(6401));
        check("and only its own", g.pages().get(0).places.get(1).limits() == null);
        x.value("speed");
        check("another value starts as it comes", x.style().isEmpty() && x.limits() == null);
        g.remove(g.pages().get(0));
        same("away with one", 2, new GaugePages(g.save()).pages().size());
        // an id is never used for two
        same("a new one", 3, new GaugePages(g.save() + "\n" + g.save()).find("own2") == null ? 0 : g.add("x", "") == null ? 0 : g.pages().size());

        // the launcher's own pages
        GaugePages.Page daily = new GaugePages.Page("daily", "Daily", "tour", "cool", "oil"), sport = new GaugePages.Page("sport", "Sport", "sport", "rpm", "oil");
        g = new GaugePages("");
        g.readyMade(Arrays.asList(daily, sport));
        same("as they come", "Daily: cool oil / Sport: rpm oil", said(g));
        g.remove(g.find("sport"));
        GaugePages.Page d = g.find("daily");
        d.places.get(0).value("batt");
        d.touch();
        g = new GaugePages(g.save());
        // the next version has other ideas, and a new page
        g.readyMade(Arrays.asList(new GaugePages.Page("daily", "Daily", "tour", "cool", "oil", "fuel"), new GaugePages.Page("sport", "Sport", "sport", "speed"), new GaugePages.Page("warm", "Warm-up", "", "oil")));
        same("changed stays changed, away stays away, new comes", "Daily: batt oil / Warm-up: oil", said(g));
        g.back(daily);
        same("back to normal", "Daily: cool oil / Warm-up: oil", said(g));
        check("many pages, but not endless", many(new GaugePages("")) == GaugePages.MOST_PAGES);
    }

    private static int many(GaugePages g) {
        while (g.add("p", "") != null) ;
        return g.pages().size();
    }

    /** Back to 2.2.0, something changed there, and forward again. */
    private static void pagesBackAndForth() {
        FakePrefs p = new FakePrefs();
        p.edit().putString("myGauges", "oil,cool,intake,batt,side,fuel").putInt("myGaugesCount", 6).apply();
        start(p);
        GaugePages g = new GaugePages(p.getString(GaugePages.KEY, ""));
        g.add("Track", "track", "rpm");
        g.find(GaugePages.MINE).places.get(1).value("22114E");
        g.find(GaugePages.MINE).places.get(0).style("BAR");
        AllSettings.into(p.edit(), g.changes(p.getAll())).commit();
        start(p);
        same("nothing was changed there", "My gauges: oil 22114E intake batt side fuel / Track: rpm", said(new GaugePages(p.getString(GaugePages.KEY, ""))));
        // 2.2.0 shows what it knows, and the owner changes one place there
        MyGauges.What[] w = MyGauges.picks(p.getString("myGauges", ""));
        check("the old one can show it", w.length == 6 && w[0] == MyGauges.What.OIL && w[2] == MyGauges.What.INTAKE);
        w[5] = MyGauges.What.SPEED;
        p.edit().putString("myGauges", MyGauges.save(w)).apply();
        start(p);
        g = new GaugePages(p.getString(GaugePages.KEY, ""));
        same("only that place is another one", "My gauges: oil 22114E intake batt side speed / Track: rpm", said(g));
        same("and the gauge next to it is as it was", "BAR", g.find(GaugePages.MINE).places.get(0).style());
        p.edit().putInt("myGaugesCount", 4).apply();
        start(p);
        same("made smaller there", "My gauges: oil 22114E intake batt / Track: rpm", said(new GaugePages(p.getString(GaugePages.KEY, ""))));
        check("settled", AllSettings.steps(p.getAll()).isEmpty());
        // an old copy that comes back is the same as going back
        AllSettings.into(p.edit(), AllSettings.back("{\"launcher\":\"2.2.0\",\"settings\":{\"myGauges\":{\"t\":\"life,cool,intake,batt,side,speed\"},\"myGaugesCount\":{\"i\":4}}}", p.getAll(), false)).commit();
        start(p);
        same("one place from the old copy", "My gauges: life 22114E intake batt / Track: rpm", said(new GaugePages(p.getString(GaugePages.KEY, ""))));
        // away with the page, and it stays away until somebody changes it in the old version
        g = new GaugePages(p.getString(GaugePages.KEY, ""));
        g.remove(g.find(GaugePages.MINE));
        AllSettings.into(p.edit(), g.changes(p.getAll())).commit();
        start(p);
        same("away", "Track: rpm", said(new GaugePages(p.getString(GaugePages.KEY, ""))));
    }

    // ---------- damaged, newer, junk ----------

    private static void damaged() {
        FakePrefs p = new FakePrefs(V22.full());
        // four of the wrong kind: each would stop the launcher where it is read
        p.m.put("carYear", "2005");
        p.m.put("name1", 7);
        p.m.put("tripA", 12);
        p.m.put("nightPct", 60L);
        start(p);
        check("the unreadable ones are gone", !p.contains("carYear") && !p.contains("name1"));
        same("the ones that can be read another way are not", "12.0 60", p.getFloat("tripA", 0) + " " + p.getInt("nightPct", 0));
        HashMap<String, Object> rest = V22.full();
        rest.keySet().removeAll(Arrays.asList("carYear", "name1", "tripA", "nightPct"));
        same("and nobody else is", 0, lost("damaged", rest, p.getAll()));

        // one line of three, one place of four
        String s = "{\"id\":\"own1\",\"name\":\"A\",\"places\":[{\"v\":\"oil\"},17,{\"v\":\"rpm\"}]}\n{\"id\":\"own2\",\"na\n{\"id\":\"own3\",\"name\":\"C\",\"places\":[]}";
        GaugePages g = new GaugePages(s);
        same("the others", "A: oil - rpm / C:", said(g));
        check("the broken line is kept as it is", g.save().contains("{\"id\":\"own2\",\"na\n"));
        g.move(g.pages().get(1), 0);
        same("also when they change places", "C: / A: oil - rpm", said(new GaugePages(g.save())));
        for (String junk : new String[]{"", "\n\n", "x", "[]", "{}", "{\"id\":5}", "null", "{\"id\":\"a\",\"places\":{\"v\":1}}"}) new GaugePages(junk).pages();

        p = new FakePrefs();
        p.edit().putString("limits", "junk\n{\"v\":\"cool\",\"own\":true,\"yh\":230}\n{\"v\":\"batt\",\"own\":true,\"yl\":\"x\"}").apply();
        Limits.load(p);
        same("a limit next to a broken one", 1, Limits.level(Limits.COOLANT, 231, 0));
        same("one that is no number is none", 0, Limits.level(Limits.BATTERY, 5, 0));
        Limits.own(p, Limits.FUEL, new Limits.Range(Double.NaN, 25, Double.NaN, Double.NaN, ""));
        check("the junk is still there: nobody knows what it was", p.getString("limits", "").contains("junk"));
        for (Object bad : new Object[]{"x", "{\"gauge\":5}", "{\"gauge\":\"one of a newer version\"}"}) {
            p.m.put("wideband", bad);
            check("half a wideband shows no number: " + bad, Double.isNaN(ratio(p, 3)));
        }
        p.m.put("shiftRpm", 99999);
        p.m.put("shiftColor", 0x00ffffff);
        p.m.put("fanMinutes", -4);
        TrackSet.load(p);
        same("out of its range is as it comes", "6200 10 0", ShiftLight.at + " " + Setups.Fans.read(p).minutes + " " + ShiftLight.col);
    }

    /** What a newer version wrote: this one doesn't know it, keeps it, and hands it on. */
    private static void newer() throws Exception {
        FakePrefs p = new FakePrefs(V22.full());
        start(p);
        p.m.put(AllSettings.AT, 7);
        p.m.put("hologram", "on the hood");
        p.m.put("hologramSize", 12);
        p.m.put("_hologramKey", "secret");
        GaugePages g = new GaugePages("{\"id\":\"own1\",\"name\":\"A\",\"glow\":3,\"places\":[{\"v\":\"oil\",\"spin\":true}]}\n{\"swarm\":[1,2]}");
        g.pages().get(0).name("B");
        AllSettings.into(p.edit(), g.changes(p.getAll())).commit();
        start(p);
        same("still there", "on the hood 12 secret 7", p.m.get("hologram") + " " + p.m.get("hologramSize") + " " + p.m.get("_hologramKey") + " " + p.m.get(AllSettings.AT));
        String s = p.getString(GaugePages.KEY, "");
        check("also inside a page, a place, and in a line of its own: " + s, s.contains("\"glow\":3") && s.contains("\"spin\":true") && s.contains("swarm") && s.contains("\"B\""));
        String file = AllSettings.copy(p.getAll(), "3.0.0", false);
        check("in the copy", file.contains("hologramSize"));
        check("but not what belongs to that radio alone", !file.contains("secret"));
        // the copy comes to a radio with this version: put aside, not used
        FakePrefs q = new FakePrefs();
        start(q);
        AllSettings.into(q.edit(), AllSettings.back(file, q.getAll(), false)).commit();
        check("not taken for a setting of ours", !q.contains("hologram") && q.getString(AllSettings.LATER, "").contains("on the hood"));
        start(q);
        check("still put aside", q.getString(AllSettings.LATER, "").contains("on the hood"));
        String again = AllSettings.copy(q.getAll(), "3.0.0", false);
        check("and in the next copy too", again.contains("on the hood"));
        AllSettings.into(q.edit(), AllSettings.back(AllSettings.copy(new HashMap<String, Object>(), "3.0.0", false).replace("{}", "{\"metric\":{\"b\":true}}"), q.getAll(), false)).commit();
        check("another copy does not push it out", q.getString(AllSettings.LATER, "").contains("on the hood"));
        // the newer version was here itself before the owner went back: its setting is in use, and the copy has another value for it
        FakePrefs was = new FakePrefs();
        start(was);
        was.m.put("hologram", "under the hood");
        was.m.put("_hologramKey", "mine");
        AllSettings.into(was.edit(), AllSettings.back(file.replace("\"hologramSize\"", "\"_hologramKey\""), was.getAll(), false)).commit();
        same("the one from the copy counts, and nobody else's key comes in", "on the hood mine", was.m.get("hologram") + " " + was.m.get("_hologramKey"));
        check("also in the next copy", AllSettings.copy(was.getAll(), "3.0.0", false).contains("on the hood"));
        // the day this version knows it: played with one it knows already
        q.m.put(AllSettings.LATER, "{\"shiftRpm\":{\"i\":6100},\"fanMinutes\":{\"t\":\"x\"},\"pairKey\":{\"t\":\"stolen\"},\"hologram\":{\"t\":\"y\"},\"metric\":{\"b\":false}}");
        q.m.put("metric", true);
        start(q);
        same("taken in", 6100, q.getInt("shiftRpm", 0));
        check("not as something else, and never the line to the phone", !q.contains("fanMinutes") && !q.contains("pairKey"));
        check("what was set here since then counts", q.getBoolean("metric", false));
        same("the rest waits on", "{\"hologram\":{\"t\":\"y\"}}", q.getString(AllSettings.LATER, ""));
    }

    /** The file is damaged after a power cut: Android starts with nothing. */
    private static void secondCopy() throws Exception {
        FakePrefs p = new FakePrefs(V22.full());
        start(p);
        brim(p);
        p.m.put("hologram", "of a newer version");
        p.m.put("_own", "too");
        p.m.put("startTraction", AtStart.EVERYTHING_OFF);
        String second = AllSettings.copy(p.getAll(), "3.0.0", true);
        FakePrefs q = new FakePrefs();
        AllSettings.into(q.edit(), AllSettings.back(second, q.getAll(), true)).commit();
        same("all of it, also what stays on this radio", 0, lost("second copy", p.getAll(), q.getAll()));
        same("and nothing else", p.m.size(), q.m.size());
        for (int cut : new int[]{0, 1, second.length() / 2, second.length() - 1}) check("half of it is none", AllSettings.back(second.substring(0, cut), q.getAll(), true) == null);
    }

    /** Any app can write that file. */
    private static void junk() {
        FakePrefs p = new FakePrefs();
        for (String s : new String[]{"", "x", "[]", "{}", "{\"settings\":5}", "{\"settings\":{}}", "{\"settings\":{\"metric\":5}}", "{\"settings\":{\"metric\":{\"i\":5}}}", "\u0000\u0001", "{\"settings\":{\"a b\":{\"t\":\"x\"}}}"})
            check("no copy: " + s, AllSettings.back(s, p.getAll(), false) == null);
        Map<String, Object> m = AllSettings.back("{\"settings\":{\"metric\":{\"b\":true},\"carYear\":{\"i\":\"2006\"},\"pairKey\":{\"t\":\"x\"},\"setupDone\":{\"b\":true},\"tripA\":{\"f\":1e400},\"carLine\":null,"
                + "\"startTraction\":{\"i\":" + AtStart.EVERYTHING_OFF + "}}}", p.getAll(), false);
        same("only what is right", "{metric=true, startTractionAsk=true, startTraction=" + AtStart.LEAVE + "}", String.valueOf(m));
        StringBuilder b = new StringBuilder();
        for (int i = 0; i < AllSettings.LONGEST + 1; i++) b.append('x');
        check("too long", AllSettings.back("{\"settings\":{\"carLine\":{\"t\":\"" + b + "\"}}}", p.getAll(), false) == null);
        List<String> names = new ArrayList<String>();
        for (AllSettings.One o : AllSettings.all()) {
            check(o.name + " is written like a name", o.name.matches("[A-Za-z0-9_]{1,40}"));
            names.add(o.name);
        }
        check("the add-on's own are in it", names.contains("mineA") && AllSettings.find("mineB").copy);
    }

    // ---------- what is kept for the car ----------

    private static void setups() {
        FakePrefs p = new FakePrefs();
        TrackSet.load(p);
        check("nothing set: as it comes", TrackSet.normal());
        check("no wideband, no number", Double.isNaN(ratio(p, 3)));
        brim(p);
        TrackSet.load(new FakePrefs());
        WarmUp.load(new FakePrefs());
        check("another car", TrackSet.normal() && WarmUp.normal());
        TrackSet.load(p);
        WarmUp.load(p);
        same("shift light", "6500 2 4 false 1", ShiftLight.at + " " + ShiftLight.style + " " + ShiftLight.col + " " + ShiftLight.warm + " " + TrackSet.look);
        same("from where it is warm", "165 180 125", WarmUp.mark(0) + " " + WarmUp.mark(1) + " " + WarmUp.mark(2));
        same("picked for Watch", 2, Reads.picked(Book.of(2006), p.getString(Reads.PICKED, "")).size());
        same("fans", "1 7", Setups.Fans.read(p).speed + " " + Setups.Fans.read(p).minutes);
        same("a line of his own", 16.0, ratio(p, 3));
        wideband(p, Wideband.ALL[0].id);
        check("the AEM in plain air: " + ratio(p, 4.49), Math.abs(ratio(p, 4.49) - 17.98) < 0.01);
        check("not ready yet", Double.isNaN(ratio(p, 0.22)) && Double.isNaN(ratio(p, Double.NaN)));
        TrackSet.load(new FakePrefs());
        WarmUp.load(new FakePrefs());

        Setups.keep(p, "Headlamp delay", "000000004000", "2026-12-24");
        check("bits that are none are not kept", !Setups.keep(p, "Horn", "2", "2026-12-24") && !Setups.keep(p, "Horn", "", "2026-12-24") && !Setups.keep(p, "Horn", "6c 40", "2026-12-24"));
        same("how it was the first time stays", "000000002000", Setups.before(p).get(0).bits);
        same("one of each", 1, Setups.before(p).size());
        check("no whole set of sensors, no change", !Setups.keep(p, new String[]{"0A1B2C", "", "0A1B2E", "0A1B2F"}, "2026-12-24", 1) && !Setups.keep(p, new String[]{"0A1B2C", "zz", "0A1B2E", "0A1B2F"}, "2026-12-24", 1));
        check("the same four are not kept twice", Setups.keep(p, new String[]{"0A1B2C", "0A1B2D", "0A1B2E", "0A1B2F"}, "2026-12-25", 1300) && Setups.tires(p).size() == 1);
        check("four others are", Setups.keep(p, new String[]{"0A1B2D", "0A1B2C", "0A1B2E", "0A1B2F"}, "2026-12-25", Double.NaN) && Setups.tires(p).size() == 2);
        same("the oldest first", "2026-12-21 1234.5 false", Setups.tires(p).get(0).day + " " + Setups.tires(p).get(0).miles + " " + Setups.tires(p).get(0).fromFile);
        check("miles nobody knew", Double.isNaN(Setups.tires(p).get(1).miles));
    }

    /** A copy from before must not take away what was written since. */
    private static void joined() throws Exception {
        FakePrefs p = new FakePrefs();
        Setups.keep(p, "A", "01", "2026-12-01");
        String file = AllSettings.copy(p.getAll(), "3.0.0", false);
        Setups.keep(p, "B", "02", "2026-12-10");
        AllSettings.into(p.edit(), AllSettings.back(file, p.getAll(), false)).commit();
        same("both", 2, Setups.before(p).size());
        // the service log: written on, then an older copy comes back
        FakePrefs s = new FakePrefs();
        ServiceLog.load(s);
        ServiceLog.done(ServiceLog.item(ServiceLog.PLUGS), "2026-12-01", 100, "first", "", "");
        String log = AllSettings.copy(s.getAll(), "3.0.0", false);
        ServiceLog.remove(ServiceLog.entries().get(0));
        ServiceLog.done(ServiceLog.item(ServiceLog.PLUGS), "2026-12-20", 200, "second", "", "");
        for (int i = 0; i < 2; i++) AllSettings.into(s.edit(), AllSettings.back(log, s.getAll(), false)).commit();
        ServiceLog.load(s);
        same("both entries, once each", "second first 2", ServiceLog.entries().get(0).note() + " " + ServiceLog.entries().get(1).note() + " " + ServiceLog.entries().size());
        // the launcher was wiped, and has touched the option again before the copy came back
        FakePrefs q = new FakePrefs();
        Setups.keep(q, "A", "09", "2026-12-20");
        AllSettings.into(q.edit(), AllSettings.back(file, q.getAll(), false)).commit();
        same("what this radio has seen itself first, and what the file says after it, with its mark", "09 false, 01 true", said(Setups.before(q)));
        q = new FakePrefs();
        AllSettings.into(q.edit(), AllSettings.back(file, q.getAll(), false)).commit();
        check("also on an empty radio", Setups.before(q).size() == 1 && Setups.before(q).get(0).fromFile);
        // the file may be from another car: before the first change on this one it is written down how this one was
        check("kept", Setups.keep(q, "A", "09", "2026-12-20"));
        same("both", "09 false, 01 true", said(Setups.before(q)));
        AllSettings.into(q.edit(), AllSettings.back(file, q.getAll(), false)).commit();
        same("the same file once more changes nothing", "09 false, 01 true", said(Setups.before(q)));
        // an earlier date does not help a line nobody can use
        String bad = "{\"settings\":{\"carBefore\":{\"t\":\"{\\\"option\\\":\\\"A\\\",\\\"bits\\\":\\\"x\\\",\\\"day\\\":\\\"0\\\"}\"}}}";
        AllSettings.into(q.edit(), AllSettings.back(bad, q.getAll(), false)).commit();
        same("junk replaces nothing and does not come in", "09 false, 01 true", said(Setups.before(q)));
        check("and is not even kept", !q.getString(Setups.BEFORE, "").contains("\"x\""));
    }

    private static String said(List<Setups.Before> l) {
        StringBuilder b = new StringBuilder();
        for (Setups.Before x : l) b.append(b.length() == 0 ? "" : ", ").append(x.bits).append(' ').append(x.fromFile);
        return b.toString();
    }

    /** The storage is full: how the car was must not look saved when it is not, because then the car gets changed. */
    private static void fullStorage() {
        FakePrefs p = new FakePrefs();
        Setups.keep(p, "B", "02", "2026-12-01");
        String[] ids = {"0A1B2C", "0A1B2D", "0A1B2E", "0A1B2F"};
        p.full = true;
        for (int i = 0; i < 3; i++) check("not saved, also not at another try", !Setups.keep(p, "A", "01", "2026-12-01") && !Setups.keep(p, ids, "2026-12-01", 5));
        same("what was there is still there", "02 false", said(Setups.before(p.afterStart())));
        p.full = false;
        check("room again", Setups.keep(p, "A", "01", "2026-12-01") && Setups.keep(p, ids, "2026-12-01", 5));
        check("and there after the next start", Setups.before(p.afterStart()).size() == 2 && Setups.tires(p.afterStart()).size() == 1);
    }

    /** Two lists that fit each for itself, and not together: nothing comes back, and nothing is lost quietly. */
    private static void tooLong() throws Exception {
        StringBuilder a = new StringBuilder(), b = new StringBuilder(), c = new StringBuilder(), d = new StringBuilder();
        for (int i = 0; i < 2500; i++) {
            for (int k = 0; k < 2; k++) {
                (k == 0 ? a : b).append("{\"t\":\"done\",\"id\":\"").append(k).append('x').append(i).append("\",\"item\":\"plugs\",\"note\":\"a word about it that takes a little room, and some more of them, so it gets long\"}\n");
                (k == 0 ? c : d).append("{\"option\":\"").append(k).append('x').append(i).append("\",\"bits\":\"01\",\"day\":\"2026-12-01\",\"more\":\"a word about it that takes a little room, and some more of them, so it gets long\"}\n");
            }
        }
        for (String[] two : new String[][]{{ServiceLog.KEY, a.toString(), b.toString()}, {Setups.BEFORE, c.toString(), d.toString()}}) {
            check("each fits: " + two[1].length(), two[1].length() < AllSettings.LONGEST_LIST && two[1].length() * 2 > AllSettings.LONGEST_LIST);
            HashMap<String, Object> here = new HashMap<String, Object>(), there = new HashMap<String, Object>();
            here.put(two[0], two[1]);
            there.put(two[0], two[2]);
            String file = AllSettings.copy(there, "3.0.0", false);
            boolean said = false;
            try {
                AllSettings.back(file, "", here);
            } catch (AllSettings.TooLong e) {
                said = true;
            }
            check("he is told: " + two[0], said);
            HashMap<String, Object> small = new HashMap<String, Object>();
            small.put("metric", true);
            check("a second file that is too long stops nobody who doesn't need it: " + two[0], AllSettings.back(AllSettings.copy(small, "3.0.0", false), file, here).size() == 1);
            check("alone it comes back: " + two[0], AllSettings.back(file, "", new HashMap<String, Object>()).containsKey(two[0]));
        }
    }

    /** "Go back a version", a copy saved there, and forward again: the older one has written over the copy, without what it doesn't know. */
    private static void copyOfTheOlder() throws Exception {
        for (Old v : new Old[]{V21, V22}) {
            FakePrefs p = new FakePrefs(v.full());
            start(p);
            HashMap<String, Object> mine = brim(p);
            mine.keySet().remove(Feedback.NAME);
            mine.keySet().remove(AllSettings.AT);
            String second = AllSettings.copy(p.getAll(), "3.0.0", false);
            p.edit().putInt("nightPct", 44).apply();
            String first = v.save(p.getAll());
            check(v.version + " leaves out what it doesn't know", !first.contains("Supercharger"));
            // the launcher was taken off the radio, and both files are there
            FakePrefs q = new FakePrefs();
            start(q);
            AllSettings.into(q.edit(), AllSettings.back(first, second, q.getAll())).commit();
            start(q);
            for (String n : new String[]{"nightPct"}) mine.remove(n);
            same(v.version + ": all of the new ones are back", 0, lost(v.version + " and the second file", without(mine, "tireSensors", "carBefore"), q.getAll()));
            check("those with their mark", Setups.before(q).get(0).fromFile && Setups.tires(q).size() == 1);
            same("and what was set in the older one counts", 44, q.getInt("nightPct", 0));
            // where something is set here, it stays
            q = new FakePrefs();
            q.m.put(AllSettings.AT, 3);
            q.m.put("shiftRpm", 6000);
            AllSettings.into(q.edit(), AllSettings.back(first, second, q.getAll())).commit();
            same("set here since then", 6000, q.getInt("shiftRpm", 0));
            // what the older one knows and does not have was taken away there
            HashMap<String, Object> less = new HashMap<String, Object>(p.getAll());
            less.remove("carColor");
            check("taken away in the older one", !AllSettings.back(v.save(less), second, new HashMap<String, Object>()).containsKey("carColor"));
        }
        // a copy this version has made is whole by itself
        FakePrefs p = new FakePrefs(V22.full());
        start(p);
        String without = AllSettings.copy(p.getAll(), "3.0.0", false);
        brim(p);
        check("nothing from the second file", !AllSettings.back(without, AllSettings.copy(p.getAll(), "3.0.0", false), new HashMap<String, Object>()).containsKey("limits"));
        check("no second file, or half of one", AllSettings.back(V22.save(V22.full()), "", new HashMap<String, Object>()) != null && AllSettings.back(V22.save(V22.full()), "{\"sett", new HashMap<String, Object>()) != null);
        check("the first one is none: nothing", AllSettings.back("x", AllSettings.copy(p.getAll(), "3.0.0", false), new HashMap<String, Object>()) == null);
    }

    private static HashMap<String, Object> without(HashMap<String, Object> all, String... names) {
        HashMap<String, Object> m = new HashMap<String, Object>(all);
        m.keySet().removeAll(Arrays.asList(names));
        return m;
    }

    /** Thousands of brackets in a row: Android's reader calls itself for each, and an error like that ends the launcher. */
    private static void deep() throws Exception {
        StringBuilder b = new StringBuilder();
        for (int i = 0; i < 100000; i++) b.append("{\"a\":");
        for (String s : new String[]{b.toString(), "{\"settings\":{\"metric\":{\"b\":true}},\"x\":" + b, "{\"settings\":{\"metric\":{\"b\":true}},'\"':" + b, "{/*\"*/\"x\":" + b}) {
            try {
                check("no copy", AllSettings.back(s, new HashMap<String, Object>(), false) == null);
                FakePrefs p = new FakePrefs();
                p.m.put(AllSettings.LATER, s);
                p.m.put(ServiceLog.KEY, s);
                start(p);
                ServiceLog.load(p);
                AllSettings.copy(p.getAll(), "3.0.0", false);
            } catch (StackOverflowError e) {
                check("it does not fall over", false);
            }
        }
        // Android's own reader takes more than others do, and behind these the brackets would not be counted
        for (String s : new String[]{"{'a':1}", "{/**/\"a\":1}", "{#\n\"a\":1}"}) {
            String no = "";
            try {
                Lines.object(s);
            } catch (org.json.JSONException e) {
                no = e.getMessage();
            }
            same("other quotes and remarks: " + s, "not plain", no);
        }
        // brackets inside a text are only letters
        FakePrefs p = new FakePrefs();
        ServiceLog.load(p);
        StringBuilder many = new StringBuilder("it's / # \\\" ");
        for (int i = 0; i < 100; i++) many.append(i % 2 == 0 ? '[' : '{');
        ServiceLog.done(ServiceLog.item(ServiceLog.PLUGS), "2026-12-01", 100, many.toString(), "", "");
        ServiceLog.load(p.afterStart());
        same("also a hundred of them", many.toString(), ServiceLog.entries().get(0).note());
        ServiceLog.load(new FakePrefs());
    }

    // ---------- what the car counts has a file of its own ----------

    private static final long HOUR = 3600000L;

    /** The launcher starts with these two files. */
    private static void startWith(FakePrefs settings, FakePrefs small) {
        start(settings);
        Counters.load(settings, small);
        Trip.load();
        Miles.load(small);
    }

    /** An hour on the road, as CarLink passes it on: every five seconds the way, and the odometer about every hundred meters. */
    private static void drive(double from, int minutes) {
        for (int s = 0; s < minutes * 60; s++) {
            android.os.SystemClock.now += 1000;
            if (s % 5 == 4) Trip.add(5 / 60f, 0.004f);
            if (s % 4 == 3) {
                long v = Math.round((from + (s + 1) / 60.0) * 1.609344 * 64);
                Miles.heard(new int[]{0xC8, 0x7B, 0x60, 0x01, (int) (v >> 24 & 255), (int) (v >> 16 & 255), (int) (v >> 8 & 255), (int) (v & 255)});
            }
            if (s % 60 == 0) {
                Counters.put(Counters.FUEL_LEFT, 80f - s / 600f);
                Counters.look();
            }
        }
    }

    private static String trips() {
        return Math.round(Trip.tripA) + " " + Math.round(Trip.tripB) + " " + Math.round(Miles.last());
    }

    private static void counters() throws Exception {
        for (Old v : new Old[]{V21, V22}) {
            // the update: what was in the settings comes over, once
            HashMap<String, Object> full = v.full();
            full.put("tripA", 100f);
            full.put("tripB", 2000f);
            full.put("tripFed", true);
            FakePrefs p = new FakePrefs(full), small = new FakePrefs();
            startWith(p, small);
            same(v.version + ": the trips are there", "100 2000", trips().substring(0, 8));
            check(v.version + ": and what the car says seldom", Counters.number(Counters.MPG) == p.getFloat("c2_mpgAvg", 0f) && Trip.fuelUsed == p.getFloat("fuelUsed", 0f) && Trip.fed);

            // the road
            int writes = p.writes, own = small.writes;
            drive(50000, 60);
            same("an hour on the road writes nothing into the settings", writes, p.writes);
            check("and every ten seconds into the small file: " + (small.writes - own), small.writes - own <= 360 && small.writes - own >= 350);
            same("an hour on", "160 2060 50060", trips());
            Counters.settle();
            // the radio loses its power without a word
            FakePrefs q = new FakePrefs(p.m), r = new FakePrefs(small.m);
            startWith(q, r);
            same("nothing is lost without the key-off", "160 2060 50060", trips());
            // one of the two files is damaged
            startWith(new FakePrefs(), r);
            same("without the settings", "160 2060 50060", trips());
            startWith(p, small);

            // the key goes off
            writes = p.writes;
            Counters.toSettings(false);
            same("the key goes off: into the settings, once", writes + 1, p.writes);
            Counters.toSettings(false);
            same("and not again", writes + 1, p.writes);
            startWith(p, new FakePrefs());
            same("without the small file", "160 2060 50060", trips());
            startWith(p, small);

            // "Go back": the older version finds them where it looks, and goes on with them
            drive(50060, 10);
            Counters.toSettings(true);
            check(v.version + " after Go back: " + p.getFloat("tripA", 0f), Math.round(p.getFloat("tripA", 0f)) == 170 && p.getBoolean("tripFed", false) && lost(v.version + " counters", new HashMap<String, Object>(), p.getAll()) == 0);
            p.edit().putFloat("tripA", 0f).putFloat("tripB", 2100f).apply();
            startWith(p, small);
            same(v.version + ": forward again: what the older one has counted counts", "0 2100 50070", trips());
            drive(50070, 5);
            Counters.settle();
            startWith(p, small);
            same("and goes on from there", "5 2105 50075", trips());

            // a copy is made, the car goes on, and the copy comes back
            Counters.toSettings(true);
            String file = AllSettings.copy(p.getAll(), "3.0.0", false);
            check("the newest are in the copy", Math.round((Float) AllSettings.back(file, p.getAll(), false).get("tripA")) == 5);
            drive(50075, 20);
            Counters.toSettings(true);
            AllSettings.into(p.edit(), AllSettings.back(file, p.getAll(), false)).commit();
            Counters.settle();
            startWith(p, small);
            same("the trips of the copy, and the car's own odometer", "5 2105 50095", trips());
            // the same copy again, although nothing was driven: it comes back all the same
            drive(50095, 1);
            Counters.toSettings(true);
            AllSettings.into(p.edit(), AllSettings.back(file, p.getAll(), false)).commit();
            startWith(p, small);
            same("and once more", "5 2105 50096", trips());

            // set to zero by hand: at once
            own = small.writes;
            Trip.reset(Trip.A);
            same("zero is written at once", own + 1, small.writes);
            startWith(p, new FakePrefs(small.m));
            same("and stays", "0 2105 50096", trips());
        }

        // the launcher is ended on the road, at any second of a minute: a sixth of a mile at 60 mph
        double most = 0;
        for (int s = 1; s <= 60; s++) {
            FakePrefs a = new FakePrefs(), b = new FakePrefs();
            startWith(a, b);
            drive(100, 2);
            double was = Trip.tripA;
            for (int k = 0; k < s; k++) {
                android.os.SystemClock.now += 1000;
                if (k % 5 == 4) Trip.add(5 / 60f, 0.004f);
            }
            double is = was + s / 60.0;
            startWith(new FakePrefs(a.m), new FakePrefs(b.m));
            most = Math.max(most, is - Trip.tripA);
        }
        check("ended on the road: " + most + " miles are lost at most", most > 0.05 && most <= 0.25);
        Trip.add(0f, 0f);

        // a storage that takes nothing: the settings are not believed to have them
        FakePrefs p = new FakePrefs(), small = new FakePrefs();
        startWith(p, small);
        check("a new radio knows nothing", !Trip.fed && Double.isNaN(Miles.last()) && Float.isNaN(Counters.number(Counters.MPG)));
        drive(100, 2);
        p.full = true;
        Counters.toSettings(true);
        p.full = false;
        FakePrefs none = new FakePrefs();
        startWith(none, new FakePrefs(small.m));
        same("full: still in the small file", "2 2 102", trips());
        // a copy or the way back only goes on when they are really there
        p = new FakePrefs();
        small = new FakePrefs();
        startWith(p, small);
        drive(100, 2);
        p.full = true;
        check("it says so", !Counters.toSettings(true) && !Counters.toSettings(true));
        p.full = false;
        check("room again: they are there", Counters.toSettings(true) && Math.round(p.afterStart().getFloat("tripA", 0f)) == 2);
        p.full = true;
        Trip.add(5f, 0.1f);
        Counters.toSettings(false);
        check("also what was not waited for", !Counters.toSettings(true));
        p.full = false;
        check("and then", Counters.toSettings(true) && Math.round(p.afterStart().getFloat("tripA", 0f)) == 7);
        small.full = true;
        Trip.add(5f, 0.1f);
        Counters.toSettings(true);
        small.full = false;
        int before = small.writes;
        Counters.settle();
        same("the small file: tried again", before + 1, small.writes);
        // another kind of value under one of the names
        FakePrefs odd = new FakePrefs();
        odd.m.put("tripA", "x");
        odd.m.put("odometer", 5);
        FakePrefs oddSmall = new FakePrefs(odd.m);
        Counters.load(odd, oddSmall);
        Trip.load();
        Miles.load(oddSmall);
        check("damaged is none", Trip.tripA == 0f && Double.isNaN(Miles.last()));
    }

    /** The recorded drives, as CarLink passes on what it hears: nothing goes into the settings until the key goes off. */
    static void drives(java.io.File dir) throws Exception {
        java.io.File[] files = dir.listFiles();
        if (files == null) return;
        int looked = 0;
        for (java.io.File file : files) {
            final FakePrefs p = new FakePrefs(), small = new FakePrefs();
            startWith(p, small);
            final double[] sum = new double[2];
            final long[] said = {0};
            final CarState car = new CarState((CarState.Events) java.lang.reflect.Proxy.newProxyInstance(SettingsTests.class.getClassLoader(), new Class<?>[]{CarState.Events.class}, (o, m, a) -> {
                if (!m.getName().equals("trip")) return null;
                sum[0] += (Double) a[0];
                sum[1] += (Double) a[1];
                if (android.os.SystemClock.now - said[0] >= 5000) {
                    said[0] = android.os.SystemClock.now;
                    Trip.add((float) sum[0], (float) sum[1]);
                    sum[0] = sum[1] = 0;
                }
                return null;
            }));
            int before = p.writes;
            long begun = android.os.SystemClock.now + 1000, first = -1;
            double was = Double.NaN;
            java.io.BufferedReader in = new java.io.BufferedReader(new java.io.FileReader(file));
            for (String l = in.readLine(); l != null; l = in.readLine()) {
                int cut = l.indexOf(' ');
                if (cut < 1 || !l.substring(0, cut).matches("\\d+")) continue;
                int[] f = Signals.bytes(l.substring(cut + 1).trim());
                if (f == null || f.length < 3 || Signals.isPrivate(f)) continue;
                long t = Long.parseLong(l.substring(0, cut));
                if (first < 0) first = t;
                android.os.SystemClock.now = Math.max(android.os.SystemClock.now, begun + t - first);
                Miles.heard(f);
                car.frame(f, android.os.SystemClock.now);
                if (!Double.isNaN(car.fuelPct) && !(Math.abs(car.fuelPct - was) <= 0.05)) {
                    was = car.fuelPct;
                    Counters.put(Counters.FUEL_LEFT, (float) was);
                    Counters.look();
                }
            }
            in.close();
            double minutes = (android.os.SystemClock.now - begun) / 60000.0;
            same(file.getName() + ": nothing into the settings on the way", before, p.writes);
            check(file.getName() + ": " + small.writes + " times into the small file in " + Math.round(minutes) + " minutes", small.writes <= 6 * minutes + 2);
            Counters.toSettings(false);
            check(file.getName() + ": and there it all is", p.writes <= before + 1 && (!Trip.fed || p.getFloat("tripA", -1f) == Trip.tripA));
            if (Trip.tripA > 1) looked++;
        }
        check("some of them were driven", looked > 0 || files.length < 20);
        System.out.println("  the settings are not written on the way in " + looked + " recorded drives");
    }
}
