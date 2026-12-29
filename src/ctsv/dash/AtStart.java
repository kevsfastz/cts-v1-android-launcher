package ctsv.dash;

import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;

/**
 * What the owner wants to happen every time the car starts, all off until he switches it on: the needles of the gauges sweep
 * once, and the car goes to the traction mode he has picked. Each once per start, and only while the car stands: once it rolls
 * nothing is changed any more, and the page says so. A start is one that was seen, or the first one after the key was off: a
 * connection that comes back in the middle of a drive is none. Main thread only.
 */
final class AtStart {
    private AtStart() {
    }

    static final int LEAVE = 0, TRACTION_OFF = 1, COMPETITIVE = 2, EVERYTHING_OFF = 3;
    static final String[] CHOICE = {"Leave it alone", "Traction off", "Competitive", "Everything off"};

    /** A Tech 2's "Display(s) Test" of the cluster: every segment, and all needles once around. */
    static final String SWEEP = "6C 60 F1 AE 01 60 60 00 00 00 00", SWEEP_END = "6C 60 F1 AE 01 00 00 00 00 00 00";

    static boolean isOurs(String f) {
        return SWEEP.equals(f) || SWEEP_END.equals(f);
    }

    /** The mode as it was kept in the settings. Whatever is not one of the four leaves the car alone. */
    static int picked(Object kept) {
        int v = kept instanceof Integer ? (Integer) kept : LEAVE;
        return v == TRACTION_OFF || v == COMPETITIVE || v == EVERYTHING_OFF ? v : LEAVE;
    }

    /** the settings */
    static int traction = LEAVE;
    static boolean sweep;

    interface Host {
        /** the glass is free, so what the car goes to can be seen: no start-up show, no reverse camera, no stop warning */
        boolean free();
    }

    /** the screen; without one nothing is changed, because nobody would see it */
    static Host host;

    interface Store {
        /** bits of what this start has had already, also after the launcher was started again in the middle of a drive */
        int done();

        void done(int bits);
    }

    static Store store;

    /** RAN, KEYED: since the key was off the engine was heard running, the key was heard on */
    private static final int SWEPT = 1, SET = 2, RAN = 4, KEYED = 8, RUN = 0x07, CRANK = 0x08;
    /** all of them */
    static final int BITS = 15;
    private static final long LOOK_MS = 200L, SWEEP_MS = 5000L, SWEEP_WITHIN_MS = 20000L, SETTLE_MS = 2000L, WITHIN_MS = 45000L, SAID_MS = 500L, LISTEN_MS = 1700L,
            SEEN_MS = 2000L, HOLD_MS = 5100L, TAPS_MS = 2500L;

    private static final Handler h = new Handler(Looper.getMainLooper());
    private static long keyAt = -1, engineAt = -1, sweepAt;
    private static Held.Op sweeping;
    private static boolean going;
    /** reader's thread too */
    private static volatile long listenUntil;
    /** how the traction mode of this start went, in words, or "" */
    static String said = "";
    private static final Runnable toldLong = new Runnable() {
        @Override
        public void run() {
            said = "";
        }
    };

    private static void tell(String how) {
        said = how;
        toldAt = SystemClock.elapsedRealtime();
        if (!how.isEmpty()) Said.keep(toldLong);
    }

    /** The brake computer has said later what it was not heard saying, see Traction.found(). */
    static void found(String was, String is) {
        if (said.equals(was)) tell(is);
    }

    private static long toldAt;
    /** a sentence about the button on the wheel comes a moment before the car says what that did */
    private static final long SAME_MS = 3000L;

    /** The owner has picked something else for the start: how the last one went is over. */
    static void picks() {
        if (!going) said = "";
    }

    /** The same when the car goes to another mode later on. */
    static void mode() {
        if (SystemClock.elapsedRealtime() - toldAt >= SAME_MS) picks();
    }

    /**
     * The brake computer says its mode twice, one second after the engine has started, and never again by itself. A cable does
     * not hear anything while it sends: the launcher keeps still for that moment.
     */
    static boolean listens(long now) {
        return now < listenUntil;
    }

    private static int done() {
        return store == null ? 0 : store.done();
    }

    private static void did(int bit) {
        if (store != null) store.done(done() | bit);
    }

    /** The key's position, every time the car says a new one. */
    static void key(int position) {
        if (position == RUN || position == CRANK) {
            if (keyAt < 0 && (done() & KEYED) == 0) {
                did(KEYED);
                said = "";
                keyAt = SystemClock.elapsedRealtime();
                look.run();
            }
        } else over();
    }

