package ctsv.dash;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import android.os.SystemClock;

import static ctsv.dash.Tests.check;
import static ctsv.dash.Tests.count;
import static ctsv.dash.Tests.same;

/** What the launcher knows after the connection was away, after a key-off of a moment, and of what the car says only once in the first seconds. */
final class KeyGames {
    private KeyGames() {
    }

    static void all() {
        lost();
        twoOfThem();
        kept();
        restarted();
        shortOff();
        brakesOver();
        firstSeconds();
        lamps();
        stalls();
        faults();
        front();
    }

    private static final String STAB = "SERVICE STABILITY SYS", OIL = "OIL PRESSURE LOW - STOP ENGINE", RUN = "28 FF 40 06 07 0A 0A";
    /** as recorded on 12/18/2026: eight times in 5.2 seconds, and then not once more */
    private static final String STAB_ON = "8A EA 28 A0 B8 00";

    /** Everything a car state says, in one line each; the newest last. */
    private static final class Said implements java.lang.reflect.InvocationHandler {
        final List<String> l = new ArrayList<String>();
        /** what stands in the list of warnings */
        final java.util.TreeMap<String, String> on = new java.util.TreeMap<String, String>();

        @Override
        public Object invoke(Object proxy, java.lang.reflect.Method m, Object[] a) {
            String n = m.getName();
            l.add(n + (a == null ? "" : " " + Arrays.toString(a)));
            if (n.equals("warning") && (Boolean) a[1]) on.put((String) a[0], "");
            else if (n.equals("warning") || n.equals("warningDropped")) on.remove(a[0]);
            else if (n.equals("warningBefore")) on.put((String) a[0], "before");
            return m.getReturnType() == boolean.class ? (Object) false : null;
        }
    }

    private static CarState state(Said s) {
        return new CarState((CarState.Events) java.lang.reflect.Proxy.newProxyInstance(KeyGames.class.getClassLoader(), new Class<?>[]{CarState.Events.class}, s));
    }

    private static void frames(CarState c, long at, String... f) {
        for (String x : f) c.frame(Signals.bytes(x), at);
    }

    /** 12/18/2026: SERVICE STABILITY SYS was said for five seconds and not for the next 438 to 2,384. A new connection in there knew nothing of it. */
    private static void lost() {
        for (int how = 0; how < 7; how++) {
            String w = "the connection is made anew, " + how + ": ";
            Said s = new Said();
            CarState c = state(s);
            long t = 1000000;
            frames(c, t, RUN, "88 1B 10 10 0D C9");
            for (int i = 0; i < 8; i++) frames(c, t + 10000 + i * 740, STAB_ON);
            frames(c, t + 20000, "8A EA 10 A0 83 00", "8A EA 28 A0 9B 00", "8A EA 40 A0 CE 00");
            check(w + "they are on: " + s.on, s.on.keySet().containsAll(Arrays.asList(STAB, OIL, "TRACTION CONTROL OFF", "HEADLAMPS SUGGESTED")));
            // the network is silent, or the cable is away, or the one and then the other
            if (how != 1) c.quiet();
            if (how != 0) c.forget();
            same(w + "nobody hears the car: nothing stands there", "{}", s.on.toString());
            if (how == 2) c.over();
            if (how == 3) frames(c, t + 40000, "28 FF 40 06 03 0A 0A");
            if (how == 4) frames(c, t + 400000, "88 1B 10 10 0D C9");
            long back = how == 4 ? t + 400000 : t + 42500;
            frames(c, back, "88 1B 10 10 0D C9");
            same(w + "not before the car says that the key is on", "{}", s.on.toString());
            frames(c, back + 100, RUN);
            boolean kept = how < 2 || how > 4;
            same(w + (kept ? "back, and as what was on before" : "the key was off, or nobody knows for how long: over"), kept ? "{" + OIL + "=before, " + STAB + "=before}" : "{}", s.on.toString());
            if (!kept) continue;
            // the engine computer says that it is over, at the latest with the next look at itself
            frames(c, back + 5000, "8A EA 10 20 83 00");
            same(w + "the car takes it back", "{" + STAB + "=before}", s.on.toString());
            if (how == 5) {
                frames(c, back + 6000, STAB_ON);
                same(w + "the car says it again: then it is on now", "{" + STAB + "=}", s.on.toString());
            } else if (how == 6) {
                // once more away, and once more
                c.forget();
                same(w + "away again", "{}", s.on.toString());
                frames(c, back + 9000, RUN);
                c.quiet();
                frames(c, back + 19000, RUN);
                same(w + "and still known", "{" + STAB + "=before}", s.on.toString());
            }
            frames(c, back + 60000, "28 FF 40 06 03 0A 0A", RUN);
            same(w + "the next key: over", "{}", s.on.toString());
        }
        // the car says once that it is over, and the cluster repeats what it has done with it
        Said e = new Said();
        CarState f = state(e);
        frames(f, 1000000, RUN, "8A EA 10 A0 83 00", "8A EA 10 A0 9D 00", "8A EB 60 20 83 00");
        same("the cluster's word ends it too", "{COOLANT HOT - IDLE ENGINE=}", e.on.toString());
        frames(f, 1001000, "8A EB 60 A0 88 00", "8A EB 60 20 88 00");
        same("and a lamp is no warning", "{COOLANT HOT - IDLE ENGINE=}", e.on.toString());
        // the lamp of the air bags: said twice when it comes, and the launcher says it twelve seconds later
        Said s = new Said();
        CarState c = state(s);
        frames(c, 1000000, RUN, "8A EA 58 A0 94 50");
        for (int i = 1; i < 30; i++) frames(c, 1000000 + i * 500, "88 1B 10 10 0D C9");
        same("the air bag lamp stays on", "{" + Warn.AIR_BAG + "=}", s.on.toString());
        c.forget();
        frames(c, 1020000, RUN);
        same("and is not lost with the cable either", "{" + Warn.AIR_BAG + "=before}", s.on.toString());
        frames(c, 1021000, "8A EA 58 20 94 01");
        same("until it goes out", "{}", s.on.toString());
    }

