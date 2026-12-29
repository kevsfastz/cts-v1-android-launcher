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

/** What a second pair of eyes found: each of these went wrong once. */
final class FaultTests {
    private FaultTests() {
    }

    static void all() {
        for (int kind : new int[]{CABLE, BOX_AND_CABLE}) {
            busyEnd(kind);
            half(kind);
            here(kind);
            lampTest(kind);
            lampOut(kind);
        }
        for (int kind = 0; kind < 3; kind++) fansHere(kind);
        codesNextToFans();
        for (int kind = 0; kind < 3; kind++) showNextToFans(kind);
        owed();
        speed();
        lamps();
        lookAgain();
        for (int kind = 0; kind < 3; kind++) yes(kind);
        given();
        words();
        sensors();
        rest();
    }

    private static int count(List<String> l, String s) {
        int n = 0;
        for (String x : l) if (x.equals(s)) n++;
        return n;
    }

    // ---------- a computer that says "busy" to what gives something back ----------

    private static final String BUSY = "6C F1 28 7F 20 21";

    /** The brake computer is busy and says so: the pump runs on until it is told again. Also one that never lets go by itself. */
    private static void busyEnd(int kind) {
        for (int clings = 0; clings < 2; clings++) for (int times = 1; times <= 4; times += 3) {
            String w = KIND[kind] + "busy " + times + " times" + (clings == 1 ? ", never lets go by itself, " : ", ");
            JobTests.Bench b = new JobTests.Bench(kind);
            b.m.clings = clings == 1;
            final int[] left = {0};
            b.r.device.module = f -> {
                if (f.equals(JobList.BRAKE_BACK) && left[0] > 0) {
                    left[0]--;
                    b.r.device.hear(BUSY);
                } else b.m.accept(f);
            };
            Job j = JobTests.pumping(b);
            check(w + "the pump runs", !b.m.valves.isEmpty());
            left[0] = times;
            j.stop("");
            long took = until(b, () -> b.m.valves.isEmpty(), 60000);
            check(w + "told again until it has it: " + took + " ms", took <= times * 700 + 700);
            b.r.run(600, true);
            check(w + "and the note of it is gone: " + b.note[0], b.note[0] == null && !Sender.holding());
            int at = b.r.device.onBus.size();
            b.r.run(5000, true);
            same(w + "not told any more after that", 0, count(b.r.device.onBus.subList(at, b.r.device.onBus.size()), JobList.BRAKE_BACK));
            b.over(w);
        }
        // the same with the end of a test in a packet of its own, and with one that nobody has to answer
        String w = KIND[kind] + "busy, ";
        Rig r = LinkTests.car(kind);
        final boolean[] horn = {false};
        final int[] no = {2};
        r.device.module = f -> {
            if (f.equals("6C 40 F1 AE 01 01 01 00 00 00 00")) {
                horn[0] = true;
                r.device.hear("6C F1 40 EE 01 E1");
            } else if (f.equals("6C 40 F1 AE 01 00 00 00 00 00 00")) {
                boolean busy = no[0]-- > 0;
                if (!busy) horn[0] = false;
                r.device.hear(busy ? "6C F1 40 7F AE 01 00 00 21" : "6C F1 40 EE 01 E1");
            } else if (f.equals(JobList.FOBS_OFF)) {
                boolean busy = no[0]-- > 0;
                if (!busy) horn[0] = false;
                if (busy) r.device.hear("6C F1 86 7F AE 01 80 00 21");
            } else if (f.equals(JobList.FOBS)) {
                horn[0] = true;
            }
        };
        Trial.start("40 AE01010100000000", 1);
        for (int i = 0; i < 200 && !horn[0]; i++) r.run(10, true);
        check(w + "the horn", horn[0]);
        r.run(2500, true);
        check(w + "a horn that was to be off after a second is off", !horn[0] && Trial.said.isEmpty());
        no[0] = 1;
        Job j = Job.begin(new FobJob());
        j.choose(0);
        j.choose(0);
        for (int i = 0; i < 200 && !horn[0]; i++) r.run(10, true);
        j.stop("");
        r.run(1500, true);
        check(w + "nobody has to answer the end of the fobs, but busy is heard", !horn[0]);
        // it was busy and has not said more: the next test waits until it has let go by itself
        r.run(5000, true);
        // "not now" from one that never said yes to it: nothing is on, and nobody goes on about it
        r.device.module = f -> {
            if (f.startsWith("6C 42 F1 AE")) r.device.hear("6C F1 42 7F AE 01 22");
        };
        int at = r.device.onBus.size();
        Trial.start("42 AE01020200000000", 10);
        r.run(5000, true);
        same(w + "refused: given back once", 1, count(r.device.onBus.subList(at, r.device.onBus.size()), "6C 42 F1 AE 01 00 00 00 00 00 00"));
        r.device.module = null;
    }

    // ---------- a tire rotation that breaks off in the middle ----------

    private static List<String> ids(JobTests.Bench b) {
        return Arrays.asList(b.m.ids.clone());
    }

    private static final int[] ROTATED = {2, 3, 0, 1};

