package ctsv.dash;

import static ctsv.dash.Tests.check;
import static ctsv.dash.Tests.same;

import android.os.Handler;
import android.os.SystemClock;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.function.BooleanSupplier;

import ctsv.notify.Handset;

/**
 * The line between the radio and the phone app, with the real code of both on it and a real connection between them, and a car
 * that answers like the one on the driveway. Time is simulated for the car and for both apps; only the network takes its own.
 */
final class PhoneTests {
    private PhoneTests() {
    }

    private static final String LOCK_ON = "8A C5 A4 A0 22", UNLOCK_ON = "8A C5 A4 A1 22", TRUNK_ON = "AA C7 A4 81 34";
    private static final String[] OFF = {CarDo.window("A0", ""), CarDo.window("A1", ""), CarDo.window("A2", ""), CarDo.window("A3", "")};
    private static byte[] key, otherKey;

    static void all() throws Exception {
        key = Wire.key("ABCDEFGHJKLM");
        otherKey = Wire.key("ABCDEFGHJKLN");
        words();
        places();
        codeText();
        engine();
        for (boolean tool : new boolean[]{false, true}) {
            values(tool);
            controls(tool);
            windows(tool);
            stopFirst(tool);
        }
        strict();
        oldApp();
        goneMeanwhile();
        codesTold();
        colors();
        list();
        versions();
        asleep();
        wrongCode();
        slow();
        strangers();
        replaced();
        anotherCode();
        quietCar();
        afterTheCar();
        parked();
        heldPlace();
        middleOfAJob();
        codes();
        show();
        PhoneCar.host = null;
        CarTest.on = false;
    }

    // ---------- the radio's screen ----------

    private static final class Screen implements PhoneCar.Host {
        boolean ready = true;
        String urgent, front, behind, mapNo, showNot, over = "";
        final List<String> maps = new ArrayList<String>();
        long since = -1;
        /** the launcher takes a moment to come to the front */
        long takes;
        boolean music = true;

        @Override
        public boolean ready() {
            return ready;
        }

        @Override
        public String urgent() {
            return urgent;
        }

        @Override
        public String front(boolean app) {
            return front != null ? front : app ? behind : null;
        }

        @Override
        public String map(String name, String address, String link) {
            if (mapNo == null) maps.add(name + " | " + address + " | " + link);
            return mapNo;
        }

        @Override
        public String showNot() {
            return showNot != null ? showNot : Sender.showNot();
        }

        @Override
        public void showStart(PhoneCar.Done d) {
            new Handler(null).postDelayed(() -> {
                if (!d.wanted()) return;
                String no = showNot();
                if (no == null && Sender.showStart()) since = SystemClock.now;
                over = "";
                d.on(since >= 0 ? null : no == null ? "It did not begin" : no);
            }, takes);
        }

        @Override
        public void showEnd(String why) {
            Sender.showEnd(why);
            since = -1;
            over = why;
        }

        @Override
        public long showing() {
            return since < 0 ? -1 : SystemClock.now - since;
        }

        @Override
        public String showOver() {
            return over;
        }
    }

    // ---------- both of them on a table ----------

    /** A phone, a radio in a car, and the network between them. */
    private static final class Table {
        final Rig car;
        final Handset phone;
        final Screen screen = new Screen();
        private Thread link;
        volatile boolean result;
        final List<String> toOldParts = Collections.synchronizedList(new ArrayList<String>());

        Table(boolean tool) {
            this(Tests.parked(tool), new Handset());
        }

        Table(Rig car, Handset phone) {
            this.car = car;
            this.phone = phone;
            Car.demo = false;
            WarnTests.clean();
            Car.open = 0;
            Car.rangeMi = Float.NaN;
            CarLink.parked = false;
            CarTest.on = true;
            PhoneCar.host = screen;
            PhoneLink.listener = new PhoneLink.Listener() {
                @Override
                public void came(JSONObject n, android.graphics.Bitmap icon) {
                    toOldParts.add(n.optString("t") + " " + n.optString("title"));
                }

                @Override
                public void removed(String key) {
                    toOldParts.add("rm");
                }

                @Override
                public void said(JSONObject j) {
                    toOldParts.add(j.optString("t"));
                }
            };
            phone.open(key);
            real(() -> phone.port() > 0);
            car.device.answers.put(LOCK_ON, "6A C4 42 8A 00");
            car.device.answers.put(UNLOCK_ON, "6A C4 42 8B 00");
            car.device.answers.put(TRUNK_ON, "AA C7 42 A1 34");
            for (String d : CarDo.DOOR) for (String way : new String[]{"10", "20", ""}) car.device.answers.put(CarDo.window(d, way), "6C F1 " + d + " EE 02 E1");
        }

        void connect() {
            connect(phone.port());
            check("connected", until(phone::here, 20000));
        }

        void connect(final int port) {
            PhoneLink.pairing = key;
            PhoneLink.running = true;
            final int g = ++PhoneLink.gen;
            link = new Thread(() -> result = PhoneLink.session(null, g, new InetSocketAddress(InetAddress.getLoopbackAddress(), port), false), "radio");
            link.setDaemon(true);
            link.start();
        }

        /** The radio is switched off in the middle of a word: no goodbye. */
        void radioGone() {
            PhoneLink.stop();
            real(() -> !link.isAlive());
        }

        boolean awake = true;

        /** Lets time pass in the car and in both apps; the network gets a moment of its own at every step. */
        void run(long ms) {
            for (long t = 0; t < ms; t += 10) step(1);
        }

        private int steps;

        private void step(long real) {
            // the thread that listens to the music
            if (screen.since >= 0 && screen.music) Sender.show(LightShow.PARK);
            car.run(10, awake && steps++ % 10 == 0);
            pause(real);
        }

        boolean until(BooleanSupplier what, long ms) {
            for (long t = 0; t < ms; t += 10) {
                if (what.getAsBoolean()) return true;
                step(3);
            }
            return what.getAsBoolean();
        }

        /** An hour in a moment, when nothing has to come over the line. */
        void skip(long ms) {
            SystemClock.now += ms;
            Handler.run();
        }

        /** The key is on and the engine off, for longer than ten seconds. */
        void standing() {
            car.talk = Rig.STANDS;
            Tests.key(car, "07");
            for (String f : new String[]{"8A C7 A0 23 22", "8A C7 A1 23 26", "8A C7 A2 23 2A", "8A C7 A3 23 2E", "AA C7 42 21 34"}) hear(f);
            hear("88 29 10 02 00 00");
            // with the network keeping up: five seconds without a word would count as gone
            run(14000);
        }

        void hear(String f) {
            for (int i = 0; i < 100 && car.device instanceof Rig.Tool && !((Rig.Tool) car.device).listening; i++) car.run(10, false);
            car.device.hear(f);
            run(50);
        }

        int bus() {
            return car.device.onBus.size();
        }

        List<String> since(int at) {
            return new ArrayList<String>(car.device.onBus.subList(at, car.device.onBus.size()));
        }

        void end() {
            radioGone();
            phone.close();
            run(200);
            Car.moves = false;
            CarLink.parked = false;
        }

        String ask(String name) {
            phone.ask(name);
            until(() -> !phone.answer().isEmpty() && !phone.answer().equals("sent"), 20000);
            return phone.answer();
        }
    }

    private static void pause(long ms) {
        try {
            Thread.sleep(ms);
        } catch (InterruptedException ignored) {
        }
    }

    /** Waits for the network alone, up to five seconds of the real clock. */
    private static boolean real(BooleanSupplier what) {
        for (int i = 0; i < 2500 && !what.getAsBoolean(); i++) pause(2);
        return what.getAsBoolean();
    }

    // ---------- small things ----------

    private static void words() {
        String[] open = {"", "Driver door is open", "Passenger door is open", "Driver door and passenger door are open", "Left rear door is open"};
        for (int i = 0; i < open.length; i++) same("open " + i, open[i], Handset.open(i));
        same("trunk", "Trunk is open", Handset.open(16));
        same("trunk and one door", "Trunk and passenger door are open", Handset.open(18));
        same("trunk and two", "2 doors and the trunk are open", Handset.open(19));
        same("three", "3 doors are open", Handset.open(7));
        same("all", "4 doors and the trunk are open", Handset.open(31));
        same("closed", "Doors and trunk are closed", Handset.closed(31, false));
        same("were closed", "Doors and trunk were closed", Handset.closed(31, true));
        same("the trunk has not said anything", "Doors are closed", Handset.closed(15, false));
        same("nobody has said anything", "Doors and trunk: --", Handset.closed(0, false));
        same("one door is missing", "Doors and trunk: --", Handset.closed(0x17, false));
        java.io.File pictures = new java.io.File("phone/assets/car/black");
        for (int m = 1; m < 32; m++) check("a picture for " + m + ": " + Handset.picture(m), !pictures.isDirectory() || new java.io.File(pictures, Handset.picture(m) + ".webp").exists());
        java.util.Calendar c = java.util.Calendar.getInstance();
        c.set(2026, java.util.Calendar.DECEMBER, 24, 13, 52, 0);
        long at = c.getTimeInMillis(), hour = 3600000L;
        same("today", "today, 1:52 PM", Handset.when(at, at + hour, false));
        same("today, 24 hours", "today, 13:52", Handset.when(at, at + hour, true));
        same("yesterday", "yesterday, 1:52 PM", Handset.when(at, at + 12 * hour, false));
        same("longer ago", "Dec 24, 1:52 PM", Handset.when(at, at + 40 * hour, false));
        same("one sentence", "The radio is busy", Handset.bare("The radio is busy."));
        for (String w : new String[]{"Only while parked", "Only while the car is parked.", "Only while the car stands still.", "Only while you're parked."}) same("one thing is said in one way: " + w, "Only while you're parked", Handset.bare(w));
        same("whatever the version of the radio", "The car isn't connected. Check the cable and turn the key on.", Handset.bare("The car is not connected."));
        same("two sentences", "The car sleeps. Turn the key on.", Handset.bare("The car sleeps. Turn the key on."));
    }

    private static void places() {
        String link = "https://maps.app.goo.gl/AbCdEf123?g_st=ac";
        same("name, address and link", "National Corvette Museum | 350 Corvette Dr, Bowling Green, KY 42101 | " + link,
                Handset.place(null, "National Corvette Museum\n350 Corvette Dr, Bowling Green, KY 42101\n\n" + link));
        same("with a subject and a phone number", "National Corvette Museum | 350 Corvette Dr, Bowling Green, KY 42101 | " + link,
                Handset.place("National Corvette Museum", "National Corvette Museum\n350 Corvette Dr, Bowling Green, KY 42101\n(270) 555-0100\n" + link));
        same("the link alone", "Place from Google Maps |  | " + link, Handset.place("", link));
        same("the link and a subject", "National Corvette Museum |  | " + link, Handset.place("National Corvette Museum", link));
        same("the name on the link's line", "National Corvette Museum |  | " + link, Handset.place(null, "National Corvette Museum " + link));
        same("an address without a link", "350 Corvette Dr, Bowling Green |  | ", Handset.place(null, "350 Corvette Dr, Bowling Green"));
        for (String no : new String[]{null, "", "  \n ", "https://example.com/page", "Look at this https://example.com/maps.app.goo.gl/x", "http://maps.app.goo.gl/x",
                String.join("", Collections.nCopies(60, "word "))}) check("no place: " + no, Handset.place(null, no) == null);

        // before Send is tapped nobody is asked: a long link has its address in itself, and only a short one has to be looked up
        String full = "https://www.google.com/maps/place/National+Corvette+Museum,+350+Corvette+Dr,+Bowling+Green,+KY+42101/@37.0046,-86.3744,17z";
        same("a long link says it all", "National Corvette Museum | 350 Corvette Dr, Bowling Green, KY 42101 | " + full, Handset.place(null, full));
        check("only a short link is looked up, and only without an address", Handset.asks("X", link) && !Handset.asks(null, full) && !Handset.asks(null, "https://www.google.com/maps/@37.0,-86.4,17z")
                && !Handset.asks(null, "X\n1 Main St, Springfield\n" + link) && !Handset.asks(null, "1 Main St, Springfield"));

        String to = "https://www.google.com/maps/place/National+Corvette+Museum,+350+Corvette+Dr,+Bowling+Green,+KY+42101/data=!4m2!3m1!1s0x0:0x0?utm_source=x&entry=gps";
        same("the address behind the link", "National Corvette Museum | 350 Corvette Dr, Bowling Green, KY 42101", Handset.led("National Corvette Museum", link, to));
        same("the name behind the link too", "National Corvette Museum | 350 Corvette Dr, Bowling Green, KY 42101", Handset.led(null, link, to));
        same("a name and nothing else", "Somewhere | ", Handset.led(null, link, "https://www.google.com/maps/place/Somewhere/data=x"));
        same("a question instead", "Pin | 37.0046,-86.3744", Handset.led("Pin", link, "https://www.google.com/maps?q=37.0046,-86.3744&entry=gps"));
        for (String no : new String[]{null, "", "https://example.com/maps/place/Somewhere", "https://www.google.com/sorry/index", "https://www.google.com/maps/place/%zz/"})
            same("nothing there: " + no, "National Corvette Museum | ", Handset.led("National Corvette Museum", link, no));

        // what the radio opens
        same("Google Maps gets the link", link, MapPlace.uri(MapPlace.GOOGLE, "A", "B", link));
        same("Waze gets the address", "geo:0,0?q=A%20%26%20Co%2C%201%20Main%20St", MapPlace.uri(MapPlace.WAZE, "A & Co", "1 Main St", link));
        same("Google Maps without a link", "geo:0,0?q=1%20Main%20St", MapPlace.uri(MapPlace.GOOGLE, "", "1 Main St", ""));
        check("nothing to look for", MapPlace.uri(MapPlace.WAZE, "", "", link) == null);
        for (String no : new String[]{"https://example.com/", "http://maps.app.goo.gl/x", "https://maps.app.goo.gl.example.com/x", "intent://x#Intent;end", "https://maps.app.goo.gl/x y",
                "https://www.google.com/search?q=x", "file:///sdcard/x", "javascript:alert(1)", "https://maps.app.goo.gl/x\nhttps://example.com", ""}) {
            check("never opened: " + no, !MapPlace.isLink(no));
            same("a bad link is only not used", "geo:0,0?q=A", MapPlace.uri(MapPlace.GOOGLE, "A", "", no));
        }
        same("one line, not a page", "a b c", PhoneCar.clean(" a\n b\t\u0000c "));
        same("not longer than a line", 200, PhoneCar.clean(String.join("", Collections.nCopies(500, "x"))).length());
    }

