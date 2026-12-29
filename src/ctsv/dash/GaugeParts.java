package ctsv.dash;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.os.SystemClock;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import java.util.ArrayList;

/** The small parts the setup pages of the gauges share. */
final class GaugeParts {
    private GaugeParts() {
    }

    static final int LABEL = 0xffd5d7da, LINE = 0xffc9d0d8, SOFT = 0xff9da0a4;
    private static final ArrayList<View> NONE = new ArrayList<View>();

    /** A line of text; y is the line it stands on. */
    static TextView text(ViewGroup to, String t, float size, int wght, int wdth, int color, float x, float y, float w) {
        TextView v = Ui.text(to.getContext(), t, size, wght, wdth, color);
        v.setSingleLine();
        // the letters stand as they do in what is drawn beside them
        v.getPaint().setSubpixelText(true);
        if (size == 24f && wdth == 118) v.setLetterSpacing(0.02f);
        to.addView(v, Ui.at(x, y - 1.135f * size, w, 1.6f * size));
        return v;
    }

    /** What a row is about: 24 high. */
    static TextView label(ViewGroup to, String t, float x, float y, float w) {
        return text(to, t, 24f, 300, 106, LABEL, x, y, w);
    }

    /** The quieter line under it. */
    static TextView note(ViewGroup to, String t, float x, float y, float w) {
        return text(to, t, 20f, 300, 100, SOFT, x, y, w);
    }

    static View rule(ViewGroup to, float x, float y, float w) {
        View v = new View(to.getContext());
        v.setBackgroundColor(0x1affffff);
        to.addView(v, Ui.at(x, y, w, 1f));
        return v;
    }

    static Widgets.Pill pill(LauncherActivity a, ViewGroup to, String t, float size, float x, float y, float w, float h, Runnable tap) {
        NONE.clear();
        Widgets.Pill p = a.pillIn(to, NONE, t, x, y, w, h, tap);
        // the last button would keep the whole launcher
        NONE.clear();
        p.big(size);
        return p;
    }

    /** One of these buttons can't be used now: it is seen, and does nothing. */
    static void can(View v, boolean yes) {
        v.setAlpha(yes ? 1f : 0.32f);
        v.setEnabled(yes);
        v.setClickable(yes);
    }

    static Seg seg(ViewGroup to, float right, float middle, float w, Seg.Pick pick, String... choices) {
        Seg s = new Seg(to.getContext(), 1.44f, choices);
        s.pick = pick;
        // each choice is as wide as a finger: five of them need more room than their words
        w = Math.max(w, s.wide());
        to.addView(s, Ui.at(right - w, middle - Spots.FINGER / 2f, w, Spots.FINGER));
        return s;
    }

    /** The look of a large tile or row. */
    static void tile(Canvas c, float x, float y, float w, float h, boolean on) {
        Paint f = Gauge.pens().fill, l = Gauge.pens().line;
        float in = on ? 0.8f : 0.5f;
        f.setColor(on ? Ui.alpha(Theme.cur.glow, 0.22f) : 0x09ffffff);
        l.setColor(on ? Theme.cur.acc : 0x2effffff);
        l.setStrokeWidth(on ? 1.6f : 1f);
        c.drawRect(x + in, y + in, x + w - in, y + h - in, f);
        c.drawRect(x + in, y + in, x + w - in, y + h - in, l);
    }

    /** A small arrow, its middle at x, y. */
    static void chevron(Canvas c, float x, float y, float high, float thick, int color, boolean left) {
        Paint l = Gauge.pens().round;
        l.setStrokeWidth(thick);
        l.setColor(color);
        float w = (left ? -1f : 1f) * high / 4f;
        c.drawLine(x - w, y - high / 2f, x + w, y, l);
        c.drawLine(x + w, y, x - w, y + high / 2f, l);
    }

    // ---------- the title of a page that was opened from another one ----------

