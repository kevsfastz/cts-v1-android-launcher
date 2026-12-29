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
 * One list across the page, for everything that is set: rows of 72, six of them to be seen, and always whole ones once it stands still.
 * The rows are drawn once and then only moved, so nothing is made or written while it rolls. A finger on a slider decides with its
 * first way: up or down rolls the list, sideways moves the slider, and from then on it stays with that.
 */
class Rows extends FrameLayout implements Spots.Has {
    static final int SWITCH = 1, SEG = 2, SLIDER = 3, STEP = 4, VALUE = 5, NOTE = 6, BLOCK = 7;
    /** where it stands on a page, how wide it is, how high a row is, and how many can be seen */
    static final float X = 40f, TOP = 84f, W = 944f, ROW = 72f;
    static final int SEEN = 6;
    /** the bar beside it that says where one is */
    private static final float BAR = 959f, WIDE = 964f;
    private static final float IN = 26f, RIGHT = W - IN, BTN = 54f, BTN_GAP = 12f, SEG_H = 52f, SL = 472f, SL_X = RIGHT - 122f - SL, KNOB = 22f, STEP_W = 112f;
    /** so far a finger goes before it means something, and so long it lies before the row says that it has felt it */
    private static final float WAY = 10f;
    /** so far to any side it is no tap any more: 5 mm on a radio of ten inches, a finger in a car that shakes goes less */
    private static final float ASIDE = 24f;
    private static final int FELT_MS = 60, SETTLE_MS = 220;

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
        /** how many rows high */
        int high = 1;

