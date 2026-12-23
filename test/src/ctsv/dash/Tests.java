package ctsv.dash;

import android.os.SystemClock;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileReader;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Random;

/** Run by test.py. */
public final class Tests {
    private static int bad, done;

    private static void check(String what, boolean ok) {
        done++;
        if (ok) return;
        bad++;
        System.out.println("  FAILED: " + what);
    }

    private static void same(String what, Object want, Object got) {
        check(what + ": wanted " + want + ", got " + got, want.equals(got));
    }

    public static void main(String[] a) throws Exception {
        frames();
        warnings();
        theCheck();
        firstQuestions();
        accessoryFirst();
        faults();
        faultsLast();
        cranking();
        modes();
        faultWhileBusy();
        silentBox();
        keyOff();
        sleepWhileBusy();
        checkAnswer();
        tornLine();
        slowBox();
        night();
        news();
        carMenu();
        scrub();
        busy();
        limits();
        lists();
        amplifier();
        sleeping();
        switchedOff();
        scanTool();
        usbBaud();
        junk();
        zipSigned();
        for (String dir : a) recordings(new File(dir));
        System.out.println(bad == 0 ? "ALL " + done + " CHECKS PASSED" : bad + " OF " + done + " CHECKS FAILED");
        System.exit(bad == 0 ? 0 : 1);
    }

    private static int[] f(String s) {
        return Signals.bytes(s);
    }

    private static int count(List<String> l, String s) {
        int n = 0;
        for (String x : l) if (x.equals(s)) n++;
        return n;
    }

    private static boolean transmitting(Rig r) {
        return ((Rig.Box) r.device).on;
    }

    private static void frames() {
        same("a line of the box", "88 25 28 07 00", Signals.hex(BoxAdapter.frame("179894  88 25 28 07 00 18  ok")));
        check("a wrong checksum", BoxAdapter.frame("179894  88 25 28 07 00 19  ok") == null);
        check("a line that is not ok", BoxAdapter.frame("179894  88 25 28 07 00 18  CRC") == null);
        check("nonsense", BoxAdapter.frame("hello ok") == null && BoxAdapter.frame("ok") == null && BoxAdapter.frame("") == null);
        same("a line of the scan tool", "28 FF 40 06 07 0A 0A", Signals.hex(ObdLinkAdapter.frame("28 FF 40 06 07 0A 0A D2")));
        check("a line cut short", ObdLinkAdapter.frame("28 FF 40 06 07 0A") == null && ObdLinkAdapter.frame("<DATA ERROR") == null);
        Rig r = new Rig(false);
        CarState c = Rig.car;
        c.frame(f("88 1B 10 10 0D C9"), 1000);
        same("rpm", 882.0, c.rpm);
        c.frame(f("88 29 10 02 32 4A"), 1000);
        check("speed " + c.speedMph(1000), Math.abs(c.speedMph(1000) - 62.5) < 0.1);
        check("speed is unknown when the car falls silent", Double.isNaN(c.speedMph(8000)));
        c.frame(f("C8 73 40 08 05 3C"), 1000);
        same("battery", 13.4, c.volts);
        c.frame(f("68 49 10 10 7F"), 1000);
        same("coolant", 87.0, c.coolantC);
        c.frame(f("88 F3 99 10 53"), 1000);
        same("outside", 2.0, c.outsideC());
        check("the position is private", Signals.isPrivate(f("A8 E9 97 1C 00 00")) && Signals.isPrivate(f("A8 E9 97 9A 00 00")));
        check("the VIN is private", Signals.isPrivate(f("A8 FB 40 02 31 32 33 34")));
        check("the satellites' clock is not", !Signals.isPrivate(f("A8 E9 97 1B 45 01 01 12 00 00")));
        same("the satellites' clock", 1735732800000L, CarState.satelliteTime(f("A8 E9 97 1B 45 01 01 12 00 00")));
        same("a day that does not exist", 0L, CarState.satelliteTime(f("A8 E9 97 1B 45 02 31 12 00 00")));
        r.events.clear();
        c.frame(f("AA C7 42 A1 34"), 1000);
        c.frame(f("8A C7 A0 A1"), 1000);
        same("trunk and door", Arrays.asList("open 4 true", "open 0 true"), r.events);
    }

