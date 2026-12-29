package ctsv.dash;

import android.content.SharedPreferences;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.Executor;

/**
 * The weather where the car is, from the National Weather Service (api.weather.gov: free, no account, the United States only): its
 * warnings, the weather now and in the next hours, and the radar around the car.
 *
 * What leaves the radio: the place, rounded to two decimals (about a kilometer), while the warnings are not switched off, the weather
 * page is open or the radar is kept fresh. Otherwise nothing is asked, and the place is not even remembered. It is never kept or logged.
 * The Census Bureau, which has the roads that lie under the radar, is only asked for a piece of the map, 430 miles wide or, closer in, 100.
 * Those pieces are kept as files.
 *
 * What it costs: the warnings are asked every five minutes, a few hundred bytes each time. Nothing else at the start. Once he has opened
 * the weather page the newest radar picture is kept fresh in the background, every five minutes, so that it is there when he looks again:
 * until the key goes off, or for half an hour. All the rest only while the page is open. Then two things at a time at most, and when
 * something fails it waits longer and longer. What has come stays until it is too old.
 *
 * The radio's clock may be wrong. So the time that counts is the Weather Service's own, which comes with every answer. Main thread; the
 * fetching itself happens on another one.
 */
final class Weather {
    private Weather() {
    }

    /** the settings */
    static final String ALERTS = "weatherAlerts", SEEN = "weatherSeen", ZOOM = "radarZoom";

    private static final String API = "https://api.weather.gov/";
    private static final long MINUTE = 60000L, HOUR = 60 * MINUTE;
    private static final long LOOK_MS = 15000L, ALERTS_MS = 5 * MINUTE, HOURS_MS = HOUR, NOW_MS = 15 * MINUTE, RADAR_MS = 5 * MINUTE, OUTSIDE_MS = HOUR, UNDER_MS = 10 * MINUTE;
    /** so long the radar is kept fresh after the page was left; and so long something may take before it is said */
    private static final long KEEP_MS = 30 * MINUTE, SIGN_MS = 2000L;
    private static final long[] AGAIN_MS = {30000L, MINUTE, 2 * MINUTE, 5 * MINUTE};
    /** warnings without a fresh word about them: so long they still count when they have no end of their own */
    private static final long STALE_MS = HOUR;
    private static final long OLD_READING_MS = 2 * HOUR, OLD_RAIN_MS = 20 * MINUTE;
    private static final double NEW_PLACE = 10, NEW_ALERTS = 5, OUTSIDE_MILES = 25, BEHIND_MILES = 15;
    static final int HOURS = 12;

    // ---------- the way to the internet ----------

    static final class Answer {
        final int code;
        final byte[] body;
        /** the server's own clock, 0 = it did not say */
        final long date;

        Answer(int code, byte[] body, long date) {
            this.code = code;
            this.body = body;
            this.date = date;
        }

        String text() {
            return new String(body, java.nio.charset.StandardCharsets.UTF_8);
        }
    }

    interface Web {
        Answer get(String url, int most) throws IOException;
    }

    /** the tests have their own */
    static Web web = new Web() {
        @Override
        public Answer get(String url, int most) throws IOException {
            return Download.ask(url, most);
        }
    };
    /** what fetches: two at a time. And what reads files and unpacks pictures: that never waits for an answer. Their threads end when there is nothing to do */
    static Executor worker = threads(2), quick = threads(1);
    /** the roads that are on the radio, null = none are kept */
    static MapFiles files;

    private static Executor threads(int n) {
        final java.util.concurrent.ThreadFactory f = java.util.concurrent.Executors.defaultThreadFactory();
        java.util.concurrent.ThreadPoolExecutor e = new java.util.concurrent.ThreadPoolExecutor(n, n, 20, java.util.concurrent.TimeUnit.SECONDS, new java.util.concurrent.LinkedBlockingQueue<Runnable>(),
                new java.util.concurrent.ThreadFactory() {
                    @Override
                    public Thread newThread(Runnable r) {
                        Thread t = f.newThread(r);
                        // the music and the screen go first
                        t.setPriority(Thread.NORM_PRIORITY - 1);
                        return t;
                    }
                });
        e.allowCoreThreadTimeOut(true);
        return e;
    }

    // ---------- what the screens read ----------

    /** The weather at one time. NaN and "" = not known. */
    static final class Hour {
        /** by the Weather Service's clock */
        long at;
        double tempF = Double.NaN, feelsF = Double.NaN, windMph = Double.NaN, rain = Double.NaN;
        String words = "", from = "";
        boolean day = true;
    }

    interface Listener {
        /** A warning he has not dismissed: it stays on the glass until he does, or until it is over. first: it has not rung yet. */
        void came(WeatherAlerts.Alert a, boolean first);

        /** Anything on the page or in the list of warnings is different. */
        void changed();
    }

    private static Listener listener;

    /** A new screen is there, or none any more. It hears of all that belongs on the glass, also of what came before it: that has not rung yet. */
    static void listen(Listener l) {
        listener = l;
        shown.clear();
        h.removeCallbacks(again);
        if (l != null) h.post(again);
    }

