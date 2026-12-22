package ctsv.dash;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.view.View;

/** The round gauges of the Performance page. */
final class Gauges {
    private Gauges() {
    }

    private static final String[] NUM = new String[400];

    static {
        for (int i = 0; i < NUM.length; i++) NUM[i] = Integer.toString(i);
    }

    static String num(float v) {
        int i = Math.round(v);
        return i >= 0 && i < NUM.length ? NUM[i] : Integer.toString(i);
    }

    static float ease(float dt, float tau) {
        return dt <= 0f ? 0f : 1f - (float) Math.exp(-dt / tau);
    }

    static float since(long[] at) {
        long now = System.nanoTime();
        float dt = at[0] == 0L ? 0f : Math.min((now - at[0]) / 1e9f, 0.1f);
        at[0] = now;
        return dt;
    }

    static final class Arc extends View {
        static final float CX = 210f, CY = 210f, R = 150f;
        final String unit, label;
        final float lo, hi;
        final int[] labels;
        int what = -1;
        float value = Float.NaN, to = Float.NaN, grow = 1f;

        float ambLo = Float.NaN, ambHi = Float.NaN, redLo = Float.NaN, redHi = Float.NaN;
        private final long[] stepAt = new long[1];
        private final Paint track = Ui.stroke(10f, 0xff1a1e24), fill = Ui.stroke(10f, Ui.WHITE),
                fine = Ui.stroke(1f, 0xff3a4048), major = Ui.stroke(2f, 0xff9aa3ad),
                amb = Ui.stroke(3f, Car.HOT_AMBER), red = Ui.stroke(3f, Car.HOT_RED),
                tip = new Paint(Paint.ANTI_ALIAS_FLAG), halo = new Paint(Paint.ANTI_ALIAS_FLAG),
                tk = Ui.paint(15f, 400, 100, 0xff6d757f, Paint.Align.CENTER),
                big = Ui.paint(92f, 200, 118, 0xffffffff, Paint.Align.CENTER),
                un = Ui.paint(18f, 400, 100, 0xff8d96a0, Paint.Align.CENTER),
                lab = Ui.paint(17f, 400, 100, 0xffc9d0d8, Paint.Align.CENTER);
        private final RectF oval = new RectF(CX - R, CY - R, CX + R, CY + R), outer = new RectF(CX - R - 8f, CY - R - 8f, CX + R + 8f, CY + R + 8f);

        Arc(Context c, String label, String unit, float lo, float hi, int... labels) {
            super(c);
            this.label = label;
            this.unit = unit;
            this.lo = lo;
            this.hi = hi;
            this.labels = labels;
            track.setStrokeCap(Paint.Cap.ROUND);
            fill.setStrokeCap(Paint.Cap.ROUND);
            un.setLetterSpacing(0.22f);
            lab.setLetterSpacing(0.3f);
        }

        void set(float v) {
            if (v != to && !(Float.isNaN(v) && Float.isNaN(to))) {
                to = v;
                if (Float.isNaN(v) || Float.isNaN(value)) value = v;
                invalidate();
            }
        }

        void zones(float aLo, float aHi, float rLo, float rHi) {
            if (aLo == ambLo && aHi == ambHi && rLo == redLo && rHi == redHi) return;
            ambLo = aLo;
            ambHi = aHi;
            redLo = rLo;
            redHi = rHi;
            invalidate();
        }

        void setGrow(float g) {
            grow = g;
            invalidate();
        }

        float sweep = -1f;

        void sweep(long delayMs) {
            android.animation.ValueAnimator a = android.animation.ValueAnimator.ofFloat(0f, 1f);
            a.setStartDelay(Ui.d((int) delayMs));
            a.setDuration(Ui.d(1600));
            a.setInterpolator(new android.view.animation.LinearInterpolator());
            a.addUpdateListener(new android.animation.ValueAnimator.AnimatorUpdateListener() {
                @Override
                public void onAnimationUpdate(android.animation.ValueAnimator va) {
                    sweep = (Float) va.getAnimatedValue();
                    invalidate();
                }
            });
            a.addListener(new android.animation.AnimatorListenerAdapter() {
                @Override
                public void onAnimationEnd(android.animation.Animator x) {
                    sweep = -1f;
                    invalidate();
                }
            });
            sweep = 0f;
            grow = 1f;
            invalidate();
            a.start();
        }

