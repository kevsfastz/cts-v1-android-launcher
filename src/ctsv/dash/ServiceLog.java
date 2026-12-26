package ctsv.dash;

import android.content.SharedPreferences;
import android.os.Handler;
import android.os.Looper;

import org.json.JSONObject;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Random;
import java.util.Set;

/**
 * What was done to the car, and what is due. Date and miles are filled in by the radio and the car. It holds:
 * - things to do: the ready-made ones with GM's own intervals where GM has one, and the owner's. Due by miles, by months, by
 *   whichever comes first, or never;
 * - what was done, with a note, a part number and what it cost if he likes;
 * - trouble codes, each one once when it is new;
 * - every reset of the car's own oil life. The oil has no interval of its own in here: the car counts that better.
 *
 * Something that was never entered is not due and not fine either: nobody knows. All of it is one setting, one line for each thing,
 * see Lines. No Android in here but the settings' own interface and a timer. Main thread only.
 */
final class ServiceLog {
    private ServiceLog() {
    }

    static final String KEY = "service", OIL_WAS = "oilLifeLast";

    static final int NOT_KNOWN = -1, FINE = 0, SOON = 1, DUE = 2;
    static final int NAME = 40, NOTE = 300, PART = 60, COST = 20, MOST_MILES = 500000, MOST_MONTHS = 240;

    // ---------- GM's own intervals ----------

    /** What GM says about one thing in one year. */
    static final class Gm {
        /** 0 = GM has none */
        final int miles, months;
        /** GM only asks for it when the car is used for high performance driving */
        final boolean hard;
        final String words, source;

        Gm(int miles, int months, boolean hard, String words, String source) {
            this.miles = miles;
            this.months = months;
            this.hard = hard;
            this.words = words;
            this.source = source;
        }
    }

    static final String TRANS = "trans", REAR = "rear", CLUTCH = "clutch", BRAKE = "brake", COOLANT = "coolant", PLUGS = "plugs", AIR = "air", TIRES = "tires", BATTERY = "battery";
    private static final String[][] READY = {{TRANS, "Transmission fluid"}, {REAR, "Rear end fluid"}, {CLUTCH, "Clutch fluid"}, {BRAKE, "Brake fluid"}, {COOLANT, "Coolant"},
            {PLUGS, "Spark plugs"}, {AIR, "Air filter"}, {TIRES, "Tires"}, {BATTERY, "Battery"}};

    /** OM = the CTS / CTS-V owner's manual of that year, part "Additional Required Services"; SM = GM's service manual for the 2004 CTS-V */
    private static final String HARD = " when it is driven hard", HOT = " Also after 3,000 miles with the transmission at 290 °F or more and no extra cooler.";

    /**
     * Null when GM has no number for it. All four manuals were read on 12/25/2026. The one of 2004 has no word about the CTS-V, and the
     * service manual of that year lists none of its four fluids: so for 2004 those have no interval.
     */
    static Gm gm(String item, int year) {
        boolean v = year >= 2005 && year <= 2007;
        String page = year == 2005 ? "OM 2005 page 6-7" : year == 2006 ? "OM 2006 page " : "OM 2007 page ";
        if (item.equals(COOLANT)) return new Gm(150000, 60, false, "GM: every 150,000 miles or 5 years, whichever comes first.", source(year, "6-6", "6-6", "6-7", "467"));
        if (item.equals(PLUGS)) return new Gm(100000, 0, false, "GM: every 100,000 miles.", source(year, "6-6", "6-6", "6-7", "467"));
        if (item.equals(TIRES)) return new Gm(8000, 0, false, "GM: rotate them every 5,000 to 8,000 miles." + (year == 2007 ? " With the P245/45ZR18 96W tires every 3,000." : ""), source(year, "5-67", "5-68", "5-72", "409"));
        if (item.equals(AIR)) {
            if (year == 2004 || year == 2005) return new Gm(25000, 0, false, "GM: every 25,000 miles.", source(year, "6-6", "6-6", "", ""));
            return v ? new Gm(50000, 0, false, "GM: every 50,000 miles, more often on dusty roads.", source(year, "", "", "6-6", "466")) : null;
        }
        if (!v) return null;
        if (item.equals(TRANS)) return new Gm(50000, 0, true, "GM: every 50,000 miles" + HARD + "." + HOT, page + (year == 2005 ? "" : year == 2006 ? "6-6" : "466"));
        if (item.equals(REAR)) return new Gm(50000, 0, true, "GM: every 50,000 miles" + HARD + "." + HOT, page + (year == 2005 ? "" : year == 2006 ? "6-7" : "466"));
        if (item.equals(CLUTCH)) return new Gm(25000, 0, true, "GM: every 25,000 miles" + HARD + ".", page + (year == 2005 ? "" : year == 2006 ? "6-6" : "466"));
        if (item.equals(BRAKE)) return new Gm(25000, 0, true, "GM: every 25,000 miles" + HARD + "." + (year == 2007 ? " With DOT-4 fluid every 2 years." : ""), page + (year == 2005 ? "" : year == 2006 ? "6-7" : "467"));
        return null;
    }

