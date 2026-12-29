package ctsv.dash;

import static ctsv.dash.Tests.check;
import static ctsv.dash.Tests.count;
import static ctsv.dash.Tests.same;

import android.os.SystemClock;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Random;
import java.util.TreeMap;

/**
 * Everything that asks the car's computers, switches something in them, or does a job step by step: with the cable alone, which goes
 * over to the engine and back, with a box next to it, and with the older engine on the body network.
 */
final class LinkTests {
    private LinkTests() {
    }

    static void all() {
        neverOut();
        whoIsThere();
        values();
        reasons();
        visits();
        both();
        older();
        buttonsFirst();
        for (int kind = 0; kind < 3; kind++) {
            tests(kind);
            crash(kind);
            fans(kind);
        }
        engineTrouble();
        busy();
        bodyTests(false);
        bodyTests(true);
        codes();
    }

    // ---------- helpers ----------

    static final int CABLE = 0, BOX_AND_CABLE = 1, OLD_BOX = 2;
    static final String[] KIND = {"cable: ", "box and cable: ", "2004, box: "};

    /** What came for each question. */
    static final class Got implements Asks.Heard {
        final HashMap<String, ArrayList<int[]>> data = new HashMap<String, ArrayList<int[]>>();
        final ArrayList<String> no = new ArrayList<String>();
        long last = -1, longest;

        @Override
        public void answer(String ask, int[] d, long at) {
            data.computeIfAbsent(ask, k -> new ArrayList<int[]>()).add(d);
            if (last > 0) longest = Math.max(longest, at - last);
            last = at;
        }

        @Override
        public void no(String ask, String why) {
            no.add(ask + ": " + why);
        }

        int n(String ask) {
            return data.containsKey(ask) ? data.get(ask).size() : 0;
        }

        String hex(String ask) {
            return n(ask) == 0 ? "" : Signals.hex(data.get(ask).get(n(ask) - 1));
        }

        void clear() {
            data.clear();
            no.clear();
            last = -1;
            longest = 0;
        }
    }

    static Rig.Ecu ecu(Rig r) {
        return r.cable != null ? r.cable.ecu : ((Rig.Tool) r.device).ecu;
    }

    /** A car that is awake and stands with its engine running, with everything asked that is asked at the start. */
    static Rig car(int kind) {
        Car.moves = false;
        Car.traction = Car.TC_ON;
        Rig.fresh();
        Rig r = new Rig(kind == CABLE, kind == CABLE ? new Rig.Ecu() : null);
        if (kind != CABLE) ((Rig.Box) r.device).takes = 15;
        if (kind == OLD_BOX) r.ls6();
        if (kind == BOX_AND_CABLE) r.plug(new Rig.Ecu());
        r.run(26000, true);
        // from here on as fine as the tool's own times, which are a few ms each
        r.step = 2;
        return r;
    }

    /** What the engine computer has switched on now. */
    static String on(Rig r, String id) {
        if (r.device.module instanceof Rig.Ls6) {
            String v = ((Rig.Ls6) r.device.module).on.get("01");
            return v == null ? "" : v.replace(" ", "");
        }
        return ecu(r).on(id);
    }

    /** Everything that went out is on a list, and the tool was never told something it must not be told. */
    static void clean(String when, Rig r) {
        for (Rig.Device d : new Rig.Device[]{r.device, r.cable}) {
            if (d == null) continue;
            same(when + "nothing wrong at the adapter", Arrays.asList(), d.wrong);
            for (String f : d.onBus)
                if (!Sender.isRead(f) && !Sender.isRadio(f) && !Sender.isTech(f) && !Sender.isMenu(f) && !AskList.isQuestion(f) && !TestList.isOn(f) && !TestList.isOff(f) && !TestList.isHere(f)
                        && !JobList.isHold(f) && !JobList.isOff(f) && !JobList.isBody(f) && !Traction.isOurs(f) && !CarDo.isOurs(f) && !written.contains(f)) check(when + "it is on a list: " + f, false);
            Rig.Ecu e = d instanceof Rig.Tool ? ((Rig.Tool) d).ecu : null;
            if (e != null) for (String f : e.told) if (!Sender.isEngine("7E0 " + Signals.spaced(f)) && !written.contains(f)) check(when + "it is on a list of the engine's: " + f, false);
        }
    }

    /** settings that were right at the moment they went out */
    static final HashSet<String> written = new HashSet<String>();

    // ---------- what may never go out ----------