    private static void warnings() {
        Rig r = new Rig(false);
        CarState c = Rig.car;
        c.frame(f("8A EA 28 A0 8F 00"), 1000);
        c.frame(f("8A EA 10 20 8F 00"), 1010);
        c.frame(f("8A EA 42 20 8F 00"), 1020);
        c.frame(f("8A EA 28 A0 8F 00"), 1030);
        same("two modules that disagree do not make a warning flicker", Arrays.asList("warning SERVICE VEHICLE SOON true"), r.events);
        c.frame(f("8A EA 28 20 8F 00"), 1040);
        same("it goes when the module that said it takes it back", 2, r.events.size());
        r.events.clear();
        c.frame(f("8A EA 10 A0 01 00"), 1050);
        same("a number without a text still shows", Arrays.asList("warning ENGINE MODULE WARNING 01 true"), r.events);
        r.events.clear();
        c.frame(f("8A EA 58 A0 94 50"), 2000);
        c.frame(f("88 1B 10 10 0D C9"), 9000);
        check("the air bag lamp's own test is no fault", r.events.isEmpty());
        c.frame(f("88 1B 10 10 0D C9"), 15000);
        same("a lamp that stays on is", Arrays.asList("warning " + Warn.AIR_BAG + " true"), r.events);
        r.events.clear();
        c.frame(f("68 EB 60 14 94"), 15100);
        c.frame(f("8A EA 58 A0 94 50"), 15200);
        c.frame(f("88 1B 10 10 0D C9"), 28000);
        same("the lamp comes on a second time", Arrays.asList("warning " + Warn.AIR_BAG + " false", "warning " + Warn.AIR_BAG + " true"), r.events);
        r.events.clear();
        c.again();
        check("clearing the demo data keeps what the car still says", r.events.contains("warning " + Warn.AIR_BAG + " true"));
        r.events.clear();
        c.quiet();
        check("key off takes them all down", r.events.contains("dropped " + Warn.AIR_BAG)
                && r.events.contains("dropped ENGINE MODULE WARNING 01"));
    }

    private static void theCheck() {
        Rig r = new Rig(false);
        r.run(1000, true);
        check("nothing is written before the check", r.device.wrote.isEmpty());
        r.run(1000, true);
        same("the check comes first", "49 FE F1 06", r.device.onBus.isEmpty() ? "" : r.device.onBus.get(0));
        same("the transmitter is switched on for it", "TX ON", r.device.wrote.get(0));
        r = new Rig(false);
        r.device.deaf = true;
        r.run(20000, true);
        same("no answer: nothing but the check goes out, and once more after ten seconds", Arrays.asList("49 FE F1 06", "49 FE F1 06"), r.device.onBus);
        check("and the transmitter is off again", !transmitting(r));
        r = new Rig(false);
        r.run(20000, false);
        check("a sleeping car is left alone", r.device.wrote.isEmpty());
    }

    private static void firstQuestions() {
        Rig r = new Rig(false);
        r.run(20000, true);
        for (String q : new String[]{"89 48 F1 10", "C9 0A F1 20", "A9 84 F1 03", "89 1A F1 10", "A9 DE F1 11", "89 F2 F1 10"})
            same("asked once: " + q, 1, count(r.device.onBus, q));
        same("coolant is there without a change", 87.0, Rig.car.coolantC);
        same("the battery is asked after the key", 1, count(r.device.onBus, "C9 72 F1 08"));
        same("the oil life too", 1, count(r.device.onBus, "E9 4A F1 14"));
        for (String s : Sound.SET) check("the amplifier got " + s, r.device.onBus.contains(s));
        check("the transmitter rests", !transmitting(r));
        r = new Rig(false);
        r.device.answers.remove("C9 72 F1 08");
        r.run(60000, true);
        same("no answer about the battery: three tries", 3, count(r.device.onBus, "C9 72 F1 08"));
    }

    /** Music in the driveway with the key in accessory, then the engine is started. */
    private static void accessoryFirst() {
        Rig r = new Rig(false);
        r.device.answers.put("49 FE F1 06", "28 FF 40 06 06 08 0A");
        String coolant = r.device.answers.remove("89 48 F1 10");
        r.run(120000, true);
        check("in accessory the engine has no answer", Double.isNaN(Rig.car.coolantC));
        check("and is not asked over and over: " + count(r.device.onBus, "89 48 F1 10"), count(r.device.onBus, "89 48 F1 10") <= 2);
        int before = r.device.onBus.size();
        r.device.hear("28 FF 40 06 07 0A 0A");
        r.run(4000, true);
        r.device.answers.put("89 48 F1 10", coolant);
        r.run(16000, true);
        same("the key goes on to run: coolant is there, though the engine computer was slow", 87.0, Rig.car.coolantC);
        same("asked twice", 2, count(r.device.onBus.subList(before, r.device.onBus.size()), "89 48 F1 10"));
        same("what was answered is asked once", 1, count(r.device.onBus.subList(before, r.device.onBus.size()), "C9 0A F1 20"));
    }

    private static void faults() {
        for (String luck : new String[]{"changed", "lost"}) {
            Rig r = new Rig(false);
            ((Rig.Box) r.device).luck.addAll(Arrays.asList("ok", "ok", luck));
            r.run(9000, true);
            same(luck + ": stops at once", 2, r.device.onBus.size());
            check(luck + ": transmitter off", !transmitting(r));
            r.device.hear("28 FF 40 06 03 00 0A");
            r.run(100, true);
            r.device.hear("28 FF 40 06 07 0A 0A");
            r.run(5000, true);
            check(luck + ": the next key-on starts again with the check", r.device.onBus.size() > 3 && r.device.onBus.get(2).equals("49 FE F1 06"));
        }
        Rig r = new Rig(false);
        r.device.takesNothing = true;
        r.run(10000, true);
        check("a port that takes nothing is opened again: " + r.broken, r.broken != null);
    }

