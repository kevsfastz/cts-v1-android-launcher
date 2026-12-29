package ctsv.dash;

import android.os.SystemClock;

import java.util.ArrayList;
import java.util.List;

import static ctsv.dash.LinkTests.BOX_AND_CABLE;
import static ctsv.dash.LinkTests.CABLE;
import static ctsv.dash.LinkTests.KIND;
import static ctsv.dash.Tests.check;
import static ctsv.dash.Tests.same;

/**
 * Starts of the real car, as they were recorded: one in which the adapter in the radio's harness left the amplifier off (12/20/2026), and one
 * in which everything the launcher does by itself came together while the air bag lamp went out (12/28/2026).
 */
final class RealStarts {
    private RealStarts() {
    }

    static void all() {
        for (int kind : new int[]{CABLE, BOX_AND_CABLE}) {
            leftOff(kind);
            others(kind);
            stuck(kind);
        }
        lamp();
        tapped();
        unsure();
        letGo();
        starter();
        oil();
        for (int kind = 0; kind < 2; kind++) sentences(kind == 0);
        deaf();
        pressed();
        missed();
        seldom();
        atStart();
        for (int kind = 0; kind < 2; kind++) answered(kind == 0);
    }

    // ---------- the traction mode over the pages ----------

    /**
     * 12/28/2026, 16:10:11: from everything off to on, traction off, competitive, and on again. What the cluster and the brake computer said, in ms. The words with
     * 9B are the only ones about traction off, and they are not said again.
     */
    private static final String[] PRESSES = ("0 88 2B 60 A0, 16 88 2B 28 07, 29 8A EA 28 20 9B 00, 80 8A EA 28 20 ED 00, 208 88 2B 60 20, 296 88 2B 60 20, 1080 88 2B 60 20, 1884 88 2B 60 20, "
            + "2233 88 2B 60 A0, 2264 88 2B 28 87, 2265 8A EA 28 A0 9B 00, 2381 88 2B 60 20, 2685 88 2B 60 20, "
            + "3289 88 2B 60 A0, 3338 8A EA 28 A0 E8 00, 3529 88 2B 60 20, 3745 8A EA 28 A0 E8 00, "
            + "4273 88 2B 60 A0, 4289 88 2B 28 07, 4302 8A EA 28 20 9B 00, 4314 8A EA 28 20 E8 00, 4489 88 2B 60 20, 4565 8A EA 28 20 E8 00, 5089 88 2B 60 20, 5381 8A EA 28 20 E8 00").split(", ");
    private static final int[] THEN = {Car.TC_ON, Car.TC_OFF, Car.COMPETITIVE, Car.TC_ON}, FROM = {0, 2233, 3289, 4273, 99999};

    /** The cable is deaf for the 130 ms after one of these presses, or already when the button goes down, and then he leaves it at that. */
    private static void pressed() {
        for (int early = 0; early < 2; early++) for (int k = 0; k < 4; k++) {
            String w = "cable: the button on 12/28/2026, press " + (k + 1) + (early == 1 ? " not heard" : " heard") + ", the answer not: ";
            Rig r = Tests.parked(true);
            Tests.BrakeBox b = new Tests.BrakeBox(r);
            Tests.hears(r);
            b.to(Car.STABILITY_OFF);
            r.run(6000, true);
            same(w + "everything is off", Car.STABILITY_OFF, Traction.shown());
            Tests.hears(r);
            long from = SystemClock.now;
            for (String x : PRESSES) {
                int sp = x.indexOf(' ');
                long at = Long.parseLong(x.substring(0, sp));
                if (at >= FROM[k + 1]) break;
                to(r, from + at);
                for (int i = 0; i < 4; i++) if (at >= FROM[i]) b.mode = THEN[i];
                if (at >= FROM[k] + early * -10 && at < FROM[k] + 130 && (early == 1 || at > FROM[k])) continue;
                Tests.hears(r);
                r.device.hear(x.substring(sp + 1));
            }
            long left = SystemClock.now;
            while (SystemClock.now < left + 40000 && !(CarLink.tractionKnown() && right(THEN[k]))) r.run(20, SystemClock.now % 100 < 20);
            check(w + "the tag is right after " + (SystemClock.now - left) + " ms: " + Traction.shown(), SystemClock.now - left <= 4000);
            r.run(35000, true);
            check(w + "and stays: " + Traction.shown(), right(THEN[k]));
            same(w + "and the warnings are the same", THEN[k] != Car.TC_ON, r.events.lastIndexOf("warning TRACTION CONTROL OFF true") > r.events.lastIndexOf("warning TRACTION CONTROL OFF false"));
        }
    }

    /** Traction off and competitive can't be told apart by asking: with either one traction is off, and that is what it says. */
    private static boolean right(int mode) {
        int is = Traction.shown();
        return is == mode || (mode == Car.COMPETITIVE && is == Car.TC_OFF);
    }

