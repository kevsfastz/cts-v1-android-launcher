package ctsv.dash;

import java.util.Locale;

/**
 * The gauge page the owner puts together: which values, and which one sits where. The settings are the names of six places
 * in the order of the page, and how many of them are used (4 or 6). No Android in here, so the tests can play it.
 */
final class MyGauges {
    private MyGauges() {
    }

    static final String PICKS = "myGauges", COUNT = "myGaugesCount";
    static final int MOST = 6;

    /** What the car gives. lo and hi are the ends of the gauge, in psi, Fahrenheit, miles. */
    enum What {
        OIL("oil", "Oil pressure", "OIL PRESSURE", 0f, 80f, 0),
        COOLANT("cool", "Coolant", "COOLANT", 100f, 260f, 0),
        INTAKE("intake", "Intake air", "INTAKE AIR", 0f, 200f, 0),
        BATTERY("batt", "Battery", "BATTERY", 10f, 16f, 1),
        SIDE("side", "Side g", "SIDE G", -1.2f, 1.2f, 2),
        RPM("rpm", "RPM", "RPM", 0f, 7000f, 1),
        SPEED("speed", "Speed", "SPEED", 0f, 200f, 0),
        FUEL("fuel", "Fuel", "FUEL", 0f, 100f, 0),
        RANGE("range", "Range", "RANGE", 0f, 400f, 0),
        OUTSIDE("outside", "Outside temperature", "OUTSIDE", 0f, 120f, 0),
        OIL_LIFE("life", "Oil life", "OIL LIFE", 0f, 100f, 0);

        /** label: in the list to pick from; name: on the gauge */
        final String id, label, name;
        final float lo, hi;
        private final int digits;

        What(String id, String label, String name, float lo, float hi, int digits) {
            this.id = id;
            this.label = label;
            this.name = name;
            this.lo = lo;
            this.hi = hi;
            this.digits = digits;
        }

        /** the value in the units the driver chose */
        float shown(float v) {
            switch (this) {
                case OIL:
                    return Units.press(v);
                case COOLANT:
                case INTAKE:
                case OUTSIDE:
                    return Units.temp(v);
                case SPEED:
                    return Units.speed(v);
                case RANGE:
                    return Units.dist(v);
                case SIDE:
                    // the gauge itself shows to which side
                    return Math.abs(v);
                case RPM:
                    return v / 1000f;
                default:
                    return v;
            }
        }

        /** What stands under the number. */
        String faceUnit() {
            switch (this) {
                case OIL:
                    return Units.pressU().toUpperCase(Locale.US);
                case COOLANT:
                case INTAKE:
                case OUTSIDE:
                    return Units.tempU();
                case SPEED:
                    return Units.speedU().toUpperCase(Locale.US);
                case RANGE:
                    return Units.distU().toUpperCase(Locale.US);
                case BATTERY:
                    return "V";
                case SIDE:
                    return "G";
                case FUEL:
                case OIL_LIFE:
                    return "%";
                default:
                    return "X 1000";
            }
        }

        /** The number on the gauge, "--" while the car has not said it. */
        String face(float v) {
            if (Float.isNaN(v)) return "--";
            float s = shown(v);
            // no "-0"
            if (Math.abs(s) < 0.5 * Math.pow(10, -digits)) s = 0f;
            return String.format(Locale.US, "%." + digits + "f", s);
        }

        /** Two values with the same one look the same on the gauge. */
        int step(float v) {
            return Float.isNaN(v) ? Integer.MIN_VALUE : Math.round(shown(v) * (digits == 0 ? 1f : digits == 1 ? 10f : 100f));
        }

        /** 0 normal, 1 yellow, 2 red: the same limits as everywhere. The names of the values are the same there. */
        int level(float v) {
            return Limits.level(id, v, Car.rpm);
        }
    }

    private static final What[] FIRST = {What.OIL, What.COOLANT, What.INTAKE, What.BATTERY, What.SIDE, What.FUEL};

    static What find(String id) {
        for (What w : What.values()) if (w.id.equals(id)) return w;
        return null;
    }

    static int count(int saved) {
        return saved == 4 ? 4 : MOST;
    }

    /** The six places. Whatever is in the settings file: always six, none twice. */
    static What[] picks(String saved) {
        What[] p = new What[MOST];
        String[] s = saved == null ? new String[0] : saved.split(",");
        for (int i = 0; i < MOST && i < s.length; i++) {
            What w = find(s[i].trim());
            if (w != null && place(p, w) < 0) p[i] = w;
        }
        for (int i = 0; i < MOST; i++) {
            for (int k = 0; k < FIRST.length + What.values().length && p[i] == null; k++) {
                What w = k < FIRST.length ? FIRST[(i + k) % FIRST.length] : What.values()[k - FIRST.length];
                if (place(p, w) < 0) p[i] = w;
            }
        }
        return p;
    }

    static int place(What[] p, What w) {
        for (int i = 0; i < p.length; i++) if (p[i] == w) return i;
        return -1;
    }

    /** Puts a value in a place. When it was somewhere else already, the two change places. */
    static void put(What[] p, int at, What w) {
        int was = place(p, w);
        if (was >= 0) p[was] = p[at];
        p[at] = w;
    }

    static String save(What[] p) {
        StringBuilder b = new StringBuilder();
        for (What w : p) b.append(b.length() == 0 ? "" : ",").append(w.id);
        return b.toString();
    }
}