        private float sweepFrac() {
            float real = Float.isNaN(value) ? 0f : Ui.clamp((value - lo) / (hi - lo), 0f, 1f);
            if (sweep < 0.45f) return Ui.sm(sweep, 0f, 0.45f);
            if (sweep < 0.55f) return 1f;
            return 1f - (1f - real) * Ui.sm(sweep, 0.55f, 1f);
        }

        private float ang(float v) {
            return 135f + 270f * Ui.clamp((v - lo) / (hi - lo), 0f, 1f);
        }

        @Override
        public boolean hasOverlappingRendering() {
            return false;
        }

        @Override
        protected void onDraw(Canvas c) {
            float dt = since(stepAt);
            if (!Float.isNaN(to) && !Float.isNaN(value)) {
                value += (to - value) * ease(dt, 0.4f);
                if (Math.abs(to - value) > (hi - lo) * 0.001f) postInvalidateOnAnimation();
                else {
                    value = to;
                    stepAt[0] = 0L;
                }
            }
            c.scale(Ui.s, Ui.s);
            for (int i = 0; i <= 100; i++) {
                double a = Math.toRadians(135 + 2.7 * i);
                boolean m = i % 10 == 0;
                float ca = (float) Math.cos(a), sa = (float) Math.sin(a), r1 = R + 14f, r2 = R + (m ? 26f : 20f);
                c.drawLine(CX + ca * r1, CY + sa * r1, CX + ca * r2, CY + sa * r2, m ? major : fine);
            }
            for (int t : labels) {
                double a = Math.toRadians(ang(t));
                // the numbers around the gauge in the units the driver chose
                int shown = unit.startsWith("°") ? Math.round(Units.temp(t)) : what == Car.OIL ? Math.round(Units.press(t)) : t;
                c.drawText(String.valueOf(shown), CX + (R + 46f) * (float) Math.cos(a), CY + (R + 46f) * (float) Math.sin(a) + 6f, tk);
            }
            c.drawArc(oval, 135f, 270f, false, track);
            if (!Float.isNaN(ambLo)) c.drawArc(outer, ang(ambLo), ang(ambHi) - ang(ambLo), false, amb);
            if (!Float.isNaN(redLo)) c.drawArc(outer, ang(redLo), ang(redHi) - ang(redLo), false, red);
            boolean sweeping = sweep >= 0f;
            boolean known = !Float.isNaN(value) || sweeping;
            int level = what < 0 || Float.isNaN(value) || sweeping ? 0 : Car.level(what, value);
            if (known) {
                float frac = sweeping ? sweepFrac() : Ui.clamp((value - lo) / (hi - lo), 0f, 1f) * grow;
                int col = Car.tone(level, Ui.WHITE);

                fill.setShader(new android.graphics.SweepGradient(CX, CY, new int[]{(col & 0x00ffffff) | 0x26000000, col},
                        new float[]{0f, Math.max(0.01f, frac * 0.75f)}));
                c.save();
                c.rotate(135f, CX, CY);
                if (frac > 0.002f) c.drawArc(oval, 0f, 270f * frac, false, fill);
                c.restore();
                double a = Math.toRadians(135 + 270.0 * frac);
                float x = CX + R * (float) Math.cos(a), y = CY + R * (float) Math.sin(a);
                for (int k = 3; k >= 1; k--) {
                    halo.setColor((col & 0x00ffffff) | (0x14 * (4 - k)) << 24);
                    c.drawCircle(x, y, 9f + 6f * k, halo);
                }
                tip.setColor(col);
                c.drawCircle(x, y, 9f, tip);
            }
            boolean temp = unit.startsWith("°");
            float v = sweeping ? lo + (hi - lo) * sweepFrac() : value;
            float shown = !known ? 0f : temp ? Units.temp(v) : what == Car.OIL ? Units.press(v) : v;
            big.setColor(Car.tone(level, 0xffffffff));
            c.drawText(known ? num(sweeping ? shown : shown * grow) : "--", CX, CY + 32f, big);
            c.drawText(temp ? Units.tempU() : what == Car.OIL ? Units.pressU().toUpperCase(java.util.Locale.US) : unit, CX, CY + 76f, un);
            c.drawText(label, CX, CY + R + 14f, lab);
        }
    }
}
