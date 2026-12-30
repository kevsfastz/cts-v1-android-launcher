package ctsv.dash;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.view.MotionEvent;
import android.view.VelocityTracker;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.Scroller;

import java.util.ArrayList;

/**
 * Everything that is set stands in one of these. On a page it has two columns, with the names of the groups over them: rows of 54 high, which is
 * 12 mm on a radio of ten inches and Google's least for a car, so all of a page can be seen without rolling it. big: one
 * column across the page with rows of 72, for the first start.
 * When there is more than has room it rolls, and stands so that no row is cut at its upper edge. The rows are drawn once and then only moved,
 * so nothing is made or written while it rolls. A finger on a slider decides with its first way: up or down rolls the list, sideways moves the
 * slider, and from then on it stays with that.
 */
class Rows extends FrameLayout implements Spots.Has {
    static final int SWITCH = 1, SEG = 2, SLIDER = 3, STEP = 4, VALUE = 5, NOTE = 6, BLOCK = 7, HEAD = 8;
    /** where it stands on a page, how wide it is, and how much of it can be seen */
    static final float X = 40f, TOP = 84f, W = 944f, HIGH = 432f;
    /** on a page without the bar at the bottom there is room for one more row */
    static final float NO_BAR = 486f;
    /** a row in two columns, one in a big list, and the name of a group */
    static final float ROW = 54f, BIG = 72f, GROUP = 27f;
    /** the columns: how wide, where the second one begins, and up to where the finger is on the first */
    static final float COL = 460f, SECOND = 484f, HALF = 472f;
    /** how long a slider is in two columns: the longest name beside one has room */
    static final float LINE = 176f;
    /** for col(): across both of them; and one row here, the next one there */
    static final int ACROSS = -1, BOTH = 2;
    /** the bar beside it that says where one is */
    private static final float BAR = 959f, WIDE = 964f;
    /** so far a finger goes before it means something, and so long it lies before the row says that it has felt it */
    private static final float WAY = 10f;
    /** so far to any side it is no tap any more: 5 mm on a radio of ten inches, a finger in a car that shakes goes less */
    private static final float ASIDE = 24f;
    private static final int FELT_MS = 60, SETTLE_MS = 220;

    /** What differs between the two: how large everything is. */
    private final boolean big;
    private final float row, in, btnH, btnLeast, btnPad, gap, segH, slider, slideText, knob, stepText, flipW, flipH, apart, nameSize, valueSize, valueLeast;

    interface Fmt {
        String of(int v);
    }

    interface Change {
        void on(Item it, int button);
    }

    /** A tap on a row whose quiet line is short for something longer. */
    interface Tell {
        void all(Item it);
    }

    static final class Item {
        int kind;
        String id = "", label = "", text = "", sub = "";
        /** 0 = the quiet color */
        int subColor;
        String[] choices, buttons;
        int value, min, max;
        Fmt fmt;
        /** a slider with a line for each step */
        boolean marks;
        /** a view of its own: how high */
        float high;
        private View view;
        /** the column it stands in: 0, 1 or ACROSS */
        int col;

        /** where it stands: from the top of the list, how high, from the left, how wide */
        float top, tall, x, w;
        /** its choices or buttons, from and to, and what stands on the buttons */
        private float[] x0 = {}, x1 = {};
        private String[] words = {};
        private Path[] first;
        private String shown = "", line = "";
        private float textSize, segSize;
        private boolean narrow;
        /** where its control begins: left of it is the name. low: so far under the name, when they have no room beside each other */
        private float left, low;
        /** the quiet line has the whole width, under the row */
        private boolean under;
        /** there is more to say than has room under the name */
        boolean more;

        /** All of the quiet line; without one it is the value that has no room beside the name. */
        String all() {
            return sub.isEmpty() ? text : sub;
        }
    }

    final ArrayList<Item> items = new ArrayList<Item>();
    Change change;
    Tell tell;
    private final Body body;
    private final Bar bar;
    private final Scroller roll;
    private final float seen;
    /** so far it can be moved up, and where it may stand */
    private float most;
    private float[] stops = {0f};
    private boolean laid;
    /** how far it has been moved up */
    private float y;

    /** Two columns, as high as a page. */
    Rows(Context c) {
        this(c, false, HIGH);
    }

    /** Two columns, and so much of them can be seen. */
    Rows(Context c, float high) {
        this(c, false, high);
    }

    /** One column with large rows; high: so much of it can be seen. */
    static Rows big(Context c, float high) {
        return new Rows(c, true, high);
    }

