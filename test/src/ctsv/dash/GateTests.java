package ctsv.dash;

import android.os.SystemClock;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import static ctsv.dash.JobTests.until;
import static ctsv.dash.LinkTests.BOX_AND_CABLE;
import static ctsv.dash.LinkTests.CABLE;
import static ctsv.dash.LinkTests.KIND;
import static ctsv.dash.LinkTests.OLD_BOX;
import static ctsv.dash.LinkTests.ecu;
import static ctsv.dash.LinkTests.on;
import static ctsv.dash.Tests.check;
import static ctsv.dash.Tests.same;

/**
 * What only goes wrong in a bad moment, found by somebody who read the code: an answer that is none to this, a car that begins to move
 * or an engine that starts while something waits in line, an answer that got lost, a launcher that is killed in between.
 */
final class GateTests {
    private GateTests() {
    }

    static void all() {
        for (int kind : new int[]{CABLE, BOX_AND_CABLE}) {
            pending(kind);
            another(kind);
            once(kind);
            moves(kind);
            pedal(kind);
            noted(kind);
            bleedsOff(kind);
            waiting(kind);
            back(kind);
        }
        for (int kind = 0; kind < 3; kind++) {
            starts(kind);
            unheard(kind);
        }
        early();
        otherWire();
        blind();
        withdrawn();
        unplugged();
        before();
        never();
        tires();
        options();
        for (int kind = 0; kind < 3; kind++) oil(kind);
        for (int kind : new int[]{CABLE, BOX_AND_CABLE}) drivesOff(kind);
        says();
        offOnly();
        for (int kind = 0; kind < 3; kind++) echo(kind);
        relearn();
        codes();
        packets();
        orders();
        first();
        trunk();
        shown();
        oneWord();
    }

    static int count(List<String> l, String begins) {
        int n = 0;
        for (String x : l) if (x.startsWith(begins)) n++;
        return n;
    }

    private static void find(Rig r) {
        Engine.want(SystemClock.now + 3000);
        r.run(3000, true);
    }

    private static final String AC = "10 AE203000000000", STARTER = "10 AE200000000C00";

    // ---------- what counts as a yes ----------

    /** "My answer comes later" is no yes: nobody is told to go to full throttle, and nothing is called off because of it. */
    private static void pending(int kind) {
        String w = KIND[kind] + "pending: ";
        JobTests.Bench b = new JobTests.Bench(kind);
        JobTests.turns(b, true);
        Job j = Job.begin(new CrankJob());
        b.until(j, Job.WAITS, 9000);
        b.r.run(1000, true);
        ecu(b.r).instead.put("AE1040", "7FAE78");
        j.choose(0);
        boolean full = false;
        for (int i = 0; i < 100; i++) {
            b.r.run(20, true);
            full |= j.todo.contains("Full throttle");
        }
        check(w + "no full throttle on that: " + j.todo + j.said, !full && j.state == Job.STOPPED);
        check(w + "and it is given back", count(ecu(b.r).told, "AE100000") > 0);
        ecu(b.r).instead.clear();
        b.r.off();
        b.r.run(1500, true);
        Trial.start(AC, 20);
        b.r.run(1500, true);
        check(w + "a test is on: " + Trial.said, Trial.on() && !on(b.r, "20").isEmpty());
        ecu(b.r).instead.put("AE200000000000", "7FAE78");
        Trial.stop("");
        b.r.run(1500, true);
        same(w + "not off before it says so", Held.GIVING, Trial.given());
        ecu(b.r).instead.clear();
        b.r.run(700, true);
        check(w + "told again until it is", Trial.given() == Held.GIVEN && on(b.r, "20").isEmpty());
        b.over(w);
    }

    /** A late yes to another packet is none to this one. */
    private static void another(int kind) {
        String w = KIND[kind] + "another answer: ";
        Rig r = LinkTests.car(kind).off();
        find(r);
        ecu(r).instead.put("AE1480", "EE20");
        Trial.start("10 AE148080000000", 10);
        boolean yes = false;
        for (int i = 0; i < 100; i++) {
            r.run(20, true);
            yes |= Trial.on() && Trial.answered;
        }
        check(w + "the throttle has not said yes: " + Trial.said, !yes && !Trial.on() && !Trial.said.isEmpty());
        ecu(r).instead.clear();
        r.run(1000, true);
        Trial.start(AC, 20);
        r.run(1500, true);
        ecu(r).instead.put("AE200000000000", "EE14");
        Trial.stop("");
        r.run(1500, true);
        same(w + "nor is that the end of this one", Held.GIVING, Trial.given());
        ecu(r).instead.clear();
        r.run(700, true);
        same(w + "that is", Held.GIVEN, Trial.given());
        LinkTests.clean(w, r);
    }

    /** Before it was even said nobody has answered it. */
    private static void early() {
        final int[] yes = {0};
        JobTests.Bench b = new JobTests.Bench(CABLE);
        final String[] seen = {""};
        Job j = Job.begin(new Job("early") {
            @Override
            void first() {
                works("", "", 0);
                say(JobList.PEDAL_2, 2, new Answer() {
                    @Override
                    void yes(int[] d) {
                        yes[0]++;
                        done("");
                    }

                    @Override
                    void no(String why) {
                        over(why);
                    }
                });
            }
        });
        // the answer to the first step, late
        Job.heardAll("6C F1 28 EE 02 00");
        Job.heardAll("6C F1 28 7F AE 02 22");
        check("an answer from before is none: " + j.said, yes[0] == 0 && j.state == Job.WORKS);
        b.r.run(1000, true);
        same("this one is, once", "1 " + Job.DONE, yes[0] + " " + j.state);
        same("and it went out once", 1, count(b.r.device.onBus, JobList.PEDAL_2));
        // the first try is answered late, when the second one waits in line already: that one does not go out any more
        b.m.silentBrakes = true;
        yes[0] = 0;
        final Job k = Job.begin(new Job("late") {
            @Override
            void first() {
                works("", "", 0);
                say(JobList.PEDAL_2, 2, new Answer() {
                    @Override
                    void yes(int[] d) {
                        yes[0]++;
                        done("");
                    }

                    @Override
                    void no(String why) {
                        over(why);
                    }
                });
            }
        });
        b.r.run(1000, true);
        same("the first try is out", 2, count(b.r.device.onBus, JobList.PEDAL_2));
        // the wire is not free for the next one
        for (int i = 0; i < 40; i++) ((Rig.Tool) b.r.device).luck.add("BUS BUSY");
        b.r.run(600, true);
        Job.heardAll("6C F1 28 EE 02 00");
        ((Rig.Tool) b.r.device).luck.clear();
        b.r.run(4000, true);
        same("late, but it is the answer: " + k.said, "1 " + Job.DONE, yes[0] + " " + k.state);
        same("and nothing more goes out", 2, count(b.r.device.onBus, JobList.PEDAL_2));
        b.over("early: ");
    }

    // ---------- an answer that got lost ----------

    /** What switches something on and is not answered may be on: it is not said twice, it is given back. And the starter rests. */
    private static void once(int kind) {
        String w = KIND[kind] + "no answer: ";
        Rig r = LinkTests.car(kind).off();
        find(r);
        ecu(r).instead.put("AE200000000C", "");
        Trial.start(STARTER, 2);
        for (int i = 0; i < 200 && count(ecu(r).told, "AE200000000C") == 0; i++) r.run(10, true);
        r.run(3000, true);
        same(w + "the starter is told once", 1, count(ecu(r).told, "AE200000000C"));
        check(w + "and to stop: " + Trial.said, count(ecu(r).told, "AE200000000000") > 0 && !Trial.on() && Trial.said.contains("does not answer"));
        check(w + "it may have turned: it rests: " + Rest.STARTER.left(SystemClock.now), Rest.STARTER.left(SystemClock.now) > 5000);
        Trial.start(STARTER, 2);
        r.run(1000, true);
        same(w + "not again right away: " + Trial.said, 1, count(ecu(r).told, "AE200000000C"));
        ecu(r).instead.clear();
        r.run(1000, true);
        LinkTests.clean(w, r);
    }

