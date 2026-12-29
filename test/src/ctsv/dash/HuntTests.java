package ctsv.dash;

import static ctsv.dash.LinkTests.BOX_AND_CABLE;
import static ctsv.dash.LinkTests.CABLE;
import static ctsv.dash.LinkTests.KIND;
import static ctsv.dash.LinkTests.OLD_BOX;
import static ctsv.dash.LinkTests.car;
import static ctsv.dash.LinkTests.clean;
import static ctsv.dash.LinkTests.ecu;
import static ctsv.dash.Tests.check;
import static ctsv.dash.Tests.same;

import android.os.SystemClock;

import java.util.ArrayList;
import java.util.Arrays;

/** Sentences that outlive their reason, and pages that give up too early: what was found in 3.0.2 on 12/28/2026, each by its number. */
final class HuntTests {
    private HuntTests() {
    }

    static void all() {
        FakePrefs p = new FakePrefs();
        ThisCar.load(p);
        ThisCar.choose(2006);
        Tech2.read();
        watch();
        for (int kind : new int[]{CABLE, BOX_AND_CABLE}) {
            half(kind);
            asleep(kind);
            jobs(kind);
        }
        old();
        locks();
        lights();
        options();
        stillOn();
        fobs();
        year();
        notThisYear();
        Codes.forget();
        OptionSet.forget();
        Job.shelf = null;
        ThisCar.load(p);
        ThisCar.choose(2006);
        Tech2.read();
    }

    private static void sleeps(Rig r) {
        r.device.deaf = true;
        r.run(4000, false);
        same("the car sleeps", Sender.SLEEPS, Sender.sendNot());
    }

    /** So it wakes up, and after a few seconds it can be asked. */
    private static void wakes(Rig r) {
        r.device.deaf = false;
        for (int i = 0; i < 300 && Sender.sendNot() != null; i++) r.run(100, true);
        same("the car can be asked", "null", "" + Sender.sendNot());
    }

    private static void watch() {
        Rig r = car(CABLE);
        Said.Watch w = new Said.Watch();
        check("nothing said", !w.over(""));
        check("a new sentence stays", !w.over("Cleared.") && !w.over("Cleared."));
        SystemClock.now += Said.MS - 1000;
        check("for two minutes", !w.over("Cleared."));
        SystemClock.now += 1000;
        check("and not longer", w.over("Cleared."));
        check("another one has a time of its own", !w.over("Changed."));
        Said.newKey();
        check("the next start takes it away", w.over("Changed."));
        Said.Watch k = new Said.Watch();
        k.otherKey(OptionSet.KEY);
        SystemClock.now += 3600000;
        check("what he has to do with the key stays until he does it", !k.otherKey(OptionSet.KEY));
        Said.newKey();
        check("and then it goes", k.otherKey(OptionSet.KEY));
        r.run(2000, true);
        wakes(r);
        for (String s : new String[]{Same.NO_CAR, Sender.OFF, Sender.KEY_OFF, Sender.SLEEPS, Sender.NOT_READY, Same.PARKED}) check("the reason is over: " + s, Said.over(s));
        check("what the car has said is no such reason", !Said.over("The car said no (conditions not right)."));
        sleeps(r);
        check("it sleeps: then it is one", !Said.over(Sender.SLEEPS));
        // 13: with the key on nobody is told to turn it on
        same("13: asleep", "No answer. Turn the key on and try again.", Same.noAnswer());
        wakes(r);
        same("13: awake", "No answer. Try again.", Same.noAnswer());
        clean("", r);
    }