    private static void neverOut() {
        // the car that is there knows a block and four tire numbers, so that the last look has something to compare with
        Rig r = car(CABLE);
        CarOptions.said("40 82", new int[]{0xFF, 0xFF, 1, 0x27, 0x93, 0}, SystemClock.now);
        TireIds.said(new int[]{1, 2, 3, 4, 5, 6});
        TireIds.said(new int[]{7, 8, 9, 10, 11, 12});
        String[] never = {
                // the VIN and serial numbers
                "7E0 1A 90", "7E0 09 02", "7E0 1A B4", "6C 40 F1 3C 01", "6C 40 F1 3C 02", "6C 40 F1 3C 03", "6C 10 F1 3C 01", "6C 40 F1 2A 01 04", "6C 40 F1 2A 01 05", "6C 40 F1 3B 01 00 31 47 36",
                // the airbag computer
                "6C 58 F1 2A 01 01", "6C 58 F1 3C 80", "6C 58 F1 3B 80 E1", "6C 58 F1 AE 01 01 01 00 00 00 00", "48 DF 40 91 0C",
                // the theft module, unlocking, programming
                "6C C0 F1 3B 03 00", "6C C0 F1 3C 80", "6C C0 F1 27 01", "7E0 27 01", "7E0 27 02 12 34", "7E0 10 02", "7E0 10 04", "7E0 28", "7E0 A2", "7E0 A5 01", "7E0 A5 03", "7E0 34 00 0F FE", "7E0 36 00 00 00",
                "7E0 3B 90 31 47", "7E0 20", "7E0 11 01",
                // near something that is allowed
                "7E0 22 00", "7E0 22 00 0C 00", "7E0 22 19 9A", "7E0 22 ZZ ZZ", "7E0 220C", "7E1 22 00 0C", "7DF 22 00 0C", "7E0 04 00", "7E0 A9 81", "7E0 A9 80 FF", "7E0 3B 6D 00", "7E0 3B 6D 9E",
                "7E0 2C FE 00 0C", "7E0 2C FC 00 0C 00 0E", "7E0 2C FE 00 0C 19 9A", "7E0 2C FE 20 49 00 0C", "7E0 AA 04", "7E0 AA 03 FE", "7E0 AA 04 FC", "7E0 AA 01 FE",
                "7E0 AE 20 00 00 00 FF 00", "7E0 AE 14 80 FF 00 00 00", "7E0 AE 10 20 00 10 00 00", "7E0 AE 14 40 00 DE 00 00", "7E0 AE 18 C0 01 00 00 00", "7E0 AE 18 00 00 40 00 FF",
                "6C 10 F1 22 00 0C", "6C 10 F1 22 00 0C 02", "6C 10 F1 22 00 0C 01 00", "6C 28 F1 22 00 0C 01", "6C 28 F1 2A 02 20", "6C 28 F1 2A 01 22", "6C 28 F1 2A 01 20 21", "6C 28 F1 3B 82 00", "8C FE F0 3F",
                "6C 28 F1 AE 01 85 FF 00 00 FF 00", "6C 28 F1 AE 01 85 00 F0 00 FE 00", "6C 28 F1 AE 01 85 01 F0 00 FF 00", "4C 28 F1 AE 01 C5 00 50 00 FF 01", "4C 28 F1 AE 01 85 00 50 00 FF 00", "6C 28 F1 AE 02 00 04 00 AC F0 01", "6C 28 F1 AE 02 00 0C 00 00 00 00",
                "6C 86 F1 AE 01 FF FF 00 00 00 00", "6C 86 F1 3B 9C 01 02 03 04 05 07", "6C 86 F1 3B 9C 01 02 03", "6C 86 F1 3B 9B 01 02 03 04 05 06", "6C 86 F1 3B 9C 01 02 03 04 05 06 07",
                "6C 40 F1 3B 82 FF FF 01 27 9B", "6C 40 F1 3B 82 FF FF 01 27 93 01", "6C 40 F1 3B 82 FF FF 01 27 9A 00", "6C 40 F1 3B 82 FF FF 01 00 9B 00", "6C 40 F1 3B 82 00 00 00 00 08 00", "6C 40 F1 3B 83 FF FF 01 27 9B 00",
                "6C 42 F1 3B 82 FF FF 01 27 9B 00", "6C 40 F1 3B 80 FF FF 01 0E 83 00", "6C 10 F1 3B 6D 00", "6C 10 F1 3B 6D FF 00", "6C FE F1 14", "6C FE F1 20", "6C 28 F1 27 01", "", "7E0 ", "7E0", "TX OFF", "7E0 22 00 0C\r7E0 04"};
        int told = ecu(r).told.size(), bus = r.device.onBus.size();
        for (String f : never) {
            check("never: " + f, !Sender.isEngine(f) && !AskList.isQuestion(f) && !JobList.isBody(f) && !JobList.isEngine(f) && !JobList.isHold(f) && !JobList.isOff(f) && !TestList.isOn(f) && !TestList.isOff(f)
                    && !TestList.isHere(f) && !Fast.isOrder(f) && !Sender.isTech(f) && !Sender.isRead(f) && !Sender.isMenu(f) && !Sender.isRadio(f));
            boolean out = Sender.job(f) || Sender.tech(f) || Sender.question(f) || Sender.menu(f) || Sender.engineOrder(f, (a, t) -> {
            }) || Sender.holdLong(f, JobList.BRAKE_BACK, TestList.HERE, 2000, 1000, false, 0, "") != null || Sender.holdLong(JobList.valve(0), f, TestList.HERE, 2000, 1000, false, 0, "") != null
                    || Sender.holdLong(JobList.valve(0), JobList.BRAKE_BACK, f, 2000, 1000, false, 0, "") != null || Sender.hold(f, null, 0, 500, false) != null
                    || Sender.holdEngine(f, "7E0 AE 20 00 00 00 00 00", 1000, 0, "") != null || Sender.holdEngine("7E0 AE 20 00 00 00 C0 00", f, 1000, 0, "") != null;
            check("no way in for " + f, !out);
        }
        r.run(3000, true);
        List<String> since = new ArrayList<String>(ecu(r).told.subList(told, ecu(r).told.size()));
        check("and nothing of it got out: " + since + r.device.onBus.subList(bus, r.device.onBus.size()), since.isEmpty() && r.device.onBus.size() == bus);

        // the questions of a page: what is not on the list is said, not asked
        Got g = new Got();
        for (String a : new String[]{"58 2A0101", "40 3C01", "10 1A90", "10 0902", "10 22199A", "10 2200", "40 2A0104", "", "10 22000C; 04", "28 3B82FF", "10 AE20000000C000"}) {
            g.clear();
            Asks.Sub s = Asks.watch(new String[]{a}, 100, g);
            r.run(500, true);
            check("not asked, and said once: " + a + " " + g.no, g.no.size() == 1 && g.data.isEmpty());
            s.stop();
        }
        Asks.once(null, g);
        r.run(300, true);
        check("and nothing went out for them", ecu(r).told.size() == told);

        // one byte off, at every place of every message there is: only what is on the list itself gets through
        HashSet<String> good = new HashSet<String>();
        for (TestList.Test t : TestList.all()) {
            good.add(t.on);
            good.addAll(Arrays.asList(t.back.split("\\|")));
        }
        for (String[] w : JobList.ROUND) good.addAll(Arrays.asList(w));
        for (int i = 0; i < JobList.VALVES.length; i++) good.add(JobList.valve(i));
        good.addAll(Arrays.asList(JobList.VALVES_OFF, JobList.BRAKE_BACK, JobList.BRAKE_CODES, JobList.FOBS, JobList.FOBS_OFF, JobList.FOBS_HERE, JobList.TIRES, JobList.TIRES_OFF, JobList.PEDAL_1, JobList.PEDAL_2,
                JobList.CRANK, JobList.CRANK_OFF, JobList.CRANK_LS6, JobList.CRANK_LS6_OFF, JobList.CODES, JobList.CLEAR, TestList.HERE, TestList.HERE_CAN));
        int tried = 0, through = 0;
        for (String f : new ArrayList<String>(good)) for (int at = f.startsWith("7E0") ? 4 : 0; at + 1 < f.length(); at += 3) for (int bit = 0; bit < 8; bit++) {
            String x = f.substring(0, at) + Signals.hex(Integer.parseInt(f.substring(at, at + 2), 16) ^ 1 << bit) + f.substring(at + 2);
            tried++;
            boolean out = TestList.isOn(x) || TestList.isOff(x) || TestList.isHere(x) || JobList.isHold(x) || JobList.isOff(x) || JobList.isBody(x) || JobList.isEngine(x) || Fast.isOrder(x);
            if (out) through++;
            if (out && !good.contains(x)) check("one bit off gets out: " + x, false);
        }
        check("one bit off: " + tried + " tried, " + through + " of them are another one of the list", tried > 10000 && through < tried / 50);

        // anything at all
        Random dice = new Random(12);
        int[] services = {0x04, 0x10, 0x14, 0x19, 0x1A, 0x20, 0x22, 0x27, 0x28, 0x2A, 0x2C, 0x34, 0x36, 0x3B, 0x3C, 0x3E, 0x3F, 0xA2, 0xA5, 0xA9, 0xAA, 0xAE};
        for (int i = 0; i < 400000; i++) {
            StringBuilder b = new StringBuilder(dice.nextBoolean() ? "7E0" : "6C " + Signals.hex(new int[]{0x10, 0x28, 0x40, 0x42, 0x58, 0x86, 0xC0, 0xFE}[dice.nextInt(8)]) + " F1");
            boolean can = b.charAt(0) == '7';
            int service = services[dice.nextInt(services.length)], n = dice.nextInt(7);
            b.append(' ').append(Signals.hex(service));
            for (int k = 0; k < n; k++) b.append(' ').append(Signals.hex(dice.nextInt(4) == 0 ? new int[]{0, 0xFF, 1, 0x80}[dice.nextInt(4)] : dice.nextInt(256)));
            String f = b.toString();
            boolean out = can ? Sender.isEngine(f) : AskList.isQuestion(f) || JobList.isBody(f) || JobList.isHold(f) || JobList.isOff(f) || TestList.isOn(f) || TestList.isOff(f);
            if (!out) continue;
            // independent of the lists: what kind of thing may that be at all?
            boolean reads = service == 0x22 || service == 0x2A || service == 0x3C || service == 0x1A, known = good.contains(f) || (service == 0x3B && f.endsWith(" 3B 6D FF"));
            check("by chance: " + f, (reads && !f.startsWith("6C 58") && !f.startsWith("6C C0 F1 3C") && !f.contains(" 1A 90") && !f.startsWith("6C 40 F1 3C 0")) || known || service == 0x2C || service == 0xAA);
        }
        clean("never out: ", r);
    }

    // ---------- which engine ----------

    private static void whoIsThere() {
        for (int year : new int[]{0, 2004, 2005, 2006, 2007}) {
            Engine.year = year;
            Got g = new Got();
            Rig r = car(CABLE);
            same("year " + year + ", nobody has asked yet", Engine.UNKNOWN, Engine.way());
            check("so nothing went to the engine", ecu(r).told.isEmpty());
            Asks.Sub s = Asks.watch(new String[]{Engine.ASK}, 500, g);
            r.run(2000, true);
            same("year " + year + ", an engine on its own network", Engine.CAN, Engine.way());
            check("and it answers: " + g.no, g.n(Engine.ASK) >= 2 && g.no.isEmpty());
            s.stop();
            clean("year " + year + ": ", r);

            // the older one, with the cable: nobody is on the engine's network
            r = new Rig(true);
            ((Rig.Tool) r.device).real(null);
            r.ls6();
            r.run(26000, true);
            g.clear();
            s = Asks.watch(new String[]{Engine.ASK, "10 22119F"}, 500, g);
            r.run(3000, true);
            same("year " + year + ", an engine on the body network", Engine.BODY, Engine.way());
            check("and it answers: " + g.no, g.n(Engine.ASK) >= 2 && g.hex("10 22119F").equals("50") && g.no.isEmpty());
            s.stop();
            clean("year " + year + ", older: ", r);
        }
        Engine.year = 0;
        // a 2006 with a box alone: it says on the body network that it does not know such questions
        Rig r = car(OLD_BOX);
        ((Rig.Ls6) r.device.module).silent = true;
        r.device.answers.put(Engine.ON_BODY, "6C F1 10 7F 22 00 0C 01 11");
        Got g = new Got();
        Asks.Sub s = Asks.watch(new String[]{Engine.ASK, "28 2A0120"}, 200, g);
        r.device.answers.put("6C 28 F1 2A 01 20", "6C F1 28 6A 20 00 00 00 00 00 00");
        r.run(3000, true);
        check("a box alone and the newer engine: it needs the cable: " + g.no, g.no.contains(Engine.ASK + ": " + Engine.CABLE) && g.no.size() == 1);
        check("the brakes are read all the same", g.n("28 2A0120") > 5);
        // the cable comes to it
        r.plug(new Rig.Ecu());
        r.run(12000, true);
        check("and with the cable it works: " + Engine.not(), Engine.way() == Engine.CAN && g.n(Engine.ASK) > 5);
        s.stop();
        // nobody at all
        r = car(CABLE);
        ecu(r).silent = true;
        g.clear();
        s = Asks.watch(new String[]{Engine.ASK}, 100, g);
        r.run(4000, true);
        same("the engine computer says nothing", Arrays.asList(Engine.ASK + ": " + Engine.SILENT), g.no);
        int told = ecu(r).told.size();
        r.run(20000, true);
        check("it is not asked all the time then: " + (ecu(r).told.size() - told), ecu(r).told.size() - told <= 10);
        ecu(r).silent = false;
        r.run(6000, true);
        check("and is found when it speaks", Engine.way() == Engine.CAN && g.n(Engine.ASK) > 0);
        s.stop();
    }