    private Rows(Context c, boolean big, float high) {
        super(c);
        this.big = big;
        seen = high;
        row = big ? BIG : ROW;
        in = big ? 26f : 2f;
        btnH = big ? 54f : 40f;
        btnLeast = big ? 112f : 78f;
        btnPad = big ? 56f : 36f;
        gap = big ? 12f : 10f;
        segH = big ? 52f : 40f;
        slider = big ? 472f : LINE;
        slideText = big ? 122f : 84f;
        knob = big ? 22f : 16f;
        stepText = big ? 112f : 76f;
        flipW = big ? 78f : 66f;
        flipH = big ? 40f : 36f;
        apart = big ? 24f : 14f;
        nameSize = big ? 26f : 21f;
        valueSize = big ? 26f : 20f;
        valueLeast = big ? 20f : 17f;
        name = Ui.paint(nameSize, big ? 400 : 380, big ? 106 : 104, Ui.WHITE, Paint.Align.LEFT);
        sub = Ui.paint(big ? 20f : 15.5f, 300, big ? 100 : 102, Ink.LINE, Paint.Align.LEFT);
        val = Ui.paint(valueSize, 300, 106, big ? Ui.WHITE : 0xfff2f3f4, Paint.Align.RIGHT);
        btn = Ui.paint(big ? 22f : 18f, 300, 100, Ui.TEXT, Paint.Align.CENTER);
        roll = new Scroller(c, new android.view.animation.DecelerateInterpolator(1.7f));
        addView(body = new Body(c), Ui.in(0f, 0f, W, seen));
        addView(bar = new Bar(c), Ui.in(BAR, 0f, 3f, seen));
    }

    /** Its place on a page. */
    static LayoutParams place(float top, float high) {
        return Ui.at(X, top, WIDE, high);
    }

    // ---------- what is in it ----------

    private int col, turn;
    /** the name of the group that begins with the next row: without a row there is none */
    private String begins;

    /** What comes from here on stands in this column: 0, 1, ACROSS or BOTH. */
    Rows col(int c) {
        col = c;
        begins = null;
        turn = 0;
        return this;
    }

    void group(String label) {
        begins = label;
    }

    Item add(int kind, String id, String label) {
        if (begins != null) {
            String g = begins;
            begins = null;
            items.add(item(HEAD, "", g));
        }
        Item it = item(kind, id, label);
        items.add(it);
        again();
        return it;
    }

    private Item item(int kind, String id, String label) {
        Item it = new Item();
        it.kind = kind;
        it.id = id;
        it.label = label;
        it.col = big ? 0 : col == BOTH ? turn++ % 2 : col;
        return it;
    }

    /** A line across both columns, before this one of the items: what comes behind it begins under both of them. */
    Item across(int before, String id, String label, String sub) {
        Item it = item(HEAD, id, label);
        it.col = ACROSS;
        it.sub = sub;
        items.add(before, it);
        again();
        return it;
    }

    Item across(String id, String label, String sub) {
        return across(items.size(), id, label, sub);
    }

    void clear() {
        items.clear();
        col(0);
        for (int i = body.getChildCount() - 1; i >= 0; i--) body.removeViewAt(i);
        again();
    }

    Item sw(String id, String label) {
        return add(SWITCH, id, label);
    }

    Item seg(String id, String label, String... choices) {
        Item it = add(SEG, id, label);
        it.choices = choices;
        return it;
    }

    Item slider(String id, String label, int min, int max, Fmt fmt) {
        Item it = add(SLIDER, id, label);
        it.min = min;
        it.max = max;
        it.fmt = fmt;
        return it;
    }

    Item step(String id, String label, String... choices) {
        Item it = add(STEP, id, label);
        it.choices = choices;
        return it;
    }

    Item value(String id, String label, String... buttons) {
        Item it = add(VALUE, id, label);
        it.buttons = buttons;
        return it;
    }

    /** Words across the page, and nothing to tap. */
    Item note(String id, String label) {
        Item it = add(NOTE, id, label);
        it.col = big ? 0 : ACROSS;
        return it;
    }

    /** A view of its own across the page, so high. */
    Item block(String id, View v, float high) {
        Item it = add(BLOCK, id, "");
        it.col = big ? 0 : ACROSS;
        it.high = high;
        it.view = v;
        float at = 0f;
        for (Item x : items) if (x != it) at += x.kind == BLOCK ? x.high : x.kind == HEAD ? GROUP : row;
        body.addView(v, Ui.in(0f, at, W, high));
        return it;
    }

    Item find(String id) {
        for (Item it : items) if (it.id.equals(id)) return it;
        return null;
    }

    void set(String id, int v) {
        Item it = find(id);
        if (it != null && it.value != v) {
            it.value = v;
            // a finger on a switch means the other one of what it saw
            if (it == held && it.kind == SWITCH) drop();
            again();
        }
    }

    void set(String id, boolean v) {
        set(id, v ? 1 : 0);
    }

    void text(String id, String t) {
        Item it = find(id);
        if (it != null && !t.equals(it.text)) {
            it.text = t;
            again();
        }
    }

    void sub(String id, String t, int color) {
        Item it = find(id);
        if (it == null || t.equals(it.sub) && color == it.subColor) return;
        it.sub = t;
        it.subColor = color;
        again();
    }

    void sub(String id, String t) {
        sub(id, t, 0);
    }

    void buttons(String id, String... b) {
        Item it = find(id);
        if (it == null || java.util.Arrays.equals(b, it.buttons)) return;
        it.buttons = b;
        // the finger went down on another one
        if (it == held) drop();
        again();
    }

