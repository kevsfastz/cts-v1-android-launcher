package ctsv.dash;

/**
 * The yellow and red the owner sets himself, for one side of a value at a time: under two numbers, or over two. What GM has on the
 * other side stays. Numbers are as they are kept, Fahrenheit and psi. No Android in here.
 */
final class OwnLimits {
    static final int GM = 0, OWN = 1, OFF = 2;

    final GaugeValue v;
    int choice;
    /** red and yellow for low readings, yellow and red for high ones; not a number = none */
    double redLow, yellowLow, yellowHigh, redHigh;
    /** the side that is being set */
    boolean low;
    /** he has set numbers on this side himself, now or before. The other side stays with GM */
    private boolean setLow, setHigh;

    OwnLimits(GaugeValue v) {
        this(v, null);
    }

    /** here: the limits that only this one gauge has, or null */
    OwnLimits(GaugeValue v, Limits.Range here) {
        this.v = v;
        Limits.Range own = here != null ? here : Limits.own(v.limits), gm = gm(v);
        choice = own == null ? gm == null ? OFF : GM : none(own) ? OFF : OWN;
        if (own != null && none(own)) own = null;
        redLow = gm == null ? Double.NaN : gm.redLow;
        yellowLow = gm == null ? Double.NaN : gm.yellowLow;
        yellowHigh = gm == null ? Double.NaN : gm.yellowHigh;
        redHigh = gm == null ? Double.NaN : gm.redHigh;
        low = !Double.isNaN(own != null ? own.yellowLow : yellowLow);
        if (own == null) return;
        // of the oil pressure the side he has not set is not written down, because it goes with the engine speed
        boolean goes = v.limits.equals(Limits.OIL) && Limits.goes(own);
        setLow = !goes && !(same(own.redLow, redLow) && same(own.yellowLow, yellowLow));
        setHigh = !(same(own.redHigh, redHigh) && same(own.yellowHigh, yellowHigh));
        if (setLow) {
            redLow = own.redLow;
            yellowLow = own.yellowLow;
        }
        if (setHigh) {
            yellowHigh = own.yellowHigh;
            redHigh = own.redHigh;
        }
        // his own ones that are GM's
        if (gm != null && !setLow && !setHigh) choice = GM;
    }

    /** What GM says, at the engine speed of a normal drive for the oil pressure; null = GM names nothing. */
    static Limits.Range gm(GaugeValue v) {
        Limits.Range r = Limits.gm(v.limits, 2000);
        if (r != null || v.book == null || v.book.limits == null) return r;
        Book.Limits b = v.book.limits;
        return new Limits.Range(b.redUnder(2000), b.yellowUnder, b.yellowOver, b.redOver, b.from);
    }

    private static boolean same(double a, double b) {
        return Double.isNaN(a) ? Double.isNaN(b) : Math.abs(a - b) < 1e-6;
    }

    static boolean none(Limits.Range r) {
        return Double.isNaN(r.redLow) && Double.isNaN(r.yellowLow) && Double.isNaN(r.yellowHigh) && Double.isNaN(r.redHigh);
    }

    /** A number to begin with where there is none yet: in the lower or upper fifth of the scale. */
    private double guess(boolean red) {
        double all = v.hi - v.lo, y = low ? yellowLow : yellowHigh;
        if (Double.isNaN(y)) y = round(v.lo + (low ? 0.2 : 0.8) * all);
        return !red ? y : low ? round(v.lo + (y - v.lo) / 2) : round(y + (v.hi - y) / 2);
    }

    /** One tap, in what is on the screen: 1 psi, 1 degree, 0.1 volts, 100 rpm. */
    static double step(GaugeValue v) {
        double all = Math.abs(v.shown(v.hi) - v.shown(v.lo)), least = Math.pow(10, -v.digits), s = least;
        for (double k : new double[]{1, 2, 5, 10, 20, 50, 100, 200, 500, 1000}) if (least * k * 250 <= all) s = least * k;
        return v.id.equals(GaugeValue.RPM) ? 100 : s;
    }

