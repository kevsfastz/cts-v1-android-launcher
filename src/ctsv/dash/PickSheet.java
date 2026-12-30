package ctsv.dash;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.widget.AbsListView;
import android.widget.AdapterView;
import android.widget.BaseAdapter;
import android.widget.EditText;
import android.widget.GridView;
import android.widget.ListView;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;

/** What a place shows: every reading of the car, in groups, or by the search box. Beside each one stands what the car says now. */
final class PickSheet extends GaugeSheet {
    private final String id;
    private final int at;
    /** a picture lies behind it, not black */
    private final boolean colored;
    private final String now;
    private final EditText box;
    private final TextView sub;
    private final Groups groups;
    private final Cells cells;
    private final Search search;
    private List<GaugeValue> shown = new ArrayList<GaugeValue>();
    private String group = GaugeValues.MOST, words = "";

    PickSheet(final GaugePage g, String id, int at) {
        super(g);
        this.id = id;
        this.at = at;
        GaugePages.Page p = g.find(id);
        colored = GaugeFace.of(p.look()).picture != null;
        now = at < p.places.size() ? p.places.get(at).value() : "";
        GaugeParts.Head.in(this, p.name() + ", gauge " + (at + 1), close);
        sub = GaugeParts.text(this, "", 21f, 300, 106, GaugeParts.LINE, 40f, 85.8f, 400f);
        addView(search = new Search(), Ui.at(456f, 8f, 528f, 72f));
        box = g.field(this, 510f, 21f, 402f, 46f, 20f, 400, 100, 40, new Runnable() {
            @Override
            public void run() {
                g.hideKeys(PickSheet.this);
            }
        });
        hint();
        box.setHintTextColor(GaugeParts.SOFT);
        box.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int a, int b, int c) {
            }

            @Override
            public void onTextChanged(CharSequence s, int a, int b, int c) {
            }