    private static String source(int year, String y4, String y5, String y6, String y7) {
        return year == 2004 ? "OM 2004 page " + y4 : year == 2005 ? "OM 2005 page " + y5 : year == 2006 ? "OM 2006 page " + y6 : year == 2007 ? "OM 2007 page " + y7 : "the same in all four years";
    }

    // ---------- the things to do ----------

    static final class Item {
        private final JSONObject o;
        final String id, name;
        /** made by the owner */
        final boolean own;
        /** every so many miles and months; 0 = not by that. Both 0 = never */
        final int miles, months;
        /** the owner has set the interval himself */
        final boolean changed;
        /** GM's, also when the owner has his own; null = there is none */
        final Gm gm;

        private Item(JSONObject o, String id, String name, boolean own, Gm gm) {
            this.o = o;
            this.id = id;
            this.name = name;
            this.own = own;
            this.gm = gm;
            changed = o != null && (own || o.optBoolean("set"));
            miles = changed ? whole(o, "miles", MOST_MILES) : gm == null ? 0 : gm.miles;
            months = changed ? whole(o, "months", MOST_MONTHS) : gm == null ? 0 : gm.months;
        }
    }

    private static int whole(JSONObject o, String name, int most) {
        double v = Lines.number(o, name);
        return v >= 1 && v <= most ? (int) v : 0;
    }

    /** One line of what has happened. */
    static final class Entry {
        static final String DONE = "done", CODE = "code", OIL = "oil", CLEAR = "clear", OPTION = "option";
        private static final String KINDS = " " + DONE + " " + CODE + " " + OIL + " " + CLEAR + " " + OPTION + " ";
        private final JSONObject o;
        /** read once: a list of a thousand is sorted by them */
        private String day;
        private double miles = -1;

        private Entry(JSONObject o) {
            this.o = o;
        }

        String id() {
            return Lines.text(o, "id", 40);
        }

        /** DONE, CODE, OIL, CLEAR or OPTION */
        String kind() {
            return Lines.text(o, "t", 10);
        }

        String item() {
            return Lines.text(o, "item", 40);
        }

        /** What it was called when it was written: the item may be gone by now. */
        String name() {
            return Lines.text(o, "name", NAME);
        }

        /** "2026-12-25", or "" when nobody knew the date */
        String day() {
            if (day == null) {
                day = Lines.text(o, "day", 10);
                if (Today.number(day) < 0) day = "";
            }
            return day;
        }

        /** NaN when nobody knew them */
        double miles() {
            // an item has its interval under that name
            if (miles == -1) {
                miles = Lines.number(o, kind().equals("item") ? "sinceMiles" : "miles");
                if (!(miles >= 0)) miles = Double.NaN;
            }
            return miles;
        }

        String note() {
            return Lines.text(o, "note", NOTE);
        }

        String part() {
            return Lines.text(o, "part", PART);
        }

        String cost() {
            return Lines.text(o, "cost", COST);
        }

        /** a code: which computer said it, and the code */
        String module() {
            return Lines.text(o, "module", 2);
        }

        String code() {
            return Lines.text(o, "code", 5);
        }

        /** an oil life reset: the car has said 100 % afterwards */
        boolean sure() {
            return o.optBoolean("sure");
        }

        /** the car has said something else afterwards: it did not take it */
        boolean not() {
            return o.optBoolean("not");
        }
    }

    private static SharedPreferences sp;
    private static ArrayList<Object> all = new ArrayList<Object>();
    /** something is in there that was not before */
    static Runnable onChange;
    /** as it stands in the settings */
    private static String saved = "";
    /** why the last change was not taken, for the page */
    private static String wrong = "";

    /** worked out from all, until something changes: what was done with the newest first, the last time of each thing, the things to do */
    private static List<Entry> newest;
    private static Map<String, Entry> lastOf;
    private static List<Item> things;
    private static int thingsYear;

    private static void changed() {
        newest = null;
        lastOf = null;
        things = null;
    }