    /** Neither the press nor the answer was heard, from every mode to every other one. */
    private static void missed() {
        for (int is = 0; is < 4; is++) for (int then = 0; then < 4; then++) {
            if (is == then || (is == Car.COMPETITIVE && then == Car.TC_OFF)) continue;
            String w = "cable: from \"" + Traction.NAME[is] + "\" to \"" + Traction.NAME[then] + "\", and nothing of it was heard: ";
            Rig r = Tests.parked(true);
            Tests.BrakeBox b = new Tests.BrakeBox(r);
            Tests.hears(r);
            b.to(is);
            r.run(4000, true);
            same(w + "at first", is, Traction.shown());
            b.mode = then;
            long at = SystemClock.now;
            int want = then == Car.COMPETITIVE ? Car.TC_OFF : then;
            while (SystemClock.now < at + 60000 && Traction.shown() != want) r.run(50, true);
            check(w + "the tag is right after " + (SystemClock.now - at) + " ms", SystemClock.now - at <= 31500);
            check(w + "known, and sure", CarLink.tractionKnown() && Car.traction == want && Rig.car.stabilityOff() == (want == Car.STABILITY_OFF));
        }
        // the car's words alone
        for (int early = 0; early < 2; early++) {
            CarState s = new CarState(Tests.quietEvents());
            long at = 100000;
            for (String f : new String[]{"28 FF 40 06 07 0A 0A", "88 2B 28 07", "8A EA 28 20 9B 00"}) s.frame(Signals.bytes(f), at);
            s.frame(Signals.bytes(Traction.PRESS), at + 5000);
            boolean took = s.tractionAsked(Signals.bytes("00 06 00 C0 A0 00"), at + 5000 + (early == 0 ? 90 : 400));
            same("the mode of just before the press is no answer, " + early, early == 1, took && s.tractionKnown());
        }
        CarState s = new CarState(Tests.quietEvents());
        for (String f : new String[]{"28 FF 40 06 07 0A 0A", "88 2B 28 87", "8A EA 28 A0 9B 00", "8A EA 28 A0 E8 00"}) s.frame(Signals.bytes(f), 100000);
        check("competitive stays what the car has called it", s.tractionAsked(Signals.bytes("00 02 08 C0 A0 00"), 110000) && s.traction() == Car.COMPETITIVE);
        s.frame(Signals.bytes(Traction.PRESS), 120000);
        check("after a press that is not known any more", s.tractionAsked(Signals.bytes("00 02 08 C0 A0 00"), 122000) && s.traction() == Car.TC_OFF);
        // 12/22/2026: competitive ends and stability goes off 10 ms later. When nothing follows, everything is on and that word was missed
        for (String f : new String[]{"8A EA 28 A0 E8 00", "8A EA 28 20 E8 00"}) s.frame(Signals.bytes(f), 130000);
        check("competitive is over, and nothing else was heard: not known", !s.tractionKnown());
        s.frame(Signals.bytes("8A EA 28 A0 ED 00"), 130010);
        check("stability off follows", s.tractionKnown() && s.traction() == Car.STABILITY_OFF);
        // what is no answer changes nothing: bits nobody has seen, and a brake computer that has turned it off because it is broken
        for (String d : new String[]{"00 04 00", "00 00 00", "00 02 00", "00 06 08", "02 02 08", "10 00 08", "01 00 08"}) {
            Rig r = Tests.parked(true);
            r.device.answers.put(Rig.Device.MODE, "6C F1 28 6A 21 " + d + " C0 A0 00");
            r.run(70000, true);
            same("cable: " + d + " is no mode that somebody has picked", Car.TC_ON, Traction.shown());
        }
    }

    private static int asked(Rig r, int from) {
        return count(r.device.onBus.subList(from, r.device.onBus.size()), Rig.Device.MODE);
    }

    /** It costs the cable a tenth of a second of hearing each time: seldom, and never when it can't be of use or is in the way. */
    private static void seldom() {
        String w = "the traction mode is asked for, ";
        Rig r = Tests.parked(true);
        r.run(30000, true);
        int at = r.device.onBus.size();
        r.run(300000, true);
        check(w + "in five minutes: " + asked(r, at), asked(r, at) >= 9 && asked(r, at) <= 10);
        // somebody is at work in the car
        Asks.Sub job = Asks.job(new String[]{"28 2A0120"}, 400, new Asks.Heard() {
            @Override
            public void answer(String ask, int[] data, long when) {
            }

            @Override
            public void no(String ask, String why) {
            }
        });
        r.run(500, true);
        at = r.device.onBus.size();
        r.run(60000, true);
        same(w + "not while a job goes on", 0, asked(r, at));
        job.stop();
        Held.Op o = Sender.hold(Traction.PRESS, Traction.LET_GO, 800, 60000, false);
        r.run(500, true);
        at = r.device.onBus.size();
        r.run(40000, true);
        same(w + "not while something is held", 0, asked(r, at));
        Sender.letGo(o, "");
        r.run(35000, true);
        // the page with the shift light, and the engine turns fast
        Fast.shift(6200);
        r.talk = "88 1B 10 10 4E 20";
        r.run(1000, true);
        at = r.device.onBus.size();
        r.run(60000, true);
        same(w + "not near the shift point", 0, asked(r, at));
        r.talk = Rig.RUNS;
        r.run(3000, true);
        same(w + "but right after it", 1, asked(r, at));
        Fast.shift(0);
        // it does not answer, or this car has another one
        r.device.answers.remove(Rig.Device.MODE);
        Tests.hears(r);
        r.device.hear(Traction.PRESS);
        at = r.device.onBus.size();
        r.run(300000, true);
        // each time it goes out twice, like all questions
        same(w + "and nobody answers: six times", 12, asked(r, at));
        at = r.device.onBus.size();
        r.run(300000, true);
        same(w + "and then not any more", 0, asked(r, at));
        Tests.hears(r);
        r.device.hear(Traction.PRESS);
        at = r.device.onBus.size();
        r.run(10000, true);
        same(w + "and again after the next press", 6, asked(r, at));
        for (String key : new String[]{"06", "03"}) {
            Tests.key(r, key);
            at = r.device.onBus.size();
            r.talk = "48 33 28 2A 00";
            r.run(60000, true);
            same(w + "not with the key on " + key, 0, asked(r, at));
        }
        Tests.key(r, "07");
        // once the first questions of a start are through
        r.run(20000, true);
        check(w + "with the next key it is: " + asked(r, at), asked(r, at) >= 1);
        for (int kind : new int[]{LinkTests.OLD_BOX, BOX_AND_CABLE}) {
            r = car(kind);
            at = r.device.onBus.size();
            r.run(70000, true);
            same(w + "a box hears everything, " + kind, 0, asked(r, at));
        }
    }

    /** The brake computer says after the start that everything is on, and the cable misses it: the mode of every start is not left out for that. */
    private static void atStart() {
        String w = "cable: at start, and what the car says about its mode is not heard: ";
        AtStart.over();
        AtStart.store = new Tests.Kept();
        AtStart.host = () -> true;
        AtStart.traction = AtStart.COMPETITIVE;
        Rig r = Tests.parked(true);
        Tests.BrakeBox b = new Tests.BrakeBox(r);
        SystemClock.now += 61000;
        Tests.key(r, "03");
        r.run(2000, true);
        b.unheard = true;
        Tests.start(r, b);
        b.unheard = false;
        r.run(20000, true);
        same(w + AtStart.said, Car.COMPETITIVE + " " + Car.COMPETITIVE + " ", b.mode + " " + Traction.shown() + " " + AtStart.said);
        over();
    }