    /** Something is another one: measured and drawn anew with the next picture. */
    void again() {
        laid = false;
        body.invalidate();
    }

    // ---------- where everything stands ----------

    private final Paint name, sub, val, btn, seg = Ui.paint(18f, 300, 106, 0xffc9cbce, Paint.Align.CENTER), head = Ui.paint(17f, 300, 104, 0xff9aa6b4, Paint.Align.LEFT),
            fill = new Paint(Paint.ANTI_ALIAS_FLAG), line = Ui.stroke(1f, 0), sign = Ui.stroke(2.5f, Ui.TEXT);
    private final Typeface on = Ui.face(500, 106), off = Ui.face(300, 106), onNarrow = Ui.face(500, 98), offNarrow = Ui.face(300, 98);
    private final RectF r = new RectF();
    /** the choices of a row, from the size they should have to the least: the letters, and the room beside them */
    private static final float[][] SEGS = {{18f, 13f}, {17.5f, 10f}, {17f, 8.5f}, {16f, 7f}};
    /** a choice is that wide at least */
    private static final float SEG_LEAST = 46f;

    private void lay() {
        if (laid) return;
        laid = true;
        float[] at = {0f, 0f};
        for (Item it : items) {
            lay(it);
            if (it.col == ACROSS) {
                it.top = Math.max(at[0], at[1]);
                at[0] = at[1] = it.top + it.tall;
            } else {
                it.top = at[it.col];
                at[it.col] += it.tall;
            }
            if (it.view == null) continue;
            LayoutParams p = (LayoutParams) it.view.getLayoutParams();
            if (p.topMargin != Ui.px(it.top)) {
                p.topMargin = Ui.px(it.top);
                it.view.setLayoutParams(p);
            }
        }
        stops(Math.max(at[0], at[1]));
        LayoutParams p = (LayoutParams) body.getLayoutParams();
        int high = Ui.px(most + seen);
        if (p.height != high) {
            p.height = high;
            body.setLayoutParams(p);
            bar.invalidate();
        }
        y = does == ROLL || !roll.isFinished() ? Ui.clamp(y, 0f, most) : near(y);
        move();
    }

    /** Where it may stand: never with a row cut at the upper edge, in either column. */
    private void stops(float all) {
        java.util.TreeSet<Float> l = new java.util.TreeSet<Float>();
        l.add(0f);
        most = 0f;
        if (all > seen + 0.5f) {
            for (int i = 0; i < items.size(); i++) {
                // the name of a group stays with its first row
                boolean named = i > 0 && items.get(i - 1).kind == HEAD && items.get(i - 1).col == items.get(i).col;
                if (!named && whole(items.get(i).top)) l.add(items.get(i).top);
            }
            Float last = l.ceiling(all - seen - 0.5f);
            if (last == null) l.add(last = all - seen);
            most = last;
            l = new java.util.TreeSet<Float>(l.headSet(most, true));
        }
        stops = new float[l.size()];
        int i = 0;
        for (float f : l) stops[i++] = f;
    }

    private boolean whole(float at) {
        for (Item it : items) if (it.top < at - 0.5f && it.top + it.tall > at + 0.5f) return false;
        return true;
    }

    /** The closest place where it may stand. */
    private float near(float at) {
        float best = stops[0];
        for (float f : stops) if (Math.abs(f - at) < Math.abs(best - at)) best = f;
        return best;
    }

    private void lay(Item it) {
        it.x = it.col == 1 ? SECOND : 0f;
        it.w = big || it.col == ACROSS ? W : COL;
        it.tall = it.kind == HEAD ? GROUP : it.kind == BLOCK ? it.high : row;
        it.low = 0f;
        it.under = it.more = false;
        it.line = it.shown = "";
        it.x0 = it.x1 = new float[0];
        it.left = it.w - in;
        if (it.kind == HEAD || it.kind == BLOCK || it.kind == NOTE) return;
        name.setTextSize(nameSize);
        float right = it.w - in, from = in + name.measureText(it.label) + (!big && it.kind == SLIDER ? 10f : apart), left = control(it, right - from);
        // the name and its control have no room beside each other: then it stands under the name
        if (!big && left < from - 0.5f) {
            it.low = row;
            it.tall = 2f * row;
            left = control(it, right - in);
        }
        val.setTextSize(it.textSize = valueSize);
        String rest = it.sub;
        if ((it.kind == VALUE || it.kind == SWITCH) && !it.text.isEmpty()) {
            // the name has its place, the value gets the rest: a little smaller first, then it goes under the name, then it is shorter
            float to = left - (it.kind == VALUE && it.x0.length == 0 ? 0f : big ? 20f : 14f), may = to - (it.low > 0f ? in : from), w = val.measureText(it.text);
            if (w > may) val.setTextSize(it.textSize = Math.max(valueLeast, valueSize * may / w));
            if (!big && it.sub.isEmpty() && val.measureText(it.text) > may) rest = it.text;
            else {
                it.shown = PickSheet.fit(it.text, val, may);
                left = to - val.measureText(it.shown);
            }
        }
        it.left = left;
        if (rest.isEmpty()) return;
        // one quiet line and no more: what is longer is said in short, and all of it comes after a tap
        float may = (it.low > 0f ? right : left - (big ? 24f : 12f)) - in;
        String brief = SettingsRows.brief(rest);
        if (!big && it.low == 0f && sub.measureText(rest) > may && sub.measureText(brief) > may - 20f) {
            it.under = true;
            it.tall += GROUP;
            may = right - in;
        }
        it.line = sub.measureText(rest) <= may ? rest : PickSheet.fit(brief, sub, may - (big ? 22f : 20f));
        it.more = !it.line.equals(rest);
    }