    private static void half(int kind) {
        String w = KIND[kind] + "half a rotation, ";
        for (int how = 0; how < 3; how++) {
            JobTests.Bench b = new JobTests.Bench(kind);
            List<String> was = ids(b);
            // the rear block gets no answer, or a no, or somebody taps Stop
            final int[] no = {how};
            final Job[] job = {null};
            b.r.device.module = f -> {
                if (f.startsWith("6C 86 F1 3B 9D") && no[0] >= 0) {
                    LinkTests.written.add(f);
                    if (no[0] == 1) b.r.device.hear("6C F1 86 7F 3B 9D 22");
                    if (no[0] == 2) {
                        no[0] = -1;
                        job[0].stop("the page was left");
                    }
                    return;
                }
                b.m.accept(f);
            };
            Job j = job[0] = Job.begin(new RotateJob(ROTATED));
            check(w + how + ": it ends: " + j.said, b.until(j, Job.STOPPED, 60000));
            same(w + how + ": the front ones are written back", was, ids(b));
            check(w + how + ": and it says so: " + j.said, j.said.contains("the old numbers again"));
            check(w + how + ": nothing half is kept", b.paper.kept.get(TireIds.OLD) == null && TireIds.old() == null);
            no[0] = -1;
            j = Job.begin(new RotateJob(ROTATED));
            check(w + how + ": the second try: " + j.said, b.until(j, Job.DONE, 60000));
            same(w + how + ": turns them once", Arrays.asList(was.get(2), was.get(3), was.get(0), was.get(1)), ids(b));
            j = Job.begin(RotateJob.back());
            check(w + how + ": put back: " + j.said, b.until(j, Job.DONE, 60000));
            same(w + how + ": all four of before", was, ids(b));
            b.over(w);
        }
        // the way back does not work either: what is in the car then, and what the next try makes of it
        for (int next = 0; next < 3; next++) {
            JobTests.Bench b = new JobTests.Bench(kind);
            List<String> was = ids(b);
            final int[] fronts = {0};
            final boolean[] no = {true};
            b.r.device.module = f -> {
                if (no[0] && (f.startsWith("6C 86 F1 3B 9D") || (f.startsWith("6C 86 F1 3B 9C") && fronts[0]++ > 0))) {
                    LinkTests.written.add(f);
                    return;
                }
                b.m.accept(f);
            };
            Job j = Job.begin(new RotateJob(ROTATED));
            check(w + "no way back: it ends: " + j.said, b.until(j, Job.STOPPED, 90000));
            check(w + "it says exactly what the car has now: " + j.said, j.said.contains("left front 77 88 99, right front AA BB CC, left rear 77 88 99, right rear AA BB CC") && ids(b).equals(Arrays.asList(was.get(2), was.get(3), was.get(2), was.get(3))));
            same(w + "the first four are the old ones", "112233 445566 778899 AABBCC", TireIds.joined(TireIds.old()));
            no[0] = false;
            if (next == 0) {
                j = Job.begin(new RotateJob(ROTATED));
                check(w + "the same once more: " + j.said, b.until(j, Job.DONE, 60000));
                same(w + "goes out from the old four, not from the half", Arrays.asList(was.get(2), was.get(3), was.get(0), was.get(1)), ids(b));
                same(w + "and those are kept", "112233 445566 778899 AABBCC", b.paper.kept.get(TireIds.OLD));
            } else if (next == 1) {
                j = Job.begin(new LearnJob());
                b.until(j, Job.WAITS, 9000);
                j.stop("");
                b.r.run(1000, true);
                same(w + "nothing learned in between changes that", "112233 445566 778899 AABBCC", TireIds.joined(TireIds.old()));
            }
            j = Job.begin(RotateJob.back());
            check(w + "put back: " + j.said, b.until(j, Job.DONE, 60000));
            same(w + "nothing is lost", was, ids(b));
            b.over(w);
        }
        // the key goes off, or the cable is out, between the two halves: said, kept, and right again the next time
        JobTests.Bench b = new JobTests.Bench(kind);
        List<String> was = ids(b);
        final boolean[] no = {true};
        b.r.device.module = f -> {
            if (!(no[0] && f.startsWith("6C 86 F1 3B 9D"))) b.m.accept(f);
            else LinkTests.written.add(f);
        };
        Job j = Job.begin(new RotateJob(ROTATED));
        until(b, () -> !b.m.ids[0].equals(was.get(0)), 9000);
        Sender.disconnected();
        b.r.run(200, true);
        check(w + "the cable is out: " + j.said, j.state == Job.STOPPED && j.said.contains("some of the new numbers"));
        no[0] = false;
        Sender.newPort();
        Sender.connected();
        b.r.run(6000, true);
        j = Job.begin(RotateJob.back());
        check(w + "back again: " + j.said, b.until(j, Job.DONE, 60000));
        same(w + "nothing is lost with the cable", was, ids(b));
        // other sensors were taught elsewhere since: put back is a change like any other, and does not lose them
        j = Job.begin(new RotateJob(ROTATED));
        b.until(j, Job.DONE, 60000);
        b.m.ids = new String[]{"A1 A1 A1", "B2 B2 B2", "C3 C3 C3", "D4 D4 D4"};
        j = Job.begin(RotateJob.back());
        b.until(j, Job.DONE, 60000);
        same(w + "put back", was, ids(b));
        same(w + "and the ones it wrote over are kept", "A1A1A1 B2B2B2 C3C3C3 D4D4D4", TireIds.joined(TireIds.old()));
        b.over(w);
    }

    // ---------- "we are here" ----------

