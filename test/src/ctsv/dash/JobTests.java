package ctsv.dash;

import static ctsv.dash.LinkTests.BOX_AND_CABLE;
import static ctsv.dash.LinkTests.CABLE;
import static ctsv.dash.LinkTests.KIND;
import static ctsv.dash.LinkTests.OLD_BOX;
import static ctsv.dash.LinkTests.V10;
import static ctsv.dash.LinkTests.V12;
import static ctsv.dash.LinkTests.car;
import static ctsv.dash.LinkTests.clean;
import static ctsv.dash.LinkTests.ecu;
import static ctsv.dash.Tests.check;
import static ctsv.dash.Tests.count;
import static ctsv.dash.Tests.same;

import android.os.SystemClock;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;

/** The step-by-step jobs, each to its end, and stopped at every place where it can stop. */
final class JobTests {
    private JobTests() {
    }

    static void all() {
        for (int kind : new int[]{CABLE, BOX_AND_CABLE}) {
            bleed(kind);
            bleedStops(kind);
            valves(kind);
            fobs(kind);
            options(kind);
            tires(kind);
            pedal(kind);
            steering(kind);
        }
        for (int kind = 0; kind < 3; kind++) {
            oil(kind);
            crank(kind);
        }
        oneAtATime();
        lists();
        for (int kind : new int[]{CABLE, BOX_AND_CABLE}) stubborn(kind);
        for (int kind = 0; kind < 3; kind++) for (int seed = 1; seed <= 12; seed++) anything(kind, seed);
    }

    static long until(Bench b, java.util.function.BooleanSupplier over, long most) {
        long t = SystemClock.now;
        while (!over.getAsBoolean() && SystemClock.now - t < most) b.r.run(20, true);
        return SystemClock.now - t;
    }

    /** What stays on when nobody takes care: a computer that never lets go by itself, answers that get lost, faults in the worst moment. */
    private static void stubborn(int kind) {
        String w = KIND[kind] + "stubborn, ";
        Bench b = new Bench(kind);
        b.m.clings = true;
        List<String> luck = b.r.device instanceof Rig.Tool ? ((Rig.Tool) b.r.device).luck : ((Rig.Box) b.r.device).luck;
        String hard = b.r.device instanceof Rig.Tool ? "BUS ERROR" : "changed";
        // a hard error on the wire while the pump runs, three times in a row in one drive: it does not wait for the next check's usual time
        for (int i = 0; i < 3; i++) {
            b.r.run(Rest.MS, true);
            Job j = Job.begin(new ValveJob(12));
            check(w + "the pump runs, " + i + ": " + j.said, until(b, () -> !b.m.valves.isEmpty(), 5000) < 5000);
            luck.add(hard);
            Sender.question(Sender.HEADLAMPS);
            long took = until(b, () -> b.m.valves.isEmpty(), 20000);
            System.out.println("a fault of the adapter while the pump runs, " + KIND[kind] + "given back after " + took + " ms");
            check(w + "a fault: given back after " + took + " ms", took <= 3000);
            b.r.run(3000, true);
            check(w + "and it says so: " + j.said, j.state == Job.STOPPED);
        }
        b.r.run(70000, true);
        // the wheels are not known any more: the pump does not go on
        Job j = pumping(b);
        check(w + "the pump runs", !b.m.valves.isEmpty());
        b.m.blind = true;
        long took = until(b, () -> b.m.valves.isEmpty(), 20000);
        check(w + "nobody says how fast the wheels turn: given back after " + took + " ms: " + j.said, took <= 3500 && j.said.contains(Job.BLIND));
        b.m.blind = false;
        b.r.run(1000, true);
        // the brake computer does not hear that it is over
        for (int missed = 1; missed <= 3; missed++) {
            j = Job.begin(new ValveJob(1));
            until(b, () -> !b.m.valves.isEmpty(), 5000);
            b.m.misses = missed;
            took = until(b, () -> b.m.valves.isEmpty(), 20000);
            check(w + "it misses " + missed + " of them: said again: " + took, took <= 7500);
            b.r.run(1500, true);
        }
        check(w + "and then the note of it is gone: " + b.note[0], b.note[0] == null);
        // nobody there at all: not for ever, everything else goes on
        j = Job.begin(new ValveJob(1));
        until(b, () -> !b.m.valves.isEmpty(), 5000);
        b.m.silentBrakes = true;
        b.r.run(9000, true);
        check(w + "nobody there: nothing else waits for that", !Sender.holding());
        CarDo.start(CarDo.LOCK);
        b.r.run(600, true);
        check(w + "the locks work", b.r.device.onBus.contains("8A C5 A4 A0 22") && b.r.device.onBus.contains("8A C5 A4 20 22"));
        check(w + "but it stays noted: " + b.note[0], b.note[0] != null && b.note[0].contains(JobList.VALVES_OFF));
        b.m.silentBrakes = false;
        took = until(b, () -> b.m.valves.isEmpty(), 20000);
        check(w + "and it is told as soon as it listens: " + took, took <= 6000);
        b.r.run(7000, true);
        check(w + "then the note goes: " + b.note[0], b.note[0] == null);

        // the key is turned to start while the throttle is held open
        String talk = b.r.talk;
        b.r.talk = Rig.STANDS;
        b.r.run(1500, true);
        Trial.start("10 AE148080000000", 10);
        b.r.run(1500, true);
        same(w + "the throttle is open", "8080000000", ecu(b.r).on("14"));
        b.r.talk = Rig.RUNS;
        b.r.run(700, true);
        check(w + "the engine starts: closed at once: " + Trial.said, ecu(b.r).on("14").isEmpty() && !Trial.on());
        b.r.talk = talk;

        // the engine computer says "not now" to what gives it back, while its packets are read
        LinkTests.Got g = new LinkTests.Got();
        Asks.Sub fast = Asks.watch(new String[]{"10 22000C"}, 0, g);
        b.r.run(2000, true);
        Trial.start("10 AE203000000000", 20);
        b.r.run(1500, true);
        ecu(b.r).offs = 8;
        Trial.stop("");
        took = until(b, () -> ecu(b.r).on.isEmpty(), 30000);
        check(w + "it says no to that: off after " + took + " ms", took <= 6000);
        b.r.run(3000, true);
        g.clear();
        b.r.run(2000, true);
        check(w + "and the values go on", g.n("10 22000C") > 10);
        fast.stop();

        // stopped while its write still waits in line behind a button: it does not go out afterwards
        String was = b.m.blocks.get("40 82");
        new Tests.BrakeBox(b.r) {
            @Override
            public void accept(String f) {
                super.accept(f);
                b.m.accept(f);
            }
        };
        b.r.run(500, true);
        j = Job.begin(new OptionJob("40 3C82", TPM, ON));
        until(b, () -> Job.now().step == 2, 5000);
        int bus = b.r.device.onBus.size();
        if (!b.m.blocks.get("40 82").equals(was)) check(w + "too fast for this test", false);
        j.stop("");
        b.r.run(3000, true);
        check(w + "stopped: nothing is written any more: " + b.r.device.onBus.subList(bus, b.r.device.onBus.size()), b.m.blocks.get("40 82").equals(was));
        j = Job.begin(new OilJob());
        b.until(j, Job.WAITS, 9000);
        int oil = ecu(b.r).oil;
        b.r.stalled = true;
        j.choose(0);
        j.stop("");
        b.r.stalled = false;
        b.r.deliver();
        b.r.run(3000, true);
        same(w + "nor in the engine computer", oil, ecu(b.r).oil);

        // the engine's codes are cleared only while it stands, also when that waited in line
        ecu(b.r).codes.add("04460010");
        Asks.once(Engine.ASK, g);
        b.r.run(1500, true);
        check(w + "asked to clear", Codes.clear("10"));
        Car.moves = true;
        b.r.run(4000, true);
        check(w + "it moves by then: not cleared: " + Codes.text("10"), !ecu(b.r).told.contains("04") && ecu(b.r).codes.size() == 1);
        Car.moves = false;
        b.r.run(3000, true);
        check(w + "nor later", !ecu(b.r).told.contains("04"));

        // the pedal calibration is left after its first step
        j = Job.begin(new PedalJob());
        j.choose(0);
        b.until(j, Job.WAITS, 5000);
        same(w + "nothing is given back yet", JobList.PEDAL_1, b.m.told.get(b.m.told.size() - 1));
        j.stop("the page was left");
        b.r.run(1500, true);
        check(w + "left after the first step: given back", b.m.told.get(b.m.told.size() - 1).equals(JobList.BRAKE_BACK) && b.note[0] == null);

        if (kind == CABLE) {
            // the tool does not take the word that makes it listen: no empty line at its prompt, it would say the last message again
            Rig.Tool t = (Rig.Tool) b.r.device;
            Trial.start("40 AE01010100000000", 1);
            for (int i = 0; i < 2000 && !b.r.device.onBus.get(b.r.device.onBus.size() - 1).equals("6C 40 F1 AE 01 01 01 00 00 00 00"); i++) b.r.run(2, true);
            t.takesNothing = true;
            for (int i = 0; i < 100 && b.r.adapter.lost() == null; i++) b.r.run(2, true);
            t.takesNothing = false;
            int n = t.wrote.size();
            b.r.adapter.close();
            same(w + "nothing is written when it is let go", n, t.wrote.size());
        } else {
            // the cable goes and comes back while the launcher hangs
            b.r.stalled = true;
            Rig.Ecu e = ecu(b.r);
            b.r.unplug("unplugged");
            b.r.plug(e);
            b.r.run(300, true);
            b.r.stalled = false;
            b.r.deliver();
            g.clear();
            Asks.Sub s = Asks.watch(new String[]{"10 220005"}, 300, g);
            b.r.run(9000, true);
            check(w + "gone and back in one moment: " + g.no, g.n("10 220005") > 5);
            s.stop();
        }
        // the next step comes up in the moment in which the last one is handed over
        Held h = new Held();
        long now = SystemClock.now;
        Held.Op o = h.hold(new String[]{"A"}, new String[]{"Z"}, 0, 9999, false, true, 0, "", now);
        h.kept(o);
        Held.Message m = h.next(now, false);
        h.turnTo(o, "B");
        check(w + "the last step does not go out any more", !h.begins(m) && h.next(now, false).text.equals("B"));
        if (kind == BOX_AND_CABLE) b.over(w);
        else Sender.onHeld = null;
    }

