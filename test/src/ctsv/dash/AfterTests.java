package ctsv.dash;

import android.os.SystemClock;

import java.util.ArrayList;
import java.util.List;

import static ctsv.dash.LinkTests.CABLE;
import static ctsv.dash.LinkTests.KIND;
import static ctsv.dash.Tests.check;
import static ctsv.dash.Tests.same;

/**
 * What is left in the car after a test. The rear body leaves its interior lights as they were told last, also when it has them back: on
 * 12/26/2026 they stood "On" for minutes, and the page said "It's off again."
 */
final class AfterTests {
    private AfterTests() {
    }

    static void all() {
        for (int kind = 0; kind < 3; kind++) {
            inside(kind);
            stubborn(kind);
            unknown(kind);
        }
        killed();
        for (int kind = 0; kind < 3; kind++) reverse(kind);
        show();
    }

    /** The rear body: bit 20 of its second packet stays as it was told, the reverse lamps go with their switch. */
    private static final class Rear implements java.util.function.Consumer<String> {
        final Rig r;
        final java.util.function.Consumer<String> before;
        final ArrayList<String> told = new ArrayList<String>();
        int out = 0xC0;
        boolean reverse, deaf, mute;

        Rear(Rig r) {
            this.r = r;
            before = r.device.module;
            r.device.module = this;
        }

        @Override
        public void accept(String f) {
            if (before != null) before.accept(f);
            if (!f.startsWith("6C 42 F1 ")) return;
            String d = f.substring(9);
            if (d.startsWith("AE 01")) {
                told.add(d.substring(6));
                if (d.startsWith("AE 01 10 10")) out |= 0x20;
                else if (d.startsWith("AE 01 10 00") && !deaf) out &= ~0x20;
                reverse = d.startsWith("AE 01 00 00 10 10");
                r.device.hear("6C F1 42 EE 01 E1");
            } else if (d.equals("2A 01 14") && !mute) r.device.hear("6C F1 42 6A 14 " + Signals.hex(out) + (reverse ? " 10" : " 00") + " 00 00 00 00");
        }
    }

    private static final String ON = "10 10 00 00 00 00", OFF = "10 00 00 00 00 00", NONE = "00 00 00 00 00 00";

    private static Book book() {
        ThisCar.load(new FakePrefs());
        ThisCar.choose(2006);
        for (int i = 0; i < 200 && Tech2.book() == null; i++) try {
            Thread.sleep(10);
        } catch (InterruptedException e) {
            throw new RuntimeException(e);
        }
        return Tech2.book();
    }

    private static void run(TestRun t, Rig r, long ms) {
        for (long i = 0; i < ms; i += 50) {
            r.run(50, true);
            t.look();
        }
    }

    private static void inside(int kind) {
        String w = KIND[kind] + "interior lights, ";
        Book b = book();
        for (int was = 0; was < 2; was++) {
            Rig r = LinkTests.car(kind).off();
            Rear rear = new Rear(r);
            if (was == 1) rear.out |= 0x20;
            TestRun t = new TestRun(b.test("42.do.inside"));
            t.tap(false);
            run(t, r, 2000);
            check(w + "on: " + t.state() + t.reason, t.state() == TestRun.RUNS && (rear.out & 0x20) != 0);
            run(t, r, 8000);
            check(w + "over: " + t.state(), t.state() == TestRun.READY);
            // off first, and then back; and what was on before is not switched off by a test
            same(w + "what it was told, " + was, was == 0 ? java.util.Arrays.asList(ON, OFF, NONE) : java.util.Arrays.asList(ON, NONE), rear.told);
            same(w + "as before", was, (rear.out & 0x20) >> 5);
            same(w + "and the page says so", was == 0 ? TestRun.OFF : "It was on before the test, and it still is.", t.note);
            check(w + "nothing to do", !t.stays());
            // stopped by hand, and left
            rear.told.clear();
            t.tap(false);
            run(t, r, 2000);
            t.tap(true);
            run(t, r, 2500);
            same(w + "stopped by hand: " + rear.told, was, (rear.out & 0x20) >> 5);
            check(w + "said: " + t.note, t.state() == TestRun.READY && t.note.equals(was == 0 ? TestRun.OFF : "It was on before the test, and it still is."));
            LinkTests.clean(w, r);
        }
        // one that goes with its switch
        Rig r = LinkTests.car(kind).off();
        Rear rear = new Rear(r);
        TestRun t = new TestRun(b.test("42.do.reverse"));
        t.tap(false);
        run(t, r, 9000);
        check(w + "reverse lights: " + t.note, !rear.reverse && t.note.equals(TestRun.OFF));
        LinkTests.clean(w, r);
    }