    static void load(SharedPreferences settings) {
        if (sp != settings) open.clear();
        looked = 0;
        lookAgain = oilAgain = 0;
        sp = settings;
        Object v = sp.getAll().get(KEY), w = sp.getAll().get(OIL_WAS);
        saved = v instanceof String ? (String) v : "";
        all = Lines.read(saved);
        changed();
        oilWas = w instanceof Integer ? (Integer) w : -1;
        oilAsked = false;
    }

    private static List<JSONObject> lines(String kind) {
        List<JSONObject> l = new ArrayList<JSONObject>();
        for (Object x : all) if (x instanceof JSONObject && kind.equals(((JSONObject) x).opt("t"))) l.add((JSONObject) x);
        return l;
    }

    /** False: it did not fit, or the radio could not write it, and nothing has changed. It waits for the storage: what looks saved is saved. */
    private static boolean keep(List<Object> now) {
        String s = Lines.write(now);
        boolean fits = s.length() <= AllSettings.LONGEST_LIST;
        if (sp == null || !fits || !sp.edit().putString(KEY, s).commit()) {
            wrong = fits ? "The radio could not save it. Its storage may be full." : "The log is full. Delete old entries first.";
            if (sp != null && fits) sp.edit().putString(KEY, saved.isEmpty() ? null : saved).apply();
            // some of the lines may have been changed already
            all = Lines.read(saved);
            changed();
            return false;
        }
        saved = s;
        all = new ArrayList<Object>(now);
        changed();
        if (onChange != null) onChange.run();
        return true;
    }

    static String wrong() {
        return wrong;
    }

    /** The line itself. A page may hold one from before the lines were read again: it is found by its number. Null = it is gone. */
    private static JSONObject line(JSONObject o) {
        String id = Lines.text(o, "id", 60);
        for (Object x : all) if (x == o) return o;
        for (Object x : all) if (x instanceof JSONObject && !id.isEmpty() && id.equals(Lines.text((JSONObject) x, "id", 60))) return (JSONObject) x;
        return null;
    }

    /** All that are not hidden: the ready-made ones in their order, then his own. */
    static List<Item> items() {
        if (things != null && thingsYear == ThisCar.year()) return new ArrayList<Item>(things);
        List<Item> l = new ArrayList<Item>();
        List<JSONObject> saved = lines("item");
        for (String[] r : READY) {
            JSONObject o = null;
            for (JSONObject s : saved) if (o == null && r[0].equals(s.opt("id"))) o = s;
            if (o == null || !o.optBoolean("hidden")) l.add(new Item(o, r[0], r[1], false, gm(r[0], ThisCar.year())));
        }
        for (JSONObject s : saved) {
            String id = Lines.text(s, "id", 40), name = Lines.text(s, "name", NAME);
            if (id.startsWith("own") && !name.isEmpty()) l.add(new Item(s, id, name, true, null));
        }
        things = l;
        thingsYear = ThisCar.year();
        return new ArrayList<Item>(l);
    }

    static Item item(String id) {
        for (Item i : items()) if (i.id.equals(id)) return i;
        return null;
    }

    /** One of his own. Null when it has no name, or there is no room. */
    static Item add(String name, int miles, int months) {
        name = one(name, NAME);
        if (name.isEmpty()) return null;
        JSONObject o = new JSONObject();
        Lines.put(o, "t", "item");
        Lines.put(o, "id", "own" + id());
        Lines.put(o, "name", name);
        interval(o, miles, months);
        Lines.put(o, "day", Today.day());
        Lines.put(o, "sinceMiles", Miles.last() >= 0 ? Math.round(Miles.last() * 10) / 10.0 : null);
        List<Object> l = new ArrayList<Object>(all);
        l.add(o);
        unknown(o);
        return keep(l) ? item(o.optString("id")) : null;
    }

    private static void interval(JSONObject o, int miles, int months) {
        Lines.put(o, "miles", miles > 0 ? Math.min(miles, MOST_MILES) : null);
        Lines.put(o, "months", months > 0 ? Math.min(months, MOST_MONTHS) : null);
    }

    private static JSONObject line(Item i, List<Object> l) {
        JSONObject o = null;
        for (JSONObject x : lines("item")) if (o == null && i.id.equals(x.opt("id"))) o = x;
        if (o != null) return o;
        o = new JSONObject();
        Lines.put(o, "t", "item");
        Lines.put(o, "id", i.id);
        l.add(o);
        return o;
    }

