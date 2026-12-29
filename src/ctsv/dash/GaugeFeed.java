package ctsv.dash;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * The numbers for the gauges. What the car says by itself comes from Car; the rest is asked for, and only while a page that shows it
 * is on the glass: show() begins, stop() ends it. What does not come is not a number, never 0. Main thread only.
 */
final class GaugeFeed {
    /** how often a value is asked for, in ms: a temperature moves slowly. 0 = as fast as it goes */
    static final int SLOW = 1000, QUICK = 200, NEEDLE = 100, FAST = 0;
    /** so long a number stays without a new one, in ms. Near the shift point only the rpm, the oil pressure and the coolant come, for up to four seconds (Lane) */
    private static final int STAYS = 1500, STAYS_TRACK = 5000, STAYS_FAST = 500;

    /** What came last for one value. */
    private static final class Got {
        double v = Double.NaN;
        int[] data;
        /** what it was made with: the wideband keeps its name also on another input */
        Book.Value of;
        long at;
        /** why there is none, in words, null = nothing is known against it */
        String why;
        int every;
        /** asked for only because the car has not said it */
        boolean lacks;
    }

    /** for values that come as fast as they go: called for each one, not only with the next picture */
    interface Fast {
        void came(GaugeValue v, double x, long at);
    }

    private final Map<String, Got> got = new HashMap<String, Got>();
    private final Map<String, List<GaugeValue>> by = new HashMap<String, List<GaugeValue>>();
    private final List<Asks.Sub> subs = new ArrayList<Asks.Sub>();
    Fast fast;
    private boolean track;

    private final Asks.Heard heard = new Asks.Heard() {
        @Override
        public void answer(String ask, int[] data, long at) {
            List<GaugeValue> l = by.get(ask);
            if (l == null) return;
            for (int i = 0; i < l.size(); i++) {
                GaugeValue v = l.get(i);
                Got g = got.get(v.id);
                if (g == null) continue;
                // a wideband whose wire is dead reads 0 volts, and for some gauges that would be a very rich engine
                g.v = v.id.equals(Book.WIDEBAND) && WidebandSet.dead(Wideband.volts(v.ask, data)) || Reads.early(v.book, data) ? Double.NaN : v.book.number(data);
                g.data = data;
                g.at = at;
                g.why = null;
                if (fast != null && g.every <= NEEDLE) fast.came(v, g.v, at);
            }
        }

        @Override
        public void no(String ask, String why) {
            List<GaugeValue> l = by.get(ask);
            if (l == null) return;
            for (int i = 0; i < l.size(); i++) {
                Got g = got.get(l.get(i).id);
                if (g == null) continue;
                g.v = Double.NaN;
                g.data = null;
                g.why = why;
                // the shift light does not go on with what it had
                if (fast != null && g.every <= NEEDLE) fast.came(l.get(i), Double.NaN, android.os.SystemClock.elapsedRealtime());
            }
        }
    };

    static int every(GaugeValue v) {
        return v.id.equals(GaugeValue.RPM) ? NEEDLE : v.unit.equals("°F") || v.kind == Book.Kind.BAR && v.unit.equals("%") && !v.group.startsWith("Air") || v.kind == Book.Kind.WORD ? SLOW : QUICK;
    }

    /**
     * These are on the glass now. track: the rpm as fast as it goes, and the oil pressure and the coolant are asked for as well, because
     * there a second is long, and near the shift point the cable stays with the engine.
     */
    void show(Collection<GaugeValue> l, boolean track) {
        // what is still there keeps its reading until the next one comes
        Map<String, Got> before = new HashMap<String, Got>(got);
        stop();
        Map<Integer, List<String>> asks = new HashMap<Integer, List<String>>();
        // the engine of 2004 and 2005 is on the body network, where the car is heard all the time: it says its coolant by itself
        boolean older = Tech2.year() < 2006;
        for (GaugeValue v : l) {
            if (v == null || v.ask == null || got.containsKey(v.id)) continue;
            boolean rpm = v.id.equals(GaugeValue.RPM);
            // the cable goes over to the engine about nine times a second: what it is asked there takes time from the engine speed
            if (alone(v) && !rpm && !(track && (v.id.equals(GaugeValue.OIL) || v.id.equals(GaugeValue.COOLANT) && !older))) {
                byItself.add(v);
                continue;
            }
            Got g = put(v, track && rpm ? FAST : every(v), before);
            // the older engine is on the body network, ten answers a second for all of them: there the engine speed gets what it can
            if (track && !rpm && older) g.every = Math.max(g.every, SLOW);
            boolean asked = false;
            for (List<String> a : asks.values()) asked |= a.contains(v.ask);
            if (asked) continue;
            if (!asks.containsKey(g.every)) asks.put(g.every, new ArrayList<String>());
            asks.get(g.every).add(v.ask);
        }
        if (Car.demoNow()) return;
        this.track = track;
        // only Track says so, see stop(): another page that asks for a coolant has nothing to do with the light
        if (track) ctsv.dash.Fast.shift(ShiftLight.at);
        for (Map.Entry<Integer, List<String>> e : asks.entrySet()) {
            List<String> all = e.getValue();
            if (track && older && e.getKey() == SLOW) slow = all.toArray(new String[0]);
            // two in a row are a long wait for the engine speed: the second one half a second after the first
            if (track && older && e.getKey() == SLOW && all.size() > 1) {
                turn = all.subList(1, all.size()).toArray(new String[0]);
                h.postDelayed(later, SLOW / 2);
                all = all.subList(0, 1);
            }
            Asks.Sub s = Asks.watch(all.toArray(new String[0]), e.getKey(), heard);
            subs.add(s);
            if (e.getKey() == SLOW) first = s;
        }
        unsaid(before);
    }