    private static final Runnable again = new Runnable() {
        @Override
        public void run() {
            tell();
        }
    };

    private static SharedPreferences sp;
    private static boolean page;
    /** The page was open and is closed now: the newest radar picture is kept fresh. Since when. */
    private static boolean kept;
    private static long leftAt;
    /** the radio sleeps or is short of memory: nothing is kept until he opens the page again */
    private static boolean asleep;

    interface Car {
        /** Nobody needs the radio for something better: no job or test of the car, not on Track, and there is memory. */
        boolean spare();
    }

    static Car car;
    /** how it comes: only what is dangerous now */
    private static int choice = WeatherAlerts.SERIOUS;
    private static WeatherAlerts seen = new WeatherAlerts("");
    /** only while it is on; NaN = no place yet */
    private static double lat = Double.NaN, lng = Double.NaN;

    private static List<WeatherAlerts.Alert> alerts = new ArrayList<WeatherAlerts.Alert>();
    private static final java.util.Set<String> shown = new java.util.HashSet<String>();
    private static Hour now;
    private static List<Hour> hours = new ArrayList<Hour>();
    static final RainMap rain = new RainMap();

    /** Somebody wants to know something. */
    private static boolean on() {
        return page || kept || choice != WeatherAlerts.OFF;
    }

    /** WeatherAlerts.OFF, SERIOUS or ALL */
    static int choice() {
        return choice;
    }

    /** The warnings that count, the most serious first, also those he has dismissed. */
    static List<WeatherAlerts.Alert> alerts() {
        List<WeatherAlerts.Alert> l = new ArrayList<WeatherAlerts.Alert>();
        for (WeatherAlerts.Alert a : alerts) if (WeatherAlerts.wanted(a, choice)) l.add(a);
        return l;
    }

    /** Those that belong on the glass. */
    static List<WeatherAlerts.Alert> showing() {
        List<WeatherAlerts.Alert> l = alerts();
        for (int i = l.size() - 1; i >= 0; i--) if (seen.dismissed(l.get(i))) l.remove(i);
        return l;
    }

    static void dismiss(WeatherAlerts.Alert a) {
        seen.tell(a, true, clock());
        remember();
        changed();
    }

    /** The weather now, or null: what the nearest station has measured, and without a fresh word from one the forecast for this hour. */
    static Hour now() {
        if (now != null && clock() - now.at < OLD_READING_MS) return now;
        List<Hour> l = hours();
        return l.isEmpty() ? null : l.get(0);
    }

    /** From this hour on, HOURS at most. */
    static List<Hour> hours() {
        List<Hour> l = new ArrayList<Hour>();
        for (Hour h : hours) if (h.at + HOUR > clock() && l.size() < HOURS) l.add(h);
        return l;
    }

    private static long freshAt;

    /** When something for the page came the last time, by their clock; 0 = never. */
    static long freshAt() {
        return freshAt;
    }

    /** What is on the page came long ago: the radio has slept, and the first answer is still on its way. */
    static boolean old() {
        return freshAt > 0 && clock() - freshAt > HOURS_MS + 15 * MINUTE;
    }

    /** Nobody has answered the last two times, whoever was asked. */
    static boolean offline() {
        return silent >= 2;
    }

    /** There is internet, but the Weather Service has no good answer for one of the things on the left side of the page. */
    static boolean trouble() {
        return !offline() && (failed[ALERT] >= 2 || failed[PLACE] >= 2 || failed[NEXT] >= 2 || failed[NOW] >= 2);
    }

    /** The radar does not get any newer. */
    static boolean oldRadar() {
        return offline() || failed[TIMES] >= 2 || failed[PICTURE] >= 2;
    }

    /** Android lets the launcher know where the car is; the page looks at that when it opens. */
    static boolean mayKnow = true;
    /** Android's own switch for it is off. */
    static boolean gpsOff;
    /** when the GPS was heard the last time, or the launcher began to listen; the time the radio sleeps does not count */
    private static long heardAt;
    private static final long NO_GPS_MS = 3 * MINUTE;

    /** What there is to say while the GPS gives no place. */
    static String noGps() {
        return gpsOff ? "Location is off in Android's settings." : SystemClock.uptimeMillis() - heardAt < NO_GPS_MS ? "Waiting for the GPS." : "No GPS yet. Is its antenna plugged in?";
    }

    /** He counts on the storm alerts, and they can't come: why. "" = they work. */
    static String deaf() {
        if (choice == WeatherAlerts.OFF) return "";
        boolean nowhere = Double.isNaN(lat) || lost();
        if (nowhere) return !mayKnow ? "the launcher may not see where the car is" : gpsOff ? "location is off" : SystemClock.uptimeMillis() - heardAt < NO_GPS_MS ? "" : "no GPS";
        if (outside) return "they only come in the United States";
        return failed[ALERT] < 2 ? "" : offline() ? "no internet" : "the weather service does not answer";
    }

    /** They have nothing for this place. */
    static boolean outside() {
        return outside || nowhere;
    }

