package android.animation;

import android.os.*;

public class ValueAnimator extends Animator {
    private AnimatorListenerAdapter end;
    private float part;

    public void addListener(AnimatorListenerAdapter a) {
        end = a;
    }

    public float getAnimatedFraction() {
        return part;
    }

    public interface AnimatorUpdateListener {
        void onAnimationUpdate(ValueAnimator a);
    }
    public static int running;
    private static final Handler H = new Handler(Looper.getMainLooper());
    private float from, to, now;
    private long dur = 300, delay, at;
    private TimeInterpolator how;
    private AnimatorUpdateListener l;
    private boolean on;

    public static ValueAnimator ofFloat(float... f) {
        ValueAnimator a = new ValueAnimator();
        a.from = f[0];
        a.to = f[1];
        return a;
    }

    public ValueAnimator setDuration(long d) {
        dur = d;
        return this;
    }

    public void setStartDelay(long d) {
        delay = d;
    }

    public void setInterpolator(TimeInterpolator i) {
        how = i;
    }

    public void addUpdateListener(AnimatorUpdateListener x) {
        l = x;
    }

    public Object getAnimatedValue() {
        return now;
    }

    private final Runnable step = new Runnable() {
        public void run() {
            if (!on) return;
            float t = Math.min(1f, Math.max(0f, (SystemClock.now - at) / (float) Math.max(1, dur)));
            part = how == null ? t : how.getInterpolation(t);
            now = from + (to - from) * part;
            if (l != null) l.onAnimationUpdate(ValueAnimator.this);
            if (t < 1f) H.postDelayed(this, 16);
            else {
                on = false;
                running--;
                if (end != null) end.onAnimationEnd(ValueAnimator.this);
            }
        }
    };

    public void start() {
        on = true;
        running++;
        at = SystemClock.now + delay;
        H.postDelayed(step, delay);
    }

    public void cancel() {
        boolean was = on;
        if (on) running--;
        on = false;
        H.removeCallbacks(step);
        if (was && end != null) end.onAnimationEnd(this);
    }
}