    /** Gives the control its place at the right end, in as much room as there is. Returns where it begins. */
    private float control(Item it, float room) {
        float right = it.w - in, left = right;
        if (it.kind == SEG) return segments(it, room);
        if (it.kind == VALUE) {
            int n = it.buttons == null ? 0 : it.buttons.length;
            it.x0 = new float[n];
            it.x1 = new float[n];
            it.words = n == 0 ? new String[0] : it.buttons.clone();
            float all = (n - 1) * gap;
            for (int i = 0; i < n; i++) all += Math.max(btnLeast, btn.measureText(it.words[i]) + btnPad);
            // a driver with a very long name
            if (!big && n > 0 && all > room) for (int i = 0; i < n; i++) it.words[i] = PickSheet.fit(it.words[i], btn, (room - (n - 1) * gap) / n - btnPad);
            for (int i = n - 1; i >= 0; i--) {
                it.x1[i] = left;
                it.x0[i] = left -= Math.max(btnLeast, btn.measureText(it.words[i]) + btnPad);
                if (i > 0) left -= gap;
            }
            return left;
        }
        if (it.kind == STEP) {
            it.x0 = new float[]{right - 2f * btnH - stepText, right - btnH};
            it.x1 = new float[]{it.x0[0] + btnH, right};
            return it.x0[0];
        }
        return it.kind == SWITCH ? right - flipW : it.kind == SLIDER ? slideFrom(it) - knob : right;
    }

    private float slideFrom(Item it) {
        return it.w - in - slideText - slider;
    }

    private void letters(Item it, boolean chosen) {
        seg.setTextSize(it.segSize);
        seg.setTypeface(chosen ? it.narrow ? onNarrow : on : it.narrow ? offNarrow : off);
    }

    private float segments(Item it, float room) {
        int n = it.choices.length;
        it.x0 = new float[n];
        it.x1 = new float[n];
        float x = 0f;
        for (int k = 0; k < (big ? 1 : SEGS.length); k++) {
            it.segSize = big ? 22f : SEGS[k][0];
            it.narrow = k >= 2;
            // as wide as when it is the chosen one, so nothing moves under the finger
            letters(it, true);
            x = it.w - in;
            for (int i = n - 1; i >= 0; i--) {
                it.x1[i] = x;
                it.x0[i] = x -= big ? Math.max(84f, seg.measureText(it.choices[i]) + 40f) : Math.max(SEG_LEAST, seg.measureText(it.choices[i]) + 2f * SEGS[k][1]);
            }
            if (it.w - in - x <= room) break;
        }
        // the two ends are round, and a clip for that is slow
        it.first = new Path[n];
        for (int i = 0; i < n; i++) {
            if (i > 0 && i < n - 1) continue;
            Path p = new Path();
            r.set(it.x0[i], (row - segH) / 2f, it.x1[i], (row + segH) / 2f);
            float a = i == 0 ? segH / 2f : 0f, b = i == n - 1 ? segH / 2f : 0f;
            p.addRoundRect(r, new float[]{a, a, b, b, b, b, a, a}, Path.Direction.CW);
            it.first[i] = p;
        }
        return x;
    }

    // ---------- the rows, drawn once ----------

    private final class Body extends FrameLayout {
        Body(Context c) {
            super(c);
            setWillNotDraw(false);
        }

        @Override
        protected void onDraw(Canvas c) {
            lay();
            if (items.isEmpty()) return;
            // taken back at the end: Android draws the views that lie in it on the same canvas
            c.save();
            c.scale(Ui.s, Ui.s);
            if (big) {
                fill.setColor(0x09ffffff);
                c.drawRect(0f, 0f, W, most + seen, fill);
                line.setStrokeWidth(1f);
                line.setColor(0x2effffff);
                c.drawRect(0.5f, 0.5f, W - 0.5f, most + seen - 0.5f, line);
            }
            for (int i = 0; i < items.size(); i++) {
                Item it = items.get(i);
                if (big && i > 0) {
                    fill.setColor(0x21ffffff);
                    c.drawRect(1f, it.top, W - 1f, it.top + 1f, fill);
                }
                if (it.kind == BLOCK) continue;
                c.save();
                c.translate(it.x, it.top);
                if (it.kind == HEAD) {
                    // one that nothing follows stands a little apart from what is over it
                    float base = i == items.size() - 1 ? 24f : 19f;
                    c.drawText(it.label, in, base, head);
                    float x = in + head.measureText(it.label) + 18f;
                    if (!it.sub.isEmpty()) c.drawText(PickSheet.fit(it.sub, head, it.w - in - x), x, base, head);
                } else {
                    row(c, it, it == felt ? feltPart : NONE);
                    if (!big && it.kind != NOTE) {
                        fill.setColor(0x26ffffff);
                        c.drawRect(0f, it.tall - 1f, it.w, it.tall, fill);
                    }
                }
                c.restore();
            }
            c.restore();
        }
    }