    /** Another interval: every so many miles and months, whichever comes first; 0 = not by that, both 0 = never. */
    static boolean every(Item i, int miles, int months) {
        List<Object> l = new ArrayList<Object>(all);
        JSONObject o = line(i, l);
        interval(o, miles, months);
        if (!i.own) Lines.put(o, "set", Boolean.TRUE);
        return keep(l);
    }

    /** Another name for one of his own. */
    static boolean name(Item i, String name) {
        name = one(name, NAME);
        if (!i.own || name.isEmpty()) return false;
        List<Object> l = new ArrayList<Object>(all);
        Lines.put(line(i, l), "name", name);
        return keep(l);
    }

    /** Back to GM's interval. */
    static boolean back(Item i) {
        if (i.own || i.o == null) return true;
        List<Object> l = new ArrayList<Object>(all);
        JSONObject o = line(i, l);
        for (String k : new String[]{"set", "miles", "months"}) o.remove(k);
        return keep(l);
    }

    /** Away with it: what was done stays in the history. */
    static boolean remove(Item i) {
        List<Object> l = new ArrayList<Object>(all);
        if (i.own) l.remove(line(i, l));
        else Lines.put(line(i, l), "hidden", Boolean.TRUE);
        return keep(l);
    }

    /** The ready-made ones are all there again. */
    static void showAll() {
        for (JSONObject o : lines("item")) o.remove("hidden");
        keep(all);
    }

    // ---------- what is left ----------

    /** From when it counts: the last time it was done, or, for one of his own that never was, from the day he made it. */
    private static Entry from(Item i) {
        Entry e = last(i.id);
        return e == null && i.own ? new Entry(i.o) : e;
    }

    /** The miles since then, NaN when nobody knows. */
    static double driven(Item i) {
        Entry e = from(i);
        double now = Miles.last();
        // less than then: it has another cluster since
        return e == null || Double.isNaN(e.miles()) || Double.isNaN(now) || now < e.miles() - 1 ? Double.NaN : Math.max(0, Math.round(now - e.miles()));
    }

    /** Miles until it is due, below 0 = over; NaN when it does not go by miles, or nobody knows. */
    static double milesLeft(Item i) {
        return i.miles == 0 ? Double.NaN : i.miles - driven(i);
    }

    /** Days until it is due, below 0 = over; NaN when it does not go by months, or nobody knows. */
    static double daysLeft(Item i) {
        Entry e = from(i);
        if (i.months == 0 || e == null || e.day().isEmpty() || !Today.known()) return Double.NaN;
        return Today.number(Today.later(e.day(), i.months)) - Today.number(Today.day());
    }

    private static int milesStatus(Item i) {
        double m = milesLeft(i);
        return Double.isNaN(m) ? NOT_KNOWN : m <= 0 ? DUE : m < Math.min(1000, i.miles / 2.0) ? SOON : FINE;
    }

    private static int daysStatus(Item i) {
        double d = daysLeft(i);
        return Double.isNaN(d) ? NOT_KNOWN : d <= 0 ? DUE : d < Math.min(30, i.months * 15) ? SOON : FINE;
    }

    /** Yellow when less than 1,000 miles or less than a month is left, red when it is over: whichever comes first. */
    static int status(Item i) {
        return Math.max(milesStatus(i), daysStatus(i));
    }

    /** Red first, then yellow, then the rest as they stand in the list. */
    static List<Item> sorted() {
        List<Item> l = items(), out = new ArrayList<Item>();
        int[] is = new int[l.size()];
        for (int k = 0; k < is.length; k++) is[k] = Math.max(FINE, status(l.get(k)));
        for (int s = DUE; s >= FINE; s--) for (int k = 0; k < is.length; k++) if (is[k] == s) out.add(l.get(k));
        return out;
    }

    /** "16,900 mi left", "2 months overdue", or "" when nobody knows or it is never due. Of two the one that comes first. */
    static String left(Item i) {
        int ms = milesStatus(i), ds = daysStatus(i);
        if (ms == NOT_KNOWN && ds == NOT_KNOWN) return "";
        double m = milesLeft(i), d = daysLeft(i);
        boolean byMiles = ms != ds ? ms > ds : m / i.miles <= d / (i.months * 30.44);
        if (byMiles) return m == 0 ? "Due now" : distance(Math.abs(m)) + (m < 0 ? " overdue" : " left");
        return d == 0 ? "Due today" : days(Math.abs(d)) + (d < 0 ? " overdue" : " left");
    }

    /** "Every 30,000 miles or 24 months" */
    static String every(int miles, int months) {
        if (miles == 0 && months == 0) return "No reminder";
        return "Every " + (miles > 0 ? String.format(Locale.US, "%,d %s", interval(miles), Units.metric ? "km" : "miles") : "") + (miles > 0 && months > 0 ? " or " : "")
                + (months > 0 ? months + (months == 1 ? " month" : " months") : "");
    }

