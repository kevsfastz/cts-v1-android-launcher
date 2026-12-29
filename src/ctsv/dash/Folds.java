package ctsv.dash;

import android.content.Context;
import android.graphics.Canvas;

import java.util.ArrayList;
import java.util.List;

/**
 * Rows to read at a glance: what matters stands there large, everything else is a group with its number that opens and closes. The trouble
 * codes, of the car and of one computer, what came of clearing them, and the warnings. Everything is measured when the rows are put
 * together, and drawing only draws: the radio is slow, and it has to roll smoothly.
 */
final class Folds extends Sheet.Roll {
    static final float TOP = 84f, HIGH = 432f;
    private static final float X = 40f, W = 944f, IN = 92f, SIGN = 73f, END = 912f, CHEVRON = 942f, SECOND = 576f, CODE = 216f, SAY_W = 742f;

    /** what stands in front of a row */
    static final int NO = 0, NOW = 1, BEFORE = 2, QUIET = 3, GOOD = 4;
    static final int NOWHERE = 0, RIGHT = 1, DOWN = 2, UP = 3;
    static final int NOTHING = Integer.MIN_VALUE + 7;

    private static final int GAP = 0, HEAD = 1, BIG = 2, PLAIN = 3, LINE = 4, GROUP = 5, CODES = 6, TEXT = 7, DONE = 8, LABEL = 9, FOOT = 10;

    interface Tap {
        void on(int id);
    }

    /** One piece of text where it stands in its row, as large as it fits. */
    private static final class Word {
        final String s;
        final float x, base, size;
        final int wght, wdth, color;

        Word(String s, float x, float base, float size, int wght, int wdth, int color) {
            this.s = s;
            this.x = x;
            this.base = base;
            this.size = size;
            this.wght = wght;
            this.wdth = wdth;
            this.color = color;
        }
    }

    static final class Row {
        private final int kind;
        private final List<Word> words = new ArrayList<Word>();
        float high;
        private int id = NOTHING, buttonId = NOTHING, sign = NO, way = NOWHERE, bar, color = Car.HOT_AMBER;
        /** it belongs to the group above; and it is the last one of it */
        private boolean kid, last, open;
        private float tapW = W;
        /** a button in the row: from where, and how wide */
        private String button;
        private float buttonX, buttonW, buttonY, buttonH, buttonSize;
        private float y;

        private Row(int kind, float high) {
            this.kind = kind;
            this.high = high;
        }

        private Row left(String s, float x, float base, float size, float least, int wght, int wdth, int color, float width) {
            if (s.isEmpty()) return this;
            float z = Ink.fits(s, size, least, wght, wdth, width);
            words.add(new Word(Ink.cut(s, z, wght, wdth, width), x, base, z, wght, wdth, color));
            return this;
        }

        /** Gives back where it begins. */
        private float right(String s, float x, float base, float size, int wght, int wdth, int color) {
            float at = x - Ink.wide(s, size, wght, wdth);
            words.add(new Word(s, at, base, size, wght, wdth, color));
            return at;
        }

        /** A tap on it. */
        Row id(int id) {
            this.id = id;
            if (way == NOWHERE) way = RIGHT;
            return this;
        }

        /** It is there now: the bar at its left, in the color of how bad it is. */
        Row bar(int color) {
            bar = this.color = color;
            return this;
        }

        Row kid(boolean last) {
            kid = true;
            this.last = last;
            return this;
        }
    }

    private static final int COUNT = 0xffe9ebed, SAYS = 0xffdde2e8;

    static Row gap(float high) {
        return new Row(GAP, high);
    }

    /** Above the large one: what kind it is, and how many. */
    static Row head(int sign, String title, String count) {
        Row r = new Row(HEAD, 60f);
        r.sign = sign;
        r.left(title, IN, 39f, 26f, 24f, 400, 106, Ui.WHITE, 560f);
        r.right(count, END, 38.4f, 24f, 300, 106, COUNT);
        return r;
    }