    /** The car has gone on since the GPS was heard the last time, or nobody can say: then nothing is known for where it is now. */
    static boolean lost() {
        if (Double.isNaN(lat)) return false;
        double mi = Miles.now();
        return Double.isNaN(mi) || Double.isNaN(fixMiles) ? SystemClock.elapsedRealtime() - fixAt > HOUR : Math.abs(mi - fixMiles) > NEW_ALERTS;
    }

    /** Why there is nothing, or nothing new, in words; "" when all is well. */
    static String why() {
        if (Double.isNaN(lat)) return mayKnow ? noGps() : "The launcher may not see where the car is.";
        if (lost()) return noGps();
        // where they have warnings it is their country
        if (nowhere && !outside && choice != WeatherAlerts.OFF && failed[ALERT] == 0 && alertsAt > 0) return "The weather service has no forecast for this place.";
        if (outside()) return "Weather only works in the United States.";
        if (trouble()) return "The weather service does not answer right now.";
        if (!offline()) return "";
        return Today.known() ? "No internet right now." : "The radio's clock is wrong. Set it to see the weather.";
    }

    /** What stands in the place of the radar, one sentence a line: what is missing, and what to do. "" = there is something to see. */
    static String noRadar() {
        if (Double.isNaN(lat)) return mayKnow ? noGps() : why() + "\nTap to allow it.";
        if (outside) return why();
        if (RainMap.sheet(lat, lng) == null) return "There is no radar for this place.";
        if (!rain.pictures().isEmpty() || rain.under(0) != null || rain.under(1) != null) return "";
        if (offline()) return why() + (Today.known() ? "\nIt shows up when the radio has internet." : "");
        return lost() ? why() : oldRadar() ? "The radar does not answer right now." : WAIT;
    }

    /**
     * What stands on the map when there is one, one sentence a line: an empty one looks as if it had not loaded. "" = it speaks for itself.
     * w and h: so much of it is seen around the car. old: the map from before is still shown, larger or smaller, until the new one is there.
     */
    static String onRadar(double w, double h, boolean old) {
        // what comes at once needs no words
        boolean late = SystemClock.elapsedRealtime() - needAt >= SIGN_MS;
        String none = noRadar();
        if (!none.isEmpty()) return old && (late || !none.equals(WAIT)) ? none : "";
        List<RainMap.Picture> l = rain.pictures();
        String s = "";
        if (l.isEmpty()) s = offline() ? why() : oldRadar() ? "The radar does not answer right now." : late ? WAIT : "";
        else if (!lost() && rain.dry(lat, lng, w, h)) s = clock() - l.get(l.size() - 1).at > OLD_RAIN_MS ? "There was no rain near you." : "No rain near you.";
        if (rain.under(0) != null || rain.underOut(0) || !late) return s;
        return (s.isEmpty() ? "" : s + "\n") + (offline() ? "No road map without internet." : "The road map is still loading.");
    }

    /** it is being fetched right now */
    static final String WAIT = "One moment...";

    // ---------- settings ----------

    static void load(SharedPreferences settings) {
        sp = settings;
        Object c = sp.getAll().get(ALERTS), s = sp.getAll().get(SEEN);
        choice = c instanceof Integer && (Integer) c >= 0 && (Integer) c <= 2 ? (Integer) c : WeatherAlerts.SERIOUS;
        page = kept = false;
        rain.step(0);
        Object z = sp.getAll().get(ZOOM);
        zoom = z instanceof Integer && (Integer) z >= 0 && (Integer) z < RainMap.STEPS ? (Integer) z : 0;
        seen = new WeatherAlerts(s instanceof String ? (String) s : "");
        offset = other = 0;
        heardAt = SystemClock.uptimeMillis();
        forget();
        if (on()) begin();
    }

    static void choice(int c) {
        if (c < 0 || c > 2 || c == choice) return;
        choice = c;
        sp.edit().putInt(ALERTS, c).apply();
        if (c == WeatherAlerts.OFF) {
            alerts.clear();
            shown.clear();
        }
        alertsAt = -100 * HOUR;
        // nobody asks any more: the place is forgotten too
        if (!on()) forget();
        tell();
        soon();
    }

    private static int zoom;

    /** How close he wants the large map, 0 = the widest. */
    static int zoom() {
        return zoom;
    }

    static void zoom(int step) {
        zoom = step;
        sp.edit().putInt(ZOOM, step).apply();
        close(step);
    }

    /** Whoever is in front looks at the radar from so close. */
    static void close(int step) {
        if (!page || step == rain.step()) return;
        rain.step(step);
        if (!Double.isNaN(lat)) here();
        soon();
        changed();
    }

    private static void remember() {
        // before their first answer nobody knows for sure what is over: the radio's clock may stand in 2018
        String s = seen.save(offset != 0 ? clock() : 0);
        if (sp != null && !s.equals(sp.getAll().get(SEEN))) sp.edit().putString(SEEN, s).apply();
    }