        /** the first row of it, from 0 */
        private int at;
        /** its choices or buttons, from and to */
        private float[] x0 = {}, x1 = {};
        private Path[] first;
        private String shown = "", line = "";
        private float textSize;
        /** where its control begins: left of it is the name */
        private float left;
        /** there is more to say than has room under the name */
        boolean more;
    }

    final ArrayList<Item> items = new ArrayList<Item>();
    Change change;
    Tell tell;
    private final Body body;
    private final Bar bar;
    private final Scroller roll;
    private final float seen;
    private int units;
    private boolean laid;
    /** how far it has been moved up */
    private float y;

    Rows(Context c) {
        this(c, SEEN);
    }

    /** seen: so many rows can be seen at once */
    Rows(Context c, int seen) {
        super(c);
        this.seen = seen * ROW;
        roll = new Scroller(c, new android.view.animation.DecelerateInterpolator(1.7f));
        addView(body = new Body(c), Ui.in(0f, 0f, W, this.seen));
        addView(bar = new Bar(c), Ui.in(BAR, 0f, 3f, this.seen));
    }

    /** Its place on a page. */
    static LayoutParams place(float top, int seen) {
        return Ui.at(X, top, WIDE, seen * ROW);
    }

    // ---------- what is in it ----------

    Item add(int kind, String id, String label) {
        Item it = new Item();
        it.kind = kind;
        it.id = id;
        it.label = label;
        items.add(it);
        again();
        return it;
    }

    void clear() {
        items.clear();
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

    /** Words, and nothing to tap. */
    Item note(String id, String label, String sub) {
        Item it = add(NOTE, id, label);
        it.sub = sub;
        return it;
    }

    /** A view of its own, so many rows high. */
    Item block(String id, View v, int high) {
        Item it = add(BLOCK, id, "");
        it.high = high;
        int at = 0;
        for (Item x : items) if (x != it) at += x.high;
        body.addView(v, Ui.in(0f, at * ROW, W, high * ROW));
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

    private final Paint name = Ui.paint(26f, 400, 106, Ui.WHITE, Paint.Align.LEFT), sub = Ui.paint(20f, 300, 100, Ink.LINE, Paint.Align.LEFT),
            val = Ui.paint(26f, 300, 106, Ui.WHITE, Paint.Align.RIGHT), seg = Ui.paint(22f, 300, 106, 0xffc9cbce, Paint.Align.CENTER),
            btn = Ui.paint(22f, 300, 100, Ui.TEXT, Paint.Align.CENTER), fill = new Paint(Paint.ANTI_ALIAS_FLAG), line = Ui.stroke(1f, 0), sign = Ui.stroke(2.5f, Ui.TEXT);
    private final Typeface on = Ui.face(500, 106), off = Ui.face(300, 106);
    private final RectF r = new RectF();

    private void lay() {
        if (laid) return;
        laid = true;
        int at = 0;
        for (Item it : items) {
            it.at = at;
            at += it.high;
            lay(it);
        }
        if (at != units) {
            units = at;
            LayoutParams p = (LayoutParams) body.getLayoutParams();
            p.height = Ui.px(Math.max(1, units) * ROW);
            body.setLayoutParams(p);
            bar.invalidate();
        }
        y = Ui.clamp(y, 0f, most());
        move();
    }

    private void lay(Item it) {
        float left = RIGHT;
        if (it.kind == SEG) left = segments(it);
        else if (it.kind == VALUE) {
            int n = it.buttons == null ? 0 : it.buttons.length;
            it.x0 = new float[n];
            it.x1 = new float[n];
            for (int i = n - 1; i >= 0; i--) {
                it.x1[i] = left;
                it.x0[i] = left -= Math.max(112f, btn.measureText(it.buttons[i]) + 56f);
                if (i > 0) left -= BTN_GAP;
            }
        } else if (it.kind == STEP) {
            it.x0 = new float[]{RIGHT - 2f * BTN - STEP_W, RIGHT - BTN};
            it.x1 = new float[]{it.x0[0] + BTN, RIGHT};
            left = it.x0[0];
        } else if (it.kind == SWITCH) left -= 78f;
        else if (it.kind == SLIDER) left = SL_X - KNOB;
        val.setTextSize(it.textSize = 26f);
        it.shown = "";
        if ((it.kind == VALUE || it.kind == SWITCH) && !it.text.isEmpty()) {
            // the name has its place, the value gets the rest: a little smaller first, then shorter
            float to = left - (it.kind == VALUE && it.x0.length == 0 ? 0f : 20f), may = to - IN - name.measureText(it.label) - 24f, w = val.measureText(it.text);
            if (w > may) val.setTextSize(it.textSize = Math.max(20f, 26f * may / w));
            it.shown = PickSheet.fit(it.text, val, may);
            left = to - val.measureText(it.shown);
        }
        it.left = left;
        // one quiet line and no more: what is longer is said in short, and all of it after a tap
        float may = left - IN - 24f;
        it.line = sub.measureText(it.sub) <= may ? it.sub : PickSheet.fit(SettingsRows.brief(it.sub), sub, may - 22f);
        it.more = !it.line.equals(it.sub);
    }

    private float segments(Item it) {
        int n = it.choices.length;
        it.x0 = new float[n];
        it.x1 = new float[n];
        it.first = null;
        float x = RIGHT;
        for (int i = n - 1; i >= 0; i--) {
            // as wide as when it is the chosen one, so nothing moves under the finger
            seg.setTypeface(on);
            float w = Math.max(84f, seg.measureText(it.choices[i]) + 40f);
            it.x1[i] = x;
            it.x0[i] = x -= w;
        }
        // the two ends are round, and a clip for that is slow
        it.first = new Path[n];
        for (int i = 0; i < n; i++) {
            if (i > 0 && i < n - 1) continue;
            Path p = new Path();
            r.set(it.x0[i], (ROW - SEG_H) / 2f, it.x1[i], (ROW + SEG_H) / 2f);
            float a = i == 0 ? SEG_H / 2f : 0f, b = i == n - 1 ? SEG_H / 2f : 0f;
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
            if (units == 0) return;
            // taken back at the end: Android draws the views that lie in it on the same canvas
            c.save();
            c.scale(Ui.s, Ui.s);
            fill.setColor(0x09ffffff);
            c.drawRect(0f, 0f, W, units * ROW, fill);
            line.setStrokeWidth(1f);
            line.setColor(0x2effffff);
            c.drawRect(0.5f, 0.5f, W - 0.5f, units * ROW - 0.5f, line);
            for (int i = 0; i < items.size(); i++) {
                Item it = items.get(i);
                float top = it.at * ROW;
                if (i > 0) {
                    fill.setColor(0x21ffffff);
                    c.drawRect(1f, top, W - 1f, top + 1f, fill);
                }
                if (it.kind == BLOCK) continue;
                c.save();
                c.translate(0f, top);
                row(c, it, it == felt ? feltPart : NONE);
                c.restore();
            }
            c.restore();
        }
    }

    private static final int NONE = -1, ALL = 100, NAME = 101;

    private void row(Canvas c, Item it, int pressed) {
        if (pressed == ALL || pressed == NAME) {
            fill.setColor(0x14ffffff);
            c.drawRect(1f, 1f, W - 1f, ROW, fill);
        }
        if (it.line.isEmpty()) c.drawText(it.label, IN, 45f, name);
        else {
            c.drawText(it.label, IN, 32f, name);
            int color = it.subColor != 0 ? it.subColor : Ink.LINE;
            sub.setColor(color);
            c.drawText(it.line, IN, 58f, sub);
            if (it.more) {
                line.setStrokeWidth(1.8f);
                line.setColor(color);
                float x = IN + sub.measureText(it.line) + 10f;
                c.drawLine(x, 45.5f, x + 5.5f, 51f, line);
                c.drawLine(x + 5.5f, 51f, x, 56.5f, line);
            }
        }
        val.setTextAlign(Paint.Align.RIGHT);
        val.setTextSize(it.textSize);
        switch (it.kind) {
            case SWITCH:
                flip(c, it.value != 0);
                if (!it.shown.isEmpty()) c.drawText(it.shown, RIGHT - 98f, 45f, val);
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
                c.drawText(it.choices[Math.max(0, Math.min(it.choices.length - 1, it.value))], (it.x1[0] + it.x0[1]) / 2f, 45f, val);
                break;
            case VALUE:
                for (int i = 0; i < it.x0.length; i++) button(c, it.buttons[i], it.x0[i], it.x1[i], pressed == i);
                if (!it.shown.isEmpty()) c.drawText(it.shown, it.x0.length == 0 ? RIGHT : it.x0[0] - 20f, 45f, val);
                break;
            default:
        }
    }

    private void button(Canvas c, String t, float x0, float x1, boolean pressed) {
        r.set(x0 + 0.5f, (ROW - BTN) / 2f + 0.5f, x1 - 0.5f, (ROW + BTN) / 2f - 0.5f);
        fill.setColor(pressed ? 0x3dffffff : 0x0dffffff);
        c.drawRoundRect(r, BTN / 2f, BTN / 2f, fill);
        line.setStrokeWidth(1f);
        line.setColor(0x33ffffff);
        c.drawRoundRect(r, BTN / 2f, BTN / 2f, line);
        c.drawText(t, (x0 + x1) / 2f, 43.6f, btn);
    }

    private void round(Canvas c, float x, boolean plus, boolean pressed) {
        float m = x + BTN / 2f, y = ROW / 2f;
        fill.setColor(pressed ? 0x3dffffff : 0x0dffffff);
        c.drawCircle(m, y, BTN / 2f - 0.5f, fill);
        line.setStrokeWidth(1f);
        line.setColor(0x33ffffff);
        c.drawCircle(m, y, BTN / 2f - 0.5f, line);
        c.drawLine(m - 9.2f, y, m + 9.2f, y, sign);
        if (plus) c.drawLine(m, y - 9.2f, m, y + 9.2f, sign);
    }

    private void flip(Canvas c, boolean is) {
        r.set(RIGHT - 77.25f, 16.75f, RIGHT - 0.75f, 55.25f);
        if (is) {
            fill.setColor(0xe0ffffff);
            c.drawRoundRect(r, 19.5f, 19.5f, fill);
        }
        line.setStrokeWidth(is ? 1f : 1.5f);
        line.setColor(is ? Ui.WHITE : 0x80ffffff);
        c.drawRoundRect(r, 19.5f, 19.5f, line);
        fill.setColor(is ? 0xff0b0c0d : 0x99ffffff);
        c.drawCircle(is ? RIGHT - 20f : RIGHT - 58f, 36f, 13f, fill);
    }

    private void choices(Canvas c, Item it, int pressed) {
        int n = it.x0.length;
        float top = (ROW - SEG_H) / 2f, bottom = (ROW + SEG_H) / 2f;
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
            seg.setColor(is ? 0xff0b0c0d : 0xffc9cbce);
            seg.setTypeface(is ? on : off);
            c.drawText(it.choices[i], (it.x0[i] + it.x1[i]) / 2f, 43.6f, seg);
        }
        r.set(it.x0[0] + 0.5f, top + 0.5f, it.x1[n - 1] - 0.5f, bottom - 0.5f);
        line.setStrokeWidth(1f);
        line.setColor(0x4dffffff);
        c.drawRoundRect(r, SEG_H / 2f, SEG_H / 2f, line);
    }

    private void slider(Canvas c, Item it) {
        float f = Ui.clamp((it.value - it.min) / (float) Math.max(1, it.max - it.min), 0f, 1f), x = SL_X + SL * f;
        if (it.marks) {
            fill.setColor(0x80ffffff);
            for (int k = it.min; k <= it.max; k++) {
                float at = SL_X + SL * (k - it.min) / (it.max - it.min);
                c.drawRect(at - 1f, 46f, at + 1f, 56f, fill);
            }
        }
        r.set(SL_X, 33f, SL_X + SL, 39f);
        fill.setColor(0x42ffffff);
        c.drawRoundRect(r, 3f, 3f, fill);
        r.set(SL_X, 33f, x, 39f);
        fill.setColor(Ui.WHITE);
        c.drawRoundRect(r, 3f, 3f, fill);
        c.drawCircle(x, 36f, KNOB, fill);
        c.drawText(it.fmt != null ? it.fmt.of(it.value) : Integer.toString(it.value), RIGHT, 45f, val);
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
            if (most() <= 0f) return;
            c.scale(Ui.s, Ui.s);
            c.drawRoundRect(0f, 0f, 3f, seen * seen / (units * ROW), 1.5f, 1.5f, p);
        }
    }

    // ---------- it rolls ----------

    private float most() {
        return Math.max(0f, units * ROW - seen);
    }

    private void move() {
        body.setTranslationY(-Math.round(y * Ui.s));
        bar.setTranslationY(units == 0 ? 0f : Math.round(seen * y / (units * ROW) * Ui.s));
    }

    /** The first row that can be seen, while it stands. */
    int top() {
        return Math.round(y / ROW);
    }

    /** From the beginning, without a move. */
    void home() {
        to(0);
    }

    void to(int row) {
        roll.abortAnimation();
        lay();
        y = Ui.clamp(row * ROW, 0f, most());
        move();
    }

    private final Runnable rolls = new Runnable() {
        @Override
        public void run() {
            if (!roll.computeScrollOffset()) return;
            boolean there = roll.isFinished();
            y = Ui.clamp(there ? rest : roll.getCurrY() / 10f, 0f, most());
            move();
            if (!there) postOnAnimation(this);
        }
    };

    /** the row it is on its way to */
    private float rest;

    /** Let go: on with what it has, and it ends on a whole row. */
    private void let(float speed) {
        float most = most(), to;
        removeCallbacks(rolls);
        if (Math.abs(speed) > 150f) {
            roll.fling(0, Math.round(y * 10f), 0, Math.round(-speed * 10f), 0, 0, 0, Math.round(most * 10f));
            to = Ui.clamp(Math.round(roll.getFinalY() / 10f / ROW) * ROW, 0f, most);
            // at least the next one in that direction
            if (Math.abs(to - y) < ROW / 2f) to = Ui.clamp((speed > 0f ? (float) Math.floor(y / ROW - 0.01f) : (float) Math.ceil(y / ROW + 0.01f)) * ROW, 0f, most);
        } else to = Ui.clamp(Math.round(y / ROW) * ROW, 0f, most);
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

    /** What is under the finger: the part of a row, ALL for a whole one, NONE for nothing. */
    private int part(Item it, float x) {
        if (it.more && tell != null && x < it.left - 24f) return NAME;
        switch (it.kind) {
            case SWITCH:
                return ALL;
            case SEG:
                for (int i = 0; i < it.x0.length; i++)
                    if (x >= it.x0[i] - (i == 0 ? 14f : 0f) && x < it.x1[i] + (i == it.x0.length - 1 ? IN : 0f)) return i;
                return NONE;
            case SLIDER:
                return x >= SL_X - KNOB - 6f && x <= SL_X + SL + KNOB + 6f ? 0 : NONE;
            case STEP:
                return x >= it.x0[0] - 14f && x < it.x1[0] + 14f ? 0 : x >= it.x0[1] - 14f ? 1 : NONE;
            case VALUE:
                for (int i = 0; i < it.x0.length; i++)
                    if (x >= it.x0[i] - (i == 0 ? 20f : BTN_GAP / 2f) && x < it.x1[i] + (i == it.x0.length - 1 ? IN : BTN_GAP / 2f)) return i;
                return NONE;
            default:
                return NONE;
        }
    }

    private Item at(float py) {
        lay();
        if (py < 0f || py >= seen) return null;
        int row = (int) Math.floor((py + y) / ROW);
        for (Item it : items) if (row >= it.at && row < it.at + it.high) return it;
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
        if (does != PRESS || dy <= WAY || dy < dx || most() <= 0f) return false;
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
                    held = at(py);
                    part = held == null ? NONE : part(held, x);
                    if (part == NONE) held = null;
                    postDelayed(feels, FELT_MS);
                }
                if (getParent() != null) getParent().requestDisallowInterceptTouchEvent(true);
                return true;
            case MotionEvent.ACTION_MOVE:
                if (vt != null) vt.addMovement(e);
                if (does == PRESS && !rolls(e)) {
                    if (held != null && knob(held) && Math.abs(x - downX) > WAY) does = SLIDE;
                    else if (held != null && !knob(held) && (aside(e) || at(py) != held || part(held, x) != part)) drop();
                }
                if (does == SLIDE) slide(held, x);
                else if (does == ROLL) {
                    y = Ui.clamp(y + lastY - py, 0f, most());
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
                } else if (did == PRESS && it != null && at(py) == it) {
                    if (knob(it)) slide(it, x);
                    else if (part(it, x) == part && !aside(e)) tapped(it, part);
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
        int v = Math.round(it.min + Ui.clamp((x - SL_X) / SL, 0f, 1f) * (it.max - it.min));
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
            float top = it.at * ROW - y;
            if (it.kind == BLOCK || top < -0.5f || top + ROW > seen + 0.5f) continue;
            float mid = top + ROW / 2f;
            if (it.more && tell != null) to.add(it.label + ", all of it", IN, top + 12f, it.left - 24f - IN, 48f, 0f, top, it.left - 24f, ROW);
            if (it.kind == NOTE) continue;
            if (it.kind == SWITCH) to.add(it.label, RIGHT - 78f, mid - 20f, 78f, 40f, 0f, top, W, ROW);
            else if (it.kind == SLIDER) to.add(it.label, SL_X - KNOB, mid - KNOB, SL + 2f * KNOB, 2f * KNOB, SL_X - KNOB - 6f, top, SL + 2f * KNOB + 12f, ROW);
            else for (int i = 0; i < it.x0.length; i++) {
                float a = it.x0[i], b = it.x1[i], h = it.kind == SEG ? SEG_H : BTN;
                float from = it.kind == SEG ? a - (i == 0 ? 14f : 0f) : it.kind == STEP ? a - 14f : a - (i == 0 ? 20f : BTN_GAP / 2f);
                float till = i == it.x0.length - 1 ? W : it.kind == SEG ? b : it.kind == STEP ? b + 14f : b + BTN_GAP / 2f;
                to.add(it.label + ": " + (it.kind == STEP ? i == 0 ? "minus" : "plus" : it.kind == SEG ? it.choices[i] : it.buttons[i]), a, mid - h / 2f, b - a, h, from, top, till - from, ROW);
            }
        }
    }
}
