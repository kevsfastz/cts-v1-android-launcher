package ctsv.dash;

import android.graphics.Canvas;
import android.graphics.Paint;
import android.view.View;
import android.widget.FrameLayout;

import org.json.JSONObject;

import java.util.Collection;
import java.util.Collections;
import java.util.Locale;

/** The owner says once which wideband gauge he has and where it is wired to, and sees at once whether it reads the same. */
final class WidebandSheet extends GaugeSheet {
    private static final float LEFT = 392f;
    private JSONObject o;
    private final List list;
    private FrameLayout right;
    private Now now;
    private GaugeValue v;
    private boolean changed;

    WidebandSheet(GaugePage g) {
        super(g);
        o = WidebandSet.read(Prefs.of(a));
        GaugeParts.Head.in(this, "Wideband setup", close);
        GaugeParts.text(this, "Tell the launcher which wideband gauge you have.", 21f, 300, 106, GaugeParts.LINE, 40f, 85.8f, 800f);
        GaugeParts.pill(a, this, "Done", 18f, 868f, 21f, 116f, 46f, close).set("Done", true);
        addView(list = new List(), Ui.at(40f, 104f, 336f, 408f));
        look();
    }

    private int chosen() {
        String id = WidebandSet.id(o);
        for (int i = 0; i < WidebandSet.ID.length; i++) if (WidebandSet.ID[i].equals(id)) return i;
        return 0;
    }

    private void keep(boolean anew) {
        WidebandSet.write(Prefs.of(a), o);
        // the lowest, the highest and the graph were made with the scale before
        GaugePast.forget(Book.WIDEBAND);
        changed = true;
        if (anew) look();
        else g.lookAgain();
        now();
    }

    /** The value as the Book makes it for this gauge. It is only for this page: the pages get theirs when it is closed. */
    private void now() {
        Wideband.Gauge w = WidebandSet.gauge(o);
        v = w == null ? null : g.wide(w, WidebandSet.ac(o));
        g.lookAgain();
    }

    private void look() {
        if (right != null) removeView(right);
        right = new FrameLayout(a);
        addView(right, Ui.full());
        now = null;
        list.look();
        final int c = chosen();
        if (c == 0) {
            GaugeParts.text(right, "No wideband", 44f, 250, 118, Ui.WHITE, 390f, 160f, 500f);
            String[] t = {"The car has no air / fuel gauge of its own.", "You need a wideband gauge, wired into the car.", "Without one you see the two front oxygen sensors."};
            for (int i = 0; i < t.length; i++) GaugeParts.text(right, t[i], 20f, 300, 100, GaugeParts.LINE, LEFT, 198f + 30f * i, 600f);
            now();
            return;
        }
        final boolean ac = WidebandSet.ac(o);
        GaugeParts.label(right, "Wired to", LEFT, 150f, 200f);
        Seg s = GaugeParts.seg(right, 984f, 142f, 400f, new Seg.Pick() {
            @Override
            public void on(int i) {
                Lines.put(o, "input", i == 1 ? "ac" : "tank");
                keep(true);
            }
        }, "Fuel tank pressure", "A/C pressure");
        s.set(ac ? 1 : 0);
        GaugeParts.rule(right, LEFT, 186f, 592f);
        float y = 0f;
        if (ac) {
            right.addView(new Warn(), Ui.at(LEFT, 196f, 592f, 36f));
            GaugeParts.rule(right, LEFT, 238f, 592f);
            y = 52f;
        }
        boolean own = WidebandSet.ID[c].equals(Wideband.OWN);
        if (own) {
            final double[] p = WidebandSet.points(o);
            for (int i = 0; i < 2; i++) {
                float row = 196f + 72f * i + y;
                GaugeParts.label(right, "At", LEFT, row + 38f, 40f);
                GaugeParts.label(right, "it shows", 678f, row + 38f, 110f);
                volts(p, 2 * i, 432f, row + 28f, 232f, 0.05, "V", 2, 0, 5);
                volts(p, 2 * i + 1, 788f, row + 28f, 196f, 0.1, "", 1, 5, 30);
            }
            GaugeParts.rule(right, LEFT, 342f + y, 592f);
        } else {
            Wideband.Gauge w = WidebandSet.gauge(o);
            GaugeParts.label(right, "Scale", LEFT, 232f + y, 200f);
            end(GaugeParts.text(right, WidebandSet.scale(w), 24f, 300, 106, Ui.WHITE, 480f, 226f + y, 504f));
            end(GaugeParts.text(right, "From the maker's manual", 18f, 300, 100, GaugeParts.SOFT, 500f, 256f + y, 484f));
            if (!w.note.isEmpty()) {
                // which one it is, or which of its wires
                y += 24f;
                end(GaugeParts.text(right, w.note, 18f, 300, 100, GaugeParts.SOFT, LEFT, 256f + y, 592f));
            }
            GaugeParts.rule(right, LEFT, 278f + y, 592f);
        }
        right.addView(now = new Now(), Ui.at(380f, (own ? 346f : 286f) + y, 610f, 122f));
        now();
    }

