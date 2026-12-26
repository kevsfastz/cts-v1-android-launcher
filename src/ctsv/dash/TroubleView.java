package ctsv.dash;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.os.SystemClock;
import android.view.View;
import android.widget.FrameLayout;

/**
 * A reading in trouble over the Track page, in one of two looks: the reading as a large red gauge in the middle, or a red card. The
 * red light behind it is one picture that only gets stronger and weaker; nothing is drawn anew for that.
 */
final class TroubleView extends FrameLayout {
    /** from the top of the dial with its numbers to its middle */
    private static final float DIAL = 206f;
    static final int BAND = 0xffd61022, PALE = 0xffffe1de, ROSE = 0xffffb3ad;
    final int look;
    private final Glow red = new Glow(Car.HOT_RED);
    private final View shine, words, dial;
    private final Rest rest;
    private final FrameLayout card;

    private GaugeValue what;
    private double x = Double.NaN, revs = Double.NaN;
    private String says = "", line = "", num = "--";
    private long numOf = Long.MIN_VALUE + 1;
    private long since;
    private float pos;
    /** the yellow and red parts of the scale, 0 to 1 */
    private float redTo, redFrom = 1f, yellowTo, yellowFrom = 1f;
    private float[] fine, major;
    /** the numbers around the scale and at its ends, ready to draw */
    private String[] mark = {};
    private float[] markX = {}, markY = {};
    private String lo = "", hi = "", unit = "";

    TroubleView(Context c, GaugeValue[] five) {
        super(c);
        look = TrackSet.look;
        card = new FrameLayout(c);
        if (look == Trouble.CARD) {
            View dark = new View(c);
            dark.setBackgroundColor(0xb8000000);
            addView(dark, Ui.full());
        }
        shine = new Shine(c);
        words = new Words(c);
        dial = look == Trouble.BIG ? new Dial(c) : new Bar(c);
        if (look == Trouble.BIG) {
            addView(shine, Ui.full());
            rest = new Rest(c, five);
            rest.setAlpha(0.4f);
            addView(rest, Ui.full());
            addView(words, Ui.full());
            addView(dial, Ui.at(512f - 210f, 334f - DIAL, 420f, 176f + DIAL));
        } else {
            rest = null;
            card.addView(shine, Ui.full());
            card.addView(words, Ui.full());
            card.addView(dial, Ui.at(512f - 400f, 190f, 800f, 200f));
            addView(card, Ui.full());
        }
    }

    /** The page is on the glass: the red light is made beside the screen, so a warning is there at once. */
    void ready() {
        red.ready(-1);
    }

    void free() {
        removeCallbacks(breathe);
        red.free();
    }

    /** It has just begun: there at once, and full size a moment later. */
    void come() {
        since = SystemClock.elapsedRealtime();
        View v = look == Trouble.BIG ? dial : card;
        float from = look == Trouble.BIG ? 0.92f : 0.95f;
        v.animate().cancel();
        v.setPivotX((look == Trouble.BIG ? 210f : 512f + Ui.ox / Ui.s) * Ui.s);
        v.setPivotY((look == Trouble.BIG ? DIAL : 296f + Ui.oy / Ui.s) * Ui.s);
        v.setScaleX(from);
        v.setScaleY(from);
        v.animate().scaleX(1f).scaleY(1f).setDuration(Ui.d(look == Trouble.BIG ? 180 : 140));
        removeCallbacks(breathe);
        post(breathe);
    }

    private final Runnable breathe = new Runnable() {
        @Override
        public void run() {
            // it ends with the page, and when another app is in front
            if (!isShown() || getWindowVisibility() != VISIBLE) return;
            shine.setAlpha(Trouble.breath(SystemClock.elapsedRealtime() - since) * (look == Trouble.BIG ? 1f : 0.85f));
            postOnAnimation(this);
        }
    };

    @Override
    protected void onWindowVisibilityChanged(int v) {
        super.onWindowVisibilityChanged(v);
        removeCallbacks(breathe);
        if (v == VISIBLE) post(breathe);
    }

    void look(Trouble t, GaugeValue[] five, double[] all, double rpm) {
        if (t.what == null) return;
        boolean other = t.what != what;
        what = t.what;
        for (int i = 0; i < five.length; i++) if (five[i] == what) x = all[i];
        revs = rpm;
        String s = t.says(x, rpm), l = t.line(x, rpm);
        if (other || !s.equals(says) || !l.equals(line)) {
            says = s;
            line = l;
            zones();
            if (other) scale();
            words.invalidate();
            // the minimum of the oil has moved
            dial.invalidate();
        }
        long n = what.step(x);
        if (other || n != numOf) {
            numOf = n;
            num = what.text(x);
            dial.invalidate();
        }
        if (other) pos = what.at(x);
        if (rest != null) rest.look(all, other);
    }

