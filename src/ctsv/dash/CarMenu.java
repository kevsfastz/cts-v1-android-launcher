package ctsv.dash;

import android.os.Handler;
import android.os.Looper;

import java.util.Arrays;
import java.util.Locale;

/**
 * The car's own settings for locks, lights, seats and mirrors: the factory radio's "Feature Programming" menu. They are
 * kept in the car's modules, so they outlive the radio, but only a radio can change them. The messages were recorded
 * from a factory radio, every setting changed and put back. Each one is read first, only its own bit is changed, and it
 * counts as saved when the module says so itself. Only while the car is parked.
 */
final class CarMenu {
    private CarMenu() {
    }

    static final int TWILIGHT = 0, SEAT = 1, LIGHTS = 2, DOORS = 3, DELAYED = 4, WINDOW = 5, MIRROR = 6, HORN = 7, N = 8;

    /** how long the headlights stay on, in seconds */
    static final int[] SECONDS = {0, 15, 30, 60, 90, 120, 150, 180};
    static final int FLASH_UNLOCK = 0x10, FLASH_LOCK = 0x20, LIGHTS_UNLOCK = 0x40;
    static final int RECALL_EXIT = 0x10, RECALL_UNLOCK = 0x20, RECALL_KEY = 0x40, AUTO_EXIT = 0x80, RECALLS = 0x70;
    static final int DOORS_NONE = 0x00, DOORS_DRIVER = 0x80, DOORS_ALL = 0xF0;

    /** the radio's questions, in its order */
    static final String[] ASK = {"A9 DA 80 10", "AB C8 80 31 22", "A9 DA 80 33", "A9 C4 80 31", "C9 C4 80 33", "E9 CA 80 31",
            "CB C2 80 31 1E", "A9 96 80 31"};

    /** what the car has, -1 = it has not said */
    static final int[] has = new int[N];

    static {
        Arrays.fill(has, -1);
    }

    static String status = "";
    static Runnable onChange;
    private static int item = -1, want;
    private static String sent;
    private static final Handler H = new Handler(Looper.getMainLooper());
    private static final long ANSWER_MS = 3000L;

    static boolean saving() {
        return item >= 0;
    }

    static boolean any() {
        for (int v : has) if (v >= 0) return true;
        return false;
    }

    /** The car sleeps or is not connected any more: what it had is not known until it says so again. */
    static void forget(String why) {
        if (item >= 0) {
            H.removeCallbacks(noAnswer);
            Sender.forget(sent);
            Journal.note("car menu: given up, " + why);
        }
        item = -1;
        askedAt = 0;
        H.removeCallbacks(quiet);
        H.removeCallbacks(still);
        Arrays.fill(has, -1);
        status = why;
        tell();
    }

    /** Once a second while the page is in front: as long as nothing is known it is asked again, so nobody has to open the page once more. */
    static void look() {
        long now = android.os.SystemClock.elapsedRealtime();
        if (told.over(saving() ? "" : status)) {
            status = "";
            tell();
        }
        if (!any() && !saving() && Sender.sendNot() == null && !Car.moving() && (askedAt == 0 || now - askedAt >= AGAIN_MS)) read();
    }

    private static final Said.Watch told = new Said.Watch();
    private static final long AGAIN_MS = 5000L;
    /** when it was asked last; 0 = not since the car went away */
    private static long askedAt;

    static void read() {
        if (saving()) return;
        if (Car.moving()) {
            forget(Same.PARKED);
            return;
        }
        // each one can be changed as soon as the car has said what it is now
        Arrays.fill(has, -1);
        boolean asked = true;
        askedAt = android.os.SystemClock.elapsedRealtime();
        for (String q : ASK) asked &= Sender.menu(q);
        if (!asked) status = Sender.why();
        else {
            status = "Reading from the car...";
            H.removeCallbacks(quiet);
            H.postDelayed(quiet, ANSWER_MS + 2000L);
        }
        tell();
    }

    private static final Runnable quiet = new Runnable() {
        @Override
        public void run() {
            if (!any()) {
                status = Sender.sendNot() == null ? "No answer. It is asked again." : "No answer. Turn the key on.";
                tell();
            }
        }
    };

