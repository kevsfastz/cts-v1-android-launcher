package ctsv.dash;

import android.os.SystemClock;

/** "Oil life" in Settings, Vehicle: the reset, which takes two taps, and what there is to say about it, for as long as it holds. Main thread. */
final class OilReset {
    private OilReset() {
    }

    static final long SURE_MS = 4000L;
    private static final long SAID_MS = 8000L;
    /** right after the key up to 32 of the launcher's own messages go first, half a second each with the cable */
    private static final long OUT_MS = 20000L;
    private static long armedAt, saidAt;
    private static String said = "";
    /** it is on its way: nobody knows yet whether it gets out */
    private static boolean waits;

    /** True: it waits for the second tap now. */
    static boolean tap() {
        long now = SystemClock.elapsedRealtime();
        if (armedAt == 0 || now - armedAt > SURE_MS) {
            armedAt = now;
            said = "";
            return true;
        }
        armedAt = 0;
        if (Car.moving()) not(Same.PARKED);
        else if (!Sender.oilLifeReset()) not(Sender.why());
        else {
            waits = true;
            say("Reset requested.");
        }
        return false;
    }

    /** It is on the wire. */
    static void sent() {
        if (!waits) return;
        waits = false;
        say("Reset sent.");
        Journal.note("oil life reset sent");
    }

    /** The car has begun to move meanwhile. */
    static void moves() {
        if (waits) not(Same.PARKED);
    }

    /** It did not go out. */
    private static void not(String why) {
        waits = false;
        say(why);
        Journal.note("oil life reset not sent: " + why);
    }

    private static void say(String s) {
        said = s;
        saidAt = SystemClock.elapsedRealtime();
    }

    /** The first tap does not count any more. */
    static void over() {
        armedAt = 0;
    }

    /** Nothing, or what the last tap came to. The number beside it is always what the car says. */
    static String line() {
        long ago = SystemClock.elapsedRealtime() - saidAt;
        if (waits && ago >= OUT_MS) {
            Sender.forget(Sender.OIL_RESET);
            not("Did not work. Try again.");
            // that was while nobody looked
            if (ago >= OUT_MS + SAID_MS) said = "";
        } else if (!said.isEmpty() && !waits && ago >= SAID_MS) said = "";
        return said;
    }

    /** "94%", or "--" while the car has not said it. */
    static String life() {
        return Float.isNaN(Car.oilLife) ? "--" : Math.round(Car.oilLife) + "%";
    }
}
