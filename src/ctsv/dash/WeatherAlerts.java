package ctsv.dash;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.text.ParseException;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * The National Weather Service's warnings out of its answer, how serious each one is, and which ones the driver has seen. How serious is
 * what the Weather Service itself says in every warning (severity, then urgency, then certainty); nothing about that is made up here.
 * No Android in here, so the tests can play it.
 */
final class WeatherAlerts {
    static final int OFF = 0, SERIOUS = 1, ALL = 2;

    private static final int MOST = 60, LONGEST = 6000, MOST_SEEN = 60, KEY = 300;
    private static final long DAY = 24 * 3600 * 1000L, FAR = 29 * DAY;
    private static final String[] SEVERITY = {"Extreme", "Severe", "Moderate", "Minor"}, URGENCY = {"Immediate", "Expected", "Future"}, CERTAINTY = {"Observed", "Likely", "Possible"};

    static final class Alert {
        /** what stays the same through all updates of one warning */
        String key;
        /** its own number, and those of the ones it takes the place of */
        final List<String> ids = new ArrayList<String>();
        String event, headline, area, text, advice, from;
        /** by the Weather Service's clock; 0 = it doesn't say */
        long until, sent;
        /** its outline on the map: latitude and longitude in turns, null = it is for whole counties */
        double[] shape;
        /** the smaller the more serious */
        int rank;

        /** Extreme or severe, and now or soon, in the Weather Service's own words: red. A watch for later, and an advisory, is amber. */
        boolean serious() {
            return WeatherAlerts.serious(rank);
        }

        /** Is this place inside of its outline? Without one it was asked for by the place, so it is. */
        boolean inside(double lat, double lng) {
            if (shape == null) return true;
            boolean in = false;
            for (int i = 0, k = shape.length - 2; i < shape.length; k = i, i += 2) {
                if (shape[i] > lat != shape[k] > lat && lng < (shape[k + 1] - shape[i + 1]) * (lat - shape[i]) / (shape[k] - shape[i]) + shape[i + 1]) in = !in;
            }
            return in;
        }

        /** Miles to its nearest corner or edge, 0 inside of it. */
        double away(double lat, double lng) {
            if (inside(lat, lng)) return 0;
            double best = Double.MAX_VALUE, k = Math.cos(Math.toRadians(lat));
            for (int i = 0; i + 3 < shape.length; i += 2) {
                // in degrees of latitude, with the car at 0, 0
                double ax = (shape[i + 1] - lng) * k, ay = shape[i] - lat, dx = (shape[i + 3] - lng) * k - ax, dy = shape[i + 2] - lat - ay, n = dx * dx + dy * dy;
                double t = n == 0 ? 0 : Math.max(0, Math.min(1, -(ax * dx + ay * dy) / n));
                best = Math.min(best, Math.hypot(ax + t * dx, ay + t * dy));
            }
            return best * 69.09;
        }

        /** The words for a page with little room: what it is and what to do, the Weather Service's own. */
        String brief() {
            String s = after("* WHAT..."), h = after("HAZARD...");
            if (s.isEmpty() && !h.isEmpty()) {
                String first = text.indexOf("\n\n") > 0 ? text.substring(0, text.indexOf("\n\n")) : text;
                s = h + " " + first;
            }
            if (s.isEmpty()) s = text;
            return advice.isEmpty() ? s : s + "\n" + advice;
        }

        private String after(String word) {
            int i = text.indexOf(word), e = i < 0 ? -1 : text.indexOf('\n', i);
            return i < 0 ? "" : text.substring(i + word.length(), e < 0 ? text.length() : e).trim();
        }
    }

    private static boolean serious(int rank) {
        return rank < 200 && rank % 100 < 20;
    }

    // ---------- reading ----------

    private static String text(JSONObject o, String name) {
        // Android says "null" for a null
        Object v = o.opt(name);
        String s = v instanceof String ? ((String) v).trim() : "";
        return s.length() > LONGEST ? s.substring(0, LONGEST) : s;
    }

    /** "2026-12-26T07:00:00-05:00"; 0 when it is none */
    static long time(String s) {
        if (s == null || s.isEmpty()) return 0;
        for (String form : new String[]{"yyyy-MM-dd'T'HH:mm:ssXXX", "yyyy-MM-dd'T'HH:mm:ss.SSSXXX"}) {
            try {
                return new SimpleDateFormat(form, Locale.US).parse(s).getTime();
            } catch (ParseException e) {
                continue;
            }
        }
        return 0;
    }

