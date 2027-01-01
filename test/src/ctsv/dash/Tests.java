package ctsv.dash;

import android.os.SystemClock;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileReader;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Random;

/** Run by test.py. */
public final class Tests {
    private static int bad, done, open;

    static void check(String what, boolean ok) {
        done++;
        if (ok) return;
        bad++;
        System.out.println("  FAILED: " + what);
    }

    /**
     * A limit that is known to be broken, and stays what it is: up to the number that was measured it is counted apart and the last line says
     * so, above that it is a failure like any other.
     */
    static void known(String what, long is, long limit, long measured, String why) {
        if (is <= limit || is > measured) {
            check(what + ": " + is, is <= limit);
            return;
        }
        done++;
        open++;
        System.out.println("  KNOWN AND OPEN: " + what + ": " + is + ", the limit is " + limit + ". " + why);
    }

    static void same(String what, Object want, Object got) {
        check(what + ": wanted " + want + ", got " + got, want.equals(got));
    }

    /** The first word says which half: "car", or "phone" for the line to the phone app. */
    public static void main(String[] a) throws Exception {
        CodeBook.shelve(n -> new java.io.FileInputStream(new File(System.getProperty("assets"), n)));
        ObdLinkAdapter.settleMs = 5;
        try {
            if (a[0].equals("phone")) PhoneTests.all();
            else car(java.util.Arrays.copyOfRange(a, 1, a.length));
        } catch (Throwable e) {
            // the apps' own threads would keep the program there for ever
            e.printStackTrace(System.out);
            check("it came to its end", false);
        }
        String apart = open == 0 ? "" : ", " + open + " KNOWN AND OPEN";
        System.out.println((bad > 0 ? bad + " OF " + done + " CHECKS FAILED" : open > 0 ? done - open + " OF " + done + " CHECKS PASSED" : "ALL " + done + " CHECKS PASSED") + apart);
        System.exit(bad == 0 ? 0 : 1);
    }

    /** The music is quiet because somebody talks: no music app is to blame for that. */
    private static void talks() {
        check("music alone", !MusicStays.talks(0, new int[]{1}) && !MusicStays.talks(0, new int[0]));
        check("a map that speaks, a message, a game", !MusicStays.talks(0, new int[]{12, 5, 14, 0}));
        for (int mode : new int[]{1, 2, 3}) check("a call by Android's own word: " + mode, MusicStays.talks(mode, new int[0]));
        for (int u : new int[]{android.media.AudioAttributes.USAGE_VOICE_COMMUNICATION, android.media.AudioAttributes.USAGE_VOICE_COMMUNICATION_SIGNALLING,
                android.media.AudioAttributes.USAGE_NOTIFICATION_RINGTONE, android.media.AudioAttributes.USAGE_ASSISTANT}) check("a call or an assistant by what is heard: " + u, MusicStays.talks(0, new int[]{1, u}));
    }

    /** The QR codes. Each of these was read back by a reader that is not ours (OpenCV, 12/29/2026); here they have to stay what they were then. */
    private static void codes() {
        String[] text = {"A", "https://github.com/somebody/something/releases/download/v3.0.3/ctsv-notify-3.0.3.apk", "https://github.com/kevsfastz/cts-v1-android-launcher/releases/download/v10.10.10/ctsv-notify-10.10.10.apk"}, was = {"2092585037e9da56", "b0ca5654564fc89b", "aeab4d229be2f72c"};
        int[] wide = {21, 37, 41};
        for (int i = 0; i < text.length; i++) {
            boolean[][] d = Qr.of(text[i]);
            StringBuilder s = new StringBuilder();
            for (boolean[] row : d) for (boolean x : row) s.append(x ? '1' : '0');
            same("a QR code, " + text[i], wide[i], d.length);
            try {
                byte[] h = java.security.MessageDigest.getInstance("SHA-256").digest(s.toString().getBytes("UTF-8"));
                StringBuilder x = new StringBuilder();
                for (int k = 0; k < 8; k++) x.append(String.format("%02x", h[k] & 255));
                same("the same one as was read, " + text[i], was[i], x.toString());
            } catch (Exception e) {
                check("a QR code: " + e, false);
            }
        }
        char[] much = new char[214];
        Arrays.fill(much, 'x');
        check("too long for one", Qr.of(new String(much)) == null && Qr.of(new String(much, 0, 213)) != null);
    }

    /** Who may come to the front when somebody else is there. */
    private static void front() {
        same("never done, and for the version before", "0 0 0", News.times("", 5L) + " " + News.times("4 2", 5L) + " " + News.times("5", 5L));
        same("done twice", 2, News.times("1798412345678 2", 1798412345678L));
        same("not to be read", "0 0 0", News.times("x 2", 5L) + " " + News.times("5 x", 5L) + " " + News.times("5 -1", 5L));

        for (int k : new int[]{Warn.STOP, Warn.RED}) check("a red one switches the display on: " + k, Front.lights(k));
        for (int k : new int[]{Warn.AMBER, Warn.LIGHT, Warn.MINOR}) check("any other leaves it dark: " + k, !Front.lights(k));

        check("a card comes over an ordinary page", Front.card(true, false, false, false, false));
        check("and waits for a job", !Front.card(true, false, false, false, true));
        check("and for whatever else is there", !Front.card(false, false, false, false, false) && !Front.card(true, true, false, false, false)
                && !Front.card(true, false, true, false, false) && !Front.card(true, false, false, true, false));

        for (int i = 0; i < 8; i++) {
            boolean weather = (i & 1) != 0, onOk = (i & 2) != 0;
            same("a tap during a job closes the banner and opens nothing; a storm alert only its OK", weather && !onOk ? Front.NOTHING : Front.CLOSES, Front.tap(true, weather, onOk, (i & 4) != 0));
        }
        same("a storm alert opens", Front.OPENS, Front.tap(false, true, false, false));
        same("its OK closes it", Front.CLOSES, Front.tap(false, true, true, false));
        same("the brakes open Troubleshooting", Front.OPENS, Front.tap(false, false, false, true));
        same("the others have nothing more to say", Front.NOTHING, Front.tap(false, false, true, false));

        // a door, the amplifier, the headlights and the driver at the same moment, as after a job: one card, in every case
        for (int i = 0; i < 32; i++) {
            boolean free = (i & 1) != 0, door = (i & 2) != 0, amp = (i & 4) != 0, driver = (i & 8) != 0, lamp = (i & 16) != 0;
            int up = (Front.turn(Front.DOOR, free, door, amp, lamp, driver) && door ? 1 : 0) + (Front.turn(Front.AMP, free, door, amp, lamp, driver) && amp ? 1 : 0)
                    + (Front.turn(Front.LAMP, free, door, amp, lamp, driver) && lamp ? 1 : 0) + (driver && free ? 1 : 0);
            same("cards at the same time: " + i, free && (door || amp || lamp || driver) ? 1 : 0, up);
            check("the driver comes when nothing else is there: " + i, Front.turn(Front.DRIVER, free, door, amp, lamp, false) == (free && !door && !amp && !lamp));
        }
        check("an open door goes before the amplifier", Front.turn(Front.DOOR, true, false, true, false, false) && !Front.turn(Front.AMP, true, true, true, false, false));
        queue();
        wakes();
        modeSizes();
        codes();
    }

    /** The clips of the traction button on screens of every shape. */
    private static void modeSizes() {
        same("the radio it was made for: as it is", 1f, ModeSize.of(1024, 600));
        same("the same shape, larger", 2f, ModeSize.of(2048, 1200));
        same("1920 x 720 is filled from side to side", 1.875f, ModeSize.of(1920, 720));
        for (int[] z : new int[][]{{1024, 600}, {1280, 720}, {1920, 720}, {1280, 480}, {1920, 1080}, {1920, 1200}, {800, 480}, {2000, 1200}, {1600, 720}, {1024, 768}, {1920, 480}, {768, 1024}}) {
            float w = z[0], h = z[1], s = ModeSize.of(w, h);
            String what = z[0] + " x " + z[1] + ", " + s + " times: ";
            // the words begin at 54 and 137, the car ends at 985, its shadow at 480
            check(what + "the words and the car are on the glass", w / 2f + (54 - 512) * s >= 0f && w / 2f + (985 - 512) * s <= w + 0.01f && h / 2f + (137 - 300) * s >= 0f && h / 2f + (480 - 300) * s <= h + 0.01f);
            boolean odd = z[0] == 768 || z[1] == 768 || z[0] == 1920 && z[1] == 480;
            same(what + "black beside it only on odd shapes", !odd, ModeSize.fills(w, h));
        }
    }

    /** After a sleep the sound service starts afresh, but nobody loses music that he hears. */
    private static void wakes() {
        WakeSound w = new WakeSound();
        same("nothing plays: at once, as it always was", WakeSound.FRESH, w.next(false, 1000));
        // the song goes on for ten minutes, with short pauses
        String runs = "look pcm0p 7268.171 4096 then pcm0p 7268.171 52096 then pcm0p 7268.171 100096", stuck = "look pcm0p 7268.171 0 then pcm0p 7268.171 0 then pcm0p 7268.171 0",
                again = "look pcm0p 7268.171 4096 then pcm0p 7269.180 2048 then pcm0p 7270.190 5120";
        for (String looks : new String[]{runs, null, "", "look then then", "look then then pcm0p 7270.190 5120"}) {
            w = new WakeSound();
            same("something plays: a look first", WakeSound.LOOK, w.next(true, 1000));
            w.looked(looks);
            long now = 2000;
            for (; now < 600000; now += w.again()) {
                boolean pause = now % 60000 < 4000;
                same("not while it plays, and not in a short pause, at " + now + ": " + looks, WakeSound.WAIT, w.next(!pause, now));
            }
            long end = now;
            while (w.next(false, now) == WakeSound.WAIT && now < end + 60000) now += w.again();
            check("when nothing has played for five seconds: " + (now - end), now - end >= WakeSound.QUIET_MS && now - end <= 2 * WakeSound.QUIET_MS);
        }
        // what was the fault of 12/22/2026: the player "plays", and the sound chip has lost its settings
        for (String looks : new String[]{stuck, again}) {
            w = new WakeSound();
            same("a look", WakeSound.LOOK, w.next(true, 1000));
            w.looked(looks);
            same("nobody hears that one: afresh at once: " + looks, WakeSound.FRESH, w.next(true, 4000));
        }
        check("one of two outputs gets on", !WakeSound.dead("look pcm0p 1.0 0 pcm3p 2.0 10 then pcm0p 1.0 0 pcm3p 2.0 20 then pcm0p 1.0 0 pcm3p 2.0 30"));
        check("none of two does", WakeSound.dead("look pcm0p 1.0 0 pcm3p 2.0 10 then pcm0p 1.0 0 pcm3p 2.0 10 then pcm0p 1.0 0 pcm3p 2.0 10"));
        check("music that has only just begun gets on in the last second", !WakeSound.dead("look pcm0p 1.0 900 then pcm0p 2.0 100 then pcm0p 2.0 48100"));
        check("one that was opened meanwhile says nothing", !WakeSound.dead("look then pcm0p 2.0 100 then pcm0p 2.0 100"));
    }

    private static Warn.Entry warning(String text, int kind) {
        Warn.Entry e = new Warn.Entry();
        e.text = text;
        e.kind = kind;
        return e;
    }

    /** The warnings that wait for the banner. */
    private static void queue() {
        Warn.Entry gas = warning("CHECK GAS CAP", Warn.MINOR), fuel = warning("FUEL LEVEL LOW", Warn.AMBER), battery = warning("BATTERY NOT CHARGING", Warn.RED),
                slips = warning("TRACTION ENGAGED", Warn.LIGHT), washer = warning(Warn.WASHER, Warn.MINOR);
        ArrayList<Warn.Entry> on = new ArrayList<Warn.Entry>(Arrays.asList(gas, fuel, battery, washer));
        WarnQueue q = new WarnQueue();
        check("nothing waits", q.next(on, false) == null && q.next(on, true) == null);
        for (Warn.Entry e : new Warn.Entry[]{gas, fuel, battery}) q.add(e);
        check("the red one goes first, also with the display off", q.next(on, true) == battery);
        check("a yellow one does not run where nobody sees it", q.next(on, true) == null && q.next(on, true) == null);
        check("and it is still there when the display is on again", q.next(on, false) == gas);
        on.remove(fuel);
        check("one that is over is not shown any more", q.next(on, false) == null);
        q.add(slips);
        check("a light that comes for a moment", q.next(on, false) == slips);
        q.add(slips);
        q.add(washer);
        check("is old when the display is on again, and the washer fluid is not", q.next(on, true) == null && q.next(on, false) == washer && q.next(on, false) == null);
        q.add(gas);
        q.clear();
        check("a stop warning clears it", q.next(on, false) == null);
    }

    private static void car(String[] a) throws Exception {
        lightShow();
        traction(false);
        traction(true);
        carTest(false);
        carTest(true);
        for (boolean tool : new boolean[]{false, true}) {
            atStart(tool);
            carControls(tool);
            stayOn(tool);
        }
        mapButton();
        musicButton();
        phoneThere();
        appButtons();
        feedbackLink();
        helper();
        appOrder();
        myGauges();
        reportLines();
        oilMinimum();
        codeBook();
        BookTests.all();
        brakes();
        frames();
        warnings();
        battery();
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
        front();
        talks();
        OwedTests.all();
        LinkTests.all();
        JobTests.all();
        FaultTests.all();
        HarmTests.all();
        LaneTests.all();
        BayTests.all();
        GateTests.all();
        StartTests.all();
        AfterTests.all();
        RealStarts.all();
        KeyGames.all();
        WarnTests.all();
        SettingsTests.all();
        PowerTests.all();
        FallTests.all();
        BaseTests.all();
        ServiceTests.all();
        SortTests.all();
        HuntTests.all();
        Tech2Tests.all();
        GaugeTests.all();
        ClimbTests.all();
        WeatherTests.all();
        JoinTests.all();
        for (String dir : a) {
            recordings(new File(dir));
            BaseTests.drives(new File(dir));
            SettingsTests.drives(new File(dir));
        }
    }

    /** How long this thread has really worked, in ns: on a PC that is busy with other things the clock on the wall says nothing about our code. */
    static long worked() {
        return java.lang.management.ManagementFactory.getThreadMXBean().getCurrentThreadCpuTime();
    }

    private static int[] f(String s) {
        return Signals.bytes(s);
    }

    static int count(List<String> l, String s) {
        int n = 0;
        for (String x : l) if (x.equals(s)) n++;
        return n;
    }

    private static boolean transmitting(Rig r) {
        return ((Rig.Box) r.device).on;
    }

    /** A brake computer that does what the one in the car did with the real button, 12/18 to 12/20. */
    static class BrakeBox implements java.util.function.Consumer<String> {
        final Rig r;
        int mode;
        /** when the button went down and was heard last; when traction control went off */
        long down = -1, heard, offAt = -99999;
        int presses;
        boolean fromOn, mute, noCompetitive;
        /** it does what it is told, and the cable misses what it says about that; and it does not say its mode when it is asked either */
        boolean unheard, noPacket;

        BrakeBox(Rig r) {
            this.r = r;
            r.device.module = this;
            r.device.answers.remove(Rig.Device.MODE);
            say("88 2B 28 07");
        }

        void say(String f) {
            if (!unheard) r.device.hear(f);
        }

        void to(int m) {
            boolean wasOn = mode == Car.TC_ON;
            if (m == Car.TC_ON) {
                say("88 2B 28 07");
                say("8A EA 28 20 9B 00");
                if (mode == Car.COMPETITIVE) say("8A EA 28 20 E8 00");
                if (mode == Car.STABILITY_OFF) say("8A EA 28 20 ED 00");
            } else if (wasOn) {
                say("88 2B 28 87");
                say("8A EA 28 A0 9B 00");
                offAt = SystemClock.now;
            }
            if (m == Car.COMPETITIVE) say("8A EA 28 A0 E8 00");
            if (m == Car.STABILITY_OFF) say("8A EA 28 A0 ED 00");
            mode = m;
        }

        /** A second after the engine has started: it says so twice, a quarter of a second apart. */
        void awake() {
            to(Car.TC_ON);
            r.run(230, true);
            to(Car.TC_ON);
        }

