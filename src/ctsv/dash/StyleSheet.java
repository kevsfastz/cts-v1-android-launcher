package ctsv.dash;

import android.graphics.Canvas;
import android.graphics.Paint;
import android.view.MotionEvent;
import android.view.View;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.List;

/** One tap on a gauge while editing: its own reading in every style that makes sense for it, and what the place shows. */
final class StyleSheet extends GaugeSheet {
    private static final float W = 227f, H = 170f;
    private final String id;
    private final int at;
    private GaugeValue v;
    private final List<GaugeStyle> styles = new ArrayList<GaugeStyle>();
    private GaugeBoard board;
    private final GaugeParts.Head head;
    private final Tiles tiles;

    StyleSheet(final GaugePage g, final String id, final int at) {
        super(g);
        this.id = id;
        this.at = at;
        addView(tiles = new Tiles(), Ui.full());
        head = GaugeParts.Head.in(this, "", close);
        GaugeParts.text(this, g.find(id).name() + ", gauge " + (at + 1) + ". Pick how it looks.", 21f, 300, 106, GaugeParts.LINE, 40f, 85.8f, 700f);
        GaugeParts.pill(a, this, "More", 18f, 868f, 21f, 116f, 46f, new Runnable() {
            @Override
            public void run() {
                if (v != null) g.openSheet(new LimitSheet(g, id, at));
            }
        });
        GaugeParts.label(this, "Shows", 40f, 487f, 110f);
        none = new android.widget.FrameLayout(a);
        addView(none, Ui.full());
        GaugeParts.text(none, "No wideband gauge is set up yet.", 24f, 300, 106, GaugeParts.LABEL, 40f, 190f, 900f);
        GaugeParts.pill(a, none, "Wideband setup", 18f, 40f, 222f, 190f, 46f, new Runnable() {
            @Override
            public void run() {
                g.openSheet(new WidebandSheet(g));
            }
        });
    }

    /** the air/fuel ratio while nobody has said which gauge it comes from: there is nothing to pick yet */
    private final android.widget.FrameLayout none;

    @Override
    void book() {
        shown();
    }

    static GaugeValue value(GaugePage g, GaugePages.Place x) {
        GaugeValue v = g.values().find(x.value());
        return v != null ? v : GaugeValues.missing(x.value());
    }

    @Override
    void shown() {
        GaugePages.Page p = g.find(id);
        g.look(p);
        if (p == null || at >= p.places.size() || p.places.get(at).value().isEmpty()) {
            // it was emptied behind this one
            post(close);
            return;
        }
        GaugePages.Place x = p.places.get(at);
        v = value(g, x);
        head.set(v.label);
        styles.clear();
        boolean set = !v.id.equals(Book.WIDEBAND) || WidebandSet.gauge(Prefs.of(a))[0] != null;
        none.setVisibility(set ? INVISIBLE : VISIBLE);
        GaugeSpot[] spots = GaugeFace.spots(GaugeFace.set(p), p.places.size());
        if (set) for (GaugeStyle s : GaugeStyle.values()) if (GaugeStyle.fits(s, v) && (at >= spots.length || spots[at].takes(s))) styles.add(s);
        if (board != null) removeView(board);
        GaugeSpot[] at = new GaugeSpot[styles.size()];
        Gauge[] all = new Gauge[at.length];
        for (int i = 0; i < at.length; i++) {
            float tx = 40f + 239f * (i % 4), ty = 96f + 178f * (i / 4);
            // its marks stand around the ring: smaller, so all of it is on the tile
            at[i] = GaugeSpot.under(tx + W / 2f, ty + 68f, styles.get(i) == GaugeStyle.ROUND ? 50f : 60f, 219f).area(tx, ty, W, H);
            all[i] = new Gauge(v, styles.get(i), at[i], x.limits(), "");
        }
        board = new GaugeBoard(a, "", at, all, null, null);
        addView(board, 1, Ui.full());
        board.keep(true);
        tiles.chosen = at.length == 0 ? null : spots.length > this.at ? spots[this.at].style(GaugeFace.style(p, x, v), v) : GaugeFace.style(p, x, v);
        tiles.invalidate();
    }