    private void zones() {
        Limits.Range r = GaugeScale.range(what, null, revs);
        redTo = r == null || Double.isNaN(r.redLow) ? 0f : what.at(r.redLow);
        redFrom = r == null || Double.isNaN(r.redHigh) ? 1f : what.at(r.redHigh);
        yellowTo = r == null || Double.isNaN(r.yellowLow) ? redTo : Math.max(redTo, what.at(r.yellowLow));
        yellowFrom = r == null || Double.isNaN(r.yellowHigh) ? redFrom : Math.min(redFrom, what.at(r.yellowHigh));
    }

    private void scale() {
        double[] m7 = GaugeScale.marks(what, 7);
        mark = new String[m7.length];
        markX = new float[m7.length];
        markY = new float[m7.length];
        for (int i = 0; i < m7.length; i++) {
            double a = Math.toRadians(135 + 270 * what.at(m7[i]));
            mark[i] = what.end(m7[i]);
            markX[i] = 190f * (float) Math.cos(a);
            markY[i] = 190f * (float) Math.sin(a) + 6.5f;
        }
        lo = what.end(what.lo);
        hi = what.end(what.hi);
        unit = what.unit();
        if (fine != null) return;
        fine = new float[4 * 90];
        major = new float[4 * 11];
        int f = 0, m = 0;
        for (int i = 0; i <= 100; i++) {
            boolean big = i % 10 == 0;
            double a = Math.toRadians(135 + 2.7 * i);
            float[] to = big ? major : fine;
            int k = big ? m : f;
            to[k] = 156f * (float) Math.cos(a);
            to[k + 1] = 156f * (float) Math.sin(a);
            to[k + 2] = (big ? 168f : 162f) * (float) Math.cos(a);
            to[k + 3] = (big ? 168f : 162f) * (float) Math.sin(a);
            if (big) m += 4;
            else f += 4;
        }
    }

    /** The launcher's warning triangle, its middle at x, y. */
    static void sign(Canvas c, float x, float y, float k) {
        Paint l = Gauge.pens().round;
        l.setColor(Ui.WHITE);
        l.setStrokeWidth(2.2f * k);
        c.drawLine(x, y - 13f * k, x + 15f * k, y + 13f * k, l);
        c.drawLine(x + 15f * k, y + 13f * k, x - 15f * k, y + 13f * k, l);
        c.drawLine(x - 15f * k, y + 13f * k, x, y - 13f * k, l);
        l.setStrokeWidth(2.4f * k);
        c.drawLine(x, y - 3f * k, x, y + 5f * k, l);
        Gauge.pens().fill.setColor(Ui.WHITE);
        c.drawCircle(x, y + 9f * k, 1.6f * k, Gauge.pens().fill);
    }

    /** the light that breathes */
    private final class Shine extends View {
        Shine(Context c) {
            super(c);
        }

        @Override
        public boolean hasOverlappingRendering() {
            return false;
        }

        @Override
        protected void onDraw(Canvas c) {
            c.translate(Ui.ox, Ui.oy);
            c.scale(Ui.s, Ui.s);
            if (look == Trouble.BIG) {
                red.trouble(c);
                red.around(c, 36f, 82f, 952f, 62f, 0.75f);
            } else red.around(c, 107f, 95f, 810f, 402f, 1f);
        }
    }

    /** what is wrong, and whose number it is */
    private final class Words extends View {
        private final Paint big = Ui.paint(look == Trouble.BIG ? 26f : 32f, 500, 112, Ui.WHITE, Paint.Align.LEFT), small = Ui.paint(20f, 400, 100, PALE, Paint.Align.RIGHT),
                under = Ui.paint(22f, 300, 106, ROSE, Paint.Align.LEFT);
        private final RectF r = new RectF();
        private final Path head = new Path();

        Words(Context c) {
            super(c);
            big.setLetterSpacing(0.04f);
        }