    private static JSONObject code(String c, String m, String d, boolean now) throws JSONException {
        return new JSONObject().put("c", c).put("m", m).put("d", d).put("now", now);
    }

    private static void codeText() throws Exception {
        // c10: beside the engine, now and after it was kept: in the words of the radio
        String quiet = "{\"c\":\"U1040\",\"m\":\"Engine\",\"now\":false,\"q\":\"Old\"}", seats = quiet.replace("Engine", "Seats");
        same("the engine has only a non-critical one", "Only non-critical/Only non-critical", Handset.engineSays("{\"from\":2,\"silent\":[],\"list\":[" + quiet + "]}"));
        same("the engine has none", "No codes/No codes", Handset.engineSays("{\"from\":2,\"silent\":[],\"list\":[" + seats + "]}"));
        same("the engine did not answer", "No answer/No answer", Handset.engineSays("{\"from\":2,\"silent\":[\"Engine\"],\"list\":[" + seats + "]}"));
        same("an older radio does not say who answered", "/", Handset.engineSays("{\"from\":2,\"list\":[" + seats + "]}"));
        java.util.Calendar c = java.util.Calendar.getInstance();
        c.set(2026, java.util.Calendar.DECEMBER, 24, 13, 52, 0);
        JSONObject j = new JSONObject().put("from", 14).put("list", new JSONArray()
                .put(code("U1064", "Dash module", "Lost communication with a module", false))
                .put(code("P0446", "Engine", "Evaporative Emissions (EVAP) Vent System Performance", true))
                .put(code("B9999", "Engine", "not a code", true))
                .put(code("B1327", "Amplifier XXXXXXXXXXXXXXXXX", "", false))
                .put(code("C0242", "ABS", "says XXXXXXXXXXXXXXXXX here", false)));
        String want = "CTS-V trouble codes, read Dec 24, 2026, 1:52 PM\nEngine, at the time of the scan\nP0446 Engine: Evaporative Emissions (EVAP) Vent System Performance\n"
                + "Old\nU1064 Dash module: Lost communication with a module\nB1327 Amplifier ...: No description for this code yet\nC0242 ABS: says ... here\nAnd 1 code the app could not read\n";
        same("the text to copy", want, Handset.codeText(j, c.getTimeInMillis()));
        same("the same after it was kept", want, Handset.codeSaved(j, c.getTimeInMillis()));
        same("no list at all is not a car without codes", -1, Handset.lost("{\"from\":3}"));
        String said = Handset.copied("{\"from\":2,\"list\":[{\"c\":\"P0446\",\"m\":\"Engine\",\"d\":\"EVAP vent\",\"now\":true}],\"silent\":[\"OnStar\",\"XM\"]}");
        check("who did not answer is said: " + said, said.endsWith("P0446 Engine: EVAP vent\nNo answer from OnStar, XM.\n"));
        same("a list of something else is not one either", 2, Handset.lost("{\"from\":3,\"list\":[7,{\"c\":\"P04\"}]}"));
        same("an empty one is", 0, Handset.lost("{\"from\":3,\"list\":[]}"));
    }

    /** What the radio knows for certain about the engine and about standing still. */
    private static void engine() {
        CarState s = new Rig(false).car;
        s.forget();
        long t = 1000000;
        check("nothing said: not known to be off", !s.engineOff() && !s.engineRuns() && s.stands(t) == 0);
        s.frame(Signals.bytes("28 FF 40 06 07 0A 0A"), t);
        check("key on: still not known", !s.engineOff() && !s.engineRuns());
        s.frame(Signals.bytes("88 1B 10 10 00 00"), t += 100);
        check("it stands", s.engineOff() && !s.engineRuns());
        s.frame(Signals.bytes("88 1B 10 10 0D C9"), t += 100);
        check("it runs", !s.engineOff() && s.engineRuns());
        s.frame(Signals.bytes("28 FF 40 06 06 0A 0A"), t += 100);
        check("the key is on accessory: it can't run, whatever was said last", s.engineOff() && !s.engineRuns());
        s.frame(Signals.bytes("28 FF 40 06 08 0A 0A"), t += 100);
        check("cranking is not off", !s.engineOff());

        // the engine may run, and only other computers are heard: that says nothing about standing still
        long from = t;
        for (; t < from + 20000; t += 100) s.frame(Signals.bytes("08 FF 40 03"), t);
        same("silence about the speed is no zero", 0L, s.stands(t));
        s.frame(Signals.bytes("88 29 10 02 00 00"), t);
        for (from = t; t < from + 20000; t += 100) s.frame(Signals.bytes("08 FF 40 03"), t);
        same("nor is a zero from a while ago, when the engine computer is not heard any more", 0L, s.stands(t));
        for (from = t; t < from + 9000; t += 100) s.frame(Signals.bytes(t / 100 % 4 == 0 ? "88 1B 10 10 0D C9" : "08 FF 40 03"), t);
        check("standing for " + s.stands(t), s.stands(t) >= 8900 && s.stands(t) < 10000);
        s.frame(Signals.bytes("88 29 10 02 01 00"), t);
        same("it rolls", 0L, s.stands(t));
        for (int i = 0; i < 20; i++) s.frame(Signals.bytes("88 1B 10 10 0D C9"), t += 100);
        same("and has not said that it stands again", 0L, s.stands(t));
        s.frame(Signals.bytes("88 29 10 02 00 00"), t += 100);
        same("from here on it stands", 0L, s.stands(t));
        for (int i = 0; i < 50; i++) s.frame(Signals.bytes("88 1B 10 10 0D C9"), t += 100);
        same("five seconds", 5000L, s.stands(t));
        for (int i = 0; i < 60; i++) s.frame(Signals.bytes("08 FF 40 03"), t += 100);
        same("the engine computer is gone", 0L, s.stands(t));
        s.frame(Signals.bytes("88 1B 10 10 0D C9"), t += 100);
        same("and begins again when it is back", 0L, s.stands(t));
        // the engine is off for certain: its computer sleeps, and does not have to say anything
        s.frame(Signals.bytes("28 FF 40 06 03 0A 0A"), t += 100);
        for (int i = 0; i < 100; i++) s.frame(Signals.bytes("08 FF 40 03"), t += 100);
        check("the key is off: " + s.stands(t), s.stands(t) >= 10000);
        same("nobody was listening", 0L, s.stands(t + 4000));
        s.frame(Signals.bytes("08 FF 40 03"), t += 4000);
        check("after a gap it begins again", s.stands(t) == 0);
        s.quiet();
        check("asleep: nothing is known", !s.engineOff() && s.stands(t) == 0 && s.named() == 0);
    }

    // ---------- the car on the phone ----------

    private static void colors() {
        Table t = new Table(false);
        same("color: black as long as nobody says anything else", "black", Handset.color());
        CarLook.home = null;
        CarLook.color = 2;
        t.connect();
        t.until(t.phone::live, 3000);
        t.run(3000);
        check("color: not read yet on the radio: nothing said, nothing changed", Handset.color().equals("black") && !t.phone.kept.containsKey("color"));
        CarLook.home = new java.io.File(".");
        check("color: red line", t.until(() -> Handset.color().equals("redline"), 2500));
        for (int i = CarLook.KEY.length - 1; i > 0; i--) {
            CarLook.color = i;
            final String key = CarLook.KEY[i];
            check("color: " + key, t.until(() -> Handset.color().equals(key), 2500));
        }
        CarLook.color = 7;
        t.until(() -> Handset.color().equals("blue"), 2500);

        // it does not need the car to be awake, and it stays
        t.awake = false;
        t.car.quiet = true;
        t.car.car.quiet();
        Sender.quiet();
        t.until(() -> !t.phone.live(), 1500);
        CarLook.color = 1;
        check("color: picked while the car sleeps", t.until(() -> Handset.color().equals("platinum"), 2500));
        t.radioGone();
        same("color: the radio is gone", "platinum", Handset.color());
        t.phone.again();
        same("color: the app was started again", "platinum", Handset.color());
        CarLook.home = null;
        t.connect();
        t.run(3000);
        same("color: a radio that does not say it changes nothing", "platinum", Handset.color());
        CarLook.home = new java.io.File(".");
        CarLook.color = 0;
        check("color: black again", t.until(() -> Handset.color().equals("black"), 2500));

        // it becomes a file's name: only plain letters
        CarLook.home = null;
        t.run(500);
        for (String s : new String[]{"../white", "Red", "", "a/b", "abcdefghijklmnopq"}) {
            t.phone.fromRadio("{\"t\":\"car\",\"color\":\"" + s + "\"}");
            t.run(200);
            same("color: not a name: " + s, "black", Handset.color());
        }
        t.phone.fromRadio("{\"t\":\"car\",\"color\":\"green\"}");
        t.run(200);
        same("color: one that a later radio has is kept", "green", Handset.color());
        t.end();
    }

    private static void values(boolean tool) {
        String w = tool ? "phone, cable: " : "phone, box: ";
        Table t = new Table(tool);
        check(w + "not known before", !t.phone.known());
        t.connect();
        check(w + "live", t.until(t.phone::live, 3000) && t.phone.known());
        // the rig's car answers: battery 13.60 V, oil life 242, fuel 51; nobody has said an average economy
        same(w + "the values", "20 --mi 13.6 95", t.phone.now());
        // the car has said nothing about its doors; with the cable alone they are looked at once after the key
        same(w + "the doors", tool ? "Doors and trunk are closed" : "Doors and trunk: --", t.phone.state());
        same(w + "the engine runs", "engine", t.phone.how());
        t.standing();
        check(w + "parked: " + t.phone.how(), t.until(() -> t.phone.how().equals("parked"), 3000));
        check(w + "closed: " + t.phone.state(), t.until(() -> t.phone.state().equals("Doors and trunk are closed"), 3000));
        t.hear("AA C7 42 A1 34");
        check(w + "open: " + t.phone.state(), t.until(() -> t.phone.state().equals("Trunk is open"), 1500));
        Car.rangeMi = 186f;
        Units.metric = true;
        check(w + "kilometers: " + t.phone.now(), t.until(() -> t.phone.now().contains(" 299km "), 1500));
        Units.metric = false;
        // what is not critical is not amber there either
        Warn.set("CHANGE ENGINE OIL", true, "");
        Warn.set("FUEL LEVEL LOW", true, "");
        check(w + "amber", t.until(() -> t.phone.amber("fuel"), 1500) && !t.phone.amber("oil") && !t.phone.amber("volts"));

        // made-up numbers stay on the radio
        Car.demo = true;
        check(w + "demo data is not the car", t.until(() -> !t.phone.live(), 1500) && t.phone.here());
        same(w + "nothing of it is shown", "-- --mi -- --", t.phone.now());
        same(w + "and nothing is done", "no: Demo data is on: nothing goes to the car", t.ask("lock"));
        Car.demo = false;
        check(w + "live again", t.until(t.phone::live, 1500));

        // the car falls asleep while the radio is still on: what it said last stays
        t.awake = false;
        t.car.quiet = true;
        t.car.car.quiet();
        Sender.quiet();
        check(w + "asleep", t.until(() -> !t.phone.live(), 1500) && t.phone.here());
        same(w + "the last word stays", "Trunk is open", t.phone.state());
        check(w + "a reason in words: " + t.phone.not("lock"), t.phone.not("lock").contains("The car sleeps"));
        Car.rangeMi = Float.NaN;
        t.end();
    }

