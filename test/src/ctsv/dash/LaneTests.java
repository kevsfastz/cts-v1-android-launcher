package ctsv.dash;

import android.os.SystemClock;

import java.util.ArrayList;
import java.util.List;

import static ctsv.dash.LinkTests.BOX_AND_CABLE;
import static ctsv.dash.LinkTests.CABLE;
import static ctsv.dash.LinkTests.ecu;
import static ctsv.dash.LinkTests.on;
import static ctsv.dash.Tests.check;
import static ctsv.dash.Tests.same;

/** The shift light with the cable alone: how fast the rpm comes near the shift point, and that nothing else waits for it. */
final class LaneTests {
    private LaneTests() {
    }

    static void all() {
        pull();
        steady();
        firstThings();
        trouble();
        others();
        looks();
    }

    /** Back from the shift light, and the car stands: the trunk is looked at at once, but the cable still listens between that and the doors. */
    private static void looks() {
        long least = Long.MAX_VALUE;
        int trunk = 0;
        for (int i = 0; i < 12; i++) {
            Rig r = car();
            r.talk = "88 29 10 02 00 00";
            final ArrayList<Long> at = new ArrayList<Long>();
            final int[] n = {0};
            r.device.module = q -> {
                if (!q.matches("6C (A[0-3] F1 2A 01 11|42 F1 2A 01 10)")) return;
                at.add(SystemClock.now);
                if (q.startsWith("6C 42")) n[0]++;
            };
            Page p = new Page();
            Fast.shift(6200);
            r.run(3000 + 290 * i, true);
            for (double v = 2500; v < 6000; v += 2) {
                rpm(r, v);
                r.run(r.step, SystemClock.now % 100 < r.step);
            }
            check("near the shift point", Lane.in());
            rpm(r, 900);
            r.run(6000, true);
            for (int k = 1; k < at.size(); k++) least = Math.min(least, at.get(k) - at.get(k - 1));
            trunk += n[0];
            p.stop();
            r.device.module = null;
        }
        check("it listens between two looks after the shift light as well: " + least + " ms, the trunk " + trunk + " times", least >= Asks.APART_MS - 5 && trunk >= 24);
    }

    static void rpm(Rig r, double v) {
        int w = (int) Math.round(v * 4);
        ecu(r).values.put("000C", String.format("%04X", w));
    }

    /** What the page hears of the rpm. */
    static final class Hears implements Asks.Heard {
        final ArrayList<Long> at = new ArrayList<Long>();
        final ArrayList<Integer> rpm = new ArrayList<Integer>();

        @Override
        public void answer(String ask, int[] d, long when) {
            at.add(when);
            rpm.add((d[0] << 8 | d[1]) / 4);
        }

        @Override
        public void no(String ask, String why) {
        }

        /** the longest wait between two of them from the first moment on to the second, both ends count */
        long gap(long from, long to) {
            long last = from, most = 0;
            for (long t : at) {
                if (t < from || t > to) continue;
                most = Math.max(most, t - last);
                last = t;
            }
            return Math.max(most, to - last);
        }

        int n(long from, long to) {
            int n = 0;
            for (long t : at) if (t >= from && t <= to) n++;
            return n;
        }

        /** by how much the page is behind the engine at worst, in rpm, for one that gains this much in a second */
        int behind(long from, long to, double slope) {
            return (int) Math.round(gap(from, to) * slope / 1000);
        }
    }

    private static Rig car() {
        Rig r = LinkTests.car(CABLE);
        r.talk = Rig.DRIVES;
        rpm(r, 2000);
        return r;
    }

    static final class Page {
        final Hears rpm = new Hears();
        final LinkTests.Got rest = new LinkTests.Got();
        final Asks.Sub a, b;

        Page() {
            a = Asks.watch(new String[]{Engine.ASK}, 0, rpm);
            b = Asks.watch(new String[]{"10 221470", "10 220005"}, 1000, rest);
        }

        void stop() {
            Fast.shift(0);
            a.stop();
            b.stop();
        }
    }