    private static final int NONE = -1, ALL = 100, NAME = 101;

    /** Where a line of that size stands, so that it is in the middle there. */
    private static float base(float mid, float size) {
        return mid + 0.347f * size;
    }

    private void row(Canvas c, Item it, int pressed) {
        if (pressed == ALL || pressed == NAME) {
            fill.setColor(0x14ffffff);
            c.drawRect(big ? 1f : 0f, big ? 1f : 0f, big ? W - 1f : it.w, it.tall - (big ? 0f : 1f), fill);
        }
        boolean two = !it.line.isEmpty() && !it.under;
        name.setTextSize(two && !big ? 19f : nameSize);
        c.drawText(it.label, in, two ? big ? 32f : 23f : base(row / 2f, nameSize), name);
        if (!it.line.isEmpty()) {
            float at = it.under ? row + 10f : big ? 58f : 43f;
            // a value that went under the name is no warning
            int color = it.subColor != 0 && !it.sub.isEmpty() ? it.subColor : Ink.LINE;
            sub.setColor(color);
            c.drawText(it.line, in, at, sub);
            if (it.more) {
                line.setStrokeWidth(1.8f);
                line.setColor(color);
                float x = in + sub.measureText(it.line) + (big ? 10f : 8f), k = big ? 5.5f : 4.5f, m = at - (big ? 7f : 5.5f);
                c.drawLine(x, m - k, x + k, m, line);
                c.drawLine(x + k, m, x, m + k, line);
            }
        }
        if (it.low > 0f) c.translate(0f, it.low);
        float right = it.w - in, mid = row / 2f;
        val.setTextAlign(Paint.Align.RIGHT);
        val.setTextSize(it.textSize);
        switch (it.kind) {
            case SWITCH:
                flip(c, right, it.value != 0);
                if (!it.shown.isEmpty()) c.drawText(it.shown, right - flipW - (big ? 20f : 14f), base(mid, valueSize), val);
                break;
            case SEG:
                choices(c, it, pressed);
                break;
            case SLIDER:
                slider(c, it);
                break;
            case STEP:
                round(c, it.x0[0], false, pressed == 0);
                round(c, it.x0[1], true, pressed == 1);
                val.setTextAlign(Paint.Align.CENTER);
                c.drawText(it.choices[Math.max(0, Math.min(it.choices.length - 1, it.value))], (it.x1[0] + it.x0[1]) / 2f, base(mid, valueSize), val);
                break;
            case VALUE:
                for (int i = 0; i < it.x0.length; i++) button(c, it.words[i], it.x0[i], it.x1[i], pressed == i);
                if (!it.shown.isEmpty()) c.drawText(it.shown, it.x0.length == 0 ? right : it.x0[0] - (big ? 20f : 14f), base(mid, valueSize), val);
                break;
            default:
        }
    }

    private void button(Canvas c, String t, float x0, float x1, boolean pressed) {
        r.set(x0 + 0.5f, (row - btnH) / 2f + 0.5f, x1 - 0.5f, (row + btnH) / 2f - 0.5f);
        fill.setColor(pressed ? 0x3dffffff : 0x0dffffff);
        c.drawRoundRect(r, btnH / 2f, btnH / 2f, fill);
        line.setStrokeWidth(1f);
        line.setColor(0x33ffffff);
        c.drawRoundRect(r, btnH / 2f, btnH / 2f, line);
        c.drawText(t, (x0 + x1) / 2f, base(row / 2f, btn.getTextSize()), btn);
    }

    private void round(Canvas c, float x, boolean plus, boolean pressed) {
        float m = x + btnH / 2f, y = row / 2f, arm = big ? 9.2f : 7.5f;
        fill.setColor(pressed ? 0x3dffffff : 0x0dffffff);
        c.drawCircle(m, y, btnH / 2f - 0.5f, fill);
        line.setStrokeWidth(1f);
        line.setColor(0x33ffffff);
        c.drawCircle(m, y, btnH / 2f - 0.5f, line);
        c.drawLine(m - arm, y, m + arm, y, sign);
        if (plus) c.drawLine(m, y - arm, m, y + arm, sign);
    }