    /**
     * Whatever happens in whatever order: pages, tests, fans, jobs and buttons, and at the same time a busy network, a computer that
     * says nothing, a cable that restarts or is pulled out, the key, a car that moves, a launcher that hangs. Afterwards nothing is on in
     * the car, nothing went out that is not on a list, and the tool was never told something in the wrong moment.
     */
    /** The engine idles, or stands. */
    static void turns(Bench b, boolean on) {
        b.r.off();
        if (!on) return;
        b.r.talk = "88 1B 10 10 0C 80";
        b.r.device.answers.put(Sender.RPM, b.r.talk);
        Rig.Tool t = b.r.cable != null ? b.r.cable : b.r.device instanceof Rig.Tool ? (Rig.Tool) b.r.device : null;
        if (t != null && t.ecu != null) t.ecu.values.put("000C", "0C80");
        else if (b.m.before instanceof Rig.Ls6) ((Rig.Ls6) b.m.before).values.put("000C", "0C 80");
    }

    private static void anything(int kind, int seed) {
        String w = KIND[kind] + "anything, " + seed + ": ";
        java.util.Random dice = new java.util.Random(seed * 100 + kind);
        Bench b = new Bench(kind);
        Rig r = b.r;
        final String[] owed = {null};
        Sender.onEngine = (what, k) -> {
            owed[0] = what;
            if (k != null) k.run();
        };
        b.m.clings = dice.nextBoolean();
        Rig.Ls6 old = kind == OLD_BOX ? (Rig.Ls6) b.m.before : null;
        Rig.Ecu e = old != null ? null : ecu(r);
        ArrayList<Asks.Sub> subs = new ArrayList<Asks.Sub>();
        String[] asks = {"10 22000C", "10 220005", "10 221470", "28 2A0120", "28 2A0121", "40 3C82", "86 2A0118", "99 2A0110", "10 1A6D", "10 22119F"};
        String[] tests = old != null ? new String[]{"10 AE01000020200000", "10 AE01404000000000", "40 AE01080800000000", "99 AE02808000000000"}
                : new String[]{"10 AE203000000000", "10 AE1800000800FF", "40 AE01080800000000", "99 AE02808000000000"};
        LinkTests.Got g = new LinkTests.Got();
        long held = 0, most = 0;
        for (int i = 0; i < 220; i++) {
            switch (dice.nextInt(24)) {
                case 0: case 1: case 2:
                    subs.add(Asks.watch(new String[]{asks[dice.nextInt(asks.length)], asks[dice.nextInt(asks.length)]}, new int[]{0, 100, 500, 2000}[dice.nextInt(4)], g));
                    break;
                case 3: case 4:
                    if (!subs.isEmpty()) subs.remove(dice.nextInt(subs.size())).stop();
                    break;
                case 5: case 6:
                    Trial.start(tests[dice.nextInt(tests.length)], 1 + dice.nextInt(20));
                    break;
                case 7:
                    Trial.stop("");
                    break;
                case 8:
                    Fans.start(1 + dice.nextInt(2), 1 + dice.nextInt(3));
                    break;
                case 9:
                    Fans.end("");
                    break;
                case 10: case 11:
                    Job.begin(new Job[]{new BleedJob(), new ValveJob(dice.nextInt(13)), new FobJob(), new LearnJob(), new CrankJob(), new PedalJob(), new OilJob(), new OptionJob("40 3C82", TPM, dice.nextBoolean() ? ON : NONE),
                            new TractionJob(), new SelfTestJob(), LevelJob.speed(), LevelJob.spark(), new RotateJob(new int[]{2, 3, 0, 1})}[dice.nextInt(13)]);
                    // the engine as this one wants it, most of the time
                    if (dice.nextInt(4) > 0) turns(b, Job.now() instanceof CrankJob || Job.now() instanceof LevelJob);
                    break;
                case 12: case 13: case 14:
                    if (Job.busy() && Job.now().state == Job.WAITS) Job.now().choose(dice.nextInt(4) == 0 && Job.now().choices.length > 1 ? 1 : 0);
                    if (dice.nextInt(6) == 0) Fast.shift(dice.nextBoolean() ? 2500 : 0);
                    break;
                case 15:
                    if (Job.busy()) Job.now().stop("");
                    break;
                case 16:
                    CarDo.start(dice.nextBoolean() ? CarDo.LOCK : CarDo.UNLOCK);
                    break;
                case 17:
                    // and sometimes the wire has a real fault
                    if (dice.nextInt(5) == 0) (r.device instanceof Rig.Tool ? ((Rig.Tool) r.device).luck : ((Rig.Box) r.device).luck).add(r.device instanceof Rig.Tool ? "BUS ERROR" : "changed");
                    for (int k = dice.nextInt(5); k > 0; k--) if (kind == CABLE) ((Rig.Tool) r.device).luck.add("BUS BUSY");
                    else ((Rig.Box) r.device).luck.add("busy");
                    break;
                case 18:
                    if (e != null) for (int k = dice.nextInt(4); k > 0; k--) (r.cable != null ? r.cable : (Rig.Tool) r.device).canLuck.add(dice.nextBoolean() ? "CAN ERROR" : "BUS BUSY");
                    break;
                case 19:
                    if (old != null) old.silent = !old.silent;
                    else e.silent = !e.silent;
                    break;
                case 20:
                    b.m.silentBrakes = !b.m.silentBrakes;
                    break;
                case 21:
                    // the plug, or the key
                    if (dice.nextInt(3) == 0) {
                        key(b, false, dice.nextInt(900));
                        r.run(dice.nextInt(2000), false);
                        key(b, true, 100);
                    } else if (r.own != null && dice.nextBoolean()) {
                        r.unplug("unplugged");
                        r.run(dice.nextInt(3000), true);
                        r.plug(e);
                    } else {
                        Sender.disconnected();
                        r.run(dice.nextInt(500), true);
                        Sender.newPort();
                        Sender.connected();
                    }
                    break;
                case 22:
                    Car.moves = dice.nextInt(3) == 0;
                    break;
                default:
                    // the launcher's own thread is busy for a moment
                    r.stalled = true;
                    r.run(dice.nextInt(800), true);
                    r.stalled = false;
                    r.deliver();
            }
            r.run(dice.nextInt(1500), true);
            if (!b.m.valves.isEmpty() && b.m.valves.endsWith("FF 00")) held += 1;
            most = Math.max(most, r.device instanceof Rig.Tool ? ((Rig.Tool) r.device).goneMost : 0);
            if (r.broken != null) break;
        }
        same(w + "the adapter goes on", null + "", r.broken + "");
        // everybody is well again, nobody wants anything any more
        for (Asks.Sub s : subs) s.stop();
        if (Job.busy()) Job.now().stop("");
        Trial.stop("");
        Fans.end("");
        Car.moves = false;
        b.m.silentBrakes = false;
        if (r.cable != null) r.cable.canLuck.clear();
        if (r.device instanceof Rig.Tool) ((Rig.Tool) r.device).canLuck.clear();
        if (r.device instanceof Rig.Tool) ((Rig.Tool) r.device).luck.clear();
        else ((Rig.Box) r.device).luck.clear();
        if (old != null) old.silent = false;
        else e.silent = false;
        if (r.cable == null && kind == BOX_AND_CABLE) r.plug(e);
        // the longest pause after faults in a row is five minutes
        r.run(320000, true);
        check(w + "nothing is on in the engine: " + (old != null ? old.on : e.on) + owed[0], (old != null ? old.on : e.on).isEmpty() && owed[0] == null);
        check(w + "nor in the body: " + b.m.valves + b.note[0], b.m.valves.isEmpty() && !b.m.fobs && !b.m.learns && b.note[0] == null && !Sender.holding());
        // only the launcher itself still looks at a door now and then
        for (int i = 0; i < 50 && Asks.any(); i++) r.run(100, true);
        check(w + "nobody asks", !Asks.any() && !Job.busy() && !Trial.on() && Fans.on() == Fans.OFF);
        // and everything works, after a turn of the key at the latest: three real faults in a drive are enough for the launcher
        key(b, false, 3000);
        key(b, true, 15000);
        g.clear();
        Asks.Sub s = Asks.watch(new String[]{"10 22000C", "28 2A0120"}, 300, g);
        r.run(14000, true);
        check(w + "it all works again: " + g.n("10 22000C") + ", " + g.n("28 2A0120") + g.no + Sender.sendNot() + Engine.not(), g.n("10 22000C") >= 6 && g.n("28 2A0120") >= 6);
        s.stop();
        Sender.onEngine = null;
        b.over(w);
    }

