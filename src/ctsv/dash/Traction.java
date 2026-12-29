package ctsv.dash;

import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;

/**
 * Traction and stability control: does what a driver does with the button on the steering wheel, with the cluster's own two
 * messages, recorded on a 2006 CTS-V. One press turns traction control off, a second one within five seconds is competitive
 * driving, one more turns everything back on, and holding it for five seconds turns stability off.
 *
 * It starts from the mode the car says it is in, looks at what the car says after every press, and goes on from there. When the
 * car says nothing it lets go and stops: one more press on a guess could turn off what it was meant to turn on. Main thread only.
 */
final class Traction {
    private Traction() {
    }

    static final String PRESS = "88 2B 60 A0", LET_GO = "88 2B 60 20";
    static final String[] NAME = {"Everything on", "Traction off", "Competitive", "Everything off"};
    /** what each one means, as GM's owner manual has it (2006, pages 4-11 and 4-12) */
    static final String[] MEANS = {"Normal", "The wheels can spin, stability still catches a slide",
            "Traction is off, stability can still use the brakes to help you steer", "Traction and stability are both off"};

    static boolean isOurs(String f) {
        return PRESS.equals(f) || LET_GO.equals(f);
    }

    /** The cluster says a held button again this often. */
    static final long AGAIN_MS = 800L;
    /** The car needs 5.2 s; the shortest press on the wheel was a tenth of a second, and it answered every one within 80 ms. */
    private static final long HOLD_MS = 7000L, SHORT_MS = 150L, ANSWER_MS = 2000L, PAUSE_MS = 500L, ALL_MS = 25000L, LOOK_MS = 50L, OWN_MS = 300L;
    private static final int PRESSES = 5;
    /** a little less than what the car needs before it turns stability off */
    private static final long LONG_MS = 4500L;
    /** a second tap within this time counts */
    static final long SURE_MS = 4000L;

    private static final Handler h = new Handler(Looper.getMainLooper());
    private static int want = -1, before, presses;
    private static boolean pressed, holding, held, answered, byHand;
    /** the button of this one, as long as it is ours */
    private static Held.Op button;
    private static long startedAt, pressedAt, freeAt, armedAt;
    /** what the car said to the last press is all that can have happened, see sure() */
    private static boolean sure;
    private static int armed = -1;
    /** how the last one went, in words, or "" */
    static String said = "";
    private static final Runnable toldLong = new Runnable() {
        @Override
        public void run() {
            said = "";
        }
    };

    /** The mode it is on the way to, or -1. */
    static int want() {
        return want;
    }

    private static final long LOST_MS = 1000L;
    private static long lostAt;

    /**
     * The mode for the tag over the pages. What the car said once is nothing to show when something was missed since then; every press of
     * the button leaves that open for a tenth of a second, so it takes a whole one. Everything on has no tag, and neither has "nobody knows".
     */
    static int shown() {
        long now = SystemClock.elapsedRealtime();
        if (Car.demoNow() || CarLink.tractionKnown()) {
            lostAt = 0;
            return Car.traction;
        }
        if (lostAt == 0) lostAt = now;
        return now - lostAt >= LOST_MS ? Car.TC_ON : Car.traction;
    }

    /** the last press got no answer: nobody knows the mode, but the next one will say it, so the rows go on working */
    private static boolean silent;
    static final String SILENT = "No answer. The traction lights in the cluster show what is off. You can tap again.";

    static final String UNKNOWN = "The car hasn't said its traction mode yet. Press the button on the wheel once.";

    /** Why this mode can't be had now, in words, or null. */
    static String not(int mode) {
        String no = Sender.sendNot();
        if (no != null) return no;
        if (!CarLink.tractionKnown() && !silent) return UNKNOWN;
        return mode == Car.STABILITY_OFF && Car.moving() ? "Everything off only works while the car stands still." : null;
    }

    /** The mode that waits for its second tap, or -1. */
    static int armed() {
        if (armed >= 0 && SystemClock.elapsedRealtime() - armedAt >= SURE_MS) armed = -1;
        return armed;
    }

    /** How much of the time for the second tap is left, 1 to 0. */
    static float sureLeft() {
        return armed() < 0 ? 0f : 1f - (SystemClock.elapsedRealtime() - armedAt) / (float) SURE_MS;
    }

    static void disarm() {
        armed = -1;
        turn++;
    }

    private static void tell(String how) {
        said = how;
        if (!how.isEmpty()) Said.keep(toldLong);
    }