    /** An interval as it is shown: it is kept in miles, and in kilometers it would be 7,001. */
    static long interval(int miles) {
        return Units.metric ? Math.round(Units.dist(miles) / 10.0) * 10 : miles;
    }

    static String distance(double miles) {
        return String.format(Locale.US, "%,d %s", Math.round(Units.dist((float) miles)), Units.distU());
    }

    private static String days(double d) {
        long n = Math.round(d);
        return n < 60 ? n + (n == 1 ? " day" : " days") : Math.round(n / 30.44) + " months";
    }

    // ---------- what was done ----------

    /**
     * The newest first. By the day; where one of the two has none, by the miles. One that was written down on the spot, while the radio knew neither,
     * is newer than all that were there then; one from before, of which nobody knows anything any more, is the oldest.
     */
    static List<Entry> entries() {
        if (newest == null) newest = sort();
        return new ArrayList<Entry>(newest);
    }

    private static List<Entry> sort() {
        ArrayList<Entry> out = new ArrayList<Entry>();
        for (Object x : all) if (x instanceof JSONObject) {
            Entry e = new Entry((JSONObject) x);
            if (e.kind().isEmpty() || !Entry.KINDS.contains(" " + e.kind() + " ")) continue;
            boolean day = !e.day().isEmpty(), miles = !day && !Double.isNaN(e.miles()), now = e.o.optBoolean("now");
            int at = 0;
            // behind all with a later day, and from there on the miles count against those without a day
            if (day) for (int i = 0; i < out.size(); i++) if (out.get(i).day().compareTo(e.day()) > 0) at = i + 1;
            for (; at < out.size(); at++) {
                Entry o = out.get(at);
                if (day && !o.day().isEmpty() || (day || miles ? o.miles() <= e.miles() : now)) break;
            }
            // those that can't be compared were there before it
            while (now && at > 0 && (day ? out.get(at - 1).day().isEmpty() : miles && Double.isNaN(out.get(at - 1).miles()))) at--;
            out.add(at, e);
        }
        return out;
    }

    /** What was done of one thing, the newest first. */
    static List<Entry> entries(String item) {
        List<Entry> l = new ArrayList<Entry>();
        for (Entry e : entries()) if (e.kind().equals(Entry.DONE) && e.item().equals(item)) l.add(e);
        return l;
    }

    /** Nothing was ever entered. */
    static boolean empty() {
        last("");
        return lastOf.isEmpty();
    }

    static Entry last(String item) {
        if (lastOf == null) {
            if (newest == null) newest = sort();
            Map<String, Entry> m = new HashMap<String, Entry>();
            for (Entry e : newest) if (e.kind().equals(Entry.DONE) && !m.containsKey(e.item())) m.put(e.item(), e);
            lastOf = m;
        }
        return lastOf.get(item);
    }

    /** "Done today": the date and the miles come by themselves. Null when there is no room. */
    static Entry today(Item i, String note, String part, String cost) {
        return done(made(Entry.DONE, Today.day(), Miles.last(), true), i, note, part, cost);
    }

    /** Something from before. day "" and miles NaN = he doesn't know any more. */
    static Entry done(Item i, String day, double miles, String note, String part, String cost) {
        return done(made(Entry.DONE, day, miles, false), i, note, part, cost);
    }

    private static Entry done(JSONObject o, Item i, String note, String part, String cost) {
        Lines.put(o, "item", i.id);
        Lines.put(o, "name", i.name);
        return words(o, note, part, cost) ? new Entry(o) : null;
    }

    private static boolean words(JSONObject o, String note, String part, String cost) {
        Lines.put(o, "note", one(note, NOTE));
        Lines.put(o, "part", one(part, PART));
        Lines.put(o, "cost", one(cost, COST));
        List<Object> l = new ArrayList<Object>(all);
        if (!l.contains(o)) l.add(o);
        return keep(l);
    }

    /** He corrects it. day, miles: null = he has not touched it, and it stays as it is now. The car may have filled it in since he opened the page, or may still do that. */
    static boolean change(Entry e, String day, Double miles, String note, String part, String cost) {
        JSONObject o = line(e.o);
        if (o == null) o = e.o;
        if (day != null || miles != null) o.remove("now");
        if (day != null) Lines.put(o, "day", Today.number(day) < 0 ? null : day);
        if (miles != null) Lines.put(o, "miles", miles >= 0 ? miles : null);
        return words(o, note, part, cost);
    }

