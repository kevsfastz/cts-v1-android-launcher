package ctsv.dash;

import java.util.Locale;

/**
 * One value as a gauge needs it: what it is called, its scale, and how its number is written. Where it comes from: the car says it
 * by itself, or it has to be asked for (ask). A number is kept in Fahrenheit, psi, mph, miles and gallons, like everywhere, and only
 * changed for the screen. Writing a number makes nothing new, because it happens while a gauge is drawn. No Android in here.
 */
final class GaugeValue {
    /** id: what is kept in the settings, for ever. label: in lists. face: under a gauge, capitals. gm: GM's name, for the search */
    final String id, label, face, gm, group;
    final Book.Kind kind;
    /** the ends of the gauge */
    final double lo, hi;
    /** behind the point */
    final int digits;
    /** of the number as it is kept: "°F", "psi" ... */
    final String unit;
    private final double per;
    /** null = the car says it by itself */
    final String ask;
    /** null = one of the launcher's own */
    final Book.Value book;
    /** what Limits calls it */
    final String limits;
    final boolean most;
    /** on and off in words, null for a number */
    final String on, off;

    GaugeValue(String id, String label, String face, String group, Book.Kind kind, double lo, double hi, int digits, String unit) {
        this(id, label, face, label, group, kind, lo, hi, digits, unit, null, null, true);
    }

    GaugeValue(Book.Value b) {
        this(b.id, b.name, b.face != null ? b.face : b.name.toUpperCase(Locale.US), b.gm, b.group, b.kind, b.lo, b.hi, b.id.equals("10.spark") ? 0 : b.digits, b.time() ? "time" : b.unit, b.ask, b, b.most);
    }

    /** One the launcher has its own words for. */
    GaugeValue(Book.Value b, String label, String face, Book.Kind kind) {
        this(b.id, label, face, b.gm, b.group, kind, b.lo, b.hi, b.digits, b.unit, b.ask, b, true);
    }

    /** One of the launcher's own that this car can be asked for too. */
    GaugeValue(GaugeValue own, Book.Value b) {
        this(own.id, own.label, own.face, b.gm, b.group, own.kind, own.lo, own.hi, own.digits, own.unit, b.ask, b, true);
    }

    private GaugeValue(String id, String label, String face, String gm, String group, Book.Kind kind, double lo, double hi, int digits, String unit, String ask, Book.Value book, boolean most) {
        this.id = id;
        this.label = label;
        this.face = face;
        this.gm = gm;
        this.group = group;
        this.kind = kind;
        this.lo = lo;
        this.hi = hi;
        this.digits = digits;
        this.unit = unit;
        per = metric(unit);
        this.ask = ask;
        this.book = book;
        this.most = most;
        limits = Limits.name(id);
        boolean sw = kind == Book.Kind.SWITCH;
        on = sw ? book == null ? "On" : book.show(1, false) : null;
        off = sw ? book == null ? "Off" : book.show(0, false) : null;
    }

    static final String RPM = "rpm", SIDE = "side", OIL = "oil", COOLANT = "cool", TRANS = "trans", OIL_TEMP = "10.oil_temp", KNOCK = "10.knock";

    /** It goes both ways from zero. */
    boolean middle() {
        return lo < 0 && hi > 0;
    }

    /** It has two ends, so it can stand on a scale. */
    boolean scale() {
        return hi > lo && kind != Book.Kind.SWITCH && kind != Book.Kind.WORD && !unit.equals("time");
    }

    /** Somebody has said when it is yellow or red: GM, or the owner. */
    boolean limited() {
        return Limits.own(limits) != null || Limits.gm(limits, 0) != null || book != null && book.limits != null;
    }

    boolean forGm() {
        return book != null && book.forGm;
    }

    boolean switched() {
        return kind == Book.Kind.SWITCH;
    }

    /** Degrees of an angle: the sign stands right behind the number, and there is no unit under it. */
    boolean angle() {
        return unit.equals("°");
    }

    /** Where it is on the scale, 0 to 1. */
    float at(double v) {
        return Double.isNaN(v) || hi <= lo ? 0f : (float) Math.max(0, Math.min(1, (v - lo) / (hi - lo)));
    }

    /** So many of the metric unit are one of the unit it is kept in. Fahrenheit is not only a factor and stands beside it. */
    private static double metric(String unit) {
        switch (unit) {
            case "psi":
                return 6.894757;
            case "inHg":
                return 3.386389;
            case "inH2O":
                return 0.2490819;
            case "mph":
            case "mi":
                return 1.609344;
            case "gal":
                return 3.785412;
            case "lb-ft":
                return 1.355818;
            default:
                return 1;
        }
    }

    /** The value in the units the driver chose. */
    double shown(double v) {
        return !Units.metric ? v : unit.equals("°F") ? (v - 32) * 5 / 9 : v * per;
    }

    /** The other way: what somebody has set on the screen, as it is kept. */
    double kept(double s) {
        return !Units.metric ? s : unit.equals("°F") ? s * 9 / 5 + 32 : s / per;
    }

    /** What stands under or behind the number: "PSI". The rpm and the air/fuel ratio have none. */
    String unit() {
        switch (unit) {
            case "°F":
                return Units.tempU();
            case "psi":
                return Units.metric ? "KPA" : "PSI";
            case "inHg":
            case "inH2O":
                return Units.metric ? "KPA" : unit.toUpperCase(Locale.US);
            case "mph":
                return Units.metric ? "KM/H" : "MPH";
            case "mi":
                return Units.metric ? "KM" : "MI";
            case "gal":
                return Units.metric ? "L" : "GAL";
            case "lb-ft":
                return Units.metric ? "NM" : "LB-FT";
            case "rpm":
            case ":1":
            case "°":
            case "time":
                return "";
            case "mV":
            case "mA":
            case "ms":
                // a large M is a million of them
                return unit;
            default:
                return unit.toUpperCase(Locale.US);
        }
    }

