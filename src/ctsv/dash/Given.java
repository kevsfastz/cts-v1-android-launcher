package ctsv.dash;

import android.os.SystemClock;

/**
 * Whether the car has something back that a page had switched on, as the page says it: "Switching off" until the computer has said so,
 * then "off". A computer that says nothing at all any more lets go by itself about five seconds after the last "we are here": the page
 * waits a little longer than that, and then it says that it does not know. Main thread only, no Android in here.
 */
final class Given {
    static final long MOST_MS = 6000L;
    private long since;

    /** Something was switched on, or is again. */
    void on() {
        since = 0;
    }

    /** is: Sender.given() of it. Held.GIVING, Held.GIVEN or Held.UNSAID. */
    int now(int is) {
        long time = SystemClock.elapsedRealtime();
        if (since == 0) since = time;
        return is == Held.GIVING && time - since >= MOST_MS ? Held.UNSAID : is;
    }
}