    private static void controls(boolean tool) {
        String w = tool ? "phone controls, cable: " : "phone controls, box: ";
        Table t = new Table(tool);
        t.connect();
        // the engine runs and the car has only just come to a stop: only what closes it
        t.until(t.phone::live, 3000);
        int at = t.bus();
        same(w + "lock", "yes: Locked", t.ask("lock"));
        same(w + "it went out first", "sent", t.phone.answers.get(0));
        check(w + "with the car's own message", t.since(at).contains(LOCK_ON));
        t.hear("88 29 10 02 05 00");
        t.hear("88 29 10 02 00 00");
        t.run(1000);
        at = t.bus();
        for (String n : new String[]{"unlock", "trunk", "down", "up"}) same(w + n + " right after it stopped", "no: " + PhoneCar.WAIT, t.ask(n));
        same(w + "the phone knows it before", PhoneCar.WAIT, t.phone.not("doors"));
        check(w + "and may lock", t.phone.not("lock") == null);
        t.run(500);
        for (String f : t.since(at)) check(w + "nothing went out: " + f, !CarDo.isOurs(f));

        t.run(12000);
        same(w + "after ten seconds, with the engine running", "yes: Unlocked", t.ask("unlock"));

        // the engine is off, but it has only just stopped rolling
        t.car.talk = Rig.STANDS;
        Tests.key(t.car, "07");
        t.hear("88 29 10 02 05 00");
        t.hear("88 29 10 02 00 00");
        t.run(4000);
        same(w + "after four seconds", "no: " + PhoneCar.WAIT, t.ask("unlock"));
        t.run(7000);
        same(w + "after more than ten", "yes: Unlocked", t.ask("unlock"));
        same(w + "trunk", "yes: The trunk is open", t.ask("trunk"));
        t.car.device.answers.remove(TRUNK_ON);
        check(w + "a trunk that stays shut: " + t.ask("trunk"), t.phone.answer().startsWith("silent: ") && t.phone.answer().contains("parking brake"));
        t.car.device.answers.remove(LOCK_ON);
        same(w + "no answer", "silent: No answer. Turn the key on and try again.", t.ask("lock"));

        // the car rolls, or the radio's screen is needed for something else
        Car.moves = true;
        at = t.bus();
        for (String n : new String[]{"lock", "unlock", "trunk", "down", "up"}) same(w + n + " while it moves", "no: Only while you're parked", t.ask(n));
        check(w + "driving", t.until(() -> t.phone.how().equals("driving"), 1500));
        Car.moves = false;
        t.screen.urgent = "The car has a warning on the radio";
        for (String n : new String[]{"lock", "unlock"}) same(w + n + " during a warning", "no: The car has a warning on the radio", t.ask(n));
        t.screen.urgent = null;
        t.run(500);
        for (String f : t.since(at)) check(w + "nothing went out: " + f, !CarDo.isOurs(f));

        // the launcher is not there
        PhoneCar.host = null;
        same(w + "no launcher", "no: " + PhoneCar.NO_SCREEN, t.ask("lock"));
        PhoneCar.host = t.screen;

        // two at once: the radio's own button comes first
        CarDo.start(CarDo.WINDOWS_UP);
        same(w + "one after the other", "no: " + PhoneCar.BUSY, t.ask("unlock"));
        CarDo.halt();
        t.run(3000);

        Sender.allow(false);
        check(w + "sending is off: " + t.ask("lock"), t.phone.answer().contains("Sending to the car is off"));
        Sender.allow(true);
        t.end();
        same(w + "nobody there", "nothing: Not connected", t.ask("lock"));
    }

    private static void windows(boolean tool) {
        String w = tool ? "phone windows, cable: " : "phone windows, box: ";
        Table t = new Table(tool);
        t.connect();
        t.standing();
        t.until(() -> t.phone.not("windows") == null, 3000);
        same(w + "may move", null + "", t.phone.not("windows") + "");

        for (boolean up : new boolean[]{false, true}) {
            String way = up ? CarDo.UP : CarDo.DOWN, n = w + (up ? "up, " : "down, ");
            int at = t.bus();
            t.phone.windows(up);
            moving(t, 3000);
            for (String x : CarDo.DOOR) check(n + "window " + x + " hears it", t.since(at).contains(CarDo.window(x, way)));
            check(n + "one tap, and they go on", CarDo.now() >= 0 && !t.since(at).contains(OFF[0]));
            t.phone.halt();
            check(n + "all four are let go", gone(t, at, 1500));
            t.until(() -> !t.phone.answer().equals("sent"), 3000);
            same(n + "the car answered", "yes", t.phone.answer());
        }

        // from one straight to the other
        int at = t.bus();
        t.phone.windows(false);
        moving(t, 1000);
        t.phone.windows(true);
        moving(t, 2500);
        List<String> out = t.since(at);
        for (String x : CarDo.DOOR) {
            int down = out.lastIndexOf(CarDo.window(x, CarDo.DOWN)), off = out.indexOf(CarDo.window(x, "")), up = out.indexOf(CarDo.window(x, CarDo.UP));
            check(w + "down, let go, up: window " + x + " " + down + " " + off + " " + up, down >= 0 && off > down && up > off);
        }
        check(w + "it goes on: " + t.phone.answer(), CarDo.now() == CarDo.WINDOWS_UP && t.phone.answer().equals("sent"));
        t.phone.halt();
        t.run(1500);
        over(w + "from one to the other", t, at);

        // stopped before the radio has seen the first tap
        at = t.bus();
        t.phone.windows(true);
        t.phone.halt();
        // whether the second one overtakes the first is up to the network: either way nothing moves on, and nobody is blamed for it
        check(w + "two quick taps: " + t.phone.answer(), t.until(() -> t.phone.answer().equals("yes"), 5000));
        over(w + "two quick taps", t, at);

        // all the way, and over by itself
        at = t.bus();
        t.phone.windows(true);
        moving(t, 9000);
        over(w + "all the way", t, at);
        same(w + "all the way: it says so", "yes", t.phone.answer());
        check(w + "all the way: the phone knows that nothing moves any more", !t.phone.moves());
        t.phone.halt();
        t.run(500);

        // the line breaks while they move
        at = t.bus();
        t.phone.windows(false);
        moving(t, 1000);
        check(w + "moving", CarDo.now() >= 0);
        t.radioGone();
        long from = SystemClock.now;
        check(w + "the line is cut: let go", gone(t, at, 2000));
        System.out.println(w + "all four are let go " + (SystemClock.now - from) + " ms after the line was cut");
        t.run(1500);
        over(w + "the line is cut", t, at);
        t.connect();
        t.run(1000);

        // the line stays, and nothing comes over it any more: a phone that hangs, or Wi-Fi out of reach
        at = t.bus();
        t.phone.windows(false);
        moving(t, 1000);
        t.phone.mute = true;
        from = SystemClock.now;
        check(w + "silence: let go", gone(t, at, 3000));
        check(w + "after a second, not at once and not much later: " + (SystemClock.now - from), SystemClock.now - from <= 2300);
        System.out.println(w + "all four are let go " + (SystemClock.now - from) + " ms after the last word");
        t.phone.mute = false;
        t.phone.halt();
        t.run(1500);
        over(w + "silence", t, at);

        // the same while the radio's screen hangs: nobody there could look at the time
        at = t.bus();
        t.phone.windows(false);
        moving(t, 1000);
        t.phone.mute = true;
        t.car.stalled = true;
        for (int i = 0; i < 260; i++) t.step(1);
        check(w + "the radio's screen hangs: let go all the same", t.since(at).containsAll(Arrays.asList(OFF)));
        t.car.stalled = false;
        t.car.deliver();
        t.phone.mute = false;
        t.phone.halt();
        t.run(1500);
        over(w + "the radio's screen hangs", t, at);

        // what kept others moving before starts nothing
        at = t.bus();
        try {
            for (int i = 0; i < 20; i++) t.phone.raw(new JSONObject().put("t", "do").put("what", "hold").put("id", 3));
        } catch (JSONException e) {
            check(e.toString(), false);
        }
        t.run(500);
        for (String f : t.since(at)) check(w + "nothing begins by itself: " + f, !CarDo.isOurs(f));

        // somebody lets the car roll
        at = t.bus();
        t.phone.windows(true);
        moving(t, 1000);
        check(w + "moving again", CarDo.now() >= 0);
        Car.moves = true;
        moving(t, 1500);
        over(w + "it rolls", t, at);
        check(w + "it says so: " + t.phone.answer(), t.phone.answer().startsWith("no: Stopped: "));
        t.phone.halt();
        Car.moves = false;
        t.run(12000);
        t.end();
    }

    /** They move for so long: the network keeps up with the clock. */
    private static void moving(Table t, long ms) {
        for (long i = 0; i < ms; i += 10) t.step(3);
    }

    private static boolean gone(Table t, int at, long ms) {
        for (long i = 0; i < ms; i += 10) {
            if (t.since(at).containsAll(Arrays.asList(OFF))) return true;
            t.step(3);
        }
        return false;
    }

    private static void over(String when, Table t, int from) {
        List<String> out = t.since(from);
        for (int i = 0; i < 4; i++) {
            int on = Math.max(out.lastIndexOf(CarDo.window(CarDo.DOOR[i], CarDo.UP)), out.lastIndexOf(CarDo.window(CarDo.DOOR[i], CarDo.DOWN)));
            check(when + ": window " + i + " is let go", on < 0 || out.lastIndexOf(OFF[i]) > on);
        }
        check(when + ": the radio knows", !Sender.holding() && CarDo.now() < 0);
    }

    // ---------- what the radio takes ----------

    private static void list() throws JSONException {
        Table t = new Table(false);
        t.connect();
        t.standing();
        t.run(1000);
        int at = t.bus();
        int id = 5000;
        for (String no : new String[]{"horn", "", "LOCK", "lock ", UNLOCK_ON, "6C 40 F1 14", "windows", "reboot", "start", "../lock", "unlock;trunk"}) {
            t.phone.raw(new JSONObject().put("t", "do").put("what", no).put("id", id++).put("at", SystemClock.now));
            t.run(400);
        }
        // a message for the car, dressed up as anything
        t.phone.raw(new JSONObject().put("t", "send").put("frame", UNLOCK_ON).put("id", id++));
        t.phone.raw(new JSONObject().put("t", "do").put("id", id++).put("frame", UNLOCK_ON));
        t.phone.raw(new JSONObject().put("t", "do").put("what", "unlock"));
        t.phone.raw(new JSONObject().put("t", "from a later version").put("what", "unlock").put("id", id++));
        t.run(1500);
        for (String f : t.since(at)) check("phone, not on the list: nothing goes to the car: " + f, !CarDo.isOurs(f) && !f.startsWith("6C"));
        check("phone, the line is still there", t.phone.here());
        same("phone, the names", "[lock, unlock, trunk, down, up, hold, still, show, end, codes, map]", PhoneCar.NAMES.toString());

        // it was on its way for too long, or has no time at all
        for (long late : new long[]{2500, 60000, -5000}) {
            t.phone.raw(new JSONObject().put("t", "do").put("what", "unlock").put("id", id++).put("at", SystemClock.now - late));
            t.run(500);
        }
        t.phone.raw(new JSONObject().put("t", "do").put("what", "unlock").put("id", id++));
        t.run(1500);
        check("phone, too late: nothing goes to the car", !t.since(at).contains(UNLOCK_ON));
        same("phone, in time", "yes: Unlocked", t.ask("unlock"));
        t.end();
    }