    /** The next so many of them are not taken by the network. */
    private static void miss(Rig r, Rig.Tool can, String frame, int times) {
        final Rig.Device d = can != null ? can : r.device;
        final int[] left = {times};
        d.then = new Runnable() {
            @Override
            public void run() {
                if (can != null) can.canLuck.add(0, "CAN ERROR");
                else if (d instanceof Rig.Tool) ((Rig.Tool) d).luck.add(0, "BUS BUSY");
                else ((Rig.Box) d).luck.add(0, "busy");
                left[0]--;
            }
        };
        d.whileWriting = frame;
        for (int i = 0; i < 1200 && left[0] >= 0; i++) {
            r.run(10, true);
            if (d.whileWriting == null) {
                if (left[0] <= 0) return;
                d.whileWriting = frame;
            }
        }
    }

    /** Fobs and tire sensors: a busy wire swallows "we are here" once, twice, for good. */
    private static void here(int kind) {
        for (int fobs = 0; fobs < 2; fobs++) for (int times : new int[]{1, 2, 3, 40}) {
            String w = KIND[kind] + (fobs == 1 ? "fobs, " : "tire sensors, ") + times + " lost, ";
            JobTests.Bench b = new JobTests.Bench(kind);
            Job j = Job.begin(fobs == 1 ? new FobJob() : new LearnJob());
            if (fobs == 1) {
                j.choose(0);
                j.choose(0);
            }
            final boolean f = fobs == 1;
            until(b, () -> f ? b.m.fobs : b.m.learns, 20000);
            b.r.run(1000, true);
            miss(b.r, null, f ? "6C86F13F" : "6CFEF13F", times);
            b.r.run(times < 40 ? 6000 : 1000, true);
            if (times < 40) check(w + "made up for: it still learns", (f ? b.m.fobs : b.m.learns) && j.state < Job.DONE);
            else check(w + "nobody pretends that it still learns: " + j.said, j.state == Job.STOPPED && (j.said.contains("busy") || j.said.contains("did not hear")));
            j.stop("");
            b.r.run(6000, true);
            b.over(w);
        }
    }

    private static void fansHere(int kind) {
        for (int times : new int[]{1, 2, 3, 60}) {
            String w = KIND[kind] + "fans, " + times + " lost, ";
            Rig r = LinkTests.car(kind);
            Fans.start(Fans.LOW, 30);
            for (int i = 0; i < 600 && !(Fans.runs() && !on(r, "20").isEmpty()); i++) r.run(10, true);
            check(w + "they run", Fans.runs());
            r.run(2000, true);
            Rig.Tool can = kind == OLD_BOX ? null : r.cable != null ? r.cable : (Rig.Tool) r.device;
            miss(r, can, kind == OLD_BOX ? "6CFEF13F" : "7E03E", times);
            boolean gone = false;
            long until = SystemClock.now + 14000;
            while (SystemClock.now < until) {
                r.run(20, true);
                // the launcher never says that they run while the car has taken them back
                if (on(r, "20").isEmpty() && Fans.on() != Fans.OFF) gone = true;
            }
            check(w + "what the page says is so", !gone);
            if (times < 60) check(w + "made up for", !on(r, "20").isEmpty() && Fans.runs());
            else check(w + "ended, with a reason: " + Fans.said, Fans.on() == Fans.OFF && Fans.said.startsWith("Ended: "));
            Fans.end("");
            r.run(4000, true);
        }
    }

    /** Reading the trouble codes keeps still for three seconds, but not for longer than the fans stay on without a word. */
    private static void codesNextToFans() {
        for (int kind = 0; kind < 2; kind++) for (int d = 0; d < 2000; d += 200) for (int lost = 0; lost < 2; lost++) {
            Rig r = LinkTests.car(kind);
            Rig.Ecu e = ecu(r);
            Fans.start(Fans.HIGH, 10);
            r.run(5000 + d, true);
            int from = e.told.size();
            long read = SystemClock.now;
            Codes.readAll();
            Rig.Tool t = r.cable != null ? r.cable : (Rig.Tool) r.device;
            if (lost == 1) {
                t.then = () -> t.canLuck.add(0, "CAN ERROR");
                r.run(300, true);
                t.whileWriting = "7E03E";
            }
            boolean gone = false;
            for (int i = 0; i < 500; i++) {
                r.run(20, true);
                gone |= on(r, "20").isEmpty();
            }
            long last = 0, gap = 0;
            for (int i = 0; i < e.told.size(); i++) if (e.told.get(i).equals("3E") || e.told.get(i).startsWith("AE")) {
                if (last > 0 && i >= from) gap = Math.max(gap, e.toldAt.get(i) - last);
                last = e.toldAt.get(i);
            }
            // said right before the eighteen computers begin to answer, both times, and then not for a while
            if (kind == CABLE && lost == 0) for (int i = from; i < e.told.size(); i++)
                check("nobody goes over there while they answer, " + d + " ms: " + (e.toldAt.get(i) - read), e.toldAt.get(i) - read < 900 || (e.toldAt.get(i) - read >= 1000 && e.toldAt.get(i) - read < 1500) || e.toldAt.get(i) - read > 2400);
            check(KIND[kind] + "codes are read while the fans run, " + d + " ms: they go on, silent for " + gap + " ms", !gone && gap <= 4000 && Fans.runs());
            t.whileWriting = null;
            Fans.end("");
            r.run(1500, true);
        }
    }