    /** A place for what comes for it. before: what is still there keeps its reading */
    private Got put(GaugeValue v, int every, Map<String, Got> before) {
        Got g = new Got(), b = before.get(v.id);
        g.every = every;
        g.of = v.book;
        if (b != null && (b.of == v.book || !v.id.equals(Book.WIDEBAND))) {
            g.v = b.v;
            g.data = b.data;
            g.at = b.at;
            g.why = b.why;
        }
        got.put(v.id, g);
        List<GaugeValue> same = by.get(v.ask);
        if (same == null) by.put(v.ask, same = new ArrayList<GaugeValue>());
        if (!same.contains(v)) same.add(v);
        return g;
    }

    /** on the glass, and the car says them by itself; and for those of them it has not said: the question */
    private final List<GaugeValue> byItself = new ArrayList<GaugeValue>();
    private final Map<String, Asks.Sub> unsaid = new HashMap<String, Asks.Sub>();

    /**
     * Once a second. Some things the car says when the key is turned on, and then only when they change: the temperature of the
     * transmission minutes later, with the engine off never. A launcher that began to listen after that, or was with the engine in just
     * that moment, asks for them, as the Tech 2 page does, until the car says them.
     */
    void unsaid() {
        unsaid(got);
    }

    private void unsaid(Map<String, Got> before) {
        // near the shift point the older engine is asked for its speed only, see near()
        if (Car.demoNow() || quiet()) return;
        for (int i = 0; i < byItself.size(); i++) {
            GaugeValue v = byItself.get(i);
            Asks.Sub s = unsaid.get(v.id);
            boolean lacks = Double.isNaN(car(v.id));
            if (lacks == (s != null)) continue;
            if (lacks) {
                put(v, SLOW, before).lacks = true;
                unsaid.put(v.id, Asks.watch(new String[]{v.ask}, SLOW, heard));
            } else {
                s.stop();
                unsaid.remove(v.id);
            }
        }
    }

    private final android.os.Handler h = new android.os.Handler(android.os.Looper.getMainLooper());
    private String[] turn = {};
    private final Runnable later = new Runnable() {
        @Override
        public void run() {
            subs.add(second = Asks.watch(turn, SLOW, heard));
        }
    };

    /** what the older engine is asked for besides its speed, in two turns */
    private String[] slow = {};
    private Asks.Sub first, second;
    private long quietAt = -10000, quietUntil;
    private static final long QUIET_MS = 4000, TALK_MS = 1000;

    /**
     * The older engine gives ten answers a second for everything together. Near the shift point, and climbing, all of them are for its
     * speed: the page asks for nothing else, for four seconds at most, as with the cable on the engine of 2006 (Lane). Its oil pressure
     * the car says by itself all the while.
     */
    void near(boolean is, long now) {
        if (slow.length == 0) return;
        boolean quiet = quiet();
        if (!quiet && is && now >= quietUntil) {
            h.removeCallbacks(later);
            for (Asks.Sub s : new Asks.Sub[]{first, second}) if (s != null) {
                s.stop();
                subs.remove(s);
            }
            for (Asks.Sub s : unsaid.values()) s.stop();
            unsaid.clear();
            first = second = null;
            quietAt = now;
            // also when no engine speed comes any more that would end it
            h.postDelayed(talk, QUIET_MS);
        } else if (quiet && (!is || now - quietAt >= QUIET_MS)) {
            h.removeCallbacks(talk);
            quietAt = -10000;
            quietUntil = now + TALK_MS;
            subs.add(first = Asks.watch(slow, SLOW, heard));
            unsaid(got);
        }
    }

