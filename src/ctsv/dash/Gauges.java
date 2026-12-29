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

    /** The measures of a round gauge. The big ones are on the Performance page, the others on the owner's own page. */
    static final class Size {
        /** the radius, the width of the ring, where the short ticks begin and end, where the long ones end, how far out the numbers stand */
        final float r, wide, from, fine, major, numbers, tip, halo, big, bigAt, unitAt, label, spacing, labelAt;
        final int steps, every;

        private Size(float r, float wide, float from, float fine, float major, float numbers, int steps, int every, float tip, float halo, float big, float bigAt,
                     float unitAt, float label, float spacing, float labelAt) {
            this.r = r;
            this.wide = wide;
            this.from = from;
            this.fine = fine;
            this.major = major;
            this.numbers = numbers;
            this.steps = steps;
            this.every = every;
            this.tip = tip;
            this.halo = halo;
            this.big = big;
            this.bigAt = bigAt;
            this.unitAt = unitAt;
            this.label = label;
            this.spacing = spacing;
            this.labelAt = labelAt;
        }

        /** half the width of its view */
        float half() {
            return r + 60f;
        }
    }

    static final Size LARGE = new Size(150f, 10f, 14f, 20f, 26f, 46f, 100, 10, 9f, 6f, 92f, 32f, 76f, 17f, 0.3f, 14f),
            FOUR = new Size(92f, 9f, 10f, 14f, 19f, 0f, 50, 5, 8f, 5.33f, 66f, 23f, 56f, 18f, 0.22f, 14f),
            SIX = new Size(82f, 8f, 10f, 14f, 19f, 0f, 50, 5, 7f, 4.67f, 60f, 21f, 50f, 18f, 0.22f, 13f);

    static final class Arc extends View {
        final float CX, CY, R;
        final Size size;
        final String unit, label;
        final float lo, hi;
        final int[] labels;
        int what = -1;
        /** one of the values of the owner's own page: it knows its words, its unit and its scale */
        final MyGauges.What own;
        float value = Float.NaN, to = Float.NaN, grow = 1f;

        float ambLo = Float.NaN, ambHi = Float.NaN, redLo = Float.NaN, redHi = Float.NaN;
        /** a quiet mark on the scale, NaN = none, and what is said about it inside the gauge */
        private float mark = Float.NaN, markTo = Float.NaN;
        private final String markSays;
        private final long[] stepAt = new long[1], markAt = new long[1];
        private final Glide next = new Glide(this);
        private final Paint track, fill, fine = Ui.stroke(1f, 0xff3a4048), major = Ui.stroke(2f, 0xff9aa3ad),
                amb = Ui.stroke(3f, Car.HOT_AMBER), red = Ui.stroke(3f, Car.HOT_RED),
                tip = new Paint(Paint.ANTI_ALIAS_FLAG), halo = new Paint(Paint.ANTI_ALIAS_FLAG),
                tk = Ui.paint(15f, 400, 100, 0xff8d96a0, Paint.Align.CENTER), big, un = Ui.paint(18f, 400, 100, 0xff8d96a0, Paint.Align.CENTER), lab;
        private final Paint under = Ui.stroke(7f, 0xff000000), line = Ui.stroke(2.5f, MARK), solid = new Paint(Paint.ANTI_ALIAS_FLAG), rim = Ui.stroke(3f, 0xff000000),
                says = Ui.paint(18f, 400, 100, 0xff9aa3ad, Paint.Align.LEFT);
        private static final int MARK = 0xffc9d0d8;
        private final android.graphics.Path tri = new android.graphics.Path();
        private final RectF oval, outer;
        /** the ticks never move, and neither do the numbers around them */
        private final float[] shortTicks, longTicks, labelX, labelY;
        /** the gradient of the ring is made again only when it is another one: for so many degrees, in that color */
        private int shadeFor = -1, shadeCol;
        /** the same for the words in the middle */
        private String face = "--", faceUnit;
        private int faceOf = Integer.MIN_VALUE;
        private boolean faceMetric;

        Arc(Context c, String label, String unit, float lo, float hi, int... labels) {
            this(c, LARGE, null, label, unit, lo, hi, "GM minimum", labels);
        }

        Arc(Context c, Size size, MyGauges.What own) {
            this(c, size, own, own.name, "", own.lo, own.hi, "");
        }

        private Arc(Context c, Size size, MyGauges.What own, String label, String unit, float lo, float hi, String markSays, int... labels) {
            super(c);
            this.size = size;
            this.own = own;
            this.label = label;
            this.unit = unit;
            this.lo = lo;
            this.hi = hi;
            this.markSays = markSays;
            this.labels = labels;
            R = size.r;
            CX = CY = size.half();
            track = Ui.stroke(size.wide, 0xff1a1e24);
            fill = Ui.stroke(size.wide, Ui.WHITE);
            big = Ui.paint(size.big, 200, 118, 0xffffffff, Paint.Align.CENTER);
            lab = Ui.paint(size.label, 400, 100, 0xffc9d0d8, Paint.Align.CENTER);
            oval = new RectF(CX - R, CY - R, CX + R, CY + R);
            outer = new RectF(CX - R - 8f, CY - R - 8f, CX + R + 8f, CY + R + 8f);
            track.setStrokeCap(Paint.Cap.ROUND);
            fill.setStrokeCap(Paint.Cap.ROUND);
            un.setLetterSpacing(0.22f);
            lab.setLetterSpacing(size.spacing);
            solid.setColor(MARK);
            rim.setStrokeJoin(Paint.Join.ROUND);
            int most = size.steps / size.every + 1, l = 0, s = 0;
            longTicks = new float[4 * most];
            shortTicks = new float[4 * (size.steps + 1 - most)];
            for (int i = 0; i <= size.steps; i++) {
                double a = Math.toRadians(135 + 270.0 / size.steps * i);
                boolean m = i % size.every == 0;
                float ca = (float) Math.cos(a), sa = (float) Math.sin(a), r1 = R + size.from, r2 = R + (m ? size.major : size.fine);
                float[] to = m ? longTicks : shortTicks;
                int at = m ? l : s;
                to[at] = CX + ca * r1;
                to[at + 1] = CY + sa * r1;
                to[at + 2] = CX + ca * r2;
                to[at + 3] = CY + sa * r2;
                if (m) l += 4;
                else s += 4;
            }
            labelX = new float[labels.length];
            labelY = new float[labels.length];
            for (int i = 0; i < labels.length; i++) {
                double a = Math.toRadians(ang(labels[i]));
                labelX[i] = CX + (R + size.numbers) * (float) Math.cos(a);
                labelY[i] = CY + (R + size.numbers) * (float) Math.sin(a) + 6f;
            }
        }

        private void shade(float turn, int col) {
            int t = Math.round(turn);
            if (t == shadeFor && col == shadeCol) return;
            shadeFor = t;
            shadeCol = col;
            fill.setShader(new android.graphics.SweepGradient(CX, CY, new int[]{(col & 0x00ffffff) | 0x26000000, col}, new float[]{0f, Math.max(0.01f, t / 360f)}));
        }

        /** The number of an own gauge, and what stands under it. */
        private void words(boolean known, float v) {
            if (faceUnit == null || faceMetric != Units.metric) {
                faceMetric = Units.metric;
                faceUnit = own.faceUnit();
                faceOf = Integer.MIN_VALUE;
            }
            int is = known ? own.step(v) : Integer.MIN_VALUE;
            if (is == faceOf) return;
            faceOf = is;
            face = known ? own.face(v) : "--";
        }

        /** Where the quiet mark stands; NaN takes it away. */
        void mark(float v) {
            if (v == markTo || Float.isNaN(v) && Float.isNaN(markTo)) return;
            markTo = v;
            if (Float.isNaN(v) || Float.isNaN(mark)) mark = v;
            invalidate();
        }

        void set(float v) {
            if (v != to && !(Float.isNaN(v) && Float.isNaN(to))) {
                to = v;
                if (Float.isNaN(v) || Float.isNaN(value)) value = v;
                invalidate();
            }
        }

        /** the yellow and the red arc, from and to each, see Limits.arcs() */
        void zones(float[] at) {
            float aLo = at[0], aHi = at[1], rLo = at[2], rHi = at[3];
            if (Float.compare(aLo, ambLo) == 0 && aHi == ambHi && Float.compare(rLo, redLo) == 0 && rHi == redHi) return;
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
            float dt = since(stepAt), way = 1.5f * (float) Math.PI * R * Ui.s / (hi - lo);
            long rest = -1L;
            if (!Float.isNaN(to) && !Float.isNaN(value)) {
                value += (to - value) * ease(dt, 0.4f);
                if (Math.abs(to - value) > (hi - lo) * 0.001f) rest = Glide.rest(Math.abs(to - value) * way, 0.4f);
                else {
                    value = to;
                    stepAt[0] = 0L;
                }
            }
            dt = since(markAt);
            if (!Float.isNaN(mark)) {
                mark += (markTo - mark) * ease(dt, 0.25f);
                if (Math.abs(markTo - mark) > (hi - lo) * 0.001f) {
                    long r = Glide.rest(Math.abs(markTo - mark) * way, 0.25f);
                    rest = rest < 0L ? r : Math.min(rest, r);
                } else {
                    mark = markTo;
                    markAt[0] = 0L;
                }
            }
            if (rest >= 0L) next.in(rest);
            c.scale(Ui.s, Ui.s);
            c.drawLines(shortTicks, fine);
            c.drawLines(longTicks, major);
            for (int i = 0; i < labels.length; i++) {
                // the numbers around the gauge in the units the driver chose
                int t = labels[i];
                c.drawText(num(unit.startsWith("°") ? Units.temp(t) : what == Car.OIL ? Units.press(t) : t), labelX[i], labelY[i], tk);
            }
            c.drawArc(oval, 135f, 270f, false, track);
            if (!Float.isNaN(ambLo)) c.drawArc(outer, ang(ambLo), ang(ambHi) - ang(ambLo), false, amb);
            if (!Float.isNaN(redLo)) c.drawArc(outer, ang(redLo), ang(redHi) - ang(redLo), false, red);
            boolean sweeping = sweep >= 0f;
            boolean known = !Float.isNaN(value) || sweeping;
            int level = Float.isNaN(value) || sweeping ? 0 : own != null ? own.level(value) : what < 0 ? 0 : Car.level(what, value);
            int col = Car.tone(level, Ui.WHITE);
            boolean middle = own == MyGauges.What.SIDE;
            float frac = !known ? 0f : sweeping ? sweepFrac() : Ui.clamp((value - lo) / (hi - lo), 0f, 1f);
            // zero is at the top: it grows from there to the left or to the right
            float from = middle ? 270f : 135f, turn = middle ? 270f * (frac - 0.5f) * grow : 270f * frac * grow;
            if (known) {
                c.save();
                c.rotate(from, CX, CY);
                if (turn < 0f) c.scale(1f, -1f, CX, CY);
                float t = Math.abs(turn);
                shade(t, col);
                if (t > 0.5f) c.drawArc(oval, 0f, t, false, fill);
                c.restore();
            }
            if (!Float.isNaN(mark) && !sweeping) drawMark(c);
            if (known) {
                double a = Math.toRadians(from + turn);
                float x = CX + R * (float) Math.cos(a), y = CY + R * (float) Math.sin(a);
                for (int k = 3; k >= 1; k--) {
                    halo.setColor((col & 0x00ffffff) | (0x14 * (4 - k)) << 24);
                    c.drawCircle(x, y, size.tip + size.halo * k, halo);
                }
                tip.setColor(col);
                c.drawCircle(x, y, size.tip, tip);
            }
            float v = sweeping ? lo + (hi - lo) * sweepFrac() : value;
            big.setColor(Car.tone(level, 0xffffffff));
            if (own != null) {
                words(known, sweeping ? v : v * grow);
                c.drawText(face, CX, CY + size.bigAt, big);
                c.drawText(faceUnit, CX, CY + size.unitAt, un);
            } else {
                boolean temp = unit.startsWith("°");
                float shown = !known ? 0f : temp ? Units.temp(v) : what == Car.OIL ? Units.press(v) : v;
                c.drawText(known ? num(sweeping ? shown : shown * grow) : "--", CX, CY + size.bigAt, big);
                c.drawText(temp ? Units.tempU() : what == Car.OIL ? Units.pressU().toUpperCase(java.util.Locale.US) : unit, CX, CY + size.unitAt, un);
            }
            c.drawText(label, CX, CY + R + size.labelAt, lab);
        }

        /** A bar across the ring and a small triangle outside of it; what it means is written once, where the ring is open. */
        private void drawMark(Canvas c) {
            float a = ang(mark);
            c.save();
            c.rotate(a, CX, CY);
            c.drawLine(CX + R - 12f, CY, CX + R + 8f, CY, under);
            c.drawLine(CX + R - 12f, CY, CX + R + 8f, CY, line);
            c.restore();
            tri.rewind();
            for (int i = 0; i < 3; i++) {
                double t = Math.toRadians(a + (i == 0 ? 0f : i == 1 ? 3.9f : -3.9f) * 150f / R);
                float r = R + (i == 0 ? 9f : 22f), x = CX + r * (float) Math.cos(t), y = CY + r * (float) Math.sin(t);
                if (i == 0) tri.moveTo(x, y);
                else tri.lineTo(x, y);
            }
            tri.close();
            c.drawPath(tri, rim);
            c.drawPath(tri, solid);
            if (markSays.isEmpty()) return;
            // the same mark lying on its side, then the words and the number
            String n = num(what == Car.OIL ? Units.press(markTo) : markTo);
            float words = says.measureText(markSays + " "), all = 24f + words + says.measureText(n), x = CX - all / 2f, y = CY + 120f;
            tri.rewind();
            tri.moveTo(x, y - 12f);
            tri.lineTo(x + 11f, y - 6f);
            tri.lineTo(x, y);
            tri.close();
            c.drawPath(tri, solid);
            c.drawRect(x + 13f, y - 15f, x + 15.5f, y + 3f, solid);
            says.setColor(0xff9aa3ad);
            c.drawText(markSays, x + 24f, y, says);
            says.setColor(MARK);
            c.drawText(n, x + 24f + words, y, says);
        }
    }
}