    static boolean remove(Entry e) {
        List<Object> l = new ArrayList<Object>(all);
        l.remove(line(e.o));
        return keep(l);
    }

    // ---------- the date and the miles come a little later ----------

    /** What was written down in this run while the date or the miles were not known: its number, and when that was by the radio's own running time. */
    private static final Map<String, Long> open = new HashMap<String, Long>();
    private static int looked;
    /** the storage took nothing: not before then it is tried again */
    private static long lookAgain;

    private static void unknown(JSONObject o) {
        boolean item = "item".equals(o.opt("t"));
        if (!o.has("day") || !o.has(item ? "sinceMiles" : "miles")) open.put(o.optString("id"), android.os.SystemClock.elapsedRealtime());
    }

    /**
     * Once a second, and does nothing most of the time. The radio often learns the date from the internet, and the miles from the car, only
     * after something was written down: then it gets them now. Only in the same run, later nobody knows how long ago it was.
     */
    static void look() {
        if (open.isEmpty() || sp == null) return;
        double miles = Miles.last();
        int known = (Today.known() ? 1 : 0) + (miles >= 0 ? 2 : 0) + 4 * open.size();
        if (known == looked) return;
        long up = android.os.SystemClock.elapsedRealtime();
        if (up < lookAgain) return;
        looked = known;
        boolean any = false;
        Set<String> done = new HashSet<String>();
        List<Object> l = new ArrayList<Object>(all);
        for (Object x : l) {
            if (!(x instanceof JSONObject)) continue;
            JSONObject o = (JSONObject) x;
            Long at = open.get(o.optString("id"));
            if (at == null) continue;
            boolean item = "item".equals(o.opt("t"));
            String m = item ? "sinceMiles" : "miles";
            // what he has set himself since then is his
            if (!item && !o.optBoolean("now")) {
                done.add(o.optString("id"));
                continue;
            }
            if (!o.has("day") && Today.known()) {
                Lines.put(o, "day", Today.day(Today.now() - (up - at)));
                any = true;
            }
            if (!o.has(m) && miles >= 0) {
                Lines.put(o, m, Math.round(miles * 10) / 10.0);
                any = true;
            }
            if (o.has("day") && o.has(m)) done.add(o.optString("id"));
        }
        if (!any || keep(l)) open.keySet().removeAll(done);
        else {
            looked = 0;
            lookAgain = up + AGAIN_MS;
        }
    }

    /** now: it has just happened */
    private static JSONObject made(String kind, String day, double miles, boolean now) {
        JSONObject o = new JSONObject();
        Lines.put(o, "t", kind);
        Lines.put(o, "id", id());
        Lines.put(o, "day", Today.number(day) < 0 ? null : day);
        Lines.put(o, "miles", miles >= 0 ? Math.round(miles * 10) / 10.0 : null);
        Lines.put(o, "now", now ? Boolean.TRUE : null);
        if (now) unknown(o);
        return o;
    }

    private static final Random random = new Random();

    /** Nobody else has it, also not on the radio the copy is from. */
    private static String id() {
        return Long.toString(Today.now(), 36) + Long.toString(random.nextLong() >>> 24, 36);
    }

    private static String one(String s, int most) {
        s = s == null ? "" : s.replace('\n', ' ').replace('\r', ' ').trim();
        return s.length() > most ? s.substring(0, most).trim() : s;
    }

    // ---------- trouble codes ----------

    /**
     * The codes were read. now: every code that is there, as "10 P0300"; heard: the computers that have answered. A code is written down
     * when it is new. One that is gone twice in a row, or was cleared, is news again when it comes back.
     */
    static void codes(Collection<String> now, Set<String> heard) {
        if (sp == null) return;
        List<Object> l = new ArrayList<Object>(all);
        Set<String> known = new HashSet<String>();
        boolean changed = false;
        for (JSONObject o : lines(Entry.CODE)) {
            if (o.optBoolean("over")) continue;
            String c = o.optString("module") + " " + o.optString("code");
            if (now.contains(c)) {
                known.add(c);
                if (o.remove("gone") != null) changed = true;
            } else if (heard.contains(o.optString("module"))) {
                // the cable may have missed one answer of several
                if (o.optBoolean("gone")) over(o);
                else Lines.put(o, "gone", Boolean.TRUE);
                changed = true;
            }
        }
        for (String c : now) {
            if (!known.add(c) || !c.matches("[0-9A-F]{2} [PCBU][0-3][0-9A-F]{3}")) continue;
            JSONObject o = made(Entry.CODE, Today.day(), Miles.last(), true);
            Lines.put(o, "module", c.substring(0, 2));
            Lines.put(o, "code", c.substring(3));
            l.add(o);
            changed = true;
        }
        if (changed) keep(l);
    }

