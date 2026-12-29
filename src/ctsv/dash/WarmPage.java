package ctsv.dash;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.view.View;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;

/**
 * Warm-up: one word whether the car is ready, and three bars with the owner's mark on each. What is still cold has the page's own
 * violet, never yellow: cold is no limit of GM's.
 */
final class WarmPage extends GaugeContent {
    private static final float LEFT = 250f, W = 450f, ROW = 92f, TOP = 232f;
    private final GaugePage g;
    private final GaugeValue[] v = new GaugeValue[3];
    private final double[] x = new double[3];
    private final boolean[] has = new boolean[3];
    /** those of them this engine really says: nobody waits for one that it refuses */
    private final boolean[] gives = new boolean[3];
    private final Verdict verdict;
    private final Row[] row = new Row[3];
    private final View still;
    private int rows;

    WarmPage(Context c, GaugePage g, GaugePages.Page p) {
        super(c, p);
        this.g = g;
        addView(still = new Still(c), Ui.full());
        addView(verdict = new Verdict(c), Ui.at(30f, 110f, 960f, 108f));
        for (int i = 0; i < 3; i++) {
            v[i] = g.values().find(WarmUp.VALUE[i]);
            has[i] = v[i] != null;
            x[i] = Double.NaN;
            if (!has[i]) continue;
            row[i] = new Row(c, i, rows);
            addView(row[i], Ui.at(LEFT - 6f, TOP + ROW * rows + 14f, 990f - LEFT, 58f));
            rows++;
        }
    }

    @Override
    Collection<GaugeValue> values() {
        List<GaugeValue> l = new ArrayList<GaugeValue>();
        for (GaugeValue a : v) if (a != null) l.add(a);
        return l;
    }

    @Override
    void feed(GaugeFeed f, double rpm, long now) {
        for (int i = 0; i < 3; i++) {
            if (!has[i]) continue;
            x[i] = f.now(v[i], now);
            gives[i] = !f.never(v[i]);
            GaugePast.of(v[i].id).heard(x[i], now);
            row[i].look();
        }
        verdict.look();
    }

    @Override
    View still() {
        return still;
    }

    @Override
    void shown(boolean grow) {
        keep(true);
    }

    @Override
    void ground() {
        still.invalidate();
    }

    @Override
    void tap(float px, float py) {
        int at = (int) Math.floor((py - TOP) / ROW);
        for (int i = 0; i < 3; i++) if (row[i] != null && row[i].at == at) g.big(p, v, i);
    }

    @Override
    int level() {
        int l = 0;
        for (Row r : row) if (r != null) l = Math.max(l, r.level);
        return l;
    }

    private static float at(int i, double f) {
        return (float) Math.max(0, Math.min(1, (f - WarmUp.LO[i]) / (WarmUp.HI[i] - WarmUp.LO[i])));
    }

    private final class Verdict extends View {
        private final Paint big = Ui.paint(64f, 250, 118, Ui.WHITE, Paint.Align.LEFT), sure = Ui.paint(64f, 400, 118, Ui.WHITE, Paint.Align.LEFT), sub = Ui.paint(21f, 300, 106, GaugeParts.LINE, Paint.Align.LEFT);
        private boolean ready;
        private String says = "";

        Verdict(Context c) {
            super(c);
        }

        void look() {
            for (int i = 0; i < 3; i++) red[i] = has[i] && GaugeScale.level(v[i], null, x[i], Double.NaN) == 2;
            boolean r = WarmUp.ready(x, gives);
            // the words are only put together when something has changed its side
            int k = r ? 1 : 0;
            for (int i = 0; i < 3; i++) k = k * 5 + (red[i] ? 3 : !gives[i] ? 4 : Double.isNaN(x[i]) ? 2 : WarmUp.cold(i, x[i]) ? 1 : 0);
            if (k == of) return;
            of = k;
            String h = WarmUp.hot(red);
            hot = h != null;
            ready = r && !hot;
            says = hot ? h : WarmUp.says(x, gives);
            invalidate();
        }

        private final boolean[] red = new boolean[3];
        private boolean hot;

        private int of = -1;

