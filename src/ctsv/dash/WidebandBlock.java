package ctsv.dash;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.view.View;
import android.widget.FrameLayout;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.List;

/**
 * The wide place of the Tuning page: the air/fuel ratio with its last two minutes, or in words why there is none. Without a wideband
 * gauge the two front oxygen sensors stand there, so the page is finished on every car.
 */
final class WidebandBlock extends FrameLayout {
    private static final float LEFT = 350f, TOP = 112f, W = 276f, H = 190f;
    private static final String[] MV = {"0", "250", "500", "750", "1000"}, AFR = {"10", "12.5", "15", "17.5", "20"};
    private static final int SECOND = 0xff9aa3ad;
    private final Wideband.Gauge gauge;
    private final GaugeValue afr;
    private final GaugeValue[] o2 = new GaugeValue[2];
    private final WidebandSet.State state = new WidebandSet.State();
    private int is = -1;
    private final View fixed, line;
    private final Num num;
    private final Widgets.Pill setup, have;
    private final Gauge.Trace[] trace = new Gauge.Trace[2];
    private long slot = -1;
    private final Limits.Range own;
    private int level;
    private String volts = "";
    private long tenths = -1;
    private final double[] x = new double[2];

    /** own: limits only for this gauge, or null */
    WidebandBlock(Context c, final GaugePage g, Limits.Range own) {
        super(c);
        this.own = own;
        gauge = (Wideband.Gauge) WidebandSet.gauge(Prefs.of(c))[0];
        afr = g.values().find(Book.WIDEBAND);
        o2[0] = g.values().find("10.o2_1f");
        o2[1] = g.values().find("10.o2_2f");
        addView(fixed = new Fixed(c), Ui.full());
        addView(line = new Line(c), Ui.at(LEFT - 8f, TOP - 8f, W + 16f, H + 16f));
        addView(num = new Num(c), Ui.at(30f, 130f, 280f, 156f));
        Runnable open = new Runnable() {
            @Override
            public void run() {
                g.openSheet(new WidebandSheet(g));
            }
        };
        setup = GaugeParts.pill(g.a, this, "Wideband setup", 18f, 40f, 278f, 190f, 46f, open);
        have = GaugeParts.pill(g.a, this, "I have a wideband", 18f, 40f, 290f, 250f, 46f, open);
        if (gauge != null) trace[0] = new Gauge.Trace(60, LEFT, TOP, W, H, 10, 20, 2.5f);
        else {
            trace[0] = new Gauge.Trace(60, LEFT, TOP, W, H, 0, 1000, 2.5f);
            trace[1] = new Gauge.Trace(60, LEFT, TOP, W, H, 0, 1000, 2f);
        }
        scene();
    }

    Collection<GaugeValue> values() {
        List<GaugeValue> l = new ArrayList<GaugeValue>();
        for (GaugeValue v : gauge != null ? Arrays.asList(afr) : Arrays.asList(o2)) if (v != null) l.add(v);
        return l;
    }

    /** What a tap on it opens. */
    GaugeValue shown() {
        return gauge != null ? afr : o2[0];
    }

    void feed(GaugeFeed f, long now) {
        x[0] = x[1] = Double.NaN;
        int was = is;
        if (gauge != null) {
            double v = f.volts(afr, now);
            is = state.look(gauge, v, !Double.isNaN(v), now);
            x[0] = is == WidebandSet.READING ? WidebandSet.afr(gauge, v) : Double.NaN;
            long tenth = Double.isNaN(v) ? -1 : Math.round(v * 10);
            if (tenth != tenths) {
                tenths = tenth;
                volts = tenth < 0 ? "" : "The input reads " + tenth / 10 + "." + tenth % 10 + " V.";
                if (is == WidebandSet.SILENT) fixed.invalidate();
            }
            GaugePast.of(Book.WIDEBAND).heard(x[0], now);
        } else {
            is = WidebandSet.NONE;
            for (int i = 0; i < 2; i++) {
                x[i] = f.now(o2[i], now);
                if (o2[i] != null) GaugePast.of(o2[i].id).heard(x[i], now);
            }
        }
        if (is != was) scene();
        int l = gauge == null || afr == null ? 0 : GaugeScale.level(afr, own, x[0], Double.NaN);
        if (l != level) {
            level = l;
            num.invalidate();
        }
        num.look(x);
        boolean moved = false;
        for (int i = 0; i < 2; i++) if (trace[i] != null) moved |= trace[i].live(!Double.isNaN(x[i]));
        if (moved) line.invalidate();
        if (now / GaugePast.EVERY_MS == slot) return;
        slot = now / GaugePast.EVERY_MS;
        Limits.Range r = gauge == null || afr == null ? null : GaugeScale.range(afr, own, Double.NaN);
        if (r != null) trace[0].limits(r.redLow, r.redHigh);
        for (int i = 0; i < 2; i++) if (trace[i] != null && (gauge != null || o2[i] != null)) trace[i].load(GaugePast.of(gauge != null ? Book.WIDEBAND : o2[i].id), now);
        line.invalidate();
    }

    int level() {
        return level;
    }