    /** A light show takes every free moment of the cable, and the fans go on all the same. */
    private static void showNextToFans(int kind) {
        for (int bpm : new int[]{70, 100, 140}) for (int hat = 0; hat < 2; hat++) {
            String w = KIND[kind] + "light show with " + bpm + " beats, " + hat + ", next to the fans, ";
            Rig r = LinkTests.car(kind);
            r.step = 5;
            r.talk = Rig.STANDS;
            r.run(1000, true);
            Fans.start(Fans.HIGH, 10);
            r.run(3000, true);
            check(w + "both", Fans.runs() && Sender.showStart());
            LightShow.Beat ear = new LightShow.Beat();
            java.util.Random d = new java.util.Random(bpm);
            double beat = 60000.0 / bpm;
            int at = r.device.onBus.size();
            boolean gone = false;
            for (long t = 0; t < 100000; t += r.step) {
                if (t % 20 < r.step) {
                    double low = Math.exp(-(t % beat) / 90) + 0.02 * d.nextDouble(), mid = 0.8 * Math.exp(-((t + beat) % (2 * beat)) / 70) + 0.15 + 0.1 * d.nextDouble(),
                            high = (hat == 1 ? 0.7 * Math.exp(-(t % (beat / 2)) / 40) : 0) + 0.05 * d.nextDouble();
                    Sender.show(ear.hear(t / 1000.0, low, mid, high));
                }
                r.run(r.step, t % 100 < r.step);
                gone |= on(r, "20").isEmpty();
            }
            long lights = r.device.onBus.subList(at, r.device.onBus.size()).stream().filter(LightShow::isShow).count();
            check(w + "they go on", !gone && Fans.runs() && Sender.showing());
            check(w + "and the show too: " + lights, lights >= 400);
            Sender.showEnd("");
            Fans.end("");
            r.run(3000, true);
        }
    }

    // ---------- what is still owed ----------

    private static void owed() {
        String w = "owed, ";
        JobTests.Bench b = new JobTests.Bench(CABLE);
        b.r.device.answers.put("6C 40 F1 AE 01 08 08 00 00 00 00", "6C F1 40 EE 01 E1");
        b.r.device.answers.put("6C 40 F1 AE 01 00 00 00 00 00 00", "6C F1 40 EE 01 E1");
        Job j = Job.begin(new PedalJob());
        j.choose(0);
        b.until(j, Job.WAITS, 5000);
        Trial.start("40 AE01080800000000", 20);
        b.r.run(1500, true);
        check(w + "a test is on, and a job waits for the key", Trial.on() && j.todo.contains("key off"));
        Sender.disconnected();
        check(w + "noted: " + b.note[0], b.note[0].contains("6C 40 F1 AE 01 00 00 00 00 00 00"));
        j.stop("the page was left");
        check(w + "both are noted: " + b.note[0], b.note[0].contains("6C 40 F1 AE 01 00 00 00 00 00 00") && b.note[0].contains(JobList.BRAKE_BACK));
        int at = b.r.device.onBus.size();
        Sender.newPort();
        Sender.connected();
        b.r.run(6000, true);
        List<String> since = b.r.device.onBus.subList(at, b.r.device.onBus.size());
        check(w + "and both are given back: " + since, since.contains("6C 40 F1 AE 01 00 00 00 00 00 00") && since.contains(JobList.BRAKE_BACK));
        check(w + "then the note goes: " + b.note[0], b.note[0] == null);
        // while the cable is there: what is still on stays noted next to what the job gives back
        j = Job.begin(new PedalJob());
        j.choose(0);
        b.until(j, Job.WAITS, 5000);
        Trial.start("40 AE01080800000000", 20);
        b.r.run(1500, true);
        j.stop("");
        check(w + "the test that is on stays noted: " + b.note[0], Trial.on() && b.note[0].contains("6C 40 F1 AE 01 00 00 00 00 00 00"));
        Trial.stop("");
        b.r.run(2000, true);
        check(w + "gone in the end: " + b.note[0], b.note[0] == null);
        b.over(w);
    }

    // ---------- what is lost while the cable is with the engine ----------

    private static final String GO = "88 29 10 02 18 24", ZERO = "88 29 10 02 00 00", RPM = "88 1B 10 10 0D C9";

    /** The car says it at a moment when the cable listens. */
    private static void tell(Rig r, String f) {
        for (int i = 0; i < 200 && r.device instanceof Rig.Tool && !((Rig.Tool) r.device).listening; i++) r.run(2, false);
        r.device.hear(f);
    }

    private static void hear(CarState c, String f, long now) {
        c.frame(Signals.bytes(f), now);
    }

    /** The last word about the speed is lost: silence means the same, as long as the engine computer talks. */
    private static void speed() {
        CarState c = new CarState(new DriveTests.Told());
        long t = 1000;
        hear(c, "28 FF 40 06 07 0A 0A", t);
        hear(c, GO, t);
        for (int i = 0; i < 40; i++) hear(c, RPM, t += 100);
        check("4 s without a word: it may still roll", c.rolls() && c.speedMph(t) > 29 && c.stands(t) == 0);
        for (int i = 0; i < 10; i++) hear(c, RPM, t += 100);
        check("5 s: it stands", !c.rolls() && c.speedMph(t) == 0);
        check("and it says so for as long as that is known", c.stands(t) < 1000);
        for (int i = 0; i < 20; i++) hear(c, RPM, t += 100);
        check("two seconds later: " + c.stands(t), c.stands(t) >= 2000);
        // only the engine computer can say so by saying nothing
        hear(c, GO, t += 100);
        for (int i = 0; i < 80; i++) hear(c, "48 DF 40 11 69", t += 100);
        check("the engine computer is not heard at all: nobody knows", c.rolls());
    }