    /**
     * A computer that has said yes and then does not hear that it is over: nothing new keeps it on with a "we are here" for everybody, and
     * it is told on, also while something else is on already.
     */
    private static void unheard(int kind) {
        String w = KIND[kind] + "unheard: ";
        String horn = "6C 40 F1 AE 01 01 01 00 00 00 00", off = "6C 40 F1 AE 01 00 00 00 00 00 00", other = "6C 42 F1 AE 01 02 02 00 00 00 00";
        Rig r = LinkTests.car(kind).off();
        final java.util.function.Consumer<String> more = r.device.module;
        final boolean[] deaf = {true};
        r.device.module = f -> {
            if (more != null) more.accept(f);
            if (f.equals(horn) || (f.equals(off) && !deaf[0])) r.device.hear("6C F1 40 EE 01 E1");
            if (f.startsWith("6C 42 F1 AE 01")) r.device.hear("6C F1 42 EE 01 00");
        };
        Trial.start("40 AE01010100000000", 1);
        for (int i = 0; i < 300 && !Trial.on(); i++) r.run(10, true);
        r.run(200, true);
        for (int i = 0; i < 300 && Trial.on(); i++) r.run(10, true);
        long over = SystemClock.now;
        r.run(2500, true);
        CarDo.start(CarDo.LOCK);
        r.run(600, true);
        check(w + "the driver's own buttons do not wait for that: " + CarDo.said, r.device.onBus.contains("8A C5 A4 A0 22"));
        // asked for on and on, as somebody does who wants to see it
        long began = 0;
        for (int i = 0; i < 1000 && began == 0; i++) {
            if (!Trial.on() && Trial.state != Trial.ON && i % 40 == 0) Trial.start("42 AE01020200000000", 5);
            r.run(10, true);
            if (r.device.onBus.contains(other)) began = SystemClock.now;
        }
        check(w + "the next test only when it has let go by itself: " + (began - over), began - over >= 4500 && began - over < 9000);
        int told = count(r.device.onBus, off);
        r.run(4000, true);
        check(w + "it is told on, next to that one: " + (count(r.device.onBus, off) - told), count(r.device.onBus, off) - told >= 2 && Trial.on());
        deaf[0] = false;
        r.run(2000, true);
        told = count(r.device.onBus, off);
        r.run(4000, true);
        same(w + "and once it has heard it, no more", told, count(r.device.onBus, off));
        Trial.stop("");
        r.run(1000, true);
        LinkTests.clean(w, r);
    }

    /** "I have everything back" is the last word: "all valves off" afterwards would take control again, perhaps on the road. */
    private static void back(int kind) {
        String w = KIND[kind] + "the last word: ";
        JobTests.Bench b = new JobTests.Bench(kind);
        final java.util.function.Consumer<String> car = b.r.device.module;
        final boolean[] lost = {false};
        b.r.device.module = f -> {
            if (!(lost[0] && f.equals(JobList.VALVES_OFF))) car.accept(f);
        };
        Job j = Job.begin(new ValveJob(1));
        until(b, () -> !b.m.valves.isEmpty(), 9000);
        lost[0] = true;
        until(b, () -> b.m.valves.isEmpty(), 20000);
        check(w + "given back: " + j.said, b.m.told.get(b.m.told.size() - 1).equals(JobList.BRAKE_BACK));
        b.r.run(300, true);
        int at = b.r.device.onBus.size();
        b.r.run(8000, true);
        same(w + "nothing more goes to the brakes", 0, count(b.r.device.onBus.subList(at, b.r.device.onBus.size()), "6C 28 F1 AE"));
        check(w + "it is given back, and no note stays: " + b.note[0], b.note[0] == null && j.given() == Held.GIVEN);
        b.over(w);
    }

    // ---------- the last look before the wire ----------

    /** The engine is started, or the car begins to move, after everything was looked at, and the radio's screen hangs in that moment. */
    private static void starts(int kind) {
        String w = KIND[kind] + "the last look: ", pump = kind == OLD_BOX ? "10 AE01000004040000" : "10 AE1800000800FF", ac = kind == OLD_BOX ? "10 AE01000020200000" : AC;
        String[] tests = {pump, ac, "40 AE01080800000000"};
        for (int how = 0; how < 3; how++) for (int late = 0; late < 2; late++) {
            Rig r = LinkTests.car(kind).off();
            find(r);
            r.device.answers.put("6C 40 F1 AE 01 08 08 00 00 00 00", "6C F1 40 EE 01 E1");
            r.device.answers.put("6C 40 F1 AE 01 00 00 00 00 00 00", "6C F1 40 EE 01 E1");
            final Runnable[] kept = {null};
            Sender.Note note = (what, k) -> {
                if (k != null) kept[0] = k;
            };
            Sender.onHeld = Sender.onEngine = note;
            Trial.start(tests[how], 3);
            for (int i = 0; i < 300 && kept[0] == null; i++) r.run(10, true);
            check(w + how + " it is about to go: " + Trial.said, kept[0] != null);
            if (kept[0] == null) continue;
            String talk = how == 0 ? "88 1B 10 10 03 20" : "88 29 10 02 00 F0";
            if (late == 0) {
                r.stalled = true;
                r.talk = talk;
                r.run(200, true);
                kept[0].run();
                r.run(1000, true);
                check(w + how + " it does not go out any more", quiet(r, kind, how));
            } else {
                kept[0].run();
                r.run(400, true);
                check(w + how + " it is on", !quiet(r, kind, how));
                r.stalled = true;
                r.talk = talk;
                long from = SystemClock.now;
                for (int i = 0; i < 300 && !off(r, kind, how); i++) r.run(10, true);
                check(w + how + " given back while the screen hangs, after " + (SystemClock.now - from) + " ms", SystemClock.now - from <= 500);
            }
            r.stalled = false;
            r.deliver();
            r.run(600, true);
            check(w + how + " and it says why: " + Trial.said, !Trial.on() && Trial.said.contains(how == 0 ? "being started" : "the car moves"));
            Sender.onHeld = Sender.onEngine = null;
            r.run(1500, true);
            LinkTests.clean(w, r);
        }
    }

    /** Nothing of it was said. */
    private static boolean quiet(Rig r, int kind, int how) {
        if (how == 2) return count(r.device.onBus, "6C 40 F1 AE 01 08") == 0;
        return kind == OLD_BOX ? count(r.device.onBus, "6C 10 F1 AE") == 0 : count(ecu(r).told, "AE") == 0;
    }

    private static boolean off(Rig r, int kind, int how) {
        if (how == 2) return count(r.device.onBus, "6C 40 F1 AE 01 00 00") > 0;
        return kind == OLD_BOX ? count(r.device.onBus, "6C 10 F1 AE 01 00 00 00 00") > 0 : count(ecu(r).told, how == 0 ? "AE18000000" : "AE20000000") > 0;
    }

    /** A setting that was tapped while the car stood does not go out when it moves by then; what gives something back does. */
    private static void moves(int kind) {
        String w = KIND[kind] + "it moves by then: ";
        JobTests.Bench b = new JobTests.Bench(kind);
        final java.util.function.Consumer<String> car = b.r.device.module;
        final String[] when = {"6C 40 F1 3C 82"};
        b.r.device.module = f -> {
            car.accept(f);
            if (f.equals(when[0])) Car.moves = true;
        };
        String was = b.m.blocks.get("40 82");
        Job j = Job.begin(new OptionJob("40 3C82", JobTests.TPM, JobTests.ON));
        check(w + "an option: " + j.said, b.until(j, Job.STOPPED, 3000) && j.said.equals("Not saved. " + Trial.MOVES));
        same(w + "is not written", was, b.m.blocks.get("40 82"));
        Car.moves = false;
        b.r.run(1000, true);
        when[0] = "not any more";
        j = Job.begin(new OilJob());
        b.until(j, Job.WAITS, 9000);
        int oil = ecu(b.r).oil;
        j.choose(0);
        Car.moves = true;
        check(w + "the oil life: " + j.said, b.until(j, Job.STOPPED, 9000));
        same(w + "is not written", oil, ecu(b.r).oil);
        Car.moves = false;
        b.r.run(1000, true);
        // the brakes: it begins to roll right before the message, and between its tries
        for (int which = 0; which < 2; which++) {
            final String not = which == 0 ? JobList.PEDAL_1 : JobList.SELF_TAKE;
            int before = count(b.r.device.onBus, not);
            Sender.onHeld = (what, k) -> {
                b.note[0] = what;
                if (k == null) return;
                k.run();
                Car.moves = true;
            };
            j = Job.begin(which == 0 ? new PedalJob() : new SelfTestJob());
            j.choose(0);
            check(w + "the brakes, " + which + ": " + j.said, b.until(j, Job.STOPPED, 9000));
            same(w + "nothing of it goes out", before, count(b.r.device.onBus, not));
            Car.moves = true;
            b.r.run(1500, true);
            check(w + "but what gives it back does: " + b.note[0], b.note[0] == null);
            Car.moves = false;
            b.r.run(1500, true);
        }
        b.over(w);
    }

