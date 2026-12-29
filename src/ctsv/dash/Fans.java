package ctsv.dash;

import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;

/**
 * The cooling fans for as long as the driver wants, low or high, 1 to 30 minutes. It goes on while other pages are open, and ends
 * with the time, with the key, when he ends it, and with the engine off at a low battery (see LowBattery). The engine computer
 * gives the fans back to itself about 5 s after the last word from us, so they never stay on because the launcher is gone.
 *
 * The Tech 2 lets them run for as long as somebody wants, but on a 2004 it ends them after four minutes: there and on a 2005, which
 * has the same engine, ours do too.
 *
 * Tried in the car on 12/25/2026, a 2006: low (relay 1) and high (all three), engine off. The bytes for 2004 and 2005 are from the
 * Tech 2's tables and were never sent to a car by us: tried() says so. Main thread only.
 */
final class Fans {
    private Fans() {
    }

    static final int OFF = 0, LOW = 1, HIGH = 2, LEAST = 1, MOST = 30, MOST_LS6 = 4;
    private static final long LOOK_MS = 250L, HANGS_MS = 5000L, FIND_MS = 3000L, ANSWER_MS = 1500L;
    private static final Handler h = new Handler(Looper.getMainLooper());
    private static int on = OFF, wanted = OFF, minutes;
    private static long until, since, sentAt;
    private static Held.Op op;
    /** the engine computer has said yes to what is wanted now */
    private static boolean answered;
    private static LowBattery battery;
    /** what a test or a job of the engine says that can't begin because of them: they go on while other pages are open */
    static final String BUSY = "The engine fans are on. Stop them first, on Car controls.";
    /** why it ended, or did not begin, in words, or "" */
    static String said = "";
    private static final Runnable toldLong = new Runnable() {
        @Override
        public void run() {
            said = "";
        }
    };

    static int on() {
        return on;
    }

    /** It is switched on, and the engine computer has said yes to it: until then the fans may not run. */
    static boolean runs() {
        return on != OFF && answered;
    }

    /** Whether the car has them back, see Sender.given(). */
    static int given() {
        return Sender.given(op);
    }

    /** What is left of it, in ms. */
    static long left() {
        return on == OFF ? 0 : Math.max(0, until - SystemClock.elapsedRealtime());
    }

    /** For how many minutes at most, in this car. Until the engine computer was heard the year says which engine it is. */
    static int most() {
        int year = ThisCar.year() > 0 ? ThisCar.year() : Engine.year;
        return Engine.way() == Engine.BODY || (Engine.way() == Engine.UNKNOWN && year > 0 && year < 2006) ? MOST_LS6 : MOST;
    }

    /** This was done in a car like this one before. */
    static boolean tried() {
        return Engine.way() != Engine.BODY;
    }

    private static TestList.Test test(int level) {
        String b = Engine.way() == Engine.CAN ? level == HIGH ? TestList.FANS : TestList.FAN : level == HIGH ? TestList.FANS_LS6 : TestList.FAN_LS6;
        return TestList.find("10", b, Engine.way());
    }

    /** Low or high for so many minutes. While they run already they go on with that, without a stop in between. */
    static void start(int level, int min) {
        if (level != LOW && level != HIGH) return;
        said = "";
        minutes = Math.max(LEAST, Math.min(most(), min));
        long now = SystemClock.elapsedRealtime();
        if (on != OFF && Engine.way() != Engine.UNKNOWN && Sender.turnEngine(op, test(level).on, minutes * 60000L)) {
            on = level;
            until = now + minutes * 60000L;
            answered = false;
            sentAt = 0;
            Journal.note("fans: " + (on == HIGH ? "high" : "low") + " for " + minutes + " min from now");
            return;
        }
        on = OFF;
        wanted = level;
        since = now;
        Engine.want(since + FIND_MS);
        h.removeCallbacks(look);
        look.run();
    }

    /** The other speed while they run, for the time that is left. */
    static void turn(int level) {
        if ((level != LOW && level != HIGH) || on == OFF || level == on || Engine.way() == Engine.UNKNOWN) return;
        if (Sender.turnEngine(op, test(level).on, Math.max(1, left()))) {
            on = level;
            answered = false;
            sentAt = 0;
        }
        Journal.note("fans: " + (on == HIGH ? "high" : "low") + " for what is left");
    }

    static void end(String why) {
        if (wanted == OFF && on == OFF) return;
        wanted = OFF;
        if (on == OFF) return;
        Sender.letGoEngine(op, why);
        over(why);
    }

    /** What ends everything: the key. */
    static void stop(String why) {
        end(why);
    }

    private static void over(String why) {
        on = OFF;
        said = why.isEmpty() ? "" : "Ended: " + why + ".";
        Said.keep(toldLong);
        Journal.note("fans: off" + (why.isEmpty() ? "" : ", " + why));
    }

    private static void begin() {
        long now = SystemClock.elapsedRealtime();
        if (Sender.sendNot() == null && Engine.asking() && now - since < FIND_MS) return;
        // the ones of before are being given back
        if (Sender.engineGiving() && Engine.not() == null && Sender.sendNot() == null && now - since < FIND_MS) return;
        String no = Sender.engineNot(), low = LowBattery.not(now);
        if (no == null && low != null) no = "Not now: " + low + ".";
        if (no == null) {
            TestList.Test t = test(wanted);
            // which engine it is may have been found out only now
            minutes = Math.min(most(), minutes);
            op = Sender.holdEngine(t.on, t.back, minutes * 60000L, HANGS_MS, "the launcher hangs");
            if (op == null) no = "Not now. Try again in a moment.";
        }
        if (no != null) {
            said = no;
            Said.keep(toldLong);
            wanted = OFF;
            return;
        }
        on = wanted;
        wanted = OFF;
        answered = false;
        sentAt = 0;
        until = now + minutes * 60000L;
        battery = new LowBattery(now);
        Journal.note("fans: " + (on == HIGH ? "high" : "low") + " for " + minutes + " min");
    }

    private static final Runnable look = new Runnable() {
        @Override
        public void run() {
            if (wanted != OFF) begin();
            if (on != OFF) look();
            if (wanted != OFF || on != OFF) h.postDelayed(this, LOOK_MS);
        }
    };

    private static void look() {
        long now = SystemClock.elapsedRealtime();
        if (!Sender.on(op)) {
            over(!op.why().isEmpty() ? op.why() : now >= until - LOOK_MS ? "" : "the engine computer took them back");
            return;
        }
        if (Sender.engineSent(op)) {
            if (sentAt == 0) sentAt = now;
            // on its own network it only counts as sent once it was answered
            answered |= Engine.way() == Engine.CAN;
        }
        String low = battery.look(now);
        if (low != null) end(low);
        else if (!answered && sentAt > 0 && now - sentAt >= ANSWER_MS) end("the engine computer did not answer");
        else Sender.heldAlive(op);
    }

    /** Every message of the body network: what the engine computer of 2004 and 2005 says to it. */
    static void heard(String bytes) {
        if (on == OFF || answered || Engine.way() != Engine.BODY || !Sender.engineSent(op) || !bytes.startsWith("6C F1 10 ")) return;
        String b = bytes.substring(9);
        if (b.startsWith("EE " + test(on).on.substring(12, 14))) answered = true;
        else if (b.startsWith("7F AE")) end("the engine computer said no (" + AskList.why(Integer.parseInt(b.substring(b.length() - 2), 16)) + ")");
    }
}