    /** A loose wire: the bus goes and comes back in the middle of a drive. */
    private static void faultsLast() {
        Rig r = new Rig(false);
        // the wire stays loose: every new check fails too
        ((Rig.Box) r.device).luck.addAll(Arrays.asList("ok", "ok", "changed", "changed", "changed", "changed"));
        r.run(400000, true);
        int before = r.device.onBus.size();
        same("three more checks, each after a longer wait, then no more", 0, ((Rig.Box) r.device).luck.size());
        r.run(600000, true);
        same("nothing after that", before, r.device.onBus.size());
        for (int i = 0; i < 5; i++) {
            ((Rig.Box) r.device).say("# bus quiet");
            r.run(2000, false);
            r.device.hear("28 FF 40 06 07 0A 0A");
            r.run(20000, true);
        }
        same("a bus that comes and goes does not count as a key-on", before, r.device.onBus.size());
        Rig.car.forget();
        Sender.disconnected();
        Sender.connected();
        r.device.hear("28 FF 40 06 07 0A 0A");
        r.run(20000, true);
        same("nor does a port that is opened again", before, r.device.onBus.size());
        r.device.hear("28 FF 40 06 00 00 0A");
        ((Rig.Box) r.device).say("# bus quiet");
        r.run(60000, false);
        r.device.hear("28 FF 40 06 07 0A 0A");
        r.run(20000, true);
        check("a real key-on does", r.device.onBus.size() > before + 5);
    }

    /** The driver turns the key all the way at once: the starter pulls the voltage down while the first questions go out. */
    private static void cranking() {
        Rig r = new Rig(false);
        ((Rig.Box) r.device).luck.addAll(Arrays.asList("ok", "ok", "ok", "lost"));
        r.run(9000, true);
        same("cranking stops it", 3, r.device.onBus.size());
        r.run(20000, true);
        same("ten seconds later the check comes first", "49 FE F1 06", r.device.onBus.get(3));
        same("and then everything is asked", 87.0, Rig.car.coolantC);
        check("a chime can be sent again", Sender.chime());
    }

    /** Stability off, then the key off and on. */
    private static void modes() {
        Rig r = new Rig(false);
        for (String x : new String[]{"8A EA 28 A0 9B 00", "8A EA 28 A0 E8 00", "8A EA 28 20 E8 00", "8A EA 28 A0 ED 00"}) Rig.car.frame(f(x), 1000);
        check("stability off: " + r.events, r.events.contains("traction " + Car.STABILITY_OFF));
        r.events.clear();
        Rig.car.frame(f("8A EA 28 20 9B 00"), 2000);
        check("traction control on again takes the other modes with it: " + r.events, r.events.contains("traction " + Car.TC_ON));
    }

    /** The main thread hangs for ten seconds just when something goes wrong. */
    private static void faultWhileBusy() {
        Rig r = new Rig(false);
        r.run(1800, true);
        for (int i = 0; i < 300 && r.device.onBus.size() < 3; i++) r.run(10, true);
        int before = r.device.onBus.size();
        ((Rig.Box) r.device).luck.add("changed");
        r.stalled = true;
        r.run(10000, true);
        check("a fault stops the queue at once, " + before + " to " + r.device.onBus.size(), before >= 3 && r.device.onBus.size() == before);
        check("and takes back the transmitter", !transmitting(r));
        r.stalled = false;
        r.deliver();
        r.run(8000, true);
        same("and it stays stopped", before, r.device.onBus.size());
    }

    /** The box says nothing about a frame: nobody knows whether it went out. */
    private static void silentBox() {
        Rig r = new Rig(false);
        ((Rig.Box) r.device).luck.addAll(Arrays.asList("ok", "ok", "silent"));
        r.run(10000, true);
        same("no word about a frame stops everything", 3, r.device.onBus.size());
        r.run(10000, true);
        same("and the check comes first again", "49 FE F1 06", r.device.onBus.get(3));
    }

    /** The key goes off while the car still talks. */
    private static void keyOff() {
        Rig r = new Rig(false);
        r.run(1800, true);
        r.parked = true;
        int before = r.device.onBus.size();
        r.run(30000, true);
        same("with the key off nothing goes out", before, r.device.onBus.size());
        check("transmitter off", !transmitting(r));
    }

    /** The bus sleeps and wakes again before the main thread has got round to it. */
    private static void sleepWhileBusy() {
        Rig r = new Rig(false);
        r.run(1800, true);
        for (int i = 0; i < 300 && r.device.onBus.size() < 3; i++) r.run(10, true);
        int before = r.device.onBus.size();
        r.stalled = true;
        ((Rig.Box) r.device).say("# bus quiet");
        r.run(100, false);
        r.run(5000, true);
        same("what was meant for before the sleep does not go out after it", before, r.device.onBus.size());
        r.stalled = false;
        r.deliver();
        r.run(20000, true);
        same("the check comes first", "49 FE F1 06", r.device.onBus.get(before));
    }

    private static void checkAnswer() {
        Rig r = new Rig(false);
        r.device.answers.put("49 FE F1 06", "29 FF 40 06 07 0A 0A");
        r.run(9000, true);
        same("only a report answers the check", 1, r.device.onBus.size());
    }

    private static void tornLine() {
        same("a clock that looks like a byte", "88 1B 10 10 0D C9", Signals.hex(BoxAdapter.frame("42  " + Rig.withCrc("88 1B 10 10 0D C9") + "  ok")));
        check("a frame longer than the bus allows", BoxAdapter.frame("179894  " + Rig.withCrc("88 1B 10 10 01 02 03 04 05 06 07 08 09") + "  ok") == null);
        Rig r = new Rig(false);
        r.run(1000, true);
        r.device.takesNothing = true;
        r.run(3000, true);
        same("a line that did not go out whole", "the box did not take a whole line", r.adapter.lost());
    }