    /** The large one: what it is, a sentence about it, where it is, and its codes. */
    static Row big(String title, String says, String where, List<String> codes, boolean caps, String button, int buttonId) {
        boolean more = !where.isEmpty() || !codes.isEmpty();
        float w = button == null ? 826f : 700f, wide = Ink.wide(says, 20f, 300, 106);
        String[] two = says.isEmpty() ? new String[0] : wide <= w ? new String[]{says} : Ink.lines(says, 20f, 300, 106, w, 2);
        // a long name stands in two lines before it gets too small for a look from the seat
        int heavy = caps ? 400 : 300, wide2 = caps ? 112 : 106;
        String[] name = Ink.wide(title, 28f, heavy, wide2) <= w ? new String[]{title} : Ink.lines(title, 28f, heavy, wide2, w, 2);
        float up = caps ? 4f : 0f, y = 8f + 44f + up + 34f * (name.length - 1);
        Row r = new Row(BIG, (more ? 148f : 108f) + 28f * Math.max(0, two.length - 1) + 34f * (name.length - 1));
        for (int i = 0; i < name.length; i++) r.left(name[i], IN, 41.8f + up + 34f * i, name.length > 1 ? 28f : 34f, 28f, heavy, wide2, Ui.WHITE, w);
        for (int i = 0; i < two.length; i++) r.left(two[i], IN, y + 23.7f + i * 28f, two.length > 1 ? 20f : 22f, 20f, 300, 106, SAYS, w);
        y = r.high - 24.6f;
        float x = IN;
        if (!where.isEmpty()) {
            r.left(where, x, y, 22f, 18f, 400, 106, Ui.WHITE, 420f);
            Word last = r.words.get(r.words.size() - 1);
            x += Ink.wide(last.s, last.size, 400, 106) + 22f;
        }
        for (int i = 0; i < codes.size(); i++) {
            String s = codes.get(i), rest = "and " + (codes.size() - i) + " more";
            float wide1 = Ink.wide(s, 24f, 300, 118);
            // the last one may take the room of the words that say how many are left
            if (x + wide1 + (i == codes.size() - 1 ? 0f : 18f + Ink.wide(rest, 22f, 300, 106)) > IN + w) {
                r.left(rest, x, y, 22f, 18f, 300, 106, SAYS, 300f);
                break;
            }
            r.left(s, x, y, 24f, 24f, 300, 118, Ui.WHITE, 900f);
            x += wide1 + 18f;
        }
        if (button != null) {
            r.button = button;
            r.buttonId = buttonId;
            r.buttonW = Math.max(128f, Ink.wide(button, 24f, 300, 100) + 56f);
            r.buttonX = X + W - 26f - r.buttonW;
            r.buttonY = 18f;
            r.buttonH = 72f;
            r.buttonSize = 24f;
        }
        return r;
    }

    /** Nothing is wrong, or nothing is known: large, with its sign in front. */
    static Row said(int sign, String title, String says) {
        Row r = big(title, says, "", new ArrayList<String>(), false, null, NOTHING);
        r.sign = sign;
        return r;
    }

    /** A line inside a group: what it is, a few words under it, and its codes or its number at the end. button: instead of a tap on all of it. */
    static Row line(String title, String says, List<String> codes, String count, boolean caps, String button, int buttonId) {
        Row r = new Row(LINE, 72f);
        float x = END;
        if (button != null) {
            r.button = button;
            r.buttonId = buttonId;
            r.buttonW = Math.max(110f, Ink.wide(button, 22f, 300, 100) + 48f);
            r.buttonX = X + W - 26f - r.buttonW;
            r.buttonY = 10f;
            r.buttonH = 52f;
            r.buttonSize = 22f;
            x = r.buttonX;
        } else if (codes.isEmpty() || codes.size() > 3) x = r.right(codes.isEmpty() ? count : Tech2.count(codes.size()), END, 44.4f, 24f, 300, 106, COUNT);
        else for (int i = codes.size() - 1; i >= 0; i--) x = r.right(codes.get(i), i == codes.size() - 1 ? END : x - 18f, 44.4f, 24f, 300, 118, Ui.WHITE);
        float w = x - 20f - IN;
        int wide = caps ? 112 : 106;
        String[] name = Ink.wide(title, 24f, 400, wide) <= w ? new String[]{title} : Ink.lines(title, 24f, 400, wide, w, 3);
        String[] more = says.isEmpty() ? new String[0] : Ink.wide(says, 18f, 300, 100) <= w ? new String[]{says} : Ink.lines(says, 20f, 300, 100, w, 3);
        float text = 30f * name.length + 26f * more.length, y = 0f;
        // it grows with its words, and what stands at its end stays in the middle
        r.high = Math.max(72f, text + 16f);
        for (int i = 0; i < r.words.size(); i++) {
            Word e = r.words.get(i);
            r.words.set(i, new Word(e.s, e.x, e.base + (r.high - 72f) / 2f, e.size, e.wght, e.wdth, e.color));
        }
        r.buttonY += (r.high - 72f) / 2f;
        y = (r.high - text) / 2f;
        for (String s : name) {
            r.left(s, IN, y + 23.7f, name.length > 1 ? 24f : 25f, 24f, 400, wide, Ui.WHITE, w + 2f);
            y += 30f;
        }
        for (String s : more) {
            r.left(s, IN, y + 20f, 20f, 18f, 300, 100, Ink.LINE, w + 2f);
            y += 26f;
        }
        return r;
    }

