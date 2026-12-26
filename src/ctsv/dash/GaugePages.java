package ctsv.dash;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;

/**
 * The gauge pages as the owner has them: which ones, in which order, how each one looks, and what sits in each of its places.
 * One page is one line of the setting. Whatever a newer version has written into a page, a place or a line of its own stays in
 * there. No Android in here.
 */
final class GaugePages {
    /** the settings: the pages, and what the older launcher's own two settings said when they were looked at last */
    static final String KEY = "gaugePages", OLD = "gaugePagesOld";
    /** the page that was "My gauges" in 2.2.0 */
    static final String MINE = "mine";
    static final int MOST_PAGES = 40, MOST_PLACES = 12, NAME = 24;
    /** a name he types in has so many letters: more do not fit in the row */
    static final int LETTERS = 12;

    /** One gauge: which value (the name MyGauges or the table of values has for it), as what it is drawn, and its own limits. */
    static final class Place {
        private final JSONObject o;

        private Place(JSONObject o) {
            this.o = o;
        }

        Place(String value) {
            this(new JSONObject());
            value(value);
        }

        /** "" = an empty place. One that this version doesn't know is still said: the page shows "--" for it. */
        String value() {
            return Lines.text(o, "v", 40);
        }

        /** Another value starts as it comes: the gauge and the limits belonged to the one before. */
        void value(String v) {
            if (v != null && v.equals(value())) return;
            for (String k : new String[]{"v", "style", "yl", "rl", "yh", "rh", "own"}) o.remove(k);
            Lines.put(o, "v", v);
        }

        /** "" = the one that fits the value */
        String style() {
            return Lines.text(o, "style", 20);
        }

        void style(String s) {
            Lines.put(o, "style", s);
        }

        /** Limits only for this gauge, or null: then those of the value count, see Limits. */
        Limits.Range limits() {
            return Limits.Range.read(o);
        }

        void limits(Limits.Range r) {
            Limits.Range.write(o, r);
        }
    }

    static final class Page {
        private final JSONObject o;
        final ArrayList<Place> places = new ArrayList<Place>();

        private Page(JSONObject o) {
            this.o = o;
            JSONArray a = o.optJSONArray("places");
            for (int i = 0; a != null && i < a.length() && i < MOST_PLACES; i++) {
                JSONObject p = a.optJSONObject(i);
                // a damaged one is an empty place, so the others stay where they are
                places.add(new Place(p == null ? new JSONObject() : p));
            }
        }

        /** touched: the owner has made or changed it, so a new version's own idea of this page does not take its place */
        Page(String id, String name, String look, String... values) {
            this(new JSONObject());
            Lines.put(o, "id", id);
            name(name);
            look(look);
            for (String v : values) places.add(new Place(v));
        }

        String id() {
            return Lines.text(o, "id", 40);
        }

        String name() {
            return Lines.text(o, "name", NAME);
        }

        void name(String s) {
            s = s == null ? "" : s.replace('\n', ' ').trim();
            Lines.put(o, "name", s.length() > NAME ? s.substring(0, NAME).trim() : s);
        }

        /** The name of its look, "" = the one it comes with. */
        String look() {
            return Lines.text(o, "look", 20);
        }

        void look(String s) {
            Lines.put(o, "look", s);
        }

        /** The launcher's own arrangement it has, or "track" and "warm" for the two that have no places; "" = a page of 1 to 8 places. See GaugeFace. */
        String set() {
            return Lines.text(o, "set", 20);
        }

        void set(String s) {
            Lines.put(o, "set", s);
        }

        /** One of the launcher's own pages that the owner has taken away: gone from the list, but not from the settings, or it would be back with the next update. */
        boolean hidden() {
            return o.optBoolean("hidden");
        }

        void hidden(boolean on) {
            Lines.put(o, "hidden", on ? Boolean.TRUE : null);
        }

        boolean touched() {
            return o.optBoolean("touched");
        }

        /** The owner has changed something on it. */
        void touch() {
            Lines.put(o, "touched", Boolean.TRUE);
        }

        private JSONObject json() {
            JSONArray a = new JSONArray();
            for (Place p : places) a.put(p.o);
            Lines.put(o, "places", a);
            return o;
        }
    }