    /** The engine begins to run, or stops. first: that is only the first word about it, nobody has seen it change. */
    static void engine(boolean runs, boolean first) {
        // heard running again after the connection was away: this drive has had its start
        if (runs && first && (done() & RAN) != 0) return;
        if (sweeping != null) {
            // in the middle of it: the driver gets his gauges now, and the sweep once the engine has settled
            Sender.letGo(sweeping, "");
            sweeping = null;
            if (SystemClock.elapsedRealtime() - sweepAt < SEEN_MS && store != null) store.done(done() & ~SWEPT);
        }
        if (runs) {
            did(RAN);
            engineAt = SystemClock.elapsedRealtime();
            // the traction mode is said now, for whoever wants to know it
            Asks.hush(engineAt, LISTEN_MS);
            if (traction != LEAVE && (done() & SET) == 0) listenUntil = engineAt + LISTEN_MS;
            said = "";
            look.run();
        } else {
            engineAt = -1;
            if (going) Traction.stop("the engine stopped");
            // the brake computer is back in its own mode after every start of the engine
            if (store != null) store.done(done() & ~(SET | RAN));
        }
    }

    /** Something more important needs the car: a stop warning. */
    static void yield(String why) {
        Sender.letGo(sweeping, why);
        if (going) Traction.stop(why);
    }

    /** The button on the wheel: from now on this start belongs to the driver, also when what the car said to it was not heard. */
    static void button() {
        if (engineAt < 0 || traction == LEAVE || (done() & SET) != 0) return;
        leave("the driver has picked a mode himself");
    }

    /** The key is off, the car or the radio has said so: the next time is a new start. */
    static void over() {
        lost("the key is off");
        keyAt = engineAt = -1;
        if (store != null && done() != 0) store.done(0);
        h.removeCallbacks(look);
    }

    /** The car is not heard any more. It may have been switched off, or a plug is loose: what this start has had stays had. */
    static void lost(String why) {
        Sender.letGo(sweeping, why);
        if (going) Traction.stop(why);
        sweeping = null;
        going = false;
    }

    /** The car moves, also slowly. */
    private static boolean rolls() {
        return Car.moving() || CarLink.rolls();
    }

    private static final Runnable look = new Runnable() {
        @Override
        public void run() {
            h.removeCallbacks(this);
            if (look()) h.postDelayed(this, LOOK_MS);
        }
    };

    /** Returns whether there is still something to wait for. */
    private static boolean look() {
        long now = SystemClock.elapsedRealtime();
        if (going) {
            if (Traction.want() >= 0) return true;
            going = false;
            tell(rolls() && !Traction.said.isEmpty() ? droveOff(true) : Traction.said);
        }
        if (sweeping != null) {
            if (Sender.holding(sweeping)) return true;
            sweeping = null;
        }
        boolean ready = Sender.sendNot() == null && !Sender.holding() && host != null && host.free();
        boolean needles = sweep && keyAt >= 0 && (done() & SWEPT) == 0 && now - keyAt < SWEEP_WITHIN_MS;
        if (needles && ready && !rolls() && (engineAt < 0 || now - engineAt >= SETTLE_MS)) {
            did(SWEPT);
            sweeping = Sender.hold(SWEEP, SWEEP_END, 0, SWEEP_MS, true);
            if (sweeping != null) sweeping.byItself();
            if (sweeping == null && store != null) store.done(done() & ~SWEPT);
            sweepAt = now;
            return true;
        }
        if (traction == LEAVE || engineAt < 0 || (done() & SET) != 0) return needles;
        int mode = traction == EVERYTHING_OFF ? Car.STABILITY_OFF : traction == COMPETITIVE ? Car.COMPETITIVE : Car.TC_OFF;
        if (rolls()) {
            // nothing changes under somebody who drives
            did(SET);
            tell(droveOff(false));
            return needles;
        }
        if (now - engineAt >= WITHIN_MS) {
            // too late to change something under a driver who does not expect it any more
            leave(CarLink.tractionSaidAt() < engineAt - SAID_MS ? "the car did not say its traction mode"
                    : host != null && !host.free() ? "the launcher was not in front" : "it was not possible in time");
            return needles;
        }
        // what it said before the engine ran is over
        if (now - engineAt < SETTLE_MS || CarLink.tractionSaidAt() < engineAt - SAID_MS) return true;
        if (Car.traction != Car.TC_ON) {
            leave("the driver has picked a mode himself");
            return needles;
        }
        // nobody has heard yet that it stands: that is not known then, and not taken for granted
        if (!ready || Traction.want() >= 0 || CarLink.stands() <= 0) return true;
        // the button is not held while the air bag lamp goes out: before that, when it is through by then, or after it
        if (Sender.lampSoon(now, mode == Car.STABILITY_OFF ? HOLD_MS : TAPS_MS)) return true;
        did(SET);
        going = true;
        Traction.atStart(mode);
        return true;
    }

    /** began: the button was pressed already, so it may have got part of the way. Only what the car has said is told. */
    private static String droveOff(boolean began) {
        String how = !began ? "You drove off first, so nothing was changed."
                : !Traction.sure() ? "You drove off first, so it stopped. The traction lights in the cluster show what is off now."
                : Car.traction == Car.TC_ON ? "You drove off first, so everything stayed on."
                : "You drove off first, so it stopped at \"" + Traction.NAME[Car.traction] + "\"." + (Car.traction == Car.TC_OFF ? " Stability is still on." : "");
        Journal.note("at start: traction " + how);
        return how;
    }

    private static void leave(String why) {
        did(SET);
        tell("Left alone: " + why + ".");
        Journal.note("at start: traction " + said);
    }
}
