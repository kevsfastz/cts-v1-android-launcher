package ctsv.dash;

import android.graphics.Canvas;
import android.graphics.Paint;
import android.os.SystemClock;
import android.view.MotionEvent;
import android.view.View;

import java.util.Collection;
import java.util.Collections;

/** One gauge opened big: the reading, its lowest and highest since the engine was started, and what it did in the last minutes. */
final class BigSheet extends GaugeSheet {
    private static final float LEFT = 472f, TOP = 128f, W = 440f, H = 296f;
    private static final int[] MINUTES = {1, 5, 15};
    private static final String[] AGO = {"1 MIN AGO", "5 MIN AGO", "15 MIN AGO"};
    private final String where;
    /** the gauges of the page it came from, and his own limits for each */
    private final GaugeValue[] all;
    private final Limits.Range[] own;
    private int at, span = 1;
    private final GaugeParts.Head head;
    private final android.widget.TextView sub;
    private final Scale scale;
    private final Reading reading;
    private final Graph graph;
    private final Widgets.Pill over;
    private Gauge.Trace trace;
    private double x = Double.NaN, rpm = Double.NaN;
    /** the engine speed what does not move was drawn for: the zones of the oil pressure go with it */
    private double drawn = Double.NaN;
    private long slot = -1;
    private boolean gone;
    private float downX, downY;
    /** the page and which gauge of it, where no reason stands why there is no number */
    private String place = "";

    BigSheet(final GaugePage g, String where, GaugeValue[] all, Limits.Range[] own, int at) {
        super(g);
        this.where = where;
        this.all = all;
        this.own = own;
        this.at = at;
        addView(scale = new Scale(), Ui.full());
        addView(graph = new Graph(), Ui.at(LEFT - 10f, TOP - 10f, W + 20f, H + 20f));
        addView(reading = new Reading(), Ui.at(84f, 130f, 350f, 280f));
        head = GaugeParts.Head.in(this, "", close);
        sub = GaugeParts.text(this, "", 21f, 300, 106, GaugeParts.LINE, 40f, 85.8f, 900f);
        final Seg s = GaugeParts.seg(this, 984f, 44f, 280f, new Seg.Pick() {
            @Override
            public void on(int i) {
                span = i;
                open();
            }
        }, "1 min", "5 min", "15 min");
        s.set(1);
        over = GaugeParts.pill(a, this, "Start over", 18f, 96f, 456f, 150f, 46f, new Runnable() {
            @Override
            public void run() {
                GaugePast.of(v().id).again();
                reading.of = null;
                reading.look();
            }
        });
        open();
    }

    /** On and off, or a word, has no lowest and no highest. */
    private boolean most() {
        return v().scale();
    }

    private GaugeValue v() {
        return all[at];
    }

    private void open() {
        GaugeValue v = v();
        int of = 0, n = 0;
        for (int i = 0; i < all.length; i++) {
            if (all[i] == null) continue;
            n++;
            if (i <= at) of++;
        }
        head.set(v.label);
        over.setVisibility(most() ? VISIBLE : INVISIBLE);
        place = where + ", gauge " + of + " of " + n;
        sub.setText(place);
        trace = v.scale() || v.switched() ? new Gauge.Trace(MINUTES[span] * 30, LEFT, TOP, W, H, v.switched() ? 0 : v.lo, v.switched() ? 1 : v.hi, 2.5f) : null;
        slot = -1;
        x = Double.NaN;
        // the number of the one before does not stand under the new name
        reading.of = null;
        reading.look();
        scale.invalidate();
        graph.invalidate();
    }

    /** After the last one comes the first. */
    private void next(int by) {
        do at = (at + by + all.length) % all.length; while (all[at] == null);
        open();
        g.lookAgain();
    }

    @Override
    Collection<GaugeValue> values() {
        return Collections.singletonList(v());
    }

    @Override
    void feed(GaugeFeed f, double rpm, long now) {
        GaugeValue v = v();
        // every reading is judged with the engine speed of now; the zones are only drawn again when they are somewhere else
        this.rpm = rpm;
        boolean moves = v.id.equals(GaugeValue.OIL) && zones(rpm) != zones(drawn);
        x = v.id.equals(Book.WIDEBAND) && Double.isNaN(f.now(v, now)) ? WidebandSet.afr((Wideband.Gauge) WidebandSet.gauge(Prefs.of(a))[0], f.volts(v, now)) : f.now(v, now);
        String no = Double.isNaN(x) ? f.why(v, now) : null, says = no != null ? no : place;
        if (!says.contentEquals(sub.getText())) sub.setText(says);
        GaugePast p = GaugePast.of(v.id);
        p.heard(x, now);
        if (moves) {
            drawn = rpm;
            scale.invalidate();
        }
        reading.look();
        if (Double.isNaN(x) != gone) {
            gone = !gone;
            graph.invalidate();
        }
        if (now / GaugePast.EVERY_MS == slot && !moves) return;
        slot = now / GaugePast.EVERY_MS;
        if (trace == null) return;
        Limits.Range r = GaugeScale.range(v, own[at], rpm);
        trace.limits(r == null ? Double.NaN : r.redLow, r == null ? Double.NaN : r.redHigh);
        trace.load(p, now);
        graph.invalidate();
    }