    /** The body's computers as far as the jobs need them. */
    static final class Modules implements java.util.function.Consumer<String> {
        final Rig r;
        final int[] wheels = new int[4];
        /** the relay of the brake valves, wanted and on; a trouble code the brakes have now, 0 = none */
        int relay = 0xC0, code;
        boolean refuses, silent, silentBrakes;
        /** it does not let go by itself; says nothing about the wheels; misses so many messages that give something back */
        boolean clings, blind;
        int misses;
        /** what the brake computer holds, since when, and everything it was told, with the time */
        String valves = "";
        final ArrayList<String> told = new ArrayList<String>();
        final ArrayList<Long> toldAt = new ArrayList<Long>();
        long hereAt;
        /** the keyless entry computer learns fobs; how many it has taken */
        boolean fobs, learns;
        int taken;
        String[] ids = {"11 22 33", "44 55 66", "77 88 99", "AA BB CC"};
        /** somebody is on the brake pedal; it makes its own test until then, and finds this code in it */
        boolean pedal;
        long selfUntil;
        int finds;
        final HashMap<String, String> blocks = new HashMap<String, String>();
        /** it says yes to a write and keeps the old */
        boolean keeps;
        final java.util.function.Consumer<String> before;

        Modules(Rig r) {
            this.r = r;
            before = r.device.module;
            r.device.module = this;
            r.device.answers.remove(Rig.Device.MODE);
            blocks.put("40 80", "FF FF 01 0E 93 00");
            blocks.put("40 82", "FF FF 01 27 93 00");
            blocks.put("40 83", "F0 F0 40 80 80 00");
            // these three as a real 2006 said them on 12/26/2026: the first is only three bytes long
            blocks.put("42 80", "F8 00 03");
            blocks.put("42 8A", "00 F0 F0 F0 F0 F0");
            blocks.put("42 8B", "00 F0 F0 F0 F0 F0");
        }

        void say(String f) {
            r.device.hear(f);
        }

        @Override
        public void accept(String f) {
            if (before != null) before.accept(f);
            // the computers let go by themselves when nobody says that he is there
            if (SystemClock.now - hereAt > 5000 && !clings) {
                valves = "";
                fobs = learns = false;
            }
            if (f.isEmpty() || silent) return;
            if (f.equals(JobList.SELF_TEST)) {
                told.add(f);
                toldAt.add(SystemClock.now);
                // only when nobody else has control of it, and nobody is on the pedal
                if (valves.isEmpty() && !pedal) {
                    selfUntil = SystemClock.now + 2500;
                    if (finds != 0) code = finds;
                }
            }
            if (f.equals(TestList.HERE) || f.equals(JobList.FOBS_HERE)) hereAt = SystemClock.now;
            if (f.length() < 11 || !f.startsWith(" F1 ", 5)) return;
            String who = f.substring(3, 5), d = f.substring(9), yes = "6C F1 " + who + " ";
            if (who.equals("28")) {
                if (silentBrakes || (blind && d.equals("2A 01 20"))) return;
                if ((d.equals("20") || d.equals("AE 01 85 00 00 00 00 00")) && misses-- > 0) return;
                if (d.startsWith("AE") || d.equals("20")) {
                    told.add(f);
                    toldAt.add(SystemClock.now);
                    hereAt = SystemClock.now;
                }
                if (d.equals("2A 01 20")) say(yes + "6A 20 " + Signals.hex(wheels) + " 00 00");
                else if (d.equals("2A 01 21")) say(yes + "6A 21 00 " + (pedal ? "07" : "06") + " 00 " + Signals.hex(relay | (valves.endsWith("FF 00") ? 0x30 : 0)) + " A0 00");
                else if (d.equals("2A 01 60")) say(yes + "6A 60 " + (valves.isEmpty() ? "00 00" : valves.substring(3, 8)) + " 00 00 00 00");
                else if (d.equals("2A 01 42")) say(yes + "6A 42 53 27 FF 88 80 00");
                else if (d.equals("19 02 FF 00")) say(yes + "59 " + (code == 0 ? "00 00 52" : Signals.hex(code >> 8) + " " + Signals.hex(code & 255) + " 02"));
                else if (d.equals("20")) {
                    valves = "";
                    say(yes + "60");
                } else if (d.startsWith("AE") && refuses) say(yes + "7F " + d.substring(0, 17) + " 22");
                else if (d.startsWith("AE 01")) {
                    valves = d.substring(6);
                    say(yes + "EE 01 00");
                } else if (d.startsWith("AE 02")) say(yes + "EE 02 00");
                return;
            }
            if (who.equals("86")) {
                if (d.startsWith("AE 01 80")) {
                    fobs = d.startsWith("AE 01 80 80") && !refuses;
                    hereAt = SystemClock.now;
                    if (fobs) {
                        say("28 C7 86 A0 12");
                        say("28 C7 86 A0 15");
                    }
                } else if (d.startsWith("AE 01 02")) {
                    learns = d.startsWith("AE 01 02 02") && !refuses;
                    hereAt = SystemClock.now;
                    say(yes + (refuses ? "7F AE 01 22" : "EE 01 00"));
                } else if (d.equals("2A 01 18")) say(yes + "6A 18 " + (learns ? "01" : "00") + " 00 00");
                else if (d.equals("3C 9C")) say(yes + "7C 9C " + ids[0] + " " + ids[1]);
                else if (d.equals("3C 9D")) say(yes + "7C 9D " + ids[2] + " " + ids[3]);
                else if (d.startsWith("3B 9")) {
                    int k = d.startsWith("3B 9C") ? 0 : 2;
                    LinkTests.written.add(f);
                    if (refuses) {
                        say(yes + "7F " + d.substring(0, 5) + " 31");
                        return;
                    }
                    if (!keeps) {
                        ids[k] = d.substring(6, 14);
                        ids[k + 1] = d.substring(15);
                    }
                    say(yes + "7B " + d.substring(3, 5));
                }
                return;
            }
            String block = who + " " + (d.length() >= 5 ? d.substring(3, 5) : "");
            if (d.length() == 5 && d.startsWith("3C ") && blocks.containsKey(block)) say(yes + "7C " + d.substring(3) + " " + blocks.get(block));
            else if (d.startsWith("3B ") && blocks.containsKey(block)) {
                LinkTests.written.add(f);
                if (refuses) {
                    say(yes + "7F " + d.substring(0, 5) + " 33");
                    return;
                }
                if (!keeps) blocks.put(block, d.substring(6));
                say(yes + "7B " + d.substring(3, 5));
            }
        }

