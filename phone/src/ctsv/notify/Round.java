package ctsv.notify;

import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.os.SystemClock;
import android.view.Gravity;
import android.view.HapticFeedbackConstants;
import android.view.MotionEvent;
import android.view.View;
import android.widget.ImageView;
import android.widget.LinearLayout;

/**
 * One of the five round controls on Home. What opens the car has to be held for half a second, so a touch in the pocket does
 * nothing; its ring fills meanwhile.
 */
final class Round extends LinearLayout {
    static final long HOLD_MS = 500L;

    private final Look k;
    private final String name;
    private final boolean held;
    private final Runnable act;
    private final Circle circle;
    private final ImageView icon;
    private final Look.Text word;
    private long downAt = -1;

    Round(Look k, int drawable, String name, boolean held, Runnable act) {
        super(k.c);
        this.k = k;
        this.name = name;
        this.held = held;
        this.act = act;
        setOrientation(VERTICAL);
        setGravity(Gravity.CENTER_HORIZONTAL);
        circle = new Circle();
        android.widget.FrameLayout f = new android.widget.FrameLayout(k.c);
        f.addView(circle, new android.widget.FrameLayout.LayoutParams(Look.FULL, Look.FULL));
        icon = k.icon(drawable, 28, k.text);
        f.addView(icon, new android.widget.FrameLayout.LayoutParams(k.dp(28), k.dp(28), Gravity.CENTER));
        addView(f, k.at(56, 56, 0));
        word = k.text(name, 13, 16, 400, k.soft);
        word.setSingleLine();
        // five of them share the width: larger text would only be cut off
        word.setTextSize(android.util.TypedValue.COMPLEX_UNIT_PX, Math.min(k.sp(13), k.px(13)));
        addView(word, k.at(Look.WRAP, Look.WRAP, 6));
        setClickable(true);
        setFocusable(true);
        setContentDescription(held ? name + ", hold" : name);
    }

    void can(boolean yes) {
        if (isEnabled() == yes && getAlpha() == (yes ? 1f : 0.34f)) return;
        setEnabled(yes);
        setAlpha(yes ? 1f : 0.34f);
        if (!yes) up(false);
    }

    private final class Circle extends View {
        private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final RectF r = new RectF();
        boolean lit;

        Circle() {
            super(k.c);
        }

        @Override
        protected void onDraw(Canvas c) {
            float one = k.px(1), m = getWidth() / 2f;
            p.setStyle(Paint.Style.FILL);
            p.setColor(downAt >= 0 ? k.press : k.fill);
            c.drawCircle(m, m, m, p);
            p.setStyle(Paint.Style.STROKE);
            p.setStrokeWidth(one);
            p.setColor(lit ? k.accent : k.edge);
            c.drawCircle(m, m, m - one / 2, p);
            if (!held || downAt < 0) return;
            float part = Math.min(1f, (SystemClock.uptimeMillis() - downAt) / (float) HOLD_MS);
            p.setStrokeWidth(2 * one);
            p.setColor(k.accent);
            p.setStrokeCap(Paint.Cap.ROUND);
            r.set(one, one, getWidth() - one, getHeight() - one);
            c.drawArc(r, -90, 360 * part, false, p);
            postInvalidateOnAnimation();
        }
    }

    private final Runnable full = new Runnable() {
        @Override
        public void run() {
            if (downAt < 0) return;
            performHapticFeedback(HapticFeedbackConstants.CONFIRM);
            up(true);
        }
    };

    private void up(boolean done) {
        removeCallbacks(full);
        boolean was = downAt >= 0;
        downAt = -1;
        circle.invalidate();
        if (was && done) act.run();
    }

    @Override
    public boolean onTouchEvent(MotionEvent e) {
        if (!isEnabled()) return true;
        switch (e.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                downAt = SystemClock.uptimeMillis();
                circle.invalidate();
                // a page that scrolls would take the finger away
                getParent().requestDisallowInterceptTouchEvent(held);
                if (held) postDelayed(full, HOLD_MS);
                return true;
            case MotionEvent.ACTION_MOVE:
                if (e.getX() < 0 || e.getY() < 0 || e.getX() > getWidth() || e.getY() > getHeight()) up(false);
                return true;
            case MotionEvent.ACTION_UP:
                boolean on = downAt >= 0;
                if (on && held) say("Hold", k.text, false, 2000);
                up(!held);
                return true;
            default:
                up(false);
                return true;
        }
    }

    /** For a screen reader: its double tap is meant. */
    @Override
    public boolean performClick() {
        super.performClick();
        if (isEnabled()) act.run();
        return true;
    }

    private final Runnable back = new Runnable() {
        @Override
        public void run() {
            word.say(name);
            word.color(k.soft);
            circle.lit = false;
            circle.invalidate();
        }
    };

    /** Another word for a moment: Sent, No answer. */
    void say(String s, int color, boolean lit, long ms) {
        removeCallbacks(back);
        word.say(s);
        word.color(color);
        circle.lit = lit;
        circle.invalidate();
        postDelayed(back, ms);
    }
}