    /** Everything that hangs on a place or a time. */
    private static void forget() {
        turn++;
        java.util.Arrays.fill(busy, false);
        outside = nowhere = kept = false;
        silent = 0;
        java.util.Arrays.fill(failed, 0);
        java.util.Arrays.fill(againAt, 0);
        lat = lng = placeLat = placeLng = alertLat = alertLng = outLat = outLng = noLat = noLng = Double.NaN;
        alerts.clear();
        shown.clear();
        now = null;
        hours.clear();
        rain.forget();
        freshAt = 0;
        hourly = gone = stationsUrl = null;
        nowhereYet();
        stations.clear();
        alertsAt = hoursAt = nowAt = radarAt = -100 * HOUR;
        h.removeCallbacks(look);
    }

    private static void begin() {
        h.removeCallbacks(look);
        h.postDelayed(look, 1000L);
    }

    // ---------- the place ----------

    /** Every GPS fix. */
    static void at(double la, double ln) {
        if (Double.isNaN(la) || Double.isNaN(ln) || Math.abs(la) > 85 || Math.abs(ln) > 180 || (la == 0 && ln == 0)) return;
        heardAt = SystemClock.uptimeMillis();
        if (!on()) return;
        boolean first = Double.isNaN(lat) || lost();
        fixAt = SystemClock.elapsedRealtime();
        fixMiles = Miles.now();
        lat = Math.round(la * 100) / 100.0;
        lng = Math.round(ln * 100) / 100.0;
        if (first) soon();
    }

    static double miles(double la1, double ln1, double la2, double ln2) {
        double a = Math.toRadians(la2 - la1), b = Math.toRadians(ln2 - ln1) * Math.cos(Math.toRadians((la1 + la2) / 2));
        return 3958.8 * Math.sqrt(a * a + b * b);
    }

    private static boolean away(double la, double ln, double miles) {
        return Double.isNaN(la) || miles(la, ln, lat, lng) > miles;
    }

    /** The weather page opens or is left. */
    static void page(boolean open) {
        if (open) {
            page = true;
            kept = asleep = false;
            rain.open();
            // he is looking: a try now, however long it would have waited
            java.util.Arrays.fill(againAt, 0);
            needAt = SystemClock.elapsedRealtime();
            if (!Double.isNaN(lat)) here();
            soon();
            return;
        }
        if (!page) return;
        page = false;
        // he looks again: the newest picture stays, a hundred kilobytes, and is kept fresh
        rain.rest();
        // on a very wet day the roads had to go: the next time they are read again
        nowhereYet();
        kept = !asleep && !CarLink.parked && !Double.isNaN(lat);
        leftAt = SystemClock.elapsedRealtime();
        if (!on()) forget();
    }

    /** The key goes off, the radio sleeps or is short of memory: the radar is let go of, and stays away until he opens the page again. */
    static void sleeps() {
        kept = false;
        asleep = true;
        rain.forget();
        nowhereYet();
        radarAt = -100 * HOUR;
        if (!on()) forget();
        if (page) changed();
    }

    /** Android needs memory. What he looks at stays. */
    static void little() {
        if (!page) sleeps();
    }

    // ---------- one thing after the other, of each kind ----------

    private static final Handler h = new Handler(Looper.getMainLooper());
    /** counts up when everything is forgotten: an answer from before does not count */
    private static int turn;
    /** outside: they have no warnings for it, so it is another country. nowhere: they have no forecast for it, the warnings go on */
    private static boolean outside, nowhere;
    /**
     * The three kinds of questions: about the sky, from the Weather Service; the radar, from its map server; and the roads. Of each kind one
     * after the other, and two together at most, so a slow hotspot is not asked for everything at once and no kind waits behind all the others.
     */
    private static final int SKY = 0, RAIN = 1, MAP = 2;
    private static final boolean[] busy = new boolean[3];
    /** when the GPS was heard, and at how many miles */
    private static long fixAt;
    private static double fixMiles = Double.NaN;
    /**
     * What can be asked for. Each one waits for itself when it fails: the radar comes from another house than the forecast, and one that has
     * trouble doesn't take the others with it.
     */
    private static final int ALERT = 0, PLACE = 1, NEXT = 2, NOW = 3, TIMES = 4, PICTURE = 5, ROADS = 6, COAST = 7, PARTS = 8;
    /** how often in a row, and when it may be asked again */
    private static final int[] failed = new int[PARTS];
    private static final long[] againAt = new long[PARTS];
    /** how often in a row nobody at all has answered */
    private static int silent;
    private static long alertsAt, hoursAt, nowAt, radarAt;
    private static double placeLat, placeLng, alertLat, alertLng, outLat, outLng, noLat, noLng;
    /** gone: the forecast's address that was not there any more */
    private static String hourly, gone, stationsUrl;
    /** the piece of the map that was looked for on the radio, "" = none yet; whether that goes on; and since when somebody waits for this piece */
    private static String piece = "";
    private static boolean looking;
    private static int looks;
    private static long needAt;