    /** Teaching the pedal: the engine is off and the car stands before each step, also before the one that goes by itself. */
    private static void pedal(int kind) {
        String w = KIND[kind] + "pedal: ";
        JobTests.Bench b = new JobTests.Bench(kind);
        JobTests.turns(b, true);
        b.r.run(500, true);
        Job j = Job.begin(new PedalJob());
        j.choose(0);
        check(w + "the engine runs: " + j.said, b.until(j, Job.STOPPED, 7000) && j.said.equals(Trial.RUNS) && b.m.told.isEmpty());
        b.r.off();
        b.r.device.answers.remove(Sender.RPM);
        b.r.talk = "48 DF 40 11 69";
        b.r.run(1000, true);
        j = Job.begin(new PedalJob());
        j.choose(0);
        check(w + "nobody knows whether it does: " + j.said, b.until(j, Job.STOPPED, 9000) && j.said.equals(Trial.NO_RPM) && b.m.told.isEmpty());
        b.r.off();
        b.r.run(1000, true);
        j = Job.begin(new PedalJob());
        j.choose(0);
        check(w + "the first step: " + j.said, b.until(j, Job.WAITS, 5000));
        JobTests.key(b, false, 15000);
        JobTests.turns(b, true);
        JobTests.key(b, true, 6000);
        same(w + "the engine was started: the second step does not go", Arrays.asList(JobList.PEDAL_1), b.m.told);
        check(w + "it says why, and asks for the key again: " + j.note + " " + j.todo, j.state == Job.WAITS && j.note.equals(Trial.RUNS) && j.todo.startsWith("Turn the key off"));
        JobTests.key(b, false, 15000);
        b.r.off();
        JobTests.key(b, true, 6000);
        check(w + "then it does: " + j.said, b.until(j, Job.DONE, 9000) && b.m.told.contains(JobList.PEDAL_2));
        b.over(w);
    }

    /** The launcher is killed right after a single message has taken control of the brakes: its next start knows that. */
    private static void noted(int kind) {
        String w = KIND[kind] + "killed: ";
        JobTests.Bench b = new JobTests.Bench(kind);
        final java.util.function.Consumer<String> car = b.r.device.module;
        final ArrayList<String> notes = new ArrayList<String>();
        b.r.device.module = f -> {
            if (f.equals(JobList.PEDAL_1) || f.equals(JobList.PEDAL_2) || f.equals(JobList.SELF_TAKE)) notes.add(f.substring(12, 20) + b.note[0]);
            car.accept(f);
        };
        Job j = Job.begin(new PedalJob());
        j.choose(0);
        b.until(j, Job.WAITS, 5000);
        JobTests.key(b, false, 15000);
        check(w + "the key has ended the first step: " + b.note[0], b.note[0] == null);
        JobTests.key(b, true, 9000);
        b.until(j, Job.DONE, 9000);
        b.r.run(1000, true);
        check(w + "both steps, and no note stays: " + b.note[0], j.state == Job.DONE && b.note[0] == null);
        j = Job.begin(new SelfTestJob());
        j.choose(0);
        until(b, () -> b.m.told.contains(JobList.SELF_TEST), 9000);
        check(w + "it had control back before the test: " + b.note[0], b.note[0] == null);
        b.until(j, Job.DONE, 15000);
        same(w + "noted before each of them", Arrays.asList("01 00 00" + JobList.BRAKE_BACK, "02 00 04" + JobList.BRAKE_BACK, "02 00 08" + JobList.BRAKE_BACK), sorted(notes));
        // the radio does not take the note: then nothing goes out
        b.r.run(12000, true);
        Sender.onHeld = (what, k) -> b.note[0] = what;
        int before = b.m.told.size();
        j = Job.begin(new PedalJob());
        j.choose(0);
        check(w + "no storage, no step: " + j.said, b.until(j, Job.STOPPED, 9000) && !b.m.told.subList(before, b.m.told.size()).contains(JobList.PEDAL_1));
        b.r.run(1000, true);
        b.over(w);
    }

    private static List<String> sorted(List<String> l) {
        ArrayList<String> s = new ArrayList<String>(l);
        java.util.Collections.sort(s);
        return s;
    }

    /** The brake bleed only with the engine off, before every round, and it ends when the engine is started. */
    private static void bleedsOff(int kind) {
        String w = KIND[kind] + "bleed, engine: ";
        JobTests.Bench b = new JobTests.Bench(kind);
        JobTests.turns(b, true);
        b.r.run(500, true);
        Job j = Job.begin(new BleedJob());
        j.choose(0);
        check(w + "it runs: " + j.said, b.until(j, Job.STOPPED, 9000) && j.said.contains("engine") && b.m.told.isEmpty());
        b.r.off();
        b.r.run(1000, true);
        j = Job.begin(new BleedJob());
        b.go(j, "Bleed the brakes the usual way");
        b.until(j, Job.WAITS, 15000);
        // nobody says any more how fast it turns
        b.r.device.answers.remove(Sender.RPM);
        b.r.talk = "48 DF 40 11 69";
        b.r.run(500, true);
        j.choose(0);
        check(w + "nobody knows whether it runs: " + j.said, b.until(j, Job.STOPPED, 9000) && j.said.equals(Trial.NO_RPM) && b.m.told.isEmpty());
        b.r.off();
        b.r.run(1000, true);
        j = JobTests.pumping(b);
        check(w + "the pump runs: " + j.said, !b.m.valves.isEmpty());
        b.r.talk = "88 1B 10 10 03 20";
        long took = until(b, () -> b.m.valves.isEmpty(), 5000);
        check(w + "it is started: given back after " + took + " ms", took <= 600);
        b.r.run(500, true);
        check(w + "and it is over: " + j.said, j.state == Job.STOPPED && j.said.contains("engine"));
        b.over(w);
    }

    /** While a job waits for an answer it looks at the car all the same. */
    private static void waiting(int kind) {
        String w = KIND[kind] + "waiting for an answer: ";
        for (int which = 0; which < 3; which++) for (int how = 0; how < 2; how++) {
            JobTests.Bench b = new JobTests.Bench(kind);
            final java.util.function.Consumer<String> car = b.r.device.module;
            final int[] asked = {0};
            b.r.device.module = f -> {
                if (f.equals(JobList.BRAKE_CODES)) asked[0]++;
                else car.accept(f);
            };
            Job j = Job.begin(which == 0 ? new BleedJob() : which == 1 ? new ValveJob(1) : new TractionJob());
            if (which != 1) j.choose(0);
            until(b, () -> asked[0] > 0, 9000);
            check(w + "it asks for the codes: " + j.said, asked[0] == 1 && j.state == Job.WORKS);
            b.r.talk = how == 0 ? "88 29 10 02 00 F0" : "88 1B 10 10 03 20";
            long from = SystemClock.now;
            b.until(j, Job.STOPPED, 9000);
            check(w + which + how + " over after " + (SystemClock.now - from) + " ms: " + j.said, SystemClock.now - from <= 400 && j.said.contains(how == 0 ? "moves" : "engine"));
            b.r.off();
            b.r.run(1000, true);
            b.over(w);
        }
    }

    // ---------- the connection ----------

