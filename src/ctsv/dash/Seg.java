package ctsv.dash;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.view.MotionEvent;
import android.view.View;

/** One choice out of a few in one outline, as in a row of Rows. At the right edge of its view, which takes the finger over its whole height. */
final class Seg extends View implements Spots.Has {
    interface Pick {
        void on(int i);
    }

    Pick pick;
    int value;
    /** this one takes a second tap, -1 = none does */
    int sure = -1;
    private static final String AGAIN = "Tap again";
    private boolean asks;
    /** the second tap counts until then: a timer alone comes too late when the radio is busy or asleep */
    private long asksUntil;
    private int down = -1;
    /** how high it is, what is free beside a word on both sides together, and how wide each one is at least */
    private final float high, beside, least;
    private final String[] choices;
    private final float[] x0, x1;
    private final Paint text, fill = new Paint(Paint.ANTI_ALIAS_FLAG), edge = Ui.stroke(1f, 0x4dffffff);
    private final Typeface on = Ui.face(500, 106), off = Ui.face(300, 106);
    private final RectF r = new RectF();
    private final Path clip = new Path();

    Seg(Context c, float k, String... choices) {
        this(c, 25f * k, 12.5f * k, 22f * k, Spots.FINGER, choices);
    }

    private Seg(Context c, float high, float size, float beside, float least, String[] choices) {
        super(c);
        this.high = high;
        this.beside = beside;
        this.least = least;
        this.choices = choices;
        x0 = new float[choices.length];
        x1 = new float[choices.length];
        text = Ui.paint(size, 300, 106, 0xffc9cbce, Paint.Align.CENTER);
    }

    /** As large as in a row of a list, for beside a title. */
    static Seg head(Context c, String... choices) {
        return new Seg(c, 52f, 22f, 40f, 84f, choices);
    }

    /** How wide it can become. */
    float wide() {
        float all = 2f;
        text.setTypeface(on);
        for (String t : choices) all += Math.max(least, text.measureText(t) + beside) + 1f;
        return all;
    }

    /** It waits for the second tap. */
    boolean asks() {
        return asks;
    }

    /** The first tap does not count any more: somebody may come back to the page much later. */
    void unsure() {
        down = -1;
        removeCallbacks(enough);
        if (asks) enough.run();
    }

    private final Runnable enough = new Runnable() {
        @Override
        public void run() {
            asks = false;
            invalidate();
        }
    };

    void set(int v) {
        unsure();
        if (v == value) return;
        value = v;
        invalidate();
    }

    @Override
    protected void onDraw(Canvas c) {
        c.scale(Ui.s, Ui.s);
        float w = getWidth() / Ui.s, h = high, top = (getHeight() / Ui.s - h) / 2f, total = 2f;
        for (int i = 0; i < choices.length; i++) {
            text.setTypeface(i == value ? on : off);
            // as wide as its longer word: nothing may move under the second tap
            x1[i] = Math.max(text.measureText(choices[i]), i == sure ? text.measureText(AGAIN) : 0f) + beside + (i > 0 ? 1f : 0f);
            x1[i] = Math.max(x1[i], least);
            total += x1[i];
        }
        r.set(w - total + 0.5f, top + 0.5f, w - 0.5f, top + h - 0.5f);
        clip.rewind();
        clip.addRoundRect(r, h / 2f, h / 2f, Path.Direction.CW);
        float x = w - total + 1f;
        for (int i = 0; i < choices.length; i++) {
            float sw = x1[i], from = x + (i > 0 ? 1f : 0f);
            x0[i] = x;
            x1[i] = x + sw;
            if (i == value) {
                c.save();
                c.clipPath(clip);
                fill.setColor(0xe0ffffff);
                c.drawRect(from, top, x + sw, top + h, fill);
                c.restore();
            } else if (i == sure && asks) {
                c.save();
                c.clipPath(clip);
                fill.setColor(Ui.alpha(Theme.cur.acc, 0.28f));
                c.drawRect(from, top, x + sw, top + h, fill);
                c.restore();
            } else if (i > 0 && i - 1 != value) {
                fill.setColor(0x29ffffff);
                c.drawRect(x, top + 1f, x + 1f, top + h - 1f, fill);
            }
            boolean again = i == sure && asks;
            text.setColor(i == value ? 0xff0b0c0d : again ? Ui.WHITE : 0xffc9cbce);
            text.setTypeface(i == value || again ? on : off);
            c.drawText(again ? AGAIN : choices[i], (from + x + sw) / 2f, top + h / 2f + text.getTextSize() * 0.36f, text);
            x += sw;
        }
        c.drawRoundRect(r, h / 2f, h / 2f, edge);
    }

    @Override
    public void spots(Spots to) {
        float all = getHeight() / Ui.s;
        for (int i = 0, n = choices.length; i < n; i++) {
            float a = x0[i] - (i == 0 ? 14f : 0f), b = x1[i] + (i == n - 1 ? 14f : 0f);
            to.add(choices[i], x0[i], (all - high) / 2f, x1[i] - x0[i], high, Math.max(0f, a), 0f, Math.min(getWidth() / Ui.s, b) - Math.max(0f, a), all);
        }
    }

    /** the choice under the finger, or -1 */
    private int at(MotionEvent e) {
        float x = e.getX() / Ui.s;
        int n = choices.length;
        if (e.getY() < 0f || e.getY() > getHeight()) return -1;
        for (int i = 0; i < n; i++) if (x >= x0[i] - (i == 0 ? 14f : 0f) && x < x1[i] + (i == n - 1 ? 14f : 0f)) return i;
        return -1;
    }

    /** A tap is down and up on the same choice, and the finger stays on it between. */
    @Override
    public boolean onTouchEvent(MotionEvent e) {
        switch (e.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                down = at(e);
                return down >= 0;
            case MotionEvent.ACTION_MOVE:
                if (at(e) != down) down = -1;
                return true;
            case MotionEvent.ACTION_UP:
                int i = at(e) == down ? down : -1;
                down = -1;
                if (i >= 0 && i != value) tapped(i);
                return true;
            default:
                down = -1;
                return true;
        }
    }

    private void tapped(int i) {
        long now = android.os.SystemClock.elapsedRealtime();
        if (i == sure && !(asks && now < asksUntil)) {
            unsure();
            asks = true;
            asksUntil = now + Traction.SURE_MS;
            postDelayed(enough, Traction.SURE_MS);
            invalidate();
            return;
        }
        set(i);
        if (pick != null) pick.on(i);
    }
}