    static final class Head extends View {
        private String t = "";
        private final Paint p = Ui.paint(24f, 250, 118, 0xfff2f3f4, Paint.Align.LEFT);

        Head(Context c, final Runnable back) {
            super(c);
            p.setLetterSpacing(0.02f);
            setOnClickListener(new OnClickListener() {
                @Override
                public void onClick(View v) {
                    back.run();
                }
            });
        }

        static Head in(ViewGroup to, String t, Runnable back) {
            Head h = new Head(to.getContext(), back);
            to.addView(h, Ui.at(0f, 0f, 460f, 76f));
            h.set(t);
            return h;
        }

        void set(String title) {
            t = PickSheet.fit(title, p, 494f);
            float w = 66f + p.measureText(t) + 24f;
            setLayoutParams(Ui.at(0f, 0f, w, 76f));
            invalidate();
        }

        @Override
        protected void onDraw(Canvas c) {
            c.scale(Ui.s, Ui.s);
            Paint l = Gauge.pens().round;
            l.setStrokeWidth(2f);
            l.setColor(0xfff2f3f4);
            c.drawLine(51f, 30.5f, 42f, 40f, l);
            c.drawLine(42f, 40f, 51f, 49.5f, l);
            c.drawText(t, 66f, 48.3f, p);
        }
    }

    // ---------- minus and plus ----------

    interface Steps {
        void by(int n);
    }

    /** A round button with a minus or a plus. As long as a finger is on it, it goes on, five times a second. */
    static final class Step extends View implements Spots.Has {
        private final int n;
        /** so much around the circle takes the finger too */
        private final float around;
        private final Steps to;
        private boolean down;
        private final Runnable again = new Runnable() {
            @Override
            public void run() {
                if (!down || !isEnabled()) return;
                to.by(n);
                postDelayed(this, 200);
            }
        };

        Step(Context c, int n, float around, Steps to) {
            super(c);
            this.around = around;
            this.n = n;
            this.to = to;
        }

        @Override
        public boolean onTouchEvent(MotionEvent e) {
            int a = e.getActionMasked();
            if (a == MotionEvent.ACTION_DOWN && isEnabled()) {
                down = true;
                to.by(n);
                postDelayed(again, 450);
            } else if (a == MotionEvent.ACTION_UP || a == MotionEvent.ACTION_CANCEL) {
                down = false;
                removeCallbacks(again);
            }
            invalidate();
            return down || a != MotionEvent.ACTION_DOWN;
        }

        @Override
        protected void onDetachedFromWindow() {
            down = false;
            removeCallbacks(again);
            super.onDetachedFromWindow();
        }

        @Override
        protected void onDraw(Canvas c) {
            c.scale(Ui.s, Ui.s);
            c.translate(around, around);
            float d = getWidth() / Ui.s - 2f * around, m = d / 2f, a = d * 0.17f;
            Gauge.Pens p = Gauge.pens();
            p.fill.setColor(down ? 0x24ffffff : 0x0dffffff);
            c.drawCircle(m, m, m - 0.5f, p.fill);
            p.line.setStrokeWidth(1f);
            p.line.setColor(0x33ffffff);
            c.drawCircle(m, m, m - 0.5f, p.line);
            p.round.setStrokeWidth(2.5f);
            p.round.setColor(Ui.TEXT);
            c.drawLine(m - a, m, m + a, m, p.round);
            if (n > 0) c.drawLine(m, m - a, m, m + a, p.round);
        }

        @Override
        public void spots(Spots to) {
            float all = getWidth() / Ui.s;
            if (isEnabled()) to.add(n > 0 ? "plus" : "minus", around, around, all - 2f * around, all - 2f * around, 0f, 0f, all, all);
        }
    }

    /** A value with its unit between a minus and a plus. */
    static final class Stepper extends android.widget.FrameLayout {
        private final Step less, more;
        private final Words words;