    /** No piece any more, and what is still looked for doesn't count. */
    private static void nowhereYet() {
        piece = "";
        looking = false;
        looks++;
    }
    private static final List<String> stations = new ArrayList<String>();
    private static int station;
    /** the Weather Service's clock minus the radio's steady one, 0 = not known yet */
    private static long offset;
    /** what one single answer has said that does not fit to the ones before */
    private static long other;

    /** Every good answer of theirs says the time. One that comes out of somebody's store may say an old one: a jump has to be said twice. */
    private static void clock(long say) {
        if (offset == 0 || Math.abs(say - offset) <= 2 * MINUTE || Math.abs(say - other) <= 2 * MINUTE) {
            offset = say;
            other = 0;
        } else other = say;
    }

    /** The time that counts: theirs, and before the first answer the radio's own. */
    static long clock() {
        return offset != 0 ? offset + SystemClock.elapsedRealtime() : Today.now();
    }

    private static final Runnable look = new Runnable() {
        @Override
        public void run() {
            h.removeCallbacks(this);
            // without the warnings and the page there is only the radar to look after
            h.postDelayed(this, page || choice != WeatherAlerts.OFF ? LOOK_MS : RADAR_MS);
            if (kept && (CarLink.parked || SystemClock.elapsedRealtime() - leftAt >= KEEP_MS)) sleeps();
            over();
            step();
        }
    };

    private static void soon() {
        if (!on()) return;
        h.removeCallbacks(look);
        h.post(look);
    }

    private abstract static class Took {
        /** The thread that has fetched it: what takes long to read. */
        void read(Answer a) {
        }

        /** Main thread. False: it was not what it should be. */
        abstract boolean on(Answer a) throws JSONException;

        /** They answer, but with an error. True: there is another way, and it is taken. */
        boolean error() {
            return false;
        }
    }

    private static boolean may(int part, long t) {
        return t >= againAt[part];
    }

    /** Nothing of this kind is asked right now, and not too much at all. */
    private static boolean free(int kind) {
        int n = 0;
        for (boolean b : busy) if (b) n++;
        return !busy[kind] && n < (page ? 2 : 1);
    }

    /** What is due now, the most important first. */
    private static void step() {
        final long t = SystemClock.elapsedRealtime();
        if (!on() || CarLink.parked || Double.isNaN(lat) || lost()) return;
        if (outside) {
            // over there it may be another country's weather all day: asked again after an hour or some miles
            if (t - outsideAt < OUTSIDE_MS && !away(outLat, outLng, OUTSIDE_MILES)) return;
            outside = false;
        }
        if (nowhere && (t - nowhereAt >= OUTSIDE_MS || away(noLat, noLng, OUTSIDE_MILES))) nowhere = false;
        if (!page) {
            alarms(t);
            // only the newest picture, and not while the radio has something better to do
            if (kept && (t - radarAt >= RADAR_MS || rain.next() != 0) && free(RAIN) && (car == null || car.spare()) && rain.at(lat, lng)) radar(t);
            return;
        }
        boolean there = here();
        // a storm alert that is due takes the first free line, before any picture and before the radio has looked for its roads
        alarms(t);
        if (there) radar(t);
        // a few milliseconds, and it is known whether the roads have to be fetched
        if (there && looking) return;
        // the roads right after it. Those that did not come wait until nothing else is due
        if (there && failed[ROADS] == 0) under(t, 0);
        sky(t);
        if (there) under(t, 1);
        if (there) under(t, 0);
    }

    /** The piece of the map the car is on. Its roads may be on the radio: they are looked for before anybody asks for them. */
    private static boolean here() {
        if (!rain.at(lat, lng)) return false;
        final String box = rain.box().key();
        if (box.equals(piece)) return true;
        piece = box;
        needAt = SystemClock.elapsedRealtime();
        final MapFiles from = files;
        if (from == null || rain.under(0) != null && rain.under(1) != null) return true;
        looking = true;
        final int mine = ++looks;
        quick.execute(new Runnable() {
            @Override
            public void run() {
                final byte[][] got = {from.read(name(box, 0)), from.read(name(box, 1))};
                h.post(new Runnable() {
                    @Override
                    public void run() {
                        if (mine != looks) return;
                        looking = false;
                        for (int i = 0; i < 2; i++) if (got[i] != null) rain.underCame(box, i, got[i]);
                        changed();
                        soon();
                    }
                });
            }
        });
        return true;
    }

    /** What it is called among the files. The number in front goes up when the lines are drawn in another way. */
    private static String name(String box, int which) {
        return "1 " + box + " " + which;
    }

    /** The place as it goes out, and nothing closer. */
    private static String point() {
        return String.format(Locale.US, "%.2f,%.2f", lat, lng);
    }

    /** The warnings. */
    private static void alarms(long t) {
        if (choice == WeatherAlerts.OFF || !free(SKY) || !may(ALERT, t) || t - alertsAt < ALERTS_MS && (t - alertsAt < MINUTE || !away(alertLat, alertLng, NEW_ALERTS))) return;
        final double la = lat, ln = lng;
        get(SKY, ALERT, API + "alerts/active?point=" + point(), 3000000, new Took() {
            @Override
            public boolean on(Answer a) throws JSONException {
                alerts = WeatherAlerts.read(a.text(), clock());
                alertsAt = SystemClock.elapsedRealtime();
                alertLat = la;
                alertLng = ln;
                tell();
                return true;
            }
        });
    }

