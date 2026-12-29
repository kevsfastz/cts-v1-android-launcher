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
import static ctsv.dash.Tests.check;
import static ctsv.dash.Tests.same;

/** The Tech 2's jobs that came last: traction control test, the brake computer's own test, engine speed and spark. */
final class BayTests {
    private BayTests() {
    }

    static void all() {
        levels();
        for (int kind : new int[]{CABLE, BOX_AND_CABLE, OLD_BOX}) {
            traction(kind);
            self(kind);
            speed(kind);
        }
        for (int kind : new int[]{CABLE, BOX_AND_CABLE}) spark(kind);
        fans();
        for (int kind : new int[]{CABLE, BOX_AND_CABLE, OLD_BOX}) pages(kind);
        Engine.fresh(true);
    }

    // ---------- on their pages ----------

    private static boolean page(JobTests.Bench b, JobRun j, String big, long most) {
        for (long t = 0; t < most; t += 100) {
            j.look();
            JobRun.Words w = j.words();
            check(j.kind + ": words: " + w.big + " / " + w.line, !w.big.isEmpty() && w.big.length() <= 40 && !w.line.isEmpty() && w.left <= w.whole);
            check(j.kind + ": a button when it waits: " + w.big, j.job() == null || j.job().state != Job.WAITS || w.buttons.length > 0 || w.big.startsWith("Checking"));
            if (w.big.contains(big)) return true;
            if (j.state() >= JobRun.DONE && !w.big.equals("One moment")) break;
            b.r.run(100, true);
        }
        System.out.println("    waited for \"" + big + "\", the page says: " + j.words().big + ", " + j.words().line);
        return false;
    }

    /** Two taps start it, because it has a warning. */
    private static JobRun started(JobRun.Kind k) {
        JobRun j = new JobRun(k);
        j.tap();
        check(k + ": the first tap only asks", j.asks() && j.state() == JobRun.BEFORE && !j.care().isEmpty() && j.before().length > 1 && !j.about().isEmpty());
        j.tap();
        return j;
    }

    private static void pages(int kind) {
        String w = KIND[kind] + "page, ";
        JobTests.Bench b = new JobTests.Bench(kind);
        Car.moves = true;
        JobRun j = new JobRun(JobRun.Kind.TRACTION);
        j.tap();
        j.tap();
        check(w + "not in a car that moves", j.state() == JobRun.BEFORE && Trial.MOVES.equals(j.moves()));
        Car.moves = false;
        j = started(JobRun.Kind.TRACTION);
        check(w + "traction: it runs", page(b, j, "The pump and the valves run", 12000) && j.words().left > 20000);
        b.r.run(500, true);
        check(w + "traction: in the car too", !b.m.valves.isEmpty());
        check(w + "traction: and is done", page(b, j, "It ran for 25 seconds", 40000) && j.state() == JobRun.DONE && b.m.valves.isEmpty());
        b.r.run(11000, true);
        j = started(JobRun.Kind.TRACTION);
        page(b, j, "The pump and the valves run", 12000);
        j.left("the page was left", true);
        b.r.run(1000, true);
        j.look();
        check(w + "traction: the page is left: " + j.words().line, b.m.valves.isEmpty() && j.state() == JobRun.STOPPED && j.words().line.contains("Everything is off again."));
        b.r.run(11000, true);

        b.m.pedal = true;
        j = started(JobRun.Kind.SELF_TEST);
        check(w + "self test: a foot on the pedal", page(b, j, "Foot off the brake pedal", 12000));
        b.m.pedal = false;
        check(w + "self test: it goes on by itself", page(b, j, "It tries its pump", 3000) && page(b, j, "Nothing wrong was found", 12000));
        b.r.run(11000, true);

        // the engine is off: it says what it needs, and goes on with a tap
        j = started(JobRun.Kind.SPEED);
        check(w + "speed: it asks for the engine", page(b, j, "Let the engine idle", 9000));
        j.choose(0);
        check(w + "speed: and says why it does not begin: " + j.note(), j.note().contains("has to run") && on(b, kind, false).isEmpty());
        JobTests.turns(b, true);
        b.r.run(1000, true);
        j.choose(0);
        check(w + "speed: held", page(b, j, "Held at 1,000 rpm", 3000));
        j.choose(0);
        check(w + "speed: faster", j.words().big.equals("Held at 1,100 rpm") && j.words().buttons.length == 2 && j.words().left > 20000);
        j.stop();
        b.r.run(1000, true);
        j.look();
        check(w + "speed: given back: " + j.words().line, on(b, kind, false).isEmpty() && j.state() == JobRun.STOPPED);
        b.r.run(62000, true);
        // an engine that idles needs no tap
        j = started(JobRun.Kind.SPEED);
        check(w + "speed: at once", page(b, j, "Held at 1,000 rpm", 9000));
        check(w + "speed: to its end", page(b, j, "idles by itself", 40000) && j.state() == JobRun.DONE);
        b.r.run(1000, true);

        if (kind != OLD_BOX) {
            j = started(JobRun.Kind.TIMING);
            check(w + "timing: one degree", page(b, j, "1 degree later", 9000));
            b.r.run(500, true);
            check(w + "timing: in the engine too", !on(b, kind, true).isEmpty());
            j.choose(0);
            check(w + "timing: two", j.words().big.equals("Spark 2 degrees later"));
            check(w + "timing: to its end", page(b, j, "back to normal", 70000));
            b.r.run(500, true);
            check(w + "timing: given back", on(b, kind, true).isEmpty());
        }
        b.r.run(1000, true);
        b.over(w);
    }