    // ---------- values ----------

    private static void values() {
        for (int kind : new int[]{CABLE, BOX_AND_CABLE}) {
            String w = KIND[kind];
            Rig r = car(kind);
            r.device.answers.put("6C 28 F1 2A 01 21", "6C F1 28 6A 21 00 06 00 C0 A0 00");
            r.device.answers.put("6C 40 F1 3C 82", "6C F1 40 7C 82 FF FF 01 27 93 00");
            r.talk = Rig.DRIVES;
            Got a = new Got(), b = new Got();
            Asks.Sub s = Asks.watch(new String[]{"10 22000C", "10 220005", "10 1A6D", "28 2A0121", "40 3C82"}, 1000, a);
            Asks.Sub t = Asks.watch(new String[]{"10 22000C", "10 220041"}, 250, b);
            r.run(10000, true);
            same(w + "rpm, the data alone", "0C E4", a.hex("10 22000C"));
            same(w + "four bytes", "00 07 61 00", b.hex("10 220041"));
            same(w + "one byte", "7E", a.hex("10 220005"));
            same(w + "oil life", "9E", a.hex("10 1A6D"));
            same(w + "a packet of the brakes", "00 06 00 C0 A0 00", a.hex("28 2A0121"));
            same(w + "a block", "FF FF 01 27 93 00", a.hex("40 3C82"));
            check(w + "each as often as wanted: " + a.n("10 22000C") + ", " + a.n("28 2A0121") + ", " + b.n("10 22000C"), a.n("10 22000C") >= 8 && a.n("10 22000C") <= 12 && a.n("28 2A0121") >= 7 && a.n("28 2A0121") <= 11
                    && b.n("10 22000C") >= 25 && b.n("10 22000C") <= 42);
            check(w + "no complaints: " + a.no + b.no, a.no.isEmpty() && b.no.isEmpty());
            int n = count(ecu(r).told, "22000C");
            check(w + "two pages, one question: " + n, n <= 44);
            t.stop();
            int at = ecu(r).told.size();
            r.run(5000, true);
            check(w + "one page left: asked for that one alone", count(ecu(r).told.subList(at, ecu(r).told.size()), "220041") == 0 && count(ecu(r).told.subList(at, ecu(r).told.size()), "22000C") <= 7);
            s.stop();
            // the cable alone looks at the doors for a moment longer
            r.run(4000, true);
            at = ecu(r).told.size();
            int bus = r.device.onBus.size(), had = a.n("10 22000C");
            r.run(5000, true);
            check(w + "nobody looks: nothing is asked any more", ecu(r).told.size() == at && r.device.onBus.size() == bus && a.n("10 22000C") == had);
            Got o = new Got();
            Asks.once("10 221470", o);
            Asks.once("28 2A0121", o);
            r.run(3000, true);
            check(w + "once is once", o.n("10 221470") == 1 && o.n("28 2A0121") == 1 && o.no.isEmpty() && count(ecu(r).told, "221470") == 1);
            check(w + "nothing broke: " + r.broken + r.ownBroken, r.broken == null && r.ownBroken == null);
            clean(w, r);
        }
    }

    private static void reasons() {
        Rig r = car(CABLE);
        Got g = new Got();
        Asks.Sub s = Asks.watch(new String[]{"10 22153E", "10 22000C", "42 2A0110"}, 500, g);
        r.device.answers.put("6C 42 F1 2A 01 10", "6C F1 42 7F 2A 01 10 12");
        int before = count(r.device.onBus, "6C 42 F1 2A 01 10");
        r.run(20000, true);
        check("the engine does not have one, the rear computer does not have another: said once each: " + g.no, g.no.size() == 2 && g.no.contains("10 22153E: The car does not have this.")
                && g.no.contains("42 2A0110: The car does not have this."));
        check("and they are not asked for ever: " + count(ecu(r).told, "22153E"), count(ecu(r).told, "22153E") == 1 && count(r.device.onBus, "6C 42 F1 2A 01 10") == before + 1);
        check("the other one goes on", g.n("10 22000C") > 30);
        // a page that opens later hears it too
        Got late = new Got();
        Asks.Sub t = Asks.watch(new String[]{"10 22153E"}, 500, late);
        r.run(1000, true);
        same("a page that comes later hears why", Arrays.asList("10 22153E: The car does not have this."), late.no);
        t.stop();
        // nobody answers on the body network
        g.clear();
        Asks.Sub u = Asks.watch(new String[]{"99 2A0110"}, 200, g);
        r.run(10000, true);
        same("no answer is said once", Arrays.asList("99 2A0110: " + Same.NO_ANSWER_ON), g.no);
        check("and it is asked more and more seldom: " + count(r.device.onBus, "6C 99 F1 2A 01 10"), count(r.device.onBus, "6C 99 F1 2A 01 10") <= 7);
        r.device.answers.put("6C 99 F1 2A 01 10", "6C F1 99 6A 10 01 02 03 04 05 06");
        r.run(6000, true);
        check("until it comes", g.n("99 2A0110") > 3);
        r.device.answers.remove("6C 99 F1 2A 01 10");
        r.run(10000, true);
        same("and when it stops again that is said again", 2, g.no.size());
        u.stop();
        // "busy" is no reason to give up
        g.clear();
        ecu(r).notNow.addAll(Arrays.asList("22", "22", "22"));
        r.run(4000, true);
        check("not possible for a moment: it goes on: " + g.no, g.n("10 22000C") > 3 && ecu(r).notNow.isEmpty());

        // the key goes off, the car sleeps, the cable is pulled, Sending is switched off
        g.clear();
        r.parked = CarLink.parked = true;
        r.run(3000, true);
        check("the key is off: " + g.no, g.no.contains("10 22000C: The key is off.") && g.n("10 22000C") <= 1);
        int told = ecu(r).told.size();
        r.run(3000, true);
        same("and nothing is asked", told, ecu(r).told.size());
        r.parked = CarLink.parked = false;
        g.clear();
        r.run(3000, true);
        check("on again: it comes again by itself", g.n("10 22000C") > 3);
        g.clear();
        Sender.disconnected();
        r.run(1000, true);
        check("unplugged: " + g.no, g.no.contains("10 22000C: " + Same.NO_CAR));
        Sender.connected();
        r.run(10000, true);
        check("plugged in again", g.n("10 22000C") > 3);
        g.clear();
        Sender.allow(false);
        r.run(2000, true);
        check("switched off in Settings: " + g.no, g.no.toString().contains("Sending to the car is off") && g.data.isEmpty());
        Sender.allow(true);
        r.run(8000, true);
        check("and on", g.n("10 22000C") > 3);
        s.stop();
        // once, and nothing can be asked
        Got o = new Got();
        Sender.disconnected();
        Asks.once("10 22000C", o);
        r.run(1000, true);
        same("once, without a car: one no", Arrays.asList("10 22000C: " + Same.NO_CAR), o.no);
        r.run(8000, true);
        same("and not another one", 1, o.no.size());
        // a listener that fails does not take the others with it
        r = car(CABLE);
        Asks.Sub bad = Asks.watch(new String[]{"10 22000C"}, 200, new Asks.Heard() {
            @Override
            public void answer(String ask, int[] d, long at) {
                d[0] = 99;
                throw new IllegalStateException();
            }

            @Override
            public void no(String ask, String why) {
                throw new IllegalStateException();
            }
        });
        o.clear();
        s = Asks.watch(new String[]{"10 22000C"}, 200, o);
        r.run(3000, true);
        same("one page's mistake is not the other's", "0C E4", o.hex("10 22000C"));
        bad.stop();
        s.stop();
        clean("reasons: ", r);
    }

    // ---------- how fast, and how long the body network is not heard ----------