    private void flip(Canvas c, float right, boolean is) {
        float mid = row / 2f, half = flipH / 2f;
        r.set(right - flipW + 0.75f, mid - half + 0.75f, right - 0.75f, mid + half - 0.75f);
        if (is) {
            fill.setColor(0xe0ffffff);
            c.drawRoundRect(r, half, half, fill);
        }
        line.setStrokeWidth(is ? 1f : 1.5f);
        line.setColor(is ? Ui.WHITE : 0x80ffffff);
        c.drawRoundRect(r, half, half, line);
        fill.setColor(is ? 0xff0b0c0d : 0x99ffffff);
        c.drawCircle(is ? right - half : right - flipW + half, mid, big ? 13f : 12f, fill);
    }

    private void choices(Canvas c, Item it, int pressed) {
        int n = it.x0.length;
        float top = (row - segH) / 2f, bottom = (row + segH) / 2f;
        for (int i = 0; i < n; i++) {
            boolean is = i == it.value;
            if (is || i == pressed) {
                fill.setColor(is ? 0xe0ffffff : 0x29ffffff);
                if (it.first[i] != null) c.drawPath(it.first[i], fill);
                else c.drawRect(it.x0[i], top, it.x1[i], bottom, fill);
            }
            if (i > 0 && !is && i - 1 != it.value) {
                fill.setColor(0x29ffffff);
                c.drawRect(it.x0[i], top + 1f, it.x0[i] + 1f, bottom - 1f, fill);
            }
            letters(it, is);
            seg.setColor(is ? 0xff0b0c0d : 0xffc9cbce);
            c.drawText(it.choices[i], (it.x0[i] + it.x1[i]) / 2f, base(row / 2f, it.segSize), seg);
        }
        r.set(it.x0[0] + 0.5f, top + 0.5f, it.x1[n - 1] - 0.5f, bottom - 0.5f);
        line.setStrokeWidth(1f);
        line.setColor(0x4dffffff);
        c.drawRoundRect(r, segH / 2f, segH / 2f, line);
    }

    private void slider(Canvas c, Item it) {
        float from = slideFrom(it), mid = row / 2f, thick = big ? 3f : 2.5f;
        float f = Ui.clamp((it.value - it.min) / (float) Math.max(1, it.max - it.min), 0f, 1f), x = from + slider * f;
        if (it.marks) {
            fill.setColor(0x80ffffff);
            for (int k = it.min; k <= it.max; k++) {
                float at = from + slider * (k - it.min) / (it.max - it.min);
                c.drawRect(at - 1f, mid + (big ? 10f : 8f), at + 1f, mid + (big ? 20f : 15f), fill);
            }
        }
        r.set(from, mid - thick, from + slider, mid + thick);
        fill.setColor(0x42ffffff);
        c.drawRoundRect(r, thick, thick, fill);
        r.set(from, mid - thick, x, mid + thick);
        fill.setColor(Ui.WHITE);
        c.drawRoundRect(r, thick, thick, fill);
        c.drawCircle(x, mid, knob, fill);
        if (!big) val.setTextSize(19f);
        c.drawText(it.fmt != null ? it.fmt.of(it.value) : Integer.toString(it.value), it.w - in, base(mid, val.getTextSize()), val);
    }

    /** Where one is. As long a part of its way as can be seen of the list. */
    private final class Bar extends View {
        private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);

        Bar(Context c) {
            super(c);
            p.setColor(0x8cffffff);
        }

