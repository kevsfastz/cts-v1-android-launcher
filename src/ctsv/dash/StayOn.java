package ctsv.dash;

import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;

/**
 * "Radio stays on after key off": keeps the car's own relay for the time after the key is off (retained accessory power) closed
 * with a Tech 2's output test, said again every two seconds. It ends when the time is over, when the driver ends it, when the
 * key comes back on, when the car moves, at once when the battery is under 12.0 V, and when it can't be read for half a minute.
 * It only begins with a voltage of this moment.
 *
 * NOT KNOWN: whether the relay stays closed this way with the key off, and whether the radio hangs on that relay at all.
 * Until somebody has seen it hold, only a build with the car test page has it. Main thread only.
 */
final class StayOn {
    private StayOn() {
    }

    static final String ON = "6C 42 F1 AE 01 80 80 00 00 00 00", END = "6C 42 F1 AE 01 00 00 00 00 00 00";
    static final int[] MINUTES = {0, 10, 20, 30};
    static final double LEAST_VOLTS = 12.0;

    /** The setting as it was kept: one of MINUTES, and off for everything else. */
    static int picked(Object kept) {
        for (int m : MINUTES) if (kept instanceof Integer && (Integer) kept == m) return m;
        return 0;
    }

    static boolean isOurs(String f) {
        return ON.equals(f) || END.equals(f);
    }

    /** Only shown, and only done, where it can be tried. */
    static boolean here() {
        return CarTest.on;
    }

    /** the setting, 0 = off */
    static int minutes;

    private static final int RUN = 0x07, ACCESSORY = 0x06, CRANK = 0x08;
    private static final long AGAIN_MS = 2000L, LOOK_MS = 500L, ASK_MS = 15000L, UNREAD_MS = 32000L;
    /** a reading this young counts at the beginning; so long one is waited for; so long the reader goes on without a look at it */
    private static final long FRESH_MS = 5000L, BEGIN_MS = 6000L, HANGS_MS = 5000L;
    private static final Handler h = new Handler(Looper.getMainLooper());
    private static boolean on, wasOn;
    private static long since, until, askedAt, wantedAt;
    /** the key is off, and it begins as soon as the battery has said how it is */
    private static boolean wanted;
    private static Held.Op op;
    /** why the last one ended, in words, or "" */
    static String said = "";

    static boolean on() {
        return on;
    }

    /** What is left of it, in ms. */
    static long left() {
        return on ? Math.max(0, until - SystemClock.elapsedRealtime()) : 0;
    }

    /** The key's position, every time the car says a new one. On the way to off it passes accessory for a moment. */
    static void key(int position) {
        if (position == RUN || position == CRANK || position == ACCESSORY) {
            wanted = false;
            wasOn |= position != ACCESSORY;
            if (on && position != ACCESSORY) end("the key is on again");
            return;
        }
        if (wasOn && !on) begin();
        wasOn = false;
    }

    private static void begin() {
        said = "";
        if (minutes <= 0 || !here()) return;
        wanted = true;
        wantedAt = SystemClock.elapsedRealtime();
        askedAt = 0;
        h.removeCallbacks(look);
        look.run();
    }

    private static void not(String why) {
        wanted = false;
        said = "Not kept on: " + why + ".";
        Journal.note("stay on: " + said);
    }

    /** The battery has to say how it is first, and whatever was held when the key went off is let go first. */
    private static void tryIt() {
        long now = SystemClock.elapsedRealtime();
        double volts = CarLink.volts();
        boolean fresh = CarLink.voltsAt() > 0 && now - CarLink.voltsAt() < FRESH_MS && volts > 0;
        if (fresh && volts < LEAST_VOLTS) {
            not(String.format(java.util.Locale.US, "the battery is at %.1f V", volts));
            return;
        }
        long most = minutes * 60000L;
        if (fresh && !Sender.holding()) op = Sender.hold(new String[]{ON}, new String[]{END}, AGAIN_MS, most, true, true, HANGS_MS, "nobody looked at the battery");
        else {
            op = null;
            if (!fresh && (askedAt == 0 || now - askedAt >= 2000L) && Sender.question(Sender.VOLTAGE)) askedAt = now;
        }
        if (op == null) {
            if (now - wantedAt >= BEGIN_MS) not(fresh ? Sender.heldNot().replaceAll("\\.$", "") : "the battery can't be read");
            return;
        }
        wanted = false;
        on = true;
        since = SystemClock.elapsedRealtime();
        until = since + most;
        askedAt = 0;
        Journal.note("stay on: for " + minutes + " min" + String.format(java.util.Locale.US, ", battery %.2f V", volts));
    }

    /** The driver ends it, or something else does. */
    static void end(String why) {
        wanted = false;
        if (!on) return;
        Sender.letGo(op, why);
        ended(why);
    }

    /** The radio's own key signal: its power goes away all the same, so the relay does not hold it. */
    static void radioOff() {
        end("the radio lost its power all the same");
    }

    private static void ended(String why) {
        on = false;
        said = "Ended: " + why + ".";
        Journal.note("stay on: ended after " + (SystemClock.elapsedRealtime() - since) / 1000 + " s, " + why);
        h.removeCallbacks(look);
    }

    private static final Runnable look = new Runnable() {
        @Override
        public void run() {
            if (wanted) tryIt();
            else if (on) look();
            if (on || wanted) h.postDelayed(this, LOOK_MS);
        }
    };

    private static void look() {
        long now = SystemClock.elapsedRealtime(), readAt = Math.max(CarLink.voltsAt(), since);
        if (!Sender.holding(op)) {
            ended(!op.why().isEmpty() ? op.why() : now >= until ? "the time is over" : "the car does not listen any more");
            return;
        }
        if (!(CarLink.volts() >= LEAST_VOLTS)) end(String.format(java.util.Locale.US, "the battery is at %.1f V", CarLink.volts()));
        else if (now - readAt >= UNREAD_MS) end("the battery can't be read");
        else Sender.heldAlive(op);
        if (!on) return;
        if (askedAt == 0 || now - askedAt >= ASK_MS) {
            askedAt = now;
            Sender.question(Sender.VOLTAGE);
        }
    }
}