    /** A button on the Traction page, and the car's word about it was missed: the sentence that says so goes with the answer. */
    private static void answered(boolean tool) {
        String w = (tool ? "cable: " : "box: ") + "a tap whose answer was not heard, ";
        for (int did = 0; did < 3; did++) {
            Rig r = Tests.parked(tool);
            Tests.BrakeBox b = new Tests.BrakeBox(r);
            Tests.hears(r);
            b.to(Car.TC_ON);
            r.run(3000, true);
            int mode = did == 2 ? Car.COMPETITIVE : Car.TC_OFF;
            Traction.tap(mode, false);
            r.run(500, true);
            b.unheard = true;
            Traction.tap(mode, false);
            if (did == 1) for (int i = 0; i < 1000 && b.presses == 0; i++) r.run(5, i % 20 == 0);
            if (did == 1) b.mode = Car.TC_ON;
            r.run(6000, true);
            b.unheard = false;
            same(w + "the mode is known, " + did, "true " + (did == 1 ? Car.TC_ON : Car.TC_OFF), CarLink.tractionKnown() + " " + Traction.shown());
            same(w + "and what it says, " + did, did == 0 ? "" : did == 1 ? "The car stayed in \"Everything on\". It didn't go to \"Traction off\"." : Traction.SILENT, Traction.said);
        }
    }

    /** 12/28/2026, 16:12:47: "You drove off first, so nothing was changed." It stood there until 16:36, after five more starts. */
    private static void sentences(boolean tool) {
        String w = tool ? "cable: " : "box: ";
        String drove = "You drove off first, so nothing was changed.";
        for (int ends = 0; ends < 4; ends++) {
            AtStart.over();
            AtStart.store = new Tests.Kept();
            AtStart.host = () -> true;
            AtStart.traction = AtStart.EVERYTHING_OFF;
            SystemClock.now += 61000;
            Rig r = Tests.parked(tool);
            Tests.BrakeBox b = new Tests.BrakeBox(r);
            Tests.key(r, "03");
            Tests.start(r, b);
            Car.moves = true;
            r.run(5000, true);
            same(w + "he drives off at once", drove, AtStart.said);
            Car.moves = false;
            r.run(60000, true);
            same(w + "a minute later it can still be read", drove, AtStart.said);
            if (ends == 0) r.run(61000, true);
            else if (ends == 1) {
                Tests.key(r, "03");
                r.run(2000, true);
                Tests.key(r, "07");
                r.run(200, true);
            } else if (ends == 2) AtStart.picks();
            else {
                Tests.hears(r);
                b.to(Car.TC_OFF);
                r.run(200, true);
            }
            same(w + (ends == 0 ? "after two minutes" : ends == 1 ? "at the next key" : ends == 2 ? "another choice" : "another mode"), "", AtStart.said);
            over();
        }
        // the same for the buttons of the other pages, when the radio comes back with the page it went to sleep with
        Rig r = Tests.parked(tool);
        for (int ends = 0; ends < 2; ends++) {
            Traction.tap(Car.traction, false);
            Car.moves = true;
            CarDo.start(CarDo.WINDOWS_UP);
            Fans.start(Fans.LOW, 1);
            r.run(3000, true);
            Fans.end("the car moves");
            Car.moves = false;
            Sender.showStart();
            r.run(300, true);
            Sender.showEnd("the car is in reverse");
            r.run(1000, true);
            check(w + "each of them has something to say: " + Traction.said + CarDo.said + Fans.said + Sender.showOver, !Traction.said.isEmpty() && !CarDo.said.isEmpty() && !Fans.said.isEmpty() && !Sender.showOver.isEmpty());
            if (ends == 0) r.run(121000, true);
            else {
                Tests.key(r, "03");
                r.run(500, true);
                Tests.key(r, "07");
            }
            same(w + (ends == 0 ? "after two minutes" : "at the next key") + " all of them are gone", "", Traction.said + CarDo.said + Fans.said + Sender.showOver);
        }
    }

    // ---------- a cable that hears nothing ----------

    /** 12/28/2026, 16:32 to 16:34: the cable answers, and hands on nothing, with the key on. */
    private static void deaf() {
        String w = "a cable that hears nothing: ";
        // played with the adapter itself
        Rig r = new Rig(true, new Rig.Ecu());
        Deaf e = new Deaf();
        long from = SystemClock.now;
        e.opened(from);
        String why = null;
        while (why == null && SystemClock.now < from + 120000) {
            r.run(10, false);
            why = e.over(SystemClock.now, false, r.quiet, Rig.talking(), true);
        }
        check(w + "opened again after " + (SystemClock.now - from) + " ms: " + why, why != null && SystemClock.now - from <= 5000);
        // each time after twice as long, and not for ever: the radio may be on without the key
        StringBuilder s = new StringBuilder();
        e = new Deaf();
        for (int i = 0; i < 9; i++) s.append(again(e, true, true)).append(' ');
        same(w + "and again", "4 8 16 32 60 60 0 0 0 ", s.toString());
        e.newKey();
        same(w + "with the next key from the beginning", 4L, again(e, true, true));
        e.over(SystemClock.now, true, false, true, true);
        same(w + "and once the car was heard", 4L, again(e, true, true));
        // a box says itself that the car sleeps, and then it does
        same("a box: the car sleeps", 0L, again(new Deaf(), false, true));
        // everything else as it was: nothing at all, the car lost, and twice as long the next time
        same("a box that says nothing at all", 5L, again(new Deaf(), false, false));
        e = new Deaf();
        long[] lost = new long[5];
        for (int i = 0; i < 5; i++) {
            e.opened(SystemClock.now);
            long at = SystemClock.now;
            if (i == 2) e.over(SystemClock.now, true, false, true, false);
            while (e.over(SystemClock.now, true, false, false, false) == null) SystemClock.now += 100;
            lost[i] = (SystemClock.now - at) / 1000;
        }
        same("an adapter that lost the car", "[30, 60, 10, 20, 40]", java.util.Arrays.toString(lost));
    }

    /** After how many seconds it is opened again, 0 = not within five minutes. */
    private static long again(Deaf e, boolean cable, boolean quiet) {
        long at = SystemClock.now;
        e.opened(at);
        while (SystemClock.now < at + 300000) {
            if (e.over(SystemClock.now, false, quiet, false, cable) != null) return (SystemClock.now - at) / 1000;
            SystemClock.now += 100;
        }
        return 0;
    }