    /** What is on the left side of the page. */
    private static void sky(long t) {
        if (!free(SKY)) return;
        final double la = lat, ln = lng;
        boolean known = hourly != null && !away(placeLat, placeLng, NEW_PLACE);
        if (!known && !nowhere && may(PLACE, t)) {
            get(SKY, PLACE, API + "points/" + point(), 200000, new Took() {
                @Override
                public boolean on(Answer a) throws JSONException {
                    JSONObject p = Lines.object(a.text()).optJSONObject("properties");
                    String f = p == null ? "" : p.optString("forecastHourly"), s = p == null ? "" : p.optString("observationStations");
                    // their answer says where to go on: only to themselves
                    if (!f.startsWith(API) || !s.startsWith(API)) return false;
                    // measured somewhere else
                    if (away(placeLat, placeLng, NEW_PLACE)) now = null;
                    // the same address that has just failed goes on waiting
                    if (!f.equals(gone)) {
                        failed[NEXT] = 0;
                        againAt[NEXT] = 0;
                    }
                    if (!s.equals(stationsUrl)) {
                        stations.clear();
                        nowAt = -100 * HOUR;
                        failed[NOW] = 0;
                        againAt[NOW] = 0;
                    }
                    hourly = f;
                    gone = null;
                    stationsUrl = s;
                    placeLat = la;
                    placeLng = ln;
                    hoursAt = -100 * HOUR;
                    return true;
                }
            });
        } else if (known && may(NEXT, t) && t - hoursAt >= HOURS_MS) {
            get(SKY, NEXT, hourly, 3000000, new Took() {
                @Override
                public boolean on(Answer a) throws JSONException {
                    List<Hour> l = readHours(a.text());
                    if (l.isEmpty()) return false;
                    hours = l;
                    hoursAt = SystemClock.elapsedRealtime();
                    freshAt = clock();
                    return true;
                }
            });
        } else if (known && may(NOW, t) && t - nowAt >= NOW_MS) {
            if (stations.isEmpty()) stations();
            else reading();
        }
    }

    /** The times, and then the newest picture first. */
    private static void radar(long t) {
        if (!free(RAIN)) return;
        final String box = rain.box().key();
        if ((t - radarAt >= RADAR_MS || !rain.listed()) && may(TIMES, t)) {
            final String sheet = rain.box().sheet;
            get(RAIN, TIMES, rain.timesUrl(), 400000, new Took() {
                private List<Long> newest = new ArrayList<Long>();

                @Override
                void read(Answer a) {
                    newest = RainMap.newest(sheet, a.text());
                }

                @Override
                public boolean on(Answer a) {
                    if (!rain.times(sheet, newest)) return false;
                    radarAt = SystemClock.elapsedRealtime();
                    return true;
                }
            });
            return;
        }
        final long at = rain.next();
        if (at == 0 || !may(PICTURE, t)) return;
        get(RAIN, PICTURE, rain.url(at), 1000000, new Took() {
            @Override
            public boolean on(Answer a) {
                return rain.came(box, at, a.body);
            }
        });
    }

    /** The roads (0) or the coast (1), when they are not on the radio. */
    private static void under(long t, final int which) {
        if (looking || !free(MAP) || !may(ROADS + which, t) || !rain.underMay(which, t)) return;
        final String box = rain.box().key(), url = rain.underUrl(which);
        if (url == null) return;
        get(MAP, ROADS + which, url, 2000000, new Took() {
            @Override
            public boolean on(final Answer a) {
                if (!rain.underCame(box, which, a.body)) return false;
                final MapFiles to = files;
                if (to != null) quick.execute(new Runnable() {
                    @Override
                    public void run() {
                        to.write(name(box, which), a.body);
                    }
                });
                return true;
            }
        });
    }

    /**
     * A picture that came whole and can't be read all the same. box: the piece it was for, and only there it goes: he may look at another one
     * by now. which: the one under the rain, or -1 = the rain of that time.
     */
    static void broken(String box, int which, long at) {
        if (which < 0) rain.broken(box, at);
        else {
            rain.underBroken(box, which, SystemClock.elapsedRealtime() + UNDER_MS);
            final MapFiles from = files;
            final String name = name(box, which);
            if (from != null) quick.execute(new Runnable() {
                @Override
                public void run() {
                    from.drop(name);
                }
            });
        }
        Journal.note("weather: a picture can't be read");
        changed();
    }

    private static void stations() {
        get(SKY, NOW, stationsUrl + "?limit=4", 400000, new Took() {
            @Override
            public boolean on(Answer a) throws JSONException {
                JSONArray l = Lines.object(a.text()).optJSONArray("features");
                for (int i = 0; l != null && i < l.length() && stations.size() < 4; i++) {
                    JSONObject f = l.optJSONObject(i), p = f == null ? null : f.optJSONObject("properties");
                    String s = p == null ? "" : p.optString("stationIdentifier");
                    if (s.matches("[A-Z0-9]{3,8}")) stations.add(s);
                }
                station = 0;
                // a place without one: the forecast has to do
                if (stations.isEmpty()) nowAt = SystemClock.elapsedRealtime();
                return l != null;
            }
        });
    }

