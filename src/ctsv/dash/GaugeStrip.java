package ctsv.dash;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.view.MotionEvent;
import android.view.View;

import java.util.List;

/** The names of the gauge pages in a row. The one that is open is white with a line under it in the color of its look. */
final class GaugeStrip extends View implements Spots.Has {
    static final float X = 160f, W = 708f, H = 76f;
    private static final float FROM = 216f, TO = 838f, EDGE = 22f, GAP = 34f;
    /** where the names end when there are more: the arrow behind them takes a finger over 72 */
    private static final float LAST = X + W - Spots.FINGER - 4f;

    private String[] names = {};
    private boolean[] red = {};
    /** where each name begins and how wide it is; a name that does not fit whole is not drawn */
    private float[] at = {}, wide = {};
    private boolean moreLeft, moreRight, crowded;
    private int now;
    private int color = Ui.WHITE;
    /** the line slides to the new name */
    private float lineX, lineW, fromX, fromW;
    private ValueAnimator slide;
    private final Paint on = Ui.paint(21f, 500, 100, Ui.WHITE, Paint.Align.LEFT), off = Ui.paint(21f, 300, 100, GaugeParts.SOFT, Paint.Align.LEFT), dot = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Widgets.Tap tap;

    GaugeStrip(Context c, Widgets.Tap tap) {
        super(c);
        this.tap = tap;
        dot.setColor(Car.HOT_RED);
    }

    void set(List<GaugePages.Page> pages, int cur, int color, boolean slides) {
        int n = pages.size();
        names = new String[n];
        at = new float[n];
        wide = new float[n];
        if (red.length != n) red = new boolean[n];
        this.color = color;
        now = cur;
        float all = 0f;
        for (int i = 0; i < n; i++) {
            names[i] = pages.get(i).name();
            // also a name of one letter is wide enough for a finger, with what is free beside it
            wide[i] = Math.max(Spots.FINGER - GAP, (i == cur ? on : off).measureText(names[i]));
            at[i] = all;
            all += wide[i] + GAP;
        }
        all -= GAP;
        crowded = all > TO - FROM;
        float start = (FROM + TO) / 2f - all / 2f;
        if (crowded && n > 0) start = Math.max(LAST - all, Math.min(FROM + EDGE, (FROM + TO) / 2f - at[cur] - wide[cur] / 2f));
        moreLeft = moreRight = false;
        for (int i = 0; i < n; i++) {
            at[i] += start;
            moreLeft |= hiddenLeft(i);
            moreRight |= hiddenRight(i);
        }
        if (n == 0) return;
        if (slide != null) slide.cancel();
        fromX = lineX;
        fromW = lineW;
        if (!slides || lineW == 0f) {
            lineX = at[cur];
            lineW = wide[cur];
        } else {
            slide = ValueAnimator.ofFloat(0f, 1f);
            slide.setDuration(Ui.d(150));
            slide.addUpdateListener(new ValueAnimator.AnimatorUpdateListener() {
                @Override
                public void onAnimationUpdate(ValueAnimator va) {
                    float k = (Float) va.getAnimatedValue();
                    lineX = fromX + (at[now] - fromX) * k;
                    lineW = fromW + (wide[now] - fromW) * k;
                    invalidate();
                }
            });
            slide.start();
        }
        invalidate();
    }

    /** On the way to another name: the line goes along with the page, k = 0 to 1. */
    void between(int to, float k) {
        if (to < 0 || to >= at.length || now >= at.length) return;
        if (slide != null) {
            slide.cancel();
            slide = null;
        }
        // a name that is not seen: toward the end of the row where it is
        float x = hiddenLeft(to) ? FROM : hiddenRight(to) ? LAST - 30f : at[to], w = hiddenLeft(to) || hiddenRight(to) ? 30f : wide[to];
        lineX = at[now] + (x - at[now]) * k;
        lineW = wide[now] + (w - wide[now]) * k;
        invalidate();
    }

    private boolean hiddenLeft(int i) {
        return crowded && at[i] < FROM + EDGE - 0.5f;
    }

    private boolean hiddenRight(int i) {
        return crowded && at[i] + wide[i] > LAST + 0.5f;
    }

    /** A value on that page is over its limit. */
    void red(int i, boolean is) {
        if (i >= red.length || red[i] == is) return;
        red[i] = is;
        invalidate();
    }

    @Override
    protected void onDraw(Canvas c) {
        c.scale(Ui.s, Ui.s);
        c.translate(-X, 0f);
        for (int i = 0; i < names.length; i++) {
            if (hiddenLeft(i) || hiddenRight(i)) continue;
            c.drawText(names[i], at[i], 48.3f, i == now ? on : off);
            if (red[i]) c.drawCircle(at[i] + wide[i] + 7f, 33f, 4.5f, dot);
        }
        Gauge.pens().bar(c, lineX, 60f, lineW, 3f, color);
        if (moreLeft) GaugeParts.chevron(c, FROM + 6f, 41f, 14f, 2f, GaugeParts.SOFT, true);
        if (moreRight) GaugeParts.chevron(c, TO - 6f, 41f, 14f, 2f, GaugeParts.SOFT, false);
    }

    @Override
    public void spots(Spots to) {
        if (moreLeft) to.add("arrow left", FROM - X, 34f, 12f, 14f, 0f, 0f, FROM + EDGE - 4f - X, H);
        if (moreRight) to.add("arrow right", TO - 12f - X, 34f, 12f, 14f, LAST + 4f - X, 0f, Spots.FINGER, H);
        for (int i = 0; i < names.length; i++) if (!hiddenLeft(i) && !hiddenRight(i)) to.add(names[i], at[i] - X, 33f, wide[i], 20f, at[i] - GAP / 2f - X, 0f, wide[i] + GAP, H);
    }

    @Override
    public boolean onTouchEvent(MotionEvent e) {
        if (e.getAction() != MotionEvent.ACTION_UP) return true;
        float x = e.getX() / Ui.s + X;
        // each name is touched from halfway to its neighbors; the arrows go to the next one that is not seen
        if (moreLeft && x < FROM + EDGE - 4f) {
            for (int i = names.length - 1; i >= 0; i--) if (hiddenLeft(i)) {
                tap.on(i);
                return true;
            }
        }
        if (moreRight && x > LAST + 4f) {
            for (int i = 0; i < names.length; i++) if (hiddenRight(i)) {
                tap.on(i);
                return true;
            }
        }
        for (int i = 0; i < names.length; i++) {
            if (hiddenLeft(i) || hiddenRight(i) || x < at[i] - GAP / 2f || x >= at[i] + wide[i] + GAP / 2f) continue;
            if (i != now) tap.on(i);
            return true;
        }
        return true;
    }
}