    /** Lamps and warnings whose end was not heard. */
    private static void lamps() {
        DriveTests.Told told = new DriveTests.Told();
        CarState c = new CarState(told);
        long t = 1000;
        hear(c, "28 FF 40 06 07 0A 0A", t);
        check("the first seconds after the key", c.lampTest(t + 1000) && !c.lampTest(t + 4000));
        t += 4000;
        hear(c, "8A EA 58 A0 94 50", t);
        check("as long as the airbag lamp is on, but not for ever", c.lampTest(t + 6000) && c.lampTest(t + 11000) && !c.lampTest(t + 13000));
        // the module's own word is lost, the cluster's is not; also when the key was last heard on start
        hear(c, "28 FF 40 06 08 02 0A", t += 1000);
        hear(c, "8A EA 58 A0 94 50", t += 1000);
        hear(c, "AA EB 60 20 94 01", t += 6000);
        hear(c, "28 FF 40 06 07 0A 0A", t += 1000);
        for (int i = 0; i < 200; i++) hear(c, RPM, t += 100);
        check("no airbag warning: " + told.warnings, told.warnings.isEmpty());
        // the headlamps come on, and the suggestion is over
        hear(c, "8A EA 40 A0 CE 08", t += 100);
        check("suggested", told.warnings.contains("HEADLAMPS SUGGESTED"));
        hear(c, "AA DB 40 81 08", t += 100);
        check("they are on", told.warnings.isEmpty());
        hear(c, "8A EA 40 A0 CE 08", t += 100);
        hear(c, "28 FF 40 06 03 00 0A", t += 100);
        check("the key is off", told.warnings.isEmpty());
        // traction control: the cluster says it too, and a new start switches it on again
        hear(c, "28 FF 40 06 07 0A 0A", t += 1000);
        hear(c, "8A EB 60 A0 9B 00", t += 100);
        check("traction control is off: " + told.warnings, told.warnings.contains("TRACTION CONTROL OFF"));
        hear(c, "8A EB 60 20 9B 00", t += 100);
        check("and on", told.warnings.isEmpty());
        hear(c, "8A EA 28 A0 9B 00", t += 100);
        hear(c, "28 FF 40 06 03 00 0A", t += 100);
        hear(c, "28 FF 40 06 07 0A 0A", t += 3000);
        check("a new start: " + told.warnings, told.warnings.isEmpty());
    }

    /** With the cable alone nobody goes over to the engine while the lamps are tried. */
    private static void lampTest(int kind) {
        String w = KIND[kind] + "lamp test, ";
        Rig r = LinkTests.car(kind);
        LinkTests.Got g = new LinkTests.Got();
        Asks.Sub s = Asks.watch(new String[]{Engine.ASK}, 100, g);
        r.run(3000, true);
        tell(r, "28 FF 40 06 03 00 0A");
        r.run(500, true);
        tell(r, "28 FF 40 06 07 0A 0A");
        tell(r, "8A EA 58 A0 94 50");
        r.run(100, true);
        int had = g.n(Engine.ASK), at = r.device.onBus.size();
        r.run(6000, true);
        if (kind == CABLE) check(w + "the body network is heard all the time: " + (g.n(Engine.ASK) - had), g.n(Engine.ASK) - had <= 1);
        else check(w + "a box hears it anyway: " + (g.n(Engine.ASK) - had), g.n(Engine.ASK) - had >= 50);
        if (kind == CABLE) for (String f : r.device.onBus.subList(at, r.device.onBus.size())) check(w + "not even a question: " + f, !AskList.isQuestion(f));
        tell(r, "8A EA 58 20 94 01");
        // the amplifier hears its settings again first, after every key
        r.run(7000, true);
        check(w + "and then it goes on: " + (g.n(Engine.ASK) - had) + g.no, g.n(Engine.ASK) - had >= 15);
        // a lamp that stays on is a fault, and no reason to read nothing any more
        tell(r, "8A EA 58 A0 94 50");
        r.run(14000, true);
        had = g.n(Engine.ASK);
        r.run(3000, true);
        check(w + "a lamp that stays on: " + (g.n(Engine.ASK) - had), g.n(Engine.ASK) - had >= 15 && r.events.contains("warning " + Warn.AIR_BAG + " true"));
        s.stop();
        r.run(4000, true);
        LinkTests.clean(w, r);
    }