        /** both messages of a fob, when it learns */
        void fob() {
            if (!fobs) return;
            taken++;
            say("28 C7 86 A0 15");
            r.run(400, true);
            say("28 C7 86 A0 12");
        }
    }

    /** The radio's storage: what was put on it, and whether it takes anything. */
    static final class Paper implements Job.Shelf {
        final HashMap<String, String> kept = new HashMap<String, String>();
        boolean broken;

        @Override
        public String get(String name) {
            return kept.get(name);
        }

        @Override
        public void put(String name, String value, Runnable done) {
            if (broken) return;
            kept.put(name, value);
            done.run();
        }
    }

    static final class Bench {
        final Rig r;
        final Modules m;
        final Paper paper = new Paper();
        final String[] note = {null};

        Bench(int kind) {
            r = car(kind).off();
            m = new Modules(r);
            Job.shelf = paper;
            Sender.onHeld = (what, k) -> {
                note[0] = what;
                if (k != null) k.run();
            };
            r.run(500, true);
        }

        /** Until it is in this state, for so many ms at most. */
        boolean until(Job j, int state, long most) {
            for (long t = 0; t < most && j.state != state; t += 100) r.run(100, true);
            return j.state == state;
        }

        /** Until it waits for the driver with these words, and the first button then. */
        boolean go(Job j, String words) {
            for (int t = 0; t < 450 && !(j.state == Job.WAITS && j.todo.contains(words)) && j.state < Job.DONE; t++) r.run(100, true);
            boolean there = j.state == Job.WAITS && j.todo.contains(words);
            if (there) j.choose(0);
            else System.out.println("    waited for \"" + words + "\", it says: " + j.state + " " + j.todo + j.said);
            return there;
        }

        void over(String when) {
            Sender.onHeld = null;
            r.run(1000, true);
            clean(when, r);
        }
    }

    // ---------- brakes ----------

    /** Up to the moment in which the pump runs at the first wheel. */
    static Job pumping(Bench b) {
        Job j = Job.begin(new BleedJob());
        b.go(j, "Bleed the brakes the usual way");
        b.go(j, "Somebody pumps");
        b.r.run(3000, true);
        return j;
    }

    private static void bleed(int kind) {
        String w = KIND[kind] + "brake bleed, ";
        Bench b = new Bench(kind);
        Job j = Job.begin(new BleedJob());
        check(w + "it waits for the driver: " + j.todo, j.state == Job.WAITS && j.choices.length == 2 && j.steps == 4 && Job.busy() && !j.tried);
        check(w + "nothing goes out before he has said go", b.m.told.isEmpty());
        String[] where = {"right rear", "left rear", "left front", "right front"};
        boolean ok = b.go(j, "right rear bleed screw");
        for (int i = 0; i < 4 && ok; i++) {
            ok = b.go(j, "Somebody pumps");
            same(w + "which wheel", i + 1, j.step);
            int from = b.m.told.size();
            b.r.run(1500, true);
            check(w + where[i] + ": it works, with the time that is left: " + j.left(), j.state == Job.WORKS && j.left() > 20000 && j.left() <= 24000 && j.todo.contains("Pump"));
            ok = b.go(j, "Foot off");
            List<String> cmds = new ArrayList<String>(b.m.told.subList(from, b.m.told.size()));
            List<Long> at = b.m.toldAt.subList(from, b.m.toldAt.size());
            ArrayList<String> want = new ArrayList<String>();
            for (int round = 0; round < 4; round++) want.addAll(Arrays.asList(JobList.ROUND[i]));
            want.add(JobList.BRAKE_BACK);
            same(w + where[i] + ": the four steps, four times, and given back", want, cmds);
            boolean times = cmds.size() == 17;
            for (int k = 0; k < 16 && times; k++) times = at.get(k + 1) - at.get(k) >= JobList.ROUND_MS[k % 4] - 200 && at.get(k + 1) - at.get(k) <= JobList.ROUND_MS[k % 4] + 700;
            check(w + where[i] + ": each as long as it should: " + at.stream().map(t -> t - at.get(0)).collect(java.util.stream.Collectors.toList()), times);
            check(w + "nothing is held in between", b.m.valves.isEmpty() && !Sender.holding());
            if (i < 3) ok &= b.go(j, "Close the " + where[i] + " bleed screw");
        }
        check(w + "all four", b.until(j, Job.DONE, 20000) && j.said.contains("All four"));
        same(w + "eight looks for trouble codes and the first", 9, count(b.r.device.onBus, JobList.BRAKE_CODES));
        check(w + "the wheels are not looked at any more", !Asks.any() && !Job.busy());
        b.over(w);
    }

