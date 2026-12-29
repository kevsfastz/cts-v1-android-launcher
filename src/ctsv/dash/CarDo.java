package ctsv.dash;

import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;

import java.util.Arrays;

/**
 * Car controls, only while the car is parked: all windows, the locks and the trunk. The locks and the trunk with the messages of
 * the car's own switches, the windows with a Tech 2's "Window Up/Down" of the four door modules, all recorded on a 2006 CTS-V.
 * One tap moves the windows all the way, and whatever ends it early stops them where they are. Main thread only.
 */
final class CarDo {
    private CarDo() {
    }

    /**
     * THE DIRECTION, only here. In the recordings of 12/24/2026 a door says 10 in its live data while the Tech 2 has "Window
     * Express Down" on, and 10 again for this DOWN, but 20 for this UP. Seen in the car on 12/26/2026, a 2006: down is down and up is up.
     *
     * Not Express Down itself: nobody ever ended it early, so it is not known whether the windows would stop then. These two do:
     * ended after 1.5 s and 2.4 s, the rear windows had 1.8 s and 0.9 s left to go when Express Down took them the rest of the way.
     */
    static final String UP = "20", DOWN = "10";

    static final int WINDOWS_DOWN = 0, WINDOWS_UP = 1, LOCK = 2, UNLOCK = 3, TRUNK = 4;
    static final String[] NAME = {"All windows down", "All windows up", "Lock", "Unlock", "Open trunk"};
    /** on the buttons, where the row says what it is about */
    static final String[] WORD = {"All down", "All up", "Lock", "Unlock", "Open"};
    static final String PARKED = Same.PARKED;

    /** the door modules */
    static final String[] DOOR = {"A0", "A1", "A2", "A3"};
    private static final String[] WHERE = {"the driver window", "the passenger window", "the left rear window", "the right rear window"};
    private static final String LOCK_ON = "8A C5 A4 A0 22", LOCK_OFF = "8A C5 A4 20 22", UNLOCK_ON = "8A C5 A4 A1 22", TRUNK_ON = "AA C7 A4 81 34";

    /** all the way down took 3.3 s on the battery, up may be slower; the lock switch was held for a third of a second */
    static final long WINDOWS_MS = 5000L;
    private static final long SHORT_MS = 300L, ANSWER_MS = 1500L, LOOK_MS = 50L;

    /** This one takes a while, and the next tap stops it. */
    static boolean moves(int what) {
        return what == WINDOWS_UP || what == WINDOWS_DOWN;
    }

    /** "" for the bytes takes back what was held there. */
    static String window(String door, String way) {
        return "6C " + door + " F1 AE 02 " + (way.isEmpty() ? "00 00" : way + " " + way) + " 00 00 00 00";
    }

    private static final java.util.regex.Pattern OURS = java.util.regex.Pattern.compile(
            "6C A[0-3] F1 AE 02 (00 00|" + UP + " " + UP + "|" + DOWN + " " + DOWN + ") 00 00 00 00|" + LOCK_ON + "|" + LOCK_OFF + "|" + UNLOCK_ON + "|" + TRUNK_ON);

    static boolean isOurs(String f) {
        return f != null && OURS.matcher(f).matches();
    }

    /** What lets one of them go. */
    static boolean isOff(String f) {
        return LOCK_OFF.equals(f) || (isOurs(f) && f.startsWith("6C") && f.endsWith("02 00 00 00 00 00 00"));
    }

    private static final Handler h = new Handler(Looper.getMainLooper());
    private static int now = -1;
    private static long since;
    private static Held.Op op;
    /** asked: the door has it and nothing else yet, so what it says now is about this. The end of it gets the same answer. */
    private static final boolean[] asked = new boolean[4], answered = new boolean[4], refused = new boolean[4];
    /** when a window was told to move, and when to stop again; 0 = it was not. A door that had less time than this in between owes no answer */
    private static final long[] toldAt = new long[4], endAt = new long[4];
    private static final long TIME_MS = 300L;
    /** how it went, in words, or "" */
    static String said = "";
    private static final Runnable toldLong = new Runnable() {
        @Override
        public void run() {
            said = "";
        }
    };
    /** and the same as a number: it did not begin, the car answered, it said nothing, or something ended it */
    static final int NOT = 0, ANSWERED = 1, SILENT = 2, ENDED = 3;
    static int went;

    /** What is being done, or -1. */
    static int now() {
        return now;
    }

    /** Why nothing of this is possible now, in words, or null. */
    static String not() {
        String no = Sender.sendNot();
        // said before the tap, here and on the phone: a button that looks possible and never works helps nobody
        return no != null ? no : Car.moving() ? PARKED : Sender.asideNot();
    }

    static void start(int what) {
        start(what, 0);
    }

    /** within: what moves stops as soon as Sender.heldAlive(op()) was not said for so many ms; 0 = nobody has to. */
    static void start(int what, long within) {
        if (now >= 0) return;
        said = "";
        went = NOT;
        String no = what < 0 || what >= NAME.length ? "The launcher does not know this." : not();
        op = no == null ? hold(what, within) : null;
        if (no == null && op == null) no = Sender.heldNot();
        if (no != null) {
            said = no;
            Said.keep(toldLong);
            return;
        }
        now = what;
        since = SystemClock.elapsedRealtime();
        Arrays.fill(asked, false);
        Arrays.fill(answered, false);
        Arrays.fill(refused, false);
        Arrays.fill(toldAt, 0L);
        Arrays.fill(endAt, 0L);
        Journal.note("car controls: " + NAME[what]);
        Trace.begin(NAME[what]);
        Arrays.fill(againAt, 0L);
        h.removeCallbacks(look);
        h.postDelayed(look, LOOK_MS);
    }