    /** From 2,500 to 6,400 rpm: first gear in 1.3 s, second in 2.5, third in 4.5, fourth in 8; without the lane and with it. */
    private static void pull() {
        for (double seconds : new double[]{1.3, 2.5, 4.5, 8}) {
            int[] values = new int[2];
            long[] gaps = new long[2];
            for (int with = 0; with < 2; with++) {
                Rig r = car();
                Rig.Tool t = (Rig.Tool) r.device;
                Page p = new Page();
                Fast.shift(with == 1 ? 6200 : 0);
                r.run(3000, true);
                double slope = 3900 / seconds;
                long in = 0, end = 0;
                for (double v = 2500; v < 6400; v += slope * r.step / 1000) {
                    rpm(r, v);
                    r.device.answers.put(Sender.RPM, Rig.RUNS);
                    r.run(r.step, SystemClock.now % 100 < r.step);
                    if (in == 0 && v > 6200 - Lane.BEFORE_RPM) {
                        in = SystemClock.now;
                        t.goneMost = 0;
                        p.rest.clear();
                    }
                    if (v <= 6200) end = SystemClock.now;
                }
                values[with] = (int) (p.rpm.n(in, end) * 1000L / (end - in));
                gaps[with] = p.rpm.gap(in, end);
                if (with == 1) check("oil pressure and coolant go on: " + p.rest.n("10 221470") + ", " + p.rest.n("10 220005"), p.rest.n("10 221470") >= (end - in) / 1200 && p.rest.n("10 220005") >= (end - in) / 1200 && p.rest.no.isEmpty());
                // he shifts, and lifts
                rpm(r, 3500);
                r.run(300, true);
                check("the rpm falls away: back home", !t.monitors && !Lane.in());
                check("never away for longer than four seconds and the way: " + t.goneMost, t.goneMost <= (with == 1 ? Lane.MOST_MS + 100 : 52));
                r.run(5000, true);
                check("told to stop: " + ecu(r).sends, ecu(r).sends.isEmpty());
                if (with == 1) check("the lights are asked for again", r.device.onBus.lastIndexOf(Sender.HEADLAMPS) > 20 && r.device.onBus.contains(Sender.DASH_LIGHTS));
                p.stop();
                r.run(4000, true);
                check("nothing broke: " + r.broken, r.broken == null);
                LinkTests.clean("lane: ", r);
            }
            System.out.printf("shift light at 6,200, cable alone, %.0f rpm more every second: from 4,000 on %d values a second and at most %d ms between two (%d rpm); before %d, %d ms (%d rpm)%n", 3900 / seconds,
                    values[1], gaps[1], Math.round(gaps[1] * 3.9 / seconds), values[0], gaps[0], Math.round(gaps[0] * 3.9 / seconds));
            check("fast near the shift point: " + values[1], values[1] >= 30 && values[0] <= 11);
            check("and no long wait: " + gaps[1], gaps[1] <= (seconds > 4.4 ? 150 : 60));
        }
    }