    /** Two computers say the same number: the text stays until both have taken it back, whoever of them was heard before the connection was lost. */
    private static void twoOfThem() {
        String other = "8A EA 10 A0 B8 00", otherOff = "8A EA 10 20 B8 00", off = "8A EA 28 20 B8 00";
        for (int k = 0; k < 3; k++) {
            String w = "the same warning from two computers, " + k + ": ";
            Said s = new Said();
            CarState c = state(s);
            frames(c, 1000000, RUN, STAB_ON);
            if (k == 2) frames(c, 1000000, other);
            c.forget();
            frames(c, 1010000, RUN);
            same(w + "from before", "{" + STAB + "=before}", s.on.toString());
            if (k < 2) {
                frames(c, 1011000, other);
                same(w + "the other one says it too", "[" + STAB + "]", s.on.keySet().toString());
            }
            frames(c, 1012000, k == 1 ? otherOff : off);
            same(w + "one of them is over", "[" + STAB + "]", s.on.keySet().toString());
            frames(c, 1013000, k == 1 ? off : otherOff);
            same(w + "and the other", "{}", s.on.toString());
        }
    }

    /** What is kept for the next start of the launcher goes together with what stands on the screen, also when that was nothing. */
    private static void kept() {
        for (int k = 0; k < 3; k++) {
            final String[] note = {""};
            final CarState[] c = {null};
            c[0] = new CarState((CarState.Events) java.lang.reflect.Proxy.newProxyInstance(KeyGames.class.getClassLoader(), new Class<?>[]{CarState.Events.class}, (p, m, a) -> {
                // as CarLink does it
                if (m.getName().equals("warning") || m.getName().equals("warningDropped") || m.getName().equals("warningsKept")) note[0] = c[0].standing();
                return m.getReturnType() == boolean.class ? (Object) false : null;
            }));
            frames(c[0], 1000000, RUN, STAB_ON);
            check("kept: " + note[0], !note[0].isEmpty());
            c[0].forget();
            check("also without the cable", !note[0].isEmpty());
            // nobody hears the car for more than five minutes; or the key goes off, before it was said again or after that
            if (k == 2) frames(c[0], 1005000, RUN);
            frames(c[0], k == 0 ? 1400000 : 1010000, k == 0 ? RUN : "28 FF 40 06 03 0A 0A");
            same("over, and not kept any more, " + k, "", note[0]);
        }
    }