    /** One of the four buttons. Turning something off takes a second tap, turning everything on does not. demo: no car, only the screen. */
    static void tap(int mode, boolean demo) {
        int sure = armed();
        disarm();
        said = "";
        if (want < 0) asked = -1;
        if (want >= 0) {
            // a tap on any of them while it works: enough
            stop("you tapped again");
            return;
        }
        // what can't be had is said now, not after the second tap
        String no = demo ? null : not(mode);
        if (no == null && Car.traction == mode && (demo || CarLink.tractionKnown())) no = ALREADY;
        if (no != null) tell(no);
        else if (mode == Car.TC_ON && !demo && !CarLink.tractionKnown()) onlyIfOff();
        else if (mode != Car.TC_ON && sure != mode) {
            armed = mode;
            armedAt = SystemClock.elapsedRealtime();
            if (!demo) look21("");
        } else if (demo) {
            Car.setTraction(mode);
            said = "Demo data is on: only the screen changes.";
        } else {
            byHand = true;
            go(mode);
        }
    }

    /** the brake computer's packet about itself, for the log and for onlyIfOff() */
    private static final String PACKET = "28 2A0121";
    /** another one of these: whatever was asked before that is over */
    private static int turn;

    /**
     * Everything on, and the answer to the last press was missed: when everything is on already, one press more turns traction control off. So
     * the brake computer is asked first, see CarState.modeIn(). Without an answer nothing is pressed.
     */
    private static void onlyIfOff() {
        final int mine = turn;
        said = "Asking the car...";
        Asks.jobOnce(PACKET, new Asks.Heard() {
            @Override
            public void answer(String ask, int[] d, long at) {
                if (mine != turn || want >= 0) return;
                int is = CarState.modeIn(d);
                tell(is == Car.TC_ON ? ALREADY : is >= 0 ? "" : UNKNOWN);
                if (is <= Car.TC_ON) return;
                byHand = true;
                go(Car.TC_ON);
            }

            @Override
            public void no(String ask, String why) {
                if (mine == turn && want < 0) tell(UNKNOWN);
            }
        });
    }

    private static final String ALREADY = "The car is already in that mode.";

    /**
     * The mode the owner wants at every start: he has confirmed it when he picked it. Leaving a page does not stop it, but the
     * car has to stand all the time: nobody has touched anything, so nothing may change under somebody who drives.
     */
    static void atStart(int mode) {
        if (want >= 0) return;
        disarm();
        said = "";
        String no = CarLink.tractionKnown() ? not(mode) : UNKNOWN;
        if (no != null) {
            said = no;
            return;
        }
        byHand = false;
        go(mode);
    }

    private static void go(int mode) {
        want = mode;
        presses = 0;
        held = false;
        sure = true;
        startedAt = SystemClock.elapsedRealtime();
        Journal.note("traction: " + (CarLink.tractionKnown() ? NAME[Car.traction] : "not known") + ", asked for " + NAME[mode] + (packet.isEmpty() ? "" : ", the brake computer's packet 21 was " + packet));
        Trace.begin("traction");
        press();
        h.removeCallbacks(look);
        if (want >= 0) h.postDelayed(look, LOOK_MS);
    }

    /** The page with the buttons was left. */
    static void left(String why) {
        disarm();
        if (byHand) stop(why);
    }

    /** Something more important came up. The button is let go in any case. */
    static void stop(String why) {
        turn++;
        if (want < 0) return;
        over("Stopped: " + why + ".");
    }

    /** Every message of the button that comes in. Ours may come back from the adapter; one at another time is the driver's own. */
    static void heard(String bytes) {
        if (!isOurs(bytes) || SystemClock.elapsedRealtime() - Sender.heldAt() < OWN_MS) return;
        AtStart.button();
        turn++;
        if (want >= 0) stop("the button on the wheel was pressed");
    }

    private static void press() {
        // stability goes off from "everything on" only: from there the car has done it every time
        holding = want == Car.STABILITY_OFF && Car.traction == Car.TC_ON && CarLink.tractionKnown();
        // when it was not known whatever it says is news
        before = CarLink.tractionKnown() ? Car.traction : -1;
        answered = false;
        button = Sender.hold(PRESS, LET_GO, AGAIN_MS, holding ? HOLD_MS : ANSWER_MS, !byHand || want == Car.STABILITY_OFF);
        if (button != null && !byHand) button.byItself();
        if (button == null) {
            String no = not(want);
            over(no != null ? no : rolls() ? ROLLS : Sender.heldNot());
            return;
        }
        // from here on only what the car says to this press counts
        CarLink.tractionDoubt();
        sure = false;
        held |= holding;
        presses++;
        pressed = true;
        pressedAt = SystemClock.elapsedRealtime();
    }