    /** At a steady speed there is nothing to see, and the body network is heard as always. */
    private static void steady() {
        for (int v : new int[]{3500, 4600, 6000}) {
            Rig r = car();
            Rig.Tool t = (Rig.Tool) r.device;
            Page p = new Page();
            Fast.shift(6200);
            long most = 0;
            r.run(4000, true);
            t.missed = 0;
            // the engine hunts a little: how often that looks like a rise is luck, so several times
            for (int n = 0; n < 6; n++) {
                java.util.Random d = new java.util.Random(v + 1000 * n);
                for (int i = 0; i < 1000; i++) {
                    rpm(r, v + 25 * d.nextGaussian());
                    r.run(20, true);
                    if (Lane.in()) most++;
                }
            }
            check(v + " rpm and steady: with the engine for " + most / 60 + " % of the time", most <= 900);
            p.stop();
            r.run(4000, true);
        }
        // the pedal on the floor in the highest gear: it hardly rises, and stays with the engine, but comes home every four seconds
        Rig r = car();
        Rig.Tool t = (Rig.Tool) r.device;
        Page p = new Page();
        Fast.shift(6200);
        r.run(3000, true);
        ecu(r).values.put("12B4", "62");
        rpm(r, 4500);
        r.talk = "88 13 10 11 FA";
        r.run(1000, true);
        t.goneMost = 0;
        int homes = t.gone.size(), rounds = 0;
        for (int i = 0; i < 600; i++) {
            rpm(r, 4500 + i);
            r.run(20, true);
            if (Lane.in()) rounds++;
        }
        check("the pedal on the floor: " + rounds, rounds >= 500);
        check("home every four seconds: " + t.goneMost, t.goneMost <= Lane.MOST_MS + 100 && t.gone.size() - homes >= 2);
        // he shifts without lifting: the rpm falls away and comes again
        for (int i = 0; i < 100 && !Lane.in(); i++) {
            rpm(r, 5200 + i);
            r.run(20, true);
        }
        r.run(300, true);
        int homeAt = -1, backAt = -1;
        for (int i = 0; i < 100; i++) {
            rpm(r, i < 20 ? 6200 - 90 * i : 4400 + 20 * (i - 20));
            r.run(20, true);
            if (homeAt < 0 && !Lane.in()) homeAt = i;
            if (homeAt >= 0 && backAt < 0 && Lane.in()) backAt = i;
        }
        check("a shift: home after " + homeAt * 20 + " ms, and back for the next gear after " + backAt * 20, homeAt >= 0 && homeAt <= 14 && backAt >= 19 && backAt <= 40);
        // off the pedal
        ecu(r).values.put("12B4", "00");
        r.talk = Rig.DRIVES;
        r.run(800, true);
        check("off the pedal: home", !Lane.in() && !t.monitors);
        // nobody looks at the rpm any more, and the page forgot to say so
        p.a.stop();
        for (int i = 0; i < 100; i++) {
            rpm(r, 4000 + 20 * i);
            r.run(20, true);
            check("nobody looks: not over there", !Lane.in());
        }
        p.stop();
        p = new Page();
        Fast.shift(6200);
        r.run(1000, true);
        // the page goes in the middle of a pull
        for (int i = 0; i < 40; i++) {
            rpm(r, 4000 + 30 * i);
            r.run(20, true);
        }
        check("in the middle of a pull", Lane.in());
        p.stop();
        r.run(100, true);
        check("the page goes: home at once", !Lane.in() && t.net == 12 && t.listening);
        r.run(1000, true);
        check("and the packets are over: " + ecu(r).told.subList(ecu(r).told.size() - 4, ecu(r).told.size()), ecu(r).sends.isEmpty());
    }

    private static Rig pulling(Page[] p) {
        Rig r = car();
        p[0] = new Page();
        Fast.shift(6200);
        r.run(3000, true);
        for (int i = 0; i < 60; i++) {
            rpm(r, 4000 + 20 * i);
            r.run(20, true);
        }
        return r;
    }

    /** A button of the driver, something that is given back, the fans, the button on the wheel. */
    private static void firstThings() {
        long worst = 0;
        for (int i = 0; i < 20; i++) {
            Page[] p = new Page[1];
            Rig r = pulling(p);
            check("over there", Lane.in());
            r.run(i * 7, true);
            int at = r.device.onBus.size();
            long from = SystemClock.now;
            Held.Op o = Sender.hold(Traction.PRESS, Traction.LET_GO, 0, 300, false);
            check("a button may be held", o != null);
            while (r.device.onBus.size() == at && SystemClock.now - from < 2000) {
                rpm(r, 5300);
                r.run(2, SystemClock.now % 100 < 2);
            }
            worst = Math.max(worst, SystemClock.now - from);
            check("it goes out: " + r.device.onBus.subList(at, r.device.onBus.size()), r.device.onBus.get(at).equals(Traction.PRESS));
            r.run(1500, true);
            check("and is given back", r.device.onBus.contains(Traction.LET_GO) && !Sender.holding());
            p[0].stop();
            r.run(500, true);
        }
        System.out.println("a button while the cable is with the engine for the shift light: on the wire after " + worst + " ms at worst");
        check("a button does not wait for the shift light: " + worst, worst <= 60);
        // the fans go on, and do not stop because of it
        Rig r = car();
        Fans.start(Fans.LOW, 10);
        r.run(3000, true);
        Page p = new Page();
        Fast.shift(6200);
        r.run(2000, true);
        ecu(r).values.put("12B4", "64");
        r.talk = "88 13 10 11 FE";
        boolean gone = false;
        int in = 0;
        for (int i = 0; i < 1000; i++) {
            rpm(r, 4200 + i);
            r.run(20, true);
            gone |= on(r, "20").isEmpty();
            if (Lane.in()) in++;
        }
        check("the fans run on next to it: " + in, !gone && Fans.runs() && in > 700);
        Fans.end("");
        r.run(500, true);
        check("and are given back in the middle of it", on(r, "20").isEmpty());
        // the car is about to say something that it says only once
        r.run(300, true);
        Asks.hush(SystemClock.now, 300);
        r.run(60, true);
        check("hush: home at once", !Lane.in() && ((Rig.Tool) r.device).listening);
        // reading the trouble codes
        r.run(1000, true);
        Codes.readAll();
        r.run(100, true);
        check("the codes: home at once", !Lane.in());
        p.stop();
        r.run(8000, true);
    }