    /** It is still on after all of that: the page says what the car says, and has a button for it. */
    private static void stubborn(int kind) {
        String w = KIND[kind] + "stays on: ";
        Book b = book();
        Rig r = LinkTests.car(kind).off();
        Rear rear = new Rear(r);
        rear.deaf = true;
        TestRun t = new TestRun(b.test("42.do.inside"));
        t.tap(false);
        run(t, r, 12000);
        check(w + "it does not say that it is off: " + t.note, t.state() == TestRun.READY && t.note.equals(TestRun.STILL) && t.stays());
        t.tap(false);
        run(t, r, 6000);
        check(w + "it does not work yet: " + t.note, t.note.equals(TestRun.STILL) && t.stays());
        rear.deaf = false;
        rear.told.clear();
        t.tap(false);
        run(t, r, 6000);
        check(w + "now it does: " + t.note + rear.told, (rear.out & 0x20) == 0 && t.note.equals(TestRun.OFF) && !t.stays());
        check(w + "and nothing was switched on for it: " + rear.told, !rear.told.contains(ON) && rear.told.get(rear.told.size() - 1).equals(NONE));
        // the next test is a new one
        rear.deaf = true;
        t.tap(false);
        run(t, r, 2000);
        check(w + "a new one", t.state() == TestRun.RUNS && !t.stays());
        t.left("the page was left");
        run(t, r, 5000);
        rear.deaf = false;
        LinkTests.clean(w, r);
    }

    /** The car does not say what it does: then the page says that the car has it back, and no more. */
    private static void unknown(int kind) {
        String w = KIND[kind] + "no reading: ";
        Book b = book();
        Rig r = LinkTests.car(kind).off();
        Rear rear = new Rear(r);
        rear.mute = true;
        TestRun t = new TestRun(b.test("42.do.inside"));
        long from = SystemClock.now;
        t.tap(false);
        run(t, r, 2500);
        check(w + "it runs all the same: " + t.reason, t.state() == TestRun.RUNS);
        run(t, r, 9000);
        same(w + "no claim", TestRun.BACK, t.note);
        same(w + "and it was not switched off on a guess", java.util.Arrays.asList(ON, NONE), rear.told);
        LinkTests.clean(w, r);
    }

    /** The camera's wire hangs on the reverse lamps, so the radio says "reverse" while they are tested. The switch in the transmission knows better. */
    private static void reverse(int kind) {
        String w = KIND[kind] + "reverse lamps: ";
        Book b = book();
        for (int gear = 0; gear < 2; gear++) {
            Rig r = LinkTests.car(kind).off();
            Rear rear = new Rear(r);
            r.run(4000, true);
            check(w + "nobody has switched them", !Trial.reverses());
            TestRun t = new TestRun(b.test("42.do.reverse"));
            t.tap(false);
            run(t, r, 2000);
            check(w + "on, and the radio's word is ours", t.state() == TestRun.RUNS && rear.reverse && Trial.reverses());
            if (gear == 1) r.device.answers.put(Again.TRUNK.equals("42 2A0110") ? "6C 42 F1 2A 01 10" : "", "6C F1 42 6A 10 08 00 7B 00 00 00");
            run(t, r, 1500);
            check(w + "really in reverse: " + gear + " " + t.note, gear == 0 ? t.state() == TestRun.RUNS : t.state() == TestRun.READY && t.note.contains("in reverse") && !rear.reverse);
            run(t, r, 9000);
            check(w + "over, and from then on the radio is believed", !Trial.reverses() && !rear.reverse);
            LinkTests.clean(w, r);
        }
    }

    /** No music switches the reverse lamps. */
    private static void show() {
        for (LightShow.Row row : LightShow.TABLE) check("the show leaves the reverse lamps alone", ((row.first | row.second) & LightShow.REVERSE) == 0);
        check("nor are they on all the time", (LightShow.GLOW & LightShow.REVERSE) == 0);
    }

    /** The launcher is killed meanwhile: its next start switches it off first too. */
    private static void killed() {
        Book b = book();
        Rig r = LinkTests.car(CABLE).off();
        new Rear(r);
        final String[] note = {null};
        Sender.onHeld = (what, k) -> {
            note[0] = what;
            if (k != null) k.run();
        };
        TestRun t = new TestRun(b.test("42.do.inside"));
        t.tap(false);
        run(t, r, 2000);
        same("noted: off, and then back", "6C 42 F1 AE 01 " + OFF + "|6C 42 F1 AE 01 " + NONE, note[0]);
        String left = note[0];
        Sender.onHeld = null;
        t.left("");
        run(t, r, 3000);
        Rig.fresh();
        Sender.heldOwed(left);
        Rig next = new Rig(true, new Rig.Ecu());
        Rear rear = new Rear(next);
        rear.out |= 0x20;
        next.run(9000, true);
        List<String> want = java.util.Arrays.asList(OFF, NONE);
        same("and the next start does both, in this order", want, rear.told);
        check("it is off", (rear.out & 0x20) == 0);
    }
}
