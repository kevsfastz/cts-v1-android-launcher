package ctsv.dash;

import java.util.HashMap;

/** Made-up readings while demo data is on, for what Car.tick() has none for. */
final class GaugeDemo {
    private GaugeDemo() {
    }

    static final HashMap<String, Double> VALUE = new HashMap<String, Double>();

    static {
        Object[] v = {"10.oil_temp", 214.0, "10.trim_short_1", 3.1, "10.trim_short_2", 1.6, "10.trim_long_1", 3.1, "10.trim_long_2", 1.6, "10.knock", 0.0, "10.spark", 18.0, "10.maf", 17.8,
                "10.wideband", 14.7, "10.o2_1f", 742.0, "10.o2_2f", 688.0, "10.map", 10.0, "10.throttle", 12.0, "10.pedal", 0.0, "10.load", 22.0};
        for (int i = 0; i < v.length; i += 2) VALUE.put((String) v[i], (Double) v[i + 1]);
    }

    /** 14.7 on an AEM X-Series */
    static double volts = 3.111;

    static double now(GaugeValue v) {
        Double d = VALUE.get(v.id);
        if (d != null) return d;
        if (GaugeFeed.alone(v)) return GaugeFeed.car(v.id);
        return v.book != null ? Pretend.number(v.book) : v.scale() ? v.lo + 0.4 * (v.hi - v.lo) : 0;
    }

    /** A line for the graphs, so they are not empty: always the same one for the same value. */
    static void past(GaugeValue v, long now) {
        GaugePast p = GaugePast.of(v.id);
        double x = now(v), all = v.hi - v.lo;
        // one that has no scale yet has no line either
        if (Double.isNaN(x) || v.hi <= v.lo) return;
        int seed = v.id.hashCode();
        for (int i = GaugePast.KEPT - 1; i > 0; i--) {
            // the radio may have been on for a few minutes only
            if (now < (long) i * GaugePast.EVERY_MS) continue;
            seed = seed * 1103515245 + 12345;
            double wave = Math.sin(i / 11.0) * Math.sin(i / 37.0) * 0.09 + ((seed >>> 16 & 1023) / 1023.0 - 0.5) * 0.012;
            if (v.id.equals(GaugeValue.KNOCK)) wave = i % 60 > 26 && i % 60 < 34 ? 0.14 * Math.sin((i % 60 - 26) / 8.0 * Math.PI) : 0;
            p.heard(Math.max(v.lo, Math.min(v.hi, x + (i < 3 ? 0 : wave * all))), now - (long) i * GaugePast.EVERY_MS);
        }
        p.heard(x, now);
        p.pretended(now);
    }
}