    private double round(double kept) {
        double s = step(v);
        return v.kept(Math.round(v.shown(kept) / s) * s);
    }

    /** Which numbers count. His own begin with GM's, or where GM has none with two that are likely, on the side that is seen. */
    void choose(int c) {
        choice = c;
        if (c != OWN || !Double.isNaN(low ? yellowLow : yellowHigh) || !Double.isNaN(low ? redLow : redHigh)) return;
        double y = guess(false), r = guess(true);
        if (low) {
            yellowLow = y;
            redLow = r;
            setLow = true;
        } else {
            yellowHigh = y;
            redHigh = r;
            setHigh = true;
        }
    }

    /** The other side is looked at. That sets nothing: where there is no number it says so. */
    void side(boolean low) {
        this.low = low;
    }

    /** What stands there. A side that does not count is pale, and shows what it would begin with. */
    double yellow() {
        double y = low ? yellowLow : yellowHigh;
        return Double.isNaN(y) && choice != OWN ? guess(false) : y;
    }

    double red() {
        double r = low ? redLow : redHigh;
        return Double.isNaN(r) && choice != OWN ? guess(true) : r;
    }

    /** Red never lies on the good side of yellow: the other one goes along. And never under what is set on the other side, or every reading would be red. */
    void step(boolean red, int by) {
        double was = red ? low ? redLow : redHigh : low ? yellowLow : yellowHigh;
        double x = round(Double.isNaN(was) ? guess(red) : v.kept(v.shown(was) + by * step(v)));
        if (x < v.lo - 1e-9 || x > v.hi + 1e-9) return;
        double across = low ? Limits.least(yellowHigh, redHigh) : Limits.most(yellowLow, redLow);
        if (low ? x >= across : x <= across) return;
        if (low) {
            if (red) {
                redLow = x;
                if (yellowLow < x) yellowLow = x;
            } else {
                yellowLow = x;
                if (redLow > x) redLow = x;
            }
            setLow = true;
        } else {
            if (red) {
                redHigh = x;
                if (yellowHigh > x) yellowHigh = x;
            } else {
                yellowHigh = x;
                if (redHigh < x) redHigh = x;
            }
            setHigh = true;
        }
    }

    /** GM's numbers as limits of one gauge, for when the value itself has others. */
    Limits.Range gmOnly() {
        Limits.Range r = gm(v);
        boolean goes = v.limits.equals(Limits.OIL);
        return new Limits.Range(goes ? Double.NaN : r.redLow, goes ? Double.NaN : r.yellowLow, r.yellowHigh, r.redHigh, "");
    }

    /** What is written down: null = GM's numbers. */
    Limits.Range range() {
        if (choice == GM || choice == OFF && gm(v) == null) return null;
        double no = Double.NaN;
        if (choice == OFF) return new Limits.Range(no, no, no, no, "");
        boolean goes = v.limits.equals(Limits.OIL) && !setLow;
        return new Limits.Range(goes ? no : redLow, goes ? no : yellowLow, yellowHigh, redHigh, "");
    }

    /** What GM says, in a sentence. */
    static String says(GaugeValue v) {
        Limits.Range r = gm(v);
        if (r == null) return "GM has no limits for this one. Set your own if you like.";
        String u = GaugeValue.with("", v.unit());
        if (v.id.equals(GaugeValue.OIL)) return "GM: red under its minimum for the RPM, yellow under " + v.text(r.yellowLow) + " or over " + v.text(r.yellowHigh) + u + ".";
        String red = side(v, r.redLow, r.redHigh), yellow = side(v, r.yellowLow, r.yellowHigh);
        return "GM: " + (red.isEmpty() ? "yellow " + yellow : yellow.isEmpty() ? "red " + red : "red " + red + ", yellow " + yellow) + u + ".";
    }

    private static String side(GaugeValue v, double low, double high) {
        String a = Double.isNaN(low) ? "" : "under " + v.text(low), b = Double.isNaN(high) ? "" : "over " + v.text(high);
        return a.isEmpty() ? b : b.isEmpty() ? a : a + " or " + b;
    }
}