    private static void raw(Table t, String what, Object id, Object at) {
        try {
            t.phone.raw(new JSONObject().put("t", "do").put("what", what).put("id", id).put("at", at));
        } catch (JSONException e) {
            check(e.toString(), false);
        }
    }

    private static int ours(Table t, int at) {
        int n = 0;
        for (String f : t.since(at)) if (CarDo.isOurs(f)) n++;
        return n;
    }

    /** The network is done with everything that was sent, while the radio's screen does nothing. */
    private static void arrives(Table t) {
        for (int i = 0; i < 20; i++) t.step(5);
    }

    /** Stop comes before the radio's screen has seen anything, or in the middle of its beginning. */
    private static void stopFirst(boolean tool) {
        String w = tool ? "phone, stop first, cable: " : "phone, stop first, box: ";
        Table t = new Table(tool);
        t.connect();
        t.standing();
        int at = t.bus();
        t.car.stalled = true;
        for (int id = 700; id < 703; id++) {
            raw(t, "up", id, SystemClock.now);
            raw(t, "still", id, SystemClock.now);
        }
        arrives(t);
        t.car.stalled = false;
        t.car.deliver();
        t.run(3000);
        same(w + "three times up and stop: nothing moves", 0, ours(t, at));

        // the radio's screen hangs right after it has begun, and the phone is gone
        at = t.bus();
        final int from = at;
        final long[] took = {-1};
        Sender.onHeld = (what, kept) -> {
            if (kept == null) return;
            kept.run();
            Sender.onHeld = null;
            t.car.stalled = true;
            for (int i = 0; i < 400; i++) {
                t.car.run(10, i % 10 == 0);
                if (took[0] < 0 && t.since(from).containsAll(Arrays.asList(OFF))) took[0] = i * 10;
            }
            t.car.stalled = false;
        };
        raw(t, "up", 710, SystemClock.now);
        t.run(1000);
        check(w + "they move for a second, and not for five: " + took[0], took[0] > 500 && took[0] < 2500);
        t.run(3000);
        over(w + "the screen hangs at the beginning", t, at);

        // for four seconds nobody has listened to the car: it has to stand for ten again
        t.run(11000);

        // words that were on their way for long keep nothing moving
        at = t.bus();
        raw(t, "up", 720, SystemClock.now);
        for (int i = 0; i < 250; i++) {
            if (i % 20 == 0) raw(t, "hold", 720, SystemClock.now - 1500);
            t.step(3);
        }
        check(w + "old words to go on do not count", t.since(at).containsAll(Arrays.asList(OFF)));
        t.run(2000);
        // nor those for another request
        at = t.bus();
        raw(t, "up", 730, SystemClock.now);
        for (int i = 0; i < 250; i++) {
            if (i % 20 == 0) raw(t, "hold", 720, SystemClock.now);
            t.step(3);
        }
        check(w + "nor those for another one", t.since(at).containsAll(Arrays.asList(OFF)));
        t.run(2000);
        // and a Stop for another one stops nothing
        at = t.bus();
        raw(t, "up", 740, SystemClock.now);
        for (int i = 0; i < 100; i++) {
            if (i % 20 == 0) raw(t, "hold", 740, SystemClock.now);
            if (i == 50) raw(t, "still", 730, SystemClock.now);
            t.step(3);
        }
        check(w + "a Stop for the one before is for that one", CarDo.now() >= 0 && !t.since(at).contains(OFF[0]));
        raw(t, "still", 740, SystemClock.now);
        t.run(2000);
        over(w + "its own", t, at);
        t.end();
    }

    /** The same request twice, and fields of another kind. */
    private static void strict() throws JSONException {
        Table t = new Table(false);
        t.connect();
        t.standing();
        int at = t.bus();
        for (int i = 0; i < 3; i++) {
            raw(t, "unlock", 800, SystemClock.now);
            t.run(i == 0 ? 50 : 900);
        }
        same("phone, twice the same: done once", 1, Collections.frequency(t.since(at), UNLOCK_ON));
        at = t.bus();
        raw(t, "unlock", "801", SystemClock.now);
        raw(t, "unlock", 802.0001, SystemClock.now);
        raw(t, "unlock", 803, "" + SystemClock.now);
        raw(t, "unlock", 804, SystemClock.now + 0.5);
        raw(t, "unlock", -5, SystemClock.now);
        raw(t, "unlock", true, SystemClock.now);
        raw(t, "unlock", 5000000000L, SystemClock.now);
        t.phone.raw(new JSONObject().put("t", "do").put("what", new JSONArray().put("unlock")).put("id", 806).put("at", SystemClock.now));
        t.run(1500);
        same("phone, fields of another kind: nothing is done", 0, ours(t, at));
        check("phone, the line is still there after that", t.phone.here());
        same("phone, and a proper one is done", "yes: Unlocked", t.ask("unlock"));
        // an address whose answer got lost comes once more, with another request
        for (int i = 0; i < 4; i++) {
            t.phone.raw(new JSONObject().put("t", "do").put("what", "map").put("id", 810 + i).put("name", "Museum").put("addr", "1 Main St").put("link", "").put("place", i < 2 ? 77L : 78L + i));
            t.run(300);
        }
        same("phone, the same address twice is opened once, another one is opened", 3, t.screen.maps.size());
        t.end();
    }

    /** A phone app that has never said that it knows about the car. */
    private static void oldApp() throws Exception {
        for (String hi : new String[]{"{\"t\":\"hi\",\"v\":3}", "{\"t\":\"hi\",\"v\":3,\"car\":0}", "{\"t\":\"hi\",\"v\":3,\"car\":\"1\"}"}) {
            ServerSocket ss = new ServerSocket(0, 1, InetAddress.getLoopbackAddress());
            final Wire[] wire = {null};
            Thread phone = new Thread(() -> {
                try {
                    Socket s = ss.accept();
                    Wire w = new Wire(new DataInputStream(s.getInputStream()), new DataOutputStream(s.getOutputStream()), key, false);
                    w.read();
                    w.write(hi);
                    wire[0] = w;
                    while (true) w.read();
                } catch (Exception e) {
                    // the radio has hung up
                }
            });
            phone.setDaemon(true);
            phone.start();
            Table t = new Table(false);
            t.connect(ss.getLocalPort());
            real(() -> wire[0] != null);
            t.standing();
            int at = t.bus();
            for (int i = 0; i < 3; i++) {
                wire[0].write(new JSONObject().put("t", "do").put("what", "unlock").put("id", i).put("at", SystemClock.now).toString());
                t.run(700);
            }
            same("an app that does not know about the car: nothing is done, " + hi, 0, ours(t, at));
            t.end();
            ss.close();
        }
    }

    /** A request is on its way through the radio, and the connection it came over is gone. */
    private static void goneMeanwhile() {
        Table t = new Table(false);
        t.connect();
        t.standing();
        for (boolean back : new boolean[]{false, true}) {
            int at = t.bus();
            t.car.stalled = true;
            t.phone.ask("unlock");
            arrives(t);
            t.radioGone();
            if (back) {
                t.connect(t.phone.port());
                real(() -> PhoneCar.live() != 0);
            }
            t.car.stalled = false;
            t.car.deliver();
            t.run(1500);
            same("gone meanwhile: not done, " + back, 0, ours(t, at));
            if (!back) t.connect();
            t.until(t.phone::live, 3000);
            t.run(500);
        }
        // from down to up, and gone while the second one waits for the first to stop
        int at = t.bus();
        t.phone.windows(false);
        moving(t, 1000);
        t.phone.windows(true);
        for (int i = 0; i < 400 && CarDo.now() >= 0; i++) t.step(2);
        t.radioGone();
        t.connect();
        t.run(3000);
        over("gone meanwhile: from one to the other", t, at);

        // a show that waits for the launcher to come to the front
        for (String end : new String[]{LightShow.DASH_END, LightShow.REAR_END}) t.car.device.answers.put(end, "6C F1 4" + (end.startsWith("6C 40") ? 0 : 2) + " EE 01 E1");
        t.until(t.phone::live, 3000);
        t.screen.takes = 1500;
        for (int how = 0; how < 4; how++) {
            String w = "a show that still waits, " + how + ": ";
            at = t.bus();
            t.phone.ask("show");
            check(w + "it is on its way", t.until(() -> t.phone.answer().equals("sent"), 1000));
            if (how == 0) same(w + "Stop", "yes", t.ask("end"));
            else if (how == 1) t.radioGone();
            else if (how == 2) {
                KeyOff.position(0x03);
                check(w + "it says so", t.until(() -> t.phone.answer().equals("no: The key is off"), 1000));
            } else PhoneCar.host = new Screen();
            t.run(how == 3 ? 8000 : 4000);
            check(w + "it does not begin any more", !Sender.showing() && t.screen.since < 0);
            for (String f : t.since(at)) check(w + "nothing goes out: " + f, !LightShow.isShow(f));
            PhoneCar.host = t.screen;
            if (how == 1) t.connect();
            t.until(t.phone::live, 3000);
            t.run(500);
        }
        same("a show: and one that is wanted does", "yes", t.ask("show"));
        t.ask("end");
        t.run(1500);
        t.end();
    }

    /** "Read" is only said when the codes are on their way, and nobody's silence counts as "no codes". */
    private static void codesTold() throws Exception {
        final PhoneCar.Line real = PhoneCar.line;
        final Thread screen = Thread.currentThread();
        final boolean[] refuse = {true}, onScreen = {false};
        final List<JSONObject> out = Collections.synchronizedList(new ArrayList<JSONObject>());
        PhoneCar.line = (j, number) -> {
            onScreen[0] |= Thread.currentThread() == screen;
            if (j.optString("t").equals("codes") && refuse[0]) return false;
            if (!j.optString("t").equals("car")) out.add(j);
            return real.send(j, number);
        };
        Codes.readAt = 0;
        Codes.found.clear();
        // the words are read when they are needed, by somebody else than the screen
        CodeBook.Shelf shelf = CodeBook.shelf;
        CodeBook.shelve(n -> {
            onScreen[0] |= Thread.currentThread() == screen;
            return shelf.open(n);
        });
        Table t = new Table(false);
        final boolean[] answer = {true};
        t.car.device.module = f -> {
            if (f.equals(Codes.READ_ALL) && answer[0]) for (String a : new String[]{"6C F1 10 59 04 46 13", "6C F1 28 59 00 00 FF"}) t.car.device.hear(a);
        };
        t.connect();
        t.until(t.phone::live, 3000);
        raw(t, "codes", 901, SystemClock.now);
        t.run(300);
        raw(t, "codes", 902, SystemClock.now);
        t.run(5000);
        for (JSONObject j : out) check("codes told: not before they have gone out: " + j, !j.optString("how").equals("yes"));
        refuse[0] = false;
        t.run(1500);
        List<String> l = new ArrayList<String>();
        for (JSONObject j : out) l.add(j.optString("t") + (j.has("id") ? " " + j.optInt("id") + " " + j.optString("how") : ""));
        same("codes told: the list first, and then both get their answer", "[did 901 sent, did 902 sent, codes, did 901 yes, did 902 yes]", l.toString());
        JSONObject codes = out.get(2);
        same("codes told: who answered, and who did not", "2 " + (Codes.MODULES.length - 2), codes.optInt("from") + " " + codes.optJSONArray("silent").length());
        check("codes told: by name: " + codes, codes.optJSONArray("silent").toString().contains("Airbag") && !codes.optJSONArray("silent").toString().contains("Engine"));
        check("codes told: the screen has nothing to do with it", !onScreen[0]);
        // in the order of the radio's own page: the engine first, and what is non-critical last, also when it is there now
        java.util.function.Consumer<String> one = t.car.device.module;
        t.car.device.module = f -> {
            if (f.equals(Codes.READ_ALL)) for (String a : new String[]{"6C F1 89 59 D0 00 02", "6C F1 A6 59 98 50 02", "6C F1 99 59 93 27 10", "6C F1 A4 59 93 27 10", "6C F1 28 59 40 45 10", "6C F1 10 59 04 55 10"}) t.car.device.hear(a);
        };
        t.run(12000);
        same("codes told: read again", "yes", t.ask("codes"));
        StringBuilder order = new StringBuilder();
        for (String x : t.phone.codes().split("\n")) if (x.matches("[PCBU]\\d.*")) order.append(x, 0, 5).append(' ');
            else if (x.matches("At the.*|Old|Non.*|Engine, .*")) order.append("| ").append(x).append(": ");
        same("codes told: the engine first, and the order of the radio's own page", "| Engine, old codes: P0455 | Old: C0045 | Non-critical: B1850 U1000 B1327 B1327 ", order.toString());
        same("codes told: what is non-critical stands in the lines of the radio's own page", "Seat position sensor, lumbar, forward and back: Seats B1850 x1 | Satellite radio: The factory radio was taken out. U1000 x1"
                + " | Low voltage, in 2 computers: A weak or disconnected battery leaves these. B1327 x2", t.phone.lines());
        same("codes told: and kept like that", t.phone.codes(), t.phone.kept());
        t.car.device.module = one;
        // now nobody answers
        out.clear();
        answer[0] = false;
        t.run(12000);
        String before = t.phone.codes();
        check("codes told: nobody answers: " + t.ask("codes"), t.phone.answer().equals("no: " + PhoneCar.NOBODY));
        for (JSONObject j : out) check("codes told: that is no empty list", !j.optString("t").equals("codes"));
        same("codes told: the phone keeps what it has", before, t.phone.codes());
        t.end();
        PhoneCar.line = real;
        CodeBook.shelve(shelf);
        Codes.readAt = 0;
        Codes.found.clear();
    }