        @Override
        public void accept(String f) {
            long now = SystemClock.now;
            if (mute) return;
            // what it has said about itself in each mode on 12/26/2026
            if (f.equals(Rig.Device.MODE) && !noPacket) r.device.hear("6C F1 28 6A 21 00 " + (mode == Car.TC_ON ? "06 00" : mode == Car.STABILITY_OFF ? "00 08" : "02 08") + " C0 A0 00");
            // a button that is not said again counts as let go
            if (down >= 0 && now - heard > 1200) down = -1;
            if (f.equals(Traction.LET_GO)) down = -1;
            if (f.equals(Traction.PRESS)) {
                heard = now;
                if (down < 0) {
                    down = now;
                    presses++;
                    fromOn = mode == Car.TC_ON;
                    if (fromOn) to(Car.TC_OFF);
                    else if (mode == Car.TC_OFF && now - offAt <= 5100 && !noCompetitive) to(Car.COMPETITIVE);
                    else to(Car.TC_ON);
                }
            }
            if (f.isEmpty() && down >= 0 && fromOn && mode == Car.TC_OFF && now - down >= 5150) to(Car.STABILITY_OFF);
        }
    }

    static List<String> buttons(Rig r, int from) {
        return r.device.onBus.subList(from, r.device.onBus.size()).stream().filter(Traction::isOurs).collect(java.util.stream.Collectors.toList());
    }

    static Rig parked(boolean tool) {
        Car.moves = false;
        Car.traction = Car.TC_ON;
        Rig r = new Rig(tool);
        // about as slow as the real ones
        if (tool) {
            ((Rig.Tool) r.device).stopMs = 10;
            ((Rig.Tool) r.device).sendMs = 30;
        } else ((Rig.Box) r.device).takes = 20;
        r.run(26000, true);
        return r;
    }

    /** Both taps, and as much time as it can take. Returns how many presses the car felt. */
    private static int change(Rig r, BrakeBox b, int mode) {
        int was = b.presses, at = r.device.onBus.size();
        Traction.tap(mode, false);
        if (mode != Car.TC_ON) {
            r.run(500, true);
            same("one tap does nothing yet", 0, buttons(r, at).size());
            Traction.tap(mode, false);
        }
        r.run(26000, true);
        List<String> out = buttons(r, at);
        check("the button is let go at the end: " + Traction.said, out.size() > 1 && out.get(out.size() - 1).equals(Traction.LET_GO) && !Sender.holding() && b.down < 0);
        return b.presses - was;
    }

    private static void traction(boolean tool) {
        String w = tool ? "traction, cable: " : "traction, box: ";
        same(w + "the button", "88 2B 60 A0", Traction.PRESS);
        same(w + "let go", "88 2B 60 20", Traction.LET_GO);
        for (int i = 0; i < 4; i++) check(w + "no button says Stability off, and each has its line", !Traction.NAME[i].contains("Stability") && Traction.MEANS[i].length() > 5);
        for (String no : new String[]{"88 2B 60 21", "88 2B 28 87", "88 2B 60", "88 2B 60 A0 00", "", "88 2B 28 A0"}) check(w + "not ours: " + no, !Traction.isOurs(no));

        Rig r = parked(tool);
        r.device.answers.remove(Rig.Device.MODE);
        CarLink.tractionDoubt();
        Traction.tap(Car.TC_OFF, false);
        check(w + "not before the car has said its mode: " + Traction.said, Traction.said.contains("hasn't said") && Traction.armed() < 0);
        r.run(3000, true);
        same(w + "and nothing went out", 0, buttons(r, 0).size());

        BrakeBox b = new BrakeBox(r);
        r.run(1000, true);
        Traction.tap(Car.TC_ON, false);
        check(w + "it is on already: " + Traction.said, Traction.said.contains("already"));

        // the second tap comes too late
        Traction.tap(Car.TC_OFF, false);
        same(w + "waits for the second tap", Car.TC_OFF, Traction.armed());
        r.run(Traction.SURE_MS / 2, true);
        check(w + "half of the time is left: " + Traction.sureLeft(), Traction.sureLeft() > 0.45f && Traction.sureLeft() < 0.55f);
        r.run(Traction.SURE_MS / 2 + 100, true);
        same(w + "and then none", 0f, Traction.sureLeft());
        Traction.tap(Car.TC_OFF, false);
        same(w + "too late counts as the first one", Car.TC_OFF, Traction.armed());
        Traction.tap(Car.COMPETITIVE, false);
        same(w + "another button is a first tap too", Car.COMPETITIVE, Traction.armed());
        r.run(Traction.SURE_MS + 100, true);
        same(w + "nothing went out for all of that", 0, buttons(r, 0).size());

        same(w + "off, one press", 1, change(r, b, Car.TC_OFF));
        same(w + "it is off", Car.TC_OFF, b.mode);
        same(w + "and the launcher knows", Car.TC_OFF, Car.traction);
        same(w + "no complaint", "", Traction.said);
        same(w + "competitive from an old off: on, off, competitive", 3, change(r, b, Car.COMPETITIVE));
        same(w + "it is competitive", Car.COMPETITIVE, b.mode);
        same(w + "everything on, one press", 1, change(r, b, Car.TC_ON));
        same(w + "it is on", Car.TC_ON, b.mode);
        same(w + "competitive from on, two presses", 2, change(r, b, Car.COMPETITIVE));
        same(w + "back to off, two presses", 2, change(r, b, Car.TC_OFF));
        int at = r.device.onBus.size();
        same(w + "stability off from off: on, then held", 2, change(r, b, Car.STABILITY_OFF));
        same(w + "stability is off", Car.STABILITY_OFF, b.mode);
        int held = count(buttons(r, at), Traction.PRESS);
        check(w + "the held button was said about every 0.8 s: " + held, held >= 7 && held <= 9);
        same(w + "everything on again", 1, change(r, b, Car.TC_ON));

        // off by accident, and back at once: that goes through competitive, like on the wheel
        Traction.tap(Car.TC_OFF, false);
        Traction.tap(Car.TC_OFF, false);
        r.run(2500, true);
        same(w + "off", Car.TC_OFF, b.mode);
        Traction.tap(Car.TC_ON, false);
        r.run(6000, true);
        same(w + "right back on", Car.TC_ON, b.mode);

        // the car has a reason of its own against competitive
        b.noCompetitive = true;
        int was = b.presses;
        change(r, b, Car.COMPETITIVE);
        check(w + "it gives up after a few presses: " + (b.presses - was) + ", " + Traction.said, b.presses - was <= 5 && Traction.said.contains("stayed in"));
        b.noCompetitive = false;
        if (b.mode != Car.TC_ON) change(r, b, Car.TC_ON);

        // nobody answers
        r.run(6000, true);
        b.mute = true;
        at = r.device.onBus.size();
        Traction.tap(Car.TC_OFF, false);
        Traction.tap(Car.TC_OFF, false);
        r.run(60000, true);
        check(w + "no answer is said: " + Traction.said, Traction.said.equals(Traction.SILENT));
        List<String> out = buttons(r, at);
        same(w + "one press is let go, and no second try", Arrays.asList(Traction.PRESS, Traction.LET_GO), out.stream().distinct().collect(java.util.stream.Collectors.toList()));
        check(w + "not again and again: " + out, count(out, Traction.PRESS) <= 3 && out.get(out.size() - 1).equals(Traction.LET_GO));
        b.mute = false;
        // it may have missed the answer, so nobody knows the mode: no tag says one, but no row is dead, and the next press tells it
        check(w + "not known any more", !CarLink.tractionKnown());
        for (int mode = 0; mode < 4; mode++) check(w + "the rows go on working: " + Traction.not(mode), Traction.not(mode) == null);
        for (int is : new int[]{Car.TC_ON, Car.TC_OFF}) {
            // the car took the press, and nobody has heard it
            b.unheard = b.noPacket = true;
            Traction.tap(Car.TC_OFF, false);
            Traction.tap(Car.TC_OFF, false);
            r.run(9000, true);
            b.unheard = b.noPacket = false;
            b.mode = is;
            int presses = b.presses;
            Traction.tap(Car.TC_ON, false);
            r.run(26000, true);
            // it is on already: one press more would turn it off, also while somebody drives
            if (is == Car.TC_ON) same(w + "on already, and nobody has heard it: not pressed", presses + " The car is already in that mode.", b.presses + " " + Traction.said);
            else check(w + "on again from a mode nobody knew, " + is + ": " + Traction.said + b.mode, b.mode == Car.TC_ON && Car.traction == Car.TC_ON && CarLink.tractionKnown() && Traction.said.isEmpty());
        }
        // nobody says what is on now, or something nobody knows: nothing is pressed on a guess
        for (int kind = 0; kind < 4; kind++) {
            r.run(6000, true);
            hears(r);
            if (b.mode != Car.TC_ON) change(r, b, Car.TC_ON);
            b.unheard = b.noPacket = true;
            Traction.tap(Car.TC_OFF, false);
            Traction.tap(Car.TC_OFF, false);
            r.run(9000, true);
            b.unheard = b.noPacket = false;
            final int k = kind;
            int presses = b.presses;
            if (kind > 0) r.device.module = f -> {
                if (k == 1 && f.equals("6C 28 F1 2A 01 21")) r.device.hear("6C F1 28 6A 21 00 04 00 C0 A0 00");
                if (!f.equals("6C 28 F1 2A 01 21")) b.accept(f);
            };
            Traction.tap(Car.TC_ON, false);
            // or he goes away from the page meanwhile
            if (kind == 0) Traction.left("the page was left");
            // or he taps again and again
            if (kind == 3) for (int i = 0; i < 5; i++) {
                r.run(300, true);
                Traction.tap(Car.TC_ON, false);
            }
            r.run(9000, true);
            same(w + "nothing is pressed on a guess, " + kind + ": " + Traction.said, presses, b.presses);
            if (kind > 0) same(w + "and it says what to do", Traction.UNKNOWN, Traction.said);
            r.device.module = b;
        }
        b.to(Car.TC_ON);
        // in a new connection that is over: the car has not said anything yet
        r.run(6000, true);
        hears(r);
        b.to(Car.TC_ON);
        r.run(100, true);

        // stability only while standing
        Car.moves = true;
        Traction.tap(Car.STABILITY_OFF, false);
        check(w + "not while it moves: " + Traction.said, Traction.said.contains("stands still") && Traction.armed() < 0);
        same(w + "traction off is allowed while it moves", 1, change(r, b, Car.TC_OFF));
        change(r, b, Car.TC_ON);
        Car.moves = false;
        Traction.tap(Car.STABILITY_OFF, false);
        Traction.tap(Car.STABILITY_OFF, false);
        r.run(3000, true);
        at = r.device.onBus.size();
        Car.moves = true;
        r.run(2000, true);
        out = buttons(r, at);
        same(w + "it begins to move: let go", Arrays.asList(Traction.LET_GO), out);
        check(w + "and it says why: " + Traction.said, Traction.said.contains("the car moves") && Traction.want() < 0);
        check(w + "stability stayed on", b.mode != Car.STABILITY_OFF);
        Car.moves = false;
        change(r, b, Car.TC_ON);

        // the page is left in the middle
        for (int ms : new int[]{0, 10, 60, 200, 900, 3000}) {
            r.run(6000, true);
            if (b.mode != Car.TC_ON) change(r, b, Car.TC_ON);
            at = r.device.onBus.size();
            Traction.tap(Car.STABILITY_OFF, false);
            Traction.tap(Car.STABILITY_OFF, false);
            r.run(ms, true);
            Traction.stop("the page was left");
            r.run(1500, true);
            out = buttons(r, at);
            check(w + "left after " + ms + " ms: let go", !Sender.holding() && (out.isEmpty() || out.get(out.size() - 1).equals(Traction.LET_GO)) && b.down < 0);
            at = r.device.onBus.size();
            r.run(5000, true);
            same(w + "left after " + ms + " ms: quiet after that", 0, buttons(r, at).size());
        }

        // the driver uses the real button meanwhile
        if (b.mode != Car.TC_ON) change(r, b, Car.TC_ON);
        r.run(6000, true);
        Traction.tap(Car.STABILITY_OFF, false);
        Traction.tap(Car.STABILITY_OFF, false);
        r.run(2000, true);
        for (int i = 0; i < 8 && Traction.want() >= 0; i++) {
            if (i % 2 == 0 && SystemClock.now - Sender.heldAt() < 350) r.run(350, true);
            r.device.hear(Traction.LET_GO);
            r.run(800, true);
        }
        check(w + "the driver's own button comes first: " + Traction.said, Traction.said.contains("on the wheel"));
        r.run(1500, true);
        check(w + "and ours is let go", !Sender.holding());
        hears(r);
        b.to(Car.TC_ON);

        // the network is busy when it has to be let go
        r.run(6000, true);
        Traction.tap(Car.STABILITY_OFF, false);
        Traction.tap(Car.STABILITY_OFF, false);
        r.run(2050, true);
        for (int i = 0; i < 2; i++) {
            if (tool) ((Rig.Tool) r.device).luck.add("BUS BUSY");
            else ((Rig.Box) r.device).luck.add("busy");
        }
        at = r.device.onBus.size();
        Traction.stop("the page was left");
        r.run(3000, true);
        check(w + "said until it is out", buttons(r, at).contains(Traction.LET_GO) && !Sender.holding());

        // the key is turned off
        if (b.mode != Car.TC_ON) change(r, b, Car.TC_ON);
        r.run(6000, true);
        Traction.tap(Car.STABILITY_OFF, false);
        Traction.tap(Car.STABILITY_OFF, false);
        r.run(2000, true);
        at = r.device.onBus.size();
        Sender.letGo("the key is off");
        r.parked = true;
        r.run(700, true);
        check(w + "let go before the box loses its power", buttons(r, at).contains(Traction.LET_GO));
        r.parked = false;
        r.run(3000, true);

        // the plug is pulled in the middle: the first thing after the next connection
        if (b.mode != Car.TC_ON) change(r, b, Car.TC_ON);
        r.run(6000, true);
        Traction.tap(Car.STABILITY_OFF, false);
        Traction.tap(Car.STABILITY_OFF, false);
        r.run(2000, true);
        final String[] note = {""};
        Sender.onHeld = keeps(note);
        Sender.disconnected();
        r.run(100, true);
        check(w + "said so: " + Traction.said, Traction.want() < 0 && Traction.said.equals(Same.NO_CAR));
        check(w + "a new one can't begin", Sender.hold(Traction.PRESS, Traction.LET_GO, 0, 500, false) == null);
        Rig n = new Rig(tool);
        n.run(12000, true);
        List<String> first = n.device.onBus;
        check(w + "let go after the plug is back: " + first, first.indexOf(Traction.LET_GO) == 1 && !first.contains(Traction.PRESS));
        Sender.holding();
        check(w + "and the note is gone", note[0] == null);

        // the launcher was killed in the middle
        Rig k = new Rig(tool);
        Sender.heldOwed(Traction.LET_GO);
        k.run(12000, true);
        check(w + "let go after a crash", count(k.device.onBus, Traction.LET_GO) >= 1 && k.device.onBus.indexOf(Traction.LET_GO) == 1);
        Rig j = new Rig(tool);
        Sender.heldOwed("6C 40 F1 14");
        j.run(12000, true);
        check(w + "but only what is on the list", !j.device.onBus.contains("6C 40 F1 14"));

        // a fault of the adapter while it is held
        Rig f = parked(tool);
        BrakeBox fb = new BrakeBox(f);
        f.run(1000, true);
        Traction.tap(Car.STABILITY_OFF, false);
        Traction.tap(Car.STABILITY_OFF, false);
        f.run(1500, true);
        if (tool) ((Rig.Tool) f.device).luck.add("BUS ERROR");
        else ((Rig.Box) f.device).luck.add("changed");
        // from here on: what is owed does not wait ten seconds for the next check
        at = f.device.onBus.size();
        f.run(1200, true);
        check(w + "a fault ends it: " + Traction.said, Traction.want() < 0);
        f.run(30000, true);
        List<String> later = buttons(f, at);
        check(w + "and it is let go after the next check: " + later, later.contains(Traction.LET_GO) && !later.contains(Traction.PRESS));
        Sender.onHeld = null;
        Car.traction = Car.TC_ON;
    }

