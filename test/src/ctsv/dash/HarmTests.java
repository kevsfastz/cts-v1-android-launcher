package ctsv.dash;

import android.os.SystemClock;

import java.util.ArrayList;
import java.util.List;

import static ctsv.dash.LinkTests.CABLE;
import static ctsv.dash.LinkTests.KIND;
import static ctsv.dash.LinkTests.OLD_BOX;
import static ctsv.dash.LinkTests.ecu;
import static ctsv.dash.LinkTests.on;
import static ctsv.dash.Tests.check;
import static ctsv.dash.Tests.same;

/** Nothing the launcher switches may hurt somebody or the car: what is refused, whoever asks for it, and what ends by itself. */
final class HarmTests {
    private HarmTests() {
    }

    static void all() {
        book();
        for (int kind = 0; kind < 3; kind++) {
            refused(kind);
            ends(kind);
        }
        starter();
        valves();
    }

    /** The list says of every test what the book says: engine off, standing, how long. Nothing else is on it. */
    private static void book() {
        ArrayList<TestList.Test> seen = new ArrayList<TestList.Test>();
        for (int year = 2004; year <= 2007; year++) {
            int way = year < 2006 ? Engine.BODY : Engine.CAN;
            for (Book.Test b : Book.of(year).tests()) for (String s : new String[]{b.on, b.off}) {
                if (s == null) continue;
                TestList.Test t = TestList.find(s, way);
                String what = year + " " + b.id + " " + s + ": ";
                if (t == null) {
                    check(what + "a job does it", Job.forTest(b.on) != null || s.startsWith("28 AE0185"));
                    continue;
                }
                seen.add(t);
                same(what + "engine off", b.engineOff, t.engineOff);
                same(what + "standing", b.standing, t.standing);
                same(what + "for so many seconds", b.most, t.most);
            }
        }
        for (TestList.Test t : TestList.all()) check("nothing but what the book offers: " + t.on, seen.contains(t));
    }

    private static List<TestList.Test> tests(int kind) {
        ArrayList<TestList.Test> l = new ArrayList<TestList.Test>();
        for (TestList.Test t : TestList.all()) if (t.way == 0 || (t.way == Engine.BODY) == (kind == OLD_BOX)) l.add(t);
        return l;
    }

    private static String ask(TestList.Test t) {
        String b = t.engine() && Sender.onCan(t.on) ? t.on.substring(4) : t.on.substring(9);
        return t.computer + " " + b.substring(0, 2) + b.substring(2).replace(" ", "");
    }

    /** How often this went out, to the engine or on the body network. */
    private static int out(Rig r, TestList.Test t) {
        int n = 0;
        for (String f : r.device.onBus) if (f.equals(t.on)) n++;
        if (Sender.onCan(t.on)) for (String f : ecu(r).told) if (f.equals(t.on.substring(4).replace(" ", ""))) n++;
        return n;
    }

    private static void find(Rig r) {
        Engine.want(SystemClock.now + 3000);
        r.run(3000, true);
    }