    private static void visits() {
        String[][] what = {{"10 22000C"}, {"10 22000C", "10 22000E", "10 220010", "10 220005"}, {"10 22000C", "10 22000E", "10 220010", "10 220005", "10 221470", "10 221154"}};
        for (int fast = 0; fast < 2; fast++) for (String[] w : what) {
            Rig r = car(CABLE);
            Rig.Tool t = (Rig.Tool) r.device;
            r.step = 1;
            r.talkEvery = 20;
            r.talk = Rig.DRIVES;
            Got g = new Got();
            Asks.Sub s = Asks.watch(w, fast == 1 ? 0 : 500, g);
            r.run(2000, true);
            t.gone.clear();
            t.goneMost = 0;
            t.missed = 0;
            for (String a : w) g.data.remove(a);
            r.run(20000, true);
            int all = 0, least = 9999;
            for (String a : w) {
                all += g.n(a);
                least = Math.min(least, g.n(a));
            }
            System.out.printf("engine values, cable alone, %d %s: rpm %.1f a second, all together %.1f, the body network is away %.1f times a second for at most %d ms, %.0f %% of the time%n", w.length,
                    fast == 1 ? "as fast as it goes" : "twice a second", g.n(w[0]) / 20.0, all / 20.0, t.gone.size() / 20.0, t.goneMost, t.missed / 10.0);
            check("never away for longer than about 50 ms: " + t.goneMost, t.goneMost <= 52);
            check("and heard most of the time: missed " + t.missed + " of 1000", t.missed < (fast == 1 ? 420 : 260));
            check("as fast as it goes: " + all, fast == 0 || all >= (w.length == 1 ? 180 : 330));
            check("rpm as often as wanted: " + g.n(w[0]), fast == 1 || g.n(w[0]) >= 34);
            // all have the same turn
            check("none is left behind: " + least, least >= (fast == 1 ? all / w.length - 3 : 33));
            check("no complaints: " + g.no, g.no.isEmpty() && r.broken == null);
            s.stop();
            clean("visits: ", r);
        }
        // a track page: rpm as fast as it goes, the rest twice a second
        Rig r = car(CABLE);
        Rig.Tool t = (Rig.Tool) r.device;
        r.step = 1;
        r.talkEvery = 20;
        r.talk = Rig.DRIVES;
        Got fast = new Got(), rest = new Got();
        Asks.Sub f = Asks.watch(new String[]{"10 22000C"}, 0, fast), l = Asks.watch(new String[]{"10 220005", "10 221470", "10 221154", "10 220010"}, 500, rest);
        r.run(2000, true);
        fast.clear();
        rest.clear();
        t.goneMost = t.missed = 0;
        r.run(20000, true);
        System.out.printf("track page, cable alone: rpm %.1f a second, four others %.1f, away for at most %d ms, %.0f %% of the time%n", fast.n("10 22000C") / 20.0, rest.n("10 220005") / 20.0, t.goneMost, t.missed / 10.0);
        check("rpm first: " + fast.n("10 22000C"), fast.n("10 22000C") >= 160 && t.goneMost <= 52);
        check("and the others twice a second: " + rest.n("10 220010"), rest.n("10 220010") >= 30 && rest.n("10 220005") >= 30);
        // the same with a car that stands: the doors and the trunk are looked at in between
        r.talk = "88 29 10 02 00 00";
        r.run(2000, true);
        fast.clear();
        int looks = r.device.onBus.size();
        r.run(20000, true);
        looks = r.device.onBus.size() - looks;
        System.out.printf("the same, standing: rpm %.1f a second, %.1f looks at the doors and the trunk%n", fast.n("10 22000C") / 20.0, looks / 20.0);
        check("standing: rpm " + fast.n("10 22000C") + ", looks " + looks, fast.n("10 22000C") >= 140 && looks >= 24 && looks <= 32);
        // each of them makes the cable deaf for a moment: it listens before the next one, and somebody who looks at a door does not wait for that
        final ArrayList<Long> at = new ArrayList<Long>();
        r.device.module = q -> {
            if (q.matches("6C (A[0-3] F1 2A 01 11|42 F1 2A 01 10)")) at.add(SystemClock.now);
        };
        r.run(20000, true);
        long least = Long.MAX_VALUE;
        for (int i = 1; i < at.size(); i++) least = Math.min(least, at.get(i) - at.get(i - 1));
        check("it listens between two looks: " + least + " ms, " + at.size() + " looks", at.size() >= 24 && least >= Asks.APART_MS - 5);
        Got door = new Got();
        Asks.Sub d = Asks.watch(new String[]{"A0 2A0111"}, 250, door);
        at.clear();
        r.run(10000, true);
        check("a page about a door: " + door.n("A0 2A0111") + " of its answers, " + at.size() + " looks", door.n("A0 2A0111") >= 25 && at.size() - door.n("A0 2A0111") >= 8);
        d.stop();
        r.device.module = null;
        f.stop();
        l.stop();
        r.talkEvery = 100;

        // the body's own questions at the same time
        for (String p : new String[]{"20", "21", "31"}) r.device.answers.put("6C 28 F1 2A 01 " + p, "6C F1 28 6A " + p + " 00 00 00 00 00 00");
        Got g = new Got();
        Asks.Sub s = Asks.watch(new String[]{"10 22000C", "28 2A0120", "28 2A0121", "28 2A0131"}, 300, g);
        r.run(1000, true);
        t.goneMost = 0;
        g.clear();
        r.run(10000, true);
        System.out.println("engine and brakes, cable alone, four values: rpm " + g.n("10 22000C") / 10.0 + ", brakes " + g.n("28 2A0120") / 10.0 + " a second each, away for at most " + t.goneMost + " ms");
        check("both networks have their turn", g.n("10 22000C") >= 12 && g.n("28 2A0120") >= 12 && g.n("28 2A0131") >= 12);
        check("a question to the body does not take longer than that either: " + t.goneMost, t.goneMost <= 60);
        s.stop();
        // the engine is slow or away: the body network is still not left for long
        ecu(r).silent = true;
        s = Asks.watch(new String[]{"10 22000C"}, 0, g);
        t.goneMost = 0;
        r.run(10000, true);
        // the longest is a question on the body network that nobody answers
        check("an engine that says nothing: away for at most " + t.goneMost, t.goneMost <= 78);
        s.stop();
        clean("visits, body: ", r);
    }

    /** A box on the body network and the cable on the engine's: both at once, and packets for what is wanted fast. */
    private static void both() {
        Rig r = car(BOX_AND_CABLE);
        Rig.Ecu e = ecu(r);
        r.step = 1;
        r.talkEvery = 20;
        r.device.answers.put("6C 28 F1 2A 01 20", "6C F1 28 6A 20 00 00 00 00 00 00");
        Got g = new Got(), slow = new Got();
        Asks.Sub s = Asks.watch(new String[]{"10 22000C"}, 0, g), t = Asks.watch(new String[]{"10 221470", "10 220005", "28 2A0120"}, 500, slow);
        r.run(2000, true);
        g.clear();
        slow.clear();
        int heard = (int) Rig.car.frames;
        r.run(20000, true);
        System.out.printf("engine values, box and cable: rpm %.1f a second in packets, the longest wait %d ms, next to it %.1f single ones a second%n", g.n("10 22000C") / 20.0, g.longest, (slow.n("10 221470") + slow.n("10 220005")) / 20.0);
        check("rpm in packets: " + g.n("10 22000C"), g.n("10 22000C") >= 680 && g.hex("10 22000C").equals("0C E4"));
        check("longest wait: " + g.longest, g.longest <= 80);
        check("the others go on", slow.n("10 221470") >= 36 && slow.n("10 220005") >= 36 && slow.n("28 2A0120") >= 34);
        check("the body network is heard all the time: " + (Rig.car.frames - heard), Rig.car.frames - heard >= 1000);
        check("rpm is not asked for on top of that: " + count(e.told, "22000C"), count(e.told, "22000C") <= 3);
        check("the packet that was tried in the car: " + e.told.subList(0, 8), e.told.contains("2CFE000C000E") && e.told.contains("AA04FE"));
        // four fast ones, and one more
        Asks.Sub u = Asks.watch(new String[]{"10 220010", "10 221154", "10 220005"}, 50, slow);
        r.run(2000, true);
        slow.clear();
        g.clear();
        r.run(10000, true);
        check("four in two packets: " + slow.n("10 220010") + ", " + slow.n("10 221154"), slow.n("10 220010") >= 150 && slow.n("10 221154") >= 150 && slow.hex("10 220010").equals("03 12") && slow.hex("10 221154").equals("78") && g.n("10 22000C") >= 330);
        u.stop();
        // rpm and nothing else
        t.stop();
        r.run(500, true);
        g.clear();
        r.run(10000, true);
        System.out.printf("engine values, box and cable, rpm alone: %.1f a second, the longest wait %d ms%n", g.n("10 22000C") / 10.0, g.longest);
        check("rpm alone: " + g.n("10 22000C"), g.n("10 22000C") >= 385 && g.longest <= 60);
        t = Asks.watch(new String[]{"10 221470", "10 220005", "28 2A0120"}, 500, slow);
        // nobody looks any more: it is told to stop, not left to itself
        s.stop();
        r.run(300, true);
        check("nobody looks: it is told to stop", e.sends.isEmpty() && e.told.contains("AA00"));
        int sent = e.sent;
        r.run(3000, true);
        same("and it sends nothing any more", sent, e.sent);
        check("the slow ones go on: " + slow.no, slow.no.isEmpty());
        // the engine computer begins anew in the middle
        s = Asks.watch(new String[]{"10 22000C"}, 0, g);
        r.run(1000, true);
        e.sends.clear();
        e.packets.clear();
        g.clear();
        r.run(3000, true);
        check("it stopped by itself: begun again: " + g.n("10 22000C"), g.n("10 22000C") >= 60 && !e.sends.isEmpty());
        // the cable restarts, and is pulled out
        r.cable.restart();
        r.run(100, true);
        check("the cable restarted: " + r.ownBroken, r.own == null && r.ownBroken.contains("restarted") && r.broken == null);
        slow.clear();
        r.run(6000, true);
        check("without it: the engine needs the cable, the brakes go on: " + slow.no, slow.n("28 2A0120") >= 9 && slow.no.size() >= 1);
        r.run(6000, true);
        check("the packets have ended by themselves", e.sends.isEmpty() || SystemClock.now - e.hereAt > 4900);
        r.plug(e);
        g.clear();
        r.run(8000, true);
        check("and it is back: " + g.n("10 22000C") + g.no, g.n("10 22000C") >= 60);
        // packets it does not have: single questions then
        s.stop();
        e.noPackets = true;
        r.run(500, true);
        s = Asks.watch(new String[]{"10 22000E", "10 22000C"}, 0, g);
        r.run(1000, true);
        g.clear();
        r.run(3000, true);
        check("no packets: asked one by one: " + g.n("10 22000C"), g.n("10 22000C") >= 25);
        s.stop();
        t.stop();
        r.run(1000, true);
        same("the engine's cable never says anything about the body", Arrays.asList(), r.cable.wrong);
        clean("both: ", r);
    }

