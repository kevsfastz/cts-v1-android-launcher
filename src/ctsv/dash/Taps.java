package ctsv.dash;

import java.util.HashMap;

/**
 * What has just come under the finger takes no tap yet: the second half of a double tap was meant for what stood there before, and it
 * would start a test nobody has read about. And when something else comes under a finger that is down already, that touch is over. All of
 * a touch that is dropped goes nowhere, also when the finger comes up later. It is about the place that has changed: "Stop" in its
 * corner works all the time, whatever comes and goes elsewhere on the page. The times are those of the touches themselves, so one from
 * before the page was even drawn is not taken for a late one. No Android in here.
 */
final class Taps {
    static final long QUIET_MS = 400L;
    /** as Android counts them */
    static final int DOWN = 0, UP = 1, CANCEL = 3;

    private static final class Place {
        String what;
        int[] is = {0, 0, 0, 0}, was = is;
        long at;

        boolean under(float x, float y) {
            return in(is, x, y) || in(was, x, y);
        }

        private static boolean in(int[] r, float x, float y) {
            return x >= r[0] && y >= r[1] && x < r[2] && y < r[3];
        }
    }

    private final HashMap<Object, Place> places = new HashMap<Object, Place>();
    private long from;
    /** nothing was on the screen yet; this touch is dropped; a finger is down, there */
    private boolean seen, drops, down;
    private float x, y;

    /** All of the page is another one from now on. */
    void news(long now) {
        from = now;
        seen = true;
        drops |= down;
    }

    /** It is on the screen. */
    void shows(long now) {
        if (!seen) news(now);
    }

    /** One button as it stands there now: its word and its place, left, top, right, bottom. what null = it is not there, or can't be tapped. */
    void place(Object button, String what, int[] at, long now) {
        Place p = places.get(button);
        if (p == null) {
            places.put(button, p = new Place());
            p.at = now - QUIET_MS;
            p.what = what;
            if (what != null) p.is = p.was = at;
            return;
        }
        boolean same = what == null ? p.what == null : what.equals(p.what) && java.util.Arrays.equals(at, p.is);
        if (same) return;
        p.was = p.is;
        if (what != null) p.is = at;
        p.what = what;
        p.at = now;
        if (down && p.under(x, y)) drops = true;
    }

    /** One part of a touch. False: it goes nowhere, and neither does the rest of it until the finger is up again. */
    boolean takes(int action, float x, float y, long at) {
        if (action == DOWN) {
            this.x = x;
            this.y = y;
            down = true;
            drops = !seen || at - from < QUIET_MS;
            for (Place p : places.values()) drops |= at - p.at < QUIET_MS && p.under(x, y);
        } else if (action == UP || action == CANCEL) down = false;
        return !drops;
    }
}