    /** What a module says to one of the test's messages. */
    private static String answer(CarTest.Item i) {
        String[] b = i.on.split(" ");
        if (b[0].equals("6C")) return "6C F1 " + b[1] + " EE " + b[4] + " E1";
        if (b[1].equals("CB")) return "CB CA " + new String[]{"A0", "A1", "A2", "A3"}[(Integer.parseInt(b[4], 16) - 0x22) / 4] + " 48 " + b[4];
        if (i.on.startsWith("8A C5 A4 A0")) return "6A C4 42 8A 00";
        if (i.on.startsWith("8A C5 A4 A1")) return "6A C4 42 8B 00";
        return i.on.startsWith("AA C7") ? "AA C7 42 A1 34" : null;
    }

    private static void carTest(boolean tool) {
        String w = tool ? "car test, cable: " : "car test, box: ";
        CarTest.on = true;
        java.util.Set<String> seen = new java.util.HashSet<String>();
        java.util.Set<String> modules = new java.util.HashSet<String>(Arrays.asList("40", "42", "60", "A6", "99", "A0", "A1", "A2", "A3", "81"));
        for (CarTest.Item i : CarTest.ITEMS) {
            check(w + "twice in the list: " + i.name + " " + i.on, seen.add(i.on) || i.group == CarTest.TRACTION);
            check(w + "allowed: " + i.name, CarTest.isOurs(i.on) && (i.off == null || CarTest.isOff(i.off)));
            check(w + "five seconds at most: " + i.name, i.most <= 5000 || i.group == CarTest.TRACTION);
            if (i.on.startsWith("6C")) {
                check(w + "an output test of a module we know: " + i.on, i.on.matches("6C .. F1 AE 0[123]( [0-9A-F]{2}){6}") && modules.contains(i.on.substring(3, 5)));
                check(w + "taken back with nothing but zeros: " + i.off, i.off.matches("6C " + i.on.substring(3, 5) + " F1 AE 0[0123]( 00){6}"));
            }
            boolean window = i.name.contains("indow");
            if (window) check(w + "a window has a let go, and less than a second: " + i.name, i.off != null && i.most < 1000);
        }
        for (String no : new String[]{"6C 40 F1 AE 01 00 00 40 40 00 00", "6C 40 F1 AE 01 20 20 00 00 00 00", "6C 40 F1 AE 01 04 04 00 00 00 00", "6C 42 F1 AE 01 40 40 00 00 00 00",
                "6C 42 F1 AE 01 00 00 02 02 00 00", "6C 28 F1 AE 01 01 01 00 00 00 00", "6C 58 F1 AE 01 01 01 00 00 00 00", "6C C0 F1 AE 01 01 01 00 00 00 00",
                "6C B0 F1 AE 01 01 01 00 00 00 00", "6C 10 F1 AE 01 01 01 00 00 00 00", "6C 40 F1 3B 80 00 00 00 00 00 00", "6C FE F1 14", "8A CB A4 08 22 04", "6C 40 F1 AE 01 FF FF 00 00 00 00"})
            check(w + "never: " + no, !CarTest.isOurs(no) && Sender.hold(no, null, 0, 500, true) == null);

        Rig r = parked(tool);
        for (CarTest.Item i : CarTest.ITEMS) if (answer(i) != null) r.device.answers.put(i.on, answer(i));
        new BrakeBox(r);
        // not in this build
        CarTest.on = false;
        CarTest.tap(CarTest.ITEMS.get(20));
        r.run(2000, true);
        CarTest.on = true;
        check(w + "a build without the page sends nothing", !r.device.onBus.contains(CarTest.ITEMS.get(20).on) && !CarTest.isOurs(CarTest.ITEMS.get(20).on.replace("6C", "6D")));

        for (CarTest.Item i : CarTest.ITEMS) {
            int at = r.device.onBus.size();
            long t0 = -1, t1 = -1;
            CarTest.tap(i);
            for (int t = 0; t < 9000; t += 10) {
                r.run(10, t % 100 == 0);
                List<String> now = r.device.onBus.subList(at, r.device.onBus.size());
                if (t0 < 0 && now.contains(i.on)) t0 = t;
                if (t1 < 0 && i.off != null && now.contains(i.off)) t1 = t;
            }
            String what = w + CarTest.GROUP[i.group][0] + ", " + i.name;
            same(what + ": the car answered", CarTest.ANSWERED, i.state);
            check(what + ": over", CarTest.now() == null && !Sender.holding());
            List<String> now = r.device.onBus.subList(at, r.device.onBus.size());
            if (i.every == 0) same(what + ": said once", 1, count(now, i.on));
            for (String f : now) if (CarTest.isOurs(f)) check(what + ": nothing else of the list: " + f, f.equals(i.on) || f.equals(i.off));
            if (i.off == null) continue;
            check(what + ": taken back after " + (t1 - t0) + " ms", t1 > t0 && t1 - t0 <= (i.name.contains("indow") ? 1000 : i.most + 700));
            check(what + ": as the last thing", now.lastIndexOf(i.off) > now.lastIndexOf(i.on));
        }

        CarTest.Item fog = null, beam = null, trunk = null;
        for (CarTest.Item i : CarTest.ITEMS) {
            if (i.name.equals("Front Fog Lamps")) fog = i;
            if (i.name.startsWith("High Beam")) beam = i;
            if (i.name.equals("Trunk")) trunk = i;
        }
        // from one to the next: the first goes back before the second comes
        int at = r.device.onBus.size();
        CarTest.tap(fog);
        r.run(1000, true);
        same(w + "it shows what is on", fog, CarTest.now());
        check(w + "no light show meanwhile", !Sender.showStart());
        check(w + "no second thing at the same time", Sender.hold(beam.on, beam.off, 0, 500, true) == null);
        Sender.question(Sender.VOLTAGE);
        r.run(500, true);
        check(w + "nothing else goes out while something is on", !r.device.onBus.subList(at, r.device.onBus.size()).contains(Sender.VOLTAGE));
        CarTest.tap(beam);
        r.run(1500, true);
        List<String> now = r.device.onBus.subList(at, r.device.onBus.size());
        check(w + "one after the other", now.indexOf(fog.on) < now.indexOf(fog.off) && now.indexOf(fog.off) < now.indexOf(beam.on));
        // Stop, and the same button once more
        CarTest.stop("");
        r.run(900, true);
        check(w + "Stop takes it back at once", !Sender.holding() && r.device.onBus.lastIndexOf(beam.off) > r.device.onBus.lastIndexOf(beam.on));
        CarTest.tap(fog);
        r.run(800, true);
        CarTest.tap(fog);
        r.run(900, true);
        check(w + "a second tap takes it back", CarTest.now() == null && r.device.onBus.lastIndexOf(fog.off) > r.device.onBus.lastIndexOf(fog.on));

        // the car begins to move
        CarTest.tap(fog);
        r.run(1000, true);
        Car.moves = true;
        r.run(1000, true);
        check(w + "it moves: taken back, " + CarTest.said, CarTest.now() == null && CarTest.said.contains("the car moves") && r.device.onBus.lastIndexOf(fog.off) > r.device.onBus.lastIndexOf(fog.on));
        at = r.device.onBus.size();
        CarTest.tap(beam);
        r.run(2000, true);
        check(w + "not while it moves: " + CarTest.said, beam.state == CarTest.NOT_SENT && !r.device.onBus.subList(at, r.device.onBus.size()).contains(beam.on) && CarTest.said.contains("parked"));
        Car.moves = false;

        // no answer, and a no
        r.device.answers.remove(beam.on);
        CarTest.tap(beam);
        r.run(1000, true);
        same(w + "sent", CarTest.SENT, beam.state);
        r.run(6000, true);
        same(w + "no answer", CarTest.SILENT, beam.state);
        r.device.answers.put(beam.on, "6C F1 40 7F AE 01 13 21");
        CarTest.tap(beam);
        r.run(6000, true);
        same(w + "the car said no", CarTest.REFUSED, beam.state);
        r.device.answers.remove(trunk.on);
        CarTest.tap(trunk);
        r.run(3000, true);
        same(w + "no answer to what is not held", CarTest.SILENT, trunk.state);

        // the page is left at any moment
        for (int ms : new int[]{0, 10, 50, 300, 700}) {
            CarTest.tap(fog);
            r.run(ms, true);
            CarTest.stop("the page was left");
            r.run(1500, true);
            check(w + "left after " + ms + " ms", !Sender.holding() && CarTest.now() == null && r.device.onBus.lastIndexOf(fog.off) >= r.device.onBus.lastIndexOf(fog.on));
        }

        // the car goes to sleep in the middle, and wakes up
        CarTest.tap(fog);
        r.run(1000, true);
        r.device.deaf = true;
        r.run(5000, false);
        if (!tool) ((Rig.Box) r.device).say("# bus quiet");
        r.run(500, false);
        r.device.deaf = false;
        check(w + "a sleeping car ends it", CarTest.now() == null);
        r.run(15000, true);
        check(w + "taken back at the next key-on", r.device.onBus.lastIndexOf(fog.off) > r.device.onBus.lastIndexOf(fog.on) && !Sender.holding());

        // a light show runs
        check(w + "light show", Sender.showStart());
        CarTest.tap(fog);
        r.run(500, true);
        same(w + "not during a light show", CarTest.NOT_SENT, fog.state);
        Sender.showEnd("");
        r.device.answers.put(LightShow.DASH_END, "6C F1 40 EE 01 E1");
        r.device.answers.put(LightShow.REAR_END, "6C F1 42 EE 01 E1");
        r.run(3000, true);
        CarTest.on = false;
        Car.traction = Car.TC_ON;
    }

    /** What this start has had, as the launcher keeps it on the radio. */
    static final class Kept implements AtStart.Store {
        int bits;

        @Override
        public int done() {
            return bits;
        }

        @Override
        public void done(int b) {
            bits = b;
        }
    }

    private static boolean free;

    /** For a CarState alone: nobody listens. */
    static CarState.Events quietEvents() {
        return (CarState.Events) java.lang.reflect.Proxy.newProxyInstance(Tests.class.getClassLoader(), new Class<?>[]{CarState.Events.class}, (p, m, a) -> null);
    }

    /** A cable is deaf while it sends: wait for a moment when it listens. */
    static void hears(Rig r) {
        for (int i = 0; i < 100 && r.device instanceof Rig.Tool && !((Rig.Tool) r.device).listening; i++) r.run(10, false);
    }

    static void key(Rig r, String position) {
        hears(r);
        r.device.hear("28 FF 40 06 " + position + " 0A 0A");
        r.run(100, true);
    }

    /** The key is turned, and the engine starts: the brake computer says a second later that everything is on. */
    static void start(Rig r, BrakeBox b) {
        r.talk = Rig.STANDS;
        key(r, "07");
        r.run(1000, true);
        if (b != null) b.to(Car.TC_ON);
        r.run(3000, true);
        key(r, "08");
        key(r, "07");
        r.talk = Rig.RUNS;
        r.run(1000, true);
        if (b != null) b.awake();
    }