    /** The launcher is started again in the middle of a drive, for an update. */
    private static void restarted() {
        Said s = new Said(), n = new Said();
        CarState c = state(s);
        frames(c, 1000000, RUN, STAB_ON, "8A EA 28 A0 9B 00");
        String kept = c.standing();
        check("what stays over a restart is a few numbers: " + kept, kept.matches("[0-9 ]+") && !kept.contains(" "));
        CarState d = state(n);
        d.stood(kept, 60000, 5000);
        // the connection begins with this
        d.forget();
        frames(d, 7000, RUN);
        same("known again after a restart", "{" + STAB + "=before} [" + STAB + ", 62000]", n.on + " " + last(n.l, "warningBefore"));
        for (String bad : new String[]{"", " ", "abc", "99999999", "-5", "70000 1x"}) {
            Said x = new Said();
            CarState e = state(x);
            e.stood(bad, 1, 1);
            frames(e, 100, RUN);
            same("nothing of that is a warning: \"" + bad + "\"", "{}", x.on.toString());
        }
        frames(d, 9000, "28 FF 40 06 09 00 0A");
        same("the key is off: nothing is kept", "", d.standing());
    }

    private static String last(List<String> l, String what) {
        for (int i = l.size() - 1; i >= 0; i--) if (l.get(i).startsWith(what)) return l.get(i).substring(what.length() + 1);
        return "";
    }

    /** 12/28/2026, 16:12:14: the key goes off, and on again at once. Nobody says that the engine stops. */
    private static void shortOff() {
        // straight to start, as on 12/18 in half a second, or over "run"
        for (String[] way : new String[][]{{"09", "08", "07"}, {"09", "06", "07", "08", "07"}, {"06", "03", "06", "07", "08", "07"}}) for (int ms = 60; ms <= 400; ms += 85) {
            String w = "off and on over " + String.join(" ", way) + ", " + ms + " ms each: ";
            Said s = new Said();
            CarState c = state(s);
            long t = 1000000;
            frames(c, t, RUN, "88 1B 10 10 0D C9", "88 4B 10 11 2F");
            check(w + "it runs", c.engineRuns() && s.l.contains("engine [true, true]"));
            s.l.clear();
            t += 60000;
            for (String k : way) {
                frames(c, t, "28 FF 40 06 " + k + " 0A 0A");
                // it runs out for a moment: 1,052 rpm were said 6 ms after the key had left "run"
                if (k.equals(way[0])) frames(c, t + 6, "88 1B 10 10 10 70");
                t += ms;
            }
            same(w + "it stopped with the key, once, and does not start by itself", "[engine [false, false]]", engines(s).toString());
            check(w + "nothing of before is shown", !c.engineRuns() && Double.isNaN(c.rpmShown()));
            frames(c, t + 200, "88 83 10 0A 04 60", "88 1B 10 10 0F A0");
            same(w + "and this is a new start", "[engine [false, false], engine [true, false]]", engines(s).toString());
            check(w + "with a time of its own", c.startAt == t + 200);
        }
        // and the setting for every start does its work after it
        for (int kind = 0; kind < 2; kind++) {
            boolean tool = kind == 0;
            AtStart.over();
            AtStart.store = new Tests.Kept();
            AtStart.host = () -> true;
            AtStart.traction = AtStart.COMPETITIVE;
            Rig r = Tests.parked(tool);
            Tests.BrakeBox b = new Tests.BrakeBox(r);
            Tests.key(r, "03");
            Tests.start(r, b);
            r.talk = Rig.RUNS;
            r.run(30000, true);
            String w = (tool ? "cable: " : "box: ") + "everything at start, ";
            same(w + "the first start", Car.COMPETITIVE, b.mode);
            // the brake computer begins anew with the key
            r.talk = "48 33 28 2A 00";
            for (String k : new String[]{"09", "08"}) Tests.key(r, k);
            r.run(700, true);
            b.mode = Car.TC_ON;
            Tests.key(r, "07");
            r.talk = Rig.RUNS;
            r.run(1000, true);
            Tests.hears(r);
            b.awake();
            r.run(30000, true);
            same(w + "and the next one a second later: " + AtStart.said, Car.COMPETITIVE, b.mode);
            AtStart.traction = AtStart.LEAVE;
            AtStart.store = null;
            AtStart.host = null;
            AtStart.over();
            Car.traction = Car.TC_ON;
        }
    }