    /** It began on the engine's own network and stays there, also while nobody knows for a moment which engine it is. */
    private static void otherWire() {
        JobTests.Bench b = new JobTests.Bench(CABLE);
        JobTests.turns(b, true);
        LevelJob j = LevelJob.speed();
        Job.begin(j);
        b.until(j, Job.WAITS, 9000);
        b.r.run(5000, true);
        j.choose(0);
        b.r.run(500, true);
        check("the speed is held: " + j.note + j.said, j.at() == LevelJob.ON && !ecu(b.r).on("14").isEmpty());
        Engine.doubt();
        j.choose(0);
        same("faster, while nobody knows the engine: not now", 1000, j.level());
        b.r.run(1500, true);
        same("nothing for the older engine goes out", 0, count(b.r.device.onBus, "6C 10 F1 AE"));
        j.stop("");
        b.r.run(1500, true);
        check("and it is given back on its own wire", ecu(b.r).on("14").isEmpty() && count(ecu(b.r).told, "AE140000") > 0);
        Held h = new Held();
        Held.Op o = h.hold(new String[]{"7E0 AE 14 40"}, new String[]{"7E0 AE 14 00"}, 0, 9999, false, true, 0, "", SystemClock.now);
        // a yes to another packet of the same computer is none to this one: then nobody goes on about it for ever
        for (int own = 0; own < 2; own++) {
            Held k = new Held();
            long at = SystemClock.now;
            Held.Op p = k.hold(new String[]{"6C 40 F1 AE 01 08 08 00 00 00 00"}, new String[]{"6C 40 F1 AE 01 00 00 00 00 00 00"}, 0, 9999, false, true, 0, "", at);
            p.stay(TestList.HERE, TestList.HERE_MS, true);
            k.kept(p);
            Held.Message m = k.next(at, false);
            k.begins(m);
            k.went(at, m);
            k.sent(m);
            k.heard(own == 1 ? "6C F1 40 EE 01 E1" : "6C F1 40 EE 02 E1", at + 20);
            k.letGo(p, "");
            for (int i = 0; i < 8; i++) {
                at += 2000;
                Held.Message f = k.next(at, false);
                if (f == null) break;
                k.begins(f);
                k.went(at, f);
                k.sent(f);
            }
            same("whether it has said yes to this, " + own, own == 1, k.owes());
        }
        check("whoever asks for it", !h.turnTo(o, "6C 10 F1 AE 02 02") && h.turnTo(o, "7E0 AE 14 41"));
        b.over("other wire: ");
    }

    /** The box has a fault and the radio's screen hangs: over the cable next to it only what gives something back goes out. */
    private static void blind() {
        Rig r = LinkTests.car(BOX_AND_CABLE).off();
        find(r);
        Fans.start(Fans.LOW, 5);
        r.run(3000, true);
        check("the fans run: " + Fans.said, Fans.runs());
        r.stalled = true;
        ((Rig.Box) r.device).luck.add("changed");
        Sender.question(Sender.RPM);
        r.run(300, true);
        int here = count(ecu(r).told, "3E");
        r.run(4000, true);
        same("without a good check nobody says that we are here", here, count(ecu(r).told, "3E"));
        r.stalled = false;
        r.deliver();
        r.run(3000, true);
        check("and they are given back: " + Fans.said, ecu(r).on.isEmpty() && !Fans.runs());
        r.run(12000, true);
        LinkTests.clean("blind: ", r);
    }

    /** The reader has it in its hand already when it is not wanted any more. */
    private static void withdrawn() {
        Rig r = LinkTests.car(CABLE).off();
        find(r);
        final int[] said = {0};
        Sender.Reply reply = (answers, trouble) -> said[0]++;
        check("it may go", Sender.engineOrder(JobList.CLEAR, reply));
        try {
            java.lang.reflect.Field f = Sender.class.getDeclaredField("orders");
            f.setAccessible(true);
            Object o = ((java.util.Queue<?>) f.get(null)).peek();
            Sender.withdraw(reply);
            java.lang.reflect.Method m = Sender.class.getDeclaredMethod("order", BusAdapter.class, o.getClass(), long.class);
            m.setAccessible(true);
            int wrote = r.device.wrote.size();
            m.invoke(null, r.adapter, o, SystemClock.now);
            same("not wanted any more: nothing is written", wrote, r.device.wrote.size());
        } catch (ReflectiveOperationException e) {
            throw new RuntimeException(e);
        }
        r.run(2000, true);
        check("nor later", !ecu(r).told.contains("04") && said[0] == 0);
        LinkTests.clean("withdrawn: ", r);
    }

    /** The cable of the engine is pulled out while an answer is on its way: the job hears that, and does not wait for ever. */
    private static void unplugged() {
        JobTests.Bench b = new JobTests.Bench(BOX_AND_CABLE);
        Job j = Job.begin(new OilJob());
        b.until(j, Job.WAITS, 9000);
        b.r.cable.canLuck.add("silent");
        j.choose(0);
        b.r.run(300, true);
        b.r.unplug("unplugged");
        long from = SystemClock.now;
        b.until(j, Job.STOPPED, 30000);
        check("unplugged: over after " + (SystemClock.now - from) + " ms: " + j.said, j.state == Job.STOPPED && SystemClock.now - from < 9000);
        // and when nobody says anything about it at all: not for ever either
        final Job k = Job.begin(new Job("nobody") {
            @Override
            void first() {
                works("", "", 0);
                order(JobList.CODES, (answers, trouble) -> over("nothing: " + trouble));
            }
        });
        b.until(k, Job.STOPPED, 15000);
        check("no word: " + k.said, k.state == Job.STOPPED);
        b.r.cable = null;
        b.over("unplugged: ");
    }

    // ---------- the next start of the launcher ----------

    /** What the last launcher still held is told until the computer has answered, a test as well as a step of a job, in the body and in an engine of 2004. */
    private static void before() {
        String off = "6C 40 F1 AE 01 00 00 00 00 00 00", engine = "6C 10 F1 AE 02 00 00 00 00 00 00";
        Rig.fresh();
        Sender.heldOwed(off);
        Sender.engineOwed(engine);
        final String[] note = {off, engine};
        Sender.onHeld = (what, k) -> note[0] = what;
        Sender.onEngine = (what, k) -> note[1] = what;
        Rig r = new Rig(false);
        final int[] told = new int[2];
        r.device.module = f -> {
            if (f.equals(off) && ++told[0] > 3) r.device.hear("6C F1 40 EE 01 E1");
            if (f.equals(engine) && ++told[1] > 3) r.device.hear("6C F1 10 EE 02");
            if (f.equals(Engine.ON_BODY)) r.device.hear("6C F1 10 62 00 0C 00 00");
        };
        r.run(12000, true);
        same("from before: told until it says so, and then not any more", "4 4", told[0] + " " + told[1]);
        check("then the notes go: " + Arrays.asList(note), note[0] == null && note[1] == null);
        // nobody there: not for ever
        Rig.fresh();
        Sender.heldOwed(off);
        Rig empty = new Rig(false);
        empty.run(20000, true);
        check("nobody there: " + count(empty.device.onBus, off), count(empty.device.onBus, off) >= 6 && count(empty.device.onBus, off) <= 8 && !Sender.holding());
        Sender.onHeld = Sender.onEngine = null;
    }

    /** One that has said yes to it and then says that it does not know how to give it back: nobody says that it is off. */
    private static void never() {
        Rig r = LinkTests.car(CABLE).off();
        find(r);
        Trial.start(AC, 20);
        r.run(1500, true);
        ecu(r).instead.put("AE200000000000", "7FAE12");
        Trial.stop("");
        r.run(1000, true);
        same("the engine computer never does that", Held.UNSAID, Trial.given());
        same("told once", 1, count(ecu(r).told, "AE200000000000"));
        ecu(r).instead.clear();
        r.run(6000, true);
        r.device.answers.put("6C 40 F1 AE 01 08 08 00 00 00 00", "6C F1 40 EE 01 E1");
        r.device.answers.put("6C 40 F1 AE 01 00 00 00 00 00 00", "6C F1 40 7F AE 01 00 00 12");
        Trial.start("40 AE01080800000000", 5);
        r.run(1500, true);
        check("a light is on: " + Trial.said, Trial.answered);
        Trial.stop("");
        r.run(1000, true);
        same("nor the dash", Held.UNSAID, Trial.given());
        LinkTests.clean("never: ", r);
    }

    // ---------- tires and options ----------

    private static final int[] ROTATED = {2, 3, 0, 1};
    private static final String WAS = "112233 445566 778899 AABBCC", NEW = "778899 AABBCC 112233 445566";

    /** The front ones of a rotation got there, the rear ones did not, and the launcher was killed in between. */
    private static JobTests.Bench halfDone() {
        JobTests.Bench b = new JobTests.Bench(CABLE);
        b.paper.kept.put(TireIds.CHANGE, WAS + " " + NEW);
        b.m.ids = new String[]{"77 88 99", "AA BB CC", "77 88 99", "AA BB CC"};
        return b;
    }

    private static String ids(JobTests.Bench b) {
        StringBuilder s = new StringBuilder();
        for (String i : b.m.ids) s.append(s.length() > 0 ? " " : "").append(i.replace(" ", ""));
        return s.toString();
    }

    /** A storage that takes its time: what was put there says so only when somebody lets it. */
    private static Job.Shelf slow(final JobTests.Bench b, final ArrayList<Runnable> later) {
        return new Job.Shelf() {
            @Override
            public String get(String name) {
                return b.paper.kept.get(name);
            }

            @Override
            public void put(String name, String value, Runnable kept) {
                b.paper.kept.put(name, value);
                later.add(kept);
            }
        };
    }