            @Override
            public void afterTextChanged(Editable e) {
                String s = e.toString().trim();
                if (s.equals(words)) return;
                words = s;
                fill();
            }
        });
        addView(groups = new Groups(), Ui.at(40f, 104f, 292f, 408f));
        addView(cells = new Cells(), Ui.at(356f, 104f, 652f, 408f));
        fill();
    }

    private void fill() {
        boolean find = !words.isEmpty();
        shown = find ? g.values().search(words) : g.values().in(group);
        sub.setText(find ? shown.size() + " found" : "What do you want to see here?");
        groups.setVisibility(find ? INVISIBLE : VISIBLE);
        cells.look(find);
        search.invalidate();
        again();
    }

    @Override
    void book() {
        hint();
        ((BaseAdapter) groups.getAdapter()).notifyDataSetChanged();
        fill();
    }

    private void hint() {
        // nobody knows how many there are before the Book has been read
        box.setHint(g.values().read() ? "Search all " + String.format(java.util.Locale.US, "%,d", g.values().count()) + " readings" : "Search all readings");
    }

    /** What is on the glass is asked for, a moment after the finger is gone. */
    private void again() {
        removeCallbacks(ask);
        postDelayed(ask, 300);
    }

    private final Runnable ask = new Runnable() {
        @Override
        public void run() {
            g.lookAgain();
        }
    };

    @Override
    void left() {
        removeCallbacks(ask);
        g.hideKeys(this);
    }

    @Override
    Collection<GaugeValue> values() {
        List<GaugeValue> l = new ArrayList<GaugeValue>();
        int from = cells.getFirstVisiblePosition(), to = cells.getLastVisiblePosition();
        for (int i = Math.max(0, from); i <= to && i < shown.size(); i++) l.add(shown.get(i));
        return l;
    }

    @Override
    void feed(GaugeFeed f, double rpm, long t) {
        for (int i = 0; i < cells.getChildCount(); i++) ((Cell) cells.getChildAt(i)).look(f, t);
    }

    private void pick(GaugeValue v) {
        GaugePages.Page p = g.find(id);
        while (p.places.size() <= at) p.places.add(new GaugePages.Place(""));
        p.places.get(at).value(v.id);
        p.touch();
        g.save();
        g.picked(this, id, at);
        // nobody has said yet which gauge it is
        if (v.id.equals(Book.WIDEBAND) && WidebandSet.gauge(Prefs.of(a))[0] == null) g.openSheet(new WidebandSheet(g));
    }

    /** The look of the search box; the letters are in the field over it. */
    private final class Search extends View implements Spots.Has {
        private final RectF r = new RectF();

        Search() {
            super(PickSheet.this.getContext());
        }

        @Override
        protected void onDraw(Canvas c) {
            c.scale(Ui.s, Ui.s);
            c.translate(0f, 13f);
            Gauge.Pens p = Gauge.pens();
            boolean in = box != null && box.hasFocus();
            r.set(0.8f, 0.8f, 527.2f, 45.2f);
            p.fill.setColor(in ? 0x17ffffff : 0x0dffffff);
            p.line.setStrokeWidth(in ? 1.6f : 1f);
            p.line.setColor(in ? Theme.cur.acc : 0x33ffffff);
            c.drawRoundRect(r, 22.5f, 22.5f, p.fill);
            c.drawRoundRect(r, 22.5f, 22.5f, p.line);
            p.line.setStrokeWidth(2f);
            p.line.setColor(0xffc9cbce);
            c.drawCircle(27f, 21f, 7.5f, p.line);
            p.round.setStrokeWidth(2f);
            p.round.setColor(0xffc9cbce);
            c.drawLine(32.5f, 26.5f, 38.5f, 32.5f, p.round);
            if (words.isEmpty()) return;
            c.drawLine(494f, 17f, 506f, 29f, p.round);
            c.drawLine(494f, 29f, 506f, 17f, p.round);
        }

        @Override
        public void spots(Spots to) {
            to.add("search", 0f, 13f, 456f, 46f, 0f, 0f, 456f, 72f);
            to.add("empty it", 490f, 30f, 12f, 12f, 456f, 0f, 72f, 72f);
        }

        @Override
        public boolean onTouchEvent(MotionEvent e) {
            if (e.getAction() != MotionEvent.ACTION_UP) return true;
            if (e.getX() / Ui.s > 456f) box.setText("");
            else g.showKeys(box);
            return true;
        }
    }

    /** A row of such a list takes the finger over all of its height; what is drawn of it, and how far that is in */
    static final float ROW = Spots.FINGER, TILE = 64f, IN = 4f;
    /** the same for a list that only opens while parked: the pages, and the makers of a wideband */
    static final float LOW = Spots.LIST, LOW_TILE = 52f, LOW_IN = 3f;

    /** It fades out at its lower end: whoever makes one draws a SoftEdge over its rows. */
    static void fades(AbsListView l) {
        l.setSelector(new android.graphics.drawable.ColorDrawable(0));
        l.setVerticalScrollBarEnabled(false);
        l.setOverScrollMode(OVER_SCROLL_NEVER);
        l.setCacheColorHint(0);
    }

    /** A bar at the right end of a list says that there is more, and where one is. */
    static void bar(Canvas c, AbsListView l, int all, int seen, int from) {
        if (all <= seen || seen <= 0) return;
        float w = l.getWidth(), h = l.getHeight();
        c.save();
        c.translate(0f, l.getScrollY());
        Gauge.pens().fill.setColor(0x57ffffff);
        c.drawRoundRect(w - 8f * Ui.s, h * from / all, w - 4f * Ui.s, h * Math.min(all, from + seen) / all, 2f * Ui.s, 2f * Ui.s, Gauge.pens().fill);
        c.restore();
    }

    private final class Groups extends ListView {
        Groups() {
            super(PickSheet.this.getContext());
            fades(this);
            setDivider(null);
            setDividerHeight(0);
            setAdapter(new BaseAdapter() {
                @Override
                public int getCount() {
                    return g.values().groups().size();
                }

                @Override
                public Object getItem(int i) {
                    return g.values().groups().get(i);
                }

                @Override
                public long getItemId(int i) {
                    return i;
                }

                @Override
                public View getView(int i, View old, ViewGroup parent) {
                    Row r = old instanceof Row ? (Row) old : new Row(getContext());
                    r.set((String) getItem(i));
                    return r;
                }
            });
            setOnItemClickListener(new AdapterView.OnItemClickListener() {
                @Override
                public void onItemClick(AdapterView<?> p, View view, int i, long l) {
                    group = g.values().groups().get(i);
                    for (int k = 0; k < getChildCount(); k++) getChildAt(k).invalidate();
                    fill();
                    cells.setSelection(0);
                }
            });
        }

        @Override
        protected void dispatchDraw(Canvas c) {
            int layer = colored ? SoftEdge.layer(c, this) : 0;
            super.dispatchDraw(c);
            if (colored) SoftEdge.fade(c, this, layer);
            else SoftEdge.over(c, this, false);
        }
    }

    private final class Row extends View {
        private String t = "", n = "";
        private final Paint name = Ui.paint(21f, 300, 100, 0xffdfe1e4, Paint.Align.LEFT), on = Ui.paint(21f, 400, 100, Ui.WHITE, Paint.Align.LEFT), count = Ui.paint(18f, 300, 100, GaugeParts.SOFT, Paint.Align.RIGHT);

        Row(Context c) {
            super(c);
        }

        void set(String group) {
            t = group;
            n = String.valueOf(g.values().in(group).size());
            invalidate();
        }

        @Override
        protected void onMeasure(int w, int h) {
            setMeasuredDimension(Ui.px(292f), Ui.px(ROW));
        }

        @Override
        protected void onDraw(Canvas c) {
            c.scale(Ui.s, Ui.s);
            boolean me = t.equals(group);
            c.translate(0f, IN);
            GaugeParts.tile(c, 0f, 0f, 292f, TILE, me);
            c.drawText(t, 18f, 39.5f, me ? on : name);
            count.setColor(me ? Ui.WHITE : GaugeParts.SOFT);
            c.drawText(n, 276f, 39f, count);
        }
    }

    private final class Cells extends GridView {
        private boolean three;

        Cells() {
            super(PickSheet.this.getContext());
            fades(this);
            setStretchMode(NO_STRETCH);
            setVerticalSpacing(0);
            setNumColumns(2);
            setAdapter(new BaseAdapter() {
                @Override
                public int getCount() {
                    return shown.size();
                }

                @Override
                public Object getItem(int i) {
                    return shown.get(i);
                }

                @Override
                public long getItemId(int i) {
                    return i;
                }

                @Override
                public View getView(int i, View old, ViewGroup parent) {
                    Cell c = old instanceof Cell ? (Cell) old : new Cell(getContext());
                    c.set(shown.get(i), three ? 304f : 308f);
                    return c;
                }
            });
            setOnItemClickListener(new AdapterView.OnItemClickListener() {
                @Override
                public void onItemClick(AdapterView<?> p, View view, int i, long l) {
                    pick(shown.get(i));
                }
            });
            setOnScrollListener(new OnScrollListener() {
                @Override
                public void onScrollStateChanged(AbsListView v, int state) {
                    if (state == SCROLL_STATE_IDLE) again();
                }

                @Override
                public void onScroll(AbsListView v, int first, int seen, int all) {
                    invalidate();
                }
            });
        }

        void look(boolean three) {
            this.three = three;
            setColumnWidth(Ui.px(three ? 304f : 308f));
            setHorizontalSpacing(Ui.px(three ? 16f : 12f));
            setNumColumns(three ? 3 : 2);
            setLayoutParams(three ? Ui.at(40f, 104f, 968f, 408f) : Ui.at(356f, 104f, 652f, 408f));
            ((BaseAdapter) getAdapter()).notifyDataSetChanged();
            setSelection(0);
        }

        @Override
        protected void dispatchDraw(Canvas c) {
            int layer = colored ? SoftEdge.layer(c, this) : 0;
            super.dispatchDraw(c);
            bar(c, this, computeVerticalScrollRange(), computeVerticalScrollExtent(), computeVerticalScrollOffset());
            if (colored) SoftEdge.fade(c, this, layer);
            else SoftEdge.over(c, this, false);
        }
    }

    /** One reading: its name, and what the car says right now. */
    private final class Cell extends View {
        private GaugeValue v;
        private float w;
        private long of;
        private String name = "", more = "", says = "";
        private final Paint n = Ui.paint(20f, 300, 100, Ui.TEXT, Paint.Align.LEFT), on = Ui.paint(20f, 400, 100, Ui.WHITE, Paint.Align.LEFT), val = Ui.paint(18f, 300, 100, GaugeParts.SOFT, Paint.Align.RIGHT);
        private final RectF r = new RectF();
        private float room = -1f;

        Cell(Context c) {
            super(c);
        }

        void set(GaugeValue v, float w) {
            this.v = v;
            this.w = w;
            says = "";
            room = -1f;
            invalidate();
        }

        void look(GaugeFeed f, long t) {
            double x = f.now(v, t);
            long step = v.seen(x);
            if (step == of && !says.isEmpty()) return;
            of = step;
            // behind an angle its sign stands already
            String s = v.text(x), u = v.angle() ? "" : v.unitWord();
            if (s.length() > 12) s = s.substring(0, 11) + "…";
            s = Double.isNaN(x) ? s : GaugeValue.with(s, u);
            if (s.equals(says)) return;
            says = s;
            invalidate();
        }

        @Override
        protected void drawableStateChanged() {
            super.drawableStateChanged();
            invalidate();
        }

        @Override
        protected void onMeasure(int a, int b) {
            setMeasuredDimension(Ui.px(w), Ui.px(ROW));
        }

        @Override
        protected void onDraw(Canvas c) {
            c.scale(Ui.s, Ui.s);
            c.translate(0f, (ROW - 56f) / 2f);
            boolean me = v.id.equals(now);
            Gauge.Pens p = Gauge.pens();
            r.set(0.5f, 0.5f, w - 0.5f, 55.5f);
            p.fill.setColor(me ? Ui.alpha(Theme.cur.glow, 0.28f) : isPressed() ? 0x24ffffff : 0x0dffffff);
            p.line.setStrokeWidth(1f);
            p.line.setColor(me ? Theme.cur.acc : 0x33ffffff);
            c.drawRoundRect(r, 27.5f, 27.5f, p.fill);
            c.drawRoundRect(r, 27.5f, 27.5f, p.line);
            val.setColor(me ? Ui.WHITE : GaugeParts.SOFT);
            float free = w - 26f - 24f - (says.isEmpty() ? 0f : val.measureText(says) + 12f);
            Paint q = me ? on : n;
            if (free != room) fit(q, free);
            q.setTextSize(more.isEmpty() ? 20f : 18f);
            c.drawText(name, 26f, more.isEmpty() ? 35f : 24.5f, q);
            c.drawText(more, 26f, 44.5f, q);
            c.drawText(says, w - 24f, 34.3f, val);
        }

        private void fit(Paint q, float free) {
            room = free;
            q.setTextSize(20f);
            name = v.label;
            more = "";
            if (q.measureText(name) <= free) return;
            // two lines: which bank or which cylinder stands at the end of the name
            q.setTextSize(18f);
            int cut = Math.min(name.length() - 1, q.breakText(name, true, free, null)), space = name.lastIndexOf(' ', cut);
            if (space > 0) cut = space;
            more = PickSheet.fit(name.substring(cut).trim(), q, free);
            name = name.substring(0, cut).trim();
        }
    }

    /** As much of a long name as there is room for. */
    static String fit(String t, Paint p, float w) {
        if (p.measureText(t) <= w) return t;
        int n = p.breakText(t, true, w - p.measureText("…"), null);
        return t.substring(0, Math.max(1, n)).trim() + "…";
    }
}