    /** The nearest station first; one that has nothing fresh to say, or none at all, makes room for the next. */
    private static void reading() {
        get(SKY, NOW, API + "stations/" + stations.get(station) + "/observations/latest", 200000, new Took() {
            @Override
            public boolean on(Answer a) throws JSONException {
                said(readNow(a.text()));
                return true;
            }

            @Override
            boolean error() {
                said(null);
                return true;
            }

            private void said(Hour r) {
                boolean fresh = r != null && clock() - r.at < OLD_READING_MS;
                if (fresh) {
                    now = r;
                    freshAt = clock();
                    // many stations measure and have no word for the sky
                    if (r.words.isEmpty() && !hours().isEmpty()) r.words = hours().get(0).words;
                }
                if (fresh || ++station >= stations.size()) {
                    station = 0;
                    nowAt = SystemClock.elapsedRealtime();
                }
            }
        });
    }

    /** Fetches one thing and hands it to the main thread. */
    private static void get(final int kind, final int part, final String url, final int most, final Took took) {
        busy[kind] = true;
        final int mine = turn;
        worker.execute(new Runnable() {
            @Override
            public void run() {
                Answer a = null;
                String wrong = null;
                try {
                    a = web.get(url, most);
                    if (a.code == 200) took.read(a);
                } catch (IOException e) {
                    // only which kind of error: the address in its words has the place in it
                    wrong = e.getClass().getSimpleName();
                } catch (RuntimeException e) {
                    wrong = e.getClass().getSimpleName();
                }
                final Answer got = a;
                final String w = wrong;
                h.post(new Runnable() {
                    @Override
                    public void run() {
                        if (mine != turn) return;
                        busy[kind] = false;
                        got(part, got, w, took);
                    }
                });
            }
        });
    }

    private static long outsideAt, nowhereAt;

    private static void got(int part, Answer a, String wrong, Took took) {
        long t = SystemClock.elapsedRealtime();
        // that is how they say that a place is none of theirs
        if (a != null && part == ALERT && a.code == 400 && a.text().contains("out of bounds")) {
            boolean was = outside;
            outside = true;
            outsideAt = t;
            outLat = lat;
            outLng = lng;
            hourly = stationsUrl = null;
            hours.clear();
            now = null;
            silent = 0;
            java.util.Arrays.fill(failed, 0);
            alerts.clear();
            if (!was) Journal.note("weather: not in the United States");
            tell();
            return;
        }
        // and so that they have no forecast for it. The warnings have nothing to do with that. Where there was one a moment ago it is only trouble
        if (a != null && part == PLACE && a.code == 404 && away(placeLat, placeLng, NEW_PLACE)) {
            nowhere = true;
            nowhereAt = t;
            noLat = lat;
            noLng = lng;
            hourly = stationsUrl = null;
            hours.clear();
            now = null;
            silent = failed[PLACE] = failed[NEXT] = failed[NOW] = 0;
            Journal.note("weather: no forecast for this place");
            changed();
            h.post(look);
            return;
        }
        long wasOffset = offset, wasOther = other;
        if (a != null && a.code == 200 && a.date > 0 && part <= NOW) clock(a.date - t);
        boolean ok = false;
        try {
            ok = a != null && a.code == 200 && took.on(a);
        } catch (JSONException e) {
            // a hotspot that wants a login answers everything with its own page
            wrong = "not their answer";
        } catch (RuntimeException e) {
            wrong = e.getClass().getSimpleName();
        }
        if (!ok) {
            // not theirs, so not their clock either
            offset = wasOffset;
            other = wasOther;
        }
        // an error is an answer too: there is internet
        boolean heard = ok || a != null && a.code != 200;
        if (ok || heard && took.error()) {
            if (failed[part] >= 2) Journal.note("weather: " + NAME[part] + " again");
            failed[part] = 0;
            silent = 0;
            changed();
            // the next thing at once: on the page they come one after the other
            h.post(look);
            return;
        }
        if (failed[part] == 0) Journal.note("weather: no " + NAME[part] + ", " + (heard ? "error " + a.code : wrong == null ? "not what was asked for" : wrong));
        againAt[part] = t + AGAIN_MS[Math.min(failed[part], AGAIN_MS.length - 1)];
        failed[part]++;
        // the radar and the roads come from other houses: when only those are silent, there is internet all the same
        if (heard) silent = 0;
        else if (part <= NOW) silent++;
        // grid and stations move now and then: the way there is asked again
        if (part == NEXT && a != null && a.code == 404) {
            gone = hourly;
            hourly = null;
        }
        changed();
        // the others don't wait for this one
        h.post(look);
    }