    // ---------- the versions of before ----------

    private static void versions() throws Exception {
        // the radio of 2.1.0 and the phone app of today
        Handset phone = new Handset();
        phone.open(key);
        real(() -> phone.port() > 0);
        List<String> heard = Collections.synchronizedList(new ArrayList<String>());
        Socket s = new Socket(InetAddress.getLoopbackAddress(), phone.port());
        Wire radio = new Wire(new DataInputStream(s.getInputStream()), new DataOutputStream(s.getOutputStream()), key, true);
        radio.write("{\"t\":\"hello\",\"v\":3}");
        JSONObject hi = new JSONObject(radio.read());
        same("old radio: greeted as before", "hi 3", hi.optString("t") + " " + hi.optInt("v"));
        Thread reader = new Thread(() -> {
            try {
                while (true) heard.add(new JSONObject(radio.read()).optString("t"));
            } catch (Exception e) {
                heard.add("end");
            }
        });
        reader.setDaemon(true);
        reader.start();
        check("old radio: connected", idle(phone::old));
        check("old radio: nothing about the car", !phone.here() && !phone.live() && phone.known());
        same("old radio: a black car", "black", Handset.color());
        phone.ask("unlock");
        same("old radio: not asked for anything", "nothing: Not connected", phone.answer());
        phone.holdPlace(null, "1 Main St, Springfield");
        phone.message("{\"t\":\"n\",\"title\":\"Hello\"}");
        radio.write("{\"t\":\"read\",\"id\":7,\"key\":\"k\"}");
        check("old radio: messages and answers go on: " + heard, idle(() -> heard.contains("n") && heard.contains("res")));
        // an hour later it is still the same: a radio of before says nothing by itself
        for (int i = 0; i < 60; i++) {
            SystemClock.now += 1000;
            Handler.run();
        }
        check("old radio: still connected", phone.old() && !heard.contains("end"));
        for (String m : heard) check("old radio: only what it knows: " + m, Arrays.asList("n", "res", "ping", "rm", "snd", "stt").contains(m));
        same("old radio: the place waits for a new one", "1 Main St, Springfield", phone.heldPlace());
        s.close();
        check("old radio: gone", idle(() -> !phone.old()));
        check("old radio: no notification about the car", phone.told.isEmpty() && phone.whereAsked == 0);
        phone.close();

        // the phone app of 2.1.0 and the radio of today
        ServerSocket ss = new ServerSocket(0, 1, InetAddress.getLoopbackAddress());
        List<String> old = Collections.synchronizedList(new ArrayList<String>());
        Handset.old(ss, key, old);
        Table t = new Table(false);
        t.connect(ss.getLocalPort());
        check("old phone: its messages come: " + t.toOldParts, t.until(() -> t.toOldParts.contains("n Hello"), 5000));
        PhoneLink.send(new JSONObject().put("t", "reply").put("id", 1));
        t.run(6000);
        real(() -> old.size() > 1);
        check("old phone: the greeting is short enough for it", old.get(0).length() + 16 <= 256 && old.get(0).startsWith("{\"t\":\"hello\",\"v\":3"));
        same("old phone: nothing about the car", 2, old.size());
        check("old phone: the reply went out", old.get(1).contains("reply"));
        t.end();
        ss.close();

        // both of today, and words neither of them knows
        Table n = new Table(false);
        n.connect();
        PhoneLink.send(new JSONObject().put("t", "of tomorrow"));
        n.phone.message("{\"t\":\"of tomorrow\"}");
        n.phone.message("{\"t\":\"n\",\"title\":\"Hello\"}");
        check("both new: messages come", n.until(() -> n.toOldParts.contains("n Hello"), 3000));
        check("both new: a word nobody knows breaks nothing", n.phone.here() && n.phone.commands.contains("of tomorrow"));
        n.end();
    }

    /** The phone sleeps in a pocket and says nothing by itself: it is asked, and the line stays. What came while it was down all the same is not lost. */
    private static void asleep() throws Exception {
        ServerSocket ss = new ServerSocket(0, 1, InetAddress.getLoopbackAddress());
        List<String> heard = Collections.synchronizedList(new ArrayList<String>());
        Handset.old(ss, key, heard);
        Table t = new Table(false);
        t.connect(ss.getLocalPort());
        check("asleep: connected", t.until(() -> t.toOldParts.contains("n Hello"), 5000));
        t.skip(44000);
        pause(100);
        same("asleep: not asked before 45 seconds", 1, heard.size());
        t.skip(1100);
        check("asleep: then it is", real(() -> heard.size() == 2) && heard.get(1).equals("{\"t\":\"ping\"}"));
        t.skip(45100);
        check("asleep: and again", real(() -> heard.size() == 3));
        t.end();
        ss.close();

        // the phone answers at once. Its own word comes only every 20 seconds, on a clock that stands still while it sleeps
        Handset phone = new Handset();
        phone.open(key);
        real(() -> phone.port() > 0);
        Socket s = new Socket(InetAddress.getLoopbackAddress(), phone.port());
        Wire radio = new Wire(new DataInputStream(s.getInputStream()), new DataOutputStream(s.getOutputStream()), key, true);
        radio.write("{\"t\":\"hello\",\"v\":3,\"car\":1}");
        radio.read();
        long at = System.nanoTime();
        radio.write("{\"t\":\"ping\"}");
        same("asleep: it answers", "ping", new JSONObject(radio.read()).optString("t"));
        check("asleep: at once", System.nanoTime() - at < 10000000000L && phone.commands.isEmpty());
        s.close();
        phone.close();

        // the line is down for a moment
        Table n = new Table(false);
        n.phone.posted("k0", "Nobody was here yet");
        n.connect();
        n.radioGone();
        check("gap: gone", n.until(() -> !n.phone.radio(), 5000));
        n.phone.posted("k1", "One");
        n.phone.posted("k2", "Two");
        n.phone.posted("k2", "Two, longer");
        n.phone.posted("k3", "Read on the phone");
        n.phone.cleared("k3");
        n.skip(20000);
        n.connect();
        check("gap: they come with the next connection: " + n.toOldParts, n.until(() -> n.toOldParts.contains("n Two, longer"), 5000));
        n.phone.posted("k4", "Three");
        check("gap: and then the new ones", n.until(() -> n.toOldParts.contains("n Three"), 5000));
        same("gap: each once, and nothing else", "[n One, n Two, longer, n Three]", n.toOldParts.toString());
        // too late: what came three minutes ago would only surprise
        n.radioGone();
        check("gap: gone again", n.until(() -> !n.phone.radio(), 5000));
        n.phone.posted("k5", "Old");
        n.skip(121000);
        n.phone.posted("k6", "Long after the radio");
        n.connect();
        n.phone.posted("k7", "Now");
        check("gap: the new one", n.until(() -> n.toOldParts.contains("n Now"), 5000));
        check("gap: not the old ones: " + n.toOldParts, !n.toOldParts.contains("n Old") && !n.toOldParts.contains("n Long after the radio"));
        // c15: the radio is back just when somebody asks whether it will be
        n.phone.between("k8", "In between");
        check("gap: back in that moment, and it is not lost", n.until(() -> n.toOldParts.contains("n In between"), 5000));
        // c14: the line hangs, and meanwhile one is read on the phone and another one gets longer
        java.util.concurrent.CountDownLatch line = n.phone.hangs();
        n.phone.posted("k9", "Read meanwhile");
        n.phone.posted("k10", "Four");
        n.phone.posted("k11", "Five");
        n.radioGone();
        check("gap: gone once more", n.until(() -> !n.phone.radio(), 5000));
        n.phone.cleared("k9");
        n.phone.posted("k10", "Four, longer");
        line.countDown();
        pause(200);
        n.connect();
        check("gap: what waited for the line comes: " + n.toOldParts, n.until(() -> n.toOldParts.contains("n Five") && n.toOldParts.contains("n Four, longer"), 5000));
        n.phone.posted("k12", "Last");
        check("gap: the last one", n.until(() -> n.toOldParts.contains("n Last"), 5000));
        check("gap: not what was read, and not what it said before: " + n.toOldParts, !n.toOldParts.contains("n Read meanwhile") && !n.toOldParts.contains("n Four"));
        n.end();
    }

    /** Somebody takes the line and says nothing: that says nothing about the code. Only who hangs up at once has another one. */
    private static void slow() throws Exception {
        int was = PhoneLink.strangerMs;
        PhoneLink.strangerMs = 300;
        PhoneLink.wrong = false;
        Table t = new Table(false);
        t.connect(answers((in, out) -> {
        }));
        check("slow: given up", real(() -> !t.link.isAlive()));
        check("slow: the code is not blamed", !PhoneLink.wrong);
        PhoneLink.strangerMs = was;
        final ServerSocket ss = new ServerSocket(0, 1, InetAddress.getLoopbackAddress());
        aside(() -> {
            ss.accept().close();
            return null;
        });
        t.connect(ss.getLocalPort());
        check("hung up: it is", real(() -> !t.link.isAlive()) && PhoneLink.wrong);
        ss.close();
        PhoneLink.wrong = false;
        t.end();
    }

    private static boolean idle(BooleanSupplier what) {
        return real(() -> {
            Handler.run();
            return what.getAsBoolean();
        });
    }

    private interface Talk {
        void on(DataInputStream in, DataOutputStream out) throws IOException;
    }

    /** Somebody who answers in place of the phone. */
    private static int answers(final Talk what) throws IOException {
        final ServerSocket ss = new ServerSocket(0, 1, InetAddress.getLoopbackAddress());
        aside(() -> {
            try (Socket s = ss.accept()) {
                s.setTcpNoDelay(true);
                what.on(new DataInputStream(s.getInputStream()), new DataOutputStream(s.getOutputStream()));
                // he hangs up last
                while (s.getInputStream().read() >= 0) ;
            }
            ss.close();
            return null;
        });
        return ss.getLocalPort();
    }

    private static void aside(final java.util.concurrent.Callable<Object> what) {
        Thread t = new Thread(() -> {
            try {
                what.call();
            } catch (Exception ignored) {
            }
        }, "stranger");
        t.setDaemon(true);
        t.start();
    }

    /** Somebody in the middle of the line who does not know the code. He hears everything, and can change it, send it twice, or keep it for later. */
    private static final class Middle {
        static final int BIT = 1, TWICE = 2, KEEP = 3;
        final java.io.ByteArrayOutputStream heard = new java.io.ByteArrayOutputStream();
        final int port;
        /** what he does with the next message of the phone; KEEP: with all of them until he is told something else */
        volatile int does;