    /** 2004 and 2005: everything over the one wire of the body, which has to stay usable. */
    private static void older() {
        for (int tool = 0; tool < 2; tool++) {
            Rig r;
            if (tool == 0) r = car(OLD_BOX);
            else {
                r = new Rig(true);
                ((Rig.Tool) r.device).real(null);
                r.ls6();
                r.run(26000, true);
            }
            r.step = 1;
            Got g = new Got();
            Asks.Sub s = Asks.watch(new String[]{"10 22000C"}, 0, g);
            // as full as the wire is on the road, a quarter
            r.talkEvery = 25;
            r.run(3000, true);
            g.clear();
            if (tool == 1) ((Rig.Tool) r.device).goneMost = ((Rig.Tool) r.device).missed = 0;
            r.run(20000, true);
            System.out.printf("engine values, 2004 with the %s: rpm %.1f a second%s%n", tool == 0 ? "box" : "cable", g.n("10 22000C") / 20.0,
                    tool == 0 ? "" : ", the body network is away for at most " + ((Rig.Tool) r.device).goneMost + " ms, " + ((Rig.Tool) r.device).missed / 8 + " % of the time");
            check("2004, rpm: " + g.n("10 22000C"), g.n("10 22000C") >= (tool == 0 ? 170 : 130) && g.n("10 22000C") <= 205);
            if (tool == 1) check("away for at most " + ((Rig.Tool) r.device).goneMost, ((Rig.Tool) r.device).goneMost <= 60);
            // a full wire: we step back
            r.talkEvery = 9;
            r.run(3000, true);
            g.clear();
            r.run(10000, true);
            check("2004, a full network: we ask less: " + g.n("10 22000C"), g.n("10 22000C") <= 60);
            s.stop();
            g.clear();
            Asks.once("10 220041", g);
            r.run(1000, true);
            same("this engine does not have it", Arrays.asList("10 220041: " + AskList.NOT_THIS), g.no);
            clean("2004: ", r);
        }
    }

    // ---------- the driver first ----------

    private static void buttonsFirst() {
        for (int kind = 0; kind < 3; kind++) {
            String w = KIND[kind];
            Rig r = car(kind);
            r.step = 1;
            r.talkEvery = 20;
            r.device.answers.put("6C 28 F1 2A 01 20", "6C F1 28 6A 20 00 00 00 00 00 00");
            r.device.answers.put("8A C5 A4 A1 22", "6A C4 42 8B");
            Got g = new Got();
            Asks.Sub s = Asks.watch(new String[]{"10 22000C", "10 220005", "28 2A0120"}, 0, g);
            r.run(2000, true);
            // a button at every moment of a visit
            long worst = 0;
            for (int i = 0; i < 60; i++) {
                r.run(200 + i * 3, true);
                int at = r.device.onBus.size();
                CarDo.start(CarDo.UNLOCK);
                long t = SystemClock.now;
                for (int k = 0; k < 2000 && !r.device.onBus.subList(at, r.device.onBus.size()).contains("8A C5 A4 A1 22"); k++) r.run(1, true);
                worst = Math.max(worst, SystemClock.now - t);
                r.run(2500, true);
                if (!CarDo.said.equals("Unlocked.")) check(w + "a button in the middle of a visit: " + CarDo.said, false);
            }
            System.out.println("a button while the engine is read, " + KIND[kind] + "on the wire after " + worst + " ms at worst");
            // the cable listens for a third of a second between two of ours, as before
            check(w + "a button is on the wire after " + worst + " ms at worst", worst <= (kind == CABLE ? 420 : 200));
            check(w + "and the values go on: " + g.no, g.no.isEmpty() && g.n("10 22000C") > 300);
            // held for seven seconds: said again in time, let go in time, nothing in between but what keeps the engine's things on
            Tests.BrakeBox b = null;
            if (kind != OLD_BOX) {
                b = new Tests.BrakeBox(r);
                // it says its mode until somebody hears it: the cable is with the engine now and then
                for (int k = 0; k < 40 && !CarLink.tractionKnown(); k++) {
                    b.to(Car.TC_ON);
                    r.run(37, true);
                }
                r.run(500, true);
                Traction.tap(Car.STABILITY_OFF, false);
                Traction.tap(Car.STABILITY_OFF, false);
                r.run(9000, true);
                check(w + "a button that is held, while values are read: " + Traction.said, b.mode == Car.STABILITY_OFF && Traction.said.isEmpty());
                Traction.tap(Car.TC_ON, false);
                r.run(4000, true);
                same(w + "and back", Car.TC_ON, b.mode);
            }
            // the wheel's own button: its one answer is not missed
            if (kind == CABLE) {
                int missed = 0;
                for (int i = 0; i < 40; i++) {
                    r.run(300 + i * 7, true);
                    // it is said several times while it is held; the brakes answer once, after 60 ms
                    r.device.hear("88 2B 60 A0");
                    boolean got = ((Rig.Tool) r.device).listening;
                    r.run(60, true);
                    int was = ((Rig.Tool) r.device).missed;
                    r.talkEvery = 100000;
                    r.device.hear("88 2B 28 87");
                    if (got && ((Rig.Tool) r.device).missed > was) missed++;
                    r.talkEvery = 20;
                }
                same(w + "the answer to the button on the wheel is never missed once the button was heard", 0, missed);
            }
            s.stop();
            clean(w, r);
        }
    }

    // ---------- the tests of the engine ----------