        private static final class Words extends View {
            String t = "", unit = "";
            private final Paint p;
            private final float under;

            Words(Context c, float size, int wght, float under) {
                super(c);
                p = Ui.paint(size, wght, 118, Ui.WHITE, Paint.Align.LEFT);
                this.under = under;
            }

            @Override
            protected void onDraw(Canvas c) {
                c.scale(Ui.s, Ui.s);
                float m = getWidth() / Ui.s / 2f, w = p.measureText(t), u = unit.isEmpty() || under > 0f ? 0f : 8f + Gauge.pens().capsWide(unit, 18f), y = getHeight() / Ui.s / 2f + 0.34f * p.getTextSize();
                c.drawText(t, m - (w + u) / 2f, y, p);
                if (!unit.isEmpty()) Gauge.pens().caps(c, unit, under > 0f ? m : m + (w + u) / 2f - u + 8f, under > 0f ? y + under : y, 18f, Gauge.LABEL, under > 0f ? Paint.Align.CENTER : Paint.Align.LEFT);
            }
        }

        /** d: how large the buttons are; under: the unit stands so far under the number, 0 = behind it */
        Stepper(Context c, float w, float d, float size, int wght, float under, Steps to) {
            super(c);
            float h = high(d, size, under), e = around(d), all = d + 2f * e;
            addView(words = new Words(c, size, wght, under), part(d + e, 0f, w - 2f * d, h));
            addView(less = new Step(c, -1, e, to), part(0f, (h - all) / 2f, all, all));
            addView(more = new Step(c, 1, e, to), part(w - d, (h - all) / 2f, all, all));
        }

        /** what such a button lacks on each side for a finger */
        private static float around(float d) {
            return Math.max(0f, (Spots.FINGER - d) / 2f);
        }

        private static float high(float d, float size, float under) {
            return Math.max(Math.max(d, Spots.FINGER), under > 0f ? 2f * (0.34f * size + under + 8f) : size * 1.4f);
        }

        private static LayoutParams part(float x, float y, float w, float h) {
            LayoutParams p = new LayoutParams(Ui.px(w), Ui.px(h));
            p.leftMargin = Ui.px(x);
            p.topMargin = Ui.px(y);
            return p;
        }

        static Stepper in(ViewGroup to, float x, float middle, float w, float d, float size, int wght, float under, Steps steps) {
            Stepper s = new Stepper(to.getContext(), w, d, size, wght, under, steps);
            float h = high(d, size, under);
            to.addView(s, Ui.at(x - around(d), middle - h / 2f, w + 2f * around(d), h));
            return s;
        }

        void set(String t, String unit) {
            words.t = t;
            words.unit = unit;
            words.invalidate();
        }

        void can(boolean yes) {
            setAlpha(yes ? 1f : 0.32f);
            less.setEnabled(yes);
            more.setEnabled(yes);
        }
    }

    // ---------- "Tap again" ----------

    /** A button that takes a second tap: the bar under it shows how long that counts. */
    static final class Sure extends View implements Spots.Has {
        /** where the button begins in it: what is over and under it takes the finger too */
        private float up;
        private final String word;
        private final Runnable first, then;
        private final float size, bar;
        private long until;
        private final Paint tp;
        private final RectF r = new RectF();

        /** first: the first tap was made (true) or does not count any more; may be null */
        Sure(Context c, String word, float size, float bar, Runnable changed, Runnable then) {
            super(c);
            this.word = word;
            this.size = size;
            this.bar = bar;
            this.first = changed;
            this.then = then;
            tp = Ui.paint(size, 300, 100, Ui.TEXT, Paint.Align.CENTER);
            setOnClickListener(new OnClickListener() {
                @Override
                public void onClick(View v) {
                    tapped();
                }
            });
        }