    private static void over(JSONObject o) {
        o.remove("gone");
        Lines.put(o, "over", Boolean.TRUE);
    }

    private static final long TOGETHER_MS = 60000L;
    private static JSONObject clearing;
    private static long clearedAt;

    /** The codes of this computer were cleared, and it has said so. Several in one go are one line. */
    static void cleared(String module) {
        if (sp == null) return;
        int n = 0;
        for (JSONObject o : lines(Entry.CODE)) if (!o.optBoolean("over") && module.equals(o.optString("module"))) {
            over(o);
            n++;
        }
        long now = android.os.SystemClock.elapsedRealtime();
        List<Object> l = new ArrayList<Object>(all);
        if (clearing == null || now - clearedAt > TOGETHER_MS || !l.contains(clearing)) l.add(clearing = made(Entry.CLEAR, Today.day(), Miles.last(), true));
        clearedAt = now;
        String who = Lines.text(clearing, "note", NOTE), name = Codes.name(module);
        if (!(", " + who + ",").contains(", " + name + ",")) Lines.put(clearing, "note", who.isEmpty() ? name : who + ", " + name);
        Lines.put(clearing, "codes", clearing.optInt("codes", 0) + n);
        keep(l);
    }

    /** An option of the car was changed on the Tech 2 page, and the car has taken it. */
    static void option(String name, String from, String to) {
        if (sp == null) return;
        JSONObject o = made(Entry.OPTION, Today.day(), Miles.last(), true);
        Lines.put(o, "name", one(name, NAME));
        Lines.put(o, "note", one(from + " to " + to, NOTE));
        List<Object> l = new ArrayList<Object>(all);
        l.add(o);
        keep(l);
    }

    // ---------- the car's own oil life ----------

    private static final long OIL_MS = 40000L;
    private static final Handler h = new Handler(Looper.getMainLooper());
    /** what the car said last, in whole percent, -1 = never */
    private static int oilWas = -1;
    private static boolean oilAsked;
    private static final long AGAIN_MS = 60000L;
    /** the storage took nothing: not before then it is tried again */
    private static long oilAgain;

    /** The reset has gone out to the car. It is written down when the car says 100 %, and also when it says nothing: then with a word about that. */
    static void oilReset() {
        oilAsked = true;
        h.removeCallbacks(oilSilent);
        h.postDelayed(oilSilent, OIL_MS);
    }

    private static final Runnable oilSilent = new Runnable() {
        @Override
        public void run() {
            if (oilAsked && !oil(false)) h.postDelayed(this, AGAIN_MS);
        }
    };

    /**
     * Every time the car says its oil life. It only goes up when somebody resets it: on the radio, on the steering wheel or in a
     * workshop. So that is written down whoever did it.
     */
    static void oilLife(double percent) {
        if (Double.isNaN(percent) || percent < 0 || percent > 100) return;
        int now = (int) Math.round(percent), was = oilWas;
        boolean wait = android.os.SystemClock.elapsedRealtime() < oilAgain;
        if (now >= 99 && (oilAsked || (was >= 0 && was <= 94))) {
            // as long as it is not written down, the car has not said it: it says it again
            if (wait || !oil(true)) return;
        } else if (now < 99 && !oilAsked && !wait) notTaken();
        if (now == was) return;
        oilWas = now;
        if (sp != null) sp.edit().putInt(OIL_WAS, now).apply();
    }

    /** False: it could not be saved. */
    private static boolean oil(boolean sure) {
        if (sp == null) return true;
        List<Object> l = new ArrayList<Object>(all);
        // the car had not said anything yet to the reset before: this is its answer, and no second one
        JSONObject o = sure ? waiting() : null;
        if (o == null) {
            o = made(Entry.OIL, Today.day(), Miles.last(), true);
            if (oilWas >= 0) Lines.put(o, "was", oilWas);
            l.add(o);
        }
        Lines.put(o, "sure", sure ? Boolean.TRUE : null);
        if (!keep(l)) {
            oilAgain = android.os.SystemClock.elapsedRealtime() + AGAIN_MS;
            return false;
        }
        oilAsked = false;
        oilAgain = 0;
        h.removeCallbacks(oilSilent);
        return true;
    }