    /** The box waits up to a fifth of a second for a gap on the bus. */
    private static void slowBox() {
        Rig r = new Rig(false);
        ((Rig.Box) r.device).takes = 190;
        ((Rig.Box) r.device).luck.addAll(Arrays.asList("ok", "busy", "ok", "ok", "busy"));
        r.run(30000, true);
        for (String q : new String[]{"89 CE F1 07", "A9 DE F1 11", "A9 DA F1 01", "A9 DA F1 04", "89 48 F1 10", "A9 84 F1 03"})
            same("a slow box on a busy bus: once each, " + q, 1, count(r.device.onBus, q));
    }

    /** The dash module names the headlamps when they change and at key-on, never in between. */
    private static void night() {
        Night n = new Night();
        same("nothing said yet: day", 255, n.target(255, 120, 100));
        n.dash(true, 200);
        same("parking lamps alone do not dim", 255, n.target(255, 120, 100));
        n.head(true);
        same("headlamps on: the dimmer wheel's share", 200, n.target(255, 120, 100));
        n.dash(true, 100);
        same("the dimmer wheel is followed", 100, n.target(255, 120, 100));
        same("and the driver's own share of it", 50, n.target(255, 120, 50));
        for (int day = 0; day <= 255; day++) for (int level = 0; level <= 255; level += 5) {
            n.dash(true, level);
            if (n.target(day, 120, 100) > day) check("never brighter than by day: day " + day + ", dimmer " + level, false);
        }
        n.dash(true, 158);
        same("a day at 122 with the wheel at 158", 76, n.target(122, 153, 100));
        same("never quite black", Night.FLOOR, n.target(255, 120, 1));
        n.head(false);
        same("headlamps off, parking lamps still on: day", 255, n.target(255, 120, 100));
        n.head(true);
        n.dash(false, 158);
        same("everything off: day", 255, n.target(255, 120, 100));
        n.dash(true, 158);
        same("and it does not come back with the parking lamps", 255, n.target(255, 120, 100));
        Night again = new Night();
        again.before(true);
        again.dash(true, 128);
        same("the launcher was started again in the dark", 128, again.target(255, 120, 100));
        again.head(false);
        again.before(true);
        same("the car's own word counts more", 255, again.target(255, 120, 100));
    }

    /** What the update card tells: everything since the version on the radio, and never an older one. */
    private static void news() {
        check("later", News.later("2.1.0", "2.0.1") && News.later("2.0.10", "2.0.9") && News.later("3.0.0", "2.99.99"));
        check("not later", !News.later("2.0.1", "2.0.1") && !News.later("2.0.0", "2.0.1") && !News.later("next", "2.0.1") && !News.later("2.1", "2.0.1"));
        String log = "# Changes\n\n## 2.2.0\n\n- **New:** colors, see [the guide](docs/A.md)\n- Two `words`\n\n## 2.1.0\n- Older\n\n## 2.0.1\n\n- Had that\n";
        List<News.Part> p = News.since(log, "2.0.1");
        same("two versions since then", 2, p.size());
        same("the newest first", "2.2.0", p.get(0).version);
        same("plain words", "\u2022  New: colors, see the guide", p.get(0).lines.get(0));
        same("only what is new", 1, p.get(1).lines.size());
        same("in any order", "2.2.0", News.since("## 2.1.0\n- a\n## 2.2.0\r\n- b\r\n", "2.0.0").get(0).version);
        same("nothing newer", 0, News.since(log, "2.2.0").size());
        same("a page that is something else", 0, News.since("<html>404</html>", "2.0.1").size());
    }