    /** One of the groups, closed or open. */
    static Row group(int sign, String title, String count, boolean open, int id) {
        Row r = new Row(GROUP, 72f);
        r.sign = sign;
        r.left(title, IN, 45f, 26f, 24f, 400, 106, Ui.WHITE, 600f);
        r.right(count, END, 44.4f, 24f, 300, 106, COUNT);
        r.way = open ? UP : DOWN;
        r.open = open;
        r.id = id;
        return r;
    }

    /** A row like those, with nothing behind it. */
    static Row fixed(int sign, String title, String count) {
        Row r = group(sign, title, count, false, NOTHING);
        r.way = NOWHERE;
        return r;
    }

    /** Two quiet pieces of text in one line at the end of the page. */
    static Row foot(String left, String right) {
        float a = Ink.wide(left, 20f, 300, 100), b = Ink.wide(right, 20f, 300, 100);
        boolean one = left.isEmpty() || right.isEmpty() || a + b + 32f <= W;
        Row r = new Row(FOOT, one ? 48f : 74f);
        r.left(left, X, 32f, 20f, 18f, 300, 100, Ink.LINE, W);
        if (one && !left.isEmpty()) r.left(right, X + W - b, 32f, 20f, 18f, 300, 100, Ink.LINE, b + 2f);
        else r.left(right, X, one ? 32f : 58f, 20f, 18f, 300, 100, Ink.LINE, W);
        return r;
    }

    /** Two short ones side by side, without a box. The left one can have something behind it. */
    static Row plain(int sign, String title, String says, int id, String title2, String says2) {
        Row r = new Row(PLAIN, 80f);
        boolean two = !title2.isEmpty();
        r.sign = sign;
        r.id = id;
        r.way = id == NOTHING ? NOWHERE : RIGHT;
        r.tapW = two ? 520f : W;
        float w = two ? id == NOTHING ? 464f : 424f : 850f;
        r.left(title, IN, 35.7f, 25f, 24f, 300, 106, Ui.WHITE, w);
        r.left(says, IN, 62f, 20f, 18f, 300, 100, Ink.LINE, w);
        r.left(title2, SECOND, 35.7f, 25f, 24f, 300, 106, Ui.WHITE, 400f);
        r.left(says2, SECOND, 62f, 20f, 18f, 300, 100, Ink.LINE, 400f);
        return r;
    }

    /** A code in a box of its own: large, and beside it what it says, each sentence of its own under the other. */
    static Row code(String code, String says, List<String> more) {
        List<String> l = new ArrayList<String>();
        String[] first = Ink.lines(says, 24f, 300, 106, SAY_W, 2);
        for (String s : more) if (!s.isEmpty()) l.addAll(java.util.Arrays.asList(Ink.lines(s, 20f, 300, 100, SAY_W, 3)));
        float text = 32f * first.length + 26f * l.size(), high = Math.max(96f, text + 36f), y = (high - text) / 2f;
        Row r = new Row(CODES, high);
        r.left(code, 66f, high / 2f + 11.8f, 34f, 34f, 250, 118, Ui.WHITE, 150f);
        for (String s : first) {
            r.left(s, CODE, y + 24.4f, 24f, 20f, 300, 106, Ui.WHITE, SAY_W + 4f);
            y += 32f;
        }
        for (String s : l) {
            r.left(s, CODE, y + 20f, 20f, 18f, 300, 100, Ink.LINE, SAY_W + 4f);
            y += 26f;
        }
        return r;
    }