    private static void bleedStops(int kind) {
        String w = KIND[kind] + "brake bleed, ";
        // nobody knows whether it stands, or it moves
        Bench b = new Bench(kind);
        b.r.device.hear("88 29 10 02 03 00");
        b.r.run(100, true);
        Job j = Job.begin(new BleedJob());
        j.choose(0);
        check(w + "not while it moves: " + j.said, j.state == Job.STOPPED && j.said.contains(Trial.MOVES) && b.m.told.isEmpty());
        b.r.device.hear("88 29 10 02 00 00");
        b.r.run(1000, true);

        // it begins to move while the pump runs: said by its speed, by the wheels, by the GPS, and the launcher hangs on top of it
        for (int how = 0; how < 5; how++) {
            j = pumping(b);
            check(w + "it runs: " + j.said + j.todo, !b.m.valves.isEmpty());
            long t = SystemClock.now;
            if (how == 0) b.r.device.hear("88 29 10 02 01 00");
            else if (how == 1) b.m.wheels[0] = b.m.wheels[1] = 2;
            else if (how == 2) b.m.wheels[1] = b.m.wheels[2] = 1;
            else if (how == 3) Car.moves = true;
            else b.m.wheels[0] = b.m.wheels[2] = b.m.wheels[3] = 1;
            int most = 0;
            while (!b.m.valves.isEmpty() && most++ < 300) {
                if (how == 0) b.r.device.hear("88 29 10 02 01 00");
                b.r.run(10, true);
            }
            long took = SystemClock.now - t;
            System.out.println("the car moves during a brake bleed, " + KIND[kind] + new String[]{"its speed", "both front wheels", "one front, one rear", "the GPS", "three wheels"}[how] + ": given back after " + took + " ms");
            check(w + "it moves: given back after " + took + " ms", took <= (how == 0 || how == 3 ? 600 : 1000));
            b.r.run(200, true);
            check(w + "and it says why: " + j.said, j.state == Job.STOPPED && j.said.contains("the car moves"));
            Car.moves = false;
            Arrays.fill(b.m.wheels, 0);
            b.r.device.hear("88 29 10 02 00 00");
            b.r.run(3000, true);
        }
        // one wheel in the air is turned by hand
        j = pumping(b);
        b.m.wheels[3] = 5;
        b.r.run(3000, true);
        check(w + "one wheel alone is somebody's hand", j.state == Job.WORKS && !b.m.valves.isEmpty());
        b.m.wheels[3] = 0;

        // the driver stops it
        j.stop("");
        b.r.run(600, true);
        check(w + "stopped: " + j.said, j.state == Job.STOPPED && b.m.valves.isEmpty() && b.m.told.get(b.m.told.size() - 1).equals(JobList.BRAKE_BACK));
        b.r.run(1000, true);

        // a trouble code, before and in the middle
        b.m.code = 0x4161;
        j = Job.begin(new BleedJob());
        j.choose(0);
        check(w + "a trouble code: " + j.said, b.until(j, Job.STOPPED, 8000) && j.said.contains("C0161"));
        b.m.code = 0;
        j = pumping(b);
        b.m.code = 0x4161;
        check(w + "one that comes in the middle: " + j.said, b.until(j, Job.STOPPED, 40000) && j.said.contains("C0161") && b.m.valves.isEmpty());
        b.m.code = 0;
        b.r.run(1000, true);

        // it says no; it says nothing any more
        b.m.refuses = true;
        j = Job.begin(new BleedJob());
        b.go(j, "Bleed the brakes");
        b.go(j, "Somebody pumps");
        check(w + "refused: " + j.said, b.until(j, Job.STOPPED, 5000) && j.said.contains("said no"));
        b.m.refuses = false;
        b.r.run(1500, true);
        j = pumping(b);
        b.m.silentBrakes = true;
        check(w + "silent in the middle: " + j.said, b.until(j, Job.STOPPED, 9000) && (j.said.contains("does not answer") || j.said.contains(Job.BLIND)));
        b.r.run(3000, true);
        b.m.silentBrakes = false;
        b.m.valves = "";
        j = Job.begin(new BleedJob());
        b.m.silentBrakes = true;
        j.choose(0);
        check(w + "silent from the start: " + j.said, b.until(j, Job.STOPPED, 12000) && j.said.contains("how fast the wheels turn"));
        b.m.silentBrakes = false;
        b.r.run(1000, true);

        // the battery
        LowBatteryAt(b, V10);
        String talk = b.r.talk;
        b.r.talk = Rig.STANDS;
        b.r.run(500, true);
        j = Job.begin(new BleedJob());
        j.choose(0);
        check(w + "a low battery: " + j.said, j.state == Job.STOPPED && j.said.contains("10.8 V"));
        LowBatteryAt(b, V12);
        b.r.run(500, true);
        j = pumping(b);
        LowBatteryAt(b, V10);
        check(w + "a battery that gets low: " + j.said, b.until(j, Job.STOPPED, 22000) && j.said.contains("10.8 V"));
        b.r.run(600, true);
        check(w + "given back", b.m.valves.isEmpty());
        LowBatteryAt(b, V12);
        b.r.talk = talk;
        b.r.run(1000, true);

        // the launcher hangs: the reader's thread gives it back
        j = pumping(b);
        b.r.stalled = true;
        long t = SystemClock.now;
        while (!b.m.valves.isEmpty() && SystemClock.now - t < 6000) {
            SystemClock.now += 10;
            if (SystemClock.now % 100 == 0) b.r.device.hear(b.r.talk);
            b.m.hereAt = SystemClock.now;
            Sender.turn(b.r.adapter, SystemClock.now, Rig.talking());
            b.r.adapter.poll(SystemClock.now);
        }
        check(w + "the launcher hangs: given back after " + (SystemClock.now - t) + " ms", SystemClock.now - t <= 2300);
        b.r.stalled = false;
        b.r.deliver();
        b.r.run(1000, true);
        check(w + "and it says so: " + j.said, j.state == Job.STOPPED);

        // the plug, and the next connection; the note is there from before the first message
        j = pumping(b);
        same(w + "noted", JobList.BRAKE_BACK, b.note[0]);
        Sender.disconnected();
        b.r.run(300, true);
        check(w + "unplugged: " + j.said, j.state == Job.STOPPED);
        int at = b.m.told.size();
        Sender.connected();
        b.r.run(12000, true);
        check(w + "plugged in again: given back: " + b.m.told.subList(at, b.m.told.size()), b.m.told.subList(at, b.m.told.size()).equals(Arrays.asList(JobList.BRAKE_BACK)) && b.note[0] == null);

        // the key
        j = pumping(b);
        b.r.parked = CarLink.parked = true;
        KeyOff.radio(true);
        b.r.run(700, true);
        check(w + "the key goes off: " + j.said, j.state == Job.STOPPED && b.m.valves.isEmpty() && j.said.contains("the key is off"));
        b.r.parked = CarLink.parked = false;
        b.r.run(1000, true);
        b.over(w + "stops, ");
    }

    private static void LowBatteryAt(Bench b, String v) {
        b.r.device.answers.put("C9 72 F1 08", v);
        b.r.device.hear(v);
    }

    private static void valves(int kind) {
        String w = KIND[kind] + "valves, ";
        Bench b = new Bench(kind);
        for (int i = 0; i < JobList.VALVES.length; i++) {
            int from = b.m.told.size();
            Job j = Job.begin(new ValveJob(i));
            for (int t = 0; t < 40 && b.m.valves.isEmpty(); t++) b.r.run(100, true);
            check(w + j.name + " is on: " + j.said, JobList.valve(i).endsWith(b.m.valves) && !b.m.valves.isEmpty());
            check(w + "for five seconds at most: " + j.left(), j.left() > 0 && j.left() <= ValveJob.ON_MS);
            check(w + j.name + ": " + j.said, b.until(j, Job.DONE, 7000) && j.said.contains("showed it"));
            b.r.run(700, true);
            same(w + j.name + ", on, off, given back", Arrays.asList(JobList.valve(i), JobList.VALVES_OFF, JobList.BRAKE_BACK), b.m.told.subList(from, b.m.told.size()));
            check(w + "about five seconds", b.m.toldAt.get(from + 1) - b.m.toldAt.get(from) >= 4800 && b.m.toldAt.get(from + 1) - b.m.toldAt.get(from) <= 5800);
        }
        // the relay, a code, moving, stopped
        b.m.relay = 0x80;
        Job j = Job.begin(new ValveJob(0));
        check(w + "the relay is off: " + j.said, b.until(j, Job.STOPPED, 6000) && j.said.contains("relay"));
        b.m.relay = 0xC0;
        b.m.code = 0x4245;
        j = Job.begin(new ValveJob(0));
        check(w + "a trouble code: " + j.said, b.until(j, Job.STOPPED, 6000) && j.said.contains("C0245"));
        b.m.code = 0;
        Car.moves = true;
        int from = b.m.told.size();
        j = Job.begin(new ValveJob(12));
        check(w + "it moves: " + j.said, j.state == Job.STOPPED && j.said.contains(Trial.MOVES));
        Car.moves = false;
        // the pump has just run: it rests for ten seconds, and the valves do not have to
        j = Job.begin(new ValveJob(12));
        check(w + "the pump rests: " + j.said, j.state == Job.STOPPED && j.said.contains("has to rest. Again in "));
        b.r.run(10000, true);
        j = Job.begin(new ValveJob(12));
        b.r.run(2500, true);
        check(w + "the pump runs", b.m.valves.endsWith("FF 00"));
        b.m.wheels[0] = b.m.wheels[1] = 1;
        b.r.run(1000, true);
        check(w + "it moves in the middle: " + j.said, b.m.valves.isEmpty() && j.state == Job.STOPPED && j.said.contains("the car moves"));
        Arrays.fill(b.m.wheels, 0);
        b.r.run(1000, true);
        b.m.refuses = true;
        j = Job.begin(new ValveJob(3));
        check(w + "it says no: " + j.said, b.until(j, Job.STOPPED, 6000) && j.said.contains("said no"));
        b.m.refuses = false;
        check(w + "from the book's own test", ValveJob.of("28 AE01850C00000000") != null && ValveJob.of("28 AE01850C00000000").name.equals("Right front outlet") && ValveJob.of("28 AE0185FF00000000") == null);
        b.over(w);
    }