    /** The factory radio's menu, message by message as it was recorded: what is sent, and what counts as saved. */
    private static void carMenu() {
        for (String[] x : new String[][]{{"0", "15", "A8 DA 80 90 0F"}, {"0", "0", "A8 DA 80 10 00"}, {"1", "160", "AA C8 80 31 22 A0"}, {"1", "32", "AA C8 80 31 22 20"},
                {"2", "96", "A8 DA 80 33 60"}, {"2", "112", "A8 DA 80 33 70"}, {"3", "240", "A8 C4 80 31 00 F0 F0 F0 F0 F0"}, {"3", "128", "A8 C4 80 31 00 F0 80 F0 F0 F0"},
                {"3", "0", "A8 C4 80 31 00 F0 00 F0 F0 F0"}, {"4", "0", "A8 C4 80 33"}, {"4", "1", "A8 C4 80 B3"}, {"5", "1", "C8 CA 80 31 07 07"}, {"5", "0", "C8 CA 80 31 06 07"},
                {"6", "0", "AA C2 80 31 1E 00"}, {"6", "1", "AA C2 80 31 1E 01"}, {"7", "0", "A8 96 80 31 00"}, {"7", "1", "A8 96 80 31 80"}}) {
            String f = CarMenu.frame(Integer.parseInt(x[0]), Integer.parseInt(x[1]));
            same("as the factory radio sends it", x[2], f);
            check("and it may go out: " + f, Sender.isMenu(f));
        }
        for (String f : new String[]{"A8 DA 80 90 FF", "A8 DA 80 11 00", "A8 C4 80 31 00 F0 40 F0 F0 F0", "C8 CA 80 31 05 07", "A8 CE 80 08", "A8 C4 80 34", "AA C2 80 31 1E 02"})
            check("nothing near them: " + f, !Sender.isMenu(f));
        Rig r = new Rig(false);
        r.run(70000, true);
        int before = r.device.onBus.size();
        CarMenu.read();
        r.run(6000, true);
        List<String> sent = r.device.onBus.subList(before, r.device.onBus.size());
        for (String q : CarMenu.ASK) check("asked: " + q, sent.contains(q));
        for (String a : new String[]{"A8 DB 40 10 00", "AA C9 A6 31 22 20", "A8 DB 40 33 70", "A8 C5 42 31 00 F0 F0 F0 F0 F0", "A8 C5 42 B3", "C8 CB A4 31 06 07", "CA C3 A1 31 1E 01",
                "A8 97 40 31 80"}) CarMenu.heard(a);
        same("what the car had on the day of the recording", "[0, 32, 112, 240, 1, 0, 1, 1]", Arrays.toString(CarMenu.has));
        CarMenu.heard("A8 DB 40 01 08");
        CarMenu.heard("A8 C5 42 31 00 F0 40 F0 F0 F0");
        same("other messages change nothing", "[0, 32, 112, 240, 1, 0, 1, 1]", Arrays.toString(CarMenu.has));
        before = r.device.onBus.size();
        CarMenu.bit(CarMenu.LIGHTS, CarMenu.FLASH_UNLOCK, false);
        r.run(1000, true);
        check("only its own bit is changed", r.device.onBus.subList(before, r.device.onBus.size()).contains("A8 DA 80 33 60"));
        same("not saved before the car says so", 112, CarMenu.has[CarMenu.LIGHTS]);
        CarMenu.heard("A8 DB 40 33 60");
        same("the car has confirmed it", 96, CarMenu.has[CarMenu.LIGHTS]);
        same("and it says so", "Saved in the car.", CarMenu.status);
        CarMenu.set(CarMenu.DELAYED, 0);
        r.run(5000, true);
        check("no answer: nobody knows what it has", CarMenu.has[CarMenu.DELAYED] == -1 && !CarMenu.saving() && CarMenu.status.contains("Reading it again"));
        check("so it is asked again", r.device.onBus.subList(before, r.device.onBus.size()).contains("C9 C4 80 33"));
        CarMenu.set(CarMenu.DELAYED, 0);
        check("and can't be changed before it has answered", !CarMenu.saving());
        CarMenu.heard("A8 C5 42 B3");
        same("then it is there again", 1, CarMenu.has[CarMenu.DELAYED]);
        Car.moves = true;
        before = r.device.onBus.size();
        CarMenu.set(CarMenu.HORN, 0);
        Sender.menu("A8 96 80 31 00");
        r.run(1500, true);
        CarMenu.read();
        check("and nothing is asked in one", !CarMenu.any() && CarMenu.status.contains("parked"));
        check("nothing is changed in a moving car", !r.device.onBus.subList(before, r.device.onBus.size()).contains("A8 96 80 31 00"));
        Car.moves = false;
    }

    /** What may be in a problem report, and what never is. */
    private static void scrub() {
        String t = "2026-12-23 07:50:02.298  ";
        same("a line about the box goes out", t + "box: connected, Class 2 box", Scrub.line(t + "box: connected, Class 2 box"));
        same("a problem too", t + "PROBLEM update: too slow", Scrub.line(t + "PROBLEM update: too slow"));
        for (String l : new String[]{"phone: connected", "now playing: Some Song", "gps: fix", "some voice ready", "map: on the glass", "audio: sessions: com.sirius playing",
                "phone card closed", "somebody wrote something", "PROBLEM phone link: x"}) check("never sent: " + l, Scrub.line(t + l) == null);
        check("nor what is no log line", Scrub.line("a second line of an error message") == null);
        same("no VIN", "it has ... in it", Scrub.text("it has 1G6XX00X000000000 in it"));
        same("no network addresses", "at ... and ...", Scrub.text("at 203.0.113.7 and AA:BB:CC:DD:EE:FF"));
        same("no mail address", "write ...", Scrub.text("write somebody" + "@example.com"));
        same("no place", "near ...", Scrub.text("near 12.345678, -98.765432"));
        same("not with three digits either", "near ...", Scrub.text("near 12.345,-98.765"));
        same("a small VIN", "it has ... in it", Scrub.text("it has 1g6xx00x000000000 in it"));
        same("the long network address", "at ...", Scrub.text("at fe80:0:0:0:200:f8ff:fe21:67cf"));
        same("a phone number with words after it", "call ... please", Scrub.text("call 352-555-0123 please"));
        same("no phone number", "call (...", Scrub.text("call (352) 555-0123 4"));
        same("what the car says stays", "send: A8 DA 80 33 70", Scrub.text("send: A8 DA 80 33 70"));
        same("the seat's bytes stay too", "car menu: saved, AA C9 A6 31 22 80", Scrub.text("car menu: saved, AA C9 A6 31 22 80"));
        same("a number after a number goes", "at ...", Scrub.text("at 12 352-555-0123"));
        same("numbers stay", "dim: screen 122, night 24 %", Scrub.text("dim: screen 122, night 24 %"));
    }