    private static void refused(int kind) {
        String w = KIND[kind];
        // the engine runs
        Rig r = LinkTests.car(kind);
        find(r);
        int off = 0, stand = 0, silent = 0;
        for (TestList.Test t : tests(kind)) {
            if (!t.engineOff) continue;
            off++;
            Trial.start(ask(t), 5);
            r.run(700, true);
            check(w + "the engine runs, and it is refused: " + t.on + " " + Trial.said, !Trial.on() && Trial.said.equals(Trial.RUNS) && out(r, t) == 0);
        }
        check(w + "the fuel pump, EVAP, heaters and seats at least: " + off, off >= 20);
        // it rolls, however slowly
        r = LinkTests.car(kind).off();
        find(r);
        r.talk = "88 29 10 02 00 F0";
        r.run(300, true);
        for (TestList.Test t : tests(kind)) {
            if (!t.standing) continue;
            stand++;
            Trial.start(ask(t), 5);
            r.run(300, true);
            check(w + "it rolls, and it is refused: " + t.on + " " + Trial.said, !Trial.on() && Trial.said.equals(Trial.MOVES) && out(r, t) == 0);
        }
        check(w + "most of them: " + stand, stand >= 90);
        // nobody says how fast the engine turns
        r = LinkTests.car(kind).off();
        find(r);
        r.device.answers.remove(Sender.RPM);
        r.talk = "48 DF 40 11 69";
        r.run(1000, true);
        for (TestList.Test t : tests(kind)) {
            if (!t.engineOff) continue;
            int asked = r.device.onBus.size();
            Trial.start(ask(t), 5);
            r.run(4000, true);
            check(w + "nobody knows whether the engine runs: " + t.on + " " + Trial.said, !Trial.on() && Trial.said.equals(Trial.NO_RPM) && out(r, t) == 0);
            check(w + "it was asked", r.device.onBus.subList(asked, r.device.onBus.size()).contains(Sender.RPM));
            // three of them are enough, it takes a while
            if (++silent == 3) break;
        }
        // it answers, and then it goes on
        TestList.Test pump = TestList.find("10", kind == OLD_BOX ? "AE 01 00 00 04 04 00 00" : "AE 18 00 00 08 00 FF", Engine.way());
        r.device.answers.put(Sender.RPM, Rig.STANDS);
        Trial.start(ask(pump), 3);
        r.run(2000, true);
        check(w + "it says 0, and the pump may run: " + Trial.said, Trial.on() && Trial.answered && out(r, pump) == 1);
        r.run(4000, true);
        check(w + "for three seconds", !Trial.on() && Trial.said.isEmpty());
        // nobody has said yet that the car stands
        r = LinkTests.car(kind).off();
        find(r);
        Rig.car.quiet();
        r.talk = Rig.STANDS;
        TestList.Test ac = TestList.find("10", kind == OLD_BOX ? "AE 01 00 00 20 20 00 00" : "AE 20 30 00 00 00 00", Engine.way());
        Trial.start(ask(ac), 5);
        r.run(1000, true);
        check(w + "it waits for a word about the speed", !Trial.on() && out(r, ac) == 0);
        r.run(3000, true);
        check(w + "and does not begin without: " + Trial.said, !Trial.on() && Trial.said.equals(Trial.NO_SPEED) && out(r, ac) == 0);
        r.device.hear("88 29 10 02 00 00");
        for (int i = 0; i < 200 && !Trial.on(); i++) {
            if (i % 50 == 0) r.device.hear("88 29 10 02 00 00");
            if (i == 10) Trial.start(ask(ac), 5);
            r.run(20, true);
        }
        check(w + "it stands, now it does: " + Trial.said, Trial.on());
        Trial.stop("");
        r.run(2000, true);
    }

    /** What is on when the engine is started or the car moves ends at once. */
    private static void ends(int kind) {
        String w = KIND[kind];
        Rig r = LinkTests.car(kind).off();
        find(r);
        String vent = kind == OLD_BOX ? "10 AE01000008000000" : "10 AE180000200000", ac = kind == OLD_BOX ? "10 AE01000020200000" : "10 AE203000000000";
        // one of the engine's, one of the engine's, one of the body's
        r.device.answers.put("6C 40 F1 AE 01 08 08 00 00 00 00", "6C F1 40 EE 01 E1");
        r.device.answers.put("6C 40 F1 AE 01 00 00 00 00 00 00", "6C F1 40 EE 01 E1");
        for (int how = 0; how < 3; how++) {
            Trial.start(how == 0 ? vent : how == 1 ? ac : "40 AE01080800000000", 5);
            r.run(2500, true);
            check(w + "on: " + Trial.said, Trial.on() && Trial.answered);
            r.talk = how == 0 ? "88 1B 10 10 03 20" : "88 29 10 02 00 F0";
            long from = SystemClock.now;
            while (Trial.given() == Held.GIVING && SystemClock.now - from < 5000) r.run(10, true);
            check(w + (how == 0 ? "the engine is started" : "the car moves") + ": given back after " + (SystemClock.now - from) + " ms: " + Trial.said, SystemClock.now - from <= 700 && Trial.given() == Held.GIVEN);
            r.run(500, true);
            check(w + "and it says so: " + Trial.said, Trial.said.contains(how == 0 ? "is being started" : "the car moves"));
            r.talk = Rig.STANDS;
            r.device.hear("88 29 10 02 00 00");
            r.run(6000, true);
        }
    }