    /** Where they are at this engine speed, in half psi, and whether GM says what is normal there. */
    private static int zones(double rpm) {
        return Double.isNaN(rpm) ? -1 : Math.round(OilWatch.least((float) rpm) * 2f) * 2 + (rpm >= 400 && rpm <= 1000 ? 1 : 0);
    }

    @Override
    public boolean onInterceptTouchEvent(MotionEvent e) {
        if (e.getActionMasked() == MotionEvent.ACTION_DOWN) {
            downX = e.getX();
            downY = e.getY();
        }
        return e.getActionMasked() == MotionEvent.ACTION_MOVE && Math.abs(e.getX() - downX) > 24f * Ui.s && Math.abs(e.getX() - downX) > 1.3f * Math.abs(e.getY() - downY);
    }

    @Override
    public boolean onTouchEvent(MotionEvent e) {
        if (e.getActionMasked() == MotionEvent.ACTION_DOWN) {
            downX = e.getX();
            downY = e.getY();
            return downY < 517f * Ui.s + Ui.oy;
        }
        if (e.getActionMasked() != MotionEvent.ACTION_UP) return true;
        float dx = (e.getX() - downX) / Ui.s, px = (e.getX() - Ui.ox) / Ui.s, py = (e.getY() - Ui.oy) / Ui.s;
        if (Math.abs(dx) >= 80f) next(dx < 0f ? 1 : -1);
        else if (Math.abs(dx) < 20f && py >= 110f && py < 500f) {
            if (px < 80f) next(-1);
            else if (px >= 944f) next(1);
        }
        return true;
    }

    private float y(double value) {
        return TOP + H - H * v().at(value);
    }

    /** What does not move, or only when the minimum of the oil pressure does. */
    private final class Scale extends View {
        private final Paint small = Ui.paint(18f, 300, 100, Gauge.LABEL, Paint.Align.LEFT);

        Scale() {
            super(BigSheet.this.getContext());
        }

        @Override
        protected void onDraw(Canvas c) {
            c.translate(Ui.ox, Ui.oy);
            c.scale(Ui.s, Ui.s);
            Gauge.Pens p = Gauge.pens();
            GaugeParts.chevron(c, 30f, 300f, 44f, 2.5f, 0xffc9cbce, true);
            GaugeParts.chevron(c, 994f, 300f, 44f, 2.5f, 0xffc9cbce, false);
            if (most()) {
                p.caps(c, "LOWEST", 96f, 340f, 18f, Gauge.LABEL, Paint.Align.LEFT);
                p.caps(c, "HIGHEST", 256f, 340f, 18f, Gauge.LABEL, Paint.Align.LEFT);
                c.drawText("since the engine was started", 96f, 436f, small);
            }
            if (trace == null) return;
            GaugeValue v = v();
            if (v.switched()) {
                p.scale.setTextSize(18f);
                p.scale.setColor(Gauge.FAINT);
                p.scale.setTextAlign(Paint.Align.RIGHT);
                for (int i = 0; i < 2; i++) {
                    p.bar(c, LEFT, TOP + H * i, W, 1f, 0x1affffff);
                    c.drawText(i == 0 ? v.on : v.off, LEFT - 12f, TOP + H * i + 6f, p.scale);
                }
            } else Gauge.lines(c, LEFT, TOP, W, H, v, 0x1affffff, 12f);
            p.caps(c, AGO[span], LEFT, 452f, 18f, Gauge.FAINT, Paint.Align.LEFT);
            p.caps(c, "NOW", LEFT + W, 452f, 18f, Gauge.FAINT, Paint.Align.RIGHT);
            if (!v.scale()) return;
            Limits.Range r = GaugeScale.range(v, own[at], drawn);
            if (r != null) {
                zone(c, p, v.lo, r.redLow, Car.HOT_RED, true);
                zone(c, p, Double.isNaN(r.redLow) ? v.lo : r.redLow, r.yellowLow, Car.HOT_AMBER, true);
                zone(c, p, r.yellowHigh, Double.isNaN(r.redHigh) ? v.hi : r.redHigh, Car.HOT_AMBER, false);
                zone(c, p, r.redHigh, v.hi, Car.HOT_RED, false);
            }
            double lo = GaugeScale.normal(v, false, drawn), hi = GaugeScale.normal(v, true, drawn);
            if (!Double.isNaN(lo)) p.bar(c, LEFT + W + 8f, y(hi), 4f, y(lo) - y(hi), Gauge.QUIET);
        }