    private static void busy() {
        Rig r = new Rig(false);
        ((Rig.Box) r.device).luck.addAll(Arrays.asList("busy", "busy", "ok"));
        r.run(10000, true);
        check("a busy bus is tried again", r.device.onBus.size() > 5);
        r = new Rig(false);
        ((Rig.Box) r.device).luck.addAll(Arrays.asList("ok", "busy", "busy", "busy", "busy", "busy"));
        r.run(10000, true);
        same("but not for ever", 1, r.device.onBus.size());
    }

    private static void limits() {
        Rig r = new Rig(false);
        r.run(5000, true);
        for (int i = 0; i < 400; i++) {
            Sender.question(Sender.HEADLAMPS);
            r.run(100, true);
        }
        int n = 0;
        for (String s : r.device.onBus) if (Sender.isRead(s)) n++;
        check("at most 40 questions in a minute, had " + n, n <= 40);
        r = new Rig(false);
        r.run(70000, true);
        int before = r.device.onBus.size();
        for (int i = 0; i < 300; i++) {
            Sender.radio("8A 94 80 16 80 " + Signals.hex(i % 60));
            r.run(20, true);
        }
        r.run(2000, true);
        List<String> sent = r.device.onBus.subList(before, r.device.onBus.size());
        check("a slider's 300 values become few, had " + sent.size(), sent.size() < 10);
        check("and the last one gets there: " + sent, sent.contains("8A 94 80 16 80 3B"));
    }

    private static void lists() {
        Rig r = new Rig(false);
        r.run(70000, true);
        int before = r.device.onBus.size();
        for (String s : new String[]{"6C 10 F1 14 00", "8A 94 80 16 80", "8A 94 80 16 80 14 00", "C8 4A 80 95 FF", "6C 58 F1 3B 80 00 00 00 00 00 00",
                "68 96 80 91 1D 02", "A8 C4 80 B3", "49 FE F1 07", "", "TX OFF", "8A 94 80 16 80 14\nTX 00"}) {
            Sender.radio(s);
            check("not a Tech 2 request: " + s, !Sender.tech(s));
            check("not a question: " + s, !Sender.question(s));
        }
        r.run(3000, true);
        same("what is not on a list never gets out", before, r.device.onBus.size());
        check("codes can be read", Sender.tech("6C FE F1 19 1A FF 00"));
        check("one module can be cleared", Sender.tech("6C 28 F1 14"));
        check("all at once cannot", !Sender.tech("6C FE F1 14"));
        r.run(1000, true);
        same("and they go out", before + 2, r.device.onBus.size());
        // tapped while it stood, moving by the time it would go out
        before = r.device.onBus.size();
        Sender.tech("6C 28 F1 14");
        Sender.tech("6C 40 F1 3B 80 00 00 00 00 10 00");
        Sender.oilLifeReset();
        Car.moves = true;
        r.run(1500, true);
        for (String s : r.device.onBus.subList(before, r.device.onBus.size()))
            check("nothing is changed in a moving car: " + s, !s.endsWith("F1 14") && !s.contains("F1 3B") && !s.equals(Sender.OIL_RESET));
        check("reading is still fine while it moves", Sender.tech("6C FE F1 19 1A FF 00"));
        Car.moves = false;
        r.run(1500, true);
        before = r.device.onBus.size();
        Sender.tech("6C 28 F1 14");
        Sender.forget("6C 28 F1 14");
        r.run(1500, true);
        check("what the screen gave up on does not go out later", !r.device.onBus.subList(before, r.device.onBus.size()).contains("6C 28 F1 14"));
    }

    private static void amplifier() {
        Rig r = new Rig(false);
        r.run(70000, true);
        int before = r.device.onBus.size();
        r.device.hear("CB 95 81 16 80");
        r.run(1000, true);
        List<String> sent = r.device.onBus.subList(before, r.device.onBus.size());
        same("the amplifier's question is answered, once", Arrays.asList("8A 94 80 16 80 14"), new ArrayList<String>(sent));
        before = r.device.onBus.size();
        for (int i = 0; i < 20; i++) {
            r.device.hear("8A 94 80 16 80 09");
            r.run(3000, true);
        }
        same("somebody else's volume is put right, six times at most", 6,
                count(r.device.onBus.subList(before, r.device.onBus.size()), "8A 94 80 16 80 14"));
    }

    private static void sleeping() {
        Rig r = new Rig(false);
        r.run(15000, true);
        ((Rig.Box) r.device).say("# bus quiet");
        r.run(100, false);
        int before = r.device.onBus.size();
        check("the transmitter is off when the bus sleeps", !transmitting(r));
        r.run(600000, false);
        same("and nothing goes out for ten minutes", before, r.device.onBus.size());
        check("the values are gone", Double.isNaN(Rig.car.rpm) && Double.isNaN(Rig.car.coolantC));
        r.device.hear("28 FF 40 06 07 0A 0A");
        r.run(20000, true);
        same("the next key-on asks again", 1, count(r.device.onBus.subList(before, r.device.onBus.size()), "89 48 F1 10"));
    }