    /** 8: the engine has a list of its own, and that one did not come. */
    private static void half(int kind) {
        String w = KIND[kind] + "8: ";
        Rig r = car(kind);
        Codes.forget();
        World.anew();
        r.device.answers.put(Codes.READ_ALL, "6C F1 10 59 00 00 FF");
        ecu(r).codes.add("04550012");
        Codes.readAll();
        boolean early = false;
        for (int i = 0; i < 100 && Codes.reading; i++) {
            r.run(100, true);
            early |= Codes.reading && !CodeSort.read().isEmpty();
        }
        check(w + "nobody says anything before that one is there", !early && Tech2.state("10").codes == 1);
        same(w + "then it says so", "Engine: 1 code now", "Engine: " + Tech2.state("10").line);
        ecu(r).silent = true;
        Codes.readAll();
        r.run(15000, true);
        check(w + "it did not come: " + Codes.found, !Codes.reading && Codes.engine == Codes.FAILED && Codes.found.get("10").isEmpty());
        same(w + "the tile", "Not all read", Tech2.state("10").line);
        same(w + "the note", Tech2.HALF, Tech2.all());
        same(w + "Troubleshooting", "Not all read", TroubleWords.engine(CodeSort.read(), 0, 0));
        same(w + "the search", "No answer", Tech2.absent("P0300", Tech2.scan()));
        ecu(r).silent = false;
        Codes.readAll();
        r.run(15000, true);
        same(w + "read again", "1 code now", Tech2.state("10").line);
        Codes.forget();
        clean(w, r);
    }

    /** 9: what is old says so. */
    private static void old() {
        Codes.forget();
        same("9: never read", "", Tech2.readAt());
        Codes.found.put("10", new ArrayList<String>());
        Codes.readAt = SystemClock.now;
        same("9: just now", "", Tech2.readAt());
        SystemClock.now += 30 * 60000;
        check("9: half an hour later: " + Tech2.readAt(), Tech2.readAt().matches("\\d+:\\d\\d [AP]M"));
        Car.demo = true;
        same("9: not in the demo", "", Tech2.readAt());
        Car.demo = false;
        Codes.forget();
    }

    /** 11, 31: tapped while the car sleeps, and then the key is on. */
    private static void asleep(int kind) {
        String w = KIND[kind] + "11: ";
        Rig r = car(kind);
        Book b = Tech2.book();
        TestRun t = new TestRun(b.test("42.do.inside"));
        sleeps(r);
        t.start();
        for (int i = 0; i < 20; i++) {
            r.run(100, false);
            t.look();
        }
        same(w + "a test says why", TestRun.REFUSED + " " + Sender.SLEEPS, t.state() + " " + t.reason);
        wakes(r);
        t.look();
        same(w + "and not any more when it can begin", TestRun.READY + " ", t.state() + " " + t.reason);
        t.note = "Stopped: the key is off.";
        t.look();
        check(w + "it was stopped", !t.note.isEmpty());
        Said.newKey();
        t.look();
        same(w + "the next start: nothing of before", "", t.note);
        clean(w, r);
    }