    // ---------- the numbers ----------

    /** The levels as the Tech 2 works them out, and nothing beside them. */
    private static void levels() {
        same("1,000 rpm", "7E0 AE 14 40 00 7D 00 00", JobList.speed(1000, true));
        same("1,000 rpm, 2004", "6C 10 F1 AE 02 02 00 00 7D 00 00", JobList.speed(1000, false));
        same("1,900 rpm", "7E0 AE 14 40 00 ED 00 00", JobList.speed(1900, true));
        String[] spark = {"03", "06", "09", "0B", "0E", "11", "14", "17", "1A", "1C"};
        for (int g = 1; g <= 10; g++) {
            same(g + " degrees", "7E0 AE 10 20 00 " + spark[g - 1] + " 00 00", JobList.spark(g));
            // the engine computer tells its own spark in steps of 0.3515 degrees
            check(g + " degrees back: " + Integer.parseInt(spark[g - 1], 16) * 0.3515, Math.abs(Integer.parseInt(spark[g - 1], 16) * 0.3515 - g) < 0.2);
        }
        int speeds = 0, sparks = 0;
        for (int v = 0; v < 256; v++) {
            String h = Signals.hex(v);
            if (JobList.isHold("7E0 AE 14 40 00 " + h + " 00 00")) {
                speeds++;
                check("inside the Tech 2's range: " + v * 8, v * 8 >= 500 && v * 8 <= 1950);
            }
            if (JobList.isHold("6C 10 F1 AE 02 02 00 00 " + h + " 00 00")) check("inside the older one's: " + v * 8, v * 8 >= 350 && v * 8 <= 1975);
            if (JobList.isHold("7E0 AE 10 20 00 " + h + " 00 00")) {
                sparks++;
                check("10 degrees at most: " + v, v <= 28 && v > 0);
            }
        }
        check("13 speeds and 10 sparks: " + speeds + ", " + sparks, speeds == 13 && sparks == 10);
    }

    // ---------- brakes ----------

