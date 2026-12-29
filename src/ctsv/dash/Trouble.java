package ctsv.dash;

/**
 * Whether one of the readings of the Track page is in trouble: beyond its red limit, GM's or the owner's. It comes at once and stays
 * two seconds longer than it has to, so it does not flicker at the edge. The oil pressure counts from five seconds after the engine
 * was started, as for the chime. No Android in here.
 */
final class Trouble {
    static final int BIG = 0, CARD = 1;
    static final String[] LOOKS = {"Big gauge", "Card"};
    private static final long LONGER_MS = 2000, SETTLE_MS = 5000;

    /** what goes first when there is more than one */
    private static final String[] ORDER = {GaugeValue.OIL, GaugeValue.COOLANT, GaugeValue.TRANS};

    /** the reading in trouble, or null */
    GaugeValue what;
    long since;
    private long last, runsSince = -1;
    /** the last reading in the red was under its limit, not over it: while it recovers it does not turn around */
    private boolean under;
    private String line = "";
    private long lineOf = -1;

    private static int rank(GaugeValue v) {
        for (int i = 0; i < ORDER.length; i++) if (ORDER[i].equals(v.id)) return i;
        return ORDER.length;
    }

    /** All readings of the page as they are now. */
    void look(GaugeValue[] v, double[] x, double rpm, long now) {
        // a reading that is missing for a moment is no engine that stands
        if (rpm < 400) runsSince = -1;
        else if (rpm >= 400 && runsSince < 0) runsSince = now;
        GaugeValue worst = null;
        for (int i = 0; i < v.length; i++) {
            if (v[i] == null || GaugeScale.level(v[i], null, x[i], rpm) != 2) continue;
            if (v[i].id.equals(GaugeValue.OIL) && (runsSince < 0 || now - runsSince < SETTLE_MS)) continue;
            if (worst == null || rank(v[i]) < rank(worst)) worst = v[i];
        }
        if (worst == null) {
            if (what != null && now - last >= LONGER_MS) what = null;
            return;
        }
        // one that is worse takes over; the one that shows stays when another one comes that is not
        if (what == null || worst != what && (rank(worst) < rank(what) || now - last >= LONGER_MS)) {
            what = worst;
            since = now;
            lineOf = -1;
        }
        for (int i = 0; i < v.length; i++) if (v[i] == what && GaugeScale.level(v[i], null, x[i], rpm) == 2) {
            last = now;
            Limits.Range r = GaugeScale.range(what, null, rpm);
            under = r != null && x[i] < r.redLow;
        }
    }

    /** The page has just been opened. When the engine was started is known also from the time before. */
    void quiet() {
        what = null;
        runsSince = GaugePast.started();
    }

    /** Whose number it is: under GM's minimum for the oil it is GM's, also when he has set the upper side. */
    private boolean own() {
        Limits.Range r = Limits.own(what.limits);
        return r != null && !(under && what.id.equals(GaugeValue.OIL) && Limits.goes(r));
    }

    /** "OIL PRESSURE LOW" */
    String says(double x, double rpm) {
        if (what.id.equals(GaugeValue.OIL) && under) return "OIL PRESSURE LOW";
        if (!own() && what.id.equals(GaugeValue.COOLANT)) return "COOLANT TOO HOT";
        if (!own() && what.id.equals(GaugeValue.TRANS)) return "TRANSMISSION TOO HOT";
        return what.face + (under ? " TOO LOW" : " TOO HIGH");
    }

    /** Whose number it is: "GM minimum 24 PSI at this RPM". Made again only when the number is another one. */
    String line(double x, double rpm) {
        Limits.Range r = GaugeScale.range(what, null, rpm);
        if (r == null) return "";
        boolean low = under;
        double lim = low ? r.redLow : r.redHigh;
        long n = what.step(lim);
        if (n == lineOf) return line;
        lineOf = n;
        String num = GaugeValue.with(what.text(lim), what.unit());
        if (own()) line = "Your limit is " + num;
        else if (what.id.equals(GaugeValue.OIL)) line = "GM minimum " + num + " at this RPM";
        else line = (what.id.equals(GaugeValue.COOLANT) ? "GM: overheated from " : "GM's limit is ") + num;
        return line;
    }

    /** The red light breathes, 0.8 times a second, and never goes out. */
    static float breath(long ms) {
        return 0.62f + 0.38f * (0.5f + 0.5f * (float) Math.cos(2 * Math.PI * 0.8 * ms / 1000.0));
    }
}