    /** The starter ends the moment the engine runs by itself, whoever says so first. */
    private static void starter() {
        for (int kind = 0; kind < 2; kind++) for (int says = 0; says < 2; says++) {
            String w = KIND[kind] + "starter, ";
            Rig r = LinkTests.car(kind).off();
            find(r);
            String ask = "10 AE200000000C00";
            Trial.start(ask, 10);
            for (int i = 0; i < 300 && on(r, "20").isEmpty(); i++) r.run(10, true);
            check(w + "it turns", !on(r, "20").isEmpty());
            // turned by the starter it does not run yet
            ecu(r).values.put("000C", "0320");
            r.talk = "88 1B 10 10 03 20";
            r.run(500, true);
            check(w + "200 rpm is the starter's", !on(r, "20").isEmpty());
            if (says == 0) ecu(r).values.put("000C", "0C80");
            else r.talk = "88 1B 10 10 0C 80";
            long from = SystemClock.now;
            while (!on(r, "20").isEmpty() && SystemClock.now - from < 5000) r.run(10, true);
            check(w + "the engine catches: off after " + (SystemClock.now - from) + " ms", SystemClock.now - from <= 350);
            r.run(500, true);
            check(w + "and it says why: " + Trial.said, Trial.said.contains("the engine runs"));
            r.run(11000, true);
            // it runs now: not again
            r.talk = Rig.RUNS;
            r.device.answers.put(Sender.RPM, Rig.RUNS);
            r.run(500, true);
            Trial.start(ask, 2);
            r.run(1500, true);
            check(w + "never on a running engine: " + Trial.said, on(r, "20").isEmpty() && Trial.said.equals(Trial.RUNS));
        }
    }

    /** The valves and the pump of the brakes: engine off too, and for the relearn the car may not move. */
    private static void valves() {
        JobTests.Bench b = new JobTests.Bench(CABLE);
        b.r.talk = Rig.RUNS;
        b.r.device.answers.put(Sender.RPM, Rig.RUNS);
        Job j = Job.begin(new ValveJob(1));
        check("valves with the engine running: " + j.said, b.until(j, Job.STOPPED, 9000) && j.said.contains("engine") && b.m.told.isEmpty());
        // nobody says whether it does
        b.r.device.answers.remove(Sender.RPM);
        b.r.talk = "48 DF 40 11 69";
        b.r.run(1000, true);
        j = Job.begin(new ValveJob(1));
        check("valves, and nobody knows whether the engine runs: " + j.said, b.until(j, Job.STOPPED, 9000) && j.said.contains("does not say") && b.m.told.isEmpty());
        b.r.off();
        b.r.run(1000, true);
        j = Job.begin(new ValveJob(1));
        JobTests.until(b, () -> !b.m.valves.isEmpty(), 9000);
        check("engine off: a valve is on: " + j.said, !b.m.valves.isEmpty());
        b.r.talk = "88 1B 10 10 03 20";
        long took = JobTests.until(b, () -> b.m.valves.isEmpty(), 5000);
        check("the engine is started: given back after " + took + " ms", took <= 700);
        b.r.off();
        b.r.run(3000, true);
        // full throttle with a gear in: the car moves, and the relearn is over
        ecu(b.r).values.put("000C", "0CE4");
        j = Job.begin(new CrankJob());
        b.until(j, Job.WAITS, 9000);
        b.r.run(1000, true);
        j.choose(0);
        check("the relearn is on: " + j.todo + j.said, b.until(j, Job.WAITS, 4000) && j.todo.contains("Full throttle"));
        b.r.device.hear("88 29 10 02 00 F0");
        b.r.talk = "88 29 10 02 00 F0";
        b.r.run(1000, true);
        check("the car moves: " + j.said, j.state == Job.STOPPED && j.said.contains("moves") && on(b.r, "10").isEmpty());
        j = Job.begin(new LearnJob());
        check("nor new tire sensors: " + j.said, j.state == Job.STOPPED && j.said.contains(Trial.MOVES));
        b.over("harm: ");
    }
}