    /** The same in small letters, for lists: "197 °F". */
    String unitWord() {
        switch (unit) {
            case "°F":
                return Units.tempU();
            case "psi":
                return Units.pressU();
            case "inHg":
            case "inH2O":
                return Units.metric ? "kPa" : unit;
            case "mph":
                return Units.speedU();
            case "mi":
                return Units.distU();
            case "gal":
                return Units.volU();
            case "lb-ft":
                return Units.metric ? "Nm" : unit;
            case "rpm":
            case ":1":
            case "time":
                return "";
            default:
                return unit;
        }
    }

    /** Its short name in a line of text: "Long trim 1", "Trans temp". What has no short one is called as in the lists. */
    String brief() {
        if (face.equalsIgnoreCase(label)) return label;
        StringBuilder b = new StringBuilder();
        for (String w : face.split(" ")) {
            // O2 stays as it is, and the first letter is a large one
            boolean sign = w.length() > 1 && Character.isDigit(w.charAt(w.length() - 1));
            b.append(b.length() == 0 ? sign ? w : w.charAt(0) + w.substring(1).toLowerCase(Locale.US) : " " + (sign ? w : w.toLowerCase(Locale.US)));
        }
        return b.toString();
    }

    /** A number with its unit: "42 PSI", "53%". */
    static String with(String number, String unit) {
        return unit.isEmpty() ? number : unit.equals("%") ? number + unit : number + " " + unit;
    }

    /** Behind the point. A kilopascal is a small step for an engine and a large one for a fuel tank. */
    private int places() {
        return !Units.metric ? digits : unit.equals("psi") || unit.equals("inHg") ? 0 : unit.equals("inH2O") ? 2 : digits;
    }

    /** Two numbers with the same one look the same. The engine speed goes in steps of 50: its last digits would only flicker. */
    long step(double v) {
        if (Double.isNaN(v)) return Long.MIN_VALUE;
        double s = shown(v);
        if (id.equals(RPM)) return Math.round(s / 50) * 50;
        int d = places();
        for (int i = 0; i < d; i++) s *= 10;
        return id.equals(SIDE) ? Math.round(Math.abs(s)) : Math.round(s);
    }

    /** The same for text(), where the pull to one side has its sign: +0.02 and −0.02 do not look the same there. */
    long seen(double v) {
        long s = step(v);
        return id.equals(SIDE) && v < 0 ? -s : s;
    }

    /** Writes the number, and returns how many letters it has. "--" when nobody knows it. */
    int write(double v, char[] to) {
        if (Double.isNaN(v)) return put("--", to);
        if (on != null) return put(v != 0 ? on : off, to);
        if (book != null && (kind == Book.Kind.WORD || unit.equals("time"))) return put(book.brief(book.show(v, Units.metric)), to);
        int n = number(step(v), places(), middle() && !id.equals(SIDE) && !angle() && unit.equals("%"), to);
        if (angle() && n < to.length) to[n++] = '°';
        return n;
    }

    /** For lists and the like, where a new text costs nothing. */
    String text(double v) {
        char[] c = new char[24];
        String s = new String(c, 0, write(v, c));
        // to which side it pulls the gauge shows beside its number; here nothing else says it
        return id.equals(SIDE) && v < 0 && step(v) != 0 ? "−" + s : s;
    }

    private static int put(String s, char[] to) {
        int n = Math.min(s.length(), to.length);
        s.getChars(0, n, to, 0);
        return n;
    }

    /** n without its point: 142 with one place is 14.2, 6200 with none is 6,200. */
    static int number(long n, int places, boolean plus, char[] to) {
        int k = to.length;
        long a = Math.abs(n);
        int done = 0;
        do {
            if (places > 0 && done == places) to[--k] = '.';
            if (done > places && (done - places) % 3 == 0) to[--k] = ',';
            to[--k] = (char) ('0' + a % 10);
            a /= 10;
            done++;
        } while (k > 2 && (a > 0 || done <= places));
        if (n < 0) to[--k] = '−';
        else if (plus && n > 0) to[--k] = '+';
        int len = to.length - k;
        System.arraycopy(to, k, to, 0, len);
        return len;
    }

    /** An end of the scale or a number around it: "0", "−25", "+25". */
    String end(double v) {
        double s = shown(v);
        if (unit.equals("rpm") && hi >= 1000) s /= 1000;
        String t = String.format(Locale.US, Math.abs(s - Math.rint(s)) < 0.05 ? "%.0f" : "%.1f", Math.abs(s));
        // what is not under zero in Fahrenheit can be under it in Celsius
        return t.equals("0") ? t : s < 0 ? "−" + t : middle() ? "+" + t : t;
    }

    private String[] five;
    private boolean metric;

    /** end() of the five lines of a graph, from the lowest up: 0 and 4 are the ends of the scale. Made once, because they are drawn. */
    String line(int i) {
        if (five == null || metric != Units.metric) {
            metric = Units.metric;
            five = new String[5];
            for (int k = 0; k < 5; k++) five[k] = end(lo + (hi - lo) * k / 4);
        }
        return five[i];
    }

    @Override
    public String toString() {
        return id;
    }
}
