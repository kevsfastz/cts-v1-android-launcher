package ctsv.dash;

import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.regex.Pattern;

/**
 * Tries out what the car can be told, one thing at a time: a Tech 2's output tests and the switches in the doors, all recorded
 * on a 2006 CTS-V. Only while the car is parked, and everything is taken back by itself after five seconds at most, the held
 * traction button after six. Not known to stop when it is taken back: Window Express Down, which may take the window all the way.
 *
 * This list is all there is. Left out on purpose: airbag, theft, brakes and key fobs, everything that writes a setting, the
 * low beams (gas discharge lamps), the key lock, the control power, the inadvertent power relay and the intrusion sensor.
 * Main thread only, except for the lists.
 */
final class CarTest {
    private CarTest() {
    }

    static final int NEW = 0, WAITING = 1, SENT = 2, ANSWERED = 3, SILENT = 4, REFUSED = 5, NOT_SENT = 6;

    static final class Item {
        final int group;
        final String name, on, off;
        /** let go after this long; said again this often, 0 = once */
        final long most, every;
        private final Pattern answer, refusal;
        int state;

        private Item(int group, String name, String on, String off, long most, long every, String answer, String refusal) {
            this.group = group;
            this.name = name;
            this.on = on;
            this.off = off;
            this.most = most;
            this.every = every;
            this.answer = Pattern.compile(answer + "( .*)?");
            this.refusal = refusal == null ? null : Pattern.compile(refusal + "( .*)?");
        }
    }

    static final int TRACTION = 0, SWITCHES = 1, DASH = 2, REAR = 3, CLUSTER = 4, SEAT = 5, CLIMATE = 6, DRIVER = 7, PASSENGER = 8, LEFT = 9, RIGHT = 10, AMP = 11;
    /** short for the button, and the name a Tech 2 has for it */
    static final String[][] GROUP = {{"Traction", "Traction button on the steering wheel"}, {"Switches", "Switches in the driver door, and the trunk button"},
            {"Dash", "Dash Integration Module"}, {"Rear", "Rear Integration Module"}, {"Cluster", "Instrument Panel Cluster"}, {"Seat", "Memory Seat Module"},
            {"Climate", "Climate Control Panel"}, {"Driver door", "Driver Door Module"}, {"Pass. door", "Passenger Door Module"},
            {"Left rear", "Left Rear Door Module"}, {"Right rear", "Right Rear Door Module"}, {"Bose amp", "Amplifier (Bose)"}};

    private static final int LONG = 5000, MOTOR = 1500, WINDOW = 600, SHORT = 500;
    static final ArrayList<Item> ITEMS = new ArrayList<Item>();
    private static final HashSet<String> ON = new HashSet<String>(), OFF = new HashSet<String>();

    private static void add(int group, String name, String on, String off, long most, long every, String answer, String refusal) {
        ITEMS.add(new Item(group, name, on, off, most, every, answer, refusal));
        ON.add(on);
        if (off != null) OFF.add(off);
    }

    /** An output test: "40", "01 10 10" and so on. Filled up with zeros, and taken back with nothing but zeros. */
    private static void test(int group, String module, String name, String bytes, long most) {
        String head = "6C " + module + " F1 AE ", b = bytes;
        while (b.length() < 20) b += " 00";
        add(group, name, head + b, head + bytes.substring(0, 2) + " 00 00 00 00 00 00", most, 0, "6C F1 " + module + " EE " + bytes.substring(0, 2), "6C F1 " + module + " 7F AE");
    }

    private static void window(String name, String which, String door) {
        String head = "8A CB A4 08 " + which + " ", answer = "CB CA " + door + " [04]8 " + which;
        add(SWITCHES, name + " window, 02", head + "02", head + "01", WINDOW, 0, answer, null);
        add(SWITCHES, name + " window, 03", head + "03", head + "01", WINDOW, 0, answer, null);
    }