    // ---------- fobs, options, tires ----------

    private static void fobs(int kind) {
        String w = KIND[kind] + "fobs, ";
        Bench b = new Bench(kind);
        Job j = Job.begin(new FobJob());
        same(w + "how many", Arrays.asList("1", "2", "3", "4", "Stop"), Arrays.asList(j.choices));
        j.choose(1);
        check(w + "the text: " + j.todo, j.state == Job.WAITS && j.todo.contains("both") || j.todo.contains("all 2"));
        b.r.device.hear("28 C7 86 A0 12");
        b.r.device.hear("28 C7 86 A0 15");
        j.choose(0);
        b.r.run(2500, true);
        check(w + "the car learns, and asks for the first: " + j.todo, b.m.fobs && j.todo.startsWith("Fob 1 of 2") && j.left() > 25000);
        b.m.fob();
        b.r.run(700, true);
        check(w + "taken: " + j.todo, j.todo.contains("Fob 1 is known"));
        b.r.run(4500, true);
        check(w + "the next: " + j.todo, j.state == Job.WAITS && j.step == 1);
        j.choose(0);
        // nobody presses
        b.r.run(31000, true);
        check(w + "nothing came: " + j.todo, j.state == Job.WAITS && j.choices[0].equals("Try again") && b.m.fobs);
        j.choose(0);
        // half a fob is none
        b.r.device.hear("28 C7 86 A0 12");
        b.r.run(3000, true);
        check(w + "one of the two alone is none", j.todo.startsWith("Fob 2"));
        b.m.fob();
        check(w + "both: " + j.said, b.until(j, Job.DONE, 8000) && j.said.contains("2 fobs"));
        b.r.run(700, true);
        check(w + "the car learns no more", !b.m.fobs && b.r.device.onBus.contains(JobList.FOBS_OFF));
        int here = count(b.r.device.onBus, JobList.FOBS_HERE);
        check(w + "we are here, every 2.5 s: " + here, here >= 14);
        // stopped, and a computer that is not there
        j = Job.begin(new FobJob());
        j.choose(0);
        j.choose(0);
        b.r.run(2000, true);
        j.stop("the page was left");
        b.r.run(700, true);
        check(w + "left in the middle: " + j.said, !b.m.fobs && j.said.contains("the page was left"));
        b.m.silent = true;
        int bus = b.r.device.onBus.size();
        j = Job.begin(new FobJob());
        j.choose(0);
        j.choose(0);
        check(w + "nobody there: " + j.said, b.until(j, Job.STOPPED, 33000) && j.said.contains("did not say that it is ready"));
        b.r.run(800, true);
        check(w + "and ended there too", b.r.device.onBus.lastIndexOf(JobList.FOBS_OFF) > bus);
        b.over(w);
    }

    static final int[] TPM = {0, 0, 0, 0, 8, 0}, ON = TPM, NONE = new int[6];

    private static void options(int kind) {
        String w = KIND[kind] + "options, ";
        Bench b = new Bench(kind);
        String was = b.m.blocks.get("40 82");
        Job j = Job.begin(new OptionJob("40 3C82", TPM, ON));
        check(w + "saved: " + j.said, b.until(j, Job.DONE, 9000) && j.said.contains("Saved"));
        same(w + "only that bit", "FF FF 01 27 9B 00", b.m.blocks.get("40 82"));
        same(w + "what it was is kept", was, b.paper.kept.get("option 40 82"));
        check(w + "and can be put back", OptionJob.canBack("40 3C82") && !OptionJob.canBack("40 3C83"));
        // the first one stays on paper
        j = Job.begin(new OptionJob("40 3C82", new int[]{0, 0, 0, 0, 1, 0}, NONE));
        check(w + "another one in the same block: " + j.said, b.until(j, Job.DONE, 9000));
        same(w + "both", "FF FF 01 27 9A 00", b.m.blocks.get("40 82"));
        same(w + "what it was at first is still kept", was, b.paper.kept.get("option 40 82"));
        j = Job.begin(new OptionJob("40 3C82", TPM, ON));
        check(w + "there already: " + j.said, b.until(j, Job.DONE, 6000) && j.said.contains("already"));
        j = Job.begin(OptionJob.back("40 3C82"));
        check(w + "put back: " + j.said, b.until(j, Job.DONE, 9000));
        same(w + "as it was", was, b.m.blocks.get("40 82"));
        // three bytes at once
        j = Job.begin(new OptionJob("42 3C8A", new int[]{0xF0, 0, 0xF0, 0, 0xF0, 0}, new int[]{0x80, 0, 0, 0, 0xF0, 0}));
        check(w + "a choice in three bytes: " + j.said, b.until(j, Job.DONE, 9000));
        same(w + "all three", "80 F0 00 F0 F0 F0", b.m.blocks.get("42 8A"));
        // not on the list
        String before = b.m.blocks.toString();
        for (Job n : new Job[]{new OptionJob("40 3C82", new int[]{0, 0, 0, 0, 0x10, 0}, NONE), new OptionJob("40 3C82", TPM, new int[]{0, 0, 0, 0, 9, 0}), new OptionJob("40 3C01", TPM, ON), new OptionJob("58 3C80", TPM, ON),
                new OptionJob(null, null, null), new OptionJob("40 3C80", TPM, NONE), OptionJob.back("40 3C83")}) {
            Job.begin(n);
            b.r.run(1500, true);
            check(w + "not known, not written: " + n.said, n.state == Job.STOPPED);
        }
        same(w + "and nothing changed", before, b.m.blocks.toString());
        // it keeps the old, it says no, it says nothing, the storage takes nothing
        b.m.keeps = true;
        j = Job.begin(new OptionJob("40 3C82", TPM, ON));
        check(w + "the car says yes and keeps the old: " + j.said, b.until(j, Job.STOPPED, 9000) && j.said.contains("Not saved"));
        b.m.keeps = false;
        b.m.refuses = true;
        j = Job.begin(new OptionJob("40 3C82", TPM, ON));
        check(w + "it says no: " + j.said, b.until(j, Job.STOPPED, 9000) && j.said.contains("locked"));
        b.m.refuses = false;
        b.m.silent = true;
        j = Job.begin(new OptionJob("40 3C82", TPM, ON));
        check(w + "it says nothing: " + j.said, b.until(j, Job.STOPPED, 12000) && j.said.contains("nothing was changed"));
        b.m.silent = false;
        b.paper.broken = true;
        int wrote = b.r.device.onBus.size();
        j = Job.begin(new OptionJob("40 3C83", new int[]{0x40, 0, 0, 0, 0, 0}, NONE));
        check(w + "the storage takes nothing: " + j.said, b.until(j, Job.STOPPED, 9000) && j.said.contains("nothing was changed"));
        for (String f : b.r.device.onBus.subList(wrote, b.r.device.onBus.size())) check(w + "then nothing is written: " + f, !f.contains(" F1 3B "));
        // a block that was read long ago is not written over
        CarOptions.said("40 82", Signals.bytes(was), SystemClock.now);
        String f = CarOptions.frame("40 82", CarOptions.with(Signals.bytes(was), "5:08=08"));
        check(w + "just read: it may be written", CarOptions.mayWrite(f));
        SystemClock.now += CarOptions.FRESH_MS + 1;
        check(w + "long ago: not", !CarOptions.mayWrite(f));
        b.over(w);
    }