    private static void jobs(int kind) {
        String w = KIND[kind] + "31: ";
        JobTests.Bench x = new JobTests.Bench(kind);
        Rig r = x.r;
        sleeps(r);
        JobRun oil = new JobRun(JobRun.Kind.OIL);
        oil.begin();
        check(w + "it waits: " + oil.words().big, oil.state() == JobRun.WORK && oil.soon() && oil.words().big.equals("One moment"));
        for (int i = 0; i < 20; i++) {
            r.run(100, false);
            oil.look();
        }
        check(w + "for a few seconds", oil.soon());
        for (int i = 0; i < 40; i++) {
            r.run(100, false);
            oil.look();
        }
        check(w + "and then it says why: " + oil.words().line, oil.state() == JobRun.STOPPED && oil.again() && oil.words().line.equals(Sender.SLEEPS));
        wakes(r);
        for (int i = 0; i < 60 && !(oil.state() == JobRun.WORK && oil.job() != null && oil.job().state == Job.WAITS); i++) {
            oil.look();
            r.run(100, true);
        }
        check(w + "the car is there, and it reads by itself: " + oil.words().big, oil.state() == JobRun.WORK && oil.job() != null && oil.job().state == Job.WAITS);
        oil.left("the page was left", false);
        r.run(1000, true);
        // the key has just been turned, and a second later it can be asked
        sleeps(r);
        r.device.deaf = false;
        oil = new JobRun(JobRun.Kind.OIL);
        oil.begin();
        for (int i = 0; i < 45; i++) {
            r.run(100, true);
            oil.look();
        }
        check(w + "right after the key: it did not give up: " + oil.words().big + " " + oil.words().line, oil.state() == JobRun.WORK && !oil.soon());
        oil.left("the page was left", false);
        wakes(r);
        // a job that asks something first goes back to what stands there before the start
        sleeps(r);
        JobRun steer = new JobRun(JobRun.Kind.STEER);
        steer.begin();
        for (int i = 0; i < 60; i++) {
            r.run(100, false);
            steer.look();
        }
        check(w + "stopped, and it can be tried again", steer.state() == JobRun.STOPPED && steer.again());
        wakes(r);
        steer.look();
        same(w + "with the key on it begins from the start", JobRun.BEFORE, steer.state());
        // he stops it himself: nothing begins by itself after that
        sleeps(r);
        steer.begin();
        steer.stop();
        check(w + "stopped while it waits: nothing begins", steer.state() == JobRun.BEFORE && !steer.soon());
        wakes(r);
        r.run(1000, true);
        // the radio slept, or another app was in front: what was tapped a while ago does not begin, and nothing real in the demo
        for (int demo = 0; demo < 2; demo++) {
            sleeps(r);
            steer = new JobRun(JobRun.Kind.STEER);
            steer.begin();
            check(w + "it waits", steer.soon());
            r.run(demo == 1 ? 1000 : 9000, false);
            wakes(r);
            Car.demo = demo == 1;
            steer.look();
            same(w + (demo == 1 ? "demo data is on: " : "nobody looked for so long: ") + "nothing begins", JobRun.BEFORE + " false false", steer.state() + " " + steer.soon() + " " + Job.busy());
            Car.demo = false;
        }
        clean(w, r);
    }

    /** 12, 33: the page with the car's own settings. */
    private static void locks() {
        Rig r = car(CABLE);
        final boolean[] says = {true};
        final java.util.function.Consumer<String> before = r.device.module;
        r.device.module = f -> {
            if (before != null) before.accept(f);
            if (says[0] && f.equals("C9 C4 80 33")) CarMenu.heard("A8 C5 42 B3");
        };
        CarMenu.forget(Sender.SLEEPS);
        same("12: the page is open and the car went away", "false " + Sender.SLEEPS, CarMenu.any() + " " + CarMenu.status);
        for (int i = 0; i < 3; i++) {
            CarMenu.look();
            r.run(1000, true);
        }
        check("12: it is asked again by itself: " + CarMenu.status, CarMenu.any() && !CarMenu.status.contains("sleeps"));
        says[0] = false;
        CarMenu.forget(Sender.SLEEPS);
        int bus = r.device.onBus.size();
        for (int i = 0; i < 20; i++) {
            CarMenu.look();
            r.run(1000, true);
        }
        int n = 0;
        for (String f : r.device.onBus.subList(bus, r.device.onBus.size())) if (f.equals("C9 C4 80 33")) n++;
        check("12: not more often than every five seconds: " + n, n >= 3 && n <= 5);
        check("12: and nobody is told to turn the key on: " + CarMenu.status, !CarMenu.status.contains("key"));
        CarMenu.heard("A8 C5 42 B3");
        CarMenu.set(CarMenu.DELAYED, 0);
        r.run(3500, true);
        same("33: no answer: the row stays", CarMenu.LOST + " No answer. Reading it again.", CarMenu.has[CarMenu.DELAYED] + " " + CarMenu.status);
        r.run(3500, true);
        check("33: and that has an end: " + CarMenu.status, CarMenu.status.startsWith("The car has not said"));
        CarMenu.heard("A8 C5 42 33");
        same("33: it says it after all", "0 ", CarMenu.has[CarMenu.DELAYED] + " " + CarMenu.status);
        CarMenu.forget(Same.NO_CAR);
        clean("", r);
    }