    /**
     * 12/20/2026, 16:31:34: the key off and on again within two seconds. At 3011 the adapter says "off", then every setting and the unmute,
     * and never "on": the amplifier takes them all and is silent, until the engine is started 77 seconds later. ms after the key goes off.
     */
    private static final String[] OFF = (""
            + "0 28 FF 40 06 07 08 0A, 32 28 FF 40 06 09 00 0A, 140 28 FF 40 06 09 00 0A, 738 CB 95 81 04 80, 754 CB 95 81 13 80, 767 CB 95 81 04 A1, "
            + "779 CB 95 81 08 A1, 936 CB 95 81 04 80, 985 CB 95 81 13 80, 996 CB 95 81 04 A1, 1008 CB 95 81 08 A1, 1039 AA 95 81 3D 00 32 40, "
            + "1048 08 FF 81 03, 1109 28 FF 40 06 03 00 0A, 1208 08 FF 81 03, 1215 28 FF 40 06 03 00 0A, 1816 CB 95 81 04 A1, 1828 CB 95 81 08 A1, "
            + "1958 28 FF 40 06 06 08 0A, 1974 28 FF 40 06 06 08 0A, 2053 28 FF 40 06 07 0A 0A, 2162 28 FF 40 06 07 0A 0A, 2858 CB 95 81 04 80, 2869 CB 95 81 13 80, "
            + "2880 CB 95 81 04 A1, 2894 CB 95 81 08 A1, 3011 8A 94 80 04 80 00 00 00, 3020 AA 95 81 04 80 00 00 00, 3031 8A 94 80 04 A1 00 00 00, 3040 8A 95 81 04 A1 00 00 00, "
            + "3060 8A 94 80 08 A1 0A 00, 3375 AA 95 81 3D 00 32 40, 3392 8A 95 81 08 A1 0A 00, 3930 CB 95 81 13 80, 3940 CB 95 81 13 80, 3987 CB 95 81 16 80, "
            + "3999 CB 95 81 17 80, 4010 CB 95 81 18 80, 4021 CB 95 81 19 80, 4072 CB 95 81 21 80, 4133 CB 95 81 24 80, 4148 08 FF 81 03, "
            + "4272 CB 95 81 16 80, 4288 CB 95 81 17 80, 4299 CB 95 81 18 80, 4316 CB 95 81 19 80, 4328 CB 95 81 21 80, 4352 CB 95 81 24 80, "
            + "4640 8A 94 80 16 A0 6D, 4640 AA 95 81 16 A0 6D, 4655 8A 94 80 16 80 80, 4662 AA 95 81 16 80 80, 4681 8A 94 80 18 80 80, 4691 AA 95 81 18 80 80, "
            + "4737 CB 95 81 13 80, 4766 8A 94 80 17 80 80, 4818 AA 95 81 17 80 80, 4825 8A 94 80 18 80 80, 4833 AA 95 81 18 80 80, 4847 8A 94 80 19 80 F0 80 80 80, "
            + "4857 AA 95 81 19 80 F0 80 80 80, 4870 8A 94 80 21 80 01 FF, 4883 AA 95 81 21 80 01 FF, 4895 8A 94 80 24 80 00 FF, 4908 AA 95 81 24 80 00 FF, 4916 8A 94 80 19 80 F0 95 80 FF, "
            + "4926 AA 95 81 19 80 F0 95 80 FF, 4965 8A 94 80 13 80 00, 4972 AA 95 81 13 80 00, 5008 8A 94 80 A1 80 01 FF, 5021 AA 95 81 A1 80 01 FF, 5045 8A 94 80 13 80 00, "
            + "5052 AA 95 81 13 80 00, 5093 8A 94 80 24 80 00 FF, 5120 AA 95 81 24 80 00 FF, 5157 8A 94 80 16 80 B6, 5168 AA 95 81 16 80 B6, 5246 8A 94 80 16 A0 6D, "
            + "5257 AA 95 81 16 A0 6D, 5327 8A 94 80 17 80 80, 5335 AA 95 81 17 80 80, 5431 8A 94 80 18 80 80, 5451 AA 95 81 18 80 80, 5549 8A 94 80 19 80 F0 95 80 FF, "
            + "5569 AA 95 81 19 80 F0 95 80 FF, 5638 8A 94 80 A1 80 01 FF, 5647 AA 95 81 A1 80 01 FF, 5755 8A 94 80 24 80 00 FF, 5773 AA 95 81 24 80 00 FF, 5885 08 FF 81 03, "
            + "7801 08 FF 81 03").split(", ");

    /** 12/28/2026, 15:58:08: the key goes to run with the engine on. The adapter tells the amplifier everything. ms after the key. */
    private static final String[] START = (""
            + "0 28 FF 40 06 07 0A 0A, 84 88 1B 10 10 0E 2B, 111 28 FF 40 06 07 0A 0A, 115 88 29 10 02 00 00, 195 88 4B 10 11 1D, 407 88 1B 10 10 0D 92, "
            + "675 88 4B 10 11 3D, 711 88 1B 10 10 0C CF, 735 CB 95 81 04 80, 759 CB 95 81 13 80, 795 CB 95 81 04 A1, 806 CB 95 81 08 A1, "
            + "959 CB 95 81 04 80, 971 CB 95 81 13 80, 1003 88 1B 10 10 0E 67, 1103 88 4B 10 11 46, 1320 88 1B 10 10 0F D5, 1324 8A EA 58 A0 94 50, "
            + "1336 AA 95 81 3D 00 32 40, 1480 CB 95 81 04 A1, 1516 CB 95 81 08 A1, 1528 08 FF 81 03, 1540 AA EB 60 A0 94 50, 1584 88 4B 10 11 4A, "
            + "1620 88 1B 10 10 0D A5, 1692 8A EA 58 A0 94 50, 1900 28 FF 40 06 07 0A 0A, 2156 CB 95 81 08 A1, 2168 CB 95 81 16 80, 2188 CB 95 81 17 80, "
            + "2196 08 FF 81 03, 2228 CB 95 81 18 80, 2240 CB 95 81 19 80, 2252 CB 95 81 21 80, 2264 CB 95 81 24 80, 2292 88 1B 10 10 0C 7B, "
            + "2428 8A EA 58 A0 94 50, 2456 AA EB 60 A0 94 50, 2472 8A 94 80 84 80 00 00 01, 2596 88 1B 10 10 0D 2E, 2600 AA 95 81 16 80 80, 2624 CB 95 81 13 80, "
            + "2637 8A 94 80 16 80 80, 2641 CB 95 81 04 A1, 2655 AA 95 81 16 80 80, 2664 CB 95 81 08 A1, 2784 8A 94 80 18 80 80, 2797 AA 95 81 18 80 80, "
            + "2813 8A 94 80 19 80 F0 80 80 80, 2829 AA 95 81 19 80 F0 80 80 80, 2880 8A 94 80 21 80 01 FF, 2893 88 1B 10 10 0E 6C, 2900 AA 95 81 21 80 01 FF, 2965 8A 94 80 24 80 00 FF, "
            + "2966 AA 95 81 24 80 00 FF, 2972 CB 95 81 17 80, 3027 8A 94 80 13 80 00, 3032 AA 95 81 13 80 00, 3104 8A 94 80 13 80 00, 3121 AA 95 81 13 80 00, "
            + "3229 88 1B 10 10 0F 04, 3464 CB 95 81 04 A1, 3468 8A 94 80 04 A1 00 00 00, 3472 CB 95 81 08 A1, 3480 8A 95 81 04 A1 00 00 00, 3496 8A 94 80 08 A1 0A 00, "
            + "3504 8A 95 81 08 A1 0A 00, 3528 88 1B 10 10 0D A2, 3800 CB 95 81 17 80, 3808 08 FF 81 03, 3856 8A 94 80 17 80 80, 3860 AA 95 81 17 80 80, "
            + "4853 88 1B 10 10 0D 0B, 5153 88 1B 10 10 0D 8E, 6490 88 1B 10 10 0D 0D, 6929 88 1B 10 10 0D 97").split(", ");