        Middle(final int phone) throws IOException {
            port = answers((in, out) -> {
                try (Socket to = new Socket(InetAddress.getLoopbackAddress(), phone)) {
                    to.setTcpNoDelay(true);
                    aside(() -> {
                        byte[] b = new byte[4096];
                        for (int n; (n = in.read(b)) >= 0; ) to.getOutputStream().write(b, 0, n);
                        to.close();
                        return null;
                    });
                    DataInputStream from = new DataInputStream(to.getInputStream());
                    byte[] hi = new byte[16];
                    from.readFully(hi);
                    heard.write(hi);
                    out.write(hi);
                    java.io.ByteArrayOutputStream kept = new java.io.ByteArrayOutputStream();
                    while (true) {
                        byte[] b = new byte[from.readInt()];
                        from.readFully(b);
                        java.io.ByteArrayOutputStream one = new java.io.ByteArrayOutputStream();
                        new DataOutputStream(one).writeInt(b.length);
                        int now = does;
                        if (now == BIT) b[b.length / 2] ^= 1;
                        one.write(b);
                        kept.write(one.toByteArray());
                        if (now == KEEP) continue;
                        if (now == TWICE) kept.write(one.toByteArray());
                        does = 0;
                        heard.write(kept.toByteArray());
                        out.write(kept.toByteArray());
                        kept.reset();
                    }
                }
            });
        }
    }

    /** Nobody without the code gets anything done in the car, whatever he sends and whenever. */
    private static void strangers() throws Exception {
        Table t = new Table(false);
        Middle m = new Middle(t.phone.port());
        t.connect(m.port);
        check("in the middle: the two find each other", t.until(t.phone::here, 20000));
        t.standing();
        int at = t.bus();
        same("in the middle: what nobody touches is done", "yes: Unlocked", t.ask("unlock"));
        same("in the middle: once", 1, Collections.frequency(t.since(at), UNLOCK_ON));

        // the windows move, and he keeps back what the phone says from now on
        t.until(() -> t.phone.not("windows") == null, 3000);
        at = t.bus();
        t.phone.windows(false);
        moving(t, 1500);
        check("in the middle: they move", CarDo.now() >= 0);
        m.does = Middle.KEEP;
        check("in the middle: they stop when nothing comes any more", gone(t, at, 2500));
        t.run(3000);
        int end = t.bus();
        m.does = 0;
        t.phone.message("{\"t\":\"ping\"}");
        t.run(2000);
        same("in the middle: and what comes late moves nothing", 0, ours(t, end));
        t.phone.halt();
        t.run(500);
        m.does = Middle.KEEP;
        t.phone.ask("unlock");
        t.run(3000);
        m.does = 0;
        t.phone.message("{\"t\":\"ping\"}");
        t.run(2000);
        same("in the middle: nor does a request that comes three seconds late", 0, ours(t, end));

        byte[] all = m.heard.toByteArray();
        for (int does : new int[]{Middle.TWICE, Middle.BIT}) {
            t.radioGone();
            m = new Middle(t.phone.port());
            t.connect(m.port);
            check("in the middle: again", t.until(t.phone::live, 20000));
            t.run(500);
            at = t.bus();
            m.does = does;
            t.phone.ask("unlock");
            t.run(1500);
            // the second one ends the line, and with that also the first when the radio's screen had not come to it
            int done = Collections.frequency(t.since(at), UNLOCK_ON);
            check("in the middle: " + (does == Middle.TWICE ? "sent twice, not done twice: " : "changed, not done: ") + done, done <= (does == Middle.TWICE ? 1 : 0));
            check("in the middle: and that is the end of this line", real(() -> !t.link.isAlive()));
        }

        // in place of the phone: all it has ever said, what the radio says itself, and nonsense
        java.util.Random r = new java.util.Random(5);
        Map<String, Talk> tries = new java.util.LinkedHashMap<String, Talk>();
        tries.put("everything the phone said before", (in, out) -> out.write(all));
        tries.put("the radio's own words", (in, out) -> {
            byte[] b = new byte[4096];
            for (int n; (n = in.read(b)) >= 0; ) out.write(b, 0, n);
        });
        for (int n : new int[]{0, 1, 15, 16, 200, 256, 257, 2 * 1024 * 1024, Integer.MAX_VALUE, -1, Integer.MIN_VALUE}) tries.put("a message of " + n, (in, out) -> {
            byte[] b = new byte[Math.max(0, Math.min(n, 3000)) + 16];
            r.nextBytes(b);
            out.write(b, 0, 16);
            out.writeInt(n);
            out.write(b);
        });
        tries.put("readable words", (in, out) -> out.write("0123456789abcdef{\"t\":\"hi\",\"v\":3,\"car\":1}{\"t\":\"do\",\"what\":\"unlock\",\"id\":1}".getBytes(java.nio.charset.StandardCharsets.US_ASCII)));
        for (Map.Entry<String, Talk> e : tries.entrySet()) {
            t.radioGone();
            at = t.bus();
            t.connect(answers(e.getValue()));
            boolean was = false;
            for (int i = 0; i < 200 && t.link.isAlive(); i++) {
                t.step(3);
                was |= PhoneLink.connected() || PhoneCar.live() != 0;
            }
            check("a stranger with " + e.getKey() + ": he is out, and was never in", real(() -> !t.link.isAlive()) && !was && !t.result);
            same("a stranger with " + e.getKey() + ": nothing goes to the car", 0, ours(t, at));
        }
        t.connect();
        t.run(500);
        same("and the phone itself still can", "yes: Unlocked", t.ask("unlock"));
        t.end();
    }

    private static void wrongCode() {
        Table t = new Table(false);
        t.phone.close();
        t.phone.open(otherKey);
        real(() -> t.phone.port() > 0);
        t.connect(t.phone.port());
        check("another code: the radio is told off", real(() -> !t.link.isAlive()) && !t.result);
        t.run(1000);
        check("another code: nobody is connected", !t.phone.here() && !t.phone.old() && !t.phone.known());
        check("another code: the phone says so", Handset.wrong());
        t.end();
        // the right one still works after that
        Table r = new Table(false);
        r.connect();
        check("the right code", r.until(r.phone::live, 3000) && !Handset.wrong());
        r.end();
    }

    // ---------- one connection after the other ----------

    /** Wi-Fi was gone for a moment: the radio connects again before the phone has seen that the last connection is dead. */
    private static void replaced() {
        for (boolean show : new boolean[]{false, true}) {
            Table t = new Table(false);
            t.connect();
            t.standing();
            t.until(() -> t.phone.not("windows") == null, 3000);
            check("replaced: the phone may ask", t.phone.not("doors") == null && t.phone.live());
            if (show) {
                t.ask("show");
                check("replaced: the show is on", t.until(() -> t.phone.showing() >= 0, 2000));
            } else {
                t.phone.windows(false);
                moving(t, 500);
                check("replaced: the windows move", t.phone.moves());
            }
            // one that connects and has nothing to say about the car yet
            List<String> heard = Collections.synchronizedList(new ArrayList<String>());
            Socket[] s = new Socket[1];
            PhoneCar.gone(PhoneCar.live());
            try {
                s[0] = new Socket(InetAddress.getLoopbackAddress(), t.phone.port());
                Wire radio = new Wire(new DataInputStream(s[0].getInputStream()), new DataOutputStream(s[0].getOutputStream()), key, true);
                radio.write("{\"t\":\"hello\",\"v\":3,\"car\":1}");
                radio.read();
                Thread reader = new Thread(() -> {
                    try {
                        while (true) heard.add(new JSONObject(radio.read()).optString("what"));
                    } catch (Exception e) {
                        heard.add("end");
                    }
                });
                reader.setDaemon(true);
                reader.start();
            } catch (Exception e) {
                check("replaced: " + e, false);
            }
            check("replaced: nothing of before is live", idle(() -> !t.phone.here() && !t.phone.live() && t.phone.not("lock") != null));
            check("replaced: nothing moves, nothing plays", !t.phone.moves() && t.phone.showing() < 0);
            check("replaced: what was asked for has its answer: " + t.phone.answer(), show || t.phone.answer().equals("nothing: Not connected"));
            // what was still on its way from the last one
            t.phone.fromBefore("{\"t\":\"car\",\"car\":true,\"how\":\"parked\",\"open\":31}");
            Handler.run();
            check("replaced: the last one is not listened to any more", !t.phone.here() && !t.phone.live());
            SystemClock.now += 1000;
            Handler.run();
            pause(50);
            check("replaced: the new one is not told to keep the windows going: " + heard, !heard.contains("hold"));
            same("replaced: nobody has parked", 0, t.phone.whereAsked);
            try {
                s[0].close();
            } catch (java.io.IOException ignored) {
            }
            t.end();
        }
    }

    /** Another code is typed in: another car, or another owner of the phone. */
    private static void anotherCode() {
        Handset phone = new Handset();
        Table t = new Table(Tests.parked(false), phone);
        phone.paired = true;
        check("a code from before: paired, and not a first start", phone.pairedOnce() && !phone.known());
        CarLook.home = new java.io.File(".");
        CarLook.color = 1;
        t.connect();
        t.standing();
        t.hear("AA C7 42 A1 34");
        t.until(() -> phone.state().equals("Trunk is open"), 2000);
        t.car.device.module = f -> {
            if (f.equals(Codes.READ_ALL)) t.car.device.hear("6C F1 10 59 04 46 13");
        };
        t.ask("codes");
        CarLink.parked = true;
        PhoneCar.soon();
        t.until(() -> !phone.here(), 1500);
        t.radioGone();
        t.run(100);
        phone.holdPlace(null, "1 Main St, Springfield");
        for (String s : new String[]{"seen", "codes", "color", "place", "spot", "due", "known"}) check("another code: there is something to lose: " + s, phone.kept.containsKey(s));
        phone.newCode(otherKey);
        same("another code: nothing is left in the storage", "{}", phone.kept.toString());
        check("another code: and nothing on the screens: " + phone.last() + " " + phone.state(), phone.codes() == null && !phone.spot() && phone.heldPlace() == null && !phone.known()
                && phone.last().equals("-- --mi -- --") && phone.state().equals("Doors and trunk: --") && Handset.color().equals("black"));
        same("another code: no alarm", 0L, phone.alarm);
        phone.told.clear();
        phone.found();
        check("another code: a place that comes in late is not kept", !phone.spot());
        t.skip(70000);
        same("another code: nothing is said about the last car", 0, phone.told.size());
        phone.again();
        check("another code: also not after a new start", phone.last().equals("-- --mi -- --") && phone.heldPlace() == null && phone.codes() == null);
        CarLink.parked = false;
        CarLook.home = null;
        CarLook.color = 0;
        Codes.readAt = 0;
        Codes.found.clear();

        // typed in while a radio is connected, with an address on its way
        t.phone.newCode(key);
        t.connect();
        t.until(phone::live, 3000);
        phone.newCode(otherKey);
        check("another code while connected: out at once", !phone.here() && !phone.live() && phone.not("lock").equals("Not connected"));
        real(() -> !t.link.isAlive());
        t.run(2000);
        check("another code while connected: and it stays so", !phone.here() && phone.last().equals("-- --mi -- --") && !phone.known());
        t.end();
    }

    /** The line lives on, but nothing is said about the car any more. */
    private static void quietCar() {
        Handset phone = new Handset();
        Table t = new Table(Tests.parked(false), phone);
        t.connect();
        t.standing();
        t.until(phone::live, 3000);
        PhoneCar.gone(PhoneCar.live());
        for (int i = 0; i < 2; i++) {
            phone.fromRadio("{\"t\":\"did\",\"id\":99999,\"how\":\"sent\"}");
            t.run(1000);
        }
        check("other messages: two seconds are not gone", phone.live());
        for (int i = 0; i < 5; i++) {
            phone.fromRadio("{\"t\":\"codes\",\"from\":1,\"list\":[]}");
            t.run(1000);
        }
        check("other messages do not keep old values alive", !phone.live() && !phone.here() && phone.not("lock").equals("Not connected"));

        // a no without a reason
        phone.fromRadio("{\"t\":\"car\",\"car\":true,\"how\":\"parked\",\"no\":{\"windows\":\" \",\"lock\":\".\",\"doors\":\"\"}}");
        Handler.run();
        for (String n : new String[]{"windows", "lock", "doors"}) same("a no without a reason: " + n, "Not possible now", phone.not(n));

        // a request that does not even get out
        phone.fromRadio("{\"t\":\"car\",\"car\":true,\"how\":\"parked\"}");
        Handler.run();
        phone.cut = true;
        phone.windows(true);
        check("windows that did not get out: nothing moves: " + phone.answer(), !phone.moves() && phone.answer().equals("nothing: Not connected"));
        phone.cut = false;
        int at = t.bus();
        t.run(1000);
        for (String f : t.since(at)) check("windows that did not get out: nothing goes on: " + f, !CarDo.isOurs(f));
        t.end();
    }