    private static void end(android.widget.TextView t) {
        t.setGravity(android.view.Gravity.END);
    }

    private void volts(final double[] p, final int i, float x, float middle, float w, final double step, final String unit, final int digits, final double lo, final double hi) {
        final GaugeParts.Stepper[] s = new GaugeParts.Stepper[1];
        s[0] = GaugeParts.Stepper.in(right, x, middle, w, 56f, 30f, 300, 0f, new GaugeParts.Steps() {
            @Override
            public void by(int n) {
                double to = Math.round((p[i] + n * step) / step) * step;
                if (to < lo - 1e-9 || to > hi + 1e-9) return;
                p[i] = to;
                Lines.put(o, "p" + (i + 1), Math.round(to * 100) / 100.0);
                s[0].set(String.format(Locale.US, "%." + digits + "f", to), unit);
                keep(false);
            }
        });
        s[0].set(String.format(Locale.US, "%." + digits + "f", p[i]), unit);
    }

    @Override
    void shown() {
        g.look(null);
    }

    @Override
    void left() {
        if (changed) g.read();
    }

    @Override
    Collection<GaugeValue> values() {
        return v == null ? Collections.<GaugeValue>emptyList() : Collections.singletonList(v);
    }

    @Override
    void feed(GaugeFeed f, double rpm, long t) {
        if (now != null) now.look(f.volts(v, t));
    }

    /** None and the makers' gauges scroll: a row that is cut and a bar say that there are more. "My own" always stands under them, apart. */
    private final class List extends FrameLayout {
        private final android.widget.ListView makers;
        private final Row own;

        List() {
            super(WidebandSheet.this.getContext());
            makers = new android.widget.ListView(getContext()) {
                @Override
                protected void dispatchDraw(Canvas c) {
                    super.dispatchDraw(c);
                    PickSheet.bar(c, this, computeVerticalScrollRange(), computeVerticalScrollExtent(), computeVerticalScrollOffset());
                    SoftEdge.over(c, this, false);
                }
            };
            PickSheet.fades(makers);
            makers.setDivider(null);
            makers.setDividerHeight(0);
            makers.setAdapter(new android.widget.BaseAdapter() {
                @Override
                public int getCount() {
                    return WidebandSet.ID.length - 1;
                }

                @Override
                public Object getItem(int i) {
                    return WidebandSet.ID[i];
                }

                @Override
                public long getItemId(int i) {
                    return i;
                }

                @Override
                public View getView(int i, View old, android.view.ViewGroup parent) {
                    Row r = old instanceof Row ? (Row) old : new Row();
                    r.at = i;
                    r.invalidate();
                    return r;
                }
            });
            makers.setOnItemClickListener(new android.widget.AdapterView.OnItemClickListener() {
                @Override
                public void onItemClick(android.widget.AdapterView<?> p, View v, int i, long id) {
                    pick(i);
                }
            });
            // five rows and half of the next one
            LayoutParams l = new LayoutParams(Ui.px(336f), Ui.px(5.5f * PickSheet.LOW));
            addView(makers, l);
            l = new LayoutParams(Ui.px(320f), Ui.px(30f));
            l.topMargin = Ui.px(326f);
            addView(new View(getContext()) {
                @Override
                protected void onDraw(Canvas c) {
                    c.scale(Ui.s, Ui.s);
                    Gauge.pens().caps(c, "NOT IN THE LIST?", 0f, 23f, 18f, Gauge.LABEL, Paint.Align.LEFT);
                }
            }, l);
            own = new Row();
            own.at = WidebandSet.ID.length - 1;
            own.setOnClickListener(new OnClickListener() {
                @Override
                public void onClick(View v) {
                    pick(own.at);
                }
            });
            l = new LayoutParams(Ui.px(320f), Ui.px(PickSheet.ROW));
            l.topMargin = Ui.px(336f);
            addView(own, l);
            makers.setSelection(chosen() == own.at ? 0 : Math.max(0, chosen() - 2));
        }