    private static List<String> engines(Said s) {
        List<String> l = new ArrayList<String>();
        for (String x : s.l) if (x.startsWith("engine ")) l.add(x);
        return l;
    }

    /** SERVICE STABILITY SYS: 48 times "on" in the recordings, and not once "off". After a new key the brake computer says it again when it is still so. */
    private static void brakesOver() {
        for (String off : new String[]{"03", "09"}) {
            Said s = new Said();
            CarState c = state(s);
            frames(c, 1000000, RUN, STAB_ON, "8A EA 10 A0 82 00");
            frames(c, 1010000, "28 FF 40 06 " + off + " 0A 0A");
            frames(c, 1011000, RUN);
            same("off with " + off + ": the brake computer's own is over, the engine's is taken back by itself", "{CHANGE ENGINE OIL=}", s.on.toString());
            frames(c, 1013000, STAB_ON);
            check("and it can say it again", s.on.containsKey(STAB));
        }
    }

    /** A door is closed in the first seconds after the key, when the launcher sends its questions and settings. He looks at Home, where nothing is asked. */
    private static void firstSeconds() {
        int wrong = 0, n = 0, missed = 0;
        long longest = 0;
        for (int ms = 300; ms <= 12000; ms += 260) {
            Rig r = Tests.parked(true);
            Rig.Tool t = (Rig.Tool) r.device;
            t.stopMs = 70;
            final boolean[] open = {true};
            r.device.answers.remove("6C A0 F1 2A 01 11");
            r.device.module = f -> {
                if (f.equals("6C A0 F1 2A 01 11")) r.device.hear("6C F1 A0 6A 11 " + (open[0] ? "03" : "00") + " 00 00 00 00 00");
            };
            SystemClock.now += 61000;
            Tests.key(r, "03");
            r.run(3000, true);
            Tests.hears(r);
            r.device.hear("8A C7 A0 A1 22");
            r.run(50, true);
            check("the door is open", Rig.car.anyOpen());
            Tests.key(r, "07");
            long key = SystemClock.now;
            while (SystemClock.now < key + ms) r.run(10, SystemClock.now % 100 < 10);
            int before = t.missed;
            r.device.hear("8A C7 A0 21 22");
            open[0] = false;
            if (t.missed > before) missed++;
            n++;
            long shut = SystemClock.now;
            while (Rig.car.anyOpen() && SystemClock.now < shut + 60000) r.run(50, true);
            longest = Math.max(longest, SystemClock.now - shut);
            if (Rig.car.anyOpen()) wrong++;
        }
        check("cable: a door that closes after the key: not heard in " + missed + " of " + n, missed >= 5);
        same("cable: and it is closed on the screen", 0, wrong);
        check("cable: after " + longest + " ms at most", longest <= 20000);
        // when nothing of ours goes out nothing is asked either
        Rig r = Tests.parked(true);
        r.run(20000, true);
        int at = r.device.onBus.size();
        r.run(60000, true);
        List<String> l = r.device.onBus.subList(at, r.device.onBus.size());
        same("cable: standing with Home open it is quiet", 0, count(l, "6C A0 F1 2A 01 11") + count(l, Rig.Device.LAMPS));
    }