    private static void traction(int kind) {
        String w = KIND[kind] + "traction test, ";
        JobTests.Bench b = new JobTests.Bench(kind);
        Job j = Job.begin(new TractionJob());
        check(w + "it says what to do first: " + j.todo, j.state == Job.WAITS && j.todo.contains("off the ground") && j.todo.contains("Hands off") && b.m.told.isEmpty());
        j.choose(0);
        check(w + "it runs: " + j.said, until(b, () -> b.m.valves.equals("85 00 F0 00 FF 00"), 9000) < 9000);
        long from = SystemClock.now;
        int at = b.m.told.size() - 1;
        long ran = until(b, () -> b.m.valves.isEmpty(), 60000);
        check(w + "for 25 seconds, not longer: " + ran, ran >= 24000 && ran <= 25600);
        List<String> told = b.m.told.subList(at, b.m.told.size());
        int again = 0;
        for (String f : told) if (f.equals(JobList.TRACTION)) again++;
        check(w + "said again every three seconds: " + again, again >= 8 && again <= 10);
        check(w + "then given back: " + told.get(told.size() - 1), b.until(j, Job.DONE, 5000));
        same(w + "both", Arrays.asList(JobList.VALVES_OFF, JobList.BRAKE_BACK), b.m.told.subList(b.m.told.size() - 2, b.m.told.size()));
        check(w + "it says what that means: " + j.said, j.said.contains("refused nothing"));
        // not again right away
        j = Job.begin(new TractionJob());
        j.choose(0);
        check(w + "the pump rests: " + j.said, j.state == Job.STOPPED && j.said.contains("has to rest"));
        b.r.run(11000, true);
        // whatever ends it gives it back at once: the car, the engine, he himself
        for (int how = 0; how < 4; how++) {
            j = Job.begin(new TractionJob());
            j.choose(0);
            until(b, () -> !b.m.valves.isEmpty(), 9000);
            b.r.run(2000, true);
            check(w + how + ": it runs: " + j.said, !b.m.valves.isEmpty());
            if (how == 0) b.m.wheels[0] = b.m.wheels[1] = 3;
            else if (how == 1) b.r.talk = "88 1B 10 10 03 20";
            else if (how == 2) j.stop("");
            else b.m.blind = true;
            long took = until(b, () -> b.m.valves.isEmpty(), 9000);
            check(w + how + ": given back after " + took + " ms", took <= (how == 3 ? 3500 : 700));
            b.r.run(500, true);
            check(w + how + ": and over: " + j.said, j.state == Job.STOPPED);
            Arrays.fill(b.m.wheels, 0);
            b.m.blind = false;
            b.r.off();
            b.r.run(12000, true);
        }
        // not begun: a code, the relay, the engine, a battery
        b.m.code = 0x4245;
        int before = b.m.told.size();
        j = Job.begin(new TractionJob());
        j.choose(0);
        check(w + "a trouble code: " + j.said, b.until(j, Job.STOPPED, 9000) && j.said.contains("C0245"));
        b.m.code = 0;
        b.m.relay = 0x80;
        j = Job.begin(new TractionJob());
        j.choose(0);
        check(w + "the relay: " + j.said, b.until(j, Job.STOPPED, 9000) && j.said.contains("relay"));
        b.m.relay = 0xC0;
        JobTests.turns(b, true);
        j = Job.begin(new TractionJob());
        j.choose(0);
        check(w + "the engine runs: " + j.said, b.until(j, Job.STOPPED, 9000) && j.said.contains("engine"));
        b.r.off();
        b.r.run(1000, true);
        b.r.device.answers.put("6C 40 F1 AE 01 08 08 00 00 00 00", "6C F1 40 EE 01 E1");
        b.r.device.answers.put("6C 40 F1 AE 01 00 00 00 00 00 00", "6C F1 40 EE 01 E1");
        Trial.start("40 AE01080800000000", 5);
        b.r.run(1000, true);
        for (Job k : new Job[]{new TractionJob(), new SelfTestJob()}) {
            Job.begin(k);
            k.choose(0);
            check(w + "something else is on: " + k.said, Trial.on() && k.state == Job.STOPPED && k.said.contains("Something else"));
        }
        Trial.stop("");
        b.r.run(1000, true);
        same(w + "nothing went out for these", before, b.m.told.size());
        b.over(w);
    }