    /** pages, and between them the lines nobody can read */
    private final ArrayList<Object> all = new ArrayList<Object>();

    GaugePages(String saved) {
        List<String> ids = new ArrayList<String>();
        for (Object l : Lines.read(saved)) {
            Page p = l instanceof JSONObject ? new Page((JSONObject) l) : null;
            // without a name of its own, or with somebody else's, it is no page of ours; it stays where it is
            if (p == null || p.id().isEmpty() || ids.contains(p.id())) all.add(l);
            else {
                ids.add(p.id());
                all.add(p);
            }
        }
    }

    String save() {
        ArrayList<Object> l = new ArrayList<Object>();
        for (Object x : all) l.add(x instanceof Page ? ((Page) x).json() : x);
        return Lines.write(l);
    }

    /** The ones to show, in his order. */
    List<Page> pages() {
        List<Page> l = new ArrayList<Page>();
        for (Object x : all) if (x instanceof Page && !((Page) x).hidden()) l.add((Page) x);
        return l;
    }

    /** Also one that is hidden; null when there is none. */
    Page find(String id) {
        for (Object x : all) if (x instanceof Page && ((Page) x).id().equals(id)) return (Page) x;
        return null;
    }

    /** A new page at the end, or null when there are as many as there can be. */
    Page add(String name, String look, String... values) {
        if (pages().size() >= MOST_PAGES) return null;
        int n = 1;
        while (find("own" + n) != null) n++;
        Page p = new Page("own" + n, name, look, values);
        p.touch();
        all.add(p);
        return p;
    }

    /** A name nobody has yet: "Daily 2". */
    private String free(String name, int longest) {
        for (int n = 2; ; n++) {
            String end = " " + n, t = name.replaceAll(" \\d+$", "");
            if (t.length() + end.length() > longest) t = t.substring(0, longest - end.length()).trim();
            boolean used = false;
            for (Page p : pages()) used |= p.name().equalsIgnoreCase(t + end);
            if (!used) return t + end;
        }
    }

    /** The same page once more, right after it, or null when there are as many as there can be. */
    Page twin(Page of) {
        Page made = add("", "");
        if (made == null) return null;
        Page p = copy(of);
        Lines.put(p.o, "id", made.id());
        // the page of 2.2.0 does not say how it is laid out: that hangs on its name, and the copy has another one
        p.set(GaugeFace.set(of));
        p.name(free(of.name(), LETTERS));
        p.hidden(false);
        p.touch();
        all.remove(made);
        all.add(all.indexOf(of) + 1, p);
        return p;
    }

    /** An empty page with four places, "Page 8". */
    Page fresh() {
        int n = pages().size();
        String name;
        boolean used;
        do {
            name = "Page " + ++n;
            used = false;
            for (Page p : pages()) used |= p.name().equalsIgnoreCase(name);
        } while (used);
        return add(name, "main", "", "", "", "");
    }

    /** One like the launcher's own. When that one was taken away, it comes back. */
    Page from(Page ready) {
        Page have = find(ready.id());
        if (have != null && !have.hidden()) {
            Page p = twin(have);
            if (p == null) return null;
            // as it comes, not as he has changed the other one
            Page q = copy(ready);
            Lines.put(q.o, "id", p.id());
            q.name(p.name());
            q.touch();
            all.set(all.indexOf(p), q);
            return q;
        }
        if (have != null) all.remove(have);
        Page p = copy(ready);
        all.add(p);
        return p;
    }

    /** Away with it. One of the launcher's own only hides: back() gets it again. */
    void remove(Page p) {
        if (p.id().startsWith("own") || p.id().equals(MINE)) all.remove(p);
        else p.hidden(true);
    }

    /** It goes to this place in the list of those that show. */
    void move(Page p, int to) {
        List<Page> l = pages();
        if (!l.remove(p)) return;
        l.add(Math.max(0, Math.min(l.size(), to)), p);
        // the hidden ones and the unreadable lines keep their places
        int n = 0;
        for (int i = 0; i < all.size(); i++) if (all.get(i) instanceof Page && !((Page) all.get(i)).hidden()) all.set(i, l.get(n++));
    }