    private static final String[] NAME = {"warnings", "place", "forecast", "reading", "radar times", "radar picture", "road map", "coast line"};

    // ---------- warnings come and go ----------

    /**
     * Those that are over go, also without internet, and so does one whose outline is far behind the car. One without an outline is for whole
     * counties, and nobody here knows where those end: it stays until its own end, or until the Weather Service is heard again.
     */
    private static void over() {
        long c = clock();
        boolean stale = SystemClock.elapsedRealtime() - alertsAt > STALE_MS;
        // nobody answers, and the car has gone on: what is so far behind it is not for here
        boolean alone = failed[ALERT] > 0 && !Double.isNaN(lat) && !lost();
        int was = alerts.size();
        for (int i = alerts.size() - 1; i >= 0; i--) {
            WeatherAlerts.Alert a = alerts.get(i);
            if ((a.until == 0 ? stale : a.until <= c) || alone && a.shape != null && a.away(lat, lng) > BEHIND_MILES) alerts.remove(i);
        }
        if (alerts.size() != was) tell();
    }

    /** The warnings were asked for about here. Farther on nobody can say whether the car is still in one that has no outline. */
    static boolean asked() {
        return !away(alertLat, alertLng, BEHIND_MILES);
    }

    /** Whoever shows them hears of every one that is new on the glass, once, the most serious first. */
    private static void tell() {
        for (WeatherAlerts.Alert a : alerts) seen.still(a, clock());
        // nobody there who could show them: they are still new then
        if (listener == null) return;
        List<WeatherAlerts.Alert> l = showing();
        java.util.Set<String> there = new java.util.HashSet<String>();
        for (WeatherAlerts.Alert a : l) there.add(a.key);
        shown.retainAll(there);
        for (WeatherAlerts.Alert a : l) {
            boolean first = !seen.told(a);
            if (!shown.add(a.key) && !first) continue;
            if (first) seen.tell(a, false, clock());
            Journal.note("weather: " + a.event);
            listener.came(a, first);
        }
        remember();
        changed();
    }

    static void changed() {
        if (listener != null) listener.changed();
    }

    // ---------- reading their answers ----------

    private static double value(JSONObject o, String name) {
        JSONObject v = o.optJSONObject(name);
        return v == null ? Double.NaN : Lines.number(v, "value");
    }

    private static String word(JSONObject o, String name) {
        Object v = o.opt(name);
        return v instanceof String ? ((String) v).trim() : "";
    }

    static List<Hour> readHours(String json) throws JSONException {
        List<Hour> out = new ArrayList<Hour>();
        JSONObject p = Lines.object(json).optJSONObject("properties");
        JSONArray l = p == null ? null : p.optJSONArray("periods");
        for (int i = 0; l != null && i < l.length() && out.size() < 2 * HOURS; i++) {
            JSONObject o = l.optJSONObject(i);
            if (o == null) continue;
            Hour x = new Hour();
            x.at = WeatherAlerts.time(word(o, "startTime"));
            x.tempF = Lines.number(o, "temperature");
            if ("C".equals(word(o, "temperatureUnit"))) x.tempF = x.tempF * 9 / 5 + 32;
            if (x.at == 0 || Double.isNaN(x.tempF)) continue;
            x.rain = value(o, "probabilityOfPrecipitation");
            x.words = word(o, "shortForecast");
            x.from = word(o, "windDirection");
            // "7 mph" or "5 to 10 mph": the higher one
            java.util.regex.Matcher m = java.util.regex.Pattern.compile("\\d{1,3}").matcher(word(o, "windSpeed"));
            while (m.find()) x.windMph = Double.parseDouble(m.group());
            x.day = o.optBoolean("isDaytime", true);
            out.add(x);
        }
        return out;
    }

    static double lat() {
        return lat;
    }

    static double lng() {
        return lng;
    }

    private static final String[] FROM = {"N", "NNE", "NE", "ENE", "E", "ESE", "SE", "SSE", "S", "SSW", "SW", "WSW", "W", "WNW", "NW", "NNW"};

    /** Null when the station has no temperature. */
    static Hour readNow(String json) throws JSONException {
        JSONObject p = Lines.object(json).optJSONObject("properties");
        if (p == null) throw new JSONException("no reading");
        Hour x = new Hour();
        x.at = WeatherAlerts.time(word(p, "timestamp"));
        x.tempF = value(p, "temperature") * 9 / 5 + 32;
        if (x.at == 0 || Double.isNaN(x.tempF) || x.tempF < -90 || x.tempF > 140) return null;
        x.words = word(p, "textDescription");
        // they work out one of the two when it is cold or hot enough to matter
        double cold = value(p, "windChill"), hot = value(p, "heatIndex");
        x.feelsF = (Double.isNaN(cold) ? hot : cold) * 9 / 5 + 32;
        // kilometers an hour here, miles an hour in the forecast
        x.windMph = value(p, "windSpeed") / 1.609344;
        double d = value(p, "windDirection");
        if (d >= 0 && d <= 360) x.from = FROM[(int) Math.round(d / 22.5) % 16];
        return x;
    }
}