    private boolean quiet() {
        return first == null && second == null && quietAt >= 0;
    }

    private final Runnable talk = new Runnable() {
        @Override
        public void run() {
            near(false, android.os.SystemClock.elapsedRealtime());
        }
    };

    /** Nobody looks any more: nothing is asked from here on. */
    void stop() {
        h.removeCallbacks(talk);
        h.removeCallbacks(later);
        slow = new String[0];
        first = second = null;
        quietAt = -10000;
        for (Asks.Sub s : subs) s.stop();
        subs.clear();
        for (Asks.Sub s : unsaid.values()) s.stop();
        unsaid.clear();
        byItself.clear();
        if (track) ctsv.dash.Fast.shift(0);
        track = false;
        by.clear();
        got.clear();
    }

    boolean asking() {
        return !subs.isEmpty() || !unsaid.isEmpty();
    }

    /** The car says it without being asked. */
    static boolean alone(GaugeValue v) {
        return v.id.indexOf('.') < 0;
    }

    private static long pastAt;

    /**
     * The car has said its engine speed, whatever is on the glass, also another app: the lowest and the highest since the start go on, and a
     * drive with the music in front is not taken for a new one. From the car's own words, so nothing runs for it while the car is silent. Main thread.
     */
    static void past(double rpm, long now) {
        if (Car.demoNow()) return;
        GaugePast.engine(rpm, false, now);
        if (now - pastAt < 1000L && now >= pastAt) return;
        pastAt = now;
        CarLink.fill();
        for (String id : ALONE) GaugePast.of(id).heard(car(id), now);
    }

    /** what the car says without being asked, as in car() */
    private static final String[] ALONE = {"oil", "cool", "intake", "batt", "side", "rpm", "speed", "fuel", "range", "outside", "life", "trans"};

    /** The reading now, not a number while nobody knows it. now: elapsedRealtime */
    double now(GaugeValue v, long now) {
        if (v == null) return Double.NaN;
        if (Car.demoNow()) return GaugeDemo.now(v);
        Got g = got.get(v.id);
        double said = alone(v) ? car(v.id) : Double.NaN;
        // what was asked for only because the car had not said it is older than the car's own word
        if (g != null && g.lacks && !Double.isNaN(said)) return said;
        return g != null && !Double.isNaN(g.v) && now - g.at < stays(v, g) ? g.v : said;
    }

    /** How long an answer counts. What the car says by itself as well is only better than that as long as it is fresh. */
    private long stays(GaugeValue v, Got g) {
        return g.every == FAST ? STAYS_FAST : alone(v) && !g.lacks ? STAYS : Math.max(track ? STAYS_TRACK : STAYS, 3L * g.every);
    }

    /** Why there is no reading of this one, in words, or null: there is one, or nobody has said anything about it yet. */
    String why(GaugeValue v, long now) {
        Got g = v == null || Car.demoNow() ? null : got.get(v.id);
        return g == null || !Double.isNaN(now(v, now)) ? null : g.why;
    }

    /** This car does not have it: nobody has to wait for it. */
    boolean never(GaugeValue v) {
        return AskList.never(why(v, android.os.SystemClock.elapsedRealtime()));
    }

    /** The volts of the owner's wideband gauge, not a number while they do not come. */
    double volts(GaugeValue v, long now) {
        if (v == null) return Double.NaN;
        if (Car.demoNow()) return GaugeDemo.volts;
        Got g = got.get(v.id);
        return g == null || g.data == null || now - g.at >= 1500 ? Double.NaN : Wideband.volts(v.ask, g.data);
    }

    static double car(String id) {
        switch (id) {
            case "oil":
                return Car.oilPsi;
            case "cool":
                return Car.coolantF;
            case "intake":
                return Car.intakeF;
            case "batt":
                return Car.batteryV;
            case "side":
                return Car.lateralG;
            case "rpm":
                return Car.rpm;
            case "speed":
                return Car.speed;
            case "fuel":
                return Car.fuelPct;
            case "range":
                return Car.rangeMi;
            case "outside":
                return Car.outsideF;
            case "life":
                return Car.oilLife;
            case "trans":
                return Car.transF;
            default:
                return Double.NaN;
        }
    }
}
