package ctsv.dash;

import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.SweepGradient;

/**
 * One value drawn in one of the eight styles, in a place of any shape. It has two halves: still() is what never moves (scale, ticks,
 * names), the page draws it once and keeps the picture; move() is what follows the value and is drawn again and again. move() makes
 * nothing new: the radio is slow, and every collection would be seen. All measures are those of the page, 1024 x 600.
 */
final class Gauge {
    static final int TRACK = 0xff1a1e24, LABEL = 0xff8d96a0, NAME = 0xffc9d0d8, FAINT = 0xff8d96a0, MARK = 0xff9aa3ad, QUIET = 0xff7f8892, HAIR = 0x1fffffff;

    // ---------- pens, shared by all gauges ----------

    static final class Pens {
        final Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG), flat = new Paint(), line = Ui.stroke(1f, Ui.WHITE), round = Ui.stroke(1f, Ui.WHITE);
        final Paint thin = pen(200, 118), light = pen(250, 118), book = pen(300, 118), scale = pen(400, 100), word = pen(300, 106);
        private final Paint caps = pen(400, 100);

        Pens() {
            caps.setLetterSpacing(0.22f);
            round.setStrokeCap(Paint.Cap.ROUND);
        }

        private static Paint pen(int wght, int wdth) {
            return Ui.paint(18f, wght, wdth, Ui.WHITE, Paint.Align.LEFT);
        }

        float capsWide(String s, float size) {
            caps.setTextSize(size);
            return s.isEmpty() ? 0f : caps.measureText(s) - 0.22f * size;
        }

        /** Capitals with wide spacing. Half a space stands in front of the first letter and behind the last one: that is taken out. */
        void caps(Canvas c, String s, float x, float y, float size, int color, Paint.Align align) {
            caps.setTextSize(size);
            caps.setColor(color);
            caps.setTextAlign(align);
            c.drawText(s, align == Paint.Align.LEFT ? x - 0.11f * size : align == Paint.Align.RIGHT ? x + 0.11f * size : x, y, caps);
        }