    private static void switchedOff() {
        Rig r = new Rig(false);
        Sender.allow(false);
        r.run(30000, true);
        check("Sending to the car off: not one byte", r.device.wrote.isEmpty());
        same("and it still listens", 882.0, Rig.car.rpm);
        Sender.allow(true);
        r.run(3000, true);
        Sender.allow(false);
        r.run(500, true);
        int n = r.device.onBus.size();
        r.run(30000, true);
        same("switched off on the way: stops", n, r.device.onBus.size());
        check("transmitter off", !transmitting(r));
    }

    private static void scanTool() {
        Rig r = new Rig(true);
        same("scan tool: it introduces itself", "OBDLink EX r2.5.1", r.adapter.name());
        Rig.Tool tool = (Rig.Tool) r.device;
        check("scan tool: it listens", r.broken == null && tool.listening && tool.onBus.isEmpty());
        r.run(20000, true);
        same("scan tool: what the car says is there", 882.0, Rig.car.rpm);
        same("scan tool: the check goes out first", "49 FE F1 06", tool.onBus.get(0));
        check("scan tool: then the first questions, the amplifier's settings, battery and oil life", tool.onBus.contains("89 F2 F1 10")
                && tool.onBus.contains("8A 94 80 13 80 00") && tool.onBus.contains("C9 72 F1 08") && tool.onBus.contains("E9 4A F1 14"));
        check("scan tool: the answers arrive, also the oil life", Rig.car.oilLifePct > 94 && Rig.car.oilLifePct < 96 && Rig.car.volts > 13);
        check("scan tool: it listens again, and nothing broke", tool.listening && r.broken == null);
        check("scan tool: it is deaf for less than a tenth of the time: " + tool.missed + " of 200", tool.missed < 20);
        int before = tool.onBus.size();
        r.run(30000, true);
        same("scan tool: with nothing to say it only listens", before, tool.onBus.size());
        Sender.radio("8A 94 80 16 80 14");
        r.run(1000, true);
        same("scan tool: a setting for the amplifier", "8A 94 80 16 80 14", tool.onBus.get(tool.onBus.size() - 1));

        // the bus is busy: once more. Something is wrong on the wire: stop
        tool.luck.add("BUS BUSY");
        before = tool.onBus.size();
        Sender.radio("8A 94 80 16 80 15");
        r.run(2000, true);
        same("scan tool: a busy bus is tried again", before + 1, tool.onBus.size());
        for (String wrong : new String[]{"FB ERROR", "BUS ERROR", "?"}) {
            Rig w = new Rig(true);
            Rig.Tool t = (Rig.Tool) w.device;
            w.run(20000, true);
            t.luck.add(wrong);
            before = t.onBus.size();
            Sender.radio("8A 94 80 16 80 14");
            w.run(1000, true);
            Sender.radio("8A 94 80 16 80 15");
            w.run(5000, true);
            check("scan tool: after " + wrong + " nothing more goes out", t.onBus.size() == before && t.listening);
        }
        Rig s = new Rig(true);
        s.run(20000, true);
        ((Rig.Tool) s.device).luck.add("silent");
        Sender.radio("8A 94 80 16 80 14");
        s.run(4000, true);
        same("scan tool: no word about a frame", "the scan tool did not finish sending", s.broken);

        // the key goes off between the end of the listening and the frame: the frame stays here
        Rig k = new Rig(true);
        Rig.Tool kt = (Rig.Tool) k.device;
        k.run(20000, true);
        before = kt.onBus.size();
        Sender.radio("8A 94 80 16 80 14");
        for (int i = 0; i < 200 && kt.listening; i++) k.run(10, true);
        k.parked = true;
        k.run(3000, true);
        check("scan tool: with the key off nothing goes out, and it listens again", kt.onBus.size() == before && kt.listening && k.broken == null);

        // switched off in Settings: it only listens
        Rig o = new Rig(true);
        Sender.allow(false);
        int wrote = o.device.wrote.size();
        o.run(20000, true);
        same("scan tool: switched off, nothing is written", wrote, o.device.wrote.size());
        Sender.allow(true);

        Rig q = new Rig(true);
        q.run(20000, true);
        q.run(10000, false);
        check("scan tool: silence means the car sleeps", Rig.quiet && Double.isNaN(Rig.car.rpm));
        q.device.toRadio.append("\r\rELM327 v1.4b\r\r>");
        q.run(100, true);
        same("scan tool: a restart is noticed", "the scan tool restarted", q.broken);
    }

    private static void usbBaud() {
        // the chip maker's own table
        same("9600 baud", 0x4138, UsbPort.ftdiBaud(9600)[0]);
        same("115200 baud", 0x001A, UsbPort.ftdiBaud(115200)[0]);
        same("230400 baud", 0x000D, UsbPort.ftdiBaud(230400)[0]);
    }