    static {
        add(TRACTION, "Short press", Traction.PRESS, Traction.LET_GO, SHORT, 0, "88 2B 28 (87|07)", null);
        // stability goes off after 5.2 s
        add(TRACTION, "Held for 6 seconds", Traction.PRESS, Traction.LET_GO, 6000, Traction.AGAIN_MS, "88 2B 28 (87|07)", null);

        window("Driver", "22", "A0");
        window("Passenger", "26", "A1");
        window("Left rear", "2A", "A2");
        window("Right rear", "2E", "A3");
        add(SWITCHES, "Lock", "8A C5 A4 A0 22", "8A C5 A4 20 22", SHORT, 0, "6A C4 42 8A", null);
        // the car's own switch has no "let go" for these two
        add(SWITCHES, "Unlock", "8A C5 A4 A1 22", null, SHORT, 0, "6A C4 42 8B", null);
        add(SWITCHES, "Trunk", "AA C7 A4 81 34", null, SHORT, 0, "AA C7 42 A1", null);

        test(DASH, "40", "Horn Relay", "01 01 01", SHORT);
        test(DASH, "40", "High Beam, Flash to Pass", "01 02 02", LONG);
        test(DASH, "40", "Front Fog Lamps", "01 08 08", LONG);
        test(DASH, "40", "Daytime Running Lamps", "01 10 10", LONG);
        test(DASH, "40", "Parking Lamps Relay", "01 00 00 20 20", LONG);
        test(DASH, "40", "Lighting for Theft", "01 00 00 80 80", LONG);
        test(DASH, "40", "Incandescent Dimming", "01 00 00 00 00 80 FF", LONG);
        test(DASH, "40", "Cigar Lighter", "01 80 80", LONG);

        test(REAR, "42", "Trunk Release Relay", "01 04 04", SHORT);
        test(REAR, "42", "Courtesy Lamp w/o dim", "01 10 10", LONG);
        test(REAR, "42", "Courtesy Lamp w/dim", "01 20 20", LONG);
        test(REAR, "42", "Reverse Lamp Relay", "01 00 00 10 10", LONG);
        test(REAR, "42", "Rear Defog Relay", "01 02 02", LONG);
        test(REAR, "42", "Rear Fog Lamp Relay", "01 00 00 20 20", LONG);
        test(REAR, "42", "RAP Relay", "01 80 80", LONG);
        test(REAR, "42", "Brake to Shift Control", "01 01 01", LONG);
        test(REAR, "42", "Rear Defog Load Shed 1", "02 80 80", LONG);
        test(REAR, "42", "Rear Defog Load Shed 2", "02 40 40", LONG);

        test(CLUSTER, "60", "Display(s) Test", "01 60 60", LONG);
        for (String[] d : new String[][]{{"20", "33"}, {"40", "66"}, {"60", "99"}, {"80", "CC"}, {"100", "FF"}})
            test(CLUSTER, "60", "Cluster Dimming " + d[0] + "%", "01 00 00 00 00 A0 " + d[1], LONG);

        String[] m = {"Memory 1", "Memory 2", "Exit 1", "Exit 2"};
        for (int i = 0; i < 4; i++) test(SEAT, "A6", m[i], "01 01 0" + (i + 1), LONG);
        // which of the two is up or forward is not known yet: that is what this page is for
        for (String[] s : new String[][]{{"Rear Up/Down", "40"}, {"Front Up/Down", "80"}, {"Seat Fwd/Rear", "20"}, {"Recline Fwd/Rear", "10"}, {"Lumbar Fwd/Rear", "04"}}) {
            test(SEAT, "A6", s[0] + ", F0", "01 00 00 " + s[1] + " F0", MOTOR);
            test(SEAT, "A6", s[0] + ", 0F", "01 00 00 " + s[1] + " 0F", MOTOR);
        }

        test(CLIMATE, "99", "Driver temp door", "01 80 FF", LONG);
        test(CLIMATE, "99", "Passenger temp door", "01 40 00 FF", LONG);
        test(CLIMATE, "99", "Heater/Defrost/AC door", "01 20 00 00 FF", LONG);
        test(CLIMATE, "99", "Air inlet door", "01 10 00 00 00 FF", LONG);
        test(CLIMATE, "99", "Blower Motor", "01 06 00 00 00 04 1F", LONG);
        test(CLIMATE, "99", "LCD Intensity", "02 20 00 FF", LONG);
        test(CLIMATE, "99", "LED Intensity", "02 10 00 00 FF", LONG);
        test(CLIMATE, "99", "Water Pump Control", "02 80 80", LONG);

        for (int g = DRIVER; g <= RIGHT; g++) {
            String d = "A" + (g - DRIVER);
            test(g, d, "Window Up/Down, 20", "02 20 20", WINDOW);
            test(g, d, "Window Up/Down, 10", "02 10 10", WINDOW);
            test(g, d, "Window Express Down, all the way", "02 02 02", WINDOW);
            test(g, d, "Lock", "02 80 80", SHORT);
            test(g, d, "Unlock", "02 40 40", SHORT);
            test(g, d, "Peak Detect Discharge", "02 00 00 80 80", LONG);
            test(g, d, "Switch lights (Misc. Test)", "03 02 02 00 64", LONG);
            if (g > PASSENGER) continue;
            test(g, d, "Mirror Up/Down, 80", "01 80 80", MOTOR);
            test(g, d, "Mirror Up/Down, 40", "01 40 40", MOTOR);
            test(g, d, "Mirror Left/Right, 10", "01 10 10", MOTOR);
            test(g, d, "Mirror Left/Right, 20", "01 20 20", MOTOR);
            test(g, d, "Mirror Fold, 08", "01 08 08", MOTOR);
            test(g, d, "Mirror Fold, 04", "01 04 04", MOTOR);
            test(g, d, "Mirror Heat", "01 01 01", LONG);
            if (g == PASSENGER) test(g, d, "Mirror Curb View", "01 02 02", LONG);
        }

        String amp = "6C 81 F1 AE ", over = amp + "00 00 00 00 00 00 00";
        for (int i = 0; i < 2; i++)
            add(AMP, "Microphone Test, step " + (i + 1), amp + "01 B3 B3 41 41 03 " + (i == 0 ? "BF" : "D4"), over, MOTOR, 0, "6C F1 81 EE 01", "6C F1 81 7F AE");
    }