    /** The message that sets this, or null when it cannot be right. */
    static String frame(int which, int v) {
        String x = String.format(Locale.US, "%02X", v & 0xFF);
        switch (which) {
            case TWILIGHT:
                return v == 0 ? "A8 DA 80 10 00" : "A8 DA 80 90 " + x;
            case SEAT:
                return "AA C8 80 31 22 " + x;
            case LIGHTS:
                return "A8 DA 80 33 " + x;
            case DOORS:
                return "A8 C4 80 31 00 F0 " + x + " F0 F0 F0";
            case DELAYED:
                return v != 0 ? "A8 C4 80 B3" : "A8 C4 80 33";
            case WINDOW:
                return "C8 CA 80 31 0" + (v != 0 ? 7 : 6) + " 07";
            case MIRROR:
                return "AA C2 80 31 1E 0" + (v != 0 ? 1 : 0);
            case HORN:
                return "A8 96 80 31 " + (v != 0 ? "80" : "00");
            default:
                return null;
        }
    }

    static void set(int which, int v) {
        if (saving() || has[which] < 0) return;
        if (Car.moving()) status = Same.PARKED;
        else if (v == has[which]) return;
        else {
            sent = frame(which, v);
            if (!Sender.menu(sent)) status = Sender.why();
            else {
                item = which;
                want = v;
                // from here on the line is about this one
                H.removeCallbacks(still);
                status = "Saving...";
                Journal.note("car menu: " + sent + ", it had " + String.format(Locale.US, "%02X", has[which]));
                H.removeCallbacks(noAnswer);
                H.postDelayed(noAnswer, ANSWER_MS);
            }
        }
        tell();
    }

    /** one switch in a byte that holds several */
    static void bit(int which, int mask, boolean on) {
        if (has[which] >= 0) set(which, on ? has[which] | mask : has[which] & ~mask);
    }

    private static final Runnable noAnswer = new Runnable() {
        @Override
        public void run() {
            Sender.forget(sent);
            // it may have taken it all the same, so it is asked again
            has[item] = LOST;
            Sender.menu(ASK[item]);
            item = -1;
            status = "No answer. Reading it again.";
            H.removeCallbacks(still);
            H.postDelayed(still, ANSWER_MS);
            Journal.note("car menu: no answer");
            tell();
        }
    };

    /** The car had this setting, and has not said what it is after a change that got no answer. */
    static final int LOST = -2;

    private static final Runnable still = new Runnable() {
        @Override
        public void run() {
            boolean lost = false;
            for (int v : has) lost |= v == LOST;
            if (!lost) return;
            status = "The car has not said what that setting is now. Open this page again to read it.";
            tell();
        }
    };

    static void heard(String bytes) {
        if (bytes == null || bytes.length() < 11) return;
        int which = -1, v = -1;
        try {
            if (bytes.startsWith("A8 DB 40 10 ") && bytes.length() == 14) {
                which = TWILIGHT;
                v = Integer.parseInt(bytes.substring(12), 16);
            } else if (bytes.startsWith("AA C9 A6 31 22 ") && bytes.length() == 17) {
                which = SEAT;
                v = Integer.parseInt(bytes.substring(15), 16);
            } else if (bytes.startsWith("A8 DB 40 33 ") && bytes.length() == 14) {
                which = LIGHTS;
                v = Integer.parseInt(bytes.substring(12), 16);
            } else if (bytes.startsWith("A8 C5 42 31 00 F0 ") && bytes.length() == 29 && bytes.endsWith(" F0 F0 F0")) {
                v = Integer.parseInt(bytes.substring(18, 20), 16);
                if (v == DOORS_NONE || v == DOORS_DRIVER || v == DOORS_ALL) which = DOORS;
            } else if (bytes.equals("A8 C5 42 B3") || bytes.equals("A8 C5 42 33")) {
                which = DELAYED;
                v = bytes.endsWith("B3") ? 1 : 0;
            } else if (bytes.equals("C8 CB A4 31 06 07") || bytes.equals("C8 CB A4 31 07 07")) {
                which = WINDOW;
                v = bytes.charAt(13) == '7' ? 1 : 0;
            } else if (bytes.equals("CA C3 A1 31 1E 01") || bytes.equals("CA C3 A1 31 1E 00")) {
                which = MIRROR;
                v = bytes.endsWith("01") ? 1 : 0;
            } else if (bytes.equals("A8 97 40 31 80") || bytes.equals("A8 97 40 31 00")) {
                which = HORN;
                v = bytes.endsWith("80") ? 1 : 0;
            }
        } catch (NumberFormatException e) {
            return;
        }
        if (which < 0) return;
        has[which] = v;
        if (which == item) {
            H.removeCallbacks(noAnswer);
            item = -1;
            status = v == want ? "Saved in the car." : "Not saved: the car kept what it had.";
            Journal.note("car menu: " + (v == want ? "saved" : "NOT saved") + ", " + bytes);
        } else if (!saving() && !status.startsWith("Saved") && !status.startsWith("Not saved")) status = "";
        tell();
    }

    private static void tell() {
        if (onChange != null) onChange.run();
    }
}
