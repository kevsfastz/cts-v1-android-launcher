package ctsv.dash;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.view.View;
import android.view.ViewGroup;
import android.widget.AdapterView;
import android.widget.BaseAdapter;
import android.widget.FrameLayout;
import android.widget.ListView;
import android.widget.TextView;

import java.util.List;

/** The list of pages: a new one, another name, a copy, another place in the row, back to normal, away. */
final class PagesSheet extends GaugeSheet {
    /** what a new page can start from; "" = an empty one */
    private static final GaugeFace[] FROM = {null, GaugeFace.DAILY, GaugeFace.SPORT, GaugeFace.TRACK, GaugeFace.WARM, GaugeFace.TUNING};
    private String at;
    private boolean fresh;
    private final Rows rows;
    private final FrameLayout one, start;
    private final Widgets.Pill add, left, right;
    private final TextView name, what, note, says;
    private final GaugeParts.Sure back, away, all;

    PagesSheet(final GaugePage g, String id) {
        super(g);
        at = id;
        GaugeParts.Head.in(this, "Pages", new Runnable() {
            @Override
            public void run() {
                PagesSheet.this.back();
            }
        });
        add = GaugeParts.pill(a, this, "New page", 18f, 828f, 21f, 156f, 46f, new Runnable() {
            @Override
            public void run() {
                fresh = !fresh;
                look();
            }
        });
        says = GaugeParts.text(this, "", 21f, 300, 106, GaugeParts.LINE, 252f, 48.3f, 560f);
        says.setGravity(android.view.Gravity.END);
        addView(rows = new Rows(), Ui.at(40f, 84f, 380f, 432f));
        one = new FrameLayout(a);
        addView(one, Ui.full());
        start = new FrameLayout(a);
        addView(start, Ui.full());
        name = GaugeParts.text(one, "", 44f, 250, 118, Ui.WHITE, 458f, 150f, 530f);
        what = GaugeParts.text(one, "", 20f, 300, 100, GaugeParts.LINE, 460f, 184f, 530f);
        what.setEllipsize(android.text.TextUtils.TruncateAt.END);
        note = GaugeParts.note(one, "", 460f, 452f, 530f);
        button("Rename", 0, 0, new Runnable() {
            @Override
            public void run() {
                g.openSheet(new NameSheet(g, at));
            }
        });
        button("Copy", 1, 0, new Runnable() {
            @Override
            public void run() {
                GaugePages.Page p = g.pages().twin(g.find(at));
                if (p == null) return;
                at = p.id();
                kept();
            }
        });
        left = button("Move left", 0, 1, new Runnable() {
            @Override
            public void run() {
                move(-1);
            }
        });
        right = button("Move right", 1, 1, new Runnable() {
            @Override
            public void run() {
                move(1);
            }
        });
        Runnable words = new Runnable() {
            @Override
            public void run() {
                says();
            }
        };
        back = GaugeParts.Sure.in(one, "Back to normal", 460f, 356f, 256f, 60f, words, new Runnable() {
            @Override
            public void run() {
                GaugePages.Page r = GaugeFace.ready(at, Tech2.year());
                if (r != null) g.pages().back(r);
                // what is set on these two pages belongs to the way they came
                if (at.equals(GaugeFace.TRACK_SET)) TrackSet.back(Prefs.of(a));
                if (at.equals(GaugeFace.WARM_SET)) WarmUp.back(Prefs.of(a));
                kept();
            }
        });
        away = GaugeParts.Sure.in(one, "Delete", 728f, 356f, 256f, 60f, words, new Runnable() {
            @Override
            public void run() {
                List<GaugePages.Page> l = g.pages().pages();
                GaugePages.Page p = g.find(at);
                int i = l.indexOf(p);
                g.pages().remove(p);
                at = l.get(i + 1 < l.size() ? i + 1 : i - 1).id();
                kept();
            }
        });
        all = GaugeParts.Sure.in(one, "All back to normal", 728f, 464f, 256f, 40f, words, new Runnable() {
            @Override
            public void run() {
                g.allBack();
                if (g.find(at) == null) at = g.here().id();
                kept();
            }
        });
        GaugeParts.text(start, "", 18f, 400, 100, Gauge.LABEL, 460f, 138f, 300f);
        for (int i = 0; i < FROM.length; i++) {
            final GaugeFace f = FROM[i];
            GaugeParts.pill(a, start, f == null ? "Empty page" : f.name, 20f, 460f + 268f * (i % 2), 160f + 72f * (i / 2), 256f, 60f, new Runnable() {
                @Override
                public void run() {
                    GaugePages.Page p = f == null ? g.pages().fresh() : g.pages().from(GaugeFace.ready(f.key, Tech2.year()));
                    if (p == null) return;
                    // the next thing he wants is to put something on it
                    at = p.id();
                    g.stay(at);
                    g.save();
                    g.toEdit(PagesSheet.this);
                }
            });
        }
        start.addView(new View(a) {
            @Override
            protected void onDraw(Canvas c) {
                c.scale(Ui.s, Ui.s);
                Gauge.pens().caps(c, "START FROM", 0f, 28f, 18f, Gauge.LABEL, Paint.Align.LEFT);
            }
        }, Ui.at(460f, 110f, 300f, 40f));
    }

    private Widgets.Pill button(String t, int col, int row, Runnable tap) {
        return GaugeParts.pill(a, one, t, 20f, 460f + 268f * col, 212f + 72f * row, 256f, 60f, tap);
    }