    /**
     * The pages this version comes with. A new one goes to the end; one the owner has never touched becomes the new version's; one he
     * has changed, moved away or put somewhere else stays as he has it.
     */
    void readyMade(List<Page> l) {
        for (Page p : l) {
            Page have = find(p.id());
            if (have == null) all.add(copy(p));
            else if (!have.touched()) {
                Page now = copy(p);
                now.hidden(have.hidden());
                all.set(all.indexOf(have), now);
            }
        }
    }

    /** "Back to normal" for one of the launcher's own pages: as it comes, in the place it has now. */
    void back(Page ready) {
        Page have = find(ready.id());
        if (have == null) all.add(copy(ready));
        else all.set(all.indexOf(have), copy(ready));
    }

    private static Page copy(Page p) {
        ArrayList<Object> l = Lines.read(Lines.write(Arrays.asList(p.json())));
        return new Page((JSONObject) l.get(0));
    }

    // ---------- the older launcher's one page ----------

    private static String was(Map<String, ?> have) {
        Object p = have.get(MyGauges.PICKS), n = have.get(MyGauges.COUNT);
        if (!(p instanceof String) && !(n instanceof Integer)) return null;
        return (p instanceof String ? p : "") + "|" + MyGauges.count(n instanceof Integer ? (Integer) n : 0);
    }

    /**
     * 2.2.0 had one page, in two settings of its own. It becomes a page here, once. When those two are others than they were the last
     * time, somebody went back to 2.2.0 and changed the page there: the places that are different now are taken over, all else stays.
     */
    static void fromOld(Map<String, ?> have, Map<String, Object> to) {
        String now = was(have);
        Object seen = have.get(OLD), saved = have.get(KEY);
        if (now == null || now.equals(seen)) return;
        int cut = now.lastIndexOf('|'), count = Integer.parseInt(now.substring(cut + 1));
        MyGauges.What[] picks = MyGauges.picks(now.substring(0, cut));
        GaugePages g = new GaugePages(saved instanceof String ? (String) saved : "");
        Page p = g.find(MINE);
        if (p == null) {
            p = new Page(MINE, "My gauges", "");
            p.touch();
            g.all.add(p);
            for (int i = 0; i < count; i++) p.places.add(new Place(picks[i].id));
        } else {
            String s = seen instanceof String ? (String) seen : "|0";
            int c = Math.max(0, s.lastIndexOf('|'));
            MyGauges.What[] before = MyGauges.picks(s.substring(0, c));
            boolean other = !s.endsWith("|" + count);
            for (int i = 0; i < count; i++) {
                if (i < p.places.size()) {
                    if (picks[i] != before[i]) p.places.get(i).value(picks[i].id);
                } else if (other || picks[i] != before[i]) {
                    // it stays the fourth one, also when the page has only one now
                    while (p.places.size() < i) p.places.add(new Place(""));
                    p.places.add(new Place(picks[i].id));
                }
            }
            // it was made smaller there
            if (other) while (p.places.size() > count) p.places.remove(p.places.size() - 1);
            p.hidden(false);
        }
        to.put(KEY, g.save());
        to.put(OLD, now);
    }

    /**
     * What has to be written down for these pages, with the settings as they are: the older launcher's two settings too, as far as it
     * can show the page. It always remembers six, also those that don't show with four gauges.
     */
    Map<String, Object> changes(Map<String, ?> have) {
        java.util.LinkedHashMap<String, Object> to = new java.util.LinkedHashMap<String, Object>();
        to.put(KEY, save());
        Page p = find(MINE);
        if (p == null) return to;
        Object old = have.get(MyGauges.PICKS);
        String[] six = old instanceof String ? ((String) old).split(",", -1) : new String[0];
        StringBuilder b = new StringBuilder();
        for (int i = 0; i < MyGauges.MOST && i < Math.max(six.length, p.places.size()); i++) b.append(i == 0 ? "" : ",").append(i < p.places.size() ? p.places.get(i).value() : six[i]);
        int count = p.places.size() <= 4 ? 4 : 6;
        to.put(MyGauges.PICKS, b.toString());
        to.put(MyGauges.COUNT, count);
        to.put(OLD, b + "|" + count);
        return to;
    }
}