    private static void self(int kind) {
        String w = KIND[kind] + "self test, ";
        JobTests.Bench b = new JobTests.Bench(kind);
        b.m.pedal = true;
        Job j = Job.begin(new SelfTestJob());
        check(w + "first the words: " + j.todo, j.state == Job.WAITS && b.m.told.isEmpty());
        j.choose(0);
        check(w + "a foot is on the pedal: " + j.said + j.todo, until(b, () -> Job.now().todo.contains("foot off"), 12000) < 12000);
        same(w + "nothing yet that is not true", Arrays.asList(JobList.SELF_TAKE, JobList.BRAKE_BACK), b.m.told);
        check(w + "taken, half a second, given back", b.m.toldAt.get(1) - b.m.toldAt.get(0) >= 500 && b.m.valves.isEmpty());
        b.m.pedal = false;
        int asked = b.r.device.onBus.size();
        check(w + "it tries itself: " + j.todo, until(b, () -> b.m.selfUntil > SystemClock.now, 3000) < 3000);
        same(w + "the third message", Arrays.asList(JobList.SELF_TAKE, JobList.BRAKE_BACK, JobList.SELF_TEST), b.m.told);
        long from = SystemClock.now;
        check(w + "done: " + j.said, b.until(j, Job.DONE, 12000) && j.said.contains("nothing wrong"));
        check(w + "seven seconds for it: " + (SystemClock.now - from), SystemClock.now - from >= 6800 && SystemClock.now - from <= 9500);
        b.r.run(1000, true);
        check(w + "and the real engine speed is asked for", b.r.device.onBus.subList(asked, b.r.device.onBus.size()).contains(Sender.RPM));
        b.r.run(11000, true);
        // it finds something
        b.m.finds = 0x4265;
        j = Job.begin(new SelfTestJob());
        j.choose(0);
        check(w + "it finds something: " + j.said, b.until(j, Job.STOPPED, 25000) && j.said.contains("C0265") && j.said.contains("found that"));
        b.m.finds = b.m.code = 0;
        b.r.run(11000, true);
        // stopped while control is taken: given back
        j = Job.begin(new SelfTestJob());
        j.choose(0);
        until(b, () -> !b.m.valves.isEmpty(), 9000);
        j.stop("");
        long took = until(b, () -> b.m.valves.isEmpty(), 5000);
        check(w + "stopped: given back after " + took + " ms: " + j.said, took <= 900 && j.state == Job.STOPPED);
        b.r.run(1000, true);
        check(w + "no note stays: " + b.note[0], b.note[0] == null);
        // never with the engine running, or in a car that rolls: the message would be a lie
        int before = count(b.m.told, JobList.SELF_TEST);
        JobTests.turns(b, true);
        j = Job.begin(new SelfTestJob());
        j.choose(0);
        check(w + "the engine runs: " + j.said, b.until(j, Job.STOPPED, 9000) && j.said.contains("engine"));
        b.r.off();
        b.r.run(500, true);
        b.m.wheels[0] = b.m.wheels[2] = 2;
        j = Job.begin(new SelfTestJob());
        j.choose(0);
        check(w + "it rolls: " + j.said, b.until(j, Job.STOPPED, 9000));
        Arrays.fill(b.m.wheels, 0);
        same(w + "that message did not go out", before, count(b.m.told, JobList.SELF_TEST));
        b.over(w);
    }

    private static int count(List<String> l, String s) {
        int n = 0;
        for (String x : l) if (x.equals(s)) n++;
        return n;
    }

    // ---------- the engine ----------

    /** What the engine computer holds of this, "" = nothing. */
    private static String on(JobTests.Bench b, int kind, boolean spark) {
        if (kind == OLD_BOX) {
            String v = ((Rig.Ls6) b.m.before).on.get("02");
            return v == null ? "" : v.replace(" ", "");
        }
        return ecu(b.r).on(spark ? "10" : "14");
    }

