package ctsv.dash;

import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.util.SparseArray;

/** What the Tech 2 and tire pages are drawn with: texts by size, weight and width, tiles, rows, dots, bars. In 1024 x 600. */
final class Ink {
    private Ink() {
    }

    static final int NAME = 0xffdfe1e4, LINE = 0xffc9d0d8, QUIET = 0xff9da0a4, LABEL = 0xff8d96a0, VALUE = 0xffc9cbce, SOFT = 0xffd5d7da, SIGN = 0xff9aa3ad, TRACK = 0xff1a1e24;
    private static final float WIDE = 0.22f;

    private static final SparseArray<Paint> PAINT = new SparseArray<Paint>();
    private static final Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG), edge = Ui.stroke(1f, 0), sign = Ui.stroke(2f, 0);
    private static final RectF r = new RectF();
    private static final Path path = new Path();

    static {
        sign.setStrokeCap(Paint.Cap.ROUND);
        sign.setStrokeJoin(Paint.Join.ROUND);
    }

    private static Paint paint(float size, int wght, int wdth, boolean caps) {
        int key = Math.round(size * 2f) << 16 | wght / 50 << 8 | wdth - 50 << 1 | (caps ? 1 : 0);
        Paint p = PAINT.get(key);
        if (p == null) {
            p = Ui.paint(size, wght, wdth, 0, Paint.Align.LEFT);
            if (caps) p.setLetterSpacing(WIDE);
            PAINT.put(key, p);
        }
        return p;
    }

    static float wide(String s, float size, int wght, int wdth) {
        return paint(size, wght, wdth, false).measureText(s);
    }

    static void left(Canvas c, String s, float x, float base, float size, int wght, int wdth, int color) {
        Paint p = paint(size, wght, wdth, false);
        p.setColor(color);
        c.drawText(s, x, base, p);
    }

    static void right(Canvas c, String s, float x, float base, float size, int wght, int wdth, int color) {
        left(c, s, x - wide(s, size, wght, wdth), base, size, wght, wdth, color);
    }

    static void mid(Canvas c, String s, float x, float base, float size, int wght, int wdth, int color) {
        left(c, s, x - wide(s, size, wght, wdth) / 2f, base, size, wght, wdth, color);
    }

    /** no letters are smaller than that, then the end is cut off */
    private static final float SMALLEST = 14f;

    /** The size at which it fits: not under least, unless its end would be cut off then. */
    static float fits(String s, float size, float least, int wght, int wdth, float width) {
        float w = wide(s, size, wght, wdth);
        if (w <= width) return size;
        float z = Math.max(least, (float) Math.floor(size * width / w * 2f) / 2f);
        // letters do not shrink evenly: half a size less can still be a hair too wide
        while (z > least && wide(s, z, wght, wdth) > width) z = Math.max(least, z - 0.5f);
        // a whole sentence in smaller letters says more than half of one in larger ones
        return least > SMALLEST && wide(s, z, wght, wdth) > width ? fits(s, least, SMALLEST, wght, wdth, width) : z;
    }

    /** As much of it as fits, with three dots behind it when that is not all. */
    static String cut(String s, float size, int wght, int wdth, float width) {
        if (wide(s, size, wght, wdth) <= width) return s;
        int n = paint(size, wght, wdth, false).breakText(s, true, width - wide("…", size, wght, wdth), null);
        return s.substring(0, Math.max(1, n)).trim() + "…";
    }

    /** One line that has only so much room: first smaller, then shorter. */
    static void fit(Canvas c, String s, float x, float base, float size, float least, int wght, int wdth, int color, float width) {
        float z = fits(s, size, least, wght, wdth, width);
        left(c, cut(s, z, wght, wdth, width), x, base, z, wght, wdth, color);
    }

    /** One line as long as its letters are large enough, otherwise two around the same middle. */
    static void two(Canvas c, String s, float x, float base, float size, float least, int wght, int wdth, int color, float width) {
        if (wide(s, least, wght, wdth) <= width) {
            fit(c, s, x, base, size, least, wght, wdth, color, width);
            return;
        }
        String[] l = lines(s, least, wght, wdth, width, 2);
        for (int i = 0; i < l.length; i++) left(c, l[i], x, base - 1f + (i - 0.5f) * least * 1.2f, least, wght, wdth, color);
    }

    /** Words over several lines, none wider than that; what does not fit into the last one is cut. */
    static String[] lines(String s, float size, int wght, int wdth, float width, int most) {
        java.util.ArrayList<String> l = new java.util.ArrayList<String>();
        String line = "";
        String[] words = s.split(" ");
        for (int i = 0; i < words.length; i++) {
            String more = line.isEmpty() ? words[i] : line + " " + words[i];
            if (line.isEmpty() || wide(more, size, wght, wdth) <= width) {
                line = more;
                continue;
            }
            if (l.size() == most - 1) {
                StringBuilder b = new StringBuilder(line);
                for (; i < words.length; i++) b.append(' ').append(words[i]);
                line = cut(b.toString(), size, wght, wdth, width);
                break;
            }
            l.add(line);
            line = words[i];
        }
        if (!line.isEmpty()) l.add(line);
        return l.toArray(new String[0]);
    }

    // ---------- instrument labels: capitals, wide apart ----------

    static float capsWide(String s, float size) {
        return paint(size, 400, 100, true).measureText(s) - WIDE * size;
    }

    static void caps(Canvas c, String s, float x, float base, float size, int color) {
        Paint p = paint(size, 400, 100, true);
        p.setColor(color);
        // Android puts half of the room between two letters in front of the first one
        c.drawText(s, x - WIDE * size / 2f, base, p);
    }

    static void caps(Canvas c, String s, float x, float base) {
        caps(c, s, x, base, 18f, LABEL);
    }

    static void capsRight(Canvas c, String s, float x, float base, int color) {
        caps(c, s, x - capsWide(s, 18f), base, 18f, color);
    }

    static void capsMid(Canvas c, String s, float x, float base, float size, int color) {
        caps(c, s, x - capsWide(s, size) / 2f, base, size, color);
    }

    /** A reading with its unit behind it, both ending at x. Gives back where it begins. */
    static float reading(Canvas c, String value, String unit, float x, float base, float size, int color) {
        String u = unit.toUpperCase(java.util.Locale.US);
        if (!u.isEmpty()) {
            capsRight(c, u, x, base, LABEL);
            x -= capsWide(u, 18f) + 8f;
        }
        x -= wide(value, size, 300, 118);
        left(c, value, x, base, size, 300, 118, color);
        return x;
    }

    // ---------- shapes ----------

    static final int PLAIN = 0, DOWN = 1, ON = 2, NOW = 3;

    /** A tile or a row. ON: picked, NOW: what the car has. */
    static void tile(Canvas c, float x, float y, float w, float h, int state) {
        float e = state == NOW ? 2f : state == ON ? 1.6f : 1f;
        fill.setColor(state >= ON ? Ui.alpha(Theme.cur.glow, 0.22f) : state == DOWN ? 0x1affffff : 0x09ffffff);
        c.drawRect(x, y, x + w, y + h, fill);
        edge.setStrokeWidth(e);
        edge.setColor(state >= ON ? Theme.cur.acc : 0x2effffff);
        c.drawRect(x + e / 2f, y + e / 2f, x + w - e / 2f, y + h - e / 2f, edge);
        if (state == NOW) box(c, x, y, 8f, h, Theme.cur.acc);
    }

    static void box(Canvas c, float x, float y, float w, float h, int color) {
        fill.setColor(color);
        c.drawRect(x, y, x + w, y + h, fill);
    }

    static void round(Canvas c, float x, float y, float w, float h, float corner, int color) {
        fill.setColor(color);
        r.set(x, y, x + w, y + h);
        c.drawRoundRect(r, corner, corner, fill);
    }

    static void outline(Canvas c, float x, float y, float w, float h, float corner, float width, int color) {
        edge.setStrokeWidth(width);
        edge.setColor(color);
        r.set(x + width / 2f, y + width / 2f, x + w - width / 2f, y + h - width / 2f);
        c.drawRoundRect(r, corner - width / 2f, corner - width / 2f, edge);
    }

    static void rule(Canvas c, float x, float y, float w) {
        box(c, x, y, w, 1f, 0x1affffff);
    }

    static void disc(Canvas c, float x, float y, float radius, int color) {
        fill.setColor(color);
        c.drawCircle(x, y, radius, fill);
    }

    static void ring(Canvas c, float x, float y, float radius, float width, int color) {
        edge.setStrokeWidth(width);
        edge.setColor(color);
        c.drawCircle(x, y, radius, edge);
    }

    /** A trouble code: there now, or from before. */
    static void state(Canvas c, float x, float y, boolean now, float radius) {
        if (now) disc(c, x, y, radius, Car.HOT_AMBER);
        else ring(c, x, y, radius - 1f, 2f, SIGN);
    }

    /** Points as x, y, x, y. */
    static void line(Canvas c, float width, int color, float... p) {
        path.rewind();
        path.moveTo(p[0], p[1]);
        for (int i = 2; i < p.length; i += 2) path.lineTo(p[i], p[i + 1]);
        sign.setStrokeWidth(width);
        sign.setColor(color);
        c.drawPath(path, sign);
    }

    /** Its middle at x, y. */
    static void chevron(Canvas c, float x, float y, float high) {
        line(c, 2f, QUIET, x - high / 4f, y - high / 2f, x + high / 4f, y, x - high / 4f, y + high / 2f);
    }

    static void check(Canvas c, float x, float y, float k, int color) {
        line(c, 2.5f, color, x - 8f * k, y, x - 2.5f * k, y + 5.5f * k, x + 8f * k, y - 6.5f * k);
    }

    /** What is left of a time, from the right it gets shorter. */
    static void bar(Canvas c, float x, float y, float w, float h, float left) {
        box(c, x, y, w, h, TRACK);
        box(c, x, y, w * Ui.clamp(left, 0f, 1f), h, Ui.WHITE);
    }

    static String clock(long ms) {
        long s = (ms + 999) / 1000;
        return s / 60 + ":" + (s % 60 < 10 ? "0" : "") + s % 60;
    }
}