    private static void tires() {
        // stopped while the storage is still busy: the way back goes, and nothing goes forward any more
        JobTests.Bench b = halfDone();
        ArrayList<Runnable> later = new ArrayList<Runnable>();
        Job.shelf = slow(b, later);
        Job j = Job.begin(new RotateJob(ROTATED));
        for (int i = 0; i < 300 && later.isEmpty(); i++) b.r.run(10, true);
        check("it waits for the storage: " + j.todo + j.said, later.size() == 1 && j.state == Job.WORKS);
        j.stop("");
        later.remove(0).run();
        b.until(j, Job.STOPPED, 9000);
        same("stopped, and the old ones are back: " + j.said, WAS, ids(b));
        // an answer of the storage to the last change clears nothing of the next one
        Job.shelf = slow(b, later);
        later.clear();
        b.paper.kept.put(TireIds.CHANGE, WAS + " " + NEW);
        TireIds.finished(WAS.split(" "));
        b.paper.kept.put(TireIds.CHANGE, NEW + " " + WAS);
        later.remove(0).run();
        same("the next one is kept", NEW + " " + WAS, b.paper.kept.get(TireIds.CHANGE));
        b.over("tires: ");

        // killed once more while the old ones are put back, or while another rotation goes out from a half one: it is still known
        for (int which = 0; which < 2; which++) {
            JobTests.Bench h = halfDone();
            final java.util.function.Consumer<String> car = h.r.device.module;
            final String[] known = {""};
            h.r.device.module = f -> {
                if (f.startsWith("6C 86 F1 3B 9C") && known[0].isEmpty()) known[0] = "" + TireIds.half(ids(h).split(" "));
                car.accept(f);
            };
            j = Job.begin(which == 0 ? RotateJob.back() : new RotateJob(new int[]{1, 0, 3, 2}));
            check("from a half one, " + which + ": " + j.said, h.until(j, Job.DONE, 20000));
            same("right before the first number it is still known as a half one", "true", known[0]);
            same("and at the end it has them", which == 0 ? WAS : "445566 112233 AABBCC 778899", ids(h));
            check("nothing half is left: " + h.paper.kept, !TireIds.half(ids(h).split(" ")));
            h.over("half: ");
        }

        // a sensor is taken in the last moment before it ends: the four of before stay kept
        for (int how = 0; how < 2; how++) {
            b = new JobTests.Bench(CABLE);
            j = Job.begin(new LearnJob());
            b.until(j, Job.WAITS, 9000);
            b.r.run(1100, true);
            b.m.ids[0] = "0A 0B 0C";
            if (how == 1) b.m.silent = true;
            j.stop("");
            b.r.run(6000, true);
            b.m.silent = false;
            check("taken in the last moment: the old ones are kept: " + b.paper.kept, TireIds.old() != null && TireIds.joined(TireIds.old()).equals(WAS));
            j = Job.begin(RotateJob.back());
            b.until(j, Job.DONE, 20000);
            same("and can be put back: " + j.said, WAS, ids(b));
            b.over("last moment: ");
        }
        // once more right after it: the look of the first one clears nothing of the second one
        b = new JobTests.Bench(CABLE);
        j = Job.begin(new LearnJob());
        b.until(j, Job.WAITS, 9000);
        j.stop("");
        j = Job.begin(new LearnJob());
        b.until(j, Job.WAITS, 9000);
        b.r.run(1000, true);
        same("the second one has its note", WAS, b.paper.kept.get(TireIds.CHANGE));
        j.stop("");
        b.r.run(1500, true);
        b.over("twice: ");
        // nothing was taken: nothing is kept, and older ones stay the ones to go back to
        b = new JobTests.Bench(CABLE);
        b.paper.kept.put(TireIds.OLD, NEW);
        j = Job.begin(new LearnJob());
        b.until(j, Job.WAITS, 9000);
        j.stop("");
        // nobody has read them again yet: what is shown is what the car has, and that is what "Put back" leaves there
        same("shown right after it", WAS, TireIds.joined(TireIds.old()));
        j = Job.begin(RotateJob.back());
        b.until(j, Job.DONE, 9000);
        same("never others than the ones that were shown: " + j.said, WAS, ids(b));
        b.r.run(1000, true);
        same("the older ones again", NEW, TireIds.joined(TireIds.old()));
        // another car
        TireIds.said(new int[]{1, 2, 3, 4, 5, 6});
        check("read a moment ago", TireIds.mayWrite("6C 86 F1 3B 9C 01 02 03 04 05 06"));
        CarOptions.said("40 82", new int[]{0xFF, 0xFF, 1, 0x27, 0x93, 0}, SystemClock.now);
        check("an option too", CarOptions.mayWrite("6C 40 F1 3B 82 FF FF 01 27 9B 00"));
        Sender.connected();
        check("a new connection: nothing of before may be written", !TireIds.mayWrite("6C 86 F1 3B 9C 01 02 03 04 05 06") && !CarOptions.mayWrite("6C 40 F1 3B 82 FF FF 01 27 9B 00"));
        b.over("another car: ");
    }

    /** The oil life is not written on the road, and the job says why, at once. */
    private static void oil(int kind) {
        String w = KIND[kind] + "oil life, it moves by then: ";
        JobTests.Bench b = new JobTests.Bench(kind);
        for (int late = 0; late < 2; late++) {
            Job j = Job.begin(new OilJob());
            b.until(j, Job.WAITS, 9000);
            if (late == 0) Car.moves = true;
            j.choose(0);
            Car.moves = true;
            long from = SystemClock.now;
            b.until(j, Job.STOPPED, 9000);
            same(w + "it says why", "Not changed. " + Trial.MOVES, j.said);
            check(w + "at once: " + (SystemClock.now - from) + " ms", SystemClock.now - from <= 500);
            int is = kind == OLD_BOX ? ((Rig.Ls6) b.m.before).oil : ecu(b.r).oil;
            check(w + "and it is so: " + is, is != 255);
            Car.moves = false;
            b.r.run(1000, true);
        }
        b.over(w);
        if (kind != OLD_BOX) return;
        // the first try was on the wire and nobody answered, the second one is held up: then nobody knows
        ((Rig.Ls6) b.m.before).silent = false;
        final java.util.function.Consumer<String> car = b.r.device.module;
        b.r.device.module = f -> {
            if (f.startsWith("6C 10 F1 3B")) Car.moves = true;
            else car.accept(f);
        };
        Job j = Job.begin(new OilJob());
        b.until(j, Job.WAITS, 9000);
        j.choose(0);
        b.until(j, Job.STOPPED, 9000);
        same(w + "the second try is held up", "Not changed that we know of. " + Trial.MOVES, j.said);
        Car.moves = false;
        b.r.run(1000, true);
        b.over(w);
    }

    private static void options() {
        // a block that is not whole
        JobTests.Bench b = new JobTests.Bench(BOX_AND_CABLE);
        b.m.blocks.put("80 80", "00");
        int[] mask = {7, 0, 0, 0, 0, 0}, french = {1, 0, 0, 0, 0, 0};
        Job j = Job.begin(new OptionJob("80 3C80", mask, french));
        check("a short block is not written: " + j.said, b.until(j, Job.STOPPED, 9000) && b.m.blocks.get("80 80").equals("00") && count(b.r.device.onBus, "6C 80 F1 3B") == 0);
        // somebody else has asked right before the job, and that answer comes late
        final java.util.function.Consumer<String> car = b.r.device.module;
        b.r.device.module = f -> {
            if (!f.equals("6C 40 F1 3C 82")) car.accept(f);
        };
        LinkTests.Got page = new LinkTests.Got();
        Asks.Sub s = Asks.watch(new String[]{"40 3C82"}, 5000, page);
        for (int i = 0; i < 200 && count(b.r.device.onBus, "6C 40 F1 3C 82") == 0; i++) b.r.run(2, true);
        b.r.run(20, true);
        j = Job.begin(new OptionJob("40 3C82", JobTests.TPM, JobTests.ON));
        b.r.device.hear("6C F1 40 7C 82 FF FF 01 00 00 00");
        b.r.run(6, true);
        // the car has something else by now
        b.r.device.module = car;
        check("the job is done: " + j.said, b.until(j, Job.DONE, 9000));
        same("the page has heard the first answer", 1, Math.min(1, page.n("40 3C82")));
        same("the job went out from its own one", "FF FF 01 27 9B 00", b.m.blocks.get("40 82"));
        s.stop();
        b.over("options: ");
    }