    /** Dusk: the car says once that its lamps are on. */
    private static void lamps() {
        for (int gauges = 0; gauges < 2; gauges++) {
            String w = "cable: the lamps come on, and nobody has heard it, " + (gauges == 1 ? "with gauges open: " : "on Home: ");
            Said s = new Said();
            CarState c = state(s);
            frames(c, 1000, "2A DF 40 11 00");
            // the packets of the recordings: dark, and by day; and the high beams
            check(w + "by day nothing changes", !c.lampsSaid(false, false) && last(s.l, "lights").equals("[false, 0]"));
            check(w + "the level is asked for", c.lampsSaid(false, true) && last(s.l, "lights").equals("[true, -1]"));
            check(w + "but once", !c.lampsSaid(true, true));
            frames(c, 2000, "AA DB 40 81 08", "AA DF 40 91 0C");
            c.lampsSaid(true, true);
            check(w + "with the high beams they are on too", c.headlampsOn());
            c.lampsSaid(false, false);
            check(w + "and out again", !c.headlampsOn() && last(s.l, "lights").equals("[false, 12]"));

            Rig r = Tests.parked(true);
            Asks.Sub sub = gauges == 1 ? Asks.watch(new String[]{"10 22000C"}, 100, new LinkTests.Got()) : null;
            r.run(20000, true);
            r.device.answers.put(Rig.Device.LAMPS, "6C F1 40 6A 13 00 70 26 00 00 00");
            r.device.answers.put(Sender.DASH_LIGHTS, "C8 DF 40 91 26");
            if (gauges == 0) Sender.question(Sender.VOLTAGE);
            r.run(35000, true);
            check(w + "they are on: " + last(r.events, "lights"), Rig.car.headlampsOn() && r.events.stream().anyMatch(x -> x.startsWith("lights true 38")));
            if (sub != null) sub.stop();
        }
    }

    /** The engine stalls and says 0 rpm once. When that was missed 800 rpm stand beside a true 0 psi. */
    private static void stalls() {
        for (int runs = 0; runs < 2; runs++) {
            Rig r = Tests.parked(true);
            OilWatch.reset();
            CarState c = Rig.car;
            r.device.answers.put(Sender.RPM, runs == 1 ? "88 1B 10 10 0C 80" : "88 1B 10 10 00 00");
            r.talk = "48 33 28 2A 00";
            for (int i = 0; i < 25; i++) {
                Tests.hears(r);
                r.device.hear(i % 3 == 0 ? "88 4B 10 11 2F" : "88 1B 10 10 0C 80");
                OilWatch.look(c);
                r.run(300, true);
            }
            r.run(3000, true);
            int before = count(r.device.onBus, Sender.CHIME);
            long at = SystemClock.now, rang = 0;
            for (int i = 0; i < 40; i++) {
                if (i % 4 == 0) {
                    Tests.hears(r);
                    r.device.hear("88 4B 10 11 00");
                }
                OilWatch.look(c);
                r.run(300, true);
                if (rang == 0 && count(r.device.onBus, Sender.CHIME) > before) rang = SystemClock.now - at;
            }
            if (runs == 0) same("the engine has stalled: no alarm", 0L, rang);
            else check("it runs without oil pressure: the alarm after " + rang + " ms", rang > 0 && rang <= 2100);
            OilWatch.reset();
        }
    }

    /** A fault now and then: the fourth one of a long drive was the end of all sending until the next key. */
    private static void faults() {
        Rig r = Tests.parked(false);
        Rig.Box x = (Rig.Box) r.device;
        for (int i = 0; i < 7; i++) {
            x.luck.add("changed");
            Sender.question(Sender.VOLTAGE);
            r.run(1000, true);
            check("a fault: it stops, " + i + ": " + Sender.sendNot(), Sender.sendNot() != null);
            x.luck.clear();
            r.run(900000, true);
            check("and goes on by itself, " + i + ": " + Sender.sendNot(), Sender.sendNot() == null);
        }
    }

    /** Another app was in front for the whole time: that is what it says. */
    private static void front() {
        AtStart.over();
        AtStart.store = new Tests.Kept();
        AtStart.host = () -> false;
        AtStart.traction = AtStart.EVERYTHING_OFF;
        Rig r = Tests.parked(true);
        Tests.BrakeBox b = new Tests.BrakeBox(r);
        Tests.key(r, "03");
        Tests.start(r, b);
        r.run(50000, true);
        same("at start, with another app in front", "Left alone: the launcher was not in front.", AtStart.said);
        AtStart.traction = AtStart.LEAVE;
        AtStart.store = null;
        AtStart.host = null;
        AtStart.over();
    }
}