    /**
     * The air bag lamp goes out about eight seconds after the key, and the car says so once and the cluster once more, 21 ms later. That is when
     * the launcher asks for the battery and the oil life, and the cable hears nothing else then. Here the amplifier hears its settings first, so
     * the questions come 1.4 s later than that.
     */
    private static void lampOut(int kind) {
        String w = KIND[kind] + "the lamp goes out, ";
        long pause = 0;
        for (int late = 0; late <= 1700; late += late < 1350 ? 90 : 20) {
            // the limits of the last one are over
            SystemClock.now += 61000;
            Rig r = LinkTests.car(kind);
            LinkTests.Got g = new LinkTests.Got();
            Asks.Sub s = Asks.watch(new String[]{Engine.ASK}, 100, g);
            r.run(3000, true);
            long key = lampOn(r);
            int bus = r.device.onBus.size();
            g.longest = 0;
            upTo(r, key + 7950 + late);
            r.device.hear("8A EA 58 20 94 01");
            upTo(r, key + 7950 + late + 21);
            r.device.hear("AA EB 60 20 94 01");
            upTo(r, key + 20000);
            pause = Math.max(pause, g.longest);
            check(w + "no warning, " + late, !r.events.contains("warning " + Warn.AIR_BAG + " true"));
            check(w + "the start's questions go out, " + late, r.device.onBus.subList(bus, r.device.onBus.size()).contains(Sender.VOLTAGE) && r.device.onBus.subList(bus, r.device.onBus.size()).contains(Sender.OIL_LIFE));
            s.stop();
        }
        // it stays on: the warning comes as early as ever, and nothing waits for longer than nine seconds after it came on
        SystemClock.now += 61000;
        Rig r = LinkTests.car(kind);
        LinkTests.Got g = new LinkTests.Got();
        Asks.Sub s = Asks.watch(new String[]{Engine.ASK}, 100, g);
        r.run(3000, true);
        final long[] volts = {0};
        long key = lampOn(r), warned = 0;
        final java.util.function.Consumer<String> before = r.device.module;
        r.device.module = f -> {
            if (before != null) before.accept(f);
            if (f.equals(Sender.VOLTAGE) && volts[0] == 0) volts[0] = SystemClock.now;
        };
        g.longest = 0;
        while (SystemClock.now < key + 20000) {
            r.run(20, SystemClock.now % 100 < 20);
            if (warned == 0 && r.events.contains("warning " + Warn.AIR_BAG + " true")) warned = SystemClock.now;
        }
        System.out.println(w + "engine values pause for " + pause + " ms at most, for " + g.longest + " when it stays on; the warning after " + (warned - key) + " ms, the battery is asked for after " + (volts[0] - key));
        check(w + "a fault is said: " + (warned - key), warned - key >= 13200 && warned - key <= 13700);
        // with the cable the settings of the amplifier wait for the lamp as well, and go before it
        check(w + "the battery: " + (volts[0] - key), volts[0] > 0 && volts[0] - key <= (kind == CABLE ? 12500 : 8500));
        s.stop();
    }

    /** The key is turned off and on, and the lamp comes on 1.3 s later. Returns when the key came on. */
    private static long lampOn(Rig r) {
        // with the key off the engine computer says nothing, and whoever is asked says that it is off
        String talk = r.talk, on = r.device.answers.get("6C 40 F1 2A 01 10");
        r.talk = "48 33 28 2A 00";
        r.device.answers.put("6C 40 F1 2A 01 10", "6C F1 40 6A 10 80 7B 03 00 00 00");
        tell(r, "28 FF 40 06 03 00 0A");
        r.run(3000, true);
        r.events.clear();
        r.talk = talk;
        r.device.answers.put("6C 40 F1 2A 01 10", on);
        tell(r, "28 FF 40 06 07 0A 0A");
        long key = SystemClock.now;
        upTo(r, key + 1300);
        tell(r, "8A EA 58 A0 94 50");
        return key;
    }

    private static void upTo(Rig r, long at) {
        while (SystemClock.now < at) r.run(Math.min(r.step, at - SystemClock.now), SystemClock.now % 100 < r.step);
    }

    /** What the cable did not hear is asked for: a door, the trunk, the key, the speed, the headlamps. */
    private static void lookAgain() {
        Rig r = LinkTests.car(CABLE);
        Rig.Tool t = (Rig.Tool) r.device;
        LinkTests.Got g = new LinkTests.Got();
        Asks.Sub s = Asks.watch(new String[]{Engine.ASK}, 100, g);
        r.device.answers.put("6C A1 F1 2A 01 11", "6C F1 A1 6A 11 03 00 00 00 00 00");
        r.device.answers.put("6C A2 F1 2A 01 11", "6C F1 A2 6A 11 01 00 00 00 00 00");
        r.device.answers.put("6C 42 F1 2A 01 10", "6C F1 42 6A 10 80 00 7B 00 00 00");
        r.run(4500, true);
        check("a door and the trunk are open, and nobody heard it: " + r.events, r.events.contains("open 1 true") && r.events.contains("open 4 true"));
        check("two switches that do not agree say nothing", !r.events.contains("open 2 true"));
        r.device.answers.put("6C A1 F1 2A 01 11", "6C F1 A1 6A 11 00 00 00 00 00 00");
        r.run(4500, true);
        check("closed again", r.events.contains("open 1 false"));
        // it drives: only the engine is asked
        r.talk = Rig.DRIVES;
        r.run(1000, true);
        int at = r.device.onBus.size();
        r.run(5000, true);
        for (String f : r.device.onBus.subList(at, r.device.onBus.size())) check("on the road nothing is asked again: " + f, !AskList.isQuestion(f));
        // the last word about the speed is lost: the wheels are asked
        r.device.answers.put("6C 28 F1 2A 01 20", "6C F1 28 6A 20 00 00 00 00 00 00");
        r.talk = Rig.RUNS;
        r.run(3000, true);
        check("three seconds later it is known that it stands", !Rig.car.rolls());
        // the engine computer says nothing any more: where is the key?
        r.talk = "48 DF 40 11 69";
        r.device.answers.put("6C 40 F1 2A 01 10", "6C F1 40 6A 10 80 7B 03 00 00 00");
        r.run(3500, true);
        check("the key is off: " + Rig.car.engineOff(), Rig.car.engineOff());
        r.device.answers.put("6C 40 F1 2A 01 10", "6C F1 40 6A 10 80 7B 07 00 00 00");
        r.talk = Rig.RUNS;
        r.run(6000, true);
        tell(r, "8A EA 40 A0 CE 08");
        r.run(100, true);
        r.device.answers.put("6C 40 F1 2A 01 13", "6C F1 40 6A 13 00 40 00 00 00 00");
        r.events.clear();
        r.run(3500, true);
        check("the headlamps are on: " + r.events, r.events.contains("warning HEADLAMPS SUGGESTED false"));
        // nobody looks at the engine any more: nor at this
        s.stop();
        r.run(4000, true);
        at = r.device.onBus.size();
        r.run(5000, true);
        for (String f : r.device.onBus.subList(at, r.device.onBus.size())) check("nobody looks: " + f, !AskList.isQuestion(f));
        LinkTests.clean("asked again: ", r);
        // next to a box never
        r = LinkTests.car(BOX_AND_CABLE);
        s = Asks.watch(new String[]{Engine.ASK}, 100, g);
        at = r.device.onBus.size();
        r.run(8000, true);
        for (String f : r.device.onBus.subList(at, r.device.onBus.size())) check("a box hears everything: " + f, !AskList.isQuestion(f));
        s.stop();
    }