        static Sure in(ViewGroup to, String word, float x, float y, float w, float h, Runnable changed, Runnable then) {
            Sure s = new Sure(to.getContext(), word, 20f, h, changed, then);
            // the bar that runs out stands under it
            float all = Math.max(Spots.FINGER, h + 12f), top = Math.min(y, Spots.BAR - all);
            s.up = y - top;
            to.addView(s, Ui.at(x, top, w, all));
            return s;
        }

        @Override
        public void spots(Spots to) {
            if (isEnabled()) to.add(word, 0f, up, getWidth() / Ui.s, bar, 0f, 0f, getWidth() / Ui.s, getHeight() / Ui.s);
        }

        boolean asks() {
            return SystemClock.elapsedRealtime() < until;
        }

        void unsure() {
            boolean was = until != 0;
            until = 0;
            removeCallbacks(run);
            invalidate();
            if (was && first != null) first.run();
        }

        private void tapped() {
            if (asks()) {
                unsure();
                then.run();
                return;
            }
            until = SystemClock.elapsedRealtime() + Traction.SURE_MS;
            removeCallbacks(run);
            post(run);
            if (first != null) first.run();
        }

        private final Runnable run = new Runnable() {
            @Override
            public void run() {
                if (!asks()) {
                    unsure();
                    return;
                }
                invalidate();
                postDelayed(this, 250);
            }
        };

        @Override
        protected void drawableStateChanged() {
            super.drawableStateChanged();
            invalidate();
        }

        @Override
        protected void onDraw(Canvas c) {
            c.scale(Ui.s, Ui.s);
            c.translate(0f, up);
            boolean on = asks();
            float w = getWidth() / Ui.s, h = bar;
            Gauge.Pens p = Gauge.pens();
            r.set(0.5f, 0.5f, w - 0.5f, h - 0.5f);
            p.fill.setColor(on ? Ui.alpha(Theme.cur.glow, 0.28f) : isPressed() ? 0x24ffffff : 0x0dffffff);
            p.line.setStrokeWidth(1f);
            p.line.setColor(on ? Theme.cur.acc : 0x33ffffff);
            c.drawRoundRect(r, h / 2f, h / 2f, p.fill);
            c.drawRoundRect(r, h / 2f, h / 2f, p.line);
            tp.setTypeface(Ui.face(on ? 500 : 300, 100));
            tp.setColor(on ? Ui.WHITE : Ui.TEXT);
            c.drawText(on ? "Tap again" : word, w / 2f, h / 2f + size * 0.347f, tp);
            if (on) p.bar(c, 30f, h + 6f, (w - 60f) * (until - SystemClock.elapsedRealtime()) / Traction.SURE_MS, 4f, Theme.cur.acc);
        }
    }

    // ---------- a large switch ----------

    static final class Switch extends View {
        boolean on;
        private final RectF r = new RectF();

        Switch(Context c, final Runnable tap) {
            super(c);
            setOnClickListener(new OnClickListener() {
                @Override
                public void onClick(View v) {
                    on = !on;
                    invalidate();
                    tap.run();
                }
            });
        }

        void set(boolean is) {
            on = is;
            invalidate();
        }

        @Override
        protected void onDraw(Canvas c) {
            c.scale(Ui.s, Ui.s);
            float w = getWidth() / Ui.s, m = getHeight() / Ui.s / 2f;
            Gauge.Pens p = Gauge.pens();
            r.set(w - 81.5f, m - 19.5f, w - 0.5f, m + 19.5f);
            if (on) {
                p.fill.setColor(0xe0ffffff);
                c.drawRoundRect(r, 20f, 20f, p.fill);
            }
            p.line.setStrokeWidth(1f);
            p.line.setColor(on ? Ui.WHITE : 0x6bffffff);
            c.drawRoundRect(r, 20f, 20f, p.line);
            p.fill.setColor(on ? 0xff0b0c0d : 0x8cffffff);
            c.drawCircle(on ? w - 20f : w - 62f, m, 13f, p.fill);
        }
    }
}