    /** What it does in the car now, for whoever has to keep it going. */
    static Held.Op op() {
        return op;
    }

    private static Held.Op hold(int what, long within) {
        if (what == LOCK) return Sender.hold(LOCK_ON, LOCK_OFF, 0, SHORT_MS, true);
        // the car's own switches never said "let go" for these two
        if (what == UNLOCK) return Sender.hold(UNLOCK_ON, null, 0, SHORT_MS, true);
        if (what == TRUNK) return Sender.hold(TRUNK_ON, null, 0, SHORT_MS, true);
        if (!moves(what)) return null;
        String[] on = new String[4], off = new String[4];
        for (int i = 0; i < 4; i++) {
            on[i] = window(DOOR[i], what == WINDOWS_UP ? UP : DOWN);
            off[i] = window(DOOR[i], "");
        }
        return Sender.hold(on, off, 0, WINDOWS_MS, true, false, within, "the phone was not heard any more");
    }

    /** Stop: the windows stay where they are. */
    static void halt() {
        if (moves(now)) Sender.letGo(op, "");
    }

    /** The page was left, or something more important came up. */
    static void stop(String why) {
        if (now < 0) return;
        Sender.letGo(op, why);
        over("Stopped: " + why + ".", ENDED);
    }

    /** One of ours is on the wire. The answer to it comes after this. */
    static void sent(String f) {
        if (!moves(now)) return;
        for (int i = 0; i < 4; i++) if (f.startsWith("6C " + DOOR[i] + " F1 AE 02")) {
            asked[i] = !isOff(f);
            if (!asked[i]) {
                if (endAt[i] == 0) endAt[i] = SystemClock.elapsedRealtime();
            } else if (toldAt[i] == 0) toldAt[i] = SystemClock.elapsedRealtime();
        }
    }

    static void heard(String b) {
        if (now < 0) return;
        if (moves(now)) {
            for (int i = 0; i < 4; i++) {
                if (!asked[i]) continue;
                if (b.startsWith("6C F1 " + DOOR[i] + " EE 02")) answered[i] = true;
                else if (b.startsWith("6C F1 " + DOOR[i] + " 7F AE")) refused[i] = true;
            }
        } else if (b.startsWith(now == LOCK ? "6A C4 42 8A" : now == UNLOCK ? "6A C4 42 8B" : "AA C7 42 A1")) answered[0] = true;
    }

    private static final Runnable look = new Runnable() {
        @Override
        public void run() {
            if (now < 0) return;
            look();
            if (now >= 0) h.postDelayed(this, LOOK_MS);
        }
    };

    private static void look() {
        String no = Sender.sendNot();
        if (no != null) {
            over(no, ENDED);
            return;
        }
        if (Sender.holding(op)) {
            if (moves(now)) again();
            return;
        }
        String why = op.why();
        if (!why.isEmpty()) {
            over("Stopped: " + why + ".", ENDED);
            return;
        }
        boolean wait = SystemClock.elapsedRealtime() - since < ANSWER_MS;
        if (moves(now)) {
            StringBuilder silent = new StringBuilder(), refusedBy = new StringBuilder();
            for (int i = 0; i < 4; i++) {
                StringBuilder s = refused[i] ? refusedBy : silent;
                // stopped so soon that it was never told, or had no time to say anything: that is no silence
                if (!refused[i] && (toldAt[i] == 0 || endAt[i] != 0 && endAt[i] - toldAt[i] < TIME_MS)) continue;
                if (refused[i] || !answered[i]) s.append(s.length() > 0 ? ", " : "").append(WHERE[i]);
            }
            if (refusedBy.length() == 0 && silent.length() > 0 && wait) return;
            if (refusedBy.length() > 0) over("The car said no for " + refusedBy + ".", NOT);
            else if (silent.length() == 0) over("", ANSWERED);
            else over("No answer from " + silent + ".", SILENT);
        } else if (answered[0]) over(now == LOCK ? "Locked." : now == UNLOCK ? "Unlocked." : "The trunk is open.", ANSWERED);
        else if (!wait) over(now == TRUNK ? "The car didn't say that the trunk opened. With the key on, the parking brake has to be set." : Same.NO_ANSWER, SILENT);
    }

    private static final long AGAIN_MS = 400L;
    /** when a door that had said nothing was told once more, 0 = it was not */
    private static final long[] againAt = new long[4];

    /**
     * Four of them answer one right after the other, some only after 160 ms, and then the cable is at the next one already and misses it
     * (12/26/2026: "No answer from the left rear window"). So a door that has said nothing is told the same once more while the windows still
     * move, alone, with nobody after it. Only its own yes counts: that it says something else is no sign that its window moves.
     */
    private static void again() {
        long last = 0;
        for (int i = 0; i < 4; i++) {
            if (toldAt[i] == 0) return;
            last = Math.max(last, Math.max(toldAt[i], againAt[i]));
        }
        long time = SystemClock.elapsedRealtime();
        if (time - last < AGAIN_MS) return;
        for (int i = 0; i < 4; i++) if (asked[i] && !answered[i] && !refused[i] && againAt[i] == 0) {
            if (Sender.heldAgain(op, i)) againAt[i] = time;
            return;
        }
    }

    private static void over(String how, int result) {
        went = result;
        Journal.note("car controls: " + NAME[now] + ": " + (how.isEmpty() ? "done" : how));
        now = -1;
        said = how;
        Said.keep(toldLong);
        h.removeCallbacks(look);
    }
}