    // ---------- what may be sent ----------

    /** The page is in this build, and only then may any of it go out. */
    static volatile boolean on;

    /** Nothing but these may go out for a test. */
    static boolean isOurs(String f) {
        return f != null && ((on && ON.contains(f)) || OFF.contains(f));
    }

    /** What takes something back: that is always allowed. */
    static boolean isOff(String f) {
        return f != null && OFF.contains(f);
    }

    // ---------- one at a time ----------

    /** the slowest answer in the recordings came after a sixth of a second */
    private static final long LOOK_MS = 50L, ANSWER_MS = 1500L;
    private static final Handler h = new Handler(Looper.getMainLooper());
    /** held now; the last one that went out and may still be answered; the one that was tapped meanwhile */
    private static Item now, asked, next;
    private static Held.Op op;
    private static long sentAt;
    /** what went wrong, in words, or "" */
    static String said = "";
    private static final Runnable toldLong = new Runnable() {
        @Override
        public void run() {
            said = "";
        }
    };

    static Item now() {
        return now;
    }

    static String not() {
        String no = on ? Sender.sendNot() : "This page is not in this build.";
        return no != null ? no : Car.moving() ? Same.PARKED : null;
    }

    static void tap(Item i) {
        said = "";
        if (i == now) {
            // a second tap lets go
            next = null;
            Sender.letGo(op, "");
        } else {
            next = i;
            // the one of before; what something else holds is not ours to end
            Sender.letGo(op, "");
        }
        look.run();
    }

    static void stop(String why) {
        next = null;
        if (now == null) return;
        Sender.letGo(op, why);
        if (!why.isEmpty()) said = "Stopped: " + why + ".";
        Said.keep(toldLong);
        look.run();
    }

    /** One of ours is on the wire. */
    static void sent(String f) {
        if (now != null && f.equals(now.on) && now.state == WAITING) {
            now.state = SENT;
            asked = now;
            sentAt = SystemClock.elapsedRealtime();
        } else if (asked != null && f.equals(asked.off)) close();
    }

    static void heard(String bytes) {
        if (asked == null || asked.state != SENT) return;
        if (asked.answer.matcher(bytes).matches()) asked.state = ANSWERED;
        else if (asked.refusal != null && asked.refusal.matcher(bytes).matches()) asked.state = REFUSED;
    }

    /** From here on an answer belongs to something else. */
    private static void close() {
        if (asked == null) return;
        if (asked.state == SENT) asked.state = SILENT;
        Journal.note("car test: " + GROUP[asked.group][0] + ", " + asked.name + ": " + (asked.state == ANSWERED ? "answered" : asked.state == REFUSED ? "refused" : "no answer"));
        asked = null;
    }

    private static final Runnable look = new Runnable() {
        @Override
        public void run() {
            h.removeCallbacks(this);
            if (asked != null && SystemClock.elapsedRealtime() - sentAt >= ANSWER_MS) close();
            if (now != null && !Sender.holding(op)) {
                String why = op.why();
                if (!why.isEmpty() && said.isEmpty()) said = "Stopped: " + why + ".";
                Said.keep(toldLong);
                if (now.state == WAITING) now.state = NOT_SENT;
                now = null;
            }
            if (now == null && next != null) start();
            if (now != null || asked != null) h.postDelayed(this, LOOK_MS);
        }
    };

    private static void start() {
        Item i = next;
        next = null;
        close();
        String no = not();
        op = no == null ? Sender.hold(i.on, i.off, i.every, i.most, true) : null;
        if (no == null && op == null) no = Sender.heldNot();
        if (no != null) {
            i.state = NOT_SENT;
            said = no;
            Said.keep(toldLong);
            return;
        }
        said = "";
        now = i;
        i.state = WAITING;
    }
}