    private static void tires(int kind) {
        String w = KIND[kind] + "tires, ";
        Bench b = new Bench(kind);
        String[] was = b.m.ids.clone();
        // front to back, straight
        Job j = Job.begin(new RotateJob(new int[]{2, 3, 0, 1}));
        check(w + "rotated: " + j.said, b.until(j, Job.DONE, 12000));
        same(w + "each sensor where its wheel is", Arrays.asList(was[2], was[3], was[0], was[1]), Arrays.asList(b.m.ids));
        same(w + "the old ones are kept", "112233 445566 778899 AABBCC", b.paper.kept.get(TireIds.OLD));
        j = Job.begin(RotateJob.back());
        check(w + "put back: " + j.said, b.until(j, Job.DONE, 12000));
        same(w + "as before", Arrays.asList(was), Arrays.asList(b.m.ids));
        same(w + "and what that wrote over is kept as well", "778899 AABBCC 112233 445566", b.paper.kept.get(TireIds.OLD));
        j = Job.begin(RotateJob.back());
        check(w + "so it can be put back too: " + j.said, b.until(j, Job.DONE, 12000) && b.m.ids[0].equals(was[2]));
        // every rotation keeps what was there before it
        j = Job.begin(new RotateJob(new int[]{3, 2, 1, 0}));
        check(w + "another one: " + j.said, b.until(j, Job.DONE, 12000));
        same(w + "keeps the ones right before it", "778899 AABBCC 112233 445566", b.paper.kept.get(TireIds.OLD));
        b.m.ids = was.clone();
        for (int[] no : new int[][]{{0, 0, 1, 2}, {0, 1, 2}, {1, 2, 3, 4}, {}, {-1, 0, 1, 2}}) {
            j = Job.begin(new RotateJob(no));
            check(w + "no way to change wheels: " + Arrays.toString(no) + " " + j.said, j.state == Job.STOPPED && j.said.contains("one place"));
        }

        // new sensors
        b.m.ids = was.clone();
        j = Job.begin(new LearnJob());
        check(w + "learning: " + j.todo + j.said, b.until(j, Job.WAITS, 9000) && b.m.learns && j.todo.startsWith("Left front") && ((LearnJob) j).listens());
        b.m.ids[1] = "0A 0B 0C";
        b.r.run(3000, true);
        check(w + "a new one: " + j.todo, j.todo.contains("New: right front") && ((LearnJob) j).learned(1) && !((LearnJob) j).has(0));
        j.choose(0);
        b.r.run(700, true);
        check(w + "done: " + j.said, j.state == Job.DONE && j.said.contains("right front") && !b.m.learns);
        same(w + "the four of before are kept", "112233 445566 778899 AABBCC", b.paper.kept.get(TireIds.OLD));
        j = Job.begin(new LearnJob());
        b.until(j, Job.WAITS, 9000);
        // nobody ends it: it has an end of its own
        check(w + "it ends by itself: " + j.said, b.until(j, Job.STOPPED, 310000));
        b.r.run(700, true);
        check(w + "and is given back", !b.m.learns && !Sender.holding());
        b.m.refuses = true;
        j = Job.begin(new LearnJob());
        check(w + "it says no: " + j.said, b.until(j, Job.STOPPED, 12000) && j.said.contains("said no"));
        b.m.refuses = false;
        b.over(w);
    }

    // ---------- engine ----------

    private static void oil(int kind) {
        String w = KIND[kind] + "oil life, ";
        Bench b = new Bench(kind);
        Rig.Ls6 old = kind == OLD_BOX ? (Rig.Ls6) b.m.before : null;
        int was = old != null ? old.oil : ecu(b.r).oil;
        Job j = Job.begin(new OilJob());
        check(w + "what it has: " + j.todo + j.said, b.until(j, Job.WAITS, 9000) && j.todo.contains(OilJob.percent(was) + "%"));
        same(w + "nothing is changed before he says so", was, old != null ? old.oil : ecu(b.r).oil);
        j.choose(0);
        check(w + "reset: " + j.said, b.until(j, Job.DONE, 9000) && j.said.contains("100%"));
        same(w + "in the engine computer", 255, old != null ? old.oil : ecu(b.r).oil);
        j = Job.begin(OilJob.back());
        b.until(j, Job.WAITS, 9000);
        check(w + "back? " + j.todo, j.choices[0].contains(OilJob.percent(was) + "%"));
        j.choose(0);
        check(w + "put back: " + j.said, b.until(j, Job.DONE, 9000));
        same(w + "as it was", was, old != null ? old.oil : ecu(b.r).oil);
        j = Job.begin(new OilJob());
        b.until(j, Job.WAITS, 9000);
        j.choose(1);
        check(w + "or not: " + j.said, j.state == Job.STOPPED && (old != null ? old.oil : ecu(b.r).oil) == was);
        if (old != null) old.silent = true;
        else ecu(b.r).silent = true;
        j = Job.begin(new OilJob());
        check(w + "silent: " + j.said, b.until(j, Job.STOPPED, 15000) && j.said.contains("can't be read"));
        b.over(w);
    }

    private static void crank(int kind) {
        String w = KIND[kind] + "relearn, ", id = kind == OLD_BOX ? "01" : "10";
        Bench b = new Bench(kind);
        Rig.Ls6 old = kind == OLD_BOX ? (Rig.Ls6) b.m.before : null;
        HashMap<String, String> on = old != null ? old.on : ecu(b.r).on, values = old != null ? old.values : ecu(b.r).values;
        if (old == null) {
            ecu(b.r).codes.add("01340002");
            Job j = Job.begin(new CrankJob());
            check(w + "a trouble code: " + j.said, b.until(j, Job.STOPPED, 9000) && j.said.contains("P0134"));
            ecu(b.r).codes.clear();
            // its own code is why somebody does this, and a stored one does not matter
            ecu(b.r).codes.addAll(Arrays.asList("03150002", "04460010"));
        }
        String fast = old != null ? "4E 20" : "4E20", idle = old != null ? "0C E4" : "0CE4", off = old != null ? "00 00" : "0000";
        values.put("000C", off);
        Job j = Job.begin(new CrankJob());
        check(w + "ready: " + j.said + j.todo, b.until(j, Job.WAITS, 9000) && j.todo.contains("idle"));
        b.r.run(1000, true);
        j.choose(0);
        b.r.run(500, true);
        check(w + "the engine does not run: " + j.todo, j.state == Job.WAITS && j.note.contains("has to run") && !on.containsKey(id));
        values.put("000C", idle);
        b.r.run(1000, true);
        j.choose(0);
        check(w + "on: " + j.todo + j.said, b.until(j, Job.WAITS, 4000) && j.todo.contains("Full throttle") && on.containsKey(id));
        b.r.run(9000, true);
        check(w + "it stays on until the engine was revved", on.containsKey(id));
        values.put("000C", fast);
        b.r.run(1500, true);
        values.put("000C", idle);
        check(w + "revved, and it is over by itself: " + j.said, b.until(j, Job.DONE, 4000) && j.said.contains("5000 rpm"));
        b.r.run(1000, true);
        check(w + "given back: " + on, on.isEmpty());
        // stopped, and done without a rev
        j = Job.begin(new CrankJob());
        b.until(j, Job.WAITS, 9000);
        b.r.run(1000, true);
        j.choose(0);
        b.r.run(1500, true);
        check(w + "on again", on.containsKey(id));
        j.choose(0);
        b.r.run(1000, true);
        check(w + "done without a rev: " + j.said, j.state == Job.STOPPED && j.said.contains("not revved") && on.isEmpty());
        j = Job.begin(new CrankJob());
        b.until(j, Job.WAITS, 9000);
        b.r.run(1000, true);
        j.choose(0);
        b.r.run(1500, true);
        j.stop("");
        b.r.run(4500, true);
        check(w + "stopped", j.state == Job.STOPPED && on.isEmpty() && !Asks.any());
        b.over(w);
    }