        void bar(Canvas c, float x, float y, float w, float h, int color) {
            flat.setColor(color);
            c.drawRect(x, y, x + w, y + h, flat);
        }
    }

    private static Pens pens;

    static Pens pens() {
        if (pens == null) pens = new Pens();
        return pens;
    }

    // ---------- a round scale at any size ----------

    static final class Ring {
        final float r, wide, num, numAt, unitAt, unit, name, from, fine, major, tip, words;
        final int steps, every;

        private Ring(float r, float wide, float num, float numAt, float unitAt, float unit, float name, float from, float fine, float major, float tip, float words, int steps, int every) {
            this.r = r;
            this.wide = wide;
            this.num = num;
            this.numAt = numAt;
            this.unitAt = unitAt;
            this.unit = unit;
            this.name = name;
            this.from = from;
            this.fine = fine;
            this.major = major;
            this.tip = tip;
            this.words = words;
            this.steps = steps;
            this.every = every;
        }

        private static final Ring[] ALL = {new Ring(160f, 11f, 104f, 36f, 86f, 20f, 20f, 15f, 22f, 29f, 10f, 52f, 100, 10),
                new Ring(128f, 10f, 84f, 29f, 68f, 18f, 18f, 13f, 19f, 25f, 9f, 46f, 100, 10), new Ring(92f, 9f, 66f, 23f, 56f, 18f, 18f, 10f, 14f, 19f, 8f, 0f, 50, 5),
                new Ring(82f, 8f, 60f, 21f, 50f, 18f, 18f, 10f, 14f, 19f, 7f, 0f, 50, 5), new Ring(60f, 7f, 44f, 15f, 38f, 18f, 18f, 8f, 12f, 16f, 6f, 0f, 50, 5)};

        /** One of the sizes of the pages, or anything between them. */
        static Ring of(float r) {
            Ring near = ALL[0];
            for (Ring a : ALL) if (Math.abs(a.r - r) < Math.abs(near.r - r)) near = a;
            if (near.r == r) return near;
            float k = r / near.r;
            return new Ring(r, Math.max(5f, near.wide * k), near.num * k, near.numAt * k, near.unitAt * k, Math.min(18f, near.unit), near.name, near.from * k, near.fine * k, near.major * k,
                    near.tip * k, near.words * k, near.steps, near.every);
        }
    }

    // ---------- the gauge ----------

    final GaugeValue v;
    final GaugeStyle style;
    final GaugeSpot at;
    /** his own limits for this one gauge, or null */
    private final Limits.Range own;
    /** what stands under or over it, "" = nothing */
    private final String name;
    private final float nameSize;
    /** the size of the number in a ring as large as this place */
    private final float ringNum;

    /** the reading, and where the fill is on its way there */
    double now = Double.NaN;
    private float pos, posTo;
    private boolean known;
    /** 0 to 1 while the page comes up */
    float grow = 1f;
    int level;

    private final char[] text = new char[24];
    private int textN, letters = -1;
    private long textOf = Long.MIN_VALUE + 1;
    private boolean metric;
    private float size, wide;
    private String unit = "";
    private float unitWide;
    /** where the number of the low strip begins */
    private float numX = 628f;

    /** where the dial is, when there is one */
    private Ring ring;
    private float cx, cy;
    private float[] fine, major, wordX, wordY;
    private String[] words;
    /** the box of the bar or of the graph */
    private float bx, by, bw, bh;
    private Trace trace;
    /** the yellow and red parts of the scale, 0 to 1 */
    private final float[] zFrom = new float[4], zTo = new float[4];
    private final int[] zCol = new int[4];
    private int zones;
    private double zonesFor = Double.NaN;
    /** GM's minimum for the oil pressure goes with the engine speed */
    final boolean moving;
    private boolean idles;

    private static final RectF box = new RectF();
    private static Path hand;

    /** name: null = the one the value has */
    Gauge(GaugeValue v, GaugeStyle style, GaugeSpot at, Limits.Range own, String name) {
        this.v = v;
        this.style = at.style(style, v);
        this.at = at;
        this.own = own;
        String n = name == null ? v.face : name;
        float size = at.shape == GaugeSpot.Shape.UNDER && at.r >= 160f ? 20f : 18f, room = nameRoom(), all = pens().capsWide(n, size);
        // the long names of the Book: a little smaller, and what still does not fit ends in dots
        if (all > room) size = Math.max(14f, size * room / all);
        ringNum = Ring.of(at.r).num;
        this.name = short_(n, size, room);
        nameSize = size;
        moving = v.limits.equals(Limits.OIL) && Limits.goes(own != null ? own : Limits.own(v.limits));
        build();
        limits(Double.NaN);
    }

    /** How wide the name may be: it stays in its place, and where a number stands beside it there is room for both. */
    private float nameRoom() {
        switch (at.shape) {
            case ROW:
                float u = pens().capsWide(v.unit(), 18f);
                return at.w - (u > 0f ? u + 10f : 0f) - (style == GaugeStyle.ROUND || style == GaugeStyle.NEEDLE ? 124f : style == GaugeStyle.LIGHT ? 90f : 24f) - Math.min(190f, widest(40f));
            case STRIP:
                return 160f;
            case WIDE:
                return 240f;
            default:
                return at.x1 > at.x0 ? 2f * Math.min(at.cx - at.x0, at.x1 - at.cx) - 6f : at.w;
        }
    }

    /** The number at its widest, in letters of this size. */
    private float widest(float size) {
        if (v.kind == Book.Kind.WORD) return 190f;
        if (v.switched() || !v.scale()) return 110f;
        Paint n = pens().light;
        n.setTextSize(size);
        return Math.max(n.measureText(v.text(v.lo)), n.measureText(v.text(v.hi)));
    }

    private static String short_(String n, float size, float room) {
        if (pens().capsWide(n, size) <= room) return n;
        int k = n.length() - 1;
        while (k > 1 && pens().capsWide(n.substring(0, k).trim() + "…", size) > room) k--;
        return n.substring(0, k).trim() + "…";
    }

    private boolean under() {
        return at.shape == GaugeSpot.Shape.UNDER || at.shape == GaugeSpot.Shape.WIDE && style != GaugeStyle.GRAPH;
    }

    /** the large needle dial of the Sport page: its number stands lower, and rpm needs no unit under it */
    private boolean hero() {
        return style == GaugeStyle.NEEDLE && at.r > 150f && at.shape == GaugeSpot.Shape.UNDER;
    }

    private void build() {
        GaugeSpot.Shape s = at.shape;
        cx = at.cx;
        cy = at.cy;
        if (style == GaugeStyle.ROUND || style == GaugeStyle.NEEDLE) {
            float r = at.r;
            if (s == GaugeSpot.Shape.TOP) {
                r = Math.min((at.floor - at.labelY - 32f) / 1.75f, at.w / 2f - 14f);
                cy = at.labelY + 28f + r;
            } else if (s == GaugeSpot.Shape.ROW) {
                r = 34f;
                cx = at.cx + at.w / 2f - 46f;
                cy = at.cy + 52f;
            } else if (style == GaugeStyle.NEEDLE && !hero()) {
                cy -= 0.08f * r;
                r *= 0.94f;
            }
            ring = Ring.of(r);
            scale();
        }
        float r = at.r;
        boolean graph = style == GaugeStyle.GRAPH, rev = style == GaugeStyle.REV;
        if (under()) {
            bw = Math.min(Math.min(at.w - 56f, 3.6f * r), 640f);
            bx = at.cx - bw / 2f;
            bh = graph ? Math.round(0.84f * r) : rev ? Math.max(16f, Math.round(0.26f * r)) : Math.max(10f, Math.round(0.11f * r));
            by = graph ? at.cy - Math.round(0.22f * r) : rev ? at.cy - Math.round((r <= 92f ? 0.52f : 0.20f) * r) : at.cy + Math.round(0.16f * r);
        } else if (s == GaugeSpot.Shape.WIDE) {
            bx = 350f;
            by = 112f;
            bw = 276f;
            bh = 190f;
        } else if (s == GaugeSpot.Shape.TOP) {
            bw = at.w;
            bx = at.cx - bw / 2f;
            by = at.barY;
            bh = graph ? Math.min(60f, at.floor - at.barY - 12f) : rev ? 16f : 10f;
        } else if (s == GaugeSpot.Shape.ROW) {
            bw = at.w;
            bx = at.cx - bw / 2f;
            by = at.cy + (graph ? 58f : 62f);
            bh = graph ? 32f : 12f;
        } else {
            // a name that is wider than the room at the left pushes the bar along
            float n = pens().capsWide(name, nameSize);
            bx = n <= 94f ? 412f : 302f + n + 16f;
            // and so does a wide unit from the right
            float u = pens().capsWide(v.unit(), 18f);
            numX = Math.min(628f, 728f - Math.min(94f, widest(30f)) - (u > 0f ? u + 8f : 0f));
            bw = Math.max(60f, numX - 16f - bx);
            by = graph ? at.cy - 14f : at.cy;
            bh = graph ? 34f : 10f;
        }
        if (graph) trace = s == GaugeSpot.Shape.WIDE ? new Trace(60, bx, by, bw, bh, v.lo, v.hi, 2.5f) : new Trace(60, bx, by + 4f, bw, bh - 8f, v.lo, v.hi, 2f);
    }

    private float turn(float at) {
        return style == GaugeStyle.NEEDLE ? 150f + 240f * at : 135f + 270f * at;
    }

    /** The ticks and the numbers around a dial. */
    private void scale() {
        boolean needle = style == GaugeStyle.NEEDLE, large = ring.r >= 112f;
        double[] marks = GaugeScale.marks(v, 7);
        // inside a dial there is no room for many long numbers
        boolean long_ = false;
        for (double m : marks) long_ |= v.end(m).length() > 3;
        if (needle && long_) marks = GaugeScale.marks(v, 4);
        float r = ring.r, k = r / 156f;
        int part = large ? 4 : 2, n = needle ? (marks.length - 1) * part : ring.steps, every = needle ? part : ring.every, big = n / every + 1, l = 0, s = 0;
        major = new float[4 * big];
        fine = new float[4 * (n + 1 - big)];
        float first = v.at(marks[0]), last = v.at(marks[marks.length - 1]);
        for (int i = 0; i <= n; i++) {
            boolean m = i % every == 0;
            float a = turn(needle ? first + (last - first) * i / n : i / (float) n), r1 = needle ? r - 6f * k : r + ring.from, r2 = needle ? r - (m ? 24f : 14f) * k : r + (m ? ring.major : ring.fine);
            float[] to = m ? major : fine;
            int q = m ? l : s;
            to[q] = x(r1, a);
            to[q + 1] = y(r1, a);
            to[q + 2] = x(r2, a);
            to[q + 3] = y(r2, a);
            if (m) l += 4;
            else s += 4;
        }
        if (!large) return;
        words = new String[marks.length];
        wordX = new float[marks.length];
        wordY = new float[marks.length];
        for (int i = 0; i < marks.length; i++) {
            float a = turn(v.at(marks[i])), out = needle ? r - 46f * k : r + ring.words;
            words[i] = v.end(marks[i]);
            wordX[i] = x(out, a);
            wordY[i] = y(out, a) + (needle ? 9f * k : 6.5f);
        }
    }

    private float x(float r, float deg) {
        return cx + r * (float) Math.cos(Math.toRadians(deg));
    }

    private float y(float r, float deg) {
        return cy + r * (float) Math.sin(Math.toRadians(deg));
    }

    // ---------- yellow and red ----------

    private void limits(double rpm) {
        zonesFor = rpm;
        zones = 0;
        if (!v.scale()) return;
        Limits.Range r = GaugeScale.range(v, own, rpm);
        if (r == null) return;
        zone(v.lo, r.redLow, Car.HOT_RED);
        zone(Double.isNaN(r.redLow) ? v.lo : r.redLow, r.yellowLow, Car.HOT_AMBER);
        zone(r.yellowHigh, Double.isNaN(r.redHigh) ? v.hi : r.redHigh, Car.HOT_AMBER);
        zone(r.redHigh, v.hi, Car.HOT_RED);
        if (trace != null) trace.limits(r.redLow, r.redHigh);
    }

    private void zone(double from, double to, int color) {
        // not a number = there is no such limit
        if (!(from < to) || to <= v.lo || from >= v.hi) return;
        zFrom[zones] = v.at(from);
        zTo[zones] = v.at(to);
        zCol[zones++] = color;
    }

    /** The reading as it is now. rpm: what the oil pressure is held against. True when something has to be drawn again. */
    boolean feed(double value, double rpm) {
        boolean change = false;
        if (v.id.equals(GaugeValue.OIL)) {
            boolean i = rpm >= 400 && rpm <= 1000;
            change |= i != idles;
            idles = i;
        }
        if (moving) {
            double r = Double.isNaN(rpm) ? 0 : rpm;
            if (Double.isNaN(zonesFor) || Math.abs(OilWatch.least((float) r) - OilWatch.least((float) zonesFor)) >= 0.25f) {
                limits(r);
                change = true;
            }
        }
        now = value;
        int lev = GaugeScale.level(v, own, value, rpm);
        change |= lev != level;
        level = lev;
        boolean k = !Double.isNaN(value);
        if (k != known) {
            known = k;
            pos = posTo = v.at(value);
            change = true;
        } else if (k) {
            float p = v.at(value);
            if (Math.abs(p - posTo) > 0.0005f) {
                posTo = p;
                change |= hand();
            }
        }
        return words(value) | change;
    }

    /** Only the fill or the needle goes there; the number comes with the next feed(). True when something has to be drawn again. */
    boolean follow(double value) {
        if (Double.isNaN(value) || !known || !hand()) return false;
        float p = v.at(value);
        if (Math.abs(p - posTo) <= 0.0005f) return false;
        posTo = p;
        return true;
    }

    /** It has something that goes with the value besides the number. */
    private boolean hand() {
        return style != GaugeStyle.NUMBER && style != GaugeStyle.LIGHT && style != GaugeStyle.GRAPH;
    }

    /** The number in letters; measured only when it is another one. */
    private boolean words(double x) {
        long is = v.step(x);
        if (is == textOf && metric == Units.metric) return false;
        if (letters < 0 || metric != Units.metric) {
            metric = Units.metric;
            letters = -1;
            // "SIDE G" over the number says it already
            unit = at.shape == GaugeSpot.Shape.TOP && v.id.equals(GaugeValue.SIDE) ? "" : v.unit();
            unitWide = pens().capsWide(unit, unitSize());
        }
        textOf = is;
        textN = v.write(x, text);
        Paint p = numPen();
        if (textN != letters) {
            // as large as it goes, and it stays like that as long as it has as many letters
            letters = textN;
            size = numSize();
            p.setTextSize(size);
            float w = p.measureText(text, 0, textN), most = numMost();
            if (w > most) size *= most / w;
        }
        p.setTextSize(size);
        wide = p.measureText(text, 0, textN);
        return true;
    }

    private float unitSize() {
        return style == GaugeStyle.ROUND && at.shape == GaugeSpot.Shape.UNDER ? ring.unit : 18f;
    }

    private Paint numPen() {
        return style == GaugeStyle.ROUND && at.shape != GaugeSpot.Shape.ROW || style == GaugeStyle.NUMBER && under() || at.shape == GaugeSpot.Shape.WIDE && style == GaugeStyle.GRAPH ? pens().thin
                : pens().light;
    }

    /** the size of the number in the style Number, by the radius of the place */
    private static float big(float r) {
        return r >= 160f ? 176f : r >= 128f ? 140f : r >= 92f ? 100f : r >= 82f ? 90f : 64f;
    }

    private float numSize() {
        boolean word = v.kind == Book.Kind.WORD || v.switched();
        switch (at.shape) {
            case ROW:
                return word ? 40f : 52f;
            case STRIP:
                return 30f;
            case TOP:
                return style == GaugeStyle.ROUND ? ring.num : style == GaugeStyle.NEEDLE ? Math.max(24f, ring.r * 0.5f) : word ? at.num * 0.75f : at.num;
            case WIDE:
                if (style == GaugeStyle.GRAPH) return 124f;
                break;
            default:
        }
        float n = Ring.of(at.r > 150f && at.r < 160f ? 160f : at.r).num;
        switch (style) {
            case ROUND:
                return ring.num;
            case NEEDLE:
                return hero() ? at.r * 0.36f : Math.max(34f, 0.38f * at.r);
            case NUMBER:
                return word ? n : big(at.r);
            case GRAPH:
                return Math.round(n * 0.8f);
            default:
                return n;
        }
    }

    private float numMost() {
        float u = unitWide + (unit.isEmpty() ? 0f : 10f), lamp = style == GaugeStyle.LIGHT ? 66f : 0f;
        switch (at.shape) {
            case ROW:
                return Math.max(60f, at.w - pens().capsWide(name, nameSize) - u - (ring != null ? 124f : 24f + lamp));
            case STRIP:
                // without a bar the name and the number have the whole line
                return style == GaugeStyle.NUMBER || style == GaugeStyle.LIGHT ? 390f - pens().capsWide(name, nameSize) - u - lamp : 94f;
            case TOP:
                return style == GaugeStyle.ROUND ? 1.5f * ring.r : Math.max(at.w, at.x1 - at.x0 - 16f) - u - lamp;
            case WIDE:
                if (style == GaugeStyle.GRAPH) return 240f;
                break;
            default:
        }
        return style == GaugeStyle.ROUND ? 1.62f * ring.r : style == GaugeStyle.NUMBER ? at.w - 28f : style == GaugeStyle.LIGHT ? at.w - 44f - 2f * lampSize() : at.w - 40f - u;
    }

    private float lampSize() {
        return under() ? Math.max(11f, Math.round(0.17f * at.r)) : at.shape == GaugeSpot.Shape.STRIP ? 8f : 13f;
    }

    // ---------- what never moves ----------

    void still(Canvas c) {
        Pens p = pens();
        boolean flat = style == GaugeStyle.BAR || style == GaugeStyle.ZERO || style == GaugeStyle.GRAPH || style == GaugeStyle.REV;
        if (under()) {
            boolean unitName = hero();
            float y = unitName ? cy + at.r * 0.86f + 30f : at.cy + at.r + GaugeSpot.nameAt(at.r);
            p.caps(c, name, at.cx, y, nameSize, unitName ? LABEL : NAME, Paint.Align.CENTER);
        } else if (at.shape == GaugeSpot.Shape.TOP) p.caps(c, name, at.cx, at.labelY, nameSize, LABEL, Paint.Align.CENTER);
        else if (at.shape == GaugeSpot.Shape.ROW) p.caps(c, name, bx, at.cy + (flat ? 34f : 52f), nameSize, NAME, Paint.Align.LEFT);
        else if (at.shape == GaugeSpot.Shape.STRIP) {
            if (flat) p.caps(c, name, bx - 16f, at.cy + 12f, nameSize, NAME, Paint.Align.RIGHT);
        } else wideStill(c);
        switch (style) {
            case ROUND:
                p.line.setStrokeWidth(1f);
                p.line.setColor(0xff3a4048);
                c.drawLines(fine, p.line);
                p.line.setStrokeWidth(2f);
                p.line.setColor(MARK);
                c.drawLines(major, p.line);
                p.scale.setTextSize(18f);
                p.scale.setColor(FAINT);
                p.scale.setTextAlign(Paint.Align.CENTER);
                if (words != null) for (int i = 0; i < words.length; i++) c.drawText(words[i], wordX[i], wordY[i], p.scale);
                p.round.setStrokeWidth(ring.wide);
                p.round.setColor(TRACK);
                arc(c, ring.r, 135f, 270f, p.round);
                normalArc(c, Double.NaN);
                break;
            case NEEDLE:
                float k = ring.r / 156f;
                p.line.setStrokeWidth(2f);
                p.line.setColor(0xff3a4048);
                arc(c, ring.r, 150f, 240f, p.line);
                p.line.setStrokeWidth(Math.max(1f, 1.2f * k));
                p.line.setColor(FAINT);
                c.drawLines(fine, p.line);
                p.line.setStrokeWidth(Math.max(1.5f, 2.5f * k));
                p.line.setColor(0xffdfe1e4);
                c.drawLines(major, p.line);
                p.book.setTextSize(Math.max(18f, 26f * k));
                p.book.setColor(NAME);
                p.book.setTextAlign(Paint.Align.CENTER);
                if (words != null) for (int i = 0; i < words.length; i++) c.drawText(words[i], wordX[i], wordY[i], p.book);
                p.book.setTextAlign(Paint.Align.LEFT);
                if (v.id.equals(GaugeValue.RPM)) {
                    float a = turn(v.at(ShiftLight.at));
                    p.line.setStrokeWidth(Math.max(3f, 4f * k));
                    p.line.setColor(ShiftLight.color());
                    c.drawLine(x(ring.r + 5f, a), y(ring.r + 5f, a), x(ring.r + 5f + 15f * k, a), y(ring.r + 5f + 15f * k, a), p.line);
                }
                normalArc(c, Double.NaN);
                break;
            case BAR:
            case ZERO:
                p.bar(c, bx, by, bw, bh, TRACK);
                ends(c);
                normalLine(c, Double.NaN);
                break;
            case GRAPH:
                if (at.shape == GaugeSpot.Shape.WIDE) break;
                p.bar(c, bx, by, bw, 1f, HAIR);
                p.bar(c, bx, by + bh, bw, 1f, HAIR);
                break;
            case REV:
                p.bar(c, bx, by, bw, bh, TRACK);
                normalLine(c, Double.NaN);
                break;
            default:
        }
        if (!moving) zones(c);
    }

    private void normalArc(Canvas c, double rpm) {
        double lo = GaugeScale.normal(v, false, rpm), hi = GaugeScale.normal(v, true, rpm);
        if (Double.isNaN(lo) || ring.r < 50f) return;
        Pens p = pens();
        float a = turn(v.at(lo)), b = turn(v.at(hi)), out = ring.r + 8f;
        p.line.setStrokeWidth(2f);
        p.line.setColor(QUIET);
        arc(c, out, a, b - a, p.line);
        c.drawLine(x(out - 3f, a), y(out - 3f, a), x(out + 3f, a), y(out + 3f, a), p.line);
        c.drawLine(x(out - 3f, b), y(out - 3f, b), x(out + 3f, b), y(out + 3f, b), p.line);
    }

    private void normalLine(Canvas c, double rpm) {
        double lo = GaugeScale.normal(v, false, rpm), hi = GaugeScale.normal(v, true, rpm);
        // in the list of the Daily page there is enough going on
        if (Double.isNaN(lo) || at.shape == GaugeSpot.Shape.ROW) return;
        pens().bar(c, bx + bw * v.at(lo), zoneY() + 0.5f, bw * (v.at(hi) - v.at(lo)), 2f, QUIET);
    }

    private void ends(Canvas c) {
        Pens p = pens();
        float y = by + bh + (at.shape == GaugeSpot.Shape.TOP ? 24f : 30f);
        if (at.shape == GaugeSpot.Shape.TOP ? y > at.floor : !under() || at.r < 82f) return;
        if (v.id.equals(GaugeValue.SIDE) && bw >= 180f) {
            p.caps(c, "LEFT", bx, y + 2f, 18f, LABEL, Paint.Align.LEFT);
            p.caps(c, "RIGHT", bx + bw, y + 2f, 18f, LABEL, Paint.Align.RIGHT);
            return;
        }
        boolean mid = at.shape == GaugeSpot.Shape.TOP && v.middle();
        p.scale.setTextSize(18f);
        p.scale.setColor(LABEL);
        p.scale.setTextAlign(mid ? Paint.Align.CENTER : Paint.Align.LEFT);
        c.drawText(v.line(0), bx, y, p.scale);
        p.scale.setTextAlign(mid ? Paint.Align.CENTER : Paint.Align.RIGHT);
        c.drawText(v.line(4), bx + bw, y, p.scale);
    }

    private void wideStill(Canvas c) {
        Pens p = pens();
        boolean afr = v.id.equals(Book.WIDEBAND);
        p.caps(c, name, 40f, 122f, nameSize, NAME, Paint.Align.LEFT);
        p.caps(c, afr ? "WIDEBAND" : v.unit(), 40f, 284f, 18f, LABEL, Paint.Align.LEFT);
        lines(c, bx, by, bw, bh, v, HAIR, 10f);
        p.caps(c, "2 MIN AGO", bx, by + bh + 26f, 18f, FAINT, Paint.Align.LEFT);
        p.caps(c, "NOW", bx + bw, by + bh + 26f, 18f, FAINT, Paint.Align.RIGHT);
    }

    /** Five lines across a graph, with their numbers at its left. */
    static void lines(Canvas c, float x, float y, float w, float h, GaugeValue v, int color, float gap) {
        Pens p = pens();
        p.scale.setTextSize(18f);
        p.scale.setColor(FAINT);
        p.scale.setTextAlign(Paint.Align.RIGHT);
        for (int i = 0; i < 5; i++) {
            float at = y + h - h * i / 4f;
            p.bar(c, x, at, w, 1f, color);
            c.drawText(v.line(i), x - gap, at + 6f, p.scale);
        }
    }

    private float zoneY() {
        return at.shape == GaugeSpot.Shape.STRIP ? by - 9f : by + bh + 5f;
    }

    private void zones(Canvas c) {
        // a needle dial stays as quiet as it is drawn: there the pointer and its line change their color
        if (zones == 0 || style == GaugeStyle.NUMBER || style == GaugeStyle.LIGHT || style == GaugeStyle.GRAPH || style == GaugeStyle.NEEDLE) return;
        Pens p = pens();
        if (ring != null) {
            float out = ring.r + (ring.r < 50f ? 6f : 8f);
            p.line.setStrokeWidth(ring.r < 50f ? 2f : 3f);
            for (int i = 0; i < zones; i++) {
                p.line.setColor(zCol[i]);
                arc(c, out, turn(zFrom[i]), turn(zTo[i]) - turn(zFrom[i]), p.line);
            }
            return;
        }
        for (int i = 0; i < zones; i++) p.bar(c, bx + bw * zFrom[i], zoneY(), bw * (zTo[i] - zFrom[i]), 3f, zCol[i]);
    }

    private void arc(Canvas c, float r, float from, float sweep, Paint p) {
        box.set(cx - r, cy - r, cx + r, cy + r);
        c.drawArc(box, from, sweep, false, p);
    }

    // ---------- what follows the value ----------

    /** Where move() draws: only that has to be drawn again. */
    void area(RectF to) {
        to.set(at.x0, at.y0, at.x1, at.y1);
        if (ring == null || at.shape == GaugeSpot.Shape.ROW) return;
        float r = ring.r + ring.tip * 3f + 4f, half = Math.max(r, Math.min(at.w / 2f, 110f));
        to.set(cx - half, cy - r, cx + half, Math.max(cy + r * 0.8f, cy + at.r * 0.86f + 6f));
    }

    /** The box of the graph, or false: it is drawn for itself, once every two seconds. */
    boolean graph(RectF to) {
        if (trace == null) return false;
        to.set(bx - 8f, by - 8f, bx + bw + 8f, by + bh + 8f);
        return true;
    }

    /** how fast the hand goes to its value */
    private float tau() {
        return v.id.equals(GaugeValue.RPM) ? 0.12f : 0.4f;
    }

    /** After a move() that wants another one: how long that has time, see Glide.rest(). */
    long rest() {
        return Glide.rest(Math.abs(posTo - pos) * (ring != null ? 1.5f * (float) Math.PI * ring.r : bw) * Ui.s, tau());
    }

    /** One frame. dt: seconds since the last one. True when the next one has to follow. */
    boolean move(Canvas c, float dt) {
        boolean more = false;
        // a number, a lamp and a graph have nothing that glides
        if (style == GaugeStyle.NUMBER || style == GaugeStyle.LIGHT || style == GaugeStyle.GRAPH) pos = posTo;
        if (known && pos != posTo) {
            pos += (posTo - pos) * Gauges.ease(dt, tau());
            if (Math.abs(posTo - pos) > 0.001f) more = true;
            else pos = posTo;
        }
        Pens p = pens();
        int col = Car.tone(level, Ui.WHITE);
        if (moving) zones(c);
        if (idles) {
            if (style == GaugeStyle.ROUND || style == GaugeStyle.NEEDLE) normalArc(c, 800);
            else if (style == GaugeStyle.BAR || style == GaugeStyle.REV) normalLine(c, 800);
        }
        switch (style) {
            case ROUND:
                round(c, p, col);
                break;
            case NEEDLE:
                needle(c, p, col);
                break;
            case BAR:
                if (known) {
                    p.bar(c, bx, by, bw * pos * grow, bh, col);
                    p.bar(c, bx + bw * pos * grow - 1.5f, by - 5f, 3f, bh + 10f, col);
                }
                line(c, p, col);
                break;
            case ZERO:
                float mid = bx + bw * v.at(0), to = mid + (bx + bw * pos - mid) * grow;
                if (known) p.bar(c, Math.min(mid, to), by, Math.abs(to - mid), bh, col);
                p.bar(c, mid - 1f, by - 6f, 2f, bh + 12f, MARK);
                if (known && under()) p.bar(c, to - 1.5f, by - 5f, 3f, bh + 10f, col);
                line(c, p, col);
                break;
            case REV:
                rev(c, p, pos * grow, col);
                line(c, p, col);
                break;
            case LIGHT:
                lamp(c, p, col);
                break;
            default:
                line(c, p, col);
        }
        return more;
    }

    /** A fill that gets brighter toward its tip: one shader for every two degrees, made once for all gauges. */
    private static final Shader[][] FADE = new Shader[3][136];

    static Shader fade(float turn, int level) {
        int i = Math.max(1, Math.min(135, Math.round(turn / 2f)));
        Shader s = FADE[level][i];
        if (s == null) {
            int col = Car.tone(level, Ui.WHITE);
            FADE[level][i] = s = new SweepGradient(0f, 0f, new int[]{(col & 0x00ffffff) | 0x26000000, col}, new float[]{0f, i / 180f});
        }
        return s;
    }

    private void round(Canvas c, Pens p, int col) {
        if (known) {
            float r = ring.r, from = v.middle() ? 135f + 270f * v.at(0) : 135f, turn = (135f + 270f * pos - from) * grow, t = Math.abs(turn);
            c.save();
            c.translate(cx, cy);
            c.rotate(from);
            if (turn < 0f) c.scale(1f, -1f);
            if (t > 0.5f) {
                p.round.setStrokeWidth(ring.wide);
                p.round.setColor(Ui.WHITE);
                p.round.setShader(fade(t, level));
                box.set(-r, -r, r, r);
                c.drawArc(box, 0f, t, false, p.round);
                p.round.setShader(null);
            }
            c.rotate(t);
            tip(c, p, r, 0f, ring.tip, col);
            c.restore();
        }
        if (at.shape == GaugeSpot.Shape.ROW) {
            line(c, p, col);
            return;
        }
        Paint n = numPen();
        n.setTextSize(size);
        n.setColor(col);
        c.drawText(text, 0, textN, cx - wide / 2f, cy + ring.numAt, n);
        p.caps(c, unit, cx, cy + ring.unitAt, ring.unit, LABEL, Paint.Align.CENTER);
    }

    /** A dot with three soft rings around it. */
    static void tip(Canvas c, Pens p, float x, float y, float r, int col) {
        for (int k = 3; k >= 1; k--) {
            p.fill.setColor((col & 0x00ffffff) | (0x14 * (4 - k)) << 24);
            c.drawCircle(x, y, r + r * 0.667f * k, p.fill);
        }
        p.fill.setColor(col);
        c.drawCircle(x, y, r, p.fill);
    }

    /** For a dial of 156; the others scale it. */
    private static Path blade() {
        Path h = new Path();
        h.moveTo(-26f, 5f);
        h.lineTo(144f, 1.2f);
        h.lineTo(144f, -1.2f);
        h.lineTo(-26f, -5f);
        h.close();
        return h;
    }

    private void needle(Canvas c, Pens p, int col) {
        float r = ring.r, a = turn(known ? pos * grow : 0f), k = r / 156f;
        if (hand == null) hand = blade();
        if (known) {
            p.line.setStrokeWidth(Math.max(2.5f, 4f * k));
            p.line.setColor(col);
            arc(c, r, 150f, a - 150f, p.line);
            c.save();
            c.translate(cx, cy);
            c.rotate(a);
            c.scale(k, Math.max(k, 0.6f));
            p.fill.setColor(col);
            c.drawPath(hand, p.fill);
            c.restore();
        }
        float hub = Math.max(7f, 15f * k);
        p.fill.setColor(0xff0b0c0d);
        c.drawCircle(cx, cy, hub, p.fill);
        p.line.setStrokeWidth(1.5f);
        p.line.setColor(NAME);
        c.drawCircle(cx, cy, hub, p.line);
        p.fill.setColor(NAME);
        c.drawCircle(cx, cy, Math.max(2.5f, 4f * k), p.fill);
        line(c, p, col);
    }

    /** The number with its unit, wherever this place has it. */
    private void line(Canvas c, Pens p, int col) {
        Paint n = numPen();
        n.setTextSize(size);
        n.setColor(col);
        float gap = unit.isEmpty() ? 0f : at.shape == GaugeSpot.Shape.TOP || at.shape == GaugeSpot.Shape.ROW ? 10f : 8f, all = wide + gap + unitWide, x, y;
        switch (at.shape) {
            case ROW:
                y = at.cy + (style == GaugeStyle.NUMBER || ring != null ? 62f : 44f);
                x = (ring != null ? cx - 58f : bx + bw) - all;
                break;
            case STRIP:
                y = at.cy + 13f;
                x = numX;
                if (style == GaugeStyle.NUMBER) {
                    float w = p.capsWide(name, nameSize);
                    x = at.cx - (w + 18f + all) / 2f;
                    p.caps(c, name, x, y - 1f, nameSize, NAME, Paint.Align.LEFT);
                    x += w + 18f;
                }
                break;
            case TOP:
                y = style == GaugeStyle.NEEDLE ? cy + ring.r * 0.95f : at.base;
                x = at.cx - all / 2f;
                break;
            default:
                if (!under()) {
                    c.drawText(text, 0, textN, 40f - 0.05f * size, 244f, n);
                    return;
                }
                x = at.cx - all / 2f;
                float num = ringNum;
                if (style == GaugeStyle.NUMBER) {
                    y = at.cy + 0.30f * size;
                    c.drawText(text, 0, textN, at.cx - wide / 2f, y, n);
                    p.caps(c, unit, at.cx, y + 0.2f * size + 14f, 18f, LABEL, Paint.Align.CENTER);
                    return;
                } else if (style == GaugeStyle.GRAPH) {
                    x = bx;
                    y = by - 12f;
                } else if (style == GaugeStyle.REV) y = by + bh + 14f + num * 0.74f;
                else if (style == GaugeStyle.NEEDLE) y = at.cy + (hero() ? 0.86f : 0.80f) * at.r;
                else y = at.cy - Math.round(0.06f * at.r);
        }
        c.drawText(text, 0, textN, x, y, n);
        if (!unit.isEmpty()) p.caps(c, unit, x + wide + gap, y, 18f, LABEL, Paint.Align.LEFT);
    }

    /** A bar of blocks. The rpm has the last part before the shift point in the color of the shift light. */
    private void rev(Canvas c, Pens p, float at, int col) {
        boolean rpm = v.id.equals(GaugeValue.RPM);
        float s = v.at(ShiftLight.at), from = v.at(ShiftLight.at - ShiftLight.LEAD);
        int shift = ShiftLight.color();
        if (rpm) p.bar(c, bx + bw * from, by, bw * (s - from), bh, mix(TRACK, shift, 0.26f));
        if (known) {
            p.bar(c, bx, by, bw * (rpm ? Math.min(at, from) : at), bh, col);
            if (rpm && at > from) p.bar(c, bx + bw * from, by, bw * (Math.min(at, s) - from), bh, mix(shift, Ui.WHITE, 0.25f));
        }
        for (int i = 1; i < 14; i++) p.bar(c, bx + bw * i / 14f - 1f, by, 2f, bh, Color.BLACK);
        if (known) p.bar(c, bx + bw * at - 1.5f, by - 5f, 3f, bh + 10f, col);
        if (rpm) p.bar(c, bx + bw * s - 2f, by - 6f, 4f, bh + 12f, shift);
    }

    static int mix(int a, int b, float k) {
        int r = 0xff;
        for (int s = 16; s >= 0; s -= 8) r = r << 8 | Math.round((a >> s & 255) * (1f - k) + (b >> s & 255) * k);
        return r;
    }

    private void lamp(Canvas c, Pens p, int col) {
        boolean on = known && (!v.switched() || now != 0);
        Paint n = numPen();
        n.setTextSize(size);
        n.setColor(on ? col : QUIET);
        float r = lampSize(), gap = under() ? 16f : 15f, more = unit.isEmpty() || under() ? 0f : 8f + unitWide, all = 2f * r + gap + wide + more, x, y, ly;
        switch (at.shape) {
            case ROW:
                x = bx + bw - all;
                y = at.cy + 62f;
                ly = y - 0.35f * size;
                break;
            case STRIP:
                float w = p.capsWide(name, nameSize);
                x = at.cx - (w + 24f + all) / 2f;
                y = at.cy + 13f;
                ly = at.cy + 4f;
                p.caps(c, name, x, y - 1f, nameSize, NAME, Paint.Align.LEFT);
                x += w + 24f;
                break;
            case TOP:
                x = at.cx - all / 2f;
                y = at.base;
                ly = y - 0.35f * size;
                break;
            default:
                x = at.cx - all / 2f;
                ly = at.cy;
                y = at.cy + 0.35f * size;
        }
        float lx = x + r;
        if (on) {
            for (int k = 3; k >= 1; k--) {
                p.fill.setColor((0x12 * (4 - k)) << 24 | col & 0xffffff);
                c.drawCircle(lx, ly, r + r * 0.55f * k, p.fill);
            }
            p.fill.setColor(col);
            c.drawCircle(lx, ly, r, p.fill);
        } else {
            p.line.setStrokeWidth(2f);
            p.line.setColor(0xff5a626c);
            c.drawCircle(lx, ly, r - 1f, p.line);
        }
        c.drawText(text, 0, textN, lx + r + gap, y, n);
        if (more > 0f) p.caps(c, unit, lx + r + gap + wide + 8f, y, 18f, LABEL, Paint.Align.LEFT);
    }

    // ---------- the last minutes ----------

    /** There is a new point: the line moves one step. */
    void load(long now) {
        if (trace != null) trace.load(GaugePast.of(v.id), now);
    }

    /** The reading has come or gone since the last time. */
    boolean live() {
        return trace != null && trace.live(known);
    }

    void line(Canvas c) {
        if (trace != null) trace.draw(c, pens(), Ui.WHITE);
    }

    /** A line of points in a box. What is beyond a red limit is drawn red. */
    static final class Trace {
        private static final int BRIDGE = 3;
        final int n;
        final float x, y, w, h, thick;
        private final double lo, hi;
        private final float[] v, white, red;
        private int whites, reds;
        private float redLow = Float.NaN, redHigh = Float.NaN;
        float dotX, dotY = Float.NaN;
        private boolean dotRed;
        /** the lowest and the highest point it shows; NaN = nothing */
        float lowX, lowY = Float.NaN, highX, highY = Float.NaN;

        Trace(int n, float x, float y, float w, float h, double lo, double hi, float thick) {
            this.n = n;
            this.x = x;
            this.y = y;
            this.w = w;
            this.h = h;
            this.lo = lo;
            this.hi = hi;
            this.thick = thick;
            v = new float[n];
            white = new float[4 * n];
            red = new float[8 * n];
        }

        void limits(double low, double high) {
            redLow = (float) low;
            redHigh = (float) high;
        }

        float at(double value) {
            return y + h - h * (float) ((Math.max(lo, Math.min(hi, value)) - lo) / (hi - lo));
        }

        void load(GaugePast past, long now) {
            past.last(v, n, now);
            whites = reds = 0;
            lowY = highY = dotY = Float.NaN;
            float low = Float.NaN, high = Float.NaN, px = 0f, pv = Float.NaN;
            int seen = 0;
            for (int i = 0; i < n; i++) {
                float a = v[i], ax = x + w * i / (n - 1);
                if (Float.isNaN(a)) {
                    // a point or two that were missed, between two pages: the line goes on
                    if (i - seen > BRIDGE) pv = a;
                    continue;
                }
                seen = i;
                if (!Float.isNaN(pv)) part(px, pv, ax, a);
                // one point between two gaps
                else if (i + 1 == n || Float.isNaN(v[i + 1])) part(ax - 1f, a, ax, a);
                if (!(low <= a)) {
                    low = a;
                    lowX = ax;
                    lowY = at(a);
                }
                if (!(high >= a)) {
                    high = a;
                    highX = ax;
                    highY = at(a);
                }
                px = ax;
                pv = a;
            }
            if (!Float.isNaN(v[n - 1])) {
                dotX = x + w;
                dotY = at(v[n - 1]);
                dotRed = v[n - 1] < redLow || v[n - 1] > redHigh;
            }
        }

        /** From one point to the next; at a limit it changes its color. */
        private void part(float x0, float v0, float x1, float v1) {
            for (int k = 0; k < 2; k++) {
                float lim = k == 0 ? redLow : redHigh;
                boolean a = k == 0 ? v0 < lim : v0 > lim, b = k == 0 ? v1 < lim : v1 > lim;
                if (a && b) {
                    red(x0, v0, x1, v1);
                    return;
                }
                if (a != b) {
                    float m = x0 + (x1 - x0) * (lim - v0) / (v1 - v0);
                    if (a) {
                        red(x0, v0, m, lim);
                        x0 = m;
                        v0 = lim;
                    } else {
                        red(m, lim, x1, v1);
                        x1 = m;
                        v1 = lim;
                    }
                }
            }
            white[whites++] = x0;
            white[whites++] = at(v0);
            white[whites++] = x1;
            white[whites++] = at(v1);
        }

        private void red(float x0, float v0, float x1, float v1) {
            red[reds++] = x0;
            red[reds++] = at(v0);
            red[reds++] = x1;
            red[reds++] = at(v1);
        }

        /** There is a reading at this moment: only then the newest point is now. True when that has changed. */
        boolean live(boolean is) {
            if (is == live) return false;
            live = is;
            return true;
        }

        private boolean live = true;

        void draw(Canvas c, Pens p, int color) {
            p.round.setStrokeWidth(thick);
            p.round.setColor(color);
            if (whites > 0) c.drawLines(white, 0, whites, p.round);
            p.round.setStrokeWidth(thick + 0.5f);
            p.round.setColor(Car.HOT_RED);
            if (reds > 0) c.drawLines(red, 0, reds, p.round);
            if (Float.isNaN(dotY) || !live) return;
            p.fill.setColor(dotRed ? Car.HOT_RED : color);
            c.drawCircle(dotX, dotY, thick * 2f, p.fill);
        }
    }
}
