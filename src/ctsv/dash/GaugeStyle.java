package ctsv.dash;

/**
 * The eight ways to draw a value. The launcher picks one that fits when a value comes to a page; the owner can take any other that
 * makes sense for it. No Android in here.
 */
enum GaugeStyle {
    ROUND("round", "Round"), NEEDLE("needle", "Needle"), NUMBER("number", "Number"), BAR("bar", "Bar"), ZERO("zero", "Center bar"), GRAPH("graph", "Graph"), LIGHT("light", "Light"),
    REV("rev", "Rev bar");

    /** key: what is kept in the settings */
    final String key, name;

    GaugeStyle(String key, String name) {
        this.key = key;
        this.name = name;
    }

    /** The one it comes with. */
    static GaugeStyle byItself(GaugeValue v) {
        switch (v.kind) {
            case SWITCH:
                return LIGHT;
            case WORD:
            case COUNT:
                return NUMBER;
            case MIDDLE_BAR:
                return fits(ZERO, v) ? ZERO : NUMBER;
            case BAR:
                return fits(BAR, v) ? BAR : NUMBER;
            case GRAPH:
                return GRAPH;
            case ROUND:
                return fits(ROUND, v) ? ROUND : NUMBER;
            default:
                // timing says more with its last minutes than with one number
                return v.angle() && v.scale() ? GRAPH : NUMBER;
        }
    }

    /**
     * Whether this value can be drawn like that at all: a word has no scale, and a fuel level no zero in the middle. A light for a number
     * takes the color of its limits, so there have to be some.
     */
    static boolean fits(GaugeStyle s, GaugeValue v) {
        switch (s) {
            case NUMBER:
                return true;
            case LIGHT:
                return v.switched() || v.scale() && v.limited();
            case ZERO:
                return v.scale() && v.middle();
            case BAR:
            case REV:
                return v.scale() && !v.middle();
            default:
                return v.scale();
        }
    }

    /** What the settings say; a style nobody knows, or one that can't show this value, is the one it comes with. */
    static GaugeStyle of(String saved, GaugeValue v) {
        for (GaugeStyle s : values()) if (s.key.equals(saved) && fits(s, v)) return s;
        return byItself(v);
    }
}
