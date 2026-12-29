package ctsv.dash;

import android.graphics.Canvas;
import android.graphics.Paint;
import android.view.MotionEvent;
import android.view.View;

import java.util.Collection;

/** Edit: the page stays as it looks, every place has an outline and a number, and a tap on one opens it. */
final class EditSheet extends GaugeSheet {
    private final String id;
    private GaugePlaces page;
    private final Frames frames;
    private final android.widget.TextView title, hint;

    EditSheet(final GaugePage g, GaugePages.Page p) {
        super(g);
        id = p.id();
        addView(frames = new Frames(), Ui.full());
        title = GaugeParts.text(this, "", 24f, 250, 118, 0xfff2f3f4, 40f, 48.3f, 560f);
        hint = GaugeParts.text(this, "Tap a gauge to change it.", 21f, 300, 106, GaugeParts.LINE, 40f, 48.3f, 300f);
        GaugeParts.pill(a, this, "More", 18f, 612f, 21f, 116f, 46f, new Runnable() {
            @Override
            public void run() {
                g.openSheet(new LookSheet(g, id));
            }
        });
        GaugeParts.pill(a, this, "Pages", 18f, 740f, 21f, 116f, 46f, new Runnable() {
            @Override
            public void run() {
                g.openSheet(new PagesSheet(g, id));
            }
        });
        GaugeParts.pill(a, this, "Done", 18f, 868f, 21f, 116f, 46f, close).set("Done", true);
    }

    private GaugePages.Page p() {
        GaugePages.Page p = g.find(id);
        return p == null ? g.here() : p;
    }

    @Override
    boolean edits(String id) {
        return id.equals(this.id);
    }

    @Override
    void shown() {
        // whatever was changed behind it: the page is made anew
        if (page != null) removeView(page);
        GaugePages.Page p = p();
        page = new GaugePlaces(a, g, p);
        addView(page, 0, Ui.full());
        page.shown(false);
        String t = "Edit " + p.name();
        title.setText(t);
        float at = 40f + title.getPaint().measureText(t) / Ui.s + 24f;
        hint.setVisibility(at + hint.getPaint().measureText(hint.getText().toString()) / Ui.s > 596f ? INVISIBLE : VISIBLE);
        hint.setLayoutParams(Ui.at(at, 48.3f - 1.135f * 21f, 300f, 34f));
        g.look(p);
        frames.invalidate();
    }

    @Override
    void book() {
        shown();
    }

    @Override
    Collection<GaugeValue> values() {
        return page.values();
    }

    @Override
    void feed(GaugeFeed f, double rpm, long now) {
        page.feed(f, rpm, now);
    }

    private final class Frames extends View implements Spots.Has {
        private final Paint n = Ui.paint(22f, 300, 118, GaugeParts.SOFT, Paint.Align.LEFT), none = Ui.paint(20f, 300, 100, Gauge.QUIET, Paint.Align.CENTER);
        private int down = -1;

        Frames() {
            super(EditSheet.this.getContext());
        }

        @Override
        protected void onDraw(Canvas c) {
            if (page == null) return;
            c.translate(Ui.ox, Ui.oy);
            c.scale(Ui.s, Ui.s);
            Paint l = Gauge.pens().line;
            GaugePages.Page p = p();
            for (int i = 0; i < page.spots.length; i++) {
                GaugeSpot s = page.spots[i];
                if (i == down) Gauge.pens().bar(c, s.x0, s.y0, s.x1 - s.x0, s.y1 - s.y0, 0x14ffffff);
                l.setStrokeWidth(1f);
                l.setColor(0x42ffffff);
                c.drawRect(s.x0 + 0.5f, s.y0 + 0.5f, s.x1 - 0.5f, s.y1 - 0.5f, l);
                boolean row = s.shape == GaugeSpot.Shape.ROW;
                // in the low line its number stands over the name, which may begin right at the edge
                boolean low = s.shape == GaugeSpot.Shape.STRIP;
                // in the wide place the name and the graph fill it: over the right end of the graph there is room
                boolean wide = s.shape == GaugeSpot.Shape.WIDE;
                n.setTextSize(low || wide ? 18f : 22f);
                c.drawText(Gauges.num(i + 1), wide ? s.x1 - 20f : s.x0 + (row ? 12f : low ? 8f : 10f), row ? (s.y0 + s.y1) / 2f + 8f : s.y0 + (low || wide ? 17f : 26f), n);
                if (i >= p.places.size() || p.places.get(i).value().isEmpty()) c.drawText("Tap to add a gauge", (s.x0 + s.x1) / 2f, (s.y0 + s.y1) / 2f + 7f, none);
            }
        }

        @Override
        public void spots(Spots to) {
            for (int i = 0; page != null && i < page.spots.length; i++) page.spots[i].in(to, "place " + (i + 1), Ui.ox / Ui.s, Ui.oy / Ui.s);
        }

        @Override
        public boolean onTouchEvent(MotionEvent e) {
            int at = page == null ? -1 : page.board.under((e.getX() - Ui.ox) / Ui.s, (e.getY() - Ui.oy) / Ui.s);
            if (e.getActionMasked() == MotionEvent.ACTION_DOWN) {
                down = at;
                invalidate();
                return at >= 0;
            }
            if (e.getActionMasked() == MotionEvent.ACTION_UP || e.getActionMasked() == MotionEvent.ACTION_CANCEL) {
                boolean tap = at >= 0 && at == down && e.getActionMasked() == MotionEvent.ACTION_UP;
                down = -1;
                invalidate();
                if (!tap) return true;
                GaugePages.Page p = p();
                boolean empty = at >= p.places.size() || p.places.get(at).value().isEmpty();
                g.openSheet(empty ? new PickSheet(g, id, at) : new StyleSheet(g, id, at));
            }
            return true;
        }
    }
}