    /** Words on the page itself. sign: with it they stand where those of the groups do, on a page of their own at its edge. */
    static Row text(int sign, String s, float size, int wght, int color, float line) {
        String[] l = Ink.lines(s, size, wght, 106, sign == NO ? W : W - 30f, 4);
        Row r = new Row(TEXT, line * l.length);
        r.sign = sign;
        for (int i = 0; i < l.length; i++) r.left(l[i], sign == NO ? X : 67f, i * line + line / 2f + size * 0.348f, size, size, wght, 106, color, W + 4f);
        return r;
    }

    /** What the lines under it are about, without a box. */
    static Row label(int sign, String s) {
        Row r = new Row(LABEL, 56f);
        r.sign = sign;
        return r.left(s, IN, 33f, 26f, 24f, 400, 106, Ui.WHITE, 890f);
    }

    /** What came of it, with the large check in front, or without. */
    static Row done(boolean good, String title, String says) {
        String[] l = Ink.lines(says, 22f, 300, 106, 760f, 3);
        Row r = new Row(DONE, 104f + 28f * l.length);
        r.sign = good ? GOOD : NO;
        float x = good ? 164f : IN, w = X + W - x - 20f;
        r.left(title, x, r.high / 2f - 14f * l.length + 9.8f, 34f, 28f, 300, 106, Ui.WHITE, w);
        for (int i = 0; i < l.length; i++) r.left(l[i], x, r.high / 2f - 14f * l.length + 45.7f + i * 28f, 22f, 18f, 300, 106, SAYS, w);
        return r;
    }

    // ---------- the page ----------

    private List<Row> rows = new ArrayList<Row>();
    private float high;
    Tap tap;

    Folds(Context c) {
        super(c);
        barX = 1000f;
    }

    /** Other rows; where it stands stays. */
    void set(List<Row> l) {
        letGo();
        rows = l;
        lay();
    }

    /** One of them says something else. */
    void change(int i, Row r) {
        boolean same = r.high == rows.get(i).high;
        rows.set(i, r);
        if (same) {
            r.y = i == 0 ? 0f : rows.get(i - 1).y + rows.get(i - 1).high;
            invalidate();
        } else lay();
    }

    private void lay() {
        high = 0f;
        for (Row r : rows) {
            r.y = high;
            high += r.high;
        }
        settle();
        invalidate();
    }

    /** A group was opened: as much of it as there is room for comes up, but its own row stays there. */
    void reach(int id) {
        for (Row r : rows) if (r.id == id) {
            float end = r.y + r.high;
            for (int i = rows.indexOf(r) + 1; i < rows.size() && rows.get(i).kid; i++) end += rows.get(i).high;
            if (end > getScrollY() / Ui.s + getHeight() / Ui.s) glide(r.y);
            return;
        }
    }

    @Override
    float high() {
        return high;
    }

    @Override
    void tapped(int id) {
        if (tap != null) tap.on(id);
    }

    private static boolean boxed(Row r) {
        return r.kind == HEAD || r.kind == BIG || r.kind == LINE || r.kind == GROUP;
    }

    @Override
    void draw(Canvas c, float top, float bottom) {
        for (int i = 0; i < rows.size(); i++) {
            Row r = rows.get(i);
            if (r.kind == CODES && r.y < bottom && r.y + r.high > top) box(c, r.y, r.high);
            // rows that follow each other are one box
            if (!boxed(r) || (i > 0 && boxed(rows.get(i - 1)))) continue;
            float end = r.y;
            for (int k = i; k < rows.size() && boxed(rows.get(k)); k++) end += rows.get(k).high;
            if (r.y < bottom && end > top) box(c, r.y, end - r.y);
        }
        for (int i = 0; i < rows.size(); i++) {
            Row r = rows.get(i);
            if (r.y + r.high <= top) continue;
            if (r.y >= bottom) break;
            row(c, r, i > 0 && boxed(r) && boxed(rows.get(i - 1)));
        }
    }