    /** The amplifier: it takes what the radio tells it and says it again. stuck: it does not turn on. */
    private static final class Bose implements java.util.function.Consumer<String> {
        final Rig r;
        final java.util.function.Consumer<String> before;
        final ArrayList<String> ours = new ArrayList<String>();
        final ArrayList<Long> at = new ArrayList<Long>();
        boolean on, muted = true, stuck;

        Bose(Rig r) {
            this.r = r;
            before = r.device.module;
            r.device.module = this;
        }

        /** Whoever says it: the adapter, or the launcher. */
        void told(String f) {
            if (f.startsWith("8A 94 80 84 80")) on = !stuck;
            if (f.startsWith("8A 94 80 04 80") || f.startsWith("CB 95 81 04 80")) on = false;
            if (f.equals("8A 94 80 13 80 00")) muted = false;
            if (f.equals("8A 94 80 93 80 00") || f.startsWith("CB 95 81 13 80")) muted = true;
        }

        @Override
        public void accept(String f) {
            if (before != null) before.accept(f);
            if (!f.startsWith("8A 94 80 ")) return;
            ours.add(f);
            at.add(SystemClock.now);
            told(f);
            if (f.equals(Amp.SOURCE_ON)) r.device.hear(stuck ? "AA 95 81 04 80 00 00 00" : "AA 95 81 84 80 00 00 01");
            else r.device.hear("AA 95 81 " + f.substring(9));
        }

        int sources() {
            return count(ours, Amp.SOURCE_ON);
        }
    }

    private static int count(List<String> l, String s) {
        int n = 0;
        for (String x : l) if (x.equals(s)) n++;
        return n;
    }

    /** A car that is awake, everything asked and set, with an amplifier. */
    private static Rig car(int kind) {
        SystemClock.now += 61000;
        Rig r = LinkTests.car(kind);
        r.talk = "48 33 28 2A 00";
        // it was on until now
        for (String f : new String[]{"AA 95 81 84 80 00 00 01", "08 FF 81 03"}) {
            Tests.hears(r);
            r.device.hear(f);
            r.run(20, true);
        }
        return r;
    }

    /** Plays what was recorded from now on. Returns when it began. */
    private static long play(Rig r, Bose b, String[] frames, long until) {
        long from = SystemClock.now;
        for (String x : frames) {
            int sp = x.indexOf(' ');
            to(r, from + Long.parseLong(x.substring(0, sp)));
            String f = x.substring(sp + 1);
            if (b != null) b.told(f);
            r.device.hear(f);
        }
        to(r, from + until);
        return from;
    }

    private static void to(Rig r, long at) {
        while (SystemClock.now < at) r.run(Math.min(r.step, at - SystemClock.now), SystemClock.now % 110 < r.step);
    }

    private static void leftOff(int kind) {
        String w = KIND[kind] + "the adapter leaves the amplifier off, ";
        for (int muted = 0; muted < 2; muted++) {
            Sound.mute = muted == 1 ? "8A 94 80 93 80 00" : "8A 94 80 13 80 00";
            Rig r = car(kind);
            Bose b = new Bose(r);
            long from = play(r, b, OFF, 12000);
            check(w + "on again", b.on);
            same(w + "told once", 1, b.sources());
            int i = b.ours.indexOf(Amp.SOURCE_ON);
            long when = b.at.get(i) - from;
            check(w + "4.5 s after the key and 3 s after its last \"off\": " + when, when >= 2053 + 4500 && when <= 2053 + 5400);
            check(w + "and after that the mute as the driver has it: " + b.ours.subList(i, b.ours.size()), b.ours.subList(i, b.ours.size()).contains(Sound.mute) && b.muted == (muted == 1));
            to(r, from + 40000);
            same(w + "not again", 1, b.sources());
            LinkTests.clean(w, r);
        }
        Sound.mute = "8A 94 80 13 80 00";
    }