    private static int at(String[] l, String s) {
        for (int i = 0; i < l.length; i++) if (l[i].equals(s)) return i;
        return l.length;
    }

    /** Its lines are broken for a teletype. A paragraph is one line here, and what stands in a list stays in one. */
    static String flow(String s) {
        StringBuilder b = new StringBuilder();
        for (String p : s.replace("\r", "").split("\n[ \t]*\n")) {
            StringBuilder q = new StringBuilder();
            for (String l : p.split("\n")) {
                l = l.trim();
                if (l.isEmpty()) continue;
                q.append(q.length() == 0 ? "" : l.startsWith("- ") || l.startsWith("* ") ? "\n" : " ").append(l);
            }
            if (q.length() > 0) b.append(b.length() == 0 ? "" : "\n\n").append(q);
        }
        return b.toString();
    }

    /** "/O.EXT.KGYX.FL.W.0021.000000T0000Z-261226T1200Z/": who, what and which number. The word in front says what has changed. */
    private static String event(JSONObject p) {
        JSONObject more = p.optJSONObject("parameters");
        JSONArray l = more == null ? null : more.optJSONArray("VTEC");
        for (int i = 0; l != null && i < l.length(); i++) {
            String[] v = l.optString(i).replace("/", "").split("\\.");
            // several in one: those that end with it are not what it is about
            if (v.length >= 6 && !v[1].equals("CAN") && !v[1].equals("EXP") && !v[1].equals("UPG")) return v[2] + "." + v[3] + "." + v[4] + "." + v[5];
        }
        return "";
    }

    /** The first ring of a polygon: [[lng, lat], ...]. The ones around a tornado are a box with a few corners. */
    private static double[] shape(JSONObject g) {
        JSONArray rings = g == null || !"Polygon".equals(g.opt("type")) ? null : g.optJSONArray("coordinates"), ring = rings == null ? null : (JSONArray) (rings.opt(0) instanceof JSONArray ? rings.opt(0) : null);
        if (ring == null || ring.length() < 4 || ring.length() > 500) return null;
        double[] s = new double[ring.length() * 2];
        for (int i = 0; i < ring.length(); i++) {
            JSONArray p = ring.opt(i) instanceof JSONArray ? (JSONArray) ring.opt(i) : null;
            if (p == null || !(p.opt(0) instanceof Number) || !(p.opt(1) instanceof Number)) return null;
            s[2 * i] = ((Number) p.opt(1)).doubleValue();
            s[2 * i + 1] = ((Number) p.opt(0)).doubleValue();
        }
        return s;
    }

    /** All that count now, the most serious first. An answer that is none of theirs is an error: "no warnings" has to be said. */
    static List<Alert> read(String json, long now) throws JSONException {
        JSONArray l = Lines.object(json).optJSONArray("features");
        if (l == null) throw new JSONException("no list");
        // a list in which nothing can be read does not say that there are no warnings
        boolean any = l.length() == 0;
        List<Alert> out = new ArrayList<Alert>();
        Map<String, Alert> by = new LinkedHashMap<String, Alert>();
        for (int i = 0; i < l.length() && out.size() < MOST; i++) {
            JSONObject f = l.optJSONObject(i), p = f == null ? null : f.optJSONObject("properties");
            if (p == null || text(p, "status").isEmpty() || text(p, "event").isEmpty() || text(p, "id").isEmpty()) continue;
            any = true;
            // a test, a cancellation, and what is over
            if (!text(p, "status").equals("Actual") || text(p, "messageType").equals("Cancel") || text(p, "urgency").equals("Past")) continue;
            Alert a = new Alert();
            a.event = text(p, "event");
            String id = text(p, "id");
            a.until = time(text(p, "ends"));
            if (a.until == 0) a.until = time(text(p, "expires"));
            if (a.until != 0 && a.until <= now) continue;
            a.sent = time(text(p, "sent"));
            a.shape = shape(f.optJSONObject("geometry"));
            a.ids.add(id);
            JSONArray r = p.optJSONArray("references");
            for (int k = 0; r != null && k < r.length() && k < 40; k++) {
                JSONObject o = r.optJSONObject(k);
                if (o != null && !text(o, "identifier").isEmpty()) a.ids.add(text(o, "identifier"));
            }
            a.key = event(p);
            if (a.key.isEmpty()) a.key = id.length() > KEY ? id.substring(0, KEY) : id;
            JSONObject more = p.optJSONObject("parameters");
            JSONArray h = more == null ? null : more.optJSONArray("NWSheadline");
            a.headline = h != null && h.length() > 0 ? h.optString(0) : text(p, "headline");
            a.area = text(p, "areaDesc");
            a.text = flow(text(p, "description"));
            a.advice = flow(text(p, "instruction"));
            a.from = text(p, "senderName");
            a.rank = at(SEVERITY, text(p, "severity")) * 100 + at(URGENCY, text(p, "urgency")) * 10 + at(CERTAINTY, text(p, "certainty"));
            // the same one for two areas next to each other
            Alert had = by.get(a.key);
            if (had != null) {
                had.ids.addAll(a.ids);
                had.rank = Math.min(had.rank, a.rank);
                had.until = had.until == 0 || a.until == 0 ? 0 : Math.max(had.until, a.until);
                continue;
            }
            by.put(a.key, a);
            out.add(a);
        }
        if (!any) throw new JSONException("nothing in it can be read");
        Collections.sort(out, new Comparator<Alert>() {
            @Override
            public int compare(Alert a, Alert b) {
                int c = Integer.compare(a.rank, b.rank);
                // of two alike the one that ends sooner is closer; without an end last
                return c != 0 ? c : Long.compare(a.until == 0 ? Long.MAX_VALUE : a.until, b.until == 0 ? Long.MAX_VALUE : b.until);
            }
        });
        return out;
    }