    // ---------- what is said about it ----------

    /** Nobody learns a fob or a tire sensor on the road. */
    private static void drivesOff(int kind) {
        String w = KIND[kind] + "it drives off: ";
        for (int which = 0; which < 2; which++) {
            JobTests.Bench b = new JobTests.Bench(kind);
            Job j = Job.begin(which == 0 ? new FobJob() : new LearnJob());
            if (which == 0) {
                j.choose(0);
                j.choose(0);
            }
            until(b, () -> b.m.fobs || b.m.learns, 9000);
            b.r.run(1000, true);
            check(w + which + " it learns: " + j.said, b.m.fobs || b.m.learns);
            b.r.talk = Rig.DRIVES;
            long took = until(b, () -> !b.m.fobs && !b.m.learns, 5000);
            b.r.run(300, true);
            check(w + which + " over after " + took + " ms: " + j.said, took <= 500 && j.state == Job.STOPPED && j.said.contains("the car moves"));
            b.r.off();
            b.r.run(1500, true);
            b.over(w);
        }
    }

    /** "It is on" and "it is off" are said when the computer has said so. */
    private static void says() {
        JobTests.Bench b = new JobTests.Bench(BOX_AND_CABLE);
        final java.util.function.Consumer<String> car = b.r.device.module;
        final boolean[] mute = {true};
        b.r.device.module = f -> {
            if (!(mute[0] && f.startsWith("6C 28 F1 AE"))) car.accept(f);
        };
        for (int which = 0; which < 2; which++) {
            b.r.run(Rest.MS, true);
            mute[0] = true;
            final Job j = Job.begin(which == 0 ? new ValveJob(12) : new TractionJob());
            if (which == 1) j.choose(0);
            final String begins = which == 0 ? JobList.valve(12) : JobList.TRACTION;
            int before = count(b.r.device.onBus, begins);
            until(b, () -> count(b.r.device.onBus, begins) > before, 9000);
            b.r.device.hear("6C F1 28 EE 02 00");
            b.r.run(300, true);
            check(which + " not on before it says yes to this: " + j.todo, which == 0 ? !((ValveJob) j).runs() && !j.todo.contains("It is on") : j.at() != TractionJob.RUNS && !j.todo.contains("run."));
            b.r.device.hear("6C F1 28 EE 01 00");
            b.r.run(100, true);
            check(which + " now it is: " + j.todo, which == 0 ? ((ValveJob) j).runs() && j.todo.contains("It is on") : j.at() == TractionJob.RUNS && j.todo.contains("run."));
            mute[0] = false;
            if (which == 1) {
                // and it does not say that it has everything back
                final java.util.function.Consumer<String> now = b.r.device.module;
                b.r.device.module = f -> {
                    if (!f.startsWith("6C 28 F1 AE 01 85 00 00") && !f.equals(JobList.BRAKE_BACK)) now.accept(f);
                };
                int offs = count(b.r.device.onBus, JobList.VALVES_OFF);
                until(b, () -> count(b.r.device.onBus, JobList.VALVES_OFF) > offs, 30000);
                b.r.run(400, true);
                check("not off before it says so: " + j.todo + j.said, j.at() == TractionJob.RUNS && !j.todo.contains("Looking"));
                b.until(j, Job.STOPPED, 40000);
                check("nor that it went well: " + j.said, j.state == Job.STOPPED);
                b.r.device.module = now;
            } else b.until(j, Job.DONE, 20000);
            b.r.run(3000, true);
        }
        b.over("says: ");
        // the engine
        JobTests.Bench e = new JobTests.Bench(CABLE);
        JobTests.turns(e, true);
        LevelJob j = LevelJob.spark();
        Job.begin(j);
        e.until(j, Job.WAITS, 9000);
        e.r.run(500, true);
        final Runnable[] kept = {null};
        Sender.onEngine = (what, k) -> {
            if (k != null) kept[0] = k;
        };
        j.choose(0);
        e.r.run(200, true);
        check("not held before the engine computer says so: " + j.at() + j.note, j.at() == LevelJob.FIND && kept[0] != null);
        kept[0].run();
        e.r.run(300, true);
        same("now it is", LevelJob.ON, j.at());
        ecu(e.r).instead.put("AE100000", "");
        for (int i = 0; i < 700 && Sender.on(opOf(j)); i++) e.r.run(100, true);
        e.r.run(500, true);
        check("its time is over, and it does not say that it has it back: " + j.said, j.state != Job.DONE);
        e.r.run(2000, true);
        check("then it says that: " + j.said, j.state == Job.STOPPED && j.said.contains("does not answer"));
        ecu(e.r).instead.clear();
        Sender.onEngine = null;
        e.r.run(1500, true);
        e.over("says, engine: ");
    }

    /** The 1,000 rpm of the brakes' self test are ours, also when the box hands them on like a word of the engine; and the pump rests after them. */
    private static void echo(int kind) {
        String w = KIND[kind] + "our own 1,000 rpm: ";
        JobTests.Bench b = new JobTests.Bench(kind);
        Job j = Job.begin(new SelfTestJob());
        j.choose(0);
        until(b, () -> b.m.told.contains(JobList.SELF_TEST), 12000);
        b.r.run(200, true);
        check(w + "it goes on: " + j.todo + j.said, j.state == Job.WORKS && j.at() == SelfTestJob.TEST);
        check(w + "no engine runs: " + Rig.car.rpm, !Rig.car.engineRuns() && Rig.car.rpm == 0 && Ear.rpm(SystemClock.now) == 0);
        check(w + "to its end: " + j.said, b.until(j, Job.DONE, 15000));
        b.r.run(Rest.MS + 2000, true);
        // somebody starts the engine a moment after it: that is not ours any more
        final Job real = Job.begin(new SelfTestJob());
        real.choose(0);
        until(b, () -> real.at() == SelfTestJob.TEST, 15000);
        b.r.talk = JobList.SELF_TEST;
        b.r.run(450, true);
        check(w + "the engine's own 1,000 rpm end it: " + real.said, real.said.contains("the engine runs"));
        b.r.off();
        b.r.run(Rest.MS + 2000, true);
        // stopped in the moment in which the message is on its way
        final Job[] k = {null};
        final java.util.function.Consumer<String> car = b.r.device.module;
        b.r.device.module = f -> {
            car.accept(f);
            if (f.equals(JobList.SELF_TEST)) k[0].stop("");
        };
        k[0] = Job.begin(new SelfTestJob());
        k[0].choose(0);
        b.until(k[0], Job.STOPPED, 15000);
        check(w + "stopped right then: the pump rests all the same: " + Rest.PUMP.left(SystemClock.now), k[0].said.equals("Stopped.") && Rest.PUMP.left(SystemClock.now) > Rest.MS - 1000);
        b.over(w);
    }

    /** The yes to "off" is none to "on": nobody ever said yes to that one. */
    private static void offOnly() {
        JobTests.Bench b = new JobTests.Bench(BOX_AND_CABLE);
        final java.util.function.Consumer<String> car = b.r.device.module;
        b.r.device.module = f -> {
            if (!f.equals(JobList.valve(1))) car.accept(f);
            if (f.equals("6C 40 F1 AE 01 00 00 00 00 00 00")) b.r.device.hear("6C F1 40 EE 01 E1");
        };
        Job j = Job.begin(new ValveJob(1));
        b.until(j, Job.STOPPED, 20000);
        check("the valve never said yes: " + j.said, !((ValveJob) j).runs() && j.said.contains("did not answer"));
        b.r.run(Rest.MS, true);
        b.r.device.module = f -> {
            if (!f.equals(JobList.TRACTION)) car.accept(f);
            if (f.equals("6C 40 F1 AE 01 00 00 00 00 00 00")) b.r.device.hear("6C F1 40 EE 01 E1");
        };
        j = Job.begin(new TractionJob());
        j.choose(0);
        b.until(j, Job.STOPPED, 60000);
        check("nor did the traction test: " + j.said + j.step, j.state == Job.STOPPED && j.step == 1);
        b.r.run(1500, true);
        Trial.start("40 AE01080800000000", 1);
        b.r.run(3000, true);
        check("nor did the light: " + Trial.said, !Trial.answered && !Trial.said.isEmpty());
        b.over("off only: ");
    }

    private static Held.Op opOf(LevelJob j) {
        try {
            java.lang.reflect.Field f = LevelJob.class.getDeclaredField("op");
            f.setAccessible(true);
            return (Held.Op) f.get(j);
        } catch (ReflectiveOperationException e) {
            throw new RuntimeException(e);
        }
    }