    @Override
    Collection<GaugeValue> values() {
        return v == null ? Collections.<GaugeValue>emptyList() : Collections.singletonList(v);
    }

    @Override
    void feed(GaugeFeed f, double rpm, long now) {
        if (board != null) board.feed(f, rpm, now);
    }

    private void pick(GaugeStyle s) {
        GaugePages.Page p = g.find(id);
        if (p == null) return;
        p.places.get(at).style(s.key);
        p.touch();
        g.save();
        tiles.chosen = s;
        tiles.invalidate();
    }

    /** The plates under the gauges, the names of the styles, and the button with the reading. */
    private final class Tiles extends View implements Spots.Has {
        private final Paint name = Ui.paint(20f, 300, 100, 0xffc9cbce, Paint.Align.CENTER), on = Ui.paint(20f, 400, 100, Ui.WHITE, Paint.Align.CENTER), what = Ui.paint(20f, 400, 100, Ui.WHITE, Paint.Align.LEFT);
        private final android.graphics.RectF r = new android.graphics.RectF(150.5f, 454.5f, 983.5f, 505.5f);
        GaugeStyle chosen;
        private int down = -1;

        Tiles() {
            super(StyleSheet.this.getContext());
        }

        @Override
        protected void onDraw(Canvas c) {
            if (v == null) return;
            c.translate(Ui.ox, Ui.oy);
            c.scale(Ui.s, Ui.s);
            Gauge.Pens p = Gauge.pens();
            for (int i = 0; i < styles.size(); i++) {
                float x = 40f + 239f * (i % 4), y = 96f + 178f * (i / 4);
                boolean me = styles.get(i) == chosen;
                p.bar(c, x, y, W, H, 0x73000000);
                GaugeParts.tile(c, x, y, W, H, me);
                c.drawText(styles.get(i).name, x + W / 2f, y + 156f, me ? on : name);
            }
            p.fill.setColor(down == 100 ? 0x24ffffff : 0x0dffffff);
            p.line.setStrokeWidth(1f);
            p.line.setColor(0x33ffffff);
            c.drawRoundRect(r, 25.5f, 25.5f, p.fill);
            c.drawRoundRect(r, 25.5f, 25.5f, p.line);
            c.drawText(v.label, 176f, 487f, what);
            GaugeParts.chevron(c, 956f, 480f, 18f, 2f, 0xffc9cbce, false);
        }

        @Override
        public void spots(Spots to) {
            float x = Ui.ox / Ui.s, y = Ui.oy / Ui.s;
            to.add("Shows", x + 150f, y + 454f, 834f, 52f, x + 140f, y + 444f, 850f, 72f);
            for (int i = 0; board != null && i < styles.size(); i++) to.add(styles.get(i).name, x + board.spots[i].x0, y + board.spots[i].y0, board.spots[i].x1 - board.spots[i].x0, board.spots[i].y1 - board.spots[i].y0);
        }

        private int under(float x, float y) {
            if (y >= 444f && y < 516f && x >= 140f && x < 990f) return 100;
            for (int i = 0; i < styles.size(); i++) if (board != null && board.spots[i].hit(x, y)) return i;
            return -1;
        }

        @Override
        public boolean onTouchEvent(MotionEvent e) {
            int at = under((e.getX() - Ui.ox) / Ui.s, (e.getY() - Ui.oy) / Ui.s);
            if (e.getActionMasked() == MotionEvent.ACTION_DOWN) {
                down = at;
                invalidate();
                return at >= 0;
            }
            if (e.getActionMasked() != MotionEvent.ACTION_UP && e.getActionMasked() != MotionEvent.ACTION_CANCEL) return true;
            boolean tap = at >= 0 && at == down && e.getActionMasked() == MotionEvent.ACTION_UP;
            down = -1;
            invalidate();
            if (tap && at == 100) g.openSheet(new PickSheet(g, id, StyleSheet.this.at));
            else if (tap) pick(styles.get(at));
            return true;
        }
    }
}