    private static final Runnable look = new Runnable() {
        @Override
        public void run() {
            if (want < 0) return;
            look();
            if (want >= 0) h.postDelayed(this, LOOK_MS);
        }
    };

    private static void look() {
        long now = SystemClock.elapsedRealtime();
        String no = Sender.sendNot();
        if (no != null) {
            over(no);
            return;
        }
        if (!byHand && rolls()) {
            over(ROLLS);
            return;
        }
        if (pressed) {
            answered |= Car.traction != before && CarLink.tractionKnown();
            boolean enough = holding ? Car.traction == Car.STABILITY_OFF : answered && now - pressedAt >= SHORT_MS;
            if (!enough && !answered && now - pressedAt >= ANSWER_MS) {
                over(SILENT);
                silent = !held;
                return;
            }
            if (enough) Sender.letGo(button, "");
            else if (Sender.holding(button)) return;
            else if (!button.why().isEmpty()) {
                over("Stopped: " + button.why() + ".");
                return;
            }
            judge();
            pressed = false;
            freeAt = 0;
        }
        if (Sender.holding()) return;
        // a press on a guess could turn off what it is meant to turn on
        if (!CarLink.tractionKnown()) {
            over(held ? NOT_SAID + NAME[want] + "\". Press the button on the wheel once." : UNKNOWN);
            return;
        }
        if (Car.traction == want) {
            over("");
            return;
        }
        if (freeAt == 0) freeAt = now;
        if (now - freeAt < PAUSE_MS) return;
        if (held || presses >= PRESSES || now - startedAt >= ALL_MS) {
            over(stayed(want));
            return;
        }
        press();
    }

    private static String stayed(int mode) {
        return "The car stayed in \"" + NAME[Car.traction] + "\". It didn't go to \"" + NAME[mode] + "\".";
    }

    private static final String NOT_SAID = "The car didn't say that it went to \"";
    /** what the last one was to do, or -1 */
    private static int asked = -1;

    /** Nobody knew the mode, and the brake computer has said it now: a sentence that the car didn't say it is over. */
    static void found() {
        if (want >= 0 || !(said.equals(SILENT) || said.equals(UNKNOWN) || said.startsWith(NOT_SAID))) return;
        // the brake computer has the same answer for these two: whether it went there is not known
        if (asked == Car.COMPETITIVE && Car.traction == Car.TC_OFF) return;
        String was = said;
        silent = false;
        tell(asked < 0 || asked == Car.traction ? "" : stayed(asked));
        AtStart.found(was, said);
    }

    private static final String ROLLS = "Stopped: the car moves.";

    private static boolean rolls() {
        return Car.moving() || CarLink.rolls();
    }

    /** A short press does one thing, and the car has said which. One that was held for long may have turned stability off unheard. */
    private static void judge() {
        long held = SystemClock.elapsedRealtime() - pressedAt;
        sure = answered && (held < LONG_MS || Car.traction == Car.STABILITY_OFF);
        if (!sure && held >= LONG_MS) CarLink.tractionDoubt();
    }

    /** The mode on the screen is the one the last of these left the car in, or nothing was pressed at all. */
    static boolean sure() {
        return sure && CarLink.tractionKnown();
    }

    private static void over(String how) {
        if (pressed) judge();
        Sender.letGo(button, how);
        button = null;
        Journal.note("traction: " + (how.isEmpty() ? "the car says " + NAME[Car.traction] : how) + " (" + presses + (presses == 1 ? " press)" : " presses)"));
        asked = want;
        want = -1;
        pressed = silent = false;
        tell(how);
        h.removeCallbacks(look);
        look21("traction: the brake computer's packet 21 is ");
    }

    private static String packet = "";

    /** For the log: what the brake computer has in its packet about traction and stability, before a press and after the last one. Not for every mode is it known which bits those are. */
    private static void look21(final String note) {
        packet = "";
        if (Sender.sendNot() != null) return;
        Asks.once(PACKET, new Asks.Heard() {
            @Override
            public void answer(String ask, int[] data, long at) {
                if (note.isEmpty()) packet = Signals.hex(data);
                else {
                    Again.mode(data, at);
                    Journal.note(note + Signals.hex(data) + (CarLink.tractionKnown() ? ", " + NAME[Car.traction] : ""));
                }
            }

            @Override
            public void no(String ask, String why) {
            }
        });
    }
}