        @Override
        protected void onDraw(Canvas c) {
            c.scale(Ui.s, Ui.s);
            c.translate(-30f, -110f);
            Gauge.Pens p = Gauge.pens();
            if (ready) {
                p.round.setStrokeWidth(3.5f);
                p.round.setColor(Ui.WHITE);
                c.drawLine(42f, 147f, 52f, 158f, p.round);
                c.drawLine(52f, 158f, 70f, 134f, p.round);
                c.drawText("Ready", 88f, 168f, sure);
            } else {
                p.fill.setColor(hot ? Car.HOT_RED : GaugeFace.WARM.accent());
                c.drawCircle(53f, 146f, 11f, p.fill);
                c.drawText(hot ? "Too hot" : "Not ready yet", 78f, 168f, big);
            }
            c.drawText(says, 40f, 206f, sub);
        }
    }

    /** The bar and the reading of one of the three. */
    private final class Row extends View {
        private final int i;
        final int at;
        private final Paint n = Ui.paint(60f, 250, 118, Ui.WHITE, Paint.Align.RIGHT);
        private final char[] text = new char[16];
        private int letters;
        private long of = Long.MIN_VALUE + 1;
        private boolean cold;
        private int level;

        Row(Context c, int i, int at) {
            super(c);
            this.i = i;
            this.at = at;
        }

        void look() {
            boolean k = WarmUp.cold(i, x[i]);
            long s = v[i].step(x[i]);
            int l = GaugeScale.level(v[i], null, x[i], Double.NaN);
            if (s == of && k == cold && l == level) return;
            of = s;
            cold = k;
            level = l;
            letters = v[i].write(x[i], text);
            invalidate();
        }

        @Override
        protected void onDraw(Canvas c) {
            c.scale(Ui.s, Ui.s);
            c.translate(6f, -14f);
            Gauge.Pens p = Gauge.pens();
            int col = Double.isNaN(x[i]) ? Ui.WHITE : cold ? GaugeFace.WARM.accent() : Car.tone(level, Ui.WHITE);
            if (!Double.isNaN(x[i])) {
                float w = W * WarmPage.at(i, x[i]);
                p.bar(c, 0f, 40f, w, 12f, col);
                p.bar(c, w - 1.5f, 35f, 3f, 22f, col);
            }
            float m = W * WarmPage.at(i, WarmUp.mark(i));
            p.bar(c, m - 3.5f, 33f, 7f, 26f, 0xff000000);
            p.bar(c, m - 1.25f, 33f, 2.5f, 26f, Gauge.NAME);
            String u = v[i].unit();
            float uw = p.capsWide(u, 18f), right = 984f - LEFT;
            p.caps(c, u, right - uw, 64f, 18f, Gauge.LABEL, Paint.Align.LEFT);
            n.setColor(col);
            c.drawText(text, 0, letters, right - uw - 10f, 60f + 4f, n);
        }
    }

    private final class Still extends View {
        private final Paint name = Ui.paint(24f, 300, 106, GaugeParts.LABEL, Paint.Align.LEFT);
        private final Path tri = new Path();
        private final String[] mark = new String[3];

        Still(Context c) {
            super(c);
            for (int i = 0; i < 3; i++) mark[i] = Math.round(Units.temp(WarmUp.mark(i))) + "°";
        }

        @Override
        public boolean isOpaque() {
            return true;
        }

        @Override
        protected void onDraw(Canvas c) {
            GaugeGround.paint(c, GaugeFace.of(p.look()), g.a.back, this);
            c.translate(Ui.ox, Ui.oy);
            c.scale(Ui.s, Ui.s);
            Gauge.Pens p = Gauge.pens();
            for (int i = 0; i < 3; i++) {
                if (row[i] == null) continue;
                float top = TOP + ROW * row[i].at, m = LEFT + W * WarmPage.at(i, WarmUp.mark(i));
                c.drawText(WarmUp.NAME[i], 40f, top + 54f, name);
                p.bar(c, LEFT, top + 40f, W, 12f, Gauge.TRACK);
                tri.rewind();
                tri.moveTo(m, top + 60f);
                tri.lineTo(m - 6f, top + 72f);
                tri.lineTo(m + 6f, top + 72f);
                tri.close();
                p.fill.setColor(Gauge.NAME);
                c.drawPath(tri, p.fill);
                p.scale.setTextSize(18f);
                p.scale.setColor(Gauge.MARK);
                p.scale.setTextAlign(Paint.Align.LEFT);
                c.drawText(mark[i], m + 12f, top + 76f, p.scale);
                if (row[i].at < rows - 1) p.bar(c, 40f, top + 91f, 944f, 1f, 0x1affffff);
            }
        }
    }
}
