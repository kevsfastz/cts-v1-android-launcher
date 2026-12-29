package ctsv.dash;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Everything a gauge can show: what the car says by itself, and everything its computers can be asked, out of the Book. A value
 * that is in both is in here once, under the name the settings of 2.2.0 have for it. No Android in here.
 */
final class GaugeValues {
    /** The launcher's own. The first eleven are the ones of 2.2.0; their ids are in people's settings. */
    private static final GaugeValue[] OWN = {
            new GaugeValue("oil", "Oil pressure", "OIL PRESSURE", "Pressures", Book.Kind.ROUND, 0, 100, 0, "psi"),
            new GaugeValue("cool", "Coolant", "COOLANT", "Temperatures", Book.Kind.ROUND, 100, 260, 0, "°F"),
            new GaugeValue("intake", "Intake air", "INTAKE AIR", "Temperatures", Book.Kind.ROUND, 0, 200, 0, "°F"),
            new GaugeValue("batt", "Battery", "BATTERY", "Electrical", Book.Kind.ROUND, 10, 17, 1, "V"),
            new GaugeValue("side", "Side g", "SIDE G", "Traction and steering", Book.Kind.MIDDLE_BAR, -1.2, 1.2, 2, "g"),
            new GaugeValue("rpm", "RPM", "RPM", "Engine", Book.Kind.NUMBER, 0, 7000, 0, "rpm"),
            new GaugeValue("speed", "Speed", "SPEED", "Speed and wheels", Book.Kind.NUMBER, 0, 200, 0, "mph"),
            new GaugeValue("fuel", "Fuel", "FUEL", "Fuel", Book.Kind.BAR, 0, 100, 0, "%"),
            new GaugeValue("range", "Range", "RANGE", "Fuel", Book.Kind.NUMBER, 0, 400, 0, "mi"),
            new GaugeValue("outside", "Outside temperature", "OUTSIDE", "Temperatures", Book.Kind.ROUND, 0, 120, 0, "°F"),
            new GaugeValue("life", "Oil life", "OIL LIFE", "Engine", Book.Kind.BAR, 0, 100, 0, "%"),
            new GaugeValue("trans", "Transmission temperature", "TRANS TEMP", "Temperatures", Book.Kind.ROUND, 100, 320, 0, "°F"),
    };
    /** What the launcher's own pages show besides, until the Book has been read: that takes the radio a few seconds, and nobody should look at empty places. */
    private static final GaugeValue[] SOON = {
            new GaugeValue(GaugeValue.OIL_TEMP, "Oil temperature", "OIL TEMP", "Temperatures", Book.Kind.ROUND, 100, 320, 0, "°F"),
            new GaugeValue(GaugeValue.KNOCK, "Knock retard", "KNOCK", "Spark and knock", Book.Kind.GRAPH, 0, 16, 1, "°"),
            new GaugeValue("10.spark", "Spark timing", "TIMING", "Spark and knock", Book.Kind.NUMBER, 0, 50, 0, "°"),
            new GaugeValue("10.maf", "Airflow", "AIRFLOW", "Air and throttle", Book.Kind.NUMBER, 0, 400, 1, "g/s"),
            new GaugeValue("10.trim_long_1", "Fuel trim, long, bank 1", "LONG TRIM 1", "Fuel", Book.Kind.MIDDLE_BAR, -25, 25, 1, "%"),
            new GaugeValue("10.trim_long_2", "Fuel trim, long, bank 2", "LONG TRIM 2", "Fuel", Book.Kind.MIDDLE_BAR, -25, 25, 1, "%"),
            new GaugeValue("10.o2_1f", "Oxygen sensor, bank 1, front", "O2 BANK 1", "Oxygen sensors", Book.Kind.GRAPH, 0, 1100, 0, "mV"),
            new GaugeValue("10.o2_2f", "Oxygen sensor, bank 2, front", "O2 BANK 2", "Oxygen sensors", Book.Kind.GRAPH, 0, 1100, 0, "mV"),
    };
    /** which of the Book's are the same thing */
    private static final String[][] SAME = {{"oil", "10.oil_press"}, {"cool", "10.coolant"}, {"intake", "10.intake"}, {"batt", "10.battery"}, {"side", "28.side_g"}, {"rpm", "10.rpm"},
            {"speed", "10.speed"}, {"fuel", "10.fuel"}, {"outside", "99.outside"}, {"life", "10.oil_life"}, {"trans", "10.trans_temp"}};

    /** The launcher's own name for one of the Book's, or null. */
    static String own(String book) {
        for (String[] s : SAME) if (s[1].equals(book)) return s[0];
        return null;
    }

    static final String MOST = "Common", WIDEBAND = "Air / fuel, wideband";
    /** what "Common" begins with */
    private static final String[] FIRST = {"oil", "cool", "batt", "fuel", "rpm", "speed", "10.oil_temp", "trans", "intake", "outside", "side", "range", "life", Book.WIDEBAND, "10.knock", "10.spark", "10.trim_long_1",
            "10.trim_long_2", "10.trim_short_1", "10.trim_short_2"};

    private final LinkedHashMap<String, GaugeValue> all = new LinkedHashMap<String, GaugeValue>();
    private final Map<String, String> same = new HashMap<String, String>();
    private final Book book;
    private final List<String> groups = new ArrayList<String>();

    /** The ones there are before anybody has read the Book of this year. */
    static GaugeValues soon(int year) {
        GaugeValues v = new GaugeValues(null);
        // the engine of 2004 and 2005 does not know its oil temperature
        for (GaugeValue x : SOON) if (!x.id.equals(GaugeValue.OIL_TEMP) || year != 2004 && year != 2005) v.all.put(x.id, x);
        v.all.put(Book.WIDEBAND, missing(Book.WIDEBAND));
        return v;
    }