    /** Nothing is said to an amplifier that is on, that is not there, or with the key off. */
    private static void others(int kind) {
        String w = KIND[kind] + "the amplifier, ";
        Rig r = car(kind);
        Bose b = new Bose(r);
        Tests.key(r, "03");
        r.run(3000, true);
        play(r, b, START, 30000);
        // the cable may have been deaf in just that moment: then it is told once more, as GM's radio does up to four times
        check(w + "the adapter has turned it on: " + b.sources(), b.on && b.sources() <= (kind == CABLE ? 1 : 0));
        // later than the adapter ever was
        r = car(kind);
        b = new Bose(r);
        Tests.key(r, "03");
        r.run(3000, true);
        String[] late = START.clone();
        ArrayList<String> l = new ArrayList<String>();
        for (String x : late) if (!x.contains(" 84 80 ")) l.add(x);
        l.add("4200 8A 94 80 84 80 00 00 01");
        l.sort(java.util.Comparator.comparingInt(x -> Integer.parseInt(x.substring(0, x.indexOf(' ')))));
        play(r, b, l.toArray(new String[0]), 30000);
        check(w + "the adapter takes 4.2 s: " + b.sources(), b.on && b.sources() <= (kind == CABLE ? 1 : 0));
        // the car slept, and the amplifier asks nobody: GM's radio says it all the same
        r = car(kind);
        b = new Bose(r);
        play(r, b, new String[]{"0 28 FF 40 06 03 00 0A", "3000 28 FF 40 06 07 0A 0A", "3500 08 FF 81 03"}, 30000);
        same(w + "nobody has said anything", "true 1", b.on + " " + b.sources());
        // no amplifier there
        SystemClock.now += 61000;
        r = LinkTests.car(kind);
        int at = r.device.onBus.size();
        play(r, null, new String[]{"0 28 FF 40 06 03 00 0A", "3000 28 FF 40 06 07 0A 0A"}, 30000);
        same(w + "not every car has one", 0, count(r.device.onBus.subList(at, r.device.onBus.size()), Amp.SOURCE_ON));
        // somebody turns it off again and again: twice it is told, and then left alone
        r = car(kind);
        b = new Bose(r);
        play(r, b, new String[]{"0 28 FF 40 06 03 00 0A", "3000 28 FF 40 06 07 0A 0A", "3500 08 FF 81 03"}, 10000);
        for (int i = 0; i < 4; i++) {
            Tests.hears(r);
            b.told("8A 94 80 04 80 00 00 00");
            r.device.hear("AA 95 81 04 80 00 00 00");
            r.run(8000, true);
        }
        same(w + "turned off again and again", "false 2", b.on + " " + b.sources());
        // the key goes off again
        r = car(kind);
        b = new Bose(r);
        play(r, b, new String[]{"0 28 FF 40 06 03 00 0A", "3000 28 FF 40 06 07 0A 0A", "3500 08 FF 81 03", "6900 28 FF 40 06 03 00 0A", "7010 28 FF 40 06 03 00 0A"}, 30000);
        same(w + "the key is off", 0, b.sources());
        // another adapter takes over two seconds after the key, and whatever was said before that is not known
        r = car(kind);
        b = new Bose(r);
        play(r, b, new String[]{"0 28 FF 40 06 03 00 0A", "3000 28 FF 40 06 07 0A 0A", "3500 08 FF 81 03", "3700 CB 95 81 04 80"}, 5000);
        Sender.disconnected();
        r = new Rig(kind == CABLE, kind == CABLE ? new Rig.Ecu() : null);
        Bose n = new Bose(r);
        n.on = false;
        long from = SystemClock.now;
        while (SystemClock.now < from + 20000) r.run(10, SystemClock.now % 1900 < 10 ? hear(r, "08 FF 81 03") : true);
        same(w + "box after cable", "true 1", n.on + " " + n.sources());
    }

    private static boolean hear(Rig r, String f) {
        r.device.hear(f);
        return true;
    }

    /** 12/22/2026: it says "off" to everything. */
    private static void stuck(int kind) {
        String w = KIND[kind] + "the amplifier is stuck, ";
        Rig r = car(kind);
        Bose b = new Bose(r);
        b.stuck = true;
        long from = play(r, b, OFF, 60000);
        same(w + "three times, and not on and on", 3, b.sources());
        Amp.music(true);
        to(r, from + 90000);
        same(w + "once more when music begins", 6, b.sources());
        Amp.music(true);
        to(r, from + 120000);
        same(w + "and then never again with this key", 6, b.sources());
        check(w + "and it is asked nothing: only what the radio says goes to it", r.device.onBus.stream().noneMatch(f -> f.startsWith("6C 81")));
        b.stuck = false;
        play(r, b, new String[]{"0 28 FF 40 06 03 00 0A", "3000 28 FF 40 06 07 0A 0A", "3500 08 FF 81 03"}, 30000);
        check(w + "the next key is a new start", b.on && b.sources() == 7);
    }

    // ---------- the oil pressure ----------

    /** 12/28/2026, 16:12: the engine is switched off, and the key comes on again without starting it. ms after 16:12:12.501. */
    private static final String[] OIL = ("0 88 4B 10 11 2F, 116 88 1B 10 10 0C FA, 504 88 1B 10 10 0C 77, 1028 88 1B 10 10 0D 04, 1100 88 4B 10 11 31, "
            + "1388 88 1B 10 10 0C 83, 1829 28 FF 40 06 07 08 0A, 1873 28 FF 40 06 09 00 0A, 1973 28 FF 40 06 09 00 0A, 3541 28 FF 40 06 06 08 0A, "
            + "3645 28 FF 40 06 06 08 0A, 3679 28 FF 40 06 07 0A 0A, 4065 28 FF 40 06 07 0A 0A, 4793 88 4B 10 11 00, 11952 88 4B 10 11 00, "
            + "12488 88 1B 10 10 00 00").split(", ");

    /** The chime rings for the oil pressure of an engine that runs, as fast as ever, and not for the 0 psi of one that stands. */
    private static void oil() {
        String w = "oil pressure: ";
        for (int real = 0; real < 2; real++) {
            SystemClock.now += 121000;
            Rig r = new Rig(false);
            r.run(8000, true);
            OilWatch.reset();
            CarState c = new CarState(Tests.quietEvents());
            int before = count(r.device.onBus, Sender.CHIME);
            c.frame(Signals.bytes("28 FF 40 06 07 0A 0A"), SystemClock.now);
            // the drive until then
            for (int i = 0; i < 30; i++) {
                c.frame(Signals.bytes(i % 3 == 0 ? "88 4B 10 11 2F" : "88 1B 10 10 0C 6D"), SystemClock.now);
                OilWatch.look(c);
                r.run(300, true);
            }
            long from = SystemClock.now, rang = 0;
            for (String x : real == 1 ? new String[]{"0 88 4B 10 11 00", "1500 88 4B 10 11 00", "9000 88 4B 10 11 00"} : OIL) {
                to(r, from + Long.parseLong(x.substring(0, x.indexOf(' '))));
                String f = x.substring(x.indexOf(' ') + 1);
                c.frame(Signals.bytes(f), SystemClock.now);
                if (f.startsWith("88 1B") || f.startsWith("88 4B")) OilWatch.look(c);
                to(r, SystemClock.now + 400);
                if (rang == 0 && count(r.device.onBus, Sender.CHIME) > before) rang = SystemClock.now - from;
            }
            if (real == 0) same(w + "an engine speed from before the key", 0L, rang);
            // the speed is said only when it changes: up to 14 s old, and the engine runs all the same
            else check(w + "a real one is said with the next word: " + rang, rang > 0 && rang <= 1950);
            OilWatch.reset();
        }
    }

    // ---------- the air bag lamp ----------