        @Override
        protected void onDraw(Canvas c) {
            if (most <= 0f) return;
            c.scale(Ui.s, Ui.s);
            c.drawRoundRect(0f, 0f, 3f, seen * seen / (most + seen), 1.5f, 1.5f, p);
        }
    }

    // ---------- it rolls ----------

    private void move() {
        body.setTranslationY(-Math.round(y * Ui.s));
        bar.setTranslationY(Math.round(seen * y / (most + seen) * Ui.s));
    }

    /** The place it stands at, from 0; and how many there are behind the first one: 0 = all of it can be seen. */
    int top() {
        for (int i = 0; i < stops.length; i++) if (Math.abs(stops[i] - y) < 0.5f) return i;
        return -1;
    }

    int more() {
        lay();
        return stops.length - 1;
    }

    /** From the beginning, without a move. */
    void home() {
        to(0);
    }

    void to(int stop) {
        roll.abortAnimation();
        lay();
        y = stops[Math.max(0, Math.min(stops.length - 1, stop))];
        move();
    }

    private final Runnable rolls = new Runnable() {
        @Override
        public void run() {
            if (!roll.computeScrollOffset()) return;
            boolean there = roll.isFinished();
            y = Ui.clamp(there ? rest : roll.getCurrY() / 10f, 0f, most);
            move();
            if (!there) postOnAnimation(this);
        }
    };

    /** the place it is on its way to */
    private float rest;

    /** Let go: on with what it has, and it ends where no row is cut. */
    private void let(float speed) {
        float to = near(y);
        removeCallbacks(rolls);
        if (Math.abs(speed) > 150f) {
            roll.fling(0, Math.round(y * 10f), 0, Math.round(-speed * 10f), 0, 0, 0, Math.round(most * 10f));
            to = near(roll.getFinalY() / 10f);
            // at least the next one in that direction
            if (speed > 0f ? to >= y : to <= y) {
                float next = y;
                for (float f : stops) if (speed < 0f ? f > y + 0.5f && (next == y || f < next) : f < y - 0.5f && (next == y || f > next)) next = f;
                to = next == y ? near(y) : next;
            }
        }
        roll.abortAnimation();
        rest = to;
        if (to == y) return;
        // the last bit of a fling takes a second, and until then no row is whole: the same way in a time of its own
        roll.startScroll(0, Math.round(y * 10f), 0, Math.round((to - y) * 10f), (int) Ui.d(SETTLE_MS + Math.min(480, (int) Math.abs(to - y))));
        postOnAnimation(rolls);
    }

    // ---------- the finger ----------

    private static final int PRESS = 1, ROLL = 2, SLIDE = 3;
    private int does;
    private Item held;
    private int part;
    private Item felt;
    private int feltPart = NONE;
    private float downX, downY, lastY;
    private VelocityTracker vt;

    /** What is under the finger: the part of a row, ALL for a whole one, NONE for nothing. x and py: on the list, as the finger is. */
    private int part(Item it, float x, float py) {
        x -= it.x;
        float in = py + y - it.top;
        if (it.more && tell != null && (it.low > 0f ? in < row : x < it.left - (big ? 24f : 12f) || it.under && in >= row)) return NAME;
        // where the name has a line of its own, and beside the quiet line under it, there is nothing to tap
        if (it.kind != SWITCH && (in < it.low || in >= it.low + row)) return NONE;
        float end = it.w + 20f;
        switch (it.kind) {
            case SWITCH:
                return ALL;
            case SEG:
                for (int i = 0; i < it.x0.length; i++)
                    if (x >= it.x0[i] - (i == 0 ? 14f : 0f) && x < (i == it.x0.length - 1 ? end : it.x1[i])) return i;
                return NONE;
            case SLIDER:
                return x >= slideFrom(it) - knob - 6f && x <= slideFrom(it) + slider + knob + 6f ? 0 : NONE;
            case STEP:
                return x >= it.x0[0] - 14f && x < it.x1[0] + 14f ? 0 : x >= it.x0[1] - 14f ? 1 : NONE;
            case VALUE:
                for (int i = 0; i < it.x0.length; i++)
                    if (x >= it.x0[i] - (i == 0 ? 14f : gap / 2f) && x < (i == it.x0.length - 1 ? end : it.x1[i] + gap / 2f)) return i;
                return NONE;
            default:
                return NONE;
        }
    }

    private Item at(float x, float py) {
        lay();
        if (py < 0f || py >= seen) return null;
        int side = x < HALF ? 0 : 1;
        for (Item it : items) if ((big || it.col == ACROSS || it.col == side) && py + y >= it.top && py + y < it.top + it.tall) return it;
        return null;
    }

    private final Runnable feels = new Runnable() {
        @Override
        public void run() {
            if (does == PRESS && held != null && !knob(held)) felt(held, part);
        }
    };

    /** The finger is on the slider of this row, not on its name. */
    private boolean knob(Item it) {
        return it.kind == SLIDER && part != NAME;
    }

    private void felt(Item it, int part) {
        if (felt == it && feltPart == part) return;
        felt = it;
        feltPart = part;
        body.invalidate();
    }

    private void down(MotionEvent e) {
        downX = e.getX() / Ui.s;
        downY = lastY = e.getY() / Ui.s;
        if (vt == null) vt = VelocityTracker.obtain();
        else vt.clear();
        vt.addMovement(e);
        // a finger on a list that rolls stops it, and taps nothing
        boolean moving = !roll.isFinished();
        roll.abortAnimation();
        removeCallbacks(rolls);
        does = moving ? ROLL : PRESS;
        held = null;
        part = NONE;
    }

    /** Its first way says what it means: true when it rolls the list from now on. */
    private boolean rolls(MotionEvent e) {
        float dx = Math.abs(e.getX() / Ui.s - downX), dy = Math.abs(e.getY() / Ui.s - downY);
        if (does != PRESS || dy <= WAY || dy < dx || most <= 0f) return false;
        does = ROLL;
        lastY = e.getY() / Ui.s;
        removeCallbacks(feels);
        felt(null, NONE);
        return true;
    }

    /** For what stands in it with a view of its own. */
    @Override
    public boolean onInterceptTouchEvent(MotionEvent e) {
        if (e.getActionMasked() == MotionEvent.ACTION_DOWN) {
            down(e);
            return does == ROLL;
        }
        if (vt != null) vt.addMovement(e);
        return e.getActionMasked() == MotionEvent.ACTION_MOVE && (rolls(e) || aside(e));
    }

    /** It has gone too far for a tap, whichever way. */
    private boolean aside(MotionEvent e) {
        return Math.abs(e.getX() / Ui.s - downX) > ASIDE || Math.abs(e.getY() / Ui.s - downY) > ASIDE;
    }

    /** What the finger is on takes no tap from it any more. */
    private void drop() {
        held = null;
        felt(null, NONE);
    }

    @Override
    public boolean onTouchEvent(MotionEvent e) {
        float x = e.getX() / Ui.s, py = e.getY() / Ui.s;
        switch (e.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                if (does != ROLL) {
                    held = at(x, py);
                    part = held == null ? NONE : part(held, x, py);
                    if (part == NONE) held = null;
                    postDelayed(feels, FELT_MS);
                }
                if (getParent() != null) getParent().requestDisallowInterceptTouchEvent(true);
                return true;
            case MotionEvent.ACTION_MOVE:
                if (vt != null) vt.addMovement(e);
                if (does == PRESS && !rolls(e)) {
                    float dx = Math.abs(x - downX), dy = Math.abs(py - downY);
                    // up or down first: also where nothing rolls it is no slider any more, until the finger is lifted
                    if (held != null && knob(held) && dy > WAY && dy >= dx) drop();
                    else if (held != null && knob(held) && dx > WAY) does = SLIDE;
                    else if (held != null && !knob(held) && (aside(e) || at(x, py) != held || part(held, x, py) != part)) drop();
                }
                if (does == SLIDE) slide(held, x);
                else if (does == ROLL) {
                    y = Ui.clamp(y + lastY - py, 0f, most);
                    lastY = py;
                    move();
                }
                return true;
            case MotionEvent.ACTION_UP:
                int did = does;
                Item it = held;
                over();
                if (did == ROLL) {
                    vt.addMovement(e);
                    vt.computeCurrentVelocity(1000);
                    let(vt.getYVelocity() / Ui.s);
                } else if (did == PRESS && it != null && at(x, py) == it) {
                    if (knob(it)) slide(it, x);
                    else if (part(it, x, py) == part && !aside(e)) tapped(it, part);
                }
                return true;
            default:
                did = does;
                over();
                if (did == ROLL) let(0f);
                return true;
        }
    }

    private void over() {
        removeCallbacks(feels);
        does = 0;
        held = null;
        felt(null, NONE);
    }

    private void slide(Item it, float x) {
        int v = Math.round(it.min + Ui.clamp((x - it.x - slideFrom(it)) / slider, 0f, 1f) * (it.max - it.min));
        if (v == it.value) return;
        it.value = v;
        body.invalidate();
        if (change != null) change.on(it, 0);
    }

    private void tapped(Item it, int part) {
        if (part == NAME) {
            tell.all(it);
            return;
        }
        int button = 0;
        if (it.kind == SWITCH) it.value = it.value != 0 ? 0 : 1;
        else if (it.kind == SEG) {
            if (part == it.value) return;
            it.value = part;
        } else if (it.kind == STEP) {
            button = part == 0 ? -1 : 1;
            int v = Math.max(0, Math.min(it.choices.length - 1, it.value + button));
            if (v == it.value) return;
            it.value = v;
        } else button = part;
        body.invalidate();
        // the answer to a tap may give the row other buttons, or the list other rows
        if (change != null) change.on(it, button);
    }

    // ---------- for whoever measures it ----------

    /** All that can be tapped, as it is seen now. What stands in it with a view of its own says so itself. */
    @Override
    public void spots(Spots to) {
        lay();
        for (Item it : items) {
            float top = it.top - y;
            if (it.kind == BLOCK || it.kind == HEAD || top < -0.5f || top + it.tall > seen + 0.5f) continue;
            // the column up to the middle between the two
            float from = big || it.col <= 0 ? 0f : HALF, till = big || it.col != 0 ? W : HALF;
            if (it.more && tell != null) {
                float to2 = it.low > 0f ? till : it.x + it.left - (big ? 24f : 12f);
                to.add(it.label + ", all of it", it.x + in, top + 8f, to2 - it.x - in - 2f, (it.low > 0f ? row : it.tall) - 16f, from, top, to2 - from, it.low > 0f ? row : it.tall);
            }
            if (it.kind == NOTE) continue;
            float mid = top + it.low + row / 2f, right = it.x + it.w - in, up = top + it.low;
            if (it.kind == SWITCH) to.add(it.label, right - flipW, mid - flipH / 2f, flipW, flipH, from, top, till - from, it.tall);
            else if (it.kind == SLIDER) {
                float a = it.x + slideFrom(it);
                to.add(it.label, a - knob, mid - knob, slider + 2f * knob, 2f * knob, a - knob - 6f, up, slider + 2f * knob + 12f, row);
            } else for (int i = 0; i < it.x0.length; i++) {
                float a = it.x + it.x0[i], b = it.x + it.x1[i], h = it.kind == SEG ? segH : btnH;
                float f = it.kind == SEG ? a - (i == 0 ? 14f : 0f) : it.kind == STEP ? a - 14f : a - (i == 0 ? 14f : gap / 2f);
                float t = i == it.x0.length - 1 ? till : it.kind == SEG ? b : it.kind == STEP ? b + 14f : b + gap / 2f;
                to.add(it.label + ": " + (it.kind == STEP ? i == 0 ? "minus" : "plus" : it.kind == SEG ? it.choices[i] : it.buttons[i]), a, mid - h / 2f, b - a, h, f, up, t - f, row);
            }
        }
    }
}
