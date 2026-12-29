package ctsv.dash;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.PixelFormat;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.view.Gravity;
import android.view.View;
import android.view.WindowManager;
import android.view.animation.DecelerateInterpolator;
import android.widget.FrameLayout;

import java.util.ArrayList;

/** Car warnings over another app. */
final class WarnOver {
    private static final float TOP = 46f, TALL = TOP + 74f;

    private final Context c;
    private final WindowManager wm;
    private final Handler h = new Handler(Looper.getMainLooper());
    private final ArrayList<Warn.Entry> queue = new ArrayList<Warn.Entry>();
    private FrameLayout bannerWin, stopWin;
    private ValueAnimator breath;
    private boolean busy;

    Warn.Entry stopOn;

    WarnOver(Context c) {
        this.c = c;
        wm = (WindowManager) c.getSystemService(Context.WINDOW_SERVICE);
    }

    private static WindowManager.LayoutParams window(int height, boolean touches, String title) {
        WindowManager.LayoutParams p = new WindowManager.LayoutParams(WindowManager.LayoutParams.MATCH_PARENT, height,
                WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE | WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN
                        | WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS | WindowManager.LayoutParams.FLAG_HARDWARE_ACCELERATED
                        | (touches ? WindowManager.LayoutParams.FLAG_FULLSCREEN : WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE),
                PixelFormat.TRANSLUCENT);
        p.gravity = Gravity.TOP | Gravity.START;
        p.windowAnimations = 0;
        p.setTitle(title);
        return p;
    }

    private void remove(View w) {
        try {
            if (w != null && w.getParent() != null) wm.removeView(w);
        } catch (RuntimeException e) {
            Journal.warn("warning window: " + e);
        }
    }

    void banner(Warn.Entry e) {
        queue.add(e);
        if (!busy) next();
    }

    private void next() {
        while (!queue.isEmpty()) {
            final Warn.Entry e = queue.remove(0);
            if (e.kind != Warn.LIGHT && !Warn.active.contains(e)) continue;
            try {
                show(e);
                return;
            } catch (RuntimeException x) {
                Journal.warn("warning banner over another app: " + x);
                remove(bannerWin);
            }
        }
        busy = false;
    }

    private void show(Warn.Entry e) {
        busy = true;
        final Widgets.Banner b = new Widgets.Banner(c);
        b.kind = e.kind == Warn.RED ? Widgets.Banner.RED : Warn.warning(e.kind) ? Widgets.Banner.AMBER : Widgets.Banner.LIGHT;
        b.title = e.text;
        // there is no room here for what helps
        b.detail = e.text.equals(Warn.AMP) ? "Open the launcher" : e.detail == null ? "" : e.detail;
        final FrameLayout win = new FrameLayout(c);
        win.addView(b, Ui.at(162f, TOP, 700f, 66f));
        bannerWin = win;
        // the banner stands lower by the margin of a higher screen, so the window reaches further down and it has further to go
        final int margin = Math.round(Ui.oy);
        final float off = -TALL * Ui.s - margin;
        b.setTranslationY(off);
        wm.addView(win, window(Ui.px(TALL) + margin, false, "CTS-V warning"));
        e.shown = true;
        Journal.debug("warning over another app: " + e.text);
        final int hold = e.kind == Warn.LIGHT ? 4000 : 3000;
        b.animate().translationY(0f).setDuration(Ui.d(400)).setInterpolator(new DecelerateInterpolator());

        h.postDelayed(new Runnable() {
            @Override
            public void run() {
                b.animate().translationY(off).setDuration(Ui.d(400));
            }
        }, 400 + hold);
        h.postDelayed(new Runnable() {
            @Override
            public void run() {
                remove(win);
                next();
            }
        }, 900 + hold);
    }

    void stop(Warn.Entry e, String l1, String l2, String value, String unit, String name) {
        endStop();
        queue.clear();
        final Widgets.Stop s = new Widgets.Stop(c);
        s.line1 = l1;
        s.line2 = l2;
        s.value = value;
        s.unit = unit;
        s.name = name;
        s.onAck = new Runnable() {
            @Override
            public void run() {
                endStop();
            }
        };
        stopWin = new FrameLayout(c);
        stopWin.addView(s, Ui.full());
        try {
            wm.addView(stopWin, window(WindowManager.LayoutParams.MATCH_PARENT, true, "CTS-V stop engine"));
        } catch (RuntimeException x) {
            Journal.warn("stop-engine warning over another app: " + x);
            stopWin = null;
            return;
        }
        stopOn = e;
        e.shown = true;
        Journal.debug("stop-engine warning over another app: " + e.text);
        final long t0 = SystemClock.uptimeMillis();
        breath = ValueAnimator.ofFloat(0f, 1f);
        breath.setDuration(1000);
        breath.setRepeatCount(ValueAnimator.INFINITE);
        breath.addUpdateListener(new ValueAnimator.AnimatorUpdateListener() {
            @Override
            public void onAnimationUpdate(ValueAnimator a) {
                s.setPulse(0.5f + 0.5f * (float) Math.sin((SystemClock.uptimeMillis() - t0) / 1000f * 5.2f));
            }
        });
        breath.start();
    }

    void endStop() {
        if (breath != null) breath.cancel();
        breath = null;
        remove(stopWin);
        stopWin = null;
        stopOn = null;
    }

    boolean busy() {
        return busy;
    }

    void close() {
        queue.clear();
        h.removeCallbacksAndMessages(null);
        remove(bannerWin);
        endStop();
        busy = false;
    }
}