    /** The relearn on the older engine: a yes from before is none, and what it was revved before the yes is not the relearn. */
    private static void relearn() {
        JobTests.Bench b = new JobTests.Bench(OLD_BOX);
        JobTests.turns(b, true);
        Job j = Job.begin(new CrankJob());
        b.until(j, Job.WAITS, 9000);
        b.r.run(1000, true);
        final Runnable[] kept = {null};
        Sender.onEngine = (what, k) -> {
            if (k != null) kept[0] = k;
        };
        j.choose(0);
        b.r.run(300, true);
        Rig.Ls6 e = (Rig.Ls6) b.m.before;
        // somebody plays with the pedal meanwhile
        e.values.put("000C", "36 B0");
        b.r.run(400, true);
        e.values.put("000C", "0C 80");
        b.r.run(400, true);
        b.r.device.hear("6C F1 10 EE 01");
        b.r.run(200, true);
        check("no full throttle before it was even said: " + j.todo + j.said, j.state == Job.WORKS && count(b.r.device.onBus, JobList.CRANK_LS6) == 0);
        kept[0].run();
        b.r.run(1000, true);
        check("now: " + j.todo + j.said, j.state == Job.WAITS && j.todo.contains("Full throttle"));
        b.r.run(1000, true);
        check("and it was not revved yet: " + j.said, j.state == Job.WAITS);
        Sender.onEngine = null;
        j.stop("");
        b.r.run(1500, true);
        b.over("relearn: ");
    }

    // ---------- trouble codes ----------

    private static void codes() {
        // refused, and tried again: the second try has its own time
        Rig r = LinkTests.car(CABLE);
        final int[] tries = {0};
        final long[] at = {0};
        r.device.module = f -> {
            if (f.equals("6C 40 F1 14")) {
                if (++tries[0] == 1) r.device.hear("6C F1 40 7F 14 22");
                else at[0] = SystemClock.now + 1500;
            }
            if (at[0] > 0 && SystemClock.now >= at[0]) {
                at[0] = 0;
                r.device.hear("6C F1 40 54");
            }
        };
        check("asked to clear", Codes.clear("40"));
        r.run(1000, true);
        same("refused", "Refused", Codes.text("40"));
        r.run(1000, true);
        check("once more", Codes.clear("40"));
        r.run(1300, true);
        same("the first one's time is over, not this one's", "Clearing", Codes.text("40"));
        r.run(1000, true);
        same("cleared", 2, tries[0]);
        check("and it says so: " + Codes.text("40"), !Codes.text("40").equals("No answer"));
        r.device.module = null;
        // the engine's list waits in line for too long: it is not read any more afterwards
        r.run(5000, true);
        find(r);
        check("read", Codes.readAll());
        waits(r);
        same("the engine's turn", Codes.READING, Codes.engine);
        for (int i = 0; i < 70; i++) {
            Asks.hush(SystemClock.now, 300);
            r.run(100, true);
        }
        same("too late", Codes.FAILED, Codes.engine);
        r.run(12000, true);
        same("nor does it go out later", 0, count(ecu(r).told, "A981FF"));
        // read again before the engine's turn is over: one list, not two
        check("read again", Codes.readAll());
        waits(r);
        check("and once more", Codes.readAll());
        for (int i = 0; i < 100 && Codes.reading; i++) r.run(100, true);
        same("once", "1 " + Codes.WHOLE, count(ecu(r).told, "A981FF") + " " + Codes.engine);
        LinkTests.clean("codes: ", r);
    }

    /** Until the engine's list is about to be read, and it has to wait. */
    private static void waits(Rig r) {
        for (int i = 0; i < 80 && Codes.engine != Codes.READING; i++) {
            Asks.hush(SystemClock.now, 300);
            r.run(100, true);
        }
    }

    // ---------- packets ----------

    /** One of the two packets does not come any more: the other one does not speak for it. */
    private static void packets() {
        for (int torn = 0; torn < 2; torn++) {
            Rig r = LinkTests.car(BOX_AND_CABLE);
            LinkTests.Got g = new LinkTests.Got();
            Asks.Sub s = Asks.watch(new String[]{"10 22000C", "10 22000E", "10 221470", "10 220005"}, 0, g);
            r.run(4000, true);
            check("four values in two packets", ecu(r).sends.size() == 2 && g.n("10 220005") > 20 && g.n("10 22000C") > 20);
            ecu(r).lost = "FD";
            String[] f = {ecu(r).packets.get("FD")[0], ecu(r).packets.get("FD")[1]};
            r.run(1000, true);
            g.clear();
            for (int i = 0; i < 400; i++) {
                // a piece of it is none
                if (torn == 1) Fast.packet(new int[]{0xFD, 1}, SystemClock.now);
                r.run(20, true);
            }
            check("the other two come all the same, " + torn + ": " + g.n("10 22" + f[0]) + " " + g.n("10 22" + f[1]), g.n("10 22" + f[0]) >= 10 && g.n("10 22" + f[1]) >= 10);
            ecu(r).lost = "";
            r.run(12000, true);
            check("and in packets again when they do: " + ecu(r).sends, ecu(r).sends.size() == 2);
            s.stop();
            r.run(1000, true);
            LinkTests.clean("packets: ", r);
        }
        // the shift light
        Rig r = LinkTests.car(CABLE);
        r.talk = Rig.DRIVES;
        LaneTests.rpm(r, 2000);
        LaneTests.Page p = new LaneTests.Page();
        Fast.shift(6200);
        r.run(3000, true);
        ecu(r).values.put("12B4", "64");
        r.talk = "88 13 10 11 FE";
        ecu(r).lost = "FD";
        p.rest.clear();
        int began = count(ecu(r).told, "AA04");
        for (int i = 0; i < 300; i++) {
            LaneTests.rpm(r, 4000 + 5 * i);
            r.run(20, true);
        }
        check("the oil pressure comes near the shift point too: " + p.rest.n("10 221470") + " " + p.rest.n("10 220005"), p.rest.n("10 221470") >= 3 && p.rest.n("10 220005") >= 3);
        check("and it does not go on trying: " + (count(ecu(r).told, "AA04") - began), count(ecu(r).told, "AA04") - began <= 3);
        ecu(r).lost = "";
        p.stop();
        r.run(12000, true);
        LinkTests.clean("packets, shift light: ", r);
    }

    private static final java.util.List<int[]> NONE = new ArrayList<int[]>();

    private static java.util.List<int[]> one(int... d) {
        return java.util.Collections.singletonList(d);
    }

    private static Object lane(String field, Object to) {
        try {
            java.lang.reflect.Field f = Lane.class.getDeclaredField(field);
            f.setAccessible(true);
            if (to != null) f.set(null, to);
            return f.get(null);
        } catch (ReflectiveOperationException e) {
            throw new RuntimeException(e);
        }
    }

    /** The orders for the packets, one after the other, each with its own yes; and the stop that is still owed. */
    private static void orders() {
        Lane.fresh();
        long t = SystemClock.now;
        String fe = "7E0 2C FE 00 0C 12 B4", fd = "7E0 2C FD 14 70 00 05", go = "7E0 AA 04 FE FD";
        Lane.rpm(4000, t);
        Lane.next(t);
        Lane.asked(t);
        same("first", fe, Lane.next(t));
        Lane.said(fd, one(0x7E8, 0x6C, 0xFD), null, t);
        same("a yes to another order leads nowhere", fe, Lane.next(t));
        Lane.said(fe, one(0x7E8, 0x6C, 0xFE), null, t);
        same("second", fd, Lane.next(t));
        Lane.said(fe, one(0x7E8, 0x6C, 0xFE), null, t);
        same("nor the same yes once more", fd, Lane.next(t));
        Lane.said(fd, one(0x7E8, 0x6C, 0xFD), null, t);
        same("third", go, Lane.next(t));
        Lane.said(go, NONE, null, t);
        check("then it listens", Lane.next(t) == null);
        Lane.said(go, NONE, null, t);
        same("and nothing leads on from there", 3, lane("step", null));
        // home, and back again, and this time it does not begin
        Lane.out(t);
        check("it owes the stop", Lane.owesStop(t + 500));
        Lane.next(t + 600);
        Lane.asked(t + 600);
        Lane.next(t + 600);
        Lane.said(fe, one(0x7E8, 0x6C, 0xFD), null, t + 650);
        check("the yes to the other packet is none: home", !Lane.in());
        check("the stop of before is still owed", Lane.owesStop(t + 1200));
        Lane.said(Lane.STOP, NONE, "the scan tool says CAN ERROR", t + 1300);
        check("one that did not get there is none", Lane.owesStop(t + 1300));
        Lane.said(Lane.STOP, NONE, null, t + 1400);
        check("this one is", !Lane.owesStop(t + 1400));
        lane("owesStop", true);
        check("after five seconds they are over by themselves", !Lane.owesStop(t + 6000));
        Lane.fresh();
        SystemClock.now = t + 6000;
    }

