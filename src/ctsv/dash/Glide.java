package ctsv.dash;

import android.os.SystemClock;
import android.view.View;

/**
 * The next picture of a hand that glides to its value. It is drawn when the hand has gone a pixel: on the glass of the radio that is 0.2 mm,
 * and from the seat nobody sees less. The last bit of the way takes it two seconds, and sixty pictures in each of them were the most the
 * launcher did on the road.
 */
final class Glide implements Runnable {
    /** so long it rests at most: a hand counts the time since its last picture up to a tenth of a second, and no more */
    static final int MOST_MS = 80;
    /** one picture of the screen takes that long */
    private static final double PICTURE_MS = 17.0;
    /** hands that rest come together at these times, so that one picture is enough for all of them */
    private static final int BEAT_MS = 33;
    /** so far it goes from one picture to the next, in pixels */
    static final float STEP = 1f;

    private final View v;

    Glide(View v) {
        this.v = v;
    }

    /** How long the next picture has time, in ms, 0 = none. left: how far the hand still has to go, in pixels; tau: how fast it goes, see Gauges.ease(). */
    static long rest(float left, float tau) {
        if (left <= STEP) return MOST_MS;
        double ms = -1000.0 * tau * Math.log(1.0 - STEP / left);
        return ms < PICTURE_MS ? 0L : Math.min(MOST_MS, (long) ms);
    }

    /** Only ever one is on its way: with every new value there would be one more of them. */
    void in(long ms) {
        v.removeCallbacks(this);
        if (ms <= 0L) v.postInvalidateOnAnimation();
        else v.postDelayed(this, beat(SystemClock.uptimeMillis(), ms));
    }

    /** A little sooner than that, together with the others; at least one picture later. */
    static long beat(long now, long ms) {
        long late = (now + ms) % BEAT_MS;
        return ms - late >= (long) PICTURE_MS ? ms - late : ms;
    }

    @Override
    public void run() {
        v.invalidate();
    }
}