    /** No packets, a silent engine computer, a car that goes to sleep, the key. */
    private static void trouble() {
        Rig r = car();
        ecu(r).noPackets = true;
        Page p = new Page();
        Fast.shift(6200);
        r.run(3000, true);
        for (int k = 0; k < 5; k++) for (int i = 0; i < 60; i++) {
            rpm(r, 4000 + 20 * i);
            r.run(20, true);
        }
        long now = SystemClock.now;
        check("no packets: visits as before, " + p.rpm.n(now - 3000, now) + " in 3 s", p.rpm.n(now - 3000, now) >= 24 && r.broken == null);
        ecu(r).noPackets = false;
        // it falls silent in the middle
        r.run(11000, true);
        for (int i = 0; i < 40; i++) {
            rpm(r, 4000 + 20 * i);
            r.run(20, true);
        }
        check("packets", Lane.in());
        ecu(r).silent = true;
        r.run(360, true);
        check("silent: home", !Lane.in() && r.broken == null);
        ecu(r).silent = false;
        r.run(3000, true);
        for (int i = 0; i < 40; i++) {
            rpm(r, 4000 + 20 * i);
            r.run(20, true);
        }
        check("and once more", Lane.in());
        // the body network is not dead because nobody listens to it
        ecu(r).values.put("12B4", "64");
        for (int i = 0; i < 175; i++) {
            rpm(r, 4800 + 4 * i);
            r.run(20, true);
        }
        check("the car does not sleep: " + r.events, !Rig.quiet && Rig.talking() && r.broken == null);
        // the key goes off
        r.parked = CarLink.parked = true;
        r.run(200, false);
        check("the key is off: home", !Lane.in());
        r.parked = CarLink.parked = false;
        p.stop();
        r.run(3000, true);
        LinkTests.clean("lane, trouble: ", r);
    }

    /** Next to a box nothing changes: it is that fast all the time. And the older engine has no such lane. */
    private static void others() {
        Rig r = LinkTests.car(BOX_AND_CABLE);
        Page p = new Page();
        Fast.shift(6200);
        r.run(3000, true);
        long from = SystemClock.now;
        for (int i = 0; i < 200; i++) {
            rpm(r, 4000 + 10 * i);
            r.run(20, true);
        }
        check("box and cable: " + p.rpm.n(from, SystemClock.now), p.rpm.n(from, SystemClock.now) >= 140 && !Lane.in());
        p.stop();
        r.run(1000, true);
        r = LinkTests.car(LinkTests.OLD_BOX);
        Hears h = new Hears();
        Asks.Sub s = Asks.watch(new String[]{Engine.ASK}, 0, h);
        Fast.shift(6200);
        r.run(3000, true);
        ((Rig.Ls6) r.device.module).values.put("000C", "4E 20");
        r.run(5000, true);
        check("2004: ten a second, " + h.n(SystemClock.now - 5000, SystemClock.now), h.n(SystemClock.now - 5000, SystemClock.now) >= 45 && !Lane.in() && r.broken == null);
        Fast.shift(0);
        s.stop();
    }
}