    private static void rpm(JobTests.Bench b, int kind, int rpm) {
        String h = String.format("%04X", rpm * 4);
        if (kind == OLD_BOX) ((Rig.Ls6) b.m.before).values.put("000C", Signals.spaced(h));
        else ecu(b.r).values.put("000C", h);
    }

    private static LevelJob begun(JobTests.Bench b, int kind, boolean spark) {
        JobTests.turns(b, true);
        LevelJob j = spark ? LevelJob.spark() : LevelJob.speed();
        Job.begin(j);
        b.until(j, Job.WAITS, 9000);
        b.r.run(1000, true);
        j.choose(0);
        until(b, () -> !on(b, kind, spark).isEmpty(), 3000);
        return j;
    }

    private static void speed(int kind) {
        String w = KIND[kind] + "engine speed, ";
        JobTests.Bench b = new JobTests.Bench(kind);
        // off, moving, revved: not begun
        LevelJob j = LevelJob.speed();
        Job.begin(j);
        check(w + "first the words: " + j.todo + j.said, b.until(j, Job.WAITS, 9000) && j.todo.contains("Out of gear"));
        b.r.run(1000, true);
        j.choose(0);
        check(w + "the engine is off: " + j.note, j.note.contains("has to run") && on(b, kind, false).isEmpty());
        JobTests.turns(b, true);
        rpm(b, kind, 2500);
        b.r.run(1000, true);
        j.choose(0);
        check(w + "not from a high speed: " + j.note, j.note.contains("idle") && on(b, kind, false).isEmpty());
        rpm(b, kind, 800);
        b.r.run(1000, true);
        Car.moves = true;
        j.choose(0);
        check(w + "not in a car that moves: " + j.note, j.note.equals(Trial.MOVES) && on(b, kind, false).isEmpty());
        Car.moves = false;
        j.choose(0);
        check(w + "1,000 rpm: " + on(b, kind, false), until(b, () -> on(b, kind, false).endsWith("7D0000"), 3000) < 3000);
        long from = SystemClock.now;
        rpm(b, kind, 1000);
        b.r.run(500, true);
        j.choose(0);
        check(w + "faster: " + on(b, kind, false), until(b, () -> on(b, kind, false).endsWith("890000"), 2000) < 2000 && j.level() == 1100);
        rpm(b, kind, 1100);
        b.r.run(500, true);
        j.choose(1);
        j.choose(1);
        check(w + "slower, twice: " + on(b, kind, false), until(b, () -> on(b, kind, false).endsWith("700000"), 2000) < 2000 && j.level() == 900);
        rpm(b, kind, 900);
        b.r.run(1000, true);
        check(w + "the page has both numbers: " + j.level() + " " + j.rpm(), j.rpm() == 900 && j.left() > 20000);
        for (int i = 0; i < 9; i++) {
            j.choose(1);
            b.r.run(300, true);
        }
        check(w + "not under 700: " + j.level() + j.note, j.level() == 700 && j.note.contains("not go further"));
        rpm(b, kind, 700);
        check(w + "it ends by itself: " + j.said, b.until(j, Job.DONE, 40000) && until(b, () -> on(b, kind, false).isEmpty(), 3000) < 3000);
        long ran = SystemClock.now - from;
        check(w + "before the engine computer's own 30 seconds: " + ran, ran <= 30000 && ran > 26000);
        // it does not allow it again for a minute
        j = LevelJob.speed();
        Job.begin(j);
        b.until(j, Job.WAITS, 9000);
        b.r.run(1000, true);
        j.choose(0);
        check(w + "not again right away: " + j.note, j.note.contains("Again in ") && on(b, kind, false).isEmpty());
        j.stop("");
        // whatever is not clear ends it: it moves, it races, it dies, it says nothing any more, the page
        for (int how = 0; how < 5; how++) {
            b.r.run(62000, true);
            final LevelJob k = begun(b, kind, false);
            rpm(b, kind, 1000);
            b.r.run(3000, true);
            check(w + how + ": on: " + k.said + k.note, !on(b, kind, false).isEmpty());
            if (how == 0) b.r.talk = "88 29 10 02 00 F0";
            else if (how == 1) rpm(b, kind, 1700);
            else if (how == 2) rpm(b, kind, 0);
            else if (how == 3 && kind == OLD_BOX) ((Rig.Ls6) b.m.before).values.remove("000C");
            else if (how == 3) ecu(b.r).values.remove("000C");
            else k.stop("the page was left");
            long took = until(b, () -> on(b, kind, false).isEmpty(), 9000);
            b.r.run(200, true);
            check(w + how + ": given back after " + took + " ms: " + k.said, took <= (how == 3 ? 2600 : 1000) && k.state == Job.STOPPED);
            check(w + how + ": and it says why: " + k.said, k.said.contains(new String[]{"moves", "faster than", "does not run", "does not say", "page was left"}[how]));
            JobTests.turns(b, true);
        }
        b.r.run(2000, true);
        b.over(w);
    }