    // ---------- after the car ----------

    /** What counts as parked, where that is, and how it gets said. */
    private static void parked() {
        Handset phone = new Handset();
        Table t = new Table(Tests.parked(false), phone);
        t.connect();
        t.until(() -> phone.how().equals("engine"), 3000);
        t.hear("8A C7 A1 A3 26");
        t.until(() -> phone.state().equals("Passenger door is open"), 2000);

        // at a traffic light: the engine runs, and Wi-Fi is gone for a while
        t.radioGone();
        t.skip(70000);
        check("traffic light: nobody has parked: " + phone.told, phone.whereAsked == 0 && !phone.spot() && phone.told.isEmpty() && phone.alarm == 0);
        same("with the engine running the phone may sleep", 0L, phone.awakeFor);

        // it is back, and then the key goes off
        t.connect();
        t.until(phone::live, 3000);
        phone.slow = true;
        CarLink.parked = true;
        PhoneCar.soon();
        t.until(() -> !phone.here(), 1500);
        same("the key is off: now somebody has", 1, phone.whereAsked);
        check("the alarm is set for a minute: " + (phone.alarm - SystemClock.now), Math.abs(phone.alarm - SystemClock.now - 60000) < 1500);

        // on again before the phone knows where it is
        CarLink.parked = false;
        PhoneCar.soon();
        t.until(phone::here, 1500);
        same("on again: no alarm", 0L, phone.alarm);
        phone.found();
        check("on again: a place that comes in late is not one of a parked car", !phone.spot());
        phone.slow = false;

        // how good the place is
        Object[][] found = {{8f, 0L, "@0"}, {50f, 100000L, "@100000"}, {51f, 0L, "near @0"}, {300f, 1000L, "near @1000"}, {301f, 0L, ""}, {8f, 121000L, ""}, {Float.NaN, 0L, ""}};
        t.run(125000);
        for (Object[] f : found) {
            phone.meters = (Float) f[0];
            phone.old = (Long) f[1];
            CarLink.parked = true;
            PhoneCar.soon();
            t.until(() -> !phone.here(), 1500);
            String got = phone.spotted();
            // the clock went on a little since
            int a = got.indexOf('@');
            if (a >= 0) got = got.substring(0, a + 1) + Long.parseLong(got.substring(a + 1)) / 1000 * 1000;
            same("a place " + f[0] + " m, " + f[1] + " ms old", f[2], got);
            CarLink.parked = false;
            PhoneCar.soon();
            t.until(phone::live, 1500);
        }

        // one from before the car stood is of the road
        phone.meters = 8;
        Car.moves = true;
        t.until(() -> phone.how().equals("driving"), 2000);
        Car.moves = false;
        t.until(() -> !phone.how().equals("driving"), 2000);
        t.run(5000);
        phone.old = 30000;
        CarLink.parked = true;
        PhoneCar.soon();
        t.until(() -> !phone.here(), 1500);
        check("a place from the road is none", !phone.spot() && !phone.kept.containsKey("spot"));
        CarLink.parked = false;
        PhoneCar.soon();
        t.until(phone::live, 1500);
        phone.old = 0;
        CarLink.parked = true;
        PhoneCar.soon();
        t.until(() -> !phone.here(), 1500);
        same("no street until the owner looks", "@", phone.spotted().substring(0, 1));
        phone.street("Near 350 Corvette Dr");
        phone.again();
        check("the street stays with it: " + phone.spotted(), phone.spotted().startsWith("Near 350 Corvette Dr@"));
        int no = phone.noWay;
        phone.forgetSpot();
        check("Forget: nothing is left, also not in a notification", !phone.spot() && !phone.kept.containsKey("spot") && phone.noWay == no + 1);

        // the phone was stopped, and its alarm starts the app again
        same("the alarm is kept over a new start", true, phone.alarm > SystemClock.now);
        t.radioGone();
        phone.told.clear();
        phone.again();
        SystemClock.now += 62000;
        phone.alarm();
        check("said by the alarm: " + phone.told, phone.told.size() == 1 && phone.told.get(0).startsWith("Passenger door is open | Seen at "));
        Handler.run();
        t.skip(70000);
        same("and once", 1, phone.told.size());

        // a door that opens after the key went off is somebody getting out
        CarLink.parked = false;
        t.connect();
        t.until(phone::live, 3000);
        t.hear("8A C7 A1 23 26");
        t.until(() -> !phone.state().startsWith("Passenger"), 2000);
        phone.told.clear();
        CarLink.parked = true;
        PhoneCar.soon();
        t.until(() -> !phone.here(), 1500);
        same("nothing open: no alarm either", 0L, phone.alarm);
        t.hear("8A C7 A0 A3 22");
        t.run(2500);
        t.radioGone();
        t.skip(70000);
        check("somebody got out: nothing to say: " + phone.told, phone.told.isEmpty());

        // the phone was off, or its alarm came late: still said, but not on another day
        for (long late : new long[]{40 * 60000L, 3 * 3600000L}) {
            CarLink.parked = false;
            t.connect();
            t.until(phone::live, 3000);
            t.hear("AA C7 42 A1 34");
            t.until(() -> phone.state().contains("runk"), 2000);
            phone.told.clear();
            CarLink.parked = true;
            PhoneCar.soon();
            t.until(() -> !phone.here(), 1500);
            t.radioGone();
            SystemClock.now += late;
            phone.again();
            t.skip(100);
            same("the app starts again after " + late / 60000 + " minutes", late < 3600000L ? 1 : 0, phone.told.size());
            check("and it does not wait any more", !phone.kept.containsKey("due"));
        }
        CarLink.parked = false;
        t.end();
    }

    private static void afterTheCar() {
        Handset phone = new Handset();
        Table t = new Table(Tests.parked(false), phone);
        t.connect();
        t.standing();
        t.hear("8A C7 A1 A3 26");
        t.until(() -> phone.state().equals("Passenger door is open"), 2000);
        same("key off: nothing yet", 0, phone.told.size());
        // the key goes off: the radio says so with its last word, and is gone a moment later
        CarLink.parked = true;
        PhoneCar.soon();
        check("key off: not connected any more", t.until(() -> !phone.here(), 1500));
        String clock = clock(phone.lastAt());
        t.radioGone();
        same("the phone looked where it is", 1, phone.whereAsked);
        check("the place is kept", phone.spot() && phone.kept.containsKey("spot"));
        same("the values stay", "20 --mi 13.6 95", phone.last());
        t.awake = false;
        t.skip(58000);
        same("not before a minute is over", 0, phone.told.size());
        t.skip(3000);
        same("one notification", "[Passenger door is open | Seen at " + clock + ", when the car switched off.]", phone.told.toString());
        t.skip(3600000);
        same("and only one", 1, phone.told.size());
        phone.again();
        same("the app was started again: it still knows", "Passenger door is open 20 --mi 13.6 95 true", phone.state() + " " + phone.last() + " " + phone.spot());
        t.skip(120000);
        same("and says nothing twice", 1, phone.told.size());

        // back in the car
        CarLink.parked = false;
        t.awake = true;
        t.connect();
        same("connected: it is taken away", "- taken away", phone.told.get(phone.told.size() - 1));
        phone.told.clear();
        t.hear("8A C7 A1 23 26");
        t.until(() -> phone.state().startsWith("Doors"), 2000);
        t.radioGone();
        t.skip(70000);
        same("nothing open: nothing said", 0, phone.told.size());
        same("but the place is new", 2, phone.whereAsked);

        // Wi-Fi was away for half a minute
        t.connect();
        t.hear("AA C7 42 A1 34");
        t.until(() -> phone.state().equals("Trunk is open"), 2000);
        t.radioGone();
        t.skip(30000);
        t.connect();
        t.skip(100);
        t.run(3000);
        t.skip(4000);
        same("back within the minute: nothing said", 0, phone.told.size());

        // no goodbye and no end of the connection either: the radio lost its power
        t.until(phone::live, 3000);
        PhoneCar.gone(PhoneCar.live());
        t.run(4000);
        check("four seconds of silence are not gone", phone.here());
        t.run(2500);
        check("more than five are", !phone.here());
        t.skip(61000);
        check("then it is said: " + phone.told, phone.told.size() == 1 && phone.told.get(0).startsWith("Trunk is open | Seen at ") && phone.told.get(0).endsWith("when the radio was last connected."));
        t.radioGone();
        phone.told.clear();

        // Wi-Fi is lost on the road
        t.connect();
        Car.moves = true;
        t.until(() -> phone.how().equals("driving"), 2000);
        check("driving: the old place is forgotten", !phone.spot() && !phone.kept.containsKey("spot"));
        int asked = phone.whereAsked;
        t.radioGone();
        t.skip(70000);
        check("lost on the road: nothing said, no place kept", phone.told.isEmpty() && phone.whereAsked == asked && !phone.spot());
        Car.moves = false;

        // the app was stopped by Android before the minute was over
        t.connect();
        t.until(phone::live, 3000);
        t.radioGone();
        t.run(100);
        t.skip(20000);
        phone.again();
        t.skip(39000);
        same("started again: not yet", 0, phone.told.size());
        t.skip(3000);
        same("started again: said at its time", 1, phone.told.size());
        t.end();
    }

    private static String clock(long at) {
        return new java.text.SimpleDateFormat("h:mm a", java.util.Locale.US).format(new java.util.Date(at));
    }

    // ---------- a place for the radio ----------

    private static void heldPlace() {
        String link = "https://maps.app.goo.gl/AbCdEf123", text = "National Corvette Museum\n350 Corvette Dr, Bowling Green, KY 42101\n" + link;
        Handset phone = new Handset();
        Table t = new Table(Tests.parked(false), phone);
        t.connect();
        t.until(phone::live, 3000);
        phone.sendPlace(null, text);
        t.until(() -> phone.answer().startsWith("yes"), 3000);
        same("sent now", "[National Corvette Museum | 350 Corvette Dr, Bowling Green, KY 42101 | " + link + "]", t.screen.maps.toString());
        Car.moves = true;
        phone.sendPlace(null, text);
        t.until(() -> phone.answer().startsWith("yes"), 3000);
        same("also on the road, like the radio's own map button", 2, t.screen.maps.size());
        Car.moves = false;
        t.screen.mapNo = "There is no map app on the radio";
        phone.sendPlace(null, text);
        t.until(() -> phone.answer().startsWith("no"), 3000);
        same("no map app", "no: There is no map app on the radio", phone.answer());
        t.screen.mapNo = null;
        t.screen.maps.clear();
        t.radioGone();
        t.run(100);

        // the car is off: one is kept, and the newest counts
        phone.holdPlace(null, "1 Main St, Springfield");
        phone.holdPlace(null, text);
        t.skip(3600000);
        phone.again();
        same("kept", "National Corvette Museum", phone.heldPlace());
        t.screen.ready = false;
        t.connect();
        t.run(3000);
        check("not during the radio's start-up show", t.screen.maps.isEmpty() && phone.heldPlace() != null);
        t.screen.ready = true;
        check("then it goes out", t.until(() -> t.screen.maps.size() == 1, 3000));
        t.run(5000);
        check("once", t.screen.maps.size() == 1 && t.screen.maps.get(0).startsWith("National Corvette Museum") && phone.heldPlace() == null && !phone.kept.containsKey("place"));
        t.radioGone();
        t.run(100);

        phone.holdPlace(null, text);
        phone.holdPlace(null, null);
        t.connect();
        t.run(3000);
        same("cancelled: it does not go out", 1, t.screen.maps.size());
        t.radioGone();
        t.run(100);

        // the radio can't open it: not again and again, but it is not lost
        t.screen.mapNo = "There is no map app on the radio";
        phone.holdPlace(null, text);
        t.connect();
        t.run(20000);
        same("kept when it did not work", "National Corvette Museum", phone.heldPlace());
        t.screen.mapNo = null;
        t.run(5000);
        same("a few tries for one drive", 1, t.screen.maps.size());
        t.radioGone();
        t.run(100);
        t.connect();
        check("and again at the next one", t.until(() -> t.screen.maps.size() == 2, 3000));
        t.radioGone();
        t.run(100);

        // its address comes while it waits, while it is on its way, and when it has gone
        String to = "https://www.google.com/maps/place/National+Corvette+Museum,+350+Corvette+Dr,+Bowling+Green,+KY+42101/data=x";
        phone.holdPlace("National Corvette Museum", link);
        phone.lookUp(to);
        phone.address();
        same("the address is added", "350 Corvette Dr, Bowling Green, KY 42101", phone.heldAddress());
        t.screen.maps.clear();
        phone.holdPlace("National Corvette Museum", link);
        phone.lookUp(to);
        t.connect();
        for (int i = 0; i < 400 && t.screen.maps.isEmpty(); i++) {
            t.step(1);
            phone.address();
        }
        t.run(4000);
        phone.address();
        t.run(6000);
        check("sent once: " + t.screen.maps, t.screen.maps.size() == 1 && phone.heldPlace() == null && !phone.kept.containsKey("place"));
        t.radioGone();
        t.run(100);

        // an address waits for a day and no longer
        phone.holdPlace(null, text);
        t.skip(23 * 3600000L);
        phone.again();
        same("it waits for 23 hours", "National Corvette Museum", phone.heldPlace());
        t.skip(3600000L + 1000);
        check("and is gone after 24", phone.heldPlace() == null && !phone.kept.containsKey("place"));
        phone.holdPlace(null, text);
        SystemClock.now += 25 * 3600000L;
        phone.again();
        t.screen.maps.clear();
        t.connect();
        t.run(5000);
        check("an old one does not go out", t.screen.maps.isEmpty() && phone.heldPlace() == null);
        t.end();
    }