    private static void junk() {
        Random x = new Random(5);
        Rig box = new Rig(false);
        int[] functions = {0xEA, 0xC7, 0xDB, 0xDF, 0x2B, 0xE9, 0xFF, 0xEB, 0x29, 0x83};
        for (int i = 0; i < 300000; i++) {
            int[] b = new int[1 + x.nextInt(11)];
            for (int k = 0; k < b.length; k++) b[k] = x.nextInt(256);
            if (b.length > 2 && x.nextBoolean()) b[1] = functions[x.nextInt(functions.length)];
            if (!Signals.isPrivate(b)) Rig.car.frame(b, 1000 + i);
        }
        for (Rig r : new Rig[]{box, new Rig(true)}) {
            for (int i = 0; i < 20000; i++) {
                StringBuilder s = new StringBuilder();
                for (int k = x.nextInt(80); k > 0; k--) s.append(x.nextInt(4) == 0 ? "\r\n >#".charAt(x.nextInt(5)) : (char) (32 + x.nextInt(95)));
                r.device.toRadio.append(s);
                r.adapter.poll(SystemClock.now += 10);
            }
        }
        check("random frames and random lines never crash", true);
    }

    /** One more file in a package: what was in it stays as it was, and it does not go in twice. */
    private static void zipSigned() throws Exception {
        java.io.ByteArrayOutputStream made = new java.io.ByteArrayOutputStream();
        java.util.zip.ZipOutputStream zip = new java.util.zip.ZipOutputStream(made);
        byte[] big = new byte[3000000];
        new java.util.Random(5).nextBytes(big);
        zip.putNextEntry(new java.util.zip.ZipEntry("classes.dex"));
        zip.write(big);
        zip.putNextEntry(new java.util.zip.ZipEntry("assets/a.json"));
        zip.write("{}".getBytes("UTF-8"));
        zip.close();
        final java.security.KeyPair k = java.security.KeyPairGenerator.getInstance("RSA").generateKeyPair();
        java.security.cert.Certificate cert = new java.security.cert.Certificate("X.509") {
            @Override
            public byte[] getEncoded() {
                return new byte[]{1, 2, 3};
            }

            @Override
            public void verify(java.security.PublicKey key) {
            }

            @Override
            public void verify(java.security.PublicKey key, String provider) {
            }

            @Override
            public String toString() {
                return "test";
            }

            @Override
            public java.security.PublicKey getPublicKey() {
                return k.getPublic();
            }
        };
        byte[] before = made.toByteArray(), once = ZipSigned.add(before, "assets/new.json", "new".getBytes("UTF-8"), k.getPrivate(), cert);
        byte[] twice = ZipSigned.add(once, "assets/second.json", "2".getBytes("UTF-8"), k.getPrivate(), cert);
        File f = File.createTempFile("zip", ".apk");
        java.nio.file.Files.write(f.toPath(), twice);
        java.util.zip.ZipFile z = new java.util.zip.ZipFile(f);
        byte[] back = new byte[big.length];
        new java.io.DataInputStream(z.getInputStream(z.getEntry("classes.dex"))).readFully(back);
        check("package: four files, the old ones unchanged", z.size() == 4 && Arrays.equals(big, back)
                && new BufferedReader(new java.io.InputStreamReader(z.getInputStream(z.getEntry("assets/new.json")))).readLine().equals("new"));
        z.close();
        f.delete();
        check("package: knows what is in it", !ZipSigned.has(before, "assets/new.json") && ZipSigned.has(once, "assets/new.json") && !ZipSigned.has(once, "new.json"));
        check("package: the first signature is left out of the second", new String(twice, "ISO-8859-1").split("APK Sig Block 42", -1).length == 2);
        String said = "";
        for (byte[] wrong : new byte[][]{once, new byte[0], new byte[100], Arrays.copyOf(before, before.length - 5)}) {
            try {
                ZipSigned.add(wrong, "assets/new.json", new byte[1], k.getPrivate(), cert);
                said += "x";
            } catch (java.io.IOException e) {
                said += "-";
            }
        }
        check("package: not twice, and not into something damaged", said.equals("----"));
    }

    /** Real drives: whatever happens, only listed frames leave, and the values stay possible. */
    private static void recordings(File dir) throws Exception {
        File[] files = dir.listFiles();
        if (files == null) return;
        Arrays.sort(files);
        long frames = 0, out = 0;
        for (File file : files) {
            Rig r = new Rig(false);
            long last = -1;
            BufferedReader in = new BufferedReader(new FileReader(file));
            for (String l = in.readLine(); l != null; l = in.readLine()) {
                int sp = l.indexOf(' ');
                long t = Long.parseLong(l.substring(0, sp));
                if (last >= 0 && t - last >= 10) {
                    if (t - last > 5000) ((Rig.Box) r.device).say("# bus quiet");
                    r.run(Math.min(t - last, 30000), false);
                }
                if (last < 0 || t - last >= 10 || t < last) last = t;
                r.device.hear(l.substring(sp + 1));
                frames++;
            }
            in.close();
            r.run(5000, false);
            CarState c = Rig.car;
            for (String s : r.device.onBus) if (!Sender.isRead(s) && !Sender.isRadio(s) && !Sender.isTech(s)) check(file.getName() + ": sent " + s, false);
            out += r.device.onBus.size();
            check(file.getName() + ": battery " + c.volts, Double.isNaN(c.volts) || (c.volts > 8 && c.volts < 16.5));
            check(file.getName() + ": outside " + c.outsideC(), Double.isNaN(c.outsideC()) || (c.outsideC() > -30 && c.outsideC() < 60));
        }
        System.out.println("  " + frames + " recorded frames played, " + out + " frames sent in answer, all of them on the lists");
    }
}