    private void move(int by) {
        GaugePages.Page p = g.find(at);
        g.pages().move(p, g.pages().pages().indexOf(p) + by);
        kept();
    }

    private void kept() {
        g.stay(at);
        g.save();
        look();
    }

    @Override
    void shown() {
        g.look(null);
        look();
    }

    @Override
    boolean back() {
        if (fresh) {
            fresh = false;
            look();
        } else g.toEdit(this);
        return true;
    }

    private void look() {
        List<GaugePages.Page> l = g.pages().pages();
        GaugePages.Page p = g.find(at);
        if (p == null) {
            p = l.get(0);
            at = p.id();
        }
        for (GaugeParts.Sure s : new GaugeParts.Sure[]{back, away, all}) s.unsure();
        int i = l.indexOf(p);
        boolean ready = GaugeFace.ready(at, 0) != null;
        name.setText(p.name());
        what.setText(on(p));
        note.setText(ready ? "Back to normal puts \"" + p.name() + "\" back the way it came." : "");
        GaugeParts.can(left, i > 0);
        GaugeParts.can(right, i < l.size() - 1);
        GaugeParts.can(back, ready);
        GaugeParts.can(away, l.size() > 1);
        add.set("New page", fresh);
        one.setVisibility(fresh ? INVISIBLE : VISIBLE);
        start.setVisibility(fresh ? VISIBLE : INVISIBLE);
        rows.fill(i);
        says();
    }

    private void says() {
        GaugePages.Page p = g.find(at);
        says.setText(p == null ? "" : back.asks() ? "Tap again to put \"" + p.name() + "\" back." : away.asks() ? "Tap again to delete \"" + p.name() + "\"." : all.asks() ? "All pages and limits. Your own pages stay." : "");
    }

    /** What is on it, in one line. */
    private String on(GaugePages.Page p) {
        if (GaugeFace.set(p).equals(GaugeFace.TRACK_SET)) return "RPM with the shift light, oil, coolant, transmission, knock";
        if (GaugeFace.set(p).equals(GaugeFace.WARM_SET)) return "Oil, coolant and transmission temperature";
        List<String> l = new java.util.ArrayList<String>();
        for (GaugePages.Place x : p.places) if (!x.value().isEmpty()) l.add(StyleSheet.value(g, x).brief());
        if (l.isEmpty()) return "Nothing yet";
        // as many whole names as there is room for
        Paint q = what.getPaint();
        for (int n = l.size(); ; n--) {
            String t = android.text.TextUtils.join(" · ", l.subList(0, n)), more = n < l.size() ? " and " + (l.size() - n) + " more" : "";
            if (q.measureText(t + more) <= 528f * Ui.s) return t + more;
            // a few names of the brakes are longer than the line by themselves
            if (n == 1) return PickSheet.fit(t, q, 528f * Ui.s - q.measureText(more)) + more;
        }
    }

    private final class Rows extends ListView {
        private List<GaugePages.Page> l = g.pages().pages();

        Rows() {
            super(PagesSheet.this.getContext());
            PickSheet.fades(this);
            setDivider(null);
            setDividerHeight(0);
            setAdapter(new BaseAdapter() {
                @Override
                public int getCount() {
                    return l.size();
                }

                @Override
                public Object getItem(int i) {
                    return l.get(i);
                }

                @Override
                public long getItemId(int i) {
                    return i;
                }

                @Override
                public View getView(int i, View old, ViewGroup parent) {
                    Row r = old instanceof Row ? (Row) old : new Row(getContext());
                    r.p = l.get(i);
                    r.invalidate();
                    return r;
                }
            });
            setOnItemClickListener(new AdapterView.OnItemClickListener() {
                @Override
                public void onItemClick(AdapterView<?> p, View v, int i, long id) {
                    at = l.get(i).id();
                    fresh = false;
                    PagesSheet.this.look();
                }
            });
        }

        @Override
        protected void dispatchDraw(Canvas c) {
            super.dispatchDraw(c);
            SoftEdge.over(c, this, false);
        }

        void fill(int now) {
            l = g.pages().pages();
            ((BaseAdapter) getAdapter()).notifyDataSetChanged();
            if (now < getFirstVisiblePosition() || now >= getLastVisiblePosition()) setSelection(Math.max(0, now - 3));
        }
    }

    private final class Row extends View {
        private GaugePages.Page p;
        private final Paint name = Ui.paint(21f, 300, 100, 0xffdfe1e4, Paint.Align.LEFT), on = Ui.paint(21f, 400, 100, Ui.WHITE, Paint.Align.LEFT), what = Ui.paint(18f, 300, 100, GaugeParts.SOFT, Paint.Align.RIGHT);

        Row(Context c) {
            super(c);
        }

        @Override
        protected void onMeasure(int w, int h) {
            setMeasuredDimension(Ui.px(380f), Ui.px(PickSheet.LOW));
        }

        @Override
        protected void onDraw(Canvas c) {
            c.scale(Ui.s, Ui.s);
            boolean me = p.id().equals(at) && !fresh;
            c.translate(0f, PickSheet.LOW_IN);
            GaugeParts.tile(c, 0f, 0f, 380f, PickSheet.LOW_TILE, me);
            String t = GaugeFace.what(p);
            what.setColor(me ? Ui.WHITE : GaugeParts.SOFT);
            c.drawText(PickSheet.fit(p.name(), me ? on : name, 340f - what.measureText(t)), 18f, 33f, me ? on : name);
            c.drawText(t, 364f, 32.5f, what);
        }
    }
}