    // ---------- "on" is what the computer has said yes to ----------

    private static void yes(int kind) {
        // 0 = it says yes, 1 = no, 2 = nothing
        for (int what = 0; what < 3; what++) {
            final int says = what;
            String w = KIND[kind] + "answer " + says + ", ";
            Rig r = LinkTests.car(kind);
            if (kind != OLD_BOX) {
                ecu(r).refuses = says == 1;
                Engine.want(SystemClock.now + 2000);
                r.run(2000, true);
                Rig.Ecu e = ecu(r);
                if (says == 2) e.deafTo = "AE";
            } else {
                Engine.want(SystemClock.now + 2000);
                r.run(2000, true);
                Rig.Ls6 e = (Rig.Ls6) r.device.module;
                r.device.module = f -> {
                    if (f.startsWith("6C 10 F1 AE") && says > 0) {
                        if (says == 1) r.device.hear("6C F1 10 7F AE 01 00 00 22");
                    } else e.accept(f);
                };
            }
            Fans.start(Fans.HIGH, 5);
            r.run(700, true);
            if (says > 0) check(w + "the fans do not run as long as nobody has said so", !Fans.runs());
            r.run(6000, true);
            if (says == 0) check(w + "they run", Fans.runs() && Fans.on() == Fans.HIGH);
            else check(w + "they never did: " + Fans.said, Fans.on() == Fans.OFF && Fans.said.contains(says == 1 ? "said no" : "not answer"));
            Fans.end("");
            r.run(1500, true);
        }
        // the relearn asks for full throttle only when it is on
        if (kind != OLD_BOX) return;
        for (int says = 1; says < 3; says++) {
            final int how = says;
            JobTests.Bench b = new JobTests.Bench(kind);
            ((Rig.Ls6) b.m.before).values.put("000C", "0C E4");
            b.r.device.module = f -> {
                if (f.equals(JobList.CRANK_LS6)) {
                    if (how == 1) b.r.device.hear("6C F1 10 7F AE 01 00 00 22");
                } else b.m.accept(f);
            };
            Job j = Job.begin(new CrankJob());
            b.until(j, Job.WAITS, 9000);
            b.r.run(1000, true);
            j.choose(0);
            boolean throttle = false;
            for (int i = 0; i < 60; i++) {
                b.r.run(100, true);
                throttle |= j.todo.contains("Full throttle");
            }
            check("2004: relearn, answer " + how + ": no throttle for nothing: " + j.said, !throttle && j.state == Job.STOPPED && j.said.contains(how == 1 ? "said no" : "did not answer"));
            b.r.run(6000, true);
            b.over("2004: relearn, ");
        }
    }

    // ---------- "off" is what the computer has said ----------

    private static void given() {
        for (int kind = 0; kind < 2; kind++) {
            String w = KIND[kind] + "given back, ";
            Rig r = LinkTests.car(kind);
            Trial.start("10 AE20000000C000", 5);
            r.run(2000, true);
            check(w + "it is on", Trial.answered && Trial.given() == Held.GIVING);
            ecu(r).offs = 3;
            Trial.stop("");
            r.run(300, true);
            check(w + "not off yet: the computer has said not now", Trial.given() == Held.GIVING && !on(r, "20").isEmpty());
            r.run(3000, true);
            check(w + "off, and it said so", Trial.given() == Held.GIVEN && on(r, "20").isEmpty());
            // in the body, and nobody says anything to it
            r.device.answers.put("6C 40 F1 AE 01 08 08 00 00 00 00", "6C F1 40 EE 01 E1");
            Trial.start("40 AE01080800000000", 10);
            r.run(1500, true);
            check(w + "a lamp is on", Trial.answered);
            Trial.stop("");
            r.run(400, true);
            check(w + "it has not said that it is off", Trial.given() == Held.GIVING);
            r.run(12000, true);
            check(w + "and never does: " + Trial.given(), Trial.given() == Held.UNSAID);
            r.device.answers.put("6C 40 F1 AE 01 00 00 00 00 00 00", "6C F1 40 EE 01 E1");
            r.run(12000, true);
            check(w + "now it does: " + Trial.given(), Trial.given() == Held.GIVEN);
            // the connection goes in the middle
            Trial.start("40 AE01080800000000", 10);
            r.run(1500, true);
            Sender.disconnected();
            r.run(100, true);
            check(w + "the cable is out: nobody knows", Trial.given() == Held.UNSAID);
        }
    }

