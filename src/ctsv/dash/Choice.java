package ctsv.dash;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.view.MotionEvent;
import android.view.View;

/** One out of two to four words, as in the settings, for a page of its own: k says how much larger than there. */
final class Choice extends View implements Spots.Has {
    private final String[] words;
    private final Widgets.Tap tap;
    private final Paint on, off, fill = new Paint(Paint.ANTI_ALIAS_FLAG), line = Ui.stroke(1f, 0x4dffffff);
    private final Path clip = new Path();
    private final RectF r = new RectF();
    /** where each word begins, and the end of the last one */
    private final float[] x;
    private final float k;
    private int value;

    Choice(Context c, float k, Widgets.Tap tap, String... words) {
        super(c);
        this.k = k;
        this.tap = tap;
        this.words = words;
        on = Ui.paint(12.5f * k, 500, 106, 0xff0b0c0d, Paint.Align.CENTER);
        off = Ui.paint(12.5f * k, 300, 106, 0xffc9cbce, Paint.Align.CENTER);
        x = new float[words.length + 1];
        // as wide as the heavier letters, so nothing moves when another one is chosen
        for (int i = 0; i < words.length; i++) x[i + 1] = x[i] + Math.max(Spots.FINGER, on.measureText(words[i]) + 22f * k);
    }

    float wide() {
        return x[words.length] + 2f;
    }

    float high() {
        return 25f * k;
    }

    void set(int v) {
        if (v == value) return;
        value = v;
        invalidate();
    }

    @Override
    protected void onDraw(Canvas c) {
        c.scale(Ui.s, Ui.s);
        // the view may be taller than what is drawn: easier to hit
        float top = (getHeight() / Ui.s - high()) / 2f, h = high(), round = h / 2f;
        r.set(0.5f, top + 0.5f, wide() - 0.5f, top + h - 0.5f);
        clip.rewind();
        clip.addRoundRect(r, round, round, Path.Direction.CW);
        for (int i = 0; i < words.length; i++) {
            boolean me = i == value;
            if (me) {
                c.save();
                c.clipPath(clip);
                fill.setColor(0xe0ffffff);
                c.drawRect(1f + x[i], top, 1f + x[i + 1], top + h, fill);
                c.restore();
            } else if (i > 0 && i - 1 != value) {
                fill.setColor(0x29ffffff);
                c.drawRect(1f + x[i], top + 1f, 2f + x[i], top + h - 1f, fill);
            }
            Paint p = me ? on : off;
            Paint.FontMetrics fm = p.getFontMetrics();
            c.drawText(words[i], 1f + (x[i] + x[i + 1]) / 2f, top + h / 2f - (fm.ascent + fm.descent) / 2f, p);
        }
        c.drawRoundRect(r, round, round, line);
    }

    @Override
    public void spots(Spots to) {
        float all = getHeight() / Ui.s, top = (all - high()) / 2f;
        for (int i = 0; i < words.length; i++) to.add(words[i], x[i], top, x[i + 1] - x[i], high(), x[i], 0f, x[i + 1] - x[i], all);
    }

    @Override
    public boolean onTouchEvent(MotionEvent e) {
        if (e.getAction() != MotionEvent.ACTION_UP) return true;
        float at = e.getX() / Ui.s;
        for (int i = 0; i < words.length; i++) {
            if (at < x[i] || at >= x[i + 1] + 2f || i == value) continue;
            set(i);
            tap.on(i);
            break;
        }
        return true;
    }
}