    private static void atStart(boolean tool) {
        String w = tool ? "at start, cable: " : "at start, box: ";
        same(w + "the owner picks", "[Leave it alone, Traction off, Competitive, Everything off]", Arrays.toString(AtStart.CHOICE));
        Kept kept = new Kept();
        AtStart.store = kept;
        free = true;
        AtStart.host = () -> free;

        // off until the owner switches it on
        AtStart.traction = AtStart.LEAVE;
        AtStart.sweep = false;
        Rig r = parked(tool);
        BrakeBox b = new BrakeBox(r);
        key(r, "03");
        start(r, b);
        r.run(60000, true);
        same(w + "nothing by itself", 0, buttons(r, 0).size() + count(r.device.onBus, AtStart.SWEEP));

        // competitive
        key(r, "03");
        AtStart.traction = AtStart.COMPETITIVE;
        r.talk = Rig.STANDS;
        key(r, "07");
        b.to(Car.TC_ON);
        r.run(20000, true);
        same(w + "not before the engine runs", 0, buttons(r, 0).size());
        key(r, "08");
        key(r, "07");
        r.talk = Rig.RUNS;
        r.run(1000, true);
        b.awake();
        int was = b.presses;
        r.run(10000, true);
        same(w + "competitive", Car.COMPETITIVE, b.mode);
        same(w + "the screen has it", Car.COMPETITIVE, Car.traction);
        same(w + "two presses", 2, b.presses - was);
        same(w + "nothing to complain about", "", AtStart.said);
        r.run(60000, true);
        change(r, b, Car.TC_ON);
        r.run(60000, true);
        same(w + "once per start: the driver has the last word", Car.TC_ON, b.mode);

        // the launcher is started again in the middle of the drive
        Rig again = new Rig(tool);
        BrakeBox ab = new BrakeBox(again);
        again.run(60000, true);
        same(w + "not again after a new start of the launcher", 0, ab.presses);

        // the next start
        r = parked(tool);
        b = new BrakeBox(r);
        key(r, "03");
        AtStart.traction = AtStart.TRACTION_OFF;
        start(r, b);
        r.run(10000, true);
        same(w + "traction off", Car.TC_OFF, b.mode);
        same(w + "one press", 1, b.presses);
        // the engine stalls, and the car is back in its own mode
        r.talk = Rig.STANDS;
        r.run(1000, true);
        b.to(Car.TC_ON);
        r.talk = Rig.RUNS;
        r.run(1000, true);
        b.awake();
        r.run(10000, true);
        same(w + "a new start of the engine is a new start", Car.TC_OFF, b.mode);

        // the driver was quicker
        key(r, "03");
        AtStart.traction = AtStart.COMPETITIVE;
        free = false;
        start(r, b);
        was = b.presses;
        r.run(5000, true);
        same(w + "not while the screen shows something else", was, b.presses);
        r.device.hear(Traction.PRESS);
        r.device.module.accept(Traction.PRESS);
        r.device.module.accept(Traction.LET_GO);
        // the cluster says it again for a while: a cable may miss the first ones
        for (int i = 0; i < 4; i++) {
            r.device.hear(Traction.LET_GO);
            r.run(800, true);
        }
        free = true;
        r.run(10000, true);
        same(w + "his own choice stays", Car.TC_OFF, b.mode);
        check(w + "and it says so: " + AtStart.said, AtStart.said.contains("himself"));
        r.run(6000, true);
        hears(r);
        b.to(Car.TC_ON);

        // the button on the wheel, and what the car said to it was missed
        CarState s = new CarState(quietEvents());
        long at0 = 100000;
        s.frame(f("88 2B 28 07"), at0);
        check(w + "it has said its mode", s.tractionKnown());
        s.frame(f("88 2B 60 A0"), at0 + 5000);
        s.frame(f("88 2B 28 87"), at0 + 5040);
        s.frame(f("8A EA 28 A0 9B 00"), at0 + 5043);
        s.frame(f("88 2B 60 20"), at0 + 5300);
        s.frame(f("08 FF 40 03"), at0 + 7000);
        check(w + "heard: known", s.tractionKnown());
        for (int i = 0; i < 4; i++) s.frame(f("88 2B 60 20"), at0 + 20000 + i * 800);
        s.frame(f("08 FF 40 03"), at0 + 24000);
        check(w + "missed: not known any more", !s.tractionKnown());
        s.frame(f("88 2B 28 07"), at0 + 30000);
        check(w + "half of what it says is not enough", !s.tractionKnown());
        s.frame(f("8A EA 28 20 9B 00"), at0 + 30014);
        check(w + "until it says it again", s.tractionKnown());

        // the screen never gets free
        key(r, "03");
        free = false;
        start(r, b);
        was = b.presses;
        r.run(50000, true);
        free = true;
        r.run(20000, true);
        same(w + "too late is too late: " + AtStart.said, was, b.presses);

        // the car does not say its mode
        Rig m = parked(tool);
        m.device.answers.remove(Rig.Device.MODE);
        key(m, "03");
        start(m, null);
        m.run(60000, true);
        same(w + "nothing is taken for granted", 0, buttons(m, 0).size());
        check(w + "and it says so: " + AtStart.said, AtStart.said.contains("did not say"));

        // everything off: the button is held for five seconds
        AtStart.traction = AtStart.EVERYTHING_OFF;
        r = parked(tool);
        b = new BrakeBox(r);
        key(r, "03");
        start(r, b);
        r.run(20000, true);
        same(w + "everything off", Car.STABILITY_OFF, b.mode);
        same(w + "and the screen has it", Car.STABILITY_OFF, Car.traction);
        same(w + "one press, held", 1, b.presses);
        same(w + "nothing to complain about", "", AtStart.said);
        List<String> pressed = buttons(r, 0);
        same(w + "and let go", Traction.LET_GO, pressed.get(pressed.size() - 1));
        r.run(30000, true);
        change(r, b, Car.TC_ON);
        r.run(60000, true);
        same(w + "everything off once per start: the driver has the last word", Car.TC_ON, b.mode);
        // he drives off in the middle of it
        key(r, "03");
        start(r, b);
        was = b.presses;
        for (int i = 0; i < 200 && b.presses == was; i++) r.run(50, true);
        r.run(2000, true);
        same(w + "in the middle of it", Car.TC_OFF, b.mode);
        Car.moves = true;
        r.run(3000, true);
        pressed = buttons(r, 0);
        same(w + "he drives off: let go", Traction.LET_GO, pressed.get(pressed.size() - 1));
        same(w + "stability is still on", Car.TC_OFF, b.mode);
        same(w + "and it says so", "You drove off first, so it stopped at \"Traction off\". Stability is still on.", AtStart.said);
        was = b.presses;
        Car.moves = false;
        r.run(40000, true);
        same(w + "not again at the first traffic light", was, b.presses);
        // he is gone before it could begin
        key(r, "03");
        free = false;
        start(r, b);
        was = b.presses;
        r.run(3000, true);
        Car.moves = true;
        r.run(1000, true);
        free = true;
        Car.moves = false;
        r.run(30000, true);
        same(w + "gone before it began", was, b.presses);
        same(w + "and it says so too", "You drove off first, so nothing was changed.", AtStart.said);
        // the car does not say its mode
        m = parked(tool);
        m.device.answers.remove(Rig.Device.MODE);
        key(m, "03");
        start(m, null);
        m.run(60000, true);
        same(w + "everything off is not taken for granted either", 0, buttons(m, 0).size());
        AtStart.traction = AtStart.COMPETITIVE;

        // the needles
        r = parked(tool);
        b = new BrakeBox(r);
        key(r, "03");
        AtStart.sweep = true;
        r.device.answers.put(AtStart.SWEEP, "6C F1 60 EE 01 E1");
        r.device.answers.put(AtStart.SWEEP_END, "6C F1 60 EE 01 E1");
        int at = r.device.onBus.size();
        r.talk = Rig.STANDS;
        key(r, "07");
        r.run(12000, true);
        List<String> out = r.device.onBus.subList(at, r.device.onBus.size());
        same(w + "the needles sweep once", 1, count(out, AtStart.SWEEP));
        start(r, b);
        r.run(15000, true);
        out = r.device.onBus.subList(at, r.device.onBus.size());
        same(w + "not again when the engine starts", 1, count(out, AtStart.SWEEP));
        check(w + "and are given back", out.lastIndexOf(AtStart.SWEEP_END) > out.indexOf(AtStart.SWEEP));
        same(w + "and the traction mode comes after that", Car.COMPETITIVE, b.mode);
        r.run(60000, true);
        same(w + "once per start", 1, count(r.device.onBus.subList(at, r.device.onBus.size()), AtStart.SWEEP));
        // the engine starts right away: cut short, and once more in full when it runs
        key(r, "03");
        at = r.device.onBus.size();
        start(r, b);
        r.run(20000, true);
        out = r.device.onBus.subList(at, r.device.onBus.size());
        check(w + "started at once: " + count(out, AtStart.SWEEP), count(out, AtStart.SWEEP) >= 1 && count(out, AtStart.SWEEP) <= 2 && out.lastIndexOf(AtStart.SWEEP_END) > out.lastIndexOf(AtStart.SWEEP));
        // it stands with the key on, and he drives off in the middle of it
        AtStart.traction = AtStart.LEAVE;
        key(r, "03");
        at = r.device.onBus.size();
        r.talk = Rig.STANDS;
        key(r, "07");
        for (int i = 0; i < 100 && !r.device.onBus.subList(at, r.device.onBus.size()).contains(AtStart.SWEEP); i++) r.run(100, true);
        r.run(500, true);
        Car.moves = true;
        r.run(700, true);
        check(w + "he drives off: the gauges are his again, " + r.device.onBus.subList(at, r.device.onBus.size()), r.device.onBus.subList(at, r.device.onBus.size()).contains(AtStart.SWEEP_END) && !Sender.holding());
        key(r, "03");
        at = r.device.onBus.size();
        start(r, b);
        r.run(30000, true);
        same(w + "never while the car moves", 0, count(r.device.onBus.subList(at, r.device.onBus.size()), AtStart.SWEEP));
        Car.moves = false;
        // a stop warning in the middle of the sweep, and in the middle of the traction mode
        key(r, "03");
        r.talk = Rig.STANDS;
        key(r, "07");
        at = r.device.onBus.size();
        for (int i = 0; i < 100 && !r.device.onBus.subList(at, r.device.onBus.size()).contains(AtStart.SWEEP); i++) r.run(100, true);
        AtStart.yield("the car has a warning");
        r.run(800, true);
        check(w + "a stop warning: the gauges are back at once", r.device.onBus.subList(at, r.device.onBus.size()).contains(AtStart.SWEEP_END) && !Sender.holding());
        AtStart.sweep = false;
        AtStart.traction = AtStart.COMPETITIVE;
        key(r, "03");
        start(r, b);
        for (int i = 0; i < 1000 && Traction.want() < 0; i++) r.run(10, i % 10 == 0);
        AtStart.yield("the car has a warning");
        check(w + "a stop warning: no more pressing, " + Traction.said, Traction.want() < 0 && Traction.said.contains("warning"));
        was = b.presses;
        r.run(30000, true);
        check(w + "and not again in this start", b.presses <= was + 1 && !Sender.holding());
        AtStart.traction = AtStart.LEAVE;
        AtStart.sweep = false;
        AtStart.store = null;
        AtStart.host = null;
        AtStart.over();
        Car.traction = Car.TC_ON;
    }

    /** The radio's storage, one that takes everything at once. */
    static Sender.Note keeps(String[] note) {
        return (what, kept) -> {
            note[0] = what;
            if (kept != null) kept.run();
        };
    }

    static final String[] WINDOWS_OFF = {CarDo.window("A0", ""), CarDo.window("A1", ""), CarDo.window("A2", ""), CarDo.window("A3", "")};

    static void windowsOver(String when, Rig r, int from) {
        List<String> out = r.device.onBus.subList(from, r.device.onBus.size());
        for (int i = 0; i < 4; i++) {
            int on = Math.max(out.lastIndexOf(CarDo.window(CarDo.DOOR[i], CarDo.UP)), out.lastIndexOf(CarDo.window(CarDo.DOOR[i], CarDo.DOWN)));
            check(when + ": window " + CarDo.DOOR[i] + " is let go", on < 0 || out.lastIndexOf(WINDOWS_OFF[i]) > on);
        }
        check(when + ": the launcher knows", !Sender.holding() && CarDo.now() < 0);
    }

    private static void carControls(boolean tool) {
        String w = tool ? "car controls, cable: " : "car controls, box: ";
        check(w + "up is the other way than down", !CarDo.UP.equals(CarDo.DOWN));
        check(w + "only the windows take a while", CarDo.moves(CarDo.WINDOWS_UP) && CarDo.moves(CarDo.WINDOWS_DOWN) && !CarDo.moves(CarDo.LOCK));
        same(w + "as the Tech 2 sent it", "6C A2 F1 AE 02 10 10 00 00 00 00", CarDo.window("A2", CarDo.DOWN));
        check(w + "and took it back", CarDo.isOff("6C A2 F1 AE 02 00 00 00 00 00 00") && !CarDo.isOff(CarDo.window("A2", CarDo.UP)));
        for (String no : new String[]{"6C A0 F1 AE 02 40 40 00 00 00 00", "6C A0 F1 AE 02 10 20 00 00 00 00", "6C A4 F1 AE 02 10 10 00 00 00 00", "6C A0 F1 AE 01 10 10 00 00 00 00", "8A C5 A4 A2 22", "AA C7 A4 81 35", "AA C7 42 A1 34", "6C 40 F1 14"}) check(w + "never: " + no, !CarDo.isOurs(no));

        CarDo.start(CarDo.LOCK);
        Rig r = parked(tool);
        for (String door : CarDo.DOOR) for (String way : new String[]{"10", "20", ""}) r.device.answers.put(CarDo.window(door, way), "6C F1 " + door + " EE 02 E1");
        r.device.answers.put("8A C5 A4 A0 22", "6A C4 42 8A 00");
        r.device.answers.put("8A C5 A4 A1 22", "6A C4 42 8B 00");

        for (int what : new int[]{CarDo.WINDOWS_DOWN, CarDo.WINDOWS_UP}) {
            String way = what == CarDo.WINDOWS_UP ? CarDo.UP : CarDo.DOWN, n = w + CarDo.NAME[what];
            int at = r.device.onBus.size();
            CarDo.start(what);
            r.run(3000, true);
            List<String> out = r.device.onBus.subList(at, r.device.onBus.size());
            for (String x : CarDo.DOOR) same(n + ": each window hears it once", 1, count(out, CarDo.window(x, way)));
            for (String f : out) if (f.startsWith("6C A")) check(n + ": only this way: " + f, f.contains(" 02 " + way + " " + way + " "));
            same(n + ": one tap, and it goes on", what, CarDo.now());
            CarDo.halt();
            int took = 0;
            for (; took < 3000 && !r.device.onBus.subList(at, r.device.onBus.size()).containsAll(Arrays.asList(WINDOWS_OFF)); took += 10) r.run(10, took % 100 == 0);
            check(n + ": all four stop within a second after the second tap, " + took + " ms", took <= 1000);
            System.out.println(n + ": all four stop " + took + " ms after the second tap");
            r.run(1500, true);
            windowsOver(n, r, at);
            same(n + ": no complaint", "", CarDo.said);
            // nobody stops it: all the way, and then it lets go by itself
            at = r.device.onBus.size();
            CarDo.start(what);
            r.run(4500, true);
            check(n + ": long enough for all the way", CarDo.now() == what && !r.device.onBus.subList(at, r.device.onBus.size()).contains(WINDOWS_OFF[0]));
            r.run(3000, true);
            windowsOver(n + ", by itself", r, at);
            same(n + ": and that is all right", "", CarDo.said);
        }

        // left at any moment, also between two of the messages
        for (int ms : new int[]{0, 10, 30, 60, 100, 150, 250, 400, 900}) {
            int at = r.device.onBus.size();
            CarDo.start(CarDo.WINDOWS_UP);
            r.run(ms, true);
            CarDo.stop("the page was left");
            r.run(1500, true);
            windowsOver(w + "left after " + ms + " ms", r, at);
            check(w + "it says why", CarDo.said.contains("the page was left"));
        }

        // stopped by the second tap at any moment, also before the first window was told: that is no silence of the car
        for (int ms : new int[]{0, 10, 30, 60, 100, 150, 250, 400, 900}) {
            int at = r.device.onBus.size(), took = 0;
            CarDo.start(CarDo.WINDOWS_UP);
            r.run(ms, true);
            CarDo.halt();
            for (; took < 3000 && CarDo.now() >= 0; took += 10) r.run(10, took % 100 == 0);
            check(w + "stopped after " + ms + " ms: over at once, " + took, took <= 1000);
            same(w + "stopped after " + ms + " ms: nobody is blamed", "", CarDo.said);
            windowsOver(w + "stopped after " + ms + " ms", r, at);
        }

        // the car begins to move
        int at = r.device.onBus.size();
        CarDo.start(CarDo.WINDOWS_DOWN);
        r.run(1000, true);
        Car.moves = true;
        r.run(1500, true);
        windowsOver(w + "it moves", r, at);
        check(w + "it says so: " + CarDo.said, CarDo.said.contains("the car moves"));
        at = r.device.onBus.size();
        for (int i = 0; i < CarDo.NAME.length; i++) {
            CarDo.start(i);
            check(w + CarDo.NAME[i] + " not while it moves: " + CarDo.said, CarDo.now() < 0 && CarDo.said.contains("parked"));
        }
        r.run(1000, true);
        for (String f : r.device.onBus.subList(at, r.device.onBus.size())) check(w + "nothing went out: " + f, !CarDo.isOurs(f));
        Car.moves = false;

        // the locks and the trunk
        CarDo.start(CarDo.LOCK);
        r.run(2000, true);
        same(w + "locked", "Locked.", CarDo.said);
        check(w + "the lock switch is let go", r.device.onBus.lastIndexOf("8A C5 A4 20 22") > r.device.onBus.lastIndexOf("8A C5 A4 A0 22"));
        CarDo.start(CarDo.UNLOCK);
        r.run(2000, true);
        same(w + "unlocked", "Unlocked.", CarDo.said);
        CarDo.start(CarDo.TRUNK);
        r.run(3000, true);
        check(w + "a trunk that stays shut: " + CarDo.said, CarDo.said.contains("parking brake"));
        r.device.answers.put("AA C7 A4 81 34", "AA C7 42 A1 34");
        CarDo.start(CarDo.TRUNK);
        r.run(3000, true);
        same(w + "the trunk", "The trunk is open.", CarDo.said);
        r.device.answers.remove("8A C5 A4 A0 22");
        CarDo.start(CarDo.LOCK);
        r.run(3000, true);
        same(w + "no answer", Same.NO_ANSWER, CarDo.said);

        // one door says nothing
        r.device.answers.remove(CarDo.window("A2", CarDo.DOWN));
        r.device.answers.remove(CarDo.window("A2", ""));
        r.device.answers.remove("6C A2 F1 2A 01 11");
        CarDo.start(CarDo.WINDOWS_DOWN);
        r.run(1000, true);
        CarDo.halt();
        r.run(5000, true);
        same(w + "which one it was", "No answer from the left rear window.", CarDo.said);
        // one says no
        r.device.answers.put(CarDo.window("A2", CarDo.DOWN), "6C F1 A2 7F AE 02 10 10 00 00 22");
        CarDo.start(CarDo.WINDOWS_DOWN);
        r.run(1000, true);
        CarDo.halt();
        r.run(3000, true);
        same(w + "and which one says no", "The car said no for the left rear window.", CarDo.said);

        // the plug is pulled while the windows move
        CarDo.start(CarDo.WINDOWS_UP);
        r.run(1000, true);
        final String[] note = {null};
        Sender.onHeld = keeps(note);
        Sender.disconnected();
        r.run(100, true);
        check(w + "it says so: " + CarDo.said, CarDo.now() < 0 && CarDo.said.equals(Same.NO_CAR));
        Rig n = new Rig(tool);
        n.run(12000, true);
        for (String off : WINDOWS_OFF) check(w + "let go after the plug is back: " + off, n.device.onBus.contains(off) && n.device.onBus.indexOf(off) <= 4);
        // the launcher was killed: what it had noted
        Sender.onHeld = null;
        Rig k = new Rig(tool);
        Sender.heldOwed(WINDOWS_OFF[0] + "|" + WINDOWS_OFF[1] + "|6C 40 F1 14");
        k.run(12000, true);
        check(w + "let go after a crash", k.device.onBus.contains(WINDOWS_OFF[0]) && k.device.onBus.contains(WINDOWS_OFF[1]) && !k.device.onBus.contains("6C 40 F1 14"));

        CarDo.said = "";
        Sender.disconnected();
        CarDo.start(CarDo.LOCK);
        same(w + "no car", Same.NO_CAR, CarDo.said);
    }