    /** the word that it is out, 7.78 to 8.06 s after the key in 47 starts, and the cluster's, 15 to 54 ms later */
    private static final String LAMP_OUT = "8A EA 58 20 94 01", LAMP_OUT_TOO = "AA EB 60 20 94 01";
    private static final String FAULT = "warning " + Warn.AIR_BAG + " true", LOOK = "warning " + Warn.AIR_BAG_LIGHT + " true";

    /** The air bag computer as it was read on 12/28/2026: nine codes from before, and its lamp was off. now: one of them is there now; null: no answer. */
    private static void bag(Rig r, Boolean now) {
        final java.util.function.Consumer<String> before = r.device.module;
        r.device.module = f -> {
            if (before != null) before.accept(f);
            if (!f.equals(Codes.READ_ALL)) return;
            r.device.hear("6C F1 28 59 00 00 52");
            if (now == null) return;
            for (String c : "80 58,80 59,80 65,80 66,80 92,D0 00,D0 16,D0 40,D0 64".split(",")) r.device.hear("6C F1 58 59 " + c + (now && c.equals("80 65") ? " 13" : " 11"));
            r.device.hear("6C F1 58 59 00 00 17");
        };
    }

    private static Rig start(int traction) {
        AtStart.over();
        AtStart.store = new Tests.Kept();
        AtStart.host = () -> true;
        AtStart.traction = traction;
        Car.moves = false;
        Rig r = Tests.parked(true);
        // in the car the cable heard nothing for 75 to 127 ms with each of ours, most of it before that is on the wire: it stops listening first
        ((Rig.Tool) r.device).stopMs = 70;
        return r;
    }

    private static Tests.BrakeBox brakes(Rig r) {
        Bose a = new Bose(r);
        a.r.device.module = null;
        Tests.BrakeBox b = new Tests.BrakeBox(r);
        r.device.module = f -> {
            if (!f.isEmpty()) a.accept(f);
            b.accept(f);
        };
        return b;
    }

    private static void over() {
        AtStart.traction = AtStart.LEAVE;
        AtStart.store = null;
        AtStart.host = null;
        AtStart.over();
        Car.traction = Car.TC_ON;
    }

    /** The first seconds, up to 100 ms before the lamp may go out; the engine runs on and is said. */
    private static long begin(Rig r, Tests.BrakeBox b) {
        SystemClock.now += 61000;
        r.talk = Rig.STANDS;
        r.run(500, true);
        r.talk = "48 33 28 2A 00";
        Tests.key(r, "03");
        r.run(3000, true);
        r.events.clear();
        r.talk = Rig.RUNS;
        long from = SystemClock.now;
        for (String x : START) {
            int sp = x.indexOf(' ');
            long at = Long.parseLong(x.substring(0, sp));
            to(r, from + at);
            // that it is on is always heard: only then its end matters
            if (x.contains(" A0 94 50")) Tests.hears(r);
            r.device.hear(x.substring(sp + 1));
            // the brake computer says its mode twice, a second after the key
            if (x.endsWith("AA 95 81 3D 00 32 40")) b.to(Car.TC_ON);
        }
        return from;
    }

    /** All that the launcher does by itself at a start, and the lamp goes out in every moment in which it ever has: that is always heard. */
    private static void lamp() {
        String w = "cable: the start of 12/28/2026, ";
        for (int pick : new int[]{AtStart.EVERYTHING_OFF, AtStart.COMPETITIVE, AtStart.LEAVE}) {
            int wrong = 0, done = 0, n = 0;
            for (int out = 7778; out <= 8070; out += 13) for (int echo = 16; echo <= 54; echo += 19) {
                Rig r = start(pick);
                Tests.BrakeBox b = brakes(r);
                bag(r, false);
                long from = begin(r, b);
                to(r, from + out);
                r.device.hear(LAMP_OUT);
                to(r, from + out + echo);
                r.device.hear(LAMP_OUT_TOO);
                to(r, from + 25000);
                n++;
                if (r.events.contains(FAULT) || r.events.contains(LOOK)) wrong++;
                if (b.mode == (pick == AtStart.EVERYTHING_OFF ? Car.STABILITY_OFF : pick == AtStart.COMPETITIVE ? Car.COMPETITIVE : Car.TC_ON) && !Sender.holding() && b.down < 0) done++;
                over();
            }
            same(w + AtStart.CHOICE[pick] + ": no fault in " + n + " starts", 0, wrong);
            same(w + AtStart.CHOICE[pick] + ": and the car is in that mode", n, done);
        }
        // it stays on: a fault, and it is said as early as ever, twelve seconds after it came on. Where the button was let go in that moment its computer is asked first
        for (int pick : new int[]{AtStart.EVERYTHING_OFF, AtStart.LEAVE}) {
            Rig r = start(pick);
            Tests.BrakeBox b = brakes(r);
            bag(r, true);
            long from = begin(r, b), said = 0;
            while (SystemClock.now < from + 25000) {
                r.run(10, SystemClock.now % 110 < 10);
                if (said == 0 && r.events.contains(FAULT)) said = SystemClock.now - from;
            }
            check(w + AtStart.CHOICE[pick] + ": a real fault after " + said + " ms", said >= 1324 + 12000 && said <= 1324 + 12250 + (pick == AtStart.LEAVE ? 0 : 5000));
            over();
        }
    }

    /** The driver's own button goes out at once, also in that moment. What was not heard because of it is no fault, and no warning either. */
    private static void tapped() {
        String w = "cable: a button while the lamp goes out, ";
        int wrong = 0, slow = 0;
        for (int out = 7778; out <= 8070; out += 13) {
            Rig r = start(AtStart.LEAVE);
            r.device.answers.put("8A C5 A4 A0 22", "6A C4 42 8A 00");
            Tests.BrakeBox b = brakes(r);
            bag(r, false);
            long from = begin(r, b);
            to(r, from + out - 20);
            long at = SystemClock.now;
            int bus = r.device.onBus.size();
            check(w + "it can be held", Sender.hold(Traction.PRESS, Traction.LET_GO, 0, 300, false) != null);
            while (SystemClock.now < from + out) r.run(4, false);
            r.device.hear(LAMP_OUT);
            to(r, from + out + 21);
            r.device.hear(LAMP_OUT_TOO);
            to(r, at + 150);
            if (!r.device.onBus.subList(bus, r.device.onBus.size()).contains(Traction.PRESS)) slow++;
            to(r, from + 25000);
            if (r.events.contains(FAULT) || r.events.contains(LOOK)) wrong++;
            // it comes on again later: that is one
            r.device.hear("8A EA 58 A0 94 50");
            to(r, from + 40000);
            check(w + "a new word that it is on counts, " + out, r.events.contains(FAULT));
            over();
        }
        same(w + "it goes out at once", 0, slow);
        same(w + "and no fault", 0, wrong);
    }