    // ---------- words ----------

    private static void words() {
        // the engine's fans are on, and somebody wants a test
        Rig r = LinkTests.car(CABLE);
        Fans.start(Fans.LOW, 5);
        r.run(3000, true);
        Trial.start("10 AE200000008000", 5);
        r.run(300, true);
        check("who has the engine computer: " + Trial.said, !Trial.on() && Trial.said.startsWith("The engine fans are on. Stop them first") && Fans.runs());
        Fans.end("");
        r.run(1500, true);
        // the other way round
        Trial.start("10 AE20000000B000", 20);
        r.run(1500, true);
        Fans.start(Fans.LOW, 5);
        r.run(300, true);
        check("a test has it: " + Fans.said, Fans.on() == Fans.OFF && Fans.said.startsWith("A test of the engine is on") && Trial.on());
        Trial.stop("");
        r.run(1500, true);
        // the steering sensor: two quick taps
        JobTests.Bench b = new JobTests.Bench(CABLE);
        Job j = Job.begin(new SteerJob());
        b.until(j, Job.WAITS, 100);
        for (int i = 0; i < 100 && j.next.isEmpty(); i++) b.r.run(20, true);
        j.choose(0);
        j.choose(0);
        check("nothing was read on the way to the right: " + j.note + j.said, j.state == Job.WAITS && j.note.contains("Nothing came"));
        b.r.run(1000, true);
        j.choose(0);
        check("and then it was: " + j.said, j.state == Job.DONE && !j.said.contains("9.00") && !j.said.contains("0.00 V"));
        // the key was off too short: why it asks again
        j = Job.begin(new PedalJob());
        j.choose(0);
        b.until(j, Job.WAITS, 5000);
        b.r.parked = CarLink.parked = true;
        KeyOff.radio(true);
        b.r.run(4000, false);
        b.r.parked = CarLink.parked = false;
        Sender.newKey();
        b.r.run(6000, true);
        check("why it asks for the key again: " + j.note, j.state == Job.WAITS && j.note.contains("less than 10 seconds"));
        j.stop("");
        b.r.run(1000, true);
        b.over("words: ");
    }

    // ---------- new tire sensors, wheel by wheel ----------

    private static void sensors() {
        JobTests.Bench b = new JobTests.Bench(CABLE);
        LearnJob j = new LearnJob();
        Job.begin(j);
        b.until(j, Job.WAITS, 9000);
        same("the car begins with the left front", 0, j.wheel());
        // it knew that one already: no number changes, only the horn chirps
        j.next();
        same("then the right front", 1, j.wheel());
        b.m.ids[1] = "0A 0B 0C";
        b.r.run(2500, true);
        same("a new number leads on by itself, to the right rear", 3, j.wheel());
        check("its name stands there: " + j.todo, j.todo.startsWith("Right rear") && j.step == 3 && j.steps == 4);
        j.next();
        j.next();
        b.r.run(700, true);
        check("all four: over by itself: " + j.said, j.state == Job.DONE && j.said.contains("right front") && !b.m.learns);
        // all of them known already
        j = new LearnJob();
        Job.begin(j);
        b.until(j, Job.WAITS, 9000);
        for (int i = 0; i < 4; i++) j.next();
        check("it knew all four: " + j.said, j.state == Job.DONE && j.said.contains("knew them already"));
        // it is read once more, a sensor may have been taken in the last second
        b.r.run(1000, true);
        same("and the ones to go back to stay", "112233 445566 778899 AABBCC", TireIds.joined(TireIds.old()));
        b.r.run(1000, true);
        // the car ends it by itself after two minutes without the first one
        j = new LearnJob();
        Job.begin(j);
        b.until(j, Job.WAITS, 9000);
        b.r.run(3000, true);
        b.m.learns = false;
        b.r.run(3000, true);
        check("the car has ended it: " + j.said, j.state == Job.STOPPED && j.said.contains("two minutes"));
        b.over("sensors: ");
    }

    // ---------- pump and starter ----------

    private static void rest() {
        long t = 100000;
        Rest m = Rest.PUMP;
        m.on(t);
        check("it rests: " + m.not(t + 1), m.left(t + 4000) == 6000 && m.not(t + 9500).endsWith("1 second.") && m.not(t + 10000) == null);
        m.on(-100000L);
        // the starter: two seconds at most, and not again right after it
        Rig r = LinkTests.car(CABLE).off();
        r.run(2000, true);
        String starter = "10 AE200000000C00";
        Trial.start(starter, 10);
        for (int i = 0; i < 300 && on(r, "20").isEmpty(); i++) r.run(10, true);
        long from = SystemClock.now;
        for (int i = 0; i < 600 && !on(r, "20").isEmpty(); i++) r.run(10, true);
        check("the starter turns for two seconds at most: " + (SystemClock.now - from), SystemClock.now - from <= 2200 && SystemClock.now - from > 1000);
        r.run(1000, true);
        Trial.start(starter, 2);
        r.run(1000, true);
        check("then it rests: " + Trial.said, on(r, "20").isEmpty() && Trial.said.contains("has to rest"));
        r.run(10000, true);
        Trial.start(starter, 2);
        for (int i = 0; i < 300 && on(r, "20").isEmpty(); i++) r.run(10, true);
        check("ten seconds later it may again: " + Trial.said, !on(r, "20").isEmpty());
        Trial.stop("");
        r.run(3000, true);
    }
}