    private static Rig keyOff(boolean tool, int minutes) {
        StayOn.minutes = minutes;
        Rig r = parked(tool);
        r.device.answers.put(StayOn.ON, "6C F1 42 EE 01 E1");
        r.device.answers.put(StayOn.END, "6C F1 42 EE 01 E1");
        key(r, "07");
        r.talk = Rig.STANDS;
        r.run(1000, true);
        key(r, "06");
        hears(r);
        r.device.hear("28 FF 40 06 03 0A 0A");
        return r;
    }

    private static void stayOn(boolean tool) {
        String w = tool ? "stay on, cable: " : "stay on, box: ";
        // not in a build for others
        CarTest.on = false;
        Rig r = keyOff(tool, 10);
        r.run(5000, true);
        check(w + "not there before it was seen on a car", !StayOn.on() && !r.device.onBus.contains(StayOn.ON) && Sender.hold(StayOn.ON, StayOn.END, 0, 500, true) == null);
        CarTest.on = true;
        r = keyOff(tool, 0);
        r.run(5000, true);
        check(w + "off until it is switched on", !StayOn.on() && !r.device.onBus.contains(StayOn.ON));

        r = keyOff(tool, 10);
        int at = r.device.onBus.size();
        // from here on only the answers keep the car awake
        r.run(300000, false);
        check(w + "still on after five minutes", StayOn.on() && StayOn.left() > 290000 && StayOn.left() < 301000);
        List<String> out = r.device.onBus.subList(at, r.device.onBus.size());
        int said = count(out, StayOn.ON), volts = count(out, Sender.VOLTAGE);
        check(w + "said again about every two seconds: " + said, said > 120 && said < 152);
        check(w + "the battery is looked at every 15 seconds: " + volts, volts >= 18 && volts <= 22);
        CarDo.start(CarDo.LOCK);
        check(w + "a reason in words: " + CarDo.said, CarDo.said.contains("kept on"));
        same(w + "and it stands there before the tap", CarDo.said, CarDo.not());
        r.run(299000, false);
        check(w + "not a second less", StayOn.on());
        r.run(6000, false);
        check(w + "the time is over: " + StayOn.said, !StayOn.on() && StayOn.said.contains("time is over"));
        check(w + "and the relay is given back", r.device.onBus.lastIndexOf(StayOn.END) > r.device.onBus.lastIndexOf(StayOn.ON) && !Sender.holding());

        // the battery
        r = keyOff(tool, 30);
        r.run(20000, false);
        check(w + "on", StayOn.on());
        r.device.answers.put(Sender.VOLTAGE, "C8 73 40 08 04 AF");
        r.run(17000, false);
        check(w + "11.99 V ends it: " + StayOn.said, !StayOn.on() && StayOn.said.contains("12.0 V") && r.device.onBus.lastIndexOf(StayOn.END) > r.device.onBus.lastIndexOf(StayOn.ON));
        r = keyOff(tool, 30);
        r.device.answers.remove(Sender.VOLTAGE);
        r.run(50000, false);
        check(w + "a battery nobody can read ends it: " + StayOn.said, !StayOn.on() && StayOn.said.contains("read"));
        Rig low = parked(tool);
        low.device.answers.put(StayOn.ON, "6C F1 42 EE 01 E1");
        key(low, "07");
        low.device.hear("C8 73 40 08 04 A0");
        low.run(500, true);
        key(low, "03");
        low.run(2000, true);
        check(w + "a weak one does not even begin: " + StayOn.said, !StayOn.on() && !low.device.onBus.contains(StayOn.ON));

        // the driver ends it, the key comes back, the car moves, the radio goes dark all the same
        for (int how = 0; how < 4; how++) {
            r = keyOff(tool, 20);
            r.run(10000, false);
            check(w + "on, " + how, StayOn.on());
            at = r.device.onBus.size();
            if (how == 0) StayOn.end("you ended it");
            else if (how == 1) key(r, "07");
            else if (how == 2) Car.moves = true;
            else {
                StayOn.radioOff();
                r.parked = true;
            }
            r.run(700, false);
            out = r.device.onBus.subList(at, r.device.onBus.size());
            check(w + "ended " + how + ": " + StayOn.said, !StayOn.on() && out.contains(StayOn.END) && out.lastIndexOf(StayOn.END) > out.lastIndexOf(StayOn.ON));
            Car.moves = false;
            r.parked = false;
        }

        // only accessory: that is not off
        StayOn.minutes = 10;
        r = parked(tool);
        key(r, "07");
        key(r, "06");
        r.run(5000, true);
        check(w + "accessory is not off", !StayOn.on());
        StayOn.minutes = 0;
        CarTest.on = false;
    }

    private static void mapButton() {
        String maps = "com.google.android.apps.maps", waze = "com.waze";
        for (int pick : new int[]{0, 7, -1}) same("the map button as it always was, " + pick, Arrays.asList(maps, waze), Arrays.asList(MapButton.order(pick)));
        same("Waze picked", Arrays.asList(waze, maps), Arrays.asList(MapButton.order(1)));
        for (int pick = 0; pick < 2; pick++) same("nothing to say when it is there", "", MapButton.note(pick, true, true));
        same("no Waze here", "Waze is missing, Google Maps opens", MapButton.note(1, true, false));
        same("no Google Maps here", "Google Maps is missing, Waze opens", MapButton.note(0, false, true));
        same("neither of them", "Waze is not on this radio", MapButton.note(1, false, false));
        // the phone's own screen in its place
        int[] kept = {-1, 0, 1, 2, 3, 99}, is = {0, 0, 1, 2, 0, 0};
        for (int i = 0; i < kept.length; i++) same("the map button, kept as " + kept[i], is[i], MapButton.pick(kept[i]));
        for (int pick = 0; pick < 3; pick++) {
            same("it is the phone's, " + pick, pick == 2, MapButton.phone(pick));
            same("what stands under it, " + pick, pick == 2 ? "CarPlay / Auto" : "Map", MapButton.label(pick));
        }
        same("an address from the phone still goes to a map", Arrays.asList(maps, waze), Arrays.asList(MapButton.order(2)));
        for (String app : new String[]{"ZLINK5", "ZLink", "TLINK", "CarPlay", "Car Play", "SpeedPlay", "AutoKit"}) check(app + " is the one for the phone's screen", MapButton.opensPhone(app));
        for (String app : new String[]{"Android Auto", "Maps", "Car Info", "Bluetooth", "Play Store", "Google Play Music", ""}) check(app + " is another one", !MapButton.opensPhone(app));
    }

    private static void musicButton() {
        String known = "com.spotify.music  com.sirius com.apple.android.music com.acloud.stub.localmusic", apple = "com.apple.android.music";
        for (String kept : new String[]{null, "", "/", "x", "a b/c", "../a.b/c"}) same("nothing picked: " + kept, "", MusicButton.app(kept));
        same("the app of what was picked", apple, MusicButton.app(apple + "/com.apple.android.music.onboarding.activities.SplashActivity"));
        same("as it always was", Arrays.asList("com.spotify.music", "com.sirius", apple, "com.acloud.stub.localmusic"), Arrays.asList(MusicButton.order("", known)));
        same("his own first, and only once", Arrays.asList(apple, "com.spotify.music", "com.sirius", "com.acloud.stub.localmusic"), Arrays.asList(MusicButton.order(apple, known)));
        same("one nobody knows", "a.b.player", MusicButton.order("a.b.player", known)[0]);
        List<String> here = Arrays.asList("com.acloud.stub.localmusic", apple);
        same("only Apple Music on it: that one, not the radio's own", apple, MusicButton.opens(MusicButton.order("", known), here));
        same("Spotify too: his Apple Music opens all the same", apple, MusicButton.opens(MusicButton.order(apple, known), Arrays.asList("com.spotify.music", apple)));
        same("his is gone", "com.acloud.stub.localmusic", MusicButton.opens(MusicButton.order("a.b.player", known), Arrays.asList("com.acloud.stub.localmusic")));
        same("none at all", "", MusicButton.opens(MusicButton.order("", known), new ArrayList<String>()));
        same("in the settings, picked", "Apple Music", MusicButton.says(apple, apple, "Apple Music"));
        same("in the settings, automatic", "Automatic: Spotify", MusicButton.says("", "com.spotify.music", "Spotify"));
        same("in the settings, another one stands in", "Automatic: Spotify", MusicButton.says(apple, "com.spotify.music", "Spotify"));
        same("in the settings, none", "None", MusicButton.says("", "", ""));
        same("nothing to say", "", MusicButton.note(apple, apple, "Apple Music") + MusicButton.note("", "com.sirius", "SiriusXM"));
        same("his is gone, in words", "The app you picked is not on this radio, Spotify opens", MusicButton.note(apple, "com.spotify.music", "Spotify"));
        same("none, in words", MusicButton.NONE, MusicButton.note("", "", ""));
    }

    /** The CarPlay, Phone and Radio buttons: his own pick, then a known app, and else they ask. */
    private static void appButtons() {
        AppButton cp = AppButton.CARPLAY, ph = AppButton.PHONE, ra = AppButton.RADIO;
        java.util.Map<String, String> his = new java.util.LinkedHashMap<>(), other = new java.util.LinkedHashMap<>();
        his.put("com.autochips.bluetooth/.Main", "Bluetooth");
        his.put("com.acloud.stub.extradio/.Main", "Radio");
        his.put("com.android.fmradio/.FmMain", "FM");
        his.put("com.zjinnova.zlink/.Main", "ZLINK5");
        his.put("a.b.maps/.Main", "Maps");
        other.put("a.b.calls/.Main", "Bluetooth");
        other.put("a.b.maps/.Main", "Maps");
        other.put("a.b.tune/.Main", "FM");
        // the radio this was made on: as it always was, and without a question
        same("his CarPlay, switched on", AppButton.ZLINK, cp.opens("", his, true));
        same("his CarPlay, switched off", AppButton.ZLINK, cp.opens("", other, true));
        same("his Bluetooth", "com.autochips.bluetooth", ph.opens("", his, true));
        same("his radio, in the old order", "com.android.fmradio", ra.opens("", his, true));
        for (AppButton b : AppButton.ASKS) same("nobody knows it: it asks, " + b.key, "", b.opens("", other, false));
        same("only CarPlay goes to ZLink", "", ph.opens("", other, true));
        // by its name or its package, wherever it stands
        other.put("com.syu.carlink/.Main", "Anything");
        same("Car Link 2.0 by its package", "com.syu.carlink/.Main", cp.opens("", other, false));
        other.remove("com.syu.carlink/.Main");
        other.put("x.y.z/.Main", "Car Link 2.0");
        same("and by its name", "x.y.z/.Main", cp.opens("", other, false));
        // what he has picked comes first
        same("his own before a known one", "a.b.maps/.Main", cp.opens("a.b.maps/.Main", his, true));
        same("the same for the phone", "a.b.maps/.Main", ph.opens("a.b.maps/.Main", his, true));
        same("ZLink picked, and switched off since", AppButton.ZLINK, cp.opens(AppButton.ZLINK + "/.Main", other, true));
        same("another first screen after an update", "a.b.calls/.Main", ph.opens("a.b.calls/.Old", other, false));
        same("the picked one is gone, a known one is there", "com.autochips.bluetooth", ph.opens("gone.app/.Main", his, true));
        same("the picked one is gone, and nothing is known: it asks", "", ph.opens("gone.app/.Main", other, false));
        same("no name of an app", "", ph.opens("; rm", other, false));
        same("in words", "The app you picked is not on this radio, Bluetooth opens", ph.note("gone.app/.Main", "com.autochips.bluetooth", "Bluetooth"));
        same("nothing to say", "", ph.note("", "com.autochips.bluetooth", "Bluetooth") + ph.note("a.b.calls/.Old", "a.b.calls/.Main", "Bluetooth") + ph.note("gone.app/.Main", "", ""));
        // the likely ones stand in front
        String[][] likely = {{"EasyConnect", "TLINK", "Phone Link", "CarbitLink"}, {"Bluetooth", "Phone", "BT Phone", "Dialer"}, {"Radio", "FM", "FM Radio", "AM/FM"}};
        for (int i = 0; i < 3; i++) for (int k = 0; k < 3; k++) for (String w : likely[k]) same(w + " for " + AppButton.ASKS[i].key, i == k, AppButton.ASKS[i].likely(w, "a.b.c"));
        check("Google's Android Auto is the half for the phone", !cp.likely("Android Auto", "com.google.android.projection.gearhead"));
        for (AppButton b : AppButton.ASKS) for (String[] no : new String[][]{{"Maps", "a.b.maps"}, {"TrackAddict", "com.hptuners.trackaddict"}, {"Settings", "com.android.settings"}}) check(no[0] + " is not one for " + b.key, !b.likely(no[0], no[1]));
        // it goes into the copy and lives through an update; a report has these three and no other app
        for (AppButton b : AppButton.ASKS) {
            check(b.key + " goes into the copy", AllSettings.find(b.key) != null && AllSettings.find(b.key).copy && AllSettings.find(b.key).kind == 't');
            check("its row leads to it", AppButton.of(b.key) == b);
        }
        check("another row does not", AppButton.of("musicApp") == null && AppButton.of("mapApp") == null);
        same("in a report", "Buttons: CarPlay com.syu.carlink, Phone not there, Radio com.android.fmradio\n", AppButton.report("com.syu.carlink/.Main", "", "com.android.fmradio"));
        same("it comes through as it is", AppButton.report("com.syu.carlink/.Main", "", "a.b"), Scrub.text(AppButton.report("com.syu.carlink/.Main", "", "a.b")));
    }