    /** A job of the Tech 2 goes on, or an update is being put on: what opens another page on the radio would end it. */
    private static void middleOfAJob() {
        String text = "National Corvette Museum\n350 Corvette Dr, Bowling Green, KY 42101\nhttps://maps.app.goo.gl/AbCdEf123";
        Handset phone = new Handset();
        Table t = new Table(Tests.parked(false), phone);
        t.screen.front = PhoneCar.JOB;
        phone.holdPlace(null, text);
        t.connect();
        t.until(phone::live, 3000);
        t.run(7000);
        same("job: the button for the show says why not", PhoneCar.JOB, phone.not("show"));
        same("job: no light show", "no: " + PhoneCar.JOB, t.ask("show"));
        check("job: none began", !Sender.showing() && t.screen.since < 0);
        phone.sendPlace(null, text.replace("350", "351"));
        t.until(() -> phone.answer().startsWith("no"), 3000);
        same("job: no map", "no: " + PhoneCar.JOB, phone.answer());
        t.run(60000);
        check("job: the address that waits goes on waiting", t.screen.maps.isEmpty() && "National Corvette Museum".equals(phone.heldPlace()));
        t.car.device.answers.put("6C 40 F1 AE 01 20 20 00 00 00 00", "6C F1 40 EE 01 E3");
        check("job: what opens nothing goes on: " + t.ask("lock"), !phone.answer().contains(PhoneCar.JOB));
        t.screen.front = null;
        check("job: and goes out when it is over", t.until(() -> t.screen.maps.size() == 1, 3000));
        t.run(3000);
        check("job: once", t.screen.maps.size() == 1 && phone.heldPlace() == null);
        t.radioGone();
        t.run(100);

        // Android 10 and later: only the map is another app
        t.screen.behind = PhoneCar.BEHIND;
        phone.holdPlace(null, text);
        t.connect();
        t.run(20000);
        same("behind another app: the show is the launcher's own page", null + "", phone.not("show") + "");
        phone.sendPlace(null, text.replace("350", "352"));
        t.until(() -> phone.answer().startsWith("no"), 3000);
        same("behind another app: it is not said that the map is open", "no: " + PhoneCar.BEHIND, phone.answer());
        t.screen.behind = null;
        check("behind another app: open once Home was pressed", t.until(() -> t.screen.maps.size() == 2 && phone.heldPlace() == null, 3000));
        t.end();

        check("another app comes to the front of the launcher on any Android", !Front.behind(27, true) && !Front.behind(27, false) && !Front.behind(29, true) && !Front.behind(33, true));
        check("and from behind only before Android 10", Front.behind(29, false) && Front.behind(33, false) && !Front.behind(28, false));
        // another version is on. Who has put it there is what Android 8.1, 9, 10 and 14 have said on 12/28/2026, each way tried
        String me = "com.xygala.launcher";
        check("Android has asked, for the launcher: it comes back", Front.updated(me, me, false));
        check("it is there already", !Front.updated(me, me, true));
        check("the radio's helper did it, and opens it itself", !Front.updated(null, me, false));
        check("somebody has opened the file: Android's own page is in front", !Front.updated("com.android.packageinstaller", me, false) && !Front.updated("com.google.android.packageinstaller", me, false));
    }

    // ---------- trouble codes ----------

    private static void codes() {
        // the tests before this one have read some
        Codes.readAt = 0;
        Codes.found.clear();
        Table t = new Table(false);
        t.car.device.module = f -> {
            if (!f.equals(Codes.READ_ALL)) return;
            for (String a : new String[]{"6C F1 10 59 04 46 13", "6C F1 40 59 D0 64 11", "6C F1 40 59 00 00 FF", "6C F1 28 59 00 00 FF", "6C F1 42 59 81 23 11"}) t.car.device.hear(a);
        };
        t.connect();
        t.until(t.phone::live, 3000);
        check("codes: not read yet", t.phone.codes() == null);
        same("codes: read", "yes", t.ask("codes"));
        String text = t.phone.codes();
        check("codes: now and before: " + text, text.contains("\nEngine, at the time of the scan\nP0446 Engine: Evaporative Emission (EVAP) Vent System Performance\n   EVAP vent. The vent path is blocked or restricted.\n"
                + "Old\nB0123 Rear body: No description for this code yet\nNon-critical\nU1064 Dash: Lost Communication With Dash Integration Module (DIM)\n   "));
        same("codes: the part and what it means", "EVAP vent/The vent path is blocked or restricted.", t.phone.first());
        // a radio from before the words, and a phone that kept such an answer
        String old = ctsv.notify.Handset.copied("{\"from\":2,\"list\":[{\"c\":\"P0446\",\"m\":\"Engine\",\"d\":\"EVAP vent\",\"now\":true}]}");
        check("codes: an older radio sends only the name: " + old, old.endsWith("\nEngine, at the time of the scan\nP0446 Engine: EVAP vent\n"));
        same("codes: kept with all its words", text, t.phone.kept());
        same("codes: who answered", 4, t.phone.answered());
        check("codes: of right now", t.phone.codesNow());
        t.phone.day -= 7200000L;
        check("codes: the phone's clock has nothing to do with it", t.phone.codesNow());
        t.phone.day += 7200000L;
        int at = t.bus();
        same("codes: asked again at once", "yes", t.ask("codes"));
        check("codes: the car is not asked twice in ten seconds", !t.since(at).contains(Codes.READ_ALL));
        t.radioGone();
        t.run(100);
        check("codes: without the radio they are not of now", !t.phone.codesNow());
        t.phone.again();
        same("codes: still there without the car", text, t.phone.codes());
        // connected again a moment later, and the car sleeps
        t.awake = false;
        t.car.quiet = true;
        t.car.car.quiet();
        Sender.quiet();
        t.connect();
        t.run(1000);
        check("codes: the car sleeps: not of now", t.phone.here() && !t.phone.live() && !t.phone.codesNow());
        t.radioGone();
        t.run(100);
        t.awake = true;
        t.car.quiet = false;
        // the radio's own page reads them: the phone gets them too
        t.connect();
        t.run(12000);
        t.car.device.module = f -> {
            if (f.equals(Codes.READ_ALL)) t.car.device.hear("6C F1 10 59 00 00 FF");
        };
        check("codes: read on the radio", Codes.readAll());
        check("codes: and none any more: " + t.phone.codes(), t.until(() -> !t.phone.codes().contains("P0446"), 6000));
        check("codes: nothing but the question went out", !t.car.device.onBus.contains("6C 40 F1 14"));
        t.end();
        Codes.readAt = 0;
        Codes.found.clear();
    }

    // ---------- the light show ----------

    /** the button on the radio */
    private static final PhoneCar.Done ANYBODY = new PhoneCar.Done() {
        @Override
        public boolean wanted() {
            return true;
        }

        @Override
        public void on(String no) {
        }
    };

    private static void show() {
        Table t = new Table(false);
        for (String end : new String[]{LightShow.DASH_END, LightShow.REAR_END}) t.car.device.answers.put(end, "6C F1 4" + (end.startsWith("6C 40") ? 0 : 2) + " EE 01 E1");
        t.connect();
        t.until(t.phone::live, 3000);
        t.screen.takes = 1500;
        same("show: begins", "yes", t.ask("show"));
        check("show: on", t.until(() -> t.phone.showing() >= 0, 2000) && Sender.showing());
        same("show: a notification with Stop", "show", t.phone.told.get(0));
        t.run(5000);
        check("show: seconds " + t.phone.showing(), t.phone.showing() >= 4 && t.phone.showing() <= 7);
        same("show: the second Start changes nothing", "yes", t.ask("show"));
        check("show: no lock meanwhile: " + t.ask("lock"), t.phone.answer().contains("light show"));
        same("show: Stop", "yes", t.ask("end"));
        check("show: off", t.until(() -> t.phone.showing() < 0, 2000) && !Sender.showing());
        same("show: the notification goes", "- show", t.phone.told.get(1));

        // Stop while the launcher is still coming to the front: it does not begin at all
        t.run(2000);
        t.phone.ask("show");
        t.run(300);
        List<String> began = t.phone.answers;
        same("show: Stop before it began", "yes", t.ask("end"));
        check("show: and Start hears that too: " + began, t.until(() -> began.contains("no: Stopped before it began"), 5000));
        t.run(4000);
        check("show: nothing begins after that: " + began, !Sender.showing() && t.phone.showing() < 0);

        // Stop in the notification, with the radio there and not there
        t.run(2000);
        t.ask("show");
        t.until(() -> t.phone.showing() >= 0, 2000);
        t.phone.stopShow();
        check("show: Stop in the notification", t.until(() -> t.phone.showing() < 0, 2000) && !Sender.showing());
        same("show: nothing to say about it", "[-]", t.phone.stops.toString());
        t.run(2000);
        t.screen.showStart(ANYBODY);
        t.until(() -> t.phone.showing() >= 0, 3000);
        t.radioGone();
        t.phone.again();
        t.phone.stops.clear();
        t.phone.stopShow();
        check("show: Stop without the radio says so: " + t.phone.stops, t.phone.stops.size() == 1 && t.phone.stops.get(0).startsWith("Not connected"));
        check("show: it goes on until then", Sender.showing());
        t.run(3000);
        t.connect();
        check("show: and is stopped when the radio is back", t.until(() -> !Sender.showing(), 3000));
        t.run(1000);
        same("show: that is over", "-", t.phone.stops.get(t.phone.stops.size() - 1));
        t.radioGone();
        t.run(100);
        t.phone.stops.clear();
        t.phone.stopShow();
        t.skip(31000);
        check("show: the radio does not come back: " + t.phone.stops, t.phone.stops.size() == 2 && t.phone.stops.get(1).contains("on the radio's screen"));
        t.connect();
        t.run(1000);
        t.screen.showStart(ANYBODY);
        t.run(3000);
        check("show: an old Stop stops nothing new", Sender.showing() && t.phone.showing() >= 0);
        t.ask("end");

        // it ends by itself, and the phone says why
        t.run(2000);
        t.ask("show");
        t.until(() -> t.phone.showing() >= 0, 2000);
        t.screen.showEnd("the car moves");
        check("show: ended by the car: " + t.phone.showOver(), t.until(() -> t.phone.showing() < 0 && t.phone.showOver().equals("the car moves"), 2000));
        t.run(2000);
        Car.moves = true;
        check("show: not on the road: " + t.ask("show"), t.phone.answer().startsWith("no: Only while you're parked"));
        Car.moves = false;

        // the phone goes away: nobody could stop it
        t.ask("show");
        t.until(() -> t.phone.showing() >= 0, 2000);
        t.radioGone();
        t.run(5000);
        check("show: goes on for a moment without the phone", Sender.showing());
        t.run(6000);
        check("show: then it ends", !Sender.showing() && t.screen.over.equals("the phone is gone"));
        t.run(1000);

        // one that was started on the radio does not need the phone
        t.connect();
        t.screen.showStart(ANYBODY);
        t.run(3000);
        check("show: started on the radio", Sender.showing());
        t.radioGone();
        t.run(15000);
        check("show: goes on without the phone", Sender.showing());
        t.screen.showEnd("");
        t.run(1000);
        t.end();
    }
}