        @Override
        protected void onDraw(Canvas c) {
            if (what == null) return;
            c.translate(Ui.ox, Ui.oy);
            c.scale(Ui.s, Ui.s);
            Gauge.Pens p = Gauge.pens();
            p.fill.setColor(BAND);
            if (look == Trouble.BIG) {
                r.set(40f, 86f, 984f, 140f);
                c.drawRoundRect(r, 8f, 8f, p.fill);
                sign(c, 78f, 112f, 1.1f);
                c.drawText(says, 112f, 123f, big);
                c.drawText(line, 962f, 121f, small);
                return;
            }
            r.set(112f, 100f, 912f, 492f);
            p.fill.setColor(0xff1a0504);
            c.drawRoundRect(r, 14f, 14f, p.fill);
            if (head.isEmpty()) {
                head.moveTo(112f, 186f);
                head.lineTo(112f, 114f);
                head.quadTo(112f, 100f, 126f, 100f);
                head.lineTo(898f, 100f);
                head.quadTo(912f, 100f, 912f, 114f);
                head.lineTo(912f, 186f);
                head.close();
            }
            p.fill.setColor(BAND);
            c.drawPath(head, p.fill);
            p.line.setStrokeWidth(1.6f);
            p.line.setColor(Car.HOT_RED);
            c.drawRoundRect(r, 14f, 14f, p.line);
            sign(c, 164f, 143f, 1.35f);
            c.drawText(says, 204f, 155f, big);
            c.drawText(line, 144f, 458f, under);
        }
    }

    /** the reading as a large red gauge */
    private final class Dial extends View {
        private final Paint n = Ui.paint(104f, 300, 118, Ui.WHITE, Paint.Align.CENTER);
        private final RectF o = new RectF(-142f, -142f, 142f, 142f), out = new RectF(-150f, -150f, 150f, 150f);
        private long last;

        Dial(Context c) {
            super(c);
        }

        @Override
        public boolean hasOverlappingRendering() {
            return false;
        }

        @Override
        protected void onDraw(Canvas c) {
            if (what == null || fine == null) return;
            long t = SystemClock.elapsedRealtimeNanos();
            float to = what.at(x);
            if (Math.abs(to - pos) > 0.001f) {
                pos += (to - pos) * Gauges.ease(last == 0L ? 0f : Math.min((t - last) / 1e9f, 0.1f), 0.2f);
                last = t;
                postInvalidateOnAnimation();
            } else last = 0L;
            c.scale(Ui.s, Ui.s);
            c.translate(210f, DIAL);
            Gauge.Pens p = Gauge.pens();
            p.line.setStrokeWidth(1f);
            p.line.setColor(0xff3a4048);
            c.drawLines(fine, p.line);
            p.line.setStrokeWidth(2f);
            p.line.setColor(Gauge.MARK);
            c.drawLines(major, p.line);
            p.scale.setTextSize(18f);
            p.scale.setColor(Gauge.FAINT);
            p.scale.setTextAlign(Paint.Align.CENTER);
            for (int i = 0; i < mark.length; i++) c.drawText(mark[i], markX[i], markY[i], p.scale);
            p.round.setStrokeWidth(11f);
            p.round.setColor(Gauge.TRACK);
            c.drawArc(o, 135f, 270f, false, p.round);
            zone(c, p, 0f, redTo, Car.HOT_RED);
            zone(c, p, redTo, yellowTo, Car.HOT_AMBER);
            zone(c, p, yellowFrom, redFrom, Car.HOT_AMBER);
            zone(c, p, redFrom, 1f, Car.HOT_RED);
            if (!Double.isNaN(x)) {
                float all = Math.max(0.5f, 270f * pos);
                c.save();
                c.rotate(135f);
                p.round.setColor(Ui.WHITE);
                p.round.setShader(Gauge.fade(all, 2));
                c.drawArc(o, 0f, all, false, p.round);
                p.round.setShader(null);
                c.rotate(270f * pos);
                Gauge.tip(c, p, 142f, 0f, 9f, Car.HOT_RED);
                c.restore();
            }
            n.setTextSize(num.length() > 3 ? 78f : 104f);
            c.drawText(num, 0f, 36f, n);
            p.caps(c, unit, 0f, 74f, 18f, PALE, Paint.Align.CENTER);
            p.caps(c, what.face, 0f, 158f, 18f, Gauge.NAME, Paint.Align.CENTER);
        }

        private void zone(Canvas c, Gauge.Pens p, float from, float to, int color) {
            if (to - from < 0.001f) return;
            p.line.setStrokeWidth(3f);
            p.line.setColor(color);
            c.drawArc(out, 135f + 270f * from, 270f * (to - from), false, p.line);
        }
    }

    /** the same on the card: very large, and a bar that says where it stands */
    private final class Bar extends View {
        private final Paint n = Ui.paint(190f, 250, 118, Ui.WHITE, Paint.Align.LEFT);