    /** CarPlay and Android Auto on a wire: the socket is not switched for a cable that is missing. */
    private static void phoneThere() {
        long at = 0;
        PhoneThere.newKey(at += 60000);
        check("nothing on it", !PhoneThere.onSocket());
        PhoneThere.usb("/dev/bus/usb/001/002", 9);
        PhoneThere.usb("/dev/bus/usb/002/002", 0);
        PhoneThere.usb(null, 0);
        check("a hub, or the other lead", !PhoneThere.onSocket());
        PhoneThere.usb("/dev/bus/usb/001/003", 0);
        check("an iPhone", PhoneThere.onSocket());
        same("CarPlay by wire", "connected, carplay_wired, the USB is left alone", PhoneThere.said("CONNECTED", "carplay_wired", at));
        check("other news", PhoneThere.said("MAIN_AUDIO_START", "carplay_wired", at) == null);
        check("still there", PhoneThere.onSocket());
        same("it is gone, but the phone hangs there until the next key", "disconnect, carplay_wired, the USB is free again", PhoneThere.said("DISCONNECT", "carplay_wired", at));
        check("until the next key", PhoneThere.onSocket());
        PhoneThere.newKey(at += 60000);
        check("the next key", !PhoneThere.onSocket());
        same("without a wire", "connected, carplay_wireless", PhoneThere.said("CONNECTED", "carplay_wireless", at));
        check("then the cable is looked for as always", !PhoneThere.onSocket());
        PhoneThere.said("CONNECTED", null, at);
        check("it doesn't say how: then it may be the wire", PhoneThere.onSocket());
        PhoneThere.said("DISCONNECT", null, at);
        check("and gone", !PhoneThere.onSocket());
        for (String no : new String[]{null, "", "CONNECTED; rm", "connected to an iPhone", "UNCONNECTED"}) check("no word of it: " + no, PhoneThere.said(no, "x", at) == null);
        same("nothing private goes into the log", "connected, the USB is left alone", PhoneThere.said("CONNECTED", "Somebody's iPhone", at));
        PhoneThere.newKey(at += 60000);
        // the phone's own screen, as the app told it on 12/29/2026
        for (String how : new String[]{"auto_wired", "auto_wireless", "carplay_wired", "carplay_wireless", null}) {
            String w = how + ": ";
            PhoneThere.said("ENTER", null, at);
            PhoneThere.said("MAIN_PAGE_SHOW", null, at);
            check(w + "its page without a phone is no phone's screen", !PhoneThere.onGlass(false));
            PhoneThere.said("ACTION_ZJ_PHONEFOUND", how, at);
            check(w + "found is not connected", !PhoneThere.onGlass(false));
            PhoneThere.said("CONNECTED", how, at);
            PhoneThere.said("MAIN_AUDIO_START", null, at);
            check(w + "now it is on", PhoneThere.onGlass(false));
            check(w + "but not where the launcher is in front", !PhoneThere.onGlass(true));
            PhoneThere.said("MAIN_PAGE_HIDDEN", null, at);
            check(w + "another app is in front, the phone is still connected", !PhoneThere.onGlass(false));
            PhoneThere.said("MAIN_PAGE_SHOW", null, at);
            check(w + "back on it", PhoneThere.onGlass(false));
            PhoneThere.said("DISCONNECT", how, at);
            check(w + "over", !PhoneThere.onGlass(false));
            PhoneThere.said("CONNECTED", how, at);
            PhoneThere.newKey(at += 60000);
            check(w + "the key was off", !PhoneThere.onGlass(false));
            PhoneThere.said("CONNECTED", how, at);
            check(w + "it has not said yet what is in front: then it counts", PhoneThere.onGlass(false));
            PhoneThere.said("ENTER", null, at);
            check(w + "the app has started again", !PhoneThere.onGlass(false) && !PhoneThere.onSocket());
            PhoneThere.said("CONNECTED", how, at);
            PhoneThere.off();
            check(w + "switched off", !PhoneThere.onGlass(false));
            PhoneThere.newKey(at += 60000);
        }
        // the radio wakes up, and that app is faster than the launcher
        for (String how : new String[]{"carplay_wired", "auto_wireless"}) {
            boolean wire = how.endsWith("wired");
            PhoneThere.said("CONNECTED", how, at += 60000);
            PhoneThere.said("MAIN_PAGE_HIDDEN", null, at);
            PhoneThere.said("CONNECTED", how, at += 60000);
            PhoneThere.newKey(at + 3000);
            check(how + ": it came after the sleep, and stays", PhoneThere.connected() && PhoneThere.onSocket() == wire);
            check(how + ": what it said about its page before the sleep does not", PhoneThere.onGlass(false));
            PhoneThere.said("MAIN_PAGE_HIDDEN", null, at + 4000);
            PhoneThere.newKey(at + 5000);
            check(how + ": the word about its page is new too", PhoneThere.connected() && !PhoneThere.onGlass(false));
            PhoneThere.newKey(at + PhoneThere.FRESH_MS);
            check(how + ": one from before the sleep is over", !PhoneThere.connected() && !PhoneThere.onSocket());
        }
        check("shorter than any sleep that counts", PhoneThere.FRESH_MS < 10000L);
        // a word nobody knows is not in the log, but without a wire is without a wire
        same("another word for it", "connected", PhoneThere.said("CONNECTED", "wireless_android_auto", at));
        check("then the USB is free", PhoneThere.connected() && !PhoneThere.onSocket());
        // another app was in front as the last phone went
        PhoneThere.said("MAIN_PAGE_HIDDEN", null, at);
        PhoneThere.said("DISCONNECT", null, at);
        PhoneThere.said("CONNECTED", "carplay_wired", at);
        check("the next phone: nobody has said yet what is in front", PhoneThere.onGlass(false));
        PhoneThere.newKey(at += 60000);
        // the socket goes off for a cable that is missing: it looks for a phone at first, and again right before
        String job = PhoneThere.resetJob("/want"), look = "echo reset-busy", off = "set-port-roles otg sink";
        int first = job.indexOf(look), again = job.lastIndexOf(look), waits = job.indexOf("sleep 2");
        check("a phone that comes while it waits is seen: " + job, first >= 0 && first < waits && again > waits && again < job.indexOf(off) && job.substring(again, job.indexOf(off)).indexOf("sleep") < 0);
        // the setup: Yes, and then No
        for (int map = 0; map < 3; map++) for (boolean app : new boolean[]{true, false}) {
            MapButton.Before was = new MapButton.Before(map, app);
            same("Yes", 2, was.pick(true));
            same("No: the map he had, " + map, map == 2 ? 0 : map, was.pick(false));
            check("Yes switches nothing off", !was.off(true, true));
            same("No: the app is as it was", !app, was.off(false, true));
            check("and is not switched off twice", !was.off(false, false));
        }
    }

    private static void feedbackLink() {
        String to = "https://ctsv1-reports.pages.dev/report", is = "https://ctsv1-reports.pages.dev/feedback#v=3.0.4&y=2006&x=ac8227l,+API+27,+same+radio,+cable+on";
        same("the page on his phone", is, Feedback.link(to, "3.0.4", 2006, "ac8227l, API 27, same radio, cable on"));
        same("the year is not known", "https://ctsv1-reports.pages.dev/feedback#v=3.0.4-rc1", Feedback.link(to, "3.0.4-rc1", 0, ""));
        same("nothing can get out of its place", "https://ctsv1-reports.pages.dev/feedback#v=3.0.4y2&x=a+n+b+x+c", Feedback.link(to, "3.0.4&y=2", 0, "a&n=b#x\nc"));
        for (String no : new String[]{"", "http://x/report", "https://x/other"}) same("nowhere to send it: " + no, "", Feedback.link(no, "3.0.4", 2006, "x"));
        char[] name = new char[300];
        Arrays.fill(name, 'W');
        String most = Feedback.link(to, "10.10.10-rc10", 2006, new String(name));
        check("the longest one still fits into a code: " + most.length(), Qr.of(most) != null && Qr.of(most).length <= 49);
        check("a normal one has squares a camera can read: " + Qr.of(is).length, Qr.of(is).length + 8 <= 53);
    }

    private static void helper() {
        same("a complaint in words", "Error: Unknown package: ...", HelperSays.plain("Error: Unknown package: ctsv.dash2\nmore\n"));
        same("what a shell says", "sh: ... pm: inaccessible or not found", HelperSays.plain("sh: 14: pm: inaccessible or not found"));
        same("no path", "mount: ... Permission denied", HelperSays.plain("mount: /data/user_de/0/x/setup.sh: Permission denied"));
        for (String s : new String[]{"put name=John Doe", "put name = secret", "can't find 'National Corvette Museum'", "bad value \"ABCD2345EFGH", "37.0046,-86.3744", "+1 270 555 0100",
                "https://example.com/x", "a@example.com"}) {
            String p = HelperSays.plain(s);
            for (String no : new String[]{"John", "secret", "Corvette", "ABCD", "37.0", "270", "example"}) check("nobody's own words: " + p, !p.contains(no));
        }
        check("not a page of it", HelperSays.plain(new String(new char[400]).replace("\0", "word ")).length() < 120);
        same("nothing", "", HelperSays.plain(" \n"));
        same("the answer to this question", "0", HelperSays.echo("81-0", 81));
        same("another user", "2000", HelperSays.echo("81-2000\n", 81));
        for (String s : new String[]{"", "0", "80-0", "8-0", "181-0", "-0"}) same("an answer of before is none: " + s, "", HelperSays.echo(s, 81));

        // what a settings file from somewhere may bring back for the start of the car
        same("settings: what is harmless comes back", Arrays.asList(0, 1, 2), Arrays.asList(Restored.start(0), Restored.start(1), Restored.start(2)));
        same("settings: Everything off does not", AtStart.LEAVE, Restored.start(AtStart.EVERYTHING_OFF));
        check("settings: it is offered again", Restored.asks(AtStart.EVERYTHING_OFF) && !Restored.asks(AtStart.COMPETITIVE) && !Restored.asks(AtStart.LEAVE));
        same("settings: what is not a choice", Arrays.asList(0, 0), Arrays.asList(Restored.start(-1), Restored.start(99)));
    }

    private static void appOrder() {
        List<String> here = AppOrder.list("a/M", "b/M", "c/M", "d/M", "e/M");
        same("nothing moved yet: A to Z", here, AppOrder.sort(here, ""));
        same("no list at all", here, AppOrder.sort(here, null));
        // d goes to the front
        String l = AppOrder.dropped(here, "", AppOrder.list("d/M", "a/M", "b/M", "c/M", "e/M"), "d/M");
        same("d in front", AppOrder.list("d/M", "a/M", "b/M", "c/M", "e/M"), AppOrder.sort(here, l));
        l = AppOrder.dropped(here, l, AppOrder.list("d/M", "b/M", "c/M", "e/M", "a/M"), "a/M");
        same("and a at the end", AppOrder.list("d/M", "b/M", "c/M", "e/M", "a/M"), AppOrder.sort(here, l));
        // a new app
        List<String> more = AppOrder.list("a/M", "aa/M", "b/M", "c/M", "d/M", "e/M");
        same("a new one goes to the end", AppOrder.list("d/M", "b/M", "c/M", "e/M", "a/M", "aa/M"), AppOrder.sort(more, l));
        // c is taken off, something else is moved, c comes back
        List<String> less = AppOrder.list("a/M", "b/M", "d/M", "e/M");
        same("one is gone", AppOrder.list("d/M", "b/M", "e/M", "a/M"), AppOrder.sort(less, l));
        String m = AppOrder.dropped(less, l, AppOrder.list("a/M", "d/M", "b/M", "e/M"), "a/M");
        same("back where it was", AppOrder.list("a/M", "d/M", "b/M", "c/M", "e/M"), AppOrder.sort(here, m));
        // an update gave c's start screen another name
        same("known by its package", AppOrder.list("d/M", "b/M", "c/New", "e/M", "a/M"), AppOrder.sort(AppOrder.list("a/M", "b/M", "c/New", "d/M", "e/M"), l));
        // two start screens of one package stay two
        List<String> twins = AppOrder.list("x/One", "x/Two", "y/M");
        String t = AppOrder.dropped(twins, "", AppOrder.list("x/Two", "x/One", "y/M"), "x/Two");
        same("two of one package", AppOrder.list("x/Two", "x/One", "y/M"), AppOrder.sort(twins, t));
        // b is hidden: it is not on the page, but it keeps its neighbor
        String h = AppOrder.dropped(here, "", AppOrder.list("e/M", "a/M", "c/M", "d/M"), "e/M");
        same("a hidden one stays with its neighbors", AppOrder.list("e/M", "a/M", "b/M", "c/M", "d/M"), AppOrder.sort(here, h));
        same("only one app", "a/M\n", AppOrder.dropped(AppOrder.list("a/M"), "", AppOrder.list("a/M"), "a/M"));
        same("not on the page: nothing changes", here, AppOrder.sort(here, AppOrder.dropped(here, "", here, "z/M")));
        // whatever is dragged where, the page looks afterwards as he left it, and no app gets lost or doubled
        Random r = new Random(5);
        List<String> page = new ArrayList<String>(here);
        String keep = "";
        boolean ok = true;
        for (int i = 0; i < 300; i++) {
            String app = page.remove(r.nextInt(page.size()));
            page.add(r.nextInt(page.size() + 1), app);
            keep = AppOrder.dropped(here, keep, page, app);
            ok &= AppOrder.sort(here, keep).equals(page);
        }
        check("300 times dragged", ok);
        StringBuilder junk = new StringBuilder();
        for (int i = 0; i < 3000; i++) junk.append("gone").append(i).append("/M\n");
        String cut = AppOrder.dropped(here, junk.toString(), here, "a/M");
        check("the list does not grow forever", cut.length() <= 18000 && cut.length() > 17000 && AppOrder.sort(here, cut).size() == 5);

        // a file from somewhere else: as long as it likes, and 300 apps on the radio
        List<String> lots = new ArrayList<String>();
        for (int i = 0; i < 300; i++) lots.add(String.format("app%03d/M", i));
        StringBuilder huge = new StringBuilder("app299/M\n");
        for (int i = 0; i < 400000; i++) huge.append("g").append(i % 200000).append("/M\n");
        huge.append("app298/M\n");
        long from = worked();
        List<String> sorted = AppOrder.sort(lots, huge.toString());
        long ms = (worked() - from) / 1000000L;
        check("an endless list is read in a moment, and only its beginning: " + ms + " ms", ms < 500 && sorted.size() == 300 && sorted.get(0).equals("app299/M") && sorted.get(1).equals("app000/M"));
        same("a list without an end of line", lots, AppOrder.sort(lots, new String(new char[30000]).replace('\0', 'x')));
    }

    private static void myGauges() {
        same("as it comes", "oil,cool,intake,batt,side,fuel", MyGauges.save(MyGauges.picks(null)));
        same("his own", "rpm,speed,oil,fuel,range,life", MyGauges.save(MyGauges.picks("rpm,speed,oil,fuel,range,life")));
        for (String junk : new String[]{"", ",,,", "oil", "oil,oil,oil,oil,oil,oil", "nonsense,rpm", "a,b,c,d,e,f,g,h", "outside,side,batt,intake,cool,oil,rpm"}) {
            MyGauges.What[] p = MyGauges.picks(junk);
            check("six places, none twice: " + junk, p.length == 6 && new java.util.HashSet<MyGauges.What>(Arrays.asList(p)).size() == 6 && !Arrays.asList(p).contains(null));
        }
        same("what is good in a damaged setting stays where it was", MyGauges.What.RPM, MyGauges.picks("nonsense,rpm")[1]);
        MyGauges.What[] p = MyGauges.picks(null);
        MyGauges.put(p, 0, MyGauges.What.RPM);
        same("a new value takes the place", "rpm,cool,intake,batt,side,fuel", MyGauges.save(p));
        MyGauges.put(p, 0, MyGauges.What.SIDE);
        same("one that is on the page changes places", "side,cool,intake,batt,rpm,fuel", MyGauges.save(p));
        MyGauges.put(p, 2, MyGauges.What.INTAKE);
        same("onto itself", "side,cool,intake,batt,rpm,fuel", MyGauges.save(p));
        same("4 or 6", Arrays.asList(4, 6, 6, 6), Arrays.asList(MyGauges.count(4), MyGauges.count(6), MyGauges.count(0), MyGauges.count(99)));
        Units.metric = false;
        same("nothing said yet", "--", MyGauges.What.OIL.face(Float.NaN));
        same("rpm in thousands", "2.2 X 1000", MyGauges.What.RPM.face(2150.4f) + " " + MyGauges.What.RPM.faceUnit());
        same("battery", "14.1 V", MyGauges.What.BATTERY.face(14.08f) + " " + MyGauges.What.BATTERY.faceUnit());
        same("side g is the same to both sides", "0.42", MyGauges.What.SIDE.face(-0.42f));
        same("no minus zero", "0", MyGauges.What.OUTSIDE.face(-0.3f));
        same("below zero", "-4 °F", MyGauges.What.OUTSIDE.face(-4f) + " " + MyGauges.What.OUTSIDE.faceUnit());
        // six gauges stand close together: no number may be longer than four signs
        for (MyGauges.What w : MyGauges.What.values()) for (boolean m : new boolean[]{false, true}) {
            Units.metric = m;
            for (float v : new float[]{w.lo, (w.lo + w.hi) / 2, w.hi, w.hi * 1.15f}) check(w.label + " " + w.face(v) + " fits", w.face(v).replace(".", "").length() <= 3);
        }
        same("Celsius", "91 °C", MyGauges.What.COOLANT.face(196f) + " " + MyGauges.What.COOLANT.faceUnit());
        same("kilometers", "341 KM", MyGauges.What.RANGE.face(212f) + " " + MyGauges.What.RANGE.faceUnit());
        Units.metric = false;
    }

    /** volts, then for how many seconds the car says it, once a second */
    static void volts(Rig r, double v, int seconds, int rpm) {
        for (int i = 0; i < seconds; i++) {
            SystemClock.now += 1000;
            if (rpm >= 0) Rig.car.frame(f("88 1B 10 10 " + Signals.hex(rpm * 4 >> 8) + " " + Signals.hex(rpm * 4 & 255)), SystemClock.now);
            int w = (int) Math.round(v * 100);
            Rig.car.frame(f("C8 73 40 08 " + Signals.hex(w >> 8) + " " + Signals.hex(w & 255)), SystemClock.now);
        }
    }

    static int said(Rig r, boolean on) {
        return count(r.events, "warning BATTERY LOW " + on);
    }