    private static void tests(int kind) {
        String w = KIND[kind];
        Rig r = car(kind);
        String on = kind == OLD_BOX ? "10 AE01000020200000" : "10 AE203000000000", id = kind == OLD_BOX ? "01" : "20", bytes = on.substring(7);
        Trial.start(on, 20);
        r.run(1500, true);
        check(w + "it is on: " + Trial.said + on(r, id), on(r, id).equals(bytes) && Trial.on() && Trial.state == Trial.ON);
        check(w + "and it says for how long: " + Trial.left(), Trial.left() > 17000 && Trial.left() < 20000);
        r.run(12000, true);
        check(w + "it stays on", on(r, id).equals(bytes) && Trial.answered);
        List<String> told = kind == OLD_BOX ? r.device.onBus : ecu(r).told;
        String here = kind == OLD_BOX ? TestList.HERE : "3E";
        check(w + "we are here, about every two seconds: " + count(told, here), count(told, here) >= 5 && count(told, here) <= 8);
        r.run(8500, true);
        check(w + "it ends by itself, and is given back: " + on(r, id), on(r, id).isEmpty() && !Trial.on() && Trial.state == Trial.OVER && Trial.said.isEmpty());
        // the driver ends it, and another one follows at once
        Trial.start(on, 20);
        r.run(1500, true);
        String two = kind == OLD_BOX ? "10 AE01404000000000" : "10 AE20C000000000";
        Trial.start(two, 3);
        r.run(1500, true);
        same(w + "the next one", two.substring(7), on(r, id));
        Trial.stop("");
        r.run(800, true);
        same(w + "stopped", "", on(r, id));
        int n = told.size();
        r.run(6000, true);
        same(w + "and it is quiet", n, told.size());
        // values and buttons go on next to it
        Got g = new Got();
        Asks.Sub s = Asks.watch(new String[]{"10 22000C"}, 200, g);
        Trial.start(on, 10);
        r.run(1000, true);
        r.device.answers.put("8A C5 A4 A1 22", "6A C4 42 8B");
        CarDo.start(CarDo.UNLOCK);
        r.run(2000, true);
        check(w + "the car's locks work next to it: " + CarDo.said, CarDo.said.equals("Unlocked.") && on(r, id).equals(bytes));
        check(w + "and values are read", g.n("10 22000C") > 6);
        Trial.stop("");
        s.stop();
        // refused, not on the list, the wrong engine
        if (kind != OLD_BOX) {
            ecu(r).refuses = true;
            Trial.start(on, 10);
            r.run(2000, true);
            check(w + "the computer says no: " + Trial.said, Trial.said.contains("said no") && !Trial.on());
            ecu(r).refuses = false;
            Trial.start("10 AE148080000000", 5);
            r.run(1500, true);
            check(w + "not with a running engine: " + Trial.said, Trial.said.contains("engine off") && !ecu(r).told.contains("AE148080000000"));
        }
        for (String no : new String[]{"10 AE200000000100", kind == OLD_BOX ? "10 AE203000000000" : "10 AE01000020200000", "58 AE01010100000000", "", null, "10"}) {
            Trial.start(no, 10);
            r.run(4000, true);
            check(w + "not known: " + no + ", " + Trial.said, Trial.said.contains("does not know") && !Trial.on());
        }
        // silence in the middle
        Trial.start(on, 60);
        r.run(1500, true);
        if (kind == OLD_BOX) ((Rig.Ls6) r.device.module).silent = true;
        else ecu(r).silent = true;
        r.run(26000, true);
        if (kind != OLD_BOX) check(w + "the engine computer went silent: " + Trial.said, Trial.said.contains("does not answer") && !Trial.on());
        r.run(3000, true);
        clean(w, r);
    }

    /** What is on is noted first, and given back after a crash, a pulled plug, a restart of the cable, and with the key. */
    private static void crash(int kind) {
        String w = KIND[kind], id = kind == OLD_BOX ? "01" : "20", on = kind == OLD_BOX ? "10 AE01000020200000" : "10 AE203000000000", back = kind == OLD_BOX ? "6C 10 F1 AE 01 00 00 00 00 00 00" : "7E0 AE 20 00 00 00 00 00";
        final String[] note = {null};
        final Runnable[] kept = {null};
        Rig r = car(kind);
        Sender.onEngine = (what, k) -> {
            note[0] = what;
            kept[0] = k;
        };
        Trial.start(on, 60);
        r.run(800, true);
        same(w + "noted first", back, note[0]);
        same(w + "and nothing goes out before that is safe", "", on(r, id));
        // the storage takes its time: then it is over
        r.run(4000, true);
        check(w + "a storage that takes nothing: it does not begin: " + Trial.said, !Trial.on() && on(r, id).isEmpty());
        Sender.onEngine = (what, k) -> {
            note[0] = what;
            if (k != null) k.run();
        };
        r.run(2000, true);
        Trial.start(on, 60);
        r.run(2000, true);
        check(w + "on, and noted: " + note[0], !on(r, id).isEmpty() && back.equals(note[0]));
        // the launcher is killed: the next one reads the note
        String left = note[0];
        Rig n = car(kind);
        r.run(0, true);
        Rig.Ecu e = kind == OLD_BOX ? null : ecu(n);
        List<String> told = kind == OLD_BOX ? n.device.onBus : e.told;
        Sender.onEngine = (what, k) -> {
            note[0] = what;
            if (k != null) k.run();
        };
        Sender.disconnected();
        Sender.engineOwed(left);
        Sender.connected();
        n.run(15000, true);
        String gives = kind == OLD_BOX ? back : back.substring(4).replace(" ", "");
        check(w + "after a crash it is given back: " + told, told.contains(gives) && note[0] == null);
        // the plug is pulled in the middle
        Trial.start(on, 60);
        n.run(2000, true);
        check(w + "on again: " + Trial.said, !on(n, id).isEmpty());
        if (kind == BOX_AND_CABLE) n.unplug("unplugged");
        else Sender.disconnected();
        n.run(1000, true);
        check(w + "unplugged: " + Trial.said, !Trial.on() && Trial.said.contains("Stopped") && back.equals(note[0]));
        int at = told.size();
        if (kind == BOX_AND_CABLE) {
            Rig.Ecu same = e;
            n.plug(same);
        } else Sender.connected();
        n.run(15000, true);
        check(w + "plugged in again: given back first of all: " + told.subList(at, told.size()), told.subList(at, told.size()).contains(gives) && note[0] == null);
        // the key goes off
        Trial.start(on, 60);
        n.run(2000, true);
        check(w + "on once more", !on(n, id).isEmpty());
        at = told.size();
        n.parked = CarLink.parked = true;
        KeyOff.radio(true);
        n.run(700, true);
        check(w + "the key goes off: given back within the time that is left: " + told.subList(at, told.size()) + Trial.said, on(n, id).isEmpty() && !Trial.on() && Trial.said.contains("the key is off"));
        n.parked = CarLink.parked = false;
        n.run(2000, true);
        // the launcher hangs: nobody says that it is still there
        Trial.start(on, 60);
        n.run(2000, true);
        n.stalled = true;
        for (int i = 0; i < 1000; i++) {
            SystemClock.now += 10;
            if (i % 10 == 0) n.device.hear(n.talk);
            if (n.device.module != null) n.device.module.accept("");
            Sender.turn(n.adapter, SystemClock.now, Rig.talking());
            n.adapter.poll(SystemClock.now);
            if (n.own != null) {
                n.cable.turn();
                Sender.engineTurn(n.own, SystemClock.now);
                n.own.poll(SystemClock.now);
            }
        }
        same(w + "the launcher hangs: given back on the reader's thread", "", on(n, id));
        n.stalled = false;
        n.deliver();
        n.run(1000, true);
        Sender.onEngine = null;
        clean(w + "crash: ", n);
    }

    private static void volts(Rig r, String v) {
        r.device.answers.put("C9 72 F1 08", v);
        r.device.hear(v);
    }

    static final String V12 = "C8 73 40 08 04 D8", V10 = "C8 73 40 08 04 38";