    // ---------- pedal, steering ----------

    static void key(Bench b, boolean on, long ms) {
        b.r.parked = CarLink.parked = !on;
        if (!on) KeyOff.radio(true);
        else Sender.newKey();
        b.r.run(ms, on);
    }

    private static void pedal(int kind) {
        String w = KIND[kind] + "pedal, ";
        Bench b = new Bench(kind);
        Job j = Job.begin(new PedalJob());
        check(w + "foot off: " + j.todo, j.state == Job.WAITS && b.m.told.isEmpty());
        j.choose(0);
        check(w + "the first step, then the key: " + j.todo + j.said, b.until(j, Job.WAITS, 5000) && j.todo.contains("key off"));
        same(w + "the first message", Arrays.asList(JobList.PEDAL_1), b.m.told);
        key(b, false, 4000);
        check(w + "the key is off, and the job goes on: " + j.said + j.todo, Job.busy() && j.todo.contains("10 seconds"));
        key(b, true, 6000);
        check(w + "too short: " + j.todo, j.state == Job.WAITS && j.todo.contains("less than 10") && b.m.told.size() == 1);
        key(b, false, 15000);
        key(b, true, 9000);
        check(w + "the second step: " + j.said, b.until(j, Job.DONE, 9000));
        b.r.run(1000, true);
        same(w + "both, and control given back", Arrays.asList(JobList.PEDAL_1, JobList.PEDAL_2, JobList.BRAKE_BACK), b.m.told);
        b.m.refuses = true;
        j = Job.begin(new PedalJob());
        j.choose(0);
        check(w + "it says no: " + j.said, b.until(j, Job.STOPPED, 6000) && j.said.contains("first step"));
        b.m.refuses = false;
        b.m.silentBrakes = true;
        int bus = count(b.r.device.onBus, JobList.PEDAL_1);
        j = Job.begin(new PedalJob());
        j.choose(0);
        check(w + "it says nothing: " + j.said, b.until(j, Job.STOPPED, 12000) && j.said.endsWith(Same.NO_ANSWER_ON));
        same(w + "tried three times", 3, count(b.r.device.onBus, JobList.PEDAL_1) - bus);
        b.over(w);
    }

    private static void steering(int kind) {
        String w = KIND[kind] + "steering, ";
        Bench b = new Bench(kind);
        Job j = Job.begin(new SteerJob());
        b.r.run(1500, true);
        check(w + "the numbers of this moment: " + j.next, j.next.contains("1.63 V and 0.76 V") && j.next.contains("-30 degrees, centered"));
        j.choose(0);
        b.r.run(1000, true);
        j.choose(0);
        check(w + "and what they did: " + j.said, j.state == Job.DONE && j.said.contains("1.63"));
        b.m.silentBrakes = true;
        j = Job.begin(new SteerJob());
        check(w + "silent: " + j.said, b.until(j, Job.STOPPED, 6000));
        same(w + "nothing was ever switched", Arrays.asList(), b.m.told);
        b.over(w);
    }

    private static void oneAtATime() {
        Bench b = new Bench(CABLE);
        int[] told = {0};
        Job.onChange = () -> told[0]++;
        Job a = Job.begin(new FobJob()), c = Job.begin(new BleedJob());
        check("one job at a time: " + c.said, Job.now() == a && a.state == Job.WAITS && c.state == Job.STOPPED && c.said.contains("Program key fobs"));
        c.choose(0);
        c.stop("");
        check("the other one has no buttons", a.state == Job.WAITS);
        a.choose(9);
        a.choose(-1);
        check("no such button", a.state == Job.WAITS);
        check("the page hears of it", told[0] > 0);
        a.stop("");
        Job.onChange = null;
        Sender.disconnected();
        Job d = Job.begin(new BleedJob());
        check("no car: " + d.said, d.state == Job.STOPPED && d.said.equals(Same.NO_CAR));
        Sender.connected();
        b.r.run(12000, true);
        // nothing else can be switched in the body while a job holds something, and it says so
        Job j = pumping(b);
        CarDo.start(CarDo.LOCK);
        check("no lock button during a brake bleed: " + CarDo.said, !CarDo.said.isEmpty() && CarDo.now() < 0);
        Trial.start("40 AE01080800000000", 5);
        b.r.run(3500, true);
        check("no test either: " + Trial.said, !Trial.on() && !Trial.said.isEmpty() && j.state == Job.WORKS);
        // the fans are the engine's and go on next to it
        Fans.start(Fans.LOW, 1);
        b.r.run(3000, true);
        check("the fans go on next to it: " + Fans.said, Fans.on() == Fans.LOW && j.state == Job.WORKS && ecu(b.r).on("20").equals("000000C000"));
        Fans.end("");
        j.stop("");
        b.over("one at a time: ");
    }

    private static void lists() {
        // the options: as many as the table has, and each choice changes nothing but its own bits
        int[] all = {0xFF, 0xFF, 0xFF, 0xFF, 0xFF, 0xFF}, none = new int[6];
        int n = 0;
        for (String block : new String[]{"40 80", "40 82", "40 83", "42 80", "42 8A", "42 8B", "80 80", "80 81", "80 83", "80 93", "80 95", "80 96", "80 AE", "97 56", "97 5B", "A0 80", "A1 80"}) {
            check("a question for it: " + block, AskList.not(CarOptions.ask(block)) == null);
            for (int at = 1; at <= 6; at++) for (int mask = 0; mask < 256; mask++) for (int v = 0; v < 256; v++) if ((v & ~mask) == 0 && CarOptions.known(block, CarOptions.choice(at, mask, v))) {
                n++;
                int[] x = CarOptions.with(all, CarOptions.choice(at, mask, v)), y = CarOptions.with(none, CarOptions.choice(at, mask, v));
                for (int i = 0; i < 6; i++) if (x[i] != (i == at - 1 ? 0xFF & ~mask | v : 0xFF) || y[i] != (i == at - 1 ? v : 0)) check("only its own bits: " + block + " " + at, false);
            }
        }
        check("choices of one byte: " + n, n > 120);
        same("codes, a list with its end", 2, Codes.read(Arrays.asList(new int[]{0x5E8, 0x81, 4, 0x46, 0, 0x10, 0, 0}, new int[]{0x5E8, 0x81, 3, 0, 0, 2}, new int[]{0x5E8, 0x81, 0, 0, 0, 0xFF})).codes.size());
        check("and one without", !Codes.read(Arrays.asList(new int[]{0x5E8, 0x81, 4, 0x46, 0, 0x10}, new int[]{0x7E8, 0x7F, 0xA9, 0x11}, new int[]{0x5E8, 0x81})).whole);
        check("the book's tests that are jobs", Job.forTest("10 3B6DFF") instanceof OilJob && Job.forTest("10 AE104000000000") instanceof CrankJob && Job.forTest("28 AE0185000000FF00") instanceof ValveJob
                && Job.forTest("86 AE01020200000000") instanceof LearnJob && Job.forTest("10 AE20000000C000") == null && Job.forTest(null) == null);
        for (int[] w : new int[][]{{1, 1, 0, 0}, {1, 0, 1, 0}, {0, 1, 0, 1}, {1, 0, 1, 1}, {1, 1, 1, 1}}) check("it moves: " + Arrays.toString(w), Job.turns(w));
        for (int[] w : new int[][]{{0, 0, 0, 0}, {1, 0, 0, 0}, {0, 0, 0, 9}, {0, 0, 3, 3}}) check("it does not: " + Arrays.toString(w), !Job.turns(w));
    }
}