    private static void battery() {
        Rig r = new Rig(false);
        volts(r, 12.4, 5, -1);
        volts(r, 11.0, 60, -1);
        same("11.0 is not under 11", 0, said(r, true));
        volts(r, 10.9, 8, -1);
        same("not yet", 0, said(r, true));
        volts(r, 11.2, 3, -1);
        volts(r, 10.9, 9, -1);
        same("it has to stay low", 0, said(r, true));
        volts(r, 10.8, 5, -1);
        same("low for ten seconds", 1, said(r, true));
        volts(r, 10.5, 60, -1);
        same("said once", 1, said(r, true));
        volts(r, 11.2, 30, -1);
        same("it does not flicker around the limit", 0, said(r, false));
        volts(r, 12.0, 1, -1);
        same("good again", 1, said(r, false));
        // a long, tired start: the starter turns for eight seconds
        r = new Rig(false);
        volts(r, 12.1, 5, 0);
        volts(r, 9.6, 8, 180);
        volts(r, 14.4, 20, 900);
        same("no alarm while cranking", 0, said(r, true));
        same("lowest while starting", 9.6, Rig.car.startVolts);
        // the driver sees a start that was heard from its beginning, and only that
        volts(r, 9.0, 5, 900);
        same("what comes long after it does not count", 9.6, Rig.car.startVolts);
        r = new Rig(false);
        volts(r, 14.2, 20, 800);
        check("the engine ran already: that is no start", Double.isNaN(Rig.car.startVolts));
        // it turns but does not catch, and the battery stays down
        r = new Rig(false);
        volts(r, 11.9, 5, 0);
        volts(r, 9.2, 9, 150);
        volts(r, 10.2, 5, 0);
        same("not in the first seconds after it turned", 0, said(r, true));
        volts(r, 10.2, 15, 0);
        same("but then", 1, said(r, true));
        Rig.car.quiet();
        same("the key is off: taken down, not good again", 0, said(r, false));
        check("dropped", r.events.contains("dropped BATTERY LOW"));
        volts(r, 12.3, 30, 0);
        same("the low value from before the key-off is forgotten", 1, said(r, true));
        // engine runs, the alternator is gone
        r = new Rig(false);
        volts(r, 14.2, 20, 800);
        volts(r, 10.7, 30, 800);
        same("with the engine running too", 1, said(r, true));
        // one damaged reading
        r = new Rig(false);
        volts(r, 2.0, 1, 800);
        for (int i = 0; i < 40; i++) {
            SystemClock.now += 1000;
            Rig.car.frame(f("08 FF 60 03"), SystemClock.now);
        }
        same("one reading is not enough", 0, said(r, true));
    }

    private static void reportLines() {
        String at = "2026-12-24 10:%02d:%02d.000  ";
        ReportLines r = new ReportLines();
        r.add(String.format(at, 0, 0) + "launcher: started, version 2.1.0");
        r.add(String.format(at, 0, 1) + "PROBLEM setup: not confirmed after 1 try (first start)");
        r.add(String.format(at, 0, 2) + "setup: Permissions: not done, the radio's helper did not answer");
        // half an hour at the brightness slider, then a long drive
        for (int i = 0; i < 1500; i++) r.add(String.format(at, 1 + i / 60 % 50, i % 60) + "dim: screen " + i % 255 + " (Night brightness)");
        for (int i = 0; i < 400; i++) r.add(String.format(at, 51, i % 60) + "car: message " + i);
        List<String> l = r.pick();
        same("as many as before", ReportLines.MOST, l.size());
        check("the start and the setup lines are still there", l.get(0).contains("launcher: started") && l.get(1).contains("not confirmed after 1 try") && l.get(2).contains("Permissions: not done"));
        int dim = 0;
        for (String s : l) if (s.contains("  dim:")) dim++;
        same("a few brightness lines, not all of them", ReportLines.CHATTY, dim);
        check("the latest line is the last", l.get(l.size() - 1).endsWith("car: message 399"));
        List<String> sorted = new ArrayList<String>();
        for (String s : l) if (s.contains("car: message")) sorted.add(s);
        check("the others are the latest ones, in their order", sorted.get(0).endsWith("message " + (400 - sorted.size())));
        // many tries at the set up
        r = new ReportLines();
        for (int i = 0; i < 300; i++) r.add(String.format(at, 0, i % 60) + "setup: try " + i);
        for (int i = 0; i < 300; i++) r.add(String.format(at, 1, i % 60) + "box: " + i);
        l = r.pick();
        check("setup does not push out the rest either", l.size() == ReportLines.MOST && l.get(0).endsWith("try 240") && l.get(l.size() - 1).endsWith("box: 299"));
        r = new ReportLines();
        r.add("nothing with a time");
        same("a short log goes out whole", 1, r.pick().size());
        check("only lines that may be sent", Scrub.may(String.format(at, 0, 0) + "helper: answers") && !Scrub.may(String.format(at, 0, 0) + "phone: Mom called")
                && !Scrub.may("no time: car: x") && Scrub.may(String.format(at, 0, 0) + "PROBLEM allow: no"));
    }

    /** GM, 2006 CTS-V, engine oil pressure, minimum, hot: 6 psi at 1,000 rpm, 18 at 2,000, 24 at 4,000. */
    private static void oilMinimum() {
        float[][] gm = {{1000, 6}, {2000, 18}, {4000, 24}, {1500, 12}, {3000, 21}, {700, 6}, {6500, 24}};
        for (float[] p : gm) check("GM minimum at " + p[0], Math.abs(OilWatch.shown(p[0]) - p[1]) < 0.001f && OilWatch.shown(p[0]) == OilWatch.least(p[0]));
        check("no mark with the engine off", Float.isNaN(OilWatch.shown(Float.NaN)) && Float.isNaN(OilWatch.shown(0f)) && Float.isNaN(OilWatch.shown(399f)));
        // the alarm itself: five seconds after the start, a second long, once a minute
        Rig r = new Rig(false);
        r.run(8000, true);
        int before = count(r.device.onBus, Sender.CHIME);
        for (int i = 0; i < 1200; i++) {
            OilWatch.look(10, 2000);
            r.run(100, true);
        }
        same("the chime as it always was", 2, count(r.device.onBus, Sender.CHIME) - before);
        OilWatch.reset();
        for (int i = 0; i < 300; i++) {
            OilWatch.look(18, 2000);
            r.run(100, true);
        }
        same("no chime at the minimum itself", 2, count(r.device.onBus, Sender.CHIME) - before);
        OilWatch.reset();
    }

    private static String order(String s) {
        return Brakes.save(Brakes.order(Brakes.read(s)));
    }

    private static String[][] codeFile(String name) throws Exception {
        List<String[]> l = new ArrayList<String[]>();
        for (String s : new String(java.nio.file.Files.readAllBytes(new File(System.getProperty("assets"), name).toPath()), "UTF-8").split("\r?\n"))
            if (!s.isEmpty() && s.charAt(0) != '#') l.add(s.split("\t", -1));
        return l.toArray(new String[0][]);
    }

    /** The two lists of codes, and that GM's words always win. */
    private static void codeBook() throws Exception {
        String[][] gm = codeFile(CodeBook.GM), general = codeFile(CodeBook.GENERAL);
        java.util.HashSet<String> all = new java.util.HashSet<String>();
        String before = "";
        for (String[] p : gm) {
            check(p[0] + " is complete", p.length == 4 && p[0].matches("[PCBU][0-3][0-9A-F]{3}") && p[1].length() > 5 && p[2].length() > 3 && p[3].length() > 10);
            check(p[0] + " once, and in order", all.add(p[0]) && p[0].compareTo(before) > 0);
            // the letters of the row and of the lines under it
            check(p[0] + " fits: " + p[2] + ", " + p[3], p[2].length() <= 52 && p[3].length() <= 170 && p[1].length() <= 130);
            String words = p[1] + p[2] + p[3];
            check(p[0] + " can be read: " + words, words.matches("[ -~\u00b0]+") && !words.contains("  ") && p[3].endsWith(".") && !p[2].endsWith("."));
            before = p[0];
        }
        check("GM's list: " + gm.length, gm.length >= 700);
        for (String[] p : general) {
            check(p[0] + " of the general list", p.length == 2 && p[0].matches("P0[0-9A-F]{3}") && p[1].matches("[ -~]{4,150}"));
            check(p[0] + " is not one of GM's, and there once", all.add(p[0]));
        }
        check("the general list: " + general.length, general.length > 1000);
        long size = 0;
        for (String n : new String[]{CodeBook.GM, CodeBook.GENERAL}) size += new File(System.getProperty("assets"), n).length();
        check("small: " + size, size < 220000);
        same("both are read", gm.length + general.length, CodeBook.codes().size());
        // every line of both files, word for word, whatever stands before and after it
        for (String[][] list : new String[][][]{gm, general}) for (String[] p : list) {
            CodeBook.Entry e = CodeBook.of(p[0]);
            check(p[0] + " as it stands in the file", e != null && e.general == (list == general) && e.name.equals(p[1]) && e.part.equals(p.length > 2 ? p[2] : "") && e.means.equals(p.length > 3 ? p[3] : ""));
        }
        for (String no : new String[]{null, "", "P01", "P01000", "p0100", "P0 00", "\u0420" + "0100", "ZZZZZ", "00000"}) check("no code: " + no, CodeBook.of(no) == null);
        // the free list has the left front wheel on the right
        same("C0035 is the left front wheel", "Left front wheel speed sensor", CodeBook.title("C0035"));
        same("GM's name", "Left Front Wheel Speed Sensor Circuit", CodeBook.name("C0035"));
        same("the yaw rate sensor", "Yaw rate sensor / Yaw Rate Circuit", CodeBook.title("C0196") + " / " + CodeBook.name("C0196"));
        for (String c : new String[]{"C0196", "C0121", "P0833", "P0327", "P0332", "C0461", "C0750", "U1000", "B1000", "P0301"}) check(c + " comes from GM", CodeBook.known(c) && !CodeBook.of(c).general);
        // a book where both have the same code
        CodeBook.Shelf real = CodeBook.shelf;
        CodeBook.shelve(n -> new java.io.ByteArrayInputStream((n.equals(CodeBook.GM) ? "# GM\nP0100\tGM's name\tThe part\tWhat it means.\n" : "P0100\tother words\nP0110\tonly here\nnonsense\n\n").getBytes()));
        same("GM beats the general list", "The part, What it means., GM's name", CodeBook.title("P0100") + ", " + CodeBook.means("P0100") + ", " + CodeBook.name("P0100"));
        same("only the general list has it: it says so", "only here / General description, not from GM.", CodeBook.title("P0110") + " / " + CodeBook.means("P0110"));
        // without GM's list the general one does not pretend to be it, and a file may end in the middle of a line
        CodeBook.shelve(n -> {
            if (n.equals(CodeBook.GM)) throw new java.io.IOException("gone");
            return new java.io.ByteArrayInputStream("P0100\tother words\r\nP0110\tonly here".getBytes());
        });
        same("the general list alone", "other words, General description, not from GM., only here", CodeBook.name("P0100") + ", " + CodeBook.means("P0100") + ", " + CodeBook.name("P0110"));
        CodeBook.shelve(n -> { throw new java.io.IOException("gone"); });
        same("no list at all: no words, and nothing breaks", CodeBook.NO_WORDS, CodeBook.title("P0100"));
        CodeBook.shelve(real);
        same("a code nobody describes says so", CodeBook.NO_WORDS + "//" + CodeBook.NO_WORDS, CodeBook.title("C0999") + "/" + CodeBook.means("C0999") + "/" + Codes.describe("C0999"));
        // GM has a page for these, but no words for what they mean
        for (String c : new String[]{"C0039", "C0222"}) check(c + ": nothing is made up", !CodeBook.known(c));
    }

    private static void brakes() {
        same("what is there now comes first", "C0121+ C0045-", order("C0045- C0121+"));
        same("a code that only points at another one comes after it", "C0121+ C0281+ C0045- C0561-", order("C0281+ C0561- C0045- C0121+"));
        same("kept and read again", "C0196+ C0035-", Brakes.save(Brakes.read("C0196+ C0035-")));
        same("nothing stored is an answer too", 0, Brakes.read(Brakes.save(new ArrayList<Brakes.Code>())).size());
        check("never asked", Brakes.read(null) == null && Brakes.read("") == null);
        for (String no : new String[]{"C01 C0035+ nonsense C0040", "C0035", "C0035+ ", " ", "C0035+ C00", "nonsense", "None", "none ", "C0035+  C0045-", "C4035+"})
            check("a damaged setting is no answer, and above all not \"no codes\": " + no, Brakes.read(no) == null);
        // what the brake computer answers: the code's two bytes, then 02 for "there now", 10 for "from before"
        Rig q = new Rig(false);
        q.run(8000, true);
        check("asked like a Tech 2 does", Codes.readAll() && Codes.reading);
        q.run(300, true);
        same("once on the bus", 1, count(q.device.onBus, Codes.READ_ALL));
        for (String s : new String[]{"6C F1 28 59 41 96 02", "6C F1 28 59 40 35 10", "6C F1 28 59 00 00 1A", "6C F1 10 59 03 27 10", "6C F1 10 59 00 00 1A"}) Codes.heard(s);
        q.run(3500, true);
        same("the brake computer's own codes", Arrays.asList("C0196", "C0035"), Codes.found.get(Brakes.MODULE));
        check("one now, one from before", Codes.current(Brakes.MODULE, "C0196") && !Codes.current(Brakes.MODULE, "C0035"));
        same("the engine's are described too", "Knock Sensor (KS) Circuit Low Voltage Bank 1", Codes.describe("P0327"));
        check("no words, no guess", !Codes.known("C0999"));
        // the ABS lamp: 28 = the brake computer, A0 on, 20 off
        Rig r = new Rig(false);
        Rig.car.frame(f("28 FF 40 06 07 0A 0A"), SystemClock.now);
        Rig.car.frame(f("8A EA 28 A0 95 00"), SystemClock.now);
        SystemClock.now += 1600;
        Rig.car.frame(f("8A EA 28 20 95 00"), SystemClock.now);
        SystemClock.now += 20000;
        Rig.car.frame(f("08 FF 60 03"), SystemClock.now);
        check("a second at the key-on is not a fault", !r.events.toString().contains("SERVICE ABS"));
        Rig.car.frame(f("8A EA 28 A0 95 00"), SystemClock.now);
        for (int i = 0; i < 6; i++) {
            SystemClock.now += 1000;
            Rig.car.frame(f("08 FF 60 03"), SystemClock.now);
        }
        same("it stays on", 1, count(r.events, "warning SERVICE ABS true"));
        Rig.car.frame(f("8A EA 28 20 95 00"), SystemClock.now);
        same("and out", 1, count(r.events, "warning SERVICE ABS false"));
        Rig.car.frame(f("8A EA 28 A0 95 00"), SystemClock.now);
        Rig.car.frame(f("28 FF 40 06 06 08 0A"), SystemClock.now);
        SystemClock.now += 20000;
        Rig.car.frame(f("08 FF 60 03"), SystemClock.now);
        same("not with the key off", 1, count(r.events, "warning SERVICE ABS true"));
    }

    /** The lights as messages, the drum machine, and everything that must never happen on the car's network. */
    private static void lightShow() {
        same("one message for all of them", "6C 40 F1 AE 01 1A 1A A0 A0 00 00", LightShow.dash(LightShow.ALL));
        same("none", "6C 40 F1 AE 01 1A 00 A0 00 00 00", LightShow.dash(0));
        for (int l = 0; l < 64; l++) check("on the list " + l, LightShow.isShow(LightShow.dash(l)) && LightShow.isShow(LightShow.rear(l)));
        for (String no : new String[]{"6C 40 F1 AE 01 01 01 00 00 00 00", "6C 40 F1 AE 01 00 00 40 40 00 00", "6C 40 F1 AE 01 1A 00 E0 40 00 00", "6C 42 F1 AE 01 04 04 00 00 00 00",
                "6C 28 F1 AE 01 01 01 00 00 00 00", "6C 40 F1 3B 80 FF FF 01 0E 93 00", null})
            check("never in a show: " + no, !LightShow.isShow(no));
        int used = LightShow.GLOW;
        for (LightShow.Row r : LightShow.TABLE) used |= r.first | r.second;
        same("the table names only our lights", 0, used & ~LightShow.ALL);
        drumMachine();
        LightShow.Beat quiet = new LightShow.Beat();
        int on = 0;
        for (double t = 0; t < 5; t += 0.02) on = quiet.hear(t, 0, 0, 0);
        same("no music, no lights", 0, on);
        ear();
        showOnTheCar(false);
        showOnTheCar(true);
        showRates();
    }