    private static void fans(int kind) {
        String w = KIND[kind] + "fans, ", id = kind == OLD_BOX ? "01" : "20", low = kind == OLD_BOX ? "000080800000" : "000000C000", high = kind == OLD_BOX ? "0000C0C00000" : "000000F000";
        Rig r = car(kind);
        same(w + "off", Fans.OFF, Fans.on());
        Fans.start(Fans.LOW, 2);
        r.run(1500, true);
        check(w + "low: " + on(r, id) + Fans.said, on(r, id).equals(low) && Fans.on() == Fans.LOW);
        check(w + "the countdown: " + Fans.left(), Fans.left() > 117000 && Fans.left() < 120000);
        int offs = 0;
        for (int i = 0; i < 40; i++) {
            r.run(500, true);
            if (on(r, id).isEmpty()) offs++;
        }
        // to high and to another time, without a stop in between
        Fans.start(Fans.HIGH, 1);
        for (int i = 0; i < 80; i++) {
            r.run(100, true);
            if (on(r, id).isEmpty()) offs++;
        }
        check(w + "high: " + on(r, id), on(r, id).equals(high) && Fans.on() == Fans.HIGH && Fans.left() <= 60000 && Fans.left() > 50000);
        same(w + "they never stopped in between", 0, offs);
        r.run(48000, true);
        same(w + "still on just before the end", high, on(r, id));
        r.run(6000, true);
        check(w + "over: " + Fans.said, on(r, id).isEmpty() && Fans.on() == Fans.OFF && Fans.said.isEmpty() && Fans.left() == 0);
        // by hand, and what is not a time
        Fans.start(Fans.HIGH, 500);
        r.run(1000, true);
        // the older one: the Tech 2 ends them after four minutes
        int most = kind == OLD_BOX ? 4 : 30;
        check(w + most + " minutes at most: " + Fans.left(), Fans.left() <= most * 60000L && Fans.left() > (most - 1) * 60000L);
        Fans.end("");
        r.run(700, true);
        check(w + "ended by hand", on(r, id).isEmpty() && Fans.on() == Fans.OFF);
        Fans.start(3, 5);
        Fans.start(-1, 5);
        same(w + "no such level", Fans.OFF, Fans.on());
        // half an hour, whatever else is done
        volts(r, V12);
        Fans.start(Fans.LOW, 30);
        r.run((kind == OLD_BOX ? 2 : 5) * 60000L, true);
        same(w + "minutes later", low, on(r, id));
        // the engine is off and the battery gets low
        String talk = r.talk;
        r.talk = Rig.STANDS;
        r.run(20000, true);
        same(w + "the engine is off: they go on", low, on(r, id));
        // one low word alone is the fans' own start
        r.device.hear(V10);
        r.run(1000, true);
        r.device.hear(V12);
        r.run(30000, true);
        same(w + "low for a moment is not low", low, on(r, id));
        volts(r, V10);
        r.run(20000, true);
        check(w + "a low battery ends it: " + Fans.said, on(r, id).isEmpty() && Fans.on() == Fans.OFF && Fans.said.contains("10.8 V"));
        Fans.start(Fans.LOW, 5);
        r.run(1500, true);
        check(w + "and does not let it begin: " + Fans.said, on(r, id).isEmpty() && Fans.on() == Fans.OFF && Fans.said.contains("10.8 V"));
        // with a running engine the alternator does that
        r.talk = talk;
        r.run(1000, true);
        Fans.start(Fans.LOW, 5);
        r.run(40000, true);
        same(w + "with a running engine the battery is not looked at", low, on(r, id));
        // nobody says how the battery is
        r.talk = Rig.STANDS;
        r.device.answers.remove("C9 72 F1 08");
        r.run(60000, true);
        check(w + "a battery that can't be read ends it: " + Fans.said, on(r, id).isEmpty() && Fans.said.contains("can't be read"));
        volts(r, V12);
        r.talk = talk;
        // the key, in both ways it is heard
        Fans.start(Fans.HIGH, 5);
        r.run(2000, true);
        r.device.hear("28 FF 40 06 06 0A 0A");
        r.run(700, true);
        check(w + "the key on accessory: " + Fans.said, on(r, id).isEmpty() && Fans.on() == Fans.OFF && Fans.said.contains("the key is off"));
        r.device.hear("28 FF 40 06 07 0A 0A");
        r.run(1000, true);
        // the car sleeps in the middle, and the launcher tells it afterwards
        Fans.start(Fans.HIGH, 5);
        r.run(2000, true);
        check(w + "on: " + Fans.said, Fans.on() == Fans.HIGH);
        if (kind == CABLE) {
            // the starter pulls the voltage down
            ((Rig.Tool) r.device).restart();
            r.run(20, true);
            check(w + "the cable restarted: " + r.broken, r.broken != null && r.broken.contains("restarted"));
            Sender.disconnected();
            r.run(500, false);
            check(w + "and it says so: " + Fans.said, Fans.on() == Fans.OFF && !Fans.said.isEmpty());
        } else Fans.end("");
        r.run(1000, true);
        clean(w, r);
    }

    /** The cable's own troubles on the way over and back. */
    private static void engineTrouble() {
        Rig r = car(CABLE);
        Rig.Tool t = (Rig.Tool) r.device;
        Got g = new Got();
        Asks.Sub s = Asks.watch(new String[]{"10 22000C"}, 100, g);
        r.run(2000, true);
        // it does not take the change once or twice: tried again, never a message on the wrong network
        t.stuck.addAll(Arrays.asList("STP 12", "STP 12"));
        r.run(1000, true);
        check("the way back fails twice: " + r.broken, r.broken == null && t.stuck.isEmpty());
        t.stuck.add("STP 33");
        g.clear();
        r.run(1000, true);
        check("the way over fails once", r.broken == null && g.n("10 22000C") > 3);
        // trouble on the engine's network is none of the body's
        t.canLuck.addAll(Arrays.asList("CAN ERROR", "BUS BUSY", "7E8 03 62 00", "7E8 05 62 00 0C 0C E4 <DATA ERROR", "FB ERROR", "?", "\u007f#x"));
        g.clear();
        r.run(5000, true);
        check("trouble over there: the body goes on: " + r.broken, r.broken == null && Sender.sendNot() == null);
        r.run(9000, true);
        check("and so does the engine after it", g.n("10 22000C") > 3 && g.hex("10 22000C").equals("0C E4"));
        // an answer that says it needs more time
        g.clear();
        t.canLuck.addAll(Arrays.asList("7E8 03 7F 22 78", "7E8 03 7F 22 78"));
        r.run(3000, true);
        check("busy: it comes later: " + g.no, g.n("10 22000C") > 5);
        // the tool says nothing at all any more
        t.canLuck.add("silent");
        r.run(4000, true);
        check("no word from the tool: opened again: " + r.broken, r.broken != null && r.broken.contains("did not finish"));
        s.stop();
        // it never finds the way back: opened again, and nothing went out over there
        r = car(CABLE);
        t = (Rig.Tool) r.device;
        s = Asks.watch(new String[]{"10 22000C"}, 100, g);
        r.run(1000, true);
        for (int i = 0; i < 20; i++) t.stuck.add("STP 12");
        r.run(1500, true);
        check("no way back: " + r.broken, r.broken != null && r.broken.contains("STP 12"));
        s.stop();
        clean("trouble: ", r);
        // lines from the engine's network
        same("an answer", "[2024, 98, 0, 12, 12, 228]", Arrays.toString(ObdLinkAdapter.can("7E8 05 62 00 0C 0C E4")));
        same("filled up", "[2024, 98, 0, 12, 12, 228]", Arrays.toString(ObdLinkAdapter.can("7E8 05 62 00 0C 0C E4 00 00")));
        same("a packet has no length", "[1512, 254, 13, 47, 154, 0, 0, 0, 0]", Arrays.toString(ObdLinkAdapter.can("5E8FE0D2F9A00000000<DATAERROR")));
        for (String no : new String[]{"", "7E8", "7E8 05 62 00", "7E8 05 62 00 0C 0C E4 <DATA ERROR", "7E8 10 14 49 02 01 31 47 36", "7E9 05 62 00 0C 0C E4", "7E8 00", "NO DATA", "CAN ERROR", "88 1B 10 10 0D C9 12", "5E8"})
            check("no answer: " + no, ObdLinkAdapter.can(no) == null);
    }

    /** The body network is busy, again and again. */
    private static void busy() {
        for (int kind = 0; kind < 3; kind++) {
            String w = KIND[kind] + "busy, ";
            Rig r = car(kind);
            r.device.answers.put("6C 28 F1 2A 01 20", "6C F1 28 6A 20 00 00 00 00 00 00");
            Got g = new Got();
            Asks.Sub s = Asks.watch(new String[]{"10 22000C", "28 2A0120"}, 200, g);
            r.run(2000, true);
            List<String> luck = kind == CABLE ? ((Rig.Tool) r.device).luck : ((Rig.Box) r.device).luck;
            String no = kind == CABLE ? "BUS BUSY" : "busy";
            for (int i = 0; i < 12; i++) luck.add(i % 3 == 2 ? "ok" : no);
            r.run(8000, true);
            check(w + "it goes on: " + g.no + r.broken, luck.isEmpty() && r.broken == null && Sender.sendNot() == null);
            g.clear();
            r.run(3000, true);
            check(w + "and comes again: " + g.n("28 2A0120") + ", " + g.n("10 22000C"), g.n("28 2A0120") >= 6 && g.n("10 22000C") >= 6);
            // while something is on, and while it is given back
            String on = kind == OLD_BOX ? "10 AE01000020200000" : "10 AE203000000000";
            Trial.start(on, 30);
            r.run(1500, true);
            for (int i = 0; i < 4; i++) luck.add(no);
            r.run(5000, true);
            check(w + "a test stays on: " + Trial.said, Trial.on() && !on(r, kind == OLD_BOX ? "01" : "20").isEmpty());
            for (int i = 0; i < 6; i++) luck.add(no);
            Trial.stop("");
            r.run(6000, true);
            check(w + "and is given back at last", on(r, kind == OLD_BOX ? "01" : "20").isEmpty() && !Sender.on(null));
            s.stop();
            clean(w, r);
        }
        // a light show has the wire for itself
        Rig r = car(CABLE);
        Got g = new Got();
        Asks.Sub s = Asks.watch(new String[]{"10 22000C"}, 0, g);
        r.run(1000, true);
        check("the show begins: " + Sender.showNot(), Sender.showStart());
        g.clear();
        for (int i = 0; i < 40; i++) {
            Sender.show(i % 2 == 0 ? LightShow.HIGH : LightShow.FOG);
            r.run(100, true);
        }
        check("nothing is read during a light show: " + g.n("10 22000C"), g.n("10 22000C") <= 1);
        Sender.showEnd("");
        r.run(3000, true);
        check("and after it again", g.n("10 22000C") > 10);
        s.stop();
        // a job of the last launcher, cut off: what gives it back is on the list
        r = car(CABLE);
        Sender.disconnected();
        Sender.heldOwed(JobList.VALVES_BACK + "|6C 28 F1 AE 01 85 01 00 00 00 00|" + JobList.FOBS_OFF);
        Sender.connected();
        r.run(15000, true);
        List<String> out = r.device.onBus;
        check("after a crash: given back: ", out.contains(JobList.VALVES_OFF) && out.indexOf(JobList.BRAKE_BACK) > out.indexOf(JobList.VALVES_OFF) && out.contains(JobList.FOBS_OFF) && !out.contains(JobList.valve(0)));
        clean("busy: ", r);
    }