    private static void spark(int kind) {
        String w = KIND[kind] + "spark, ";
        JobTests.Bench b = new JobTests.Bench(kind);
        LevelJob j = begun(b, kind, true);
        same(w + "1 degree", "20000300" + "00", on(b, kind, true));
        for (int i = 0; i < 12; i++) {
            j.choose(0);
            b.r.run(300, true);
        }
        check(w + "10 degrees, and no more: " + on(b, kind, true) + j.note, on(b, kind, true).equals("20001C0000") && j.level() == 10 && j.note.contains("not go further"));
        // somebody steps on the gas
        rpm(b, kind, 2600);
        long took = until(b, () -> on(b, kind, true).isEmpty(), 5000);
        check(w + "it does not idle any more: given back after " + took + " ms: " + j.said, took <= 900 && j.state == Job.STOPPED);
        j = begun(b, kind, true);
        long ran = until(b, () -> on(b, kind, true).isEmpty(), 90000);
        check(w + "a minute at most: " + ran + " " + j.said, ran <= 60500 && b.until(j, Job.DONE, 2000));
        b.r.run(1000, true);
        b.over(w);
    }

    /** On a 2004 the Tech 2 ends the fans after four minutes: nobody lets them run longer there. */
    private static void fans() {
        JobTests.Bench b = new JobTests.Bench(OLD_BOX);
        Fans.start(Fans.LOW, 30);
        b.r.run(4000, true);
        check("2004: four minutes at most: " + Fans.left(), Fans.runs() && Fans.left() <= 240000 && Fans.most() == 4);
        Fans.end("");
        b.r.run(1500, true);
        b.over("fans: ");
        b = new JobTests.Bench(CABLE);
        Fans.start(Fans.LOW, 30);
        b.r.run(4000, true);
        check("2006: half an hour: " + Fans.left(), Fans.runs() && Fans.left() > 1700000 && Fans.most() == 30);
        Fans.end("");
        b.r.run(1500, true);
        b.over("fans: ");
        // nobody has heard the engine computer yet: the year says it, the one he picked or the one the car said
        int was = Engine.year;
        Engine.fresh(true);
        for (int year = 2003; year <= 2007; year++) {
            Engine.year = year == 2003 ? 0 : year;
            same("not heard yet, " + Engine.year, year == 2004 || year == 2005 ? 4 : 30, Fans.most());
            same("and that is the last of the quick ones", Fans.most(), FanPick.quick()[FanPick.quick().length - 1]);
        }
        Engine.year = 2004;
        Engine.heard(true, true, false, SystemClock.now);
        same("what the engine computer says counts more", 30, Fans.most());
        Engine.year = was;
        Engine.fresh(true);
    }
}