    private static void box(Canvas c, float y, float h) {
        Ink.box(c, X, y, W, h, 0x09ffffff);
        Ink.outline(c, X, y, W, h, 0.5f, 1f, 0x2effffff);
    }

    private void row(Canvas c, Row r, boolean under) {
        float y = r.y;
        if (r.open) Ink.box(c, X + 1f, y, W - 2f, r.high, 0x0bffffff);
        if (r.id != NOTHING && spot(X, y, r.tapW, r.high, r.id)) Ink.box(c, X + 1f, y, r.tapW - 2f, r.high, 0x1affffff);
        if (under) Ink.box(c, X + 1f, y, W - 2f, 1f, 0x21ffffff);
        if (r.bar != 0) Ink.box(c, X, y, 6f, r.high, r.bar);
        if (r.kid) Ink.box(c, X + 32f, y, 2f, r.high - (r.last ? 22f : 0f), 0x38ffffff);
        if (r.kind == DONE) {
            if (r.sign == GOOD) {
                Ink.disc(c, 102f, y + r.high / 2f, 34.5f, Ui.alpha(Theme.cur.glow, 0.22f));
                Ink.ring(c, 102f, y + r.high / 2f, 34.5f, 2f, Theme.cur.acc);
                Ink.line(c, 3.2f, Ui.WHITE, 87f, y + r.high / 2f + 1f, 97.5f, y + r.high / 2f + 11.5f, 118f, y + r.high / 2f - 11f);
            }
        } else sign(c, r.sign, r.kind == TEXT ? 47f : SIGN, y + (r.kind == BIG ? 30f : r.kind == LABEL ? 24f : r.high / 2f), r.color);
        for (Word w : r.words) Ink.left(c, w.s, w.x, y + w.base, w.size, w.wght, w.wdth, w.color);
        if (r.button != null) {
            float by = y + r.buttonY;
            boolean down = spot(r.buttonX - 8f, r.kind == LINE ? y : by, r.buttonW + 16f, r.kind == LINE ? r.high : r.buttonH, r.buttonId);
            Ink.round(c, r.buttonX, by, r.buttonW, r.buttonH, r.buttonH / 2f, down ? 0x24ffffff : 0x0dffffff);
            Ink.outline(c, r.buttonX, by, r.buttonW, r.buttonH, r.buttonH / 2f, 1f, 0x33ffffff);
            Ink.mid(c, r.button, r.buttonX + r.buttonW / 2f, by + r.buttonH / 2f + r.buttonSize * 0.347f, r.buttonSize, 300, 100, Ui.TEXT);
        } else if (r.way != NOWHERE) chevron(c, r.way, r.kind == PLAIN && r.tapW < W ? X + r.tapW - 24f : CHEVRON, y + r.high / 2f);
    }

    private static final int WAY = 0xffdfe3e8;

    private static void chevron(Canvas c, int way, float x, float y) {
        if (way == RIGHT) Ink.line(c, 2f, WAY, x - 3f, y - 7f, x + 4f, y, x - 3f, y + 7f);
        else if (way == DOWN) Ink.line(c, 2f, WAY, x - 7f, y - 3f, x, y + 4f, x + 7f, y - 3f);
        else Ink.line(c, 2f, WAY, x - 7f, y + 3f, x, y - 4f, x + 7f, y + 3f);
    }

    private static void sign(Canvas c, int sign, float x, float y, int color) {
        if (sign == NOW) Ink.disc(c, x, y, 7f, color);
        else if (sign == BEFORE) Ink.ring(c, x, y, 6f, 2f, Ink.LINE);
        else if (sign == QUIET) Ink.line(c, 2f, Ink.LINE, x - 5.5f, y, x + 5.5f, y);
        else if (sign == GOOD) Ink.line(c, 2.6f, Theme.cur.acc, x - 9f, y + 0.5f, x - 3.5f, y + 6f, x + 7f, y - 6f);
    }
}