    /** book: of the car's year, or null while nobody has read it yet */
    GaugeValues(Book book) {
        this.book = book;
        Map<String, GaugeValue> own = new HashMap<String, GaugeValue>();
        for (GaugeValue v : OWN) own.put(v.id, v);
        for (String[] s : SAME) {
            same.put(s[1], s[0]);
            Book.Value b = book == null ? null : book.value(s[1]);
            if (b != null) own.put(s[0], new GaugeValue(own.get(s[0]), b));
        }
        for (GaugeValue v : OWN) all.put(v.id, own.get(v.id));
        if (book != null) {
            // what the launcher never asks for, serial numbers and the airbag computer, can't be on a gauge either
            for (Book.Value b : book.values()) if (!same.containsKey(b.id) && (b.fitted || b.most) && AskList.not(b.ask) == null) all.put(b.id, b.id.equals(Book.WIDEBAND) ? new GaugeValue(b, WIDEBAND, "AIR / FUEL", Book.Kind.GRAPH) : new GaugeValue(b));
            // it is in the list although nobody has set one up: whoever picks it gets the setup
            if (!all.containsKey(Book.WIDEBAND)) all.put(Book.WIDEBAND, missing(Book.WIDEBAND));
            groups.add(MOST);
            for (String g : book.groups()) if (!in(g).isEmpty()) groups.add(g);
        }
        if (groups.isEmpty()) {
            groups.add(MOST);
            for (GaugeValue v : all.values()) if (!groups.contains(v.group)) groups.add(v.group);
        }
    }

    /** null = this car, or this version, does not have it. */
    GaugeValue find(String id) {
        GaugeValue v = all.get(id);
        return v != null ? v : same.containsKey(id) ? all.get(same.get(id)) : null;
    }

    boolean read() {
        return book != null;
    }

    /** For a place on a page. Before the Book has been read nobody knows whether the car has it: then the place has no name yet. */
    GaugeValue place(String id) {
        GaugeValue v = find(id);
        return v != null ? v : book != null ? missing(id) : new GaugeValue(id, "", "", "Fuel", Book.Kind.NUMBER, 0, 0, 0, "");
    }

    /** For a place whose value this car does not have: it says "--". */
    static GaugeValue missing(String id) {
        String name = id.equals(Book.WIDEBAND) ? WIDEBAND : "Not in this car";
        return new GaugeValue(id, name, id.equals(Book.WIDEBAND) ? "AIR / FUEL" : name.toUpperCase(java.util.Locale.US), "Fuel", Book.Kind.NUMBER, 0, 0, 0, "");
    }

    /** The air/fuel ratio with this gauge on that input, for the page where it is set up; null while nobody has read the Book. */
    GaugeValue wide(Wideband.Gauge g, boolean ac) {
        Book.Value b = book == null ? null : book.wideband(g, ac);
        return b == null ? null : new GaugeValue(b, WIDEBAND, "AIR / FUEL", Book.Kind.GRAPH);
    }

    int count() {
        return all.size();
    }

    /** What the car says without being asked. */
    List<GaugeValue> alone() {
        if (alone == null) {
            alone = new ArrayList<GaugeValue>();
            for (GaugeValue v : all.values()) if (GaugeFeed.alone(v)) alone.add(v);
        }
        return alone;
    }

    private List<GaugeValue> alone;

    List<GaugeValue> all() {
        return new ArrayList<GaugeValue>(all.values());
    }

    /** "Common" first, and then every value is in exactly one of the others. */
    List<String> groups() {
        return Collections.unmodifiableList(groups);
    }

    List<GaugeValue> in(String group) {
        List<GaugeValue> l = new ArrayList<GaugeValue>();
        if (group.equals(MOST)) {
            for (String id : FIRST) if (find(id) != null) l.add(find(id));
            for (GaugeValue v : all.values()) if (v.most && !l.contains(v)) l.add(v);
            return l;
        }
        // what nobody but GM can do anything with stands at the end
        for (GaugeValue v : all.values()) if (group.equals(v.group) && !v.forGm()) l.add(v);
        for (GaugeValue v : all.values()) if (group.equals(v.group) && v.forGm()) l.add(v);
        return l;
    }

    /** What fits the words: the launcher's own names, then what the Book finds, which also knows what people say and GM's names. */
    List<GaugeValue> search(String words) {
        List<GaugeValue> l = new ArrayList<GaugeValue>();
        String[] q = Find.split(words == null ? "" : words);
        if (q.length == 0) return l;
        List<GaugeValue> own = new ArrayList<GaugeValue>(java.util.Arrays.asList(OWN));
        // as long as nobody has set one up the Book does not know it
        if (all.containsKey(Book.WIDEBAND) && all.get(Book.WIDEBAND).book == null) own.add(all.get(Book.WIDEBAND));
        for (GaugeValue v : own) {
            String[] name = Find.split(v.id.equals(Book.WIDEBAND) ? v.label + " afr lambda" : v.label);
            boolean fits = true;
            for (String w : q) {
                boolean one = false;
                for (String n : name) one |= n.startsWith(w);
                fits &= one;
            }
            if (fits) l.add(all.get(v.id));
        }
        if (book != null) for (Object o : book.search(words)) {
            GaugeValue v = o instanceof Book.Value ? find(((Book.Value) o).id) : null;
            if (v != null && !l.contains(v)) l.add(v);
        }
        return l;
    }
}
