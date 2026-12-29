package android.widget;

import android.os.SystemClock;

/** As on Android: a way in a time, or thrown with a speed. */
public class Scroller {
    private final android.animation.TimeInterpolator i;
    private int from, to, now;
    private long at, takes;
    private boolean done = true;

    public Scroller(android.content.Context c, android.animation.TimeInterpolator i) {
        this.i = i;
    }

    public boolean isFinished() {
        return done;
    }

    public void abortAnimation() {
        now = to;
        done = true;
    }

    public void startScroll(int x, int y, int dx, int dy, int ms) {
        from = now = y;
        to = y + dy;
        at = SystemClock.uptimeMillis();
        takes = Math.max(1, ms);
        done = false;
    }

    /** as far as Android would let it go, about */
    public void fling(int x, int y, int vx, int vy, int minX, int maxX, int minY, int maxY) {
        startScroll(x, y, 0, Math.max(minY, Math.min(maxY, y + vy / 4)) - y, 1000);
    }

    public int getFinalY() {
        return to;
    }

    public int getCurrY() {
        return now;
    }

    public boolean computeScrollOffset() {
        if (done) return false;
        float t = Math.min(1f, (SystemClock.uptimeMillis() - at) / (float) takes);
        now = from + Math.round((to - from) * i.getInterpolation(t));
        done = t >= 1f;
        return true;
    }
}