    // ---------- what the driver has seen ----------

    /** told: it has rung once. away: he has dismissed it. Kept over a start of the radio, until the warning is long over. */
    private final Map<String, JSONObject> seen = new LinkedHashMap<String, JSONObject>();

    WeatherAlerts(String saved) {
        for (Object o : Lines.read(saved)) {
            String k = o instanceof JSONObject ? Lines.text((JSONObject) o, "key", KEY) : "";
            if (!k.isEmpty()) seen.put(k, (JSONObject) o);
        }
    }

    /** now 0 = nobody knows the time: then all of them stay. */
    String save(long now) {
        if (now > 0) for (String k : new ArrayList<String>(seen.keySet())) {
            double u = Lines.number(seen.get(k), "until");
            // a clock that was wrong must not make them stay for years
            if (!(u > now - DAY && u < now + 30 * DAY)) seen.remove(k);
        }
        while (seen.size() > MOST_SEEN) seen.remove(seen.keySet().iterator().next());
        return Lines.write(new ArrayList<JSONObject>(seen.values()));
    }

    private JSONObject known(Alert a) {
        JSONObject o = seen.get(a.key);
        for (int i = 0; o == null && i < a.ids.size(); i++) o = seen.get(a.ids.get(i));
        // it has become more serious than what he has seen, or what was for later is now: that is news
        return o != null && (a.rank / 100 < o.optInt("rank", 0) / 100 || a.serious() && !serious(o.optInt("rank", 0))) ? null : o;
    }

    boolean dismissed(Alert a) {
        JSONObject o = known(a);
        return o != null && o.optBoolean("away");
    }

    /** Has it rung already? */
    boolean told(Alert a) {
        return known(a) != null;
    }

    void tell(Alert a, boolean away, long now) {
        JSONObject o = new JSONObject();
        Lines.put(o, "key", a.key);
        Lines.put(o, "rank", a.rank);
        // what has no end is forgotten after a day; and none is kept for years, see save()
        Lines.put(o, "until", a.until == 0 ? now + DAY : Math.min(a.until, now + FAR));
        Lines.put(o, "away", away ? Boolean.TRUE : null);
        seen.put(a.key, o);
    }

    /** It is still there, perhaps longer than they said first: what is known about it stays as long as the warning itself. */
    void still(Alert a, long now) {
        JSONObject o = known(a);
        if (o == null) return;
        double until = Lines.number(o, "until");
        // without an end not each time: it would be written down every five minutes
        if (a.until == 0 ? until > now + DAY / 2 : (until == a.until || a.until > now + FAR && until > now + FAR - DAY) && a.key.equals(o.opt("key"))) return;
        int rank = Math.min(a.rank, o.optInt("rank", a.rank));
        seen.remove(Lines.text(o, "key", KEY));
        tell(a, o.optBoolean("away"), now);
        Lines.put(seen.get(a.key), "rank", rank);
    }

    /** Is this one of those he wants to see at all? */
    static boolean wanted(Alert a, int choice) {
        return choice == ALL || (choice == SERIOUS && a.serious());
    }
}