        /** A band at the right end, and a thin line across at the edge that faces the normal readings. */
        private void zone(Canvas c, Gauge.Pens p, double from, double to, int color, boolean low) {
            if (!(from < to) || to <= v().lo || from >= v().hi) return;
            p.bar(c, LEFT + W + 8f, y(to), 4f, y(from) - y(to), color);
            p.bar(c, LEFT, y(low ? to : from) - 0.5f, W, 1f, Ui.alpha(color, 0.55f));
        }
    }

    private final class Graph extends View {
        Graph() {
            super(BigSheet.this.getContext());
        }

        @Override
        protected void onDraw(Canvas c) {
            if (trace == null) return;
            c.scale(Ui.s, Ui.s);
            c.translate(10f - LEFT, 10f - TOP);
            Gauge.Pens p = Gauge.pens();
            trace.draw(c, p, Ui.WHITE);
            if (!v().switched()) for (int i = 0; i < 2; i++) {
                float px = i == 0 ? trace.lowX : trace.highX, py = i == 0 ? trace.lowY : trace.highY;
                if (Float.isNaN(py)) continue;
                p.fill.setColor(0xff000000);
                c.drawCircle(px, py, 6f, p.fill);
                p.line.setStrokeWidth(1.5f);
                p.line.setColor(Gauge.NAME);
                c.drawCircle(px, py, 6f, p.line);
            }
            if (Float.isNaN(trace.dotY) || Double.isNaN(x)) return;
            p.fill.setColor(Car.tone(GaugeScale.level(v(), own[at], x, rpm), Ui.WHITE));
            c.drawCircle(trace.dotX, trace.dotY, 5f, p.fill);
        }
    }

    private final class Reading extends View {
        private String[] t = {"", "", ""};
        private final long[] steps = new long[3];
        private final int[] levels = new int[3];
        private final int[] col = new int[3];
        String of;
        private final Paint big = Ui.paint(132f, 200, 118, Ui.WHITE, Paint.Align.LEFT), low = Ui.paint(56f, 250, 118, Ui.WHITE, Paint.Align.LEFT);

        Reading() {
            super(BigSheet.this.getContext());
        }

        void look() {
            GaugeValue v = v();
            GaugePast p = GaugePast.of(v.id);
            boolean other = of == null;
            of = v.id;
            for (int i = 0; i < 3; i++) {
                double r = i == 0 ? x : i == 1 ? p.lowest : p.highest;
                // ten times a second, and mostly it is the same
                long step = v.seen(r);
                int lev = i == 0 ? GaugeScale.level(v, own[at], r, rpm) : i == 1 ? GaugeScale.lowest(v, own[at], p) : GaugeScale.highest(v, own[at], p);
                if (!other && step == steps[i] && lev == levels[i]) continue;
                steps[i] = step;
                levels[i] = lev;
                String s = v.text(r);
                int k = Car.tone(lev, Ui.WHITE);
                other |= !s.equals(t[i]) || k != col[i];
                t[i] = s;
                col[i] = k;
            }
            if (other) invalidate();
        }

        @Override
        protected void onDraw(Canvas c) {
            c.scale(Ui.s, Ui.s);
            c.translate(-84f, -130f);
            big.setTextSize(132f);
            float w = big.measureText(t[0]);
            if (w > 300f) {
                big.setTextSize(132f * 300f / w);
                w = 300f;
            }
            big.setColor(col[0]);
            c.drawText(t[0], 92f, 270f, big);
            Gauge.pens().caps(c, v().unit(), 92f + w + 14f, 270f, 20f, Gauge.LABEL, Paint.Align.LEFT);
            for (int i = 1; i < 3 && most(); i++) {
                low.setTextSize(56f);
                float lw = low.measureText(t[i]);
                if (lw > 150f) low.setTextSize(56f * 150f / lw);
                low.setColor(col[i]);
                c.drawText(t[i], i == 1 ? 94f : 254f, 398f, low);
            }
        }
    }
}
