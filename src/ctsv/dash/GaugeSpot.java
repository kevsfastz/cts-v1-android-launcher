package ctsv.dash;

/**
 * One place on a gauge page: where it is, how large, and which shape it has. Every shape can take nearly every style, see Gauge.
 * Measures as on all pages, 1024 x 600. No Android in here.
 */
final class GaugeSpot {
    enum Shape {
        /** a round or square place with the name under it */
        UNDER,
        /** the name on top, the number under it, then a bar or a small graph */
        TOP,
        /** a row of a list: the name on the left, the number on the right, a bar under both */
        ROW,
        /** one low line under the large gauge: name, bar, number */
        STRIP,
        /** the wide one on the Tuning page: a large number beside its graph */
        WIDE
    }

    final Shape shape;
    /** the middle; r: the radius of a round gauge that fits; w: how wide the place is */
    final float cx, cy, r, w;
    /** TOP: the line of the name, the size of the number and its line, the top of the bar, how far down it may go */
    float labelY, num, base, barY, floor;
    /** what is touched, and outlined while editing */
    float x0, y0, x1, y1;

    private GaugeSpot(Shape shape, float cx, float cy, float r, float w) {
        this.shape = shape;
        this.cx = cx;
        this.cy = cy;
        this.r = r;
        this.w = w;
    }

    /** The area of it: left, top, width, height. */
    GaugeSpot area(float x, float y, float wide, float high) {
        x0 = x;
        y0 = y;
        x1 = x + wide;
        y1 = y + high;
        return this;
    }

    /** how far under the ring the name stands */
    static float nameAt(float r) {
        return r >= 160f ? 16f : r >= 128f ? 15f : r >= 92f ? 14f : r >= 82f ? 13f : 12f;
    }

    static GaugeSpot under(float cx, float cy, float r, float w) {
        float top = cy - r - (r >= 120f ? 34f : 26f);
        return new GaugeSpot(Shape.UNDER, cx, cy, r, w).area(cx - w / 2f + 6f, top, w - 12f, cy + r + nameAt(r) + 12f - top);
    }

    static GaugeSpot top(float cx, float labelY, float num, float base, float barY, float w, float floor) {
        GaugeSpot s = new GaugeSpot(Shape.TOP, cx, 0f, 0f, w);
        s.labelY = labelY;
        s.num = num;
        s.base = base;
        s.barY = barY;
        s.floor = floor;
        return s;
    }

    static GaugeSpot row(float x, float y, float w) {
        return new GaugeSpot(Shape.ROW, x + w / 2f, y, 0f, w).area(x - 40f, y + 2f, w + 52f, 96f);
    }

    static GaugeSpot strip() {
        return new GaugeSpot(Shape.STRIP, 512f, 474f, 0f, 200f).area(302f, 452f, 420f, 56f);
    }

    static GaugeSpot wide() {
        return new GaugeSpot(Shape.WIDE, 333f, 206f, 92f, 586f).area(34f, 90f, 598f, 250f);
    }

    /** The low line has no room for a dial. */
    boolean takes(GaugeStyle s) {
        return shape != Shape.STRIP || (s != GaugeStyle.ROUND && s != GaugeStyle.NEEDLE);
    }

    /** The style that is drawn here: the chosen one, or the one that comes next to it. */
    GaugeStyle style(GaugeStyle s, GaugeValue v) {
        if (takes(s)) return s;
        return GaugeStyle.fits(GaugeStyle.BAR, v) ? GaugeStyle.BAR : GaugeStyle.fits(GaugeStyle.ZERO, v) ? GaugeStyle.ZERO : GaugeStyle.NUMBER;
    }

    boolean hit(float x, float y) {
        float more = more();
        return x >= x0 && x < x1 && y >= y0 - more && y < y1 + more + (more > 0f ? 2f : 0f);
    }

    /** the low line is not high enough for a finger: a little over and under it is its own too */
    private float more() {
        return y1 - y0 < Spots.FINGER ? 6f : 0f;
    }

    /** Where the finger finds it. left, top: where the page begins. */
    void in(Spots to, String what, float left, float top) {
        float more = more();
        to.add(what, left + x0, top + y0, x1 - x0, y1 - y0, left + x0, top + y0 - more, x1 - x0, y1 - y0 + 2f * more + (more > 0f ? 2f : 0f));
    }

    // ---------- the pages the owner makes ----------

    /** A page has 1, 2, 4, 6 or 8 places. The first one is the large one. */
    static GaugeSpot[] own(int n) {
        switch (size(n)) {
            case 1:
                return new GaugeSpot[]{under(512f, 290f, 160f, 944f)};
            case 2:
                return new GaugeSpot[]{under(276f, 284f, 128f, 472f), under(748f, 284f, 128f, 472f)};
            case 4:
                return new GaugeSpot[]{under(512f, 282f, 128f, 420f), under(176f, 178f, 60f, 262f), under(176f, 388f, 60f, 262f), under(848f, 284f, 92f, 262f)};
            case 6:
                return new GaugeSpot[]{under(512f, 282f, 128f, 420f), under(176f, 178f, 60f, 262f), under(176f, 388f, 60f, 262f), under(848f, 178f, 60f, 262f), under(848f, 388f, 60f, 262f), strip()};
            default:
                GaugeSpot[] s = new GaugeSpot[8];
                for (int i = 0; i < 8; i++) s[i] = under(158f + 236f * (i % 4), 186f + 213f * (i / 4), 82f, 236f);
                return s;
        }
    }

    /** The page of 2.2.0: four or six of the same size. Whoever has made one there finds it as it was. */
    static GaugeSpot[] equal(int n) {
        GaugeSpot[] s = new GaugeSpot[n <= 4 ? 4 : 6];
        for (int i = 0; i < s.length; i++) s[i] = n <= 4 ? under(158f + 236f * i, 286f, 92f, 236f) : under(197f + 315f * (i % 3), i < 3 ? 186f : 399f, 82f, 315f);
        return s;
    }

    static int size(int n) {
        return n <= 1 ? 1 : n <= 2 ? 2 : n <= 4 ? 4 : n <= 6 ? 6 : 8;
    }
}