    /** a kick on every beat, a snare on every second, a hat on every half; and the lights that come of it */
    private static void drumMachine() {
        for (int bpm : new int[]{70, 100, 128, 150}) {
            for (double loud : new double[]{0.02, 1, 40}) {
                for (double step : new double[]{0.02, 0.05}) {
                    LightShow.Beat b = new LightShow.Beat();
                    java.util.Random r = new java.util.Random(4);
                    double beat = 60.0 / bpm, end = 30, shortest = 9;
                    double[] since = {-1, -1, -1, -1, -1, -1};
                    int caught = 0, kicks = 0, extra = 0, was = 0, hits = 0;
                    java.util.HashSet<Long> done = new java.util.HashSet<Long>();
                    for (double t = 0; t < end; t += step) {
                        double k = t % beat, s = (t + beat) % (2 * beat), h = t % (beat / 2);
                        double low = loud * (0.25 + 0.05 * r.nextDouble() + Math.exp(-k / 0.08)), mid = loud * (0.3 + 0.08 * r.nextDouble() + 0.9 * Math.exp(-s / 0.06)),
                                high = loud * (0.2 + 0.05 * r.nextDouble() + 0.6 * Math.exp(-h / 0.03));
                        int on = b.hear(t, low, mid, high);
                        if (b.hits > hits && t > 3) {
                            if (k < 0.11) done.add(Math.round((t - k) / beat));
                            else extra++;
                        }
                        hits = b.hits;
                        for (int i = 0; i < 6; i++) {
                            if (((on ^ was) >> i & 1) == 0) continue;
                            if (since[i] >= 0) shortest = Math.min(shortest, t - since[i]);
                            since[i] = t;
                        }
                        was = on;
                    }
                    for (double t = 0; t < end; t += beat) if (t > 3) kicks++;
                    caught = done.size();
                    String what = bpm + " a minute, loudness " + loud + ", every " + step + " s: ";
                    check(what + caught + " of " + kicks + " kicks, " + extra + " wrong", caught >= kicks * 0.93 && extra <= kicks * 0.05);
                    check(what + "every light at least a tenth of a second on or off, " + shortest, shortest > 0.099);
                }
            }
        }
    }

    /** a deep, a middle and a high tone, and silence, as Android hands them out */
    private static void ear() {
        LightShow.Ear e = new LightShow.Ear(1024, 44100);
        double[] tone = {80, 800, 6000};
        for (int i = 0; i < 3; i++) {
            byte[] w = new byte[1024];
            for (int k = 0; k < 1024; k++) w[k] = (byte) (128 + (int) Math.round(60 * Math.sin(2 * Math.PI * tone[i] * k / 44100)));
            double[] p = e.hear(w);
            check("a tone of " + tone[i] + " is heard where it belongs", p[i] > 5 * p[(i + 1) % 3] && p[i] > 5 * p[(i + 2) % 3]);
        }
        byte[] still = new byte[1024];
        java.util.Arrays.fill(still, (byte) 128);
        same("silence", 0.0, e.hear(still)[0]);
        still[5] = (byte) 129;
        same("the last bit is not music", 0.0, e.hear(still)[0]);
    }

    static void ends(String when, Rig r, int from) {
        java.util.List<String> after = r.device.onBus.subList(from, r.device.onBus.size());
        int d = after.lastIndexOf(LightShow.DASH_END), b = after.lastIndexOf(LightShow.REAR_END);
        check(when + ": both modules get their lights back", d >= 0 && b >= 0);
        for (int i = 0; i < after.size(); i++) if (LightShow.isShow(after.get(i)) && !LightShow.isEnd(after.get(i))) check(when + ": nothing of the show after the end", i < d && i < b);
        check(when + ": the launcher knows that it is over", !Sender.showUnfinished());
    }

    static Rig ready(boolean tool) {
        Car.moves = false;
        Rig r = new Rig(tool);
        r.device.answers.put(LightShow.DASH_END, "6C F1 40 EE 01 E1");
        r.device.answers.put(LightShow.REAR_END, "6C F1 42 EE 01 E1");
        for (int l = 0; l < 64; l++) {
            r.device.answers.put(LightShow.dash(l), "6C F1 40 EE 01 E1");
            r.device.answers.put(LightShow.rear(l), "6C F1 42 EE 01 E1");
        }
        r.run(26000, true);
        return r;
    }

    private static void showOnTheCar(boolean tool) {
        String w = tool ? "light show, cable: " : "light show, box: ";
        Rig r = ready(tool);
        check(w + "it may begin, " + Sender.showNot(), Sender.showNot() == null);
        int before = r.device.onBus.size();
        Sender.show(LightShow.ALL);
        r.run(500, true);
        same(w + "no light before somebody taps Start", 0L, r.device.onBus.subList(before, r.device.onBus.size()).stream().filter(LightShow::isShow).count());
        check(w + "start", Sender.showStart());
        java.util.Random rnd = new java.util.Random(1);
        for (int i = 0; i < 100; i++) {
            Sender.show(rnd.nextInt(64));
            r.run(100, true);
        }
        Sender.show(LightShow.PARK | LightShow.HIGH);
        r.run(800, true);
        java.util.List<String> bus = r.device.onBus;
        String lastDash = null;
        for (String f : bus) if (f.startsWith("6C 40 F1 AE")) lastDash = f;
        same(w + "what the car has is the newest wish", LightShow.dash(LightShow.PARK | LightShow.HIGH), lastDash);
        for (String f : bus) if (f.contains(" F1 AE ")) check(w + "only what is on the list: " + f, LightShow.isShow(f));
        int at = bus.size();
        Sender.showEnd("");
        r.run(1500, true);
        ends(w + "Stop", r, at);
        Sender.show(LightShow.ALL);
        at = bus.size();
        r.run(2000, true);
        same(w + "nothing goes out after Stop", 0L, bus.subList(at, bus.size()).stream().filter(LightShow::isShow).count());

        // the car begins to move
        check(w + "again", Sender.showStart());
        r.run(500, true);
        at = bus.size();
        Car.moves = true;
        r.run(1500, true);
        ends(w + "the car moves", r, at);
        same(w + "and it says why", "the car moves", Sender.showOver);
        check(w + "not while it moves", !Sender.showStart());
        same(w + "in words", Same.PARKED, Sender.showNot());
        Car.moves = false;

        // one of the last messages does not get through
        check(w + "a third time", Sender.showStart());
        r.run(500, true);
        at = bus.size();
        if (tool) ((Rig.Tool) r.device).luck.add("BUS BUSY");
        else ((Rig.Box) r.device).luck.add("busy");
        Sender.showEnd("");
        r.run(3000, true);
        ends(w + "the end is said until it is heard", r, at);

        // the car goes to sleep in the middle: told once more at the next key-on
        check(w + "a fourth time", Sender.showStart());
        r.run(500, true);
        r.device.deaf = true;
        r.run(5000, false);
        if (!tool) ((Rig.Box) r.device).say("# bus quiet");
        r.run(500, false);
        r.device.deaf = false;
        check(w + "a sleeping car ends it", !Sender.showing());
        at = bus.size();
        r.run(12000, true);
        ends(w + "the next key-on", r, at);

        // a fault of the adapter
        check(w + "a fifth time", Sender.showStart());
        r.run(500, true);
        if (tool) ((Rig.Tool) r.device).luck.add("BUS ERROR");
        else ((Rig.Box) r.device).luck.add("changed");
        Sender.show(LightShow.ALL);
        r.run(600, true);
        check(w + "a fault ends it", !Sender.showing());
        at = bus.size();
        r.run(30000, true);
        ends(w + "after a fault", r, at);

        // Sending to the car is switched off
        Sender.allow(false);
        check(w + "not with sending switched off", !Sender.showStart());
        Sender.allow(true);

        // the launcher was killed in the middle of one: the next one gives the car its lights back
        Rig n = ready(tool);
        same(w + "a fresh start owes nothing", 0L, n.device.onBus.stream().filter(LightShow::isShow).count());
        Car.moves = false;
        Rig k = new Rig(tool);
        k.device.answers.putAll(n.device.answers);
        Sender.showOwed();
        k.run(12000, true);
        ends(w + "after a crash", k, 0);
    }

    /** How many messages a second get through, with the times each adapter needs, and how old the newest one is by then. */
    private static void showRates() {
        for (int kind = 0; kind < 3; kind++) {
            Rig r = ready(kind > 0);
            if (kind == 0) ((Rig.Box) r.device).takes = 30;
            else {
                ((Rig.Tool) r.device).stopMs = kind == 1 ? 10 : 30;
                ((Rig.Tool) r.device).sendMs = kind == 1 ? 35 : 60;
            }
            Sender.showStart();
            r.run(1000, true);
            int from = r.device.onBus.size();
            long worst = 0, sum = 0;
            int n = 0;
            for (int i = 0; i < 40; i++) {
                int l = LightShow.PARK | (i % 2 == 0 ? LightShow.HIGH : 0);
                Sender.show(l);
                int at = r.device.onBus.size();
                long t = 0;
                for (; t < 400 && !r.device.onBus.subList(at, r.device.onBus.size()).contains(LightShow.dash(l)); t += 10) r.run(10, t % 100 == 0);
                worst = Math.max(worst, t);
                sum += t;
                n++;
                r.run(Math.max(10, 250 - t), true);
            }
            String who = kind == 0 ? "box" : kind == 1 ? "cable" : "slow cable";
            System.out.println("light show, " + who + ": a change is on the wire after " + sum / n + " ms, at worst " + worst + " ms");
            check(who + ": a change is on the wire within 200 ms, at worst " + worst, worst <= 200);
            // the busiest music there can be: a light changes ten times a second
            int there = 0;
            sum = 0;
            for (int i = 0; i < 50; i++) {
                int l = i % 2 == 0 ? LightShow.HIGH : LightShow.FOG, at = r.device.onBus.size();
                Sender.show(l);
                boolean out = false;
                for (long t = 0; t < 100; t += 10) {
                    r.run(10, t == 0);
                    if (out || !r.device.onBus.subList(at, r.device.onBus.size()).contains(LightShow.dash(l))) continue;
                    out = true;
                    there++;
                    sum += t + 10;
                }
            }
            System.out.println("light show, " + who + ": of 50 changes a tenth of a second apart " + there + " got through, after " + sum / Math.max(1, there) + " ms");
            Sender.showEnd("");
            r.run(1500, true);
        }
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
        check("no answer: nobody knows what it has", CarMenu.has[CarMenu.DELAYED] == CarMenu.LOST && !CarMenu.saving() && CarMenu.status.contains("Reading it again"));
        check("so it is asked again", r.device.onBus.subList(before, r.device.onBus.size()).contains("C9 C4 80 33"));
        CarMenu.set(CarMenu.DELAYED, 0);
        check("and can't be changed before it has answered", !CarMenu.saving());
        CarMenu.heard("A8 C5 42 B3");
        same("then it is there again", 1, CarMenu.has[CarMenu.DELAYED]);
        // one gets no answer at all, and he goes on with another one: what is said then is about that one
        CarMenu.set(CarMenu.DELAYED, 0);
        r.run(5000, true);
        check("no answer again", CarMenu.has[CarMenu.DELAYED] == CarMenu.LOST);
        CarMenu.set(CarMenu.HORN, 0);
        CarMenu.heard("A8 97 40 31 00");
        r.run(4000, true);
        same("saved, and it stays that", "Saved in the car.", CarMenu.status);
        CarMenu.heard("A8 C5 42 B3");
        CarMenu.set(CarMenu.DELAYED, 0);
        r.run(9000, true);
        check("without another one it is said: " + CarMenu.status, CarMenu.status.startsWith("The car has not said what that setting is now."));
        CarMenu.heard("A8 C5 42 B3");
        CarMenu.heard("A8 97 40 31 80");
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
        same("how the light show went", t + "light show: off, the car moves", Scrub.line(t + "light show: off, the car moves"));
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
        same("a phone number with words after it", "call ... please", Scrub.text("call 202-555-0123 please"));
        same("no phone number", "call (...", Scrub.text("call (202) 555-0123 4"));
        same("what the car says stays", "send: A8 DA 80 33 70", Scrub.text("send: A8 DA 80 33 70"));
        same("the seat's bytes stay too", "car menu: saved, AA C9 A6 31 22 80", Scrub.text("car menu: saved, AA C9 A6 31 22 80"));
        same("a number after a number goes", "at ...", Scrub.text("at 12 202-555-0123"));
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
        for (String s : r.device.onBus) if (s.equals(Sender.HEADLAMPS)) n++;
        // and the one of the start
        check("at most 40 questions in a minute, had " + n, n <= 41);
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
        check("he tries once more", Sender.tech("6C 28 F1 14"));
        r.run(1500, true);
        check("and that one goes out", r.device.onBus.subList(before, r.device.onBus.size()).contains("6C 28 F1 14"));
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
        List<String> more = tool.onBus.subList(before, tool.onBus.size());
        check("scan tool: with nothing to say it only listens, and asks for the traction mode every 30 s: " + more, more.size() <= 2 && more.stream().allMatch(Rig.Device.MODE::equals));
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
            int low = said(r, true);
            int abs = count(r.events, "warning SERVICE ABS true"), stab = count(r.events, "warning SERVICE STABILITY SYS true");
            if (abs + stab > 0) System.out.println("  " + file.getName() + ": SERVICE ABS " + abs + ", SERVICE STABILITY SYS " + stab);
            if (low > 0) System.out.println("  " + file.getName() + ": battery low " + low + " time(s)");
            check(file.getName() + ": battery " + c.volts, Double.isNaN(c.volts) || (c.volts > 8 && c.volts < 16.5));
            check(file.getName() + ": outside " + c.outsideC(), Double.isNaN(c.outsideC()) || (c.outsideC() > -30 && c.outsideC() < 60));
        }
        System.out.println("  " + frames + " recorded frames played, " + out + " frames sent in answer, all of them on the lists");
        // the same drives with the cable alone, which leaves the body network for the engine ten times a second
        limits("rpm ten times a second", DriveTests.all(files, DriveTests.RPM, 100));
        // and once more with a shift light at 6,200, for which it stays there for up to four seconds
        ClimbTests.drives(java.util.Arrays.asList(files));
        DriveTests.shift = 6200;
        DriveTests.Sum s = DriveTests.all(files, new String[]{"10 221470", "10 220005"}, 1000);
        DriveTests.shift = 0;
        limits("a shift light", s);
        System.out.println("  " + s.near());
        // the longest is one moment of one drive: back from the engine it looks at the headlamps and the trunk, and the engine is on its way up again.
        // Over 15 different moments for the first question 232 to 266 ms, and 232 to 264 before the second looks had a pause between them
        check("rpm near the shift point: " + s.near(), s.fastValues * 1000 >= 30 * s.fast && s.gapMost <= 270 && (s.lanes >= 30 || files.length < 20));
    }

    private static void limits(String what, DriveTests.Sum s) {
        System.out.println("  the drives with " + what + ", cable alone: " + s);
        check("nothing broke: " + s.bad, s.bad.isEmpty());
        // the longest is a suggestion that ended 1.4 s ago, and is asked for every two seconds
        check("no warning that the car does not have: " + s.wrong, s.wrong.values().stream().allMatch(ms -> ms <= 2500));
        check("the key was never off without a word: " + s.keysMissed, s.keysMissed.isEmpty() && s.keys > 0);
        check("it stands when the car stands: " + s.stuckMost, s.stuckMost <= 5000 && s.stops > 0);
        // while the cable is with the engine for the shift light nobody hears that it begins to roll
        if (s.lanes > 0) check("a car that moves is not taken for one that stands: " + s.falseMost, s.falseMost <= Lane.MOST_MS);
        // the cable of the tests is as deaf as the real one while it waits for the doors and the trunk: 1032 ms before it listened in between
        else check("a car that moves is not taken for one that stands: " + s.falseMost, s.falseMost <= 1000);
        check("doors and trunk: " + s.doorMost, s.doorMost <= 4500 && s.doors > 0);
    }
}