    /** A button goes out while the lamp should: nobody knows whether it did. Its computer is asked, and nothing of a real fault is lost. */
    private static void unsure() {
        for (int gap = 0; gap < 2; gap++) for (int k = 0; k < 6; k++) {
            // 0 no fault now, 1 a fault now, 2 no answer; 3 the key goes off meanwhile; 4 the starter turns; 5 the lamp's own word comes after all
            String w = "cable: the end of the air bag lamp was not heard, " + (gap == 1 ? "and the screen stood still for five seconds, " : "") + k + ": ";
            Rig r = start(AtStart.LEAVE);
            r.device.answers.put("8A C5 A4 A0 22", "6A C4 42 8A 00");
            Tests.BrakeBox b = brakes(r);
            bag(r, k == 0 ? (Boolean) false : k == 2 ? null : (Boolean) true);
            long from = begin(r, b);
            to(r, from + 7800);
            check(w + "it can be held", Sender.hold(Traction.PRESS, Traction.LET_GO, 0, 300, false) != null);
            int bus = r.device.onBus.size();
            for (int i = 0; i < 30 && !r.device.onBus.subList(bus, r.device.onBus.size()).contains(Traction.PRESS); i++) r.run(10, false);
            // what the car says from then on is looked at late, all at once
            r.stalled = gap == 1;
            to(r, from + 13500);
            r.stalled = false;
            to(r, from + 13600);
            check(w + "nothing is said before anybody was asked: " + r.events, !r.events.contains(LOOK) && !r.events.contains(FAULT));
            if (k == 3) Tests.key(r, "03");
            if (k == 4) {
                Tests.key(r, "08");
                r.run(700, true);
                Tests.key(r, "07");
            }
            if (k == 5) {
                Tests.hears(r);
                r.device.hear(LAMP_OUT);
            }
            to(r, from + 32000);
            same(w + "a fault that is there is said", k == 1 || k == 4, r.events.contains(FAULT));
            same(w + "and when nobody knows, that", k == 2 ? 1 : 0, count(r.events, LOOK));
            check(w + "read twice, or a third time without an answer", count(r.device.onBus.subList(bus, r.device.onBus.size()), Codes.READ_ALL) <= (k == 2 ? 3 : 2));
            if (k == 1) {
                Tests.hears(r);
                r.device.hear(LAMP_OUT);
                r.run(100, true);
                check(w + "until the lamp goes out", r.events.contains("warning " + Warn.AIR_BAG + " false"));
            }
            over();
        }
    }

    /** The launcher holds the button by itself, as for "Everything off". He drives off, or anything else ends it, while the lamp goes out: it is let go at once all the same. */
    private static void letGo() {
        for (int late = 7640; late <= 7800; late += 40) {
            Rig r = start(AtStart.LEAVE);
            Tests.BrakeBox b = brakes(r);
            bag(r, false);
            final long[] out = {0};
            final java.util.function.Consumer<String> before = r.device.module;
            r.device.module = f -> {
                before.accept(f);
                if (f.equals(Traction.LET_GO) && out[0] == 0) out[0] = SystemClock.now;
            };
            long from = begin(r, b);
            to(r, from + 4000);
            Held.Op button = Sender.hold(Traction.PRESS, Traction.LET_GO, 800, 7000, true);
            button.byItself();
            to(r, from + late);
            check("cable: the button is held, " + late + ", " + b.down, b.down >= 0 && Sender.lampSoon(SystemClock.now, 0));
            long at = SystemClock.now;
            Sender.letGo(button, "the car moves");
            to(r, at + 1500);
            check("cable: it ends " + late + " ms after the key, and the button is let go after " + (out[0] - at), out[0] > 0 && out[0] - at <= 250);
            over();
        }
    }

    /** The key first, and the starter some seconds later: then the button would be held while the lamp goes out, so it waits for that. */
    private static void starter() {
        String w = "cable: the starter 0.7 to 2.3 s after the lamp, ";
        int wrong = 0, done = 0, n = 0;
        long longest = 0;
        final long[] last = {0, 0};
        for (int crank = 700; crank <= 2300; crank += 200) for (int out = 6370; out <= 6830; out += 115) {
            Rig r = start(AtStart.EVERYTHING_OFF);
            Tests.BrakeBox b = brakes(r);
            final java.util.function.Consumer<String> before = r.device.module;
            r.device.module = f -> {
                before.accept(f);
                if (f.equals(Traction.LET_GO)) last[0] = 0;
                if (!f.equals(Traction.PRESS)) return;
                if (last[0] > 0) last[1] = Math.max(last[1], SystemClock.now - last[0]);
                last[0] = SystemClock.now;
            };
            SystemClock.now += 61000;
            Tests.key(r, "03");
            r.talk = "48 33 28 2A 00";
            r.run(3000, true);
            r.events.clear();
            r.talk = Rig.STANDS;
            Tests.key(r, "07");
            r.run(1200, true);
            Tests.hears(r);
            long on = SystemClock.now;
            r.device.hear("8A EA 58 A0 94 50");
            to(r, on + crank);
            Tests.key(r, "08");
            to(r, on + crank + 700);
            r.device.hear("28 FF 40 06 07 0A 0A");
            r.run(50, true);
            r.talk = Rig.RUNS;
            r.run(1000, true);
            b.awake();
            to(r, on + out);
            r.device.hear(LAMP_OUT);
            to(r, on + out + 21);
            r.device.hear(LAMP_OUT_TOO);
            for (int i = 0; i < 2000 && b.mode != Car.STABILITY_OFF; i++) r.run(10, i % 10 == 0);
            longest = Math.max(longest, SystemClock.now - on);
            to(r, on + 25000);
            n++;
            if (r.events.contains(FAULT)) wrong++;
            if (b.mode == Car.STABILITY_OFF && !Sender.holding()) done++;
            over();
        }
        same(w + "no fault in " + n + " starts", 0, wrong);
        same(w + "and everything is off", n, done);
        check(w + "after " + longest + " ms", longest <= 13500);
        // the cluster says a held button again every 800 ms. What the brake computer makes of a longer gap nobody has seen
        check(w + "and the button is held without a gap: " + last[1], last[1] <= 950);
    }
}