    /** The tests of the body's computers. */
    private static void bodyTests(boolean tool) {
        String w = tool ? "body test, cable: " : "body test, box: ";
        Rig r = car(tool ? CABLE : BOX_AND_CABLE);
        final ArrayList<String> lamp = new ArrayList<String>();
        r.device.module = f -> {
            if (f.equals("6C 40 F1 AE 01 08 08 00 00 00 00")) {
                lamp.add("on");
                r.device.hear("6C F1 40 EE 01 E1");
            } else if (f.equals("6C 40 F1 AE 01 00 00 00 00 00 00")) {
                lamp.add("off");
                r.device.hear("6C F1 40 EE 01 E1");
            } else if (f.startsWith("6C 42 F1 AE")) r.device.hear("6C F1 42 7F AE 01 22");
        };
        final String[] note = {null};
        Sender.onHeld = (what, k) -> {
            note[0] = what;
            if (k != null) k.run();
        };
        Trial.start("40 AE01080800000000", 10);
        r.run(3000, true);
        check(w + "on: " + lamp + Trial.said, lamp.equals(Arrays.asList("on")) && Trial.on() && Trial.answered);
        same(w + "noted", "6C 40 F1 AE 01 00 00 00 00 00 00", note[0]);
        r.run(4000, true);
        check(w + "we are here: " + count(r.device.onBus, TestList.HERE), count(r.device.onBus, TestList.HERE) >= 2);
        r.run(5000, true);
        check(w + "off by itself: " + lamp + Trial.said, lamp.equals(Arrays.asList("on", "off")) && !Trial.on() && Trial.said.isEmpty() && note[0] == null);
        Trial.start("42 AE01020200000000", 10);
        r.run(2000, true);
        check(w + "no: " + Trial.said, Trial.said.contains("said no") && !Trial.on());
        r.off();
        Trial.start("A6 AE01000020F00000", 60);
        r.run(1200, true);
        check(w + "nobody answers: " + Trial.said, Trial.on());
        r.run(4000, true);
        check(w + "ended, and it says so: " + Trial.said, !Trial.on() && !Trial.said.isEmpty());
        List<String> out = r.device.onBus;
        check(w + "and given back", out.lastIndexOf("6C A6 F1 AE 01 00 00 00 00 00 00") > out.indexOf("6C A6 F1 AE 01 00 00 20 F0 00 00"));
        // two messages give back what sits in two packets
        r.device.answers.put("6C 99 F1 AE 02 80 80 00 00 00 00", "6C F1 99 EE 02 00");
        r.device.answers.put("6C 99 F1 AE 02 00 00 00 00 00 00", "6C F1 99 EE 02 00");
        r.device.answers.put("6C 99 F1 AE 01 00 00 00 00 00 00", "6C F1 99 EE 01 00");
        Trial.start("99 AE028080000000", 5);
        Trial.start("99 AE02808000000000", 5);
        r.run(1500, true);
        Trial.stop("");
        r.run(1500, true);
        check(w + "given back in both packets", out.contains("6C 99 F1 AE 02 00 00 00 00 00 00") && out.indexOf("6C 99 F1 AE 01 00 00 00 00 00 00") > out.indexOf("6C 99 F1 AE 02 00 00 00 00 00 00"));
        // a test of the body and one of the engine: one after the other
        Trial.start("40 AE01080800000000", 30);
        r.run(1500, true);
        Trial.start("10 AE20000000C000", 30);
        r.run(2500, true);
        check(w + "the next one ends it: " + lamp, lamp.get(lamp.size() - 1).equals("off") && ecu(r).on("20").equals("000000C000"));
        Trial.stop("the page was left");
        r.run(1000, true);
        check(w + "left: " + Trial.said, ecu(r).on.isEmpty() && Trial.said.contains("the page was left"));
        // everything of the lists can be asked for by the page
        TreeMap<String, Integer> n = new TreeMap<String, Integer>();
        for (TestList.Test t : TestList.all()) n.merge(t.computer, 1, Integer::sum);
        check("tests on the list: " + n, n.get("10") > 60 && n.get("40") >= 12 && n.get("A0") >= 14 && !n.containsKey("58") && !n.containsKey("C0"));
        for (TestList.Test t : TestList.all()) {
            check("it has an end: " + t.on, t.most >= 1 && t.most <= 120);
            for (String b : t.back.split("\\|")) if (!b.matches(".* AE [0-9A-F]{2}( 00){5,6}|.* AE 01 02 00 00 00 00 00|6C 28 F1 20")) check("it takes back: " + b, false);
        }
        Sender.onHeld = null;
        clean(w, r);
    }

    // ---------- trouble codes ----------

    private static void codes() {
        for (int kind = 0; kind < 3; kind++) {
            String w = KIND[kind] + "codes, ";
            Rig r = car(kind);
            r.device.answers.put(Codes.READ_ALL, "6C F1 10 59 04 46 2F");
            if (kind != OLD_BOX) ecu(r).codes.addAll(Arrays.asList("04460010", "03000012", "16890008", "01160001"));
            Codes.readAll();
            r.run(6000, true);
            if (kind == OLD_BOX) {
                check(w + "the older engine says them with the others: " + Codes.found, !Codes.reading && Codes.engine == Codes.NOT && Codes.found.get("10").equals(Arrays.asList("P0446")));
                continue;
            }
            check(w + "the engine's own list: " + Codes.found, Codes.engine == Codes.WHOLE && !Codes.reading && Codes.found.get("10").equals(Arrays.asList("P0446", "P0300", "P1689")));
            check(w + "which of them is there now", Codes.current("10", "P0300") && !Codes.current("10", "P0446"));
            // the end of the list gets lost
            ecu(r).torn = 1;
            Codes.readAll();
            r.run(8000, true);
            check(w + "a list without its end is read again", Codes.engine == Codes.WHOLE && Codes.found.get("10").size() == 3);
            ecu(r).torn = 9;
            Codes.readAll();
            r.run(8000, true);
            check(w + "and when the end never comes that is said", Codes.engine == Codes.FAILED && !Codes.reading && Codes.found.get("10").size() == 3);
            ecu(r).torn = 0;
            ecu(r).silent = true;
            Codes.readAll();
            r.run(12000, true);
            check(w + "an engine that says nothing: " + Codes.found, Codes.engine != Codes.WHOLE && !Codes.reading);
            ecu(r).silent = false;
            Codes.readAll();
            r.run(6000, true);
            // cleared, only while it stands
            Car.moves = true;
            check(w + "not while it moves", !Codes.clear("10"));
            Car.moves = false;
            check(w + "cleared", Codes.clear("10"));
            r.run(2000, true);
            check(w + "it says so: " + Codes.text("10"), Codes.text("10").equals("Cleared") && ecu(r).codes.isEmpty() && !r.device.onBus.contains("6C 10 F1 14"));
            Codes.readAll();
            r.run(6000, true);
            same(w + "none left", "No codes", Codes.text("10"));
            check(w + "another computer is cleared as before", Codes.clear("28"));
            r.run(1000, true);
            check(w + "on the body network", r.device.onBus.contains("6C 28 F1 14") && r.broken == null);
            // it did not answer: "No answer", and a second try goes out again
            r.run(3000, true);
            same(w + "nobody answered that", "No answer", Codes.text("28"));
            Codes.clear("28");
            r.run(1000, true);
            same(w + "asked for again, it goes out again", 2, count(r.device.onBus, "6C 28 F1 14"));
            clean(w, r);
        }
    }
}
