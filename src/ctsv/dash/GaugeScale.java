package ctsv.dash;

/** What is known about the scale of a value: the numbers around it, where it is yellow and red, and what GM calls normal. No Android in here. */
final class GaugeScale {
    private GaugeScale() {
    }

    /** The numbers that stand around a scale: round ones in the units on the screen, from one end to the other when they fit. */
    static double[] marks(GaugeValue v, int most) {
        double lo = v.shown(v.lo), hi = v.shown(v.hi), all = hi - lo, step = 0;
        double p = Math.pow(10, Math.floor(Math.log10(all)) - 1);
        // first a step that goes from end to end, then any round one
        for (int pass = 0; pass < 2 && step == 0; pass++) {
            for (double base = p; base <= p * 100 && step == 0; base *= 10) {
                for (double k : new double[]{1, 2, 2.5, 4, 5}) {
                    double n = all / (k * base);
                    if (n > most || (pass == 0 ? n < 3 || Math.abs(n - Math.rint(n)) > 1e-6 || k == 2.5 && base < 10 : k == 2.5)) continue;
                    step = k * base;
                    break;
                }
            }
        }
        double from = Math.abs(all / step - Math.rint(all / step)) < 1e-6 ? lo : Math.ceil(lo / step - 1e-6) * step;
        int n = (int) Math.floor((hi - from) / step + 1e-6) + 1;
        double[] m = new double[n];
        for (int i = 0; i < n; i++) m[i] = v.kept(from + i * step);
        return m;
    }

    /** What counts for this value: his own for this gauge, his own for the value, or GM's. */
    static Limits.Range range(GaugeValue v, Limits.Range own, double rpm) {
        Limits.Range r = own != null ? Limits.at(own, v.limits, rpm) : Limits.of(v.limits, rpm);
        if (r != null || v.book == null || v.book.limits == null) return r;
        Book.Limits b = v.book.limits;
        return new Limits.Range(b.redUnder(rpm), b.yellowUnder, b.yellowOver, b.redOver, b.from);
    }

    /** 0 normal, 1 yellow, 2 red. The oil pressure of an engine that stands has no color. */
    static int level(GaugeValue v, Limits.Range own, double x, double rpm) {
        return Limits.settles(v.limits) ? 0 : was(v, own, x, rpm);
    }

    /** The same for a reading of before, with the engine speed it had then. */
    private static int was(GaugeValue v, Limits.Range own, double x, double rpm) {
        if (Double.isNaN(x) || !v.scale() || v.limits.equals(Limits.OIL) && !(rpm >= 400)) return 0;
        Limits.Range r = range(v, own, rpm);
        return r == null ? 0 : r.level(x);
    }

    /** The lowest one since the start. The oil pressure: as bad as it ever was at its moment, not as it would be with the engine speed of now. */
    static int lowest(GaugeValue v, Limits.Range own, GaugePast p) {
        int l = was(v, own, p.lowest, p.lowestRpm);
        if (!v.id.equals(GaugeValue.OIL)) return l;
        Limits.Range r = range(v, own, p.tightRpm);
        return r == null || Float.isNaN(p.tight) ? l : Math.max(l, p.tight < r.redLow ? 2 : p.tight < r.yellowLow ? 1 : 0);
    }

    static int highest(GaugeValue v, Limits.Range own, GaugePast p) {
        return was(v, own, p.highest, p.highestRpm);
    }

    /**
     * What GM calls normal, as a quiet line: coolant 190 to 221 °F, battery 11.5 to 14.5 V, and the oil pressure 30 to 34 psi, but only
     * while the engine idles. NaN = nothing.
     */
    static double normal(GaugeValue v, boolean end, double rpm) {
        if (v.id.equals(GaugeValue.OIL)) return rpm >= 400 && rpm <= 1000 ? end ? 34 : 30 : Double.NaN;
        return v.id.equals(GaugeValue.COOLANT) ? end ? 221 : 190 : v.id.equals("batt") ? end ? 14.5 : 11.5 : Double.NaN;
    }
}