    /** The newest reset when the car has not said yet what became of it; otherwise null. */
    private static JSONObject waiting() {
        if (newest == null) newest = sort();
        for (Entry e : newest) if (e.kind().equals(Entry.OIL)) return e.sure() || e.not() ? null : e.o;
        return null;
    }

    /** The car says another number than 100 %: it has not taken the reset. */
    private static void notTaken() {
        JSONObject o = sp == null ? null : waiting();
        if (o == null) return;
        Lines.put(o, "not", Boolean.TRUE);
        if (!keep(new ArrayList<Object>(all))) oilAgain = android.os.SystemClock.elapsedRealtime() + AGAIN_MS;
    }

    // ---------- the copy ----------

    /** A copy of the settings comes back: what is in one of the two logs is in the log afterwards, and nothing twice. What is here counts. */
    static String join(String here, String file) {
        ArrayList<Object> l = Lines.read(here);
        Set<String> have = new HashSet<String>();
        for (Object o : l) have.add(who(o));
        int n = 0;
        for (Object o : Lines.read(file)) if (have.add(who(o))) l.add(n++, o);
        return AllSettings.notTooLong(Lines.write(l));
    }

    private static String who(Object o) {
        String id = o instanceof JSONObject ? Lines.text((JSONObject) o, "id", 60) : "";
        return id.isEmpty() ? o.toString() : id;
    }

    /** What stands large in the history. */
    static String title(Entry e) {
        if (e.kind().equals(Entry.OIL)) return "Oil life reset";
        if (e.kind().equals(Entry.CLEAR)) return "Codes cleared";
        return e.kind().equals(Entry.CODE) ? e.code() + " stored" : e.name();
    }

    /** And what stands under it, "" = nothing. */
    static String more(Entry e) {
        if (e.kind().equals(Entry.OIL)) {
            double was = Lines.number(e.o, "was");
            String s = Double.isNaN(was) ? "" : "The car was at " + Math.round(was) + "%";
            if (!e.note().isEmpty()) s += (s.isEmpty() ? "" : ". ") + e.note();
            return e.sure() ? s : s + (s.isEmpty() ? "" : ". ") + (e.not() ? "The car did not take it" : "The car did not confirm it");
        }
        if (e.kind().equals(Entry.CLEAR)) {
            int n = e.o.optInt("codes", 0);
            return e.note() + (n > 0 ? ", " + n + (n == 1 ? " code" : " codes") : "");
        }
        if (e.kind().equals(Entry.CODE)) {
            String d = CodeBook.title(e.code(), e.module());
            CodeBook.Entry w = CodeBook.of(e.code(), e.module());
            // in the history the first sentence of what it means says more than the name of a part
            if (w != null && !w.general && e.code().startsWith("P") && w.means.indexOf('.') > 0) d = w.means.substring(0, w.means.indexOf('.'));
            boolean known = !d.isEmpty() && !d.equals(CodeBook.NO_WORDS);
            // a P code is the engine computer's; with the others it says something who has it
            return !known ? Codes.name(e.module()) : e.code().startsWith("P") ? d : Codes.name(e.module()) + ": " + d;
        }
        String s = e.note();
        if (!e.part().isEmpty()) s += (s.isEmpty() ? "Part " : ", part ") + e.part();
        return e.cost().isEmpty() ? s : s + (s.isEmpty() ? "" : ", ") + e.cost();
    }

    /** One field of the table. A spreadsheet would take one that begins with = for a formula: it gets a sign in front. */
    private static String field(String s) {
        if (!s.isEmpty() && "=+-@\t".indexOf(s.charAt(0)) >= 0) s = "'" + s;
        return s.matches("[^\",\r\n]*") ? s : "\"" + s.replace("\"", "\"\"") + "\"";
    }

    /**
     * "Save a copy": the whole history as a table that opens in every spreadsheet, on a phone as well as on a computer. There is no name,
     * place or VIN in it, only what the owner wrote himself. The mark in front tells Excel that it is Unicode.
     */
    static String table() {
        StringBuilder b = new StringBuilder("\ufeffDate,").append(Units.metric ? "Kilometers" : "Miles").append(",What,More about it,Part number,Cost\r\n");
        for (Entry e : entries()) {
            boolean done = e.kind().equals(Entry.DONE);
            b.append(e.day()).append(',').append(Double.isNaN(e.miles()) ? "" : String.valueOf(Math.round(Units.dist((float) e.miles())))).append(',').append(field(title(e))).append(',')
                    .append(field(done ? e.note() : more(e))).append(',').append(field(done ? e.part() : "")).append(',').append(field(done ? e.cost() : "")).append("\r\n");
        }
        return b.toString();
    }
}