    /** 28: the running lights in Settings. */
    private static void lights() {
        Rig r = car(CABLE);
        Drl.block = new int[]{0xFF, 0xFF, 1, 0x0E, 0x93, 0};
        Drl.status = "Saved: \"On, United States\". Now turn the key off for 10 s, then on.";
        Drl.look();
        SystemClock.now += 600000;
        r.run(3000, true);
        Drl.look();
        check("28: running lights: it stays until he has done it", Drl.status.contains("turn the key off"));
        Said.newKey();
        Drl.look();
        check("28: and then it says what the car has: " + Drl.status, Drl.status.startsWith("The car has \"") && !Drl.status.contains("key"));
        Drl.status = "";
        Drl.block = null;
        clean("", r);
    }

    /** 28, 32: an option of the Tech 2. */
    private static void options() {
        JobTests.Bench x = new JobTests.Bench(CABLE);
        FakePrefs p = new FakePrefs();
        Job.shelf = new Kept(p);
        OptionSet.forget();
        Book.Option drl = Tech2.book().option("40.set.drl");
        sleeps(x.r);
        OptionSet.ask(drl);
        x.r.run(4500, false);
        same("32: nobody was asked: that is no \"No answer\"", "Not read / " + Sender.SLEEPS, OptionSet.word(drl) + " / " + OptionSet.why(drl));
        wakes(x.r);
        for (int i = 0; i < 60 && !OptionSet.word(drl).startsWith("On"); i++) {
            x.r.run(100, true);
            OptionSet.look(drl);
        }
        OptionSet o = new OptionSet(drl, p);
        o.change(drl.choices.get(3));
        for (int i = 0; i < 300 && o.busy(); i++) {
            x.r.run(100, true);
            o.look();
        }
        o.look();
        check("28: changed: " + o.said, o.changed && o.said.startsWith("Changed."));
        SystemClock.now += 600000;
        x.r.run(1000, true);
        o.look();
        check("28: ten minutes later he is still told about the key, and no more how it went", o.changed && o.said.isEmpty());
        Said.newKey();
        o.look();
        check("28: he has done it", !o.changed);
        // the crank relearn says the same at its end
        try {
            JobRun crank = new JobRun(JobRun.Kind.CRANK);
            Job done = new CrankJob();
            done.state = Job.DONE;
            done.said = "The engine went up to 4,900 rpm. Leave the key off for 10 seconds and start again.";
            java.lang.reflect.Field f = JobRun.class.getDeclaredField("job");
            f.setAccessible(true);
            f.set(crank, done);
            crank.look();
            check("28: crank relearn: " + crank.words().big, crank.words().big.equals("Now turn the key off"));
            Said.newKey();
            crank.look();
            same("28: crank relearn, after the key", JobRun.BEFORE, crank.state());
            // where a screw is still open nobody takes the words away
            JobRun bleed = new JobRun(JobRun.Kind.BLEED);
            Job stopped = new BleedJob();
            stopped.state = Job.STOPPED;
            stopped.said = "Stopped: the key is off.";
            f.set(bleed, stopped);
            bleed.look();
            Said.newKey();
            bleed.look();
            check("the bleed screw: " + bleed.words().line, bleed.state() == JobRun.STOPPED && bleed.words().line.contains("bleed screw"));
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
        OptionSet.forget();
        x.r.run(2000, true);
    }

    /** 19, 47: "still on" and "has not said that it's off" are about this start. */
    private static void stillOn() {
        Rig r = car(CABLE);
        TestRun t = new TestRun(Tech2.book().test("42.do.inside"));
        try {
            java.lang.reflect.Field f = TestRun.class.getDeclaredField("stays");
            f.setAccessible(true);
            f.set(t, true);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
        t.note = TestRun.STILL;
        t.look();
        SystemClock.now += 600000;
        r.run(1000, true);
        t.look();
        check("19: ten minutes later it is still on, and can be switched off", t.stays() && t.note.equals(TestRun.STILL));
        Said.newKey();
        t.look();
        check("19: after a new key nobody knows that: " + t.note, !t.stays() && t.note.isEmpty());
        t.note = TestRun.UNSAID;
        t.look();
        SystemClock.now += Said.MS;
        r.run(1000, true);
        t.look();
        same("47: \"after 5 seconds\" does not stand there for hours", "", t.note);
        clean("", r);
    }

    /** 20: the car says each of the two words once, and one of them can get lost. */
    private static void fobs() {
        for (String s : new String[]{"was not learned", "Nothing was changed that we know of"}) {
            String src = "";
            try {
                for (String f : new String[]{"FobJob", "JobRun"}) src += new String(java.nio.file.Files.readAllBytes(new java.io.File(System.getProperty("assets"), "../src/ctsv/dash/" + f + ".java").toPath()), "UTF-8");
            } catch (java.io.IOException e) {
                throw new IllegalStateException(e);
            }
            check("20: nobody says \"" + s + "\"", !src.contains(s));
        }
    }

    /** A page that was opened with the book of a 2006, and the car is another year that does not have this test: it does not start. */
    private static void notThisYear() {
        for (int kind = 0; kind < 2; kind++) for (int k = 0; k < 2; k++) {
            String w = KIND[kind] + "another year, " + k + ": ";
            Rig r = car(kind);
            FakePrefs p = new FakePrefs();
            ThisCar.load(p);
            // the speakers one by one: only 2005 and 2006 have that. Or one that both years have, in two taps
            TestRun t = new TestRun(Book.of(2006).test(k == 0 ? "81.do.sp_lf" : "42.do.trunk"));
            t.look();
            t.care = "Something can happen.";
            t.tap(false);
            check(w + "the first of two taps", t.asks());
            p.edit().putInt(ThisCar.CHOSEN, 2007).apply();
            ThisCar.load(p);
            Tech2.read();
            same(w + "the book is another one", 2007, Tech2.book() == null ? 0 : Tech2.book().year);
            t.look();
            check(w + "the first tap was for what stood there", !t.asks());
            if (k == 1) {
                same(w + "it can start", TestRun.READY, t.state());
                ThisCar.load(new FakePrefs());
                continue;
            }
            int bus = r.device.onBus.size();
            for (int i = 0; i < 3; i++) {
                t.look();
                same(w + "it says so", TestRun.REFUSED + " Not on this car: " + AskList.NOT_HERE + " true", t.state() + " " + t.refused() + ": " + t.because() + " " + t.notHere());
                t.tap(false);
                t.tap(false);
                t.start();
                r.run(3000, true);
            }
            check(w + "nothing of it goes out", r.device.onBus.subList(bus, r.device.onBus.size()).stream().noneMatch(f -> f.startsWith("6C 81 F1 AE")));
            ThisCar.load(new FakePrefs());
            clean(w, r);
        }
    }

    /** 29: a 2004 whose year nobody knows yet. */
    private static void year() {
        Rig r = car(OLD_BOX);
        ThisCar.load(new FakePrefs());
        // the page was opened with the book of a 2006
        Book six = Book.of(2006);
        TestRun t = new TestRun(six.test("10.do.fans_low"));
        check("29: the year is not known", ThisCar.year() == 0);
        for (int i = 0; i < 40 && Engine.way() != Engine.BODY; i++) {
            Engine.want(SystemClock.now + 700);
            r.run(100, true);
        }
        Tech2.read();
        same("29: the book is another one by now", 2005, Tech2.book() == null ? 0 : Tech2.book().year);
        // as it was held before
        t.reason = Trial.UNKNOWN_TEST;
        t.look();
        same("29: the page has the test of this car, and says so", TestRun.READY + " " + TestRun.KNOWN, t.state() + " " + t.note);
        t.start();
        for (int i = 0; i < 60 && t.state() != TestRun.RUNS; i++) {
            r.run(100, true);
            t.look();
        }
        same("29: and it runs", TestRun.RUNS, t.state());
        t.stop();
        for (int i = 0; i < 60; i++) {
            r.run(100, true);
            t.look();
        }
        clean("29: ", r);
        Engine.fresh(true);
    }
}