    // ---------- what comes first ----------

    private static void first() {
        // the launcher was killed while the starter turned
        long now = SystemClock.now;
        Rest.begun(now);
        check("after a start both motors rest once", Rest.STARTER.not(now + 5000) != null && Rest.PUMP.not(now + 5000) != null && Rest.PUMP.not(now + Rest.MS) == null && Rest.SPEED.not(now + 5000) == null);
        // "stop the engine"
        JobTests.Bench b = new JobTests.Bench(CABLE);
        Fans.start(Fans.HIGH, 5);
        b.r.run(2000, true);
        b.r.device.answers.put("6C 40 F1 AE 01 08 08 00 00 00 00", "6C F1 40 EE 01 E1");
        b.r.device.answers.put("6C 40 F1 AE 01 00 00 00 00 00 00", "6C F1 40 EE 01 E1");
        Trial.start("40 AE01080800000000", 5);
        b.r.run(1000, true);
        check("a light is on, the fans run: " + Trial.said + Fans.said, Trial.on() && Fans.runs());
        Job.yield("the car has a warning");
        b.r.run(600, true);
        check("a warning: off, but the fans run on: " + Trial.said, !Trial.on() && Trial.given() == Held.GIVEN && Trial.said.contains("the car has a warning") && Fans.runs());
        Fans.end("");
        b.r.run(1000, true);
        Job j = Job.begin(new ValveJob(1));
        until(b, () -> !b.m.valves.isEmpty(), 9000);
        // and the phone, while a job is on
        PhoneCar.Host was = PhoneCar.host;
        PhoneCar.host = (PhoneCar.Host) java.lang.reflect.Proxy.newProxyInstance(GateTests.class.getClassLoader(), new Class<?>[]{PhoneCar.Host.class}, (proxy, m, a) -> m.getReturnType() == boolean.class ? (Object) true : m.getReturnType() == long.class ? (Object) (-1L) : null);
        for (String what : new String[]{PhoneCar.LOCK, PhoneCar.TRUNK, PhoneCar.DOWN, PhoneCar.CODES, PhoneCar.SHOW}) same("the phone, a job is on: " + what, PhoneCar.JOB, PhoneCar.not(what));
        for (String what : new String[]{PhoneCar.END, PhoneCar.STILL, PhoneCar.HOLD}) check("but it may always end something: " + what, PhoneCar.not(what) == null);
        Job.yield("the car has a warning");
        check("a warning ends the job: " + j.said, j.state == Job.STOPPED && j.said.contains("the car has a warning"));
        long took = until(b, () -> b.m.valves.isEmpty(), 5000);
        check("and the valve is closed after " + took + " ms", took <= 600);
        check("the phone may again: " + PhoneCar.not(PhoneCar.CODES), PhoneCar.not(PhoneCar.CODES) == null);
        PhoneCar.host = was;
        b.over("first: ");
    }

    /** The trunk opens while the cable is with the engine for the shift light: it is asked for once after it, also on the road. */
    private static void trunk() {
        Rig r = LinkTests.car(CABLE);
        r.talk = Rig.DRIVES;
        LaneTests.rpm(r, 2000);
        LaneTests.Page p = new LaneTests.Page();
        Fast.shift(6200);
        r.run(3000, true);
        for (int i = 0; i < 60; i++) {
            LaneTests.rpm(r, 4000 + 20 * i);
            r.run(20, true);
        }
        check("over there", Lane.in());
        String ask = "6C 42 F1 2A 01 10";
        r.device.answers.put(ask, "6C F1 42 6A 10 80 00 7B 00 00 00");
        int asked = count(r.device.onBus, ask);
        r.events.clear();
        LaneTests.rpm(r, 3000);
        r.run(4000, true);
        check("asked for once: " + (count(r.device.onBus, ask) - asked), count(r.device.onBus, ask) - asked == 1);
        check("and it is open: " + r.events, r.events.contains("open " + CarState.TRUNK + " true"));
        p.stop();
        r.device.answers.put(ask, "6C F1 42 6A 10 00 00 7B 00 00 00");
        r.run(3000, true);
        LinkTests.clean("trunk: ", r);
    }

    /** After the key was off and on again the values out of packets are values too. */
    private static void shown() {
        CarState c = new CarState(quietEvents());
        long t = 1000000;
        c.frame(Signals.bytes("28 FF 40 06 07 0A 0A"), t);
        c.frame(Signals.bytes("88 1B 10 10 0D C9"), t + 100);
        check("the engine runs", c.rpmShown() > 800);
        c.frame(Signals.bytes("28 FF 40 06 00 0A 0A"), t + 5000);
        check("the key is off: nothing of before is shown", Double.isNaN(c.rpmShown()) && Double.isNaN(c.oilShown()));
        // an answer that was still on its way from the engine's own network
        c.engineSaid(800, 0x30, 0x7E, t + 5200);
        check("an answer from before the key: " + c.rpmShown() + " " + c.oilShown(), Double.isNaN(c.rpmShown()) && Double.isNaN(c.oilShown()) && Double.isNaN(c.rpmSince(t + 5100)));
        c.frame(Signals.bytes("28 FF 40 06 07 0A 0A"), t + 6000);
        c.engineSaid(2000, 0x4A, 0x7E, t + 7000);
        check("packets: " + c.rpmShown() + " " + c.oilShown(), c.rpmShown() == 2000 && c.oilShown() == 0x4A * 4 && c.rpmSince(t + 6500) == 2000);
        c.engineSaid(0, 0, 0x7E, t + 8000);
        check("and it stands again: " + c.rpmShown(), c.rpmShown() == 0 && c.oilShown() == 0);
    }

    /** The brake computer says its traction mode in two messages, one right after the other. The cable may miss the first one. */
    private static void oneWord() {
        CarState c = new CarState(quietEvents());
        long t = 1000000;
        c.frame(Signals.bytes("88 2B 28 87"), t);
        c.frame(Signals.bytes("8A EA 28 A0 9B 00"), t + 10);
        check("off, and known", c.tractionKnown());
        c.tractionDoubt();
        check("a press: not known", !c.tractionKnown());
        c.frame(Signals.bytes("8A EA 28 20 9B 00"), t + 5000);
        check("the second word alone is enough", c.tractionKnown());
        // competitive, on again without anybody hearing it, and off once more, of which one word is heard, the same as the last time
        for (String word : new String[]{"8A EA 28 A0 9B 00", "8A EB 60 A0 9B 00", "8A EA 28 20 9B 00"}) {
            final int[] mode = {0};
            c = new CarState((CarState.Events) java.lang.reflect.Proxy.newProxyInstance(GateTests.class.getClassLoader(), new Class<?>[]{CarState.Events.class}, (proxy, m, a) -> {
                if (m.getName().equals("traction")) mode[0] = (Integer) a[0];
                return m.getReturnType() == boolean.class ? (Object) false : null;
            }));
            for (String f : new String[]{"88 2B 28 87", "8A EA 28 A0 9B 00", "8A EA 28 A0 E8 00"}) c.frame(Signals.bytes(f), t);
            same("competitive", Car.COMPETITIVE, mode[0]);
            c.tractionDoubt();
            // it says that it is competitive again and again: that may be from before the press
            c.frame(Signals.bytes("8A EA 28 A0 E8 00"), t + 5000);
            check("not known", !c.tractionKnown());
            c.frame(Signals.bytes(word), t + 9000);
            same("the same word again: the one in between was missed", word.contains("A0 9B") ? Car.TC_OFF : Car.TC_ON, mode[0]);
            check("and it is known", c.tractionKnown());
        }
    }

    private static CarState.Events quietEvents() {
        return (CarState.Events) java.lang.reflect.Proxy.newProxyInstance(GateTests.class.getClassLoader(), new Class<?>[]{CarState.Events.class}, (proxy, m, a) -> m.getReturnType() == boolean.class ? (Object) false : null);
    }
}