        void look() {
            own.invalidate();
            for (int i = 0; i < makers.getChildCount(); i++) makers.getChildAt(i).invalidate();
        }
    }

    private void pick(int i) {
        if (i == chosen()) return;
        Lines.put(o, "gauge", WidebandSet.ID[i]);
        keep(true);
    }

    private final class Row extends View {
        int at;
        private int of = -1;
        private boolean mine;
        private String first = "", second = "";
        private final Paint name = Ui.paint(21f, 300, 100, 0xffdfe1e4, Paint.Align.LEFT), on = Ui.paint(21f, 400, 100, Ui.WHITE, Paint.Align.LEFT);

        Row() {
            super(WidebandSheet.this.getContext());
        }

        @Override
        protected void onMeasure(int w, int h) {
            setMeasuredDimension(Ui.px(320f), Ui.px(alone() ? PickSheet.ROW : PickSheet.LOW));
        }

        @Override
        protected void onDraw(Canvas c) {
            c.scale(Ui.s, Ui.s);
            boolean me = at == chosen();
            // the one under the list ends where the others on the right do
            c.translate(0f, alone() ? PickSheet.ROW - PickSheet.LOW_TILE : PickSheet.LOW_IN);
            GaugeParts.tile(c, 0f, 0f, 320f, PickSheet.LOW_TILE, me);
            Paint p = me ? on : name;
            if (at != of || me != mine) fit(p, me);
            p.setTextSize(second.isEmpty() ? 21f : 18f);
            c.drawText(first, 18f, second.isEmpty() ? 33f : 22.5f, p);
            c.drawText(second, 18f, 42.5f, p);
        }

        /** "My own" stands under the list, apart. */
        private boolean alone() {
            return at == WidebandSet.ID.length - 1;
        }

        /** A long name goes on two lines. */
        private void fit(Paint p, boolean me) {
            of = at;
            mine = me;
            first = WidebandSet.NAME[at];
            second = "";
            p.setTextSize(21f);
            if (p.measureText(first) <= 288f) return;
            p.setTextSize(18f);
            int cut = first.lastIndexOf(' ', p.breakText(first, true, 288f, null));
            second = first.substring(cut + 1);
            first = first.substring(0, cut);
        }
    }

    private final class Warn extends View {
        private final Paint t = Ui.paint(20f, 300, 100, Ui.WHITE, Paint.Align.LEFT);

        Warn() {
            super(WidebandSheet.this.getContext());
        }

        @Override
        protected void onDraw(Canvas c) {
            c.scale(Ui.s, Ui.s);
            Gauge.pens().fill.setColor(Car.HOT_AMBER);
            c.drawCircle(9f, 16f, 6f, Gauge.pens().fill);
            c.drawText("With this wiring the car may think the A/C is on.", 26f, 23f, t);
        }
    }

    /** What the launcher reads now, to hold it against the gauge. */
    private final class Now extends View {
        private String afr = "--", volts = "";
        private final Paint big = Ui.paint(76f, 250, 118, Ui.WHITE, Paint.Align.LEFT), v = Ui.paint(22f, 300, 106, 0xffc9cbce, Paint.Align.RIGHT), soft = Ui.paint(20f, 300, 100, GaugeParts.SOFT, Paint.Align.RIGHT);

        Now() {
            super(WidebandSheet.this.getContext());
        }

        void look(double x) {
            double r = WidebandSet.afr(WidebandSet.gauge(o), x);
            boolean close = WidebandSet.gauge(o) == null;
            String t = Double.isNaN(r) ? "--" : String.format(Locale.US, "%.1f", r), u = close ? "The two points are too close together." : Double.isNaN(x) ? "No signal yet. Check the wire and turn the key on." : String.format(Locale.US, "%.2f V on the input", x);
            if (t.equals(afr) && u.equals(volts)) return;
            afr = t;
            volts = u;
            invalidate();
        }

        @Override
        protected void onDraw(Canvas c) {
            c.scale(Ui.s, Ui.s);
            c.translate(-380f, -286f);
            Gauge.Pens p = Gauge.pens();
            p.caps(c, "IT READS NOW", LEFT, 310f, 18f, Gauge.LABEL, Paint.Align.LEFT);
            c.drawText(afr, 390f, 390f, big);
            c.drawText(volts, 984f, 364f, v);
            // nothing to hold against the gauge yet
            if (afr.equals("--")) return;
            p.caps(c, "TO 1", 402f + big.measureText(afr), 390f, 18f, Gauge.LABEL, Paint.Align.LEFT);
            c.drawText("It should match your gauge.", 984f, 394f, soft);
        }
    }
}