    private void scene() {
        setup.setVisibility(is == WidebandSet.SILENT ? VISIBLE : INVISIBLE);
        have.setVisibility(gauge == null ? VISIBLE : INVISIBLE);
        num.setVisibility(is == WidebandSet.WARMING || is == WidebandSet.SILENT ? INVISIBLE : VISIBLE);
        fixed.invalidate();
    }

    private final class Fixed extends View {
        private final Paint big = Ui.paint(42f, 250, 118, Ui.WHITE, Paint.Align.LEFT), sub = Ui.paint(21f, 300, 106, GaugeParts.LINE, Paint.Align.LEFT);

        Fixed(Context c) {
            super(c);
        }

        @Override
        protected void onDraw(Canvas c) {
            c.translate(Ui.ox, Ui.oy);
            c.scale(Ui.s, Ui.s);
            Gauge.Pens p = Gauge.pens();
            boolean none = gauge == null;
            p.caps(c, none ? "OXYGEN SENSORS" : "AIR / FUEL", 40f, 122f, 18f, Gauge.NAME, Paint.Align.LEFT);
            if (none) {
                for (int i = 0; i < 2; i++) {
                    float y = 138f + 72f * i;
                    p.bar(c, 40f, y + 4f, 4f, 60f, i == 0 ? Ui.WHITE : SECOND);
                    p.caps(c, i == 0 ? "BANK 1" : "BANK 2", 58f, y + 18f, 18f, Gauge.LABEL, Paint.Align.LEFT);
                }
            } else if (is == WidebandSet.WARMING) {
                c.drawText("Warming up", 37f, 212f, big);
                c.drawText("The sensor is heating.", 40f, 254f, sub);
                p.caps(c, "WIDEBAND", 40f, 294f, 18f, Gauge.LABEL, Paint.Align.LEFT);
            } else if (is == WidebandSet.SILENT) {
                p.fill.setColor(Car.HOT_AMBER);
                c.drawCircle(50f, 197f, 9f, p.fill);
                // more than its scale has is what many gauges say when the sensor is broken
                boolean over = tenths > 10 * gauge.hi;
                big.setTextSize(over ? 35f : 42f);
                c.drawText(over ? "Sensor error" : "No signal", 70f, 212f, big);
                big.setTextSize(42f);
                c.drawText(volts, 40f, 254f, sub);
            } else p.caps(c, "WIDEBAND", 40f, 284f, 18f, Gauge.LABEL, Paint.Align.LEFT);
            p.scale.setTextSize(18f);
            p.scale.setColor(Gauge.FAINT);
            p.scale.setTextAlign(Paint.Align.RIGHT);
            for (int i = 0; i < 5; i++) {
                float y = TOP + H - H * i / 4f;
                p.bar(c, LEFT, y, W, 1f, Gauge.HAIR);
                c.drawText((none ? MV : AFR)[i], LEFT - 10f, y + 6f, p.scale);
            }
            p.caps(c, "2 MIN AGO", LEFT, TOP + H + 26f, 18f, Gauge.FAINT, Paint.Align.LEFT);
            p.caps(c, "NOW", LEFT + W, TOP + H + 26f, 18f, Gauge.FAINT, Paint.Align.RIGHT);
        }
    }

    private final class Line extends View {
        Line(Context c) {
            super(c);
        }

        @Override
        protected void onDraw(Canvas c) {
            c.scale(Ui.s, Ui.s);
            c.translate(8f - LEFT, 8f - TOP);
            if (trace[1] != null) trace[1].draw(c, Gauge.pens(), SECOND);
            trace[0].draw(c, Gauge.pens(), Ui.WHITE);
        }
    }

    /** One large number, or the two of the oxygen sensors. */
    private final class Num extends View {
        private final char[][] text = new char[2][16];
        private final int[] letters = new int[2];
        private final long[] of = {Long.MIN_VALUE + 1, Long.MIN_VALUE + 1};

        Num(Context c) {
            super(c);
        }

        void look(double[] x) {
            boolean other = false;
            for (int i = 0; i < 2; i++) {
                long s = Double.isNaN(x[i]) ? Long.MIN_VALUE : Math.round(x[i] * (gauge != null ? 10 : 1));
                if (s == of[i]) continue;
                of[i] = s;
                other = true;
                if (s == Long.MIN_VALUE) {
                    text[i][0] = text[i][1] = '-';
                    letters[i] = 2;
                } else letters[i] = GaugeValue.number(s, gauge != null ? 1 : 0, false, text[i]);
            }
            if (other) invalidate();
        }

        @Override
        protected void onDraw(Canvas c) {
            c.scale(Ui.s, Ui.s);
            c.translate(-30f, -130f);
            Gauge.Pens p = Gauge.pens();
            if (gauge != null) {
                p.thin.setTextSize(124f);
                p.thin.setColor(Car.tone(level, Ui.WHITE));
                c.drawText(text[0], 0, letters[0], 34f, 244f, p.thin);
                return;
            }
            p.light.setTextSize(48f);
            p.light.setColor(Ui.WHITE);
            for (int i = 0; i < 2; i++) {
                float y = 202f + 72f * i;
                c.drawText(text[i], 0, letters[i], 56f, y, p.light);
                p.caps(c, "mV", 66f + p.light.measureText(text[i], 0, letters[i]), y, 18f, Gauge.LABEL, Paint.Align.LEFT);
            }
        }
    }
}