        Bar(Context c) {
            super(c);
        }

        @Override
        protected void onDraw(Canvas c) {
            if (what == null) return;
            c.scale(Ui.s, Ui.s);
            c.translate(-112f, -190f);
            Gauge.Pens p = Gauge.pens();
            n.setTextSize(190f);
            float w = n.measureText(num);
            if (w > 300f) {
                n.setTextSize(190f * 300f / w);
                w = 300f;
            }
            c.drawText(num, 142f, 362f, n);
            p.caps(c, unit, 142f + w + 14f, 362f, w > 230f ? 18f : 26f, ROSE, Paint.Align.LEFT);
            float bx = 542f, by = 296f, bw = 338f, bh = 18f, to = what.at(x);
            p.caps(c, what.face, bx, by - 34f, 18f, ROSE, Paint.Align.LEFT);
            p.bar(c, bx, by, bw, bh, 0xff3a1512);
            p.bar(c, bx + bw * redTo, by - 10f, bw * (yellowTo - redTo), 4f, Car.HOT_AMBER);
            p.bar(c, bx + bw * yellowFrom, by - 10f, bw * (redFrom - yellowFrom), 4f, Car.HOT_AMBER);
            p.bar(c, bx, by - 10f, bw * redTo, 4f, Car.HOT_RED);
            p.bar(c, bx + bw * redFrom, by - 10f, bw * (1f - redFrom), 4f, Car.HOT_RED);
            p.bar(c, bx, by, bw * to, bh, Car.HOT_RED);
            p.bar(c, bx + bw * to - 2f, by - 7f, 4f, bh + 14f, Ui.WHITE);
            p.scale.setTextSize(18f);
            p.scale.setColor(ROSE);
            p.scale.setTextAlign(Paint.Align.LEFT);
            c.drawText(lo, bx, by + bh + 28f, p.scale);
            p.scale.setTextAlign(Paint.Align.RIGHT);
            c.drawText(hi, bx + bw, by + bh + 28f, p.scale);
        }
    }

    /** the other readings step back; the engine speed takes the place of the one that moved to the middle */
    private final class Rest extends View {
        /** the engine speed, then oil temperature, coolant and transmission in their places */
        private final float[][] AT = {{176f, 226f}, {176f, 376f}, {848f, 226f}, {848f, 376f}};
        private final GaugeValue[] five;
        private final Paint n = Ui.paint(76f, 250, 118, Ui.WHITE, Paint.Align.LEFT);
        private final long[] of = new long[4];
        private final String[] name = new String[4], text = new String[4], unit = new String[4];

        Rest(Context c, GaugeValue[] five) {
            super(c);
            this.five = five;
        }

        void look(double[] all, boolean other) {
            boolean draw = other;
            for (int i = 0; i < 4; i++) {
                // the oil pressure takes the place the one in trouble has left
                int k = five[i] == what ? 0 : i;
                GaugeValue v = i == 0 || five[k] == what ? null : five[k];
                long s = i == 0 ? Double.isNaN(revs) ? -1 : Math.round(revs / 50) : v == null ? 0 : v.step(all[k]);
                if (!other && s == of[i]) continue;
                of[i] = s;
                draw = true;
                name[i] = i == 0 ? "RPM" : v == null ? null : v.face;
                text[i] = i == 0 ? Double.isNaN(revs) ? "--" : String.format(java.util.Locale.US, "%,d", s * 50) : v == null ? null : v.text(all[k]);
                unit[i] = i == 0 || v == null ? "" : v.unit();
            }
            if (draw) invalidate();
        }

        @Override
        protected void onDraw(Canvas c) {
            c.translate(Ui.ox, Ui.oy);
            c.scale(Ui.s, Ui.s);
            Gauge.Pens p = Gauge.pens();
            for (int i = 0; i < 4; i++) {
                if (name[i] == null) continue;
                float x = AT[i][0], y = AT[i][1], w = n.measureText(text[i]), all = w + (unit[i].isEmpty() ? 0f : 10f + p.capsWide(unit[i], 18f));
                p.caps(c, name[i], x, y, 18f, Gauge.LABEL, Paint.Align.CENTER);
                c.drawText(text[i], x - all / 2f, y + 78f, n);
                if (!unit[i].isEmpty()) p.caps(c, unit[i], x - all / 2f + w + 10f, y + 78f, 18f, Gauge.LABEL, Paint.Align.LEFT);
            }
        }
    }
}
