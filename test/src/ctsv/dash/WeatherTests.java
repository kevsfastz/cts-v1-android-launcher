package ctsv.dash;

import android.os.Handler;
import android.os.SystemClock;

import java.io.IOException;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.TimeZone;

/** Warnings, the hours, the radar: with a weather service on the table that can also be slow, silent, wrong or somebody else. The places are made up. */
final class WeatherTests {
    private static void check(String what, boolean ok) {
        Tests.check(what, ok);
    }

    private static void same(String what, Object want, Object got) {
        Tests.same(what, want, got);
    }

    static void all() throws Exception {
        try {
            reading();
            seen();
            normal();
            nothingWithoutHim();
            badDays();
            wrongClock();
            onePartFails();
            longer();
            border();
            noForecast();
            timeIsChecked();
            worse();
            beforeTheScreen();
            withoutGps();
            noAntenna();
            farBehind();
            stormsFirst();
            deaf();
            morning();
            unreadable();
            olderAndOlder();
            emptyRadar();
            roads();
            noRain();
            background();
            kept();
            otherStep();
            tooLarge();
            listBeside();
            zoom();
            frame();
            driving();
            radar();
            download();
        } finally {
            Journal.notes = null;
            Weather.listen(null);
            Weather.load(new FakePrefs());
            Today.pretend = 0;
            CarLink.parked = false;
        }
    }

    // ---------- a weather service ----------

    private static String iso(long t) {
        SimpleDateFormat f = new SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ssXXX", Locale.US);
        f.setTimeZone(TimeZone.getTimeZone("America/Chicago"));
        return f.format(new Date(t));
    }

    /** One warning as they write it. */
    private static class W {
        String id, event, severity = "Severe", urgency = "Immediate", vtec, type = "Alert", status = "Actual", before;
        long ends;

        W(String id, String event, long ends) {
            this.id = id;
            this.event = event;
            this.ends = ends;
        }

        String json() {
            return "{\"id\":\"https://x/" + id + "\",\"type\":\"Feature\",\"geometry\":null,\"properties\":{\"id\":\"" + id + "\",\"areaDesc\":\"Sample, ZZ; Example, ZZ\",\"references\":["
                    + (before == null ? "" : "{\"identifier\":\"" + before + "\",\"sender\":\"x\"}") + "],\"sent\":\"" + iso(ends - 3600000) + "\",\"expires\":" + (ends == 0 ? "null" : "\"" + iso(ends - 1800000) + "\"") + ",\"ends\":"
                    + (ends == 0 ? "null" : "\"" + iso(ends) + "\"") + ",\"status\":\"" + status + "\",\"messageType\":\"" + type + "\",\"severity\":\"" + severity + "\",\"certainty\":\"Observed\",\"urgency\":\"" + urgency
                    + "\",\"event\":\"" + event + "\",\"senderName\":\"NWS Sample ZZ\",\"headline\":\"" + event + " issued\",\"description\":\"* WHAT...Strong wind\\nand rain.\\n\\n* WHERE...Sample.\",\"instruction\":null,"
                    + "\"parameters\":{" + (vtec == null ? "" : "\"VTEC\":[\"/O.EXP.KZZZ.WI.Y.0001.000000T0000Z-000000T0000Z/\",\"/O.NEW." + vtec + ".000000T0000Z-261226T1200Z/\"]") + "}}}";
        }
    }

    /** As far as the launcher looks at one. */
    private static byte[] png(int w, int h, int length) {
        byte[] p = new byte[length];
        System.arraycopy(new byte[]{(byte) 0x89, 'P', 'N', 'G'}, 0, p, 0, 4);
        java.nio.ByteBuffer.wrap(p).putInt(16, w).putInt(20, h).putInt(length - 8, 0x49454E44);
        return p;
    }

    private static final class Service implements Weather.Web {
        final List<String> asked = new ArrayList<String>();
        final List<W> warnings = new ArrayList<W>();
        /** its clock, by the steady one */
        long clock;
        /** "", or what is wrong: "none" no internet, "login" somebody else's page, "500", "empty" */
        String wrong = "";
        /** which addresses answer with an error, 0 = with nothing */
        final java.util.Map<String, Integer> errors = new java.util.HashMap<String, Integer>();
        /** the place is none of theirs: what they say to that was read on 12/25/2026 */
        boolean abroad;
        /** the clock that comes with their answers is so far off; and with the radar's */
        long dateOff, radarOff;
        long bytes;
        boolean noReading, noRoads;
        /** which addresses take how long, and when each question went out and its answer was there */
        final java.util.Map<String, Integer> slow = new java.util.HashMap<String, Integer>();
        final List<long[]> times = new ArrayList<long[]>();
        /** how large a radar picture is, and one of the roads or the coast */
        int rain = 20000, roads = 20000;
        /** the last list of times that went out */
        byte[] list;

        long now() {
            return clock + SystemClock.now;
        }

        private Weather.Answer say(String s) {
            bytes += s.length();
            return new Weather.Answer(200, s.getBytes(java.nio.charset.StandardCharsets.UTF_8), now() / 1000 * 1000 + dateOff);
        }

        private Weather.Answer no(int code, String detail) {
            return new Weather.Answer(code, ("{\"title\":\"x\",\"status\":" + code + ",\"detail\":\"" + detail + "\"}").getBytes(java.nio.charset.StandardCharsets.UTF_8), now());
        }

        @Override
        public Weather.Answer get(String url, int most) throws IOException {
            asked.add(url);
            for (String s : slow.keySet()) if (url.contains(s)) Handler.slow = slow.get(s);
            times.add(new long[]{SystemClock.now, SystemClock.now + Handler.slow, url.contains("opengeo") ? 1 : url.contains("tigerweb") ? 2 : 0});
            if (wrong.equals("none")) throw new IOException("no way to " + url);
            if (wrong.equals("login")) return say("<html>Welcome to our hotspot</html>");
            if (wrong.equals("empty")) return say("");
            if (wrong.equals("500")) return new Weather.Answer(500, new byte[0], now());
            if (abroad && url.contains("/alerts/")) return no(400, "Parameter \\\"point\\\" is invalid: out of bounds");
            if (abroad && url.contains("/points/")) return no(404, "Unable to provide data for requested point");
            if (url.contains("GetMap") && radarOff != 0) return new Weather.Answer(200, png(780, 384, 20000), now() + radarOff);
            for (String s : errors.keySet()) if (url.contains(s)) {
                if (errors.get(s) == 0) throw new IOException("timeout");
                return new Weather.Answer(errors.get(s), new byte[0], now());
            }
            if (url.contains("/alerts/")) {
                StringBuilder b = new StringBuilder();
                for (W w : warnings) b.append(b.length() == 0 ? "" : ",").append(w.json());
                return say("{\"@context\":[],\"type\":\"FeatureCollection\",\"features\":[" + b + "],\"title\":\"x\"}");
            }
            if (url.contains("/points/")) return say("{\"properties\":{\"forecastHourly\":\"https://api.weather.gov/gridpoints/ZZZ/1,2/forecast/hourly\",\"observationStations\":\"https://api.weather.gov/gridpoints/ZZZ/1,2/stations\",\"radarStation\":null}}");
            if (url.endsWith("/hourly")) {
                StringBuilder b = new StringBuilder();
                for (int i = 0; i < 48; i++) b.append(i == 0 ? "" : ",").append("{\"startTime\":\"" + iso(now() / 3600000 * 3600000 + i * 3600000L) + "\",\"isDaytime\":" + (i < 6) + ",\"temperature\":" + (60 + i)
                        + ",\"temperatureUnit\":\"F\",\"probabilityOfPrecipitation\":{\"value\":" + (i == 0 ? "null" : "" + i) + "},\"windSpeed\":\"5 to 10 mph\",\"windDirection\":\"SSW\",\"shortForecast\":\"Partly Sunny\"}");
                return say("{\"properties\":{\"periods\":[" + b + "]}}");
            }
            if (url.contains("/stations?")) return say("{\"features\":[{\"properties\":{\"stationIdentifier\":\"KZZA\"}},{\"properties\":{\"stationIdentifier\":\"KZZB\"}},{\"properties\":{\"stationIdentifier\":\"../x\"}}]}");
            if (url.contains("KZZA")) return say("{\"properties\":{\"timestamp\":\"" + iso(now() - 600000) + "\",\"textDescription\":\"Cloudy\",\"temperature\":{\"value\":null},\"windSpeed\":{\"value\":10}}}");
            if (url.contains("KZZB")) return say("{\"properties\":{\"timestamp\":\"" + iso(now() - (noReading ? 8000000 : 600000)) + "\",\"textDescription\":\"Light Rain\",\"temperature\":{\"value\":20},\"windSpeed\":{\"value\":16.09344},\"windDirection\":{\"value\":270}}}");
            if (url.contains("GetCapabilities")) {
                String sheet = url.split("/")[4];
                SimpleDateFormat f = new SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss.SSS'Z'", Locale.US);
                f.setTimeZone(TimeZone.getTimeZone("UTC"));
                StringBuilder b = new StringBuilder();
                for (int i = 59; i >= 0; i--) b.append(b.length() == 0 ? "" : ",").append(f.format(new Date((now() / 120000 - i) * 120000 - 4000)));
                Weather.Answer all = say("<WMS><Name>" + sheet + "_cref_qcd</Name><Dimension name=\"time\" x=\"1\">2020-01-01T00:00:00.000Z</Dimension><Name>" + sheet + "_bref_qcd</Name><Title/><Dimension name=\"time\" units=\"ISO8601\">" + b + "</Dimension></WMS>");
                list = all.body;
                return all;
            }
            if (url.contains("GetMap") || url.contains("tigerweb")) {
                if (url.contains("tigerweb") && noRoads) return new Weather.Answer(503, new byte[0], now());
                byte[] p = url.contains("GetMap") ? png(780, 384, rain) : png(1040, 512, roads);
                bytes += p.length;
                return new Weather.Answer(200, p, now());
            }
            return new Weather.Answer(404, new byte[0], now());
        }

        int count(String part) {
            int n = 0;
            for (String s : asked) if (s.contains(part)) n++;
            return n;
        }
    }

    private static Service web;
    private static final List<String> came = new ArrayList<String>();
    private static int changes;

    /** A radio with the warnings as the driver has set them. -1: as they come. */
    private static FakePrefs radio(int alerts, String day) {
        FakePrefs p = new FakePrefs();
        if (alerts >= 0) p.m.put("weatherAlerts", alerts);
        start(p, day);
        return p;
    }

    private static void start(FakePrefs p, String day) {
        CarLink.parked = false;
        Today.pretend = BaseTests.noon(day);
        web = new Service();
        web.clock = BaseTests.noon(day) - SystemClock.now;
        Weather.web = web;
        Weather.worker = Weather.quick = new java.util.concurrent.Executor() {
            @Override
            public void execute(Runnable r) {
                r.run();
            }
        };
        Weather.files = null;
        Weather.car = null;
        came.clear();
        changes = 0;
        Weather.listen(new Weather.Listener() {
            @Override
            public void came(WeatherAlerts.Alert a, boolean first) {
                came.add((first ? "! " : "") + a.event);
            }

            @Override
            public void changed() {
                changes++;
            }
        });
        Weather.load(p);
    }

    private static boolean gps = true;

    private static void run(int seconds) {
        long d = Today.pretend;
        for (int i = 0; i < seconds; i++) {
            SystemClock.now += 1000;
            Today.pretend = d += 1000;
            // a fix every second, for as long as the place is known at all
            if (gps && !Double.isNaN(Weather.lat())) Weather.at(Weather.lat(), Weather.lng());
            Handler.run();
        }
    }

    // ---------- the tests ----------

    private static void reading() throws Exception {
        long now = BaseTests.noon("2027-05-01");
        W tornado = new W("t", "Tornado Warning", now + 1800000), flood = new W("f", "Flood Watch", now + 3600000), heat = new W("h", "Heat Advisory", now + 60000), wind = new W("w", "High Wind Warning", now + 7200000);
        tornado.severity = "Extreme";
        flood.urgency = "Future";
        heat.severity = "Moderate";
        W test = new W("x1", "Test", now + 1000000), cancel = new W("x2", "Flood Warning", now + 1000000), over = new W("x3", "Dense Fog Advisory", now), past = new W("x4", "Gale Watch", now + 1000000);
        test.status = "Test";
        cancel.type = "Cancel";
        past.urgency = "Past";
        StringBuilder b = new StringBuilder();
        for (W w : new W[]{heat, flood, test, wind, cancel, tornado, over, past}) b.append(b.length() == 0 ? "" : ",").append(w.json());
        List<WeatherAlerts.Alert> l = WeatherAlerts.read("{\"features\":[5,null,{}," + b + "]}", now);
        same("the most serious first, and none that doesn't count", "Tornado Warning, High Wind Warning, Flood Watch, Heat Advisory", String.join(", ", l.stream().map(a -> a.event).toArray(String[]::new)));
        same("serious: dangerous, and now", "true true false false", l.get(0).serious() + " " + l.get(1).serious() + " " + l.get(2).serious() + " " + l.get(3).serious());
        same("the lines of a teletype are gone", "* WHAT...Strong wind and rain.\n\n* WHERE...Sample.", l.get(0).text);
        same("a null is nothing", "", l.get(0).advice);
        same("when it ends", now + 1800000, l.get(0).until);
        same("a list stays one", "a b\n- c d\n- e\n\nf", WeatherAlerts.flow("a\nb\n- c\n  d\n- e\n\n\nf\n"));
        for (String junk : new String[]{"", "x", "[]", "{}", "{\"features\":5}", "<html>", "null"}) {
            boolean no = false;
            try {
                WeatherAlerts.read(junk, now);
            } catch (org.json.JSONException e) {
                no = true;
            }
            check("that is not \"no warnings\": " + junk, no);
        }
        same("no warnings", 0, WeatherAlerts.read("{\"features\":[]}", now).size());
        same("times", "0 0 0 1798282800000", WeatherAlerts.time("") + " " + WeatherAlerts.time(null) + " " + WeatherAlerts.time("tomorrow") + " " + WeatherAlerts.time("2026-12-26T07:00:00-04:00"));
        Weather.Hour h = Weather.readNow("{\"properties\":{\"timestamp\":\"2026-12-25T15:50:00+00:00\",\"temperature\":{\"value\":7},\"windSpeed\":{\"value\":null},\"windDirection\":{\"value\":null}}}");
        check("half a reading: 44.6 F and no wind", Math.abs(h.tempF - 44.6) < 0.01 && Double.isNaN(h.windMph) && h.from.isEmpty());
        // the outline of a warning, and what it says in few words
        String t = tornado.json().replace("\"geometry\":null", "\"geometry\":{\"type\":\"Polygon\",\"coordinates\":[[[-96,41],[-95,41],[-95,42],[-96,42],[-96,41]]]}");
        WeatherAlerts.Alert a = WeatherAlerts.read("{\"features\":[" + t + "]}", now).get(0);
        same("inside and outside", "true false false", a.inside(41.5, -95.5) + " " + a.inside(41.5, -94.5) + " " + a.inside(40.5, -95.5));
        check("how far: half a degree of longitude at 41.5 are 26 miles, " + a.away(41.5, -94.5), Math.abs(a.away(41.5, -94.5) - 25.9) < 0.3 && a.away(41.5, -95.5) == 0);
        check("one for a whole county: he is in it", l.get(1).shape == null && l.get(1).inside(0, 0));
        same("in few words", "Strong wind and rain.", a.brief());
        a.text = "At 245 PM a storm was near Sample, moving east at 35 mph.\n\nHAZARD...Tornado.\n\nSOURCE...Radar.";
        a.advice = "TAKE COVER NOW!";
        same("a tornado", "Tornado. At 245 PM a storm was near Sample, moving east at 35 mph.\nTAKE COVER NOW!", a.brief());
        for (String g : new String[]{"5", "{}", "{\"type\":\"Polygon\"}", "{\"type\":\"Polygon\",\"coordinates\":[]}", "{\"type\":\"Polygon\",\"coordinates\":[[[1,2],[\"x\",3],[1,1],[2,2]]]}", "{\"type\":\"MultiPolygon\",\"coordinates\":[]}"})
            check("a broken outline is none: " + g, WeatherAlerts.read("{\"features\":[" + tornado.json().replace("\"geometry\":null", "\"geometry\":" + g) + "]}", now).get(0).shape == null);
        check("a broken thermometer", Weather.readNow("{\"properties\":{\"timestamp\":\"2026-12-25T15:50:00+00:00\",\"temperature\":{\"value\":99}}}") == null);
    }

    private static WeatherAlerts.Alert one(W w, long now) throws Exception {
        return WeatherAlerts.read("{\"features\":[" + w.json() + "]}", now).get(0);
    }

    private static void seen() throws Exception {
        long now = BaseTests.noon("2027-05-01");
        WeatherAlerts s = new WeatherAlerts("");
        W w = new W("a1", "Flood Warning", now + 7200000);
        w.vtec = "KZZZ.FL.W.0021";
        WeatherAlerts.Alert a = one(w, now);
        same("the event, not the message", "KZZZ.FL.W.0021", a.key);
        check("new", !s.told(a) && !s.dismissed(a));
        s.tell(a, true, now);
        // the same flood, said again under another number, and longer
        w.id = "a2";
        w.ends += 7200000;
        s = new WeatherAlerts(s.save(now));
        check("an update is the same warning", s.dismissed(one(w, now)));
        w.severity = "Extreme";
        check("a worse one is news", !s.told(one(w, now)));
        // one without such a number is known by the one it takes the place of
        W q = new W("b1", "Special Weather Statement", now + 3600000);
        s.tell(one(q, now), true, now);
        q.id = "b2";
        q.before = "b1";
        check("by its reference", s.dismissed(one(q, now)));
        q.before = "c9";
        check("another one", !s.told(one(q, now)));
        check("kept until it is over", s.save(now + 3600000).contains("FL.W.0021") && !s.save(now + 4 * 24 * 3600000L).contains("FL.W.0021"));
        for (String junk : new String[]{"x", "{}", "{\"key\":5}", "{\"key\":\"K\",\"until\":\"x\"}"}) check("junk goes: " + junk, new WeatherAlerts(junk).save(now).isEmpty());
        s = new WeatherAlerts("");
        for (int i = 0; i < 200; i++) s.tell(one(new W("n" + i, "x", now + 3600000), now), false, now);
        check("not endless", s.save(now).split("\n").length <= 60);
    }

    /** A day with a warning, the page open and closed. */
    private static void normal() {
        FakePrefs p = radio(WeatherAlerts.ALL, "2027-05-01");
        same("no place yet", "Waiting for the GPS.", Weather.why());
        run(120);
        same("nothing is asked without a place", 0, web.asked.size());
        Weather.at(41.123456, -95.987654);
        run(2);
        same("only the warnings, and the place is rounded", "[https://api.weather.gov/alerts/active?point=41.12,-95.99]", web.asked.toString());
        run(3600);
        same("every five minutes, and nothing else", 13, web.asked.size());
        check("little data in an hour: " + web.bytes, web.bytes < 20000);
        W storm = new W("s1", "Severe Thunderstorm Warning", Weather.clock() + 2700000);
        storm.vtec = "KZZZ.SV.W.0100";
        web.warnings.add(storm);
        W frost = new W("s2", "Frost Advisory", Weather.clock() + 36000000);
        frost.severity = "Minor";
        web.warnings.add(frost);
        run(300);
        same("they come up, the serious one first", "[! Severe Thunderstorm Warning, ! Frost Advisory]", came.toString());
        run(900);
        same("once", 2, came.size());
        same("and stay", 2, Weather.showing().size());
        // the radio starts again in between
        String saved = p.getString("weatherSeen", "");
        check("no place in it: " + saved, !saved.contains("41.1") && !saved.contains("95.9"));
        long c = web.clock;
        List<W> w = web.warnings;
        start(new FakePrefs(p.m), "2027-05-01");
        web.clock = c;
        web.warnings.addAll(w);
        Weather.at(41.12, -95.99);
        run(5);
        same("still there, and it does not ring again", "[Severe Thunderstorm Warning, Frost Advisory]", came.toString());
        Weather.dismiss(Weather.showing().get(0));
        run(600);
        same("dismissed is away, and still in the list", "1 2", Weather.showing().size() + " " + Weather.alerts().size());
        came.clear();
        Weather.choice(WeatherAlerts.SERIOUS);
        same("only serious", "Severe Thunderstorm Warning 0", Weather.alerts().get(0).event + " " + Weather.showing().size());
        Weather.choice(WeatherAlerts.ALL);
        run(5);
        Weather.choice(WeatherAlerts.OFF);
        int n = web.count("alerts");
        run(3600);
        same("off: not asked", n, web.count("alerts"));
        check("and none there", Weather.alerts().isEmpty());

        // the page
        web.asked.clear();
        Weather.choice(WeatherAlerts.ALL);
        web.warnings.clear();
        check("switched off, the place was forgotten", Double.isNaN(Weather.lat()));
        Weather.at(41.12, -95.99);
        Weather.page(true);
        run(30);
        Weather.Hour h = Weather.now();
        same("the second station had a reading", "68.0 Light Rain 10.0 W", h.tempF + " " + h.words + " " + Math.round(h.windMph * 10) / 10.0 + " " + h.from);
        same("twelve hours", "12 60.0 10.0 SSW true", Weather.hours().size() + " " + Weather.hours().get(0).tempF + " " + Weather.hours().get(0).windMph + " " + Weather.hours().get(0).from + " " + Double.isNaN(Weather.hours().get(0).rain));
        same("the newest six", 6, Weather.rain.pictures().size());
        same("the oldest first, two minutes apart", 10 * 60000L, Weather.rain.pictures().get(5).at - Weather.rain.pictures().get(0).at);
        check("the roads and the coast lie under it", Weather.rain.under(0) != null && Weather.rain.under(1) != null);
        same("all is well", "", Weather.why());
        int all = web.asked.size();
        run(600);
        check("ten minutes on the page: only what is new, " + (web.asked.size() - all), web.asked.size() - all <= 16);
        same("and no map again", 2, web.count("tigerweb"));
        run(3600);
        check("the hours go on", Weather.hours().get(0).at <= Weather.clock() && Weather.hours().get(0).at + 3600000 > Weather.clock() && Weather.hours().size() == 12);
        Weather.page(false);
        web.asked.clear();
        Weather.page(true);
        run(20);
        check("opened again right after: the pictures are still there and nothing is fetched twice, " + web.asked, Weather.rain.pictures().size() == 6 && web.asked.size() <= 8 && web.count("_bref_") == web.asked.size() - web.count("alerts") - web.count("api.weather"));
        Weather.page(false);
        run(1900);
        web.asked.clear();
        run(3600);
        same("the page is closed, for more than half an hour: only warnings", web.asked.size(), web.count("alerts"));
    }

    /** Off, asleep, no place. */
    private static void nothingWithoutHim() {
        FakePrefs p = radio(-1, "2027-05-01");
        same("how it comes", WeatherAlerts.SERIOUS, Weather.choice());
        Weather.choice(WeatherAlerts.OFF);
        Weather.at(41.12, -95.99);
        run(3600);
        same("off: nothing goes out", 0, web.asked.size());
        start(p, "2027-05-01");
        Weather.at(41.12, -95.99);
        run(3600);
        same("also after a start", 0, web.asked.size());
        Weather.page(true);
        run(60);
        same("the place from before was not remembered", 0, web.asked.size());
        Weather.at(41.12, -95.99);
        run(60);
        check("he looks: then it is asked, but for no warnings", web.asked.size() > 5 && web.count("alerts") == 0);
        Weather.page(false);
        run(2200);
        web.asked.clear();
        check("all of it is gone", Weather.now() == null && Weather.hours().isEmpty() && Weather.rain.pictures().isEmpty() && Double.isNaN(Weather.lat()));
        run(3600);
        same("off again", 0, web.asked.size());
        radio(WeatherAlerts.ALL, "2027-05-01");
        Weather.at(41.12, -95.99);
        CarLink.parked = true;
        run(3600);
        same("the key is off", 0, web.asked.size());
        CarLink.parked = false;
        for (double[] x : new double[][]{{0, 0}, {Double.NaN, 5}, {91, 0}, {5, 200}}) {
            radio(WeatherAlerts.ALL, "2027-05-01");
            Weather.at(x[0], x[1]);
            run(60);
            same("no such place", 0, web.asked.size());
        }
    }

    private static void badDays() {
        // no internet for an hour
        radio(WeatherAlerts.ALL, "2027-05-01");
        web.wrong = "none";
        Weather.at(41.12, -95.99);
        run(3600);
        check("it does not run hot: " + web.asked.size(), web.asked.size() >= 10 && web.asked.size() <= 16);
        same("in words", "No internet right now.", Weather.why());
        web.wrong = "";
        web.warnings.add(new W("s1", "Flood Warning", Weather.clock() + 36000000));
        run(330);
        same("it comes back by itself", "[! Flood Warning] ", came + " " + Weather.why());
        // the page asks at once
        web.wrong = "none";
        run(900);
        int n = web.asked.size();
        web.wrong = "";
        Weather.page(true);
        run(20);
        check("somebody looks: no waiting", web.asked.size() > n + 3 && Weather.now() != null);

        // a warning that ends while there is no internet
        radio(WeatherAlerts.ALL, "2027-05-01");
        web.warnings.add(new W("s1", "Tornado Warning", Weather.clock() + 600000));
        W open = new W("s2", "Something Statement", 0);
        web.warnings.add(open);
        Weather.at(41.12, -95.99);
        run(5);
        web.wrong = "none";
        run(500);
        same("still there", 2, Weather.showing().size());
        run(120);
        same("over is over", "Something Statement", Weather.showing().size() == 1 ? Weather.showing().get(0).event : "?");
        run(3600);
        same("one without an end does not stay for ever", 0, Weather.showing().size());

        // taken back before its time
        radio(WeatherAlerts.ALL, "2027-05-01");
        web.warnings.add(new W("s1", "Tornado Warning", Weather.clock() + 6000000));
        Weather.at(41.12, -95.99);
        run(5);
        web.warnings.clear();
        run(330);
        same("they took it back", 0, Weather.showing().size());

        for (String wrong : new String[]{"login", "500", "empty"}) {
            radio(WeatherAlerts.ALL, "2027-05-01");
            web.warnings.add(new W("s1", "Tornado Warning", Weather.clock() + 6000000));
            Weather.at(41.12, -95.99);
            Weather.page(true);
            run(30);
            web.wrong = wrong;
            run(1200);
            check(wrong + ": what was there stays, " + Weather.why(), Weather.showing().size() == 1 && Weather.now() != null && !Weather.why().isEmpty());
        }

        // no roads: the rain can still be seen
        radio(WeatherAlerts.ALL, "2027-05-01");
        web.noRoads = true;
        Weather.at(41.12, -95.99);
        Weather.page(true);
        run(600);
        check("without roads: " + Weather.why() + web.count("tigerweb"), Weather.rain.pictures().size() == 6 && Weather.why().isEmpty() && web.count("tigerweb") >= 6 && web.count("tigerweb") <= 10);

        // no station has a fresh reading
        radio(WeatherAlerts.ALL, "2027-05-01");
        web.noReading = true;
        Weather.at(41.12, -95.99);
        Weather.page(true);
        run(60);
        same("then the forecast for this hour", 60.0, Weather.now().tempF);

        // another country
        radio(WeatherAlerts.ALL, "2027-05-01");
        web.abroad = true;
        Weather.at(51.5, -0.12);
        Weather.page(true);
        run(1800);
        check("asked once: " + web.asked.size(), web.asked.size() <= 2);
        same("it says so", "Weather only works in the United States.", Weather.why());
        web.abroad = false;
        Weather.at(41.12, -95.99);
        run(30);
        same("back home", "", Weather.why());
        // the answer comes after he has switched it off
        final List<Runnable> late = new ArrayList<Runnable>();
        radio(WeatherAlerts.ALL, "2027-05-01");
        Weather.worker = new java.util.concurrent.Executor() {
            @Override
            public void execute(Runnable r) {
                late.add(r);
            }
        };
        web.warnings.add(new W("s1", "Tornado Warning", Weather.clock() + 6000000));
        Weather.at(41.12, -95.99);
        run(60);
        same("one at a time", 1, late.size());
        Weather.choice(WeatherAlerts.OFF);
        late.get(0).run();
        run(5);
        check("too late", came.isEmpty() && Weather.alerts().isEmpty());
    }

    /** One of their computers has trouble, and the others go on. */
    private static void onePartFails() {
        for (String part : new String[]{"/hourly", "/stations?", "/observations/", "/points/", "/alerts/"}) for (int code : new int[]{500, 0}) {
            radio(WeatherAlerts.ALL, "2027-05-01");
            web.errors.put(part, code);
            Weather.at(41.12, -95.99);
            Weather.page(true);
            run(1800);
            String what = part + " " + code + ": ";
            check(what + "the radar is there, " + web.count("GetMap"), Weather.rain.pictures().size() == 6 && !Weather.oldRadar());
            check(what + "nobody says that there is no internet: " + Weather.why(), !Weather.offline() && !Weather.why().contains("internet"));
            check(what + "it is not asked all the time, " + web.count(part), web.count(part) >= 2 && web.count(part) <= 16);
            same(what + "the forecast", !part.equals("/hourly") && !part.equals("/points/"), !Weather.hours().isEmpty());
            same(what + "the weather now", !part.equals("/points/"), Weather.now() != null);
            if (!part.equals("/observations/")) same(what + "it is said", "The weather service does not answer right now.", Weather.why());
            web.errors.clear();
            Weather.page(true);
            run(330);
            check(what + "and it is over by itself: " + Weather.why(), Weather.why().isEmpty() && Weather.now() != null && !Weather.hours().isEmpty());
        }
        // the radar alone
        radio(WeatherAlerts.ALL, "2027-05-01");
        web.errors.put("opengeo", 500);
        Weather.at(41.12, -95.99);
        Weather.page(true);
        run(1800);
        check("no radar, and all the rest: " + Weather.why(), Weather.oldRadar() && Weather.why().isEmpty() && Weather.now() != null && Weather.hours().size() == 12);
        // the nearest station is gone for good: the next one is asked, and the way there is not looked for again and again
        radio(WeatherAlerts.ALL, "2027-05-01");
        web.errors.put("KZZA", 404);
        Weather.at(41.12, -95.99);
        Weather.page(true);
        run(1800);
        same("the second station", 68.0, Weather.now().tempF);
        check("asked no more than needed: " + web.count("/hourly") + " " + web.count("/points/") + " " + web.count("KZZA"), web.count("/hourly") <= 2 && web.count("/points/") == 1 && web.count("KZZA") <= 3);
    }

    /** Dismissed is dismissed, however often they say it again and longer. */
    private static void longer() {
        FakePrefs p = radio(WeatherAlerts.SERIOUS, "2027-05-01");
        W w = new W("f0", "Flood Warning", web.now() + 6 * 3600000L);
        w.vtec = "KZZZ.FL.W.0021";
        web.warnings.add(w);
        Weather.at(41.12, -95.99);
        run(5);
        Weather.dismiss(Weather.showing().get(0));
        came.clear();
        int writes = p.writes;
        for (int k = 1; k <= 10; k++) {
            for (int m = 0; m < 12; m++) {
                run(3600);
                // the driver is there now and then
                if (m == 5) {
                    w.id = "f" + k;
                    w.ends = web.now() + 18 * 3600000L;
                }
            }
        }
        same("five days with a new end twice a day: it does not ring again", "[]", came.toString());
        same("and is still in the list", "1 0", Weather.alerts().size() + " " + Weather.showing().size());
        check("not written down all the time: " + (p.writes - writes), p.writes - writes <= 12);
        // one without an end
        p = radio(WeatherAlerts.SERIOUS, "2027-05-01");
        web.warnings.add(new W("g0", "Flood Warning", 0));
        Weather.at(41.12, -95.99);
        run(5);
        Weather.dismiss(Weather.showing().get(0));
        came.clear();
        writes = p.writes;
        run(3 * 24 * 3600);
        check("one without an end stays away too: " + came + " " + (p.writes - writes), came.isEmpty() && Weather.showing().isEmpty() && p.writes - writes <= 7);
        // the radio starts with a wrong clock, and he looks at the page before the first answer
        for (String day : new String[]{"2018-07-31", "2035-01-01"}) {
            List<W> there = web.warnings;
            long c = web.clock;
            start(new FakePrefs(p.m), day);
            web.clock = c;
            web.warnings.addAll(there);
            Weather.choice(WeatherAlerts.ALL);
            Weather.choice(WeatherAlerts.SERIOUS);
            Weather.at(41.12, -95.99);
            run(400);
            check("nothing is forgotten by that: " + day + " " + came, came.isEmpty() && Weather.alerts().size() == 1 && Weather.showing().isEmpty());
        }
    }

    /** Over the border with the page open, and back. */
    private static void border() {
        for (boolean page : new boolean[]{true, false}) {
            radio(WeatherAlerts.ALL, "2027-05-01");
            web.warnings.add(new W("s1", "Winter Storm Warning", web.now() + 36000000));
            Weather.at(43.0, -79.0);
            Weather.page(true);
            run(60);
            Weather.page(page);
            same("there", 1, Weather.showing().size());
            web.asked.clear();
            web.abroad = true;
            Weather.at(43.65, -79.38);
            run(3000);
            check("it knows: " + Weather.why(), Weather.outside() && Weather.why().contains("United States") && !Weather.offline());
            check("and the warning is not there any more", Weather.showing().isEmpty() && Weather.now() == null && Weather.hours().isEmpty());
            check("not asked all the time: " + web.asked.size(), web.asked.size() <= 6);
            web.abroad = false;
            Weather.at(43.0, -78.5);
            Weather.page(true);
            run(60);
            check("back again", !Weather.outside() && Weather.now() != null && Weather.showing().size() == 1);
        }
    }

    private static double none() {
        Miles.load(new FakePrefs());
        return Double.NaN;
    }

    /** The odometer, as the car says it. */
    private static void miles(double mi) {
        long v = Math.round(mi * 1.609344 * 64);
        Miles.heard(new int[]{0xC8, 0x7B, 0x60, 0x01, (int) (v >> 24 & 255), (int) (v >> 16 & 255), (int) (v >> 8 & 255), (int) (v & 255)});
    }

    /** They have no forecast for a place, or say so once: the warnings have nothing to do with that. */
    private static void noForecast() {
        // never one here
        radio(WeatherAlerts.ALL, "2027-05-01");
        web.warnings.add(new W("s1", "Tornado Warning", web.now() + 36000000));
        web.errors.put("/points/", 404);
        Weather.at(41.12, -95.99);
        Weather.page(true);
        run(60);
        same("the warning is there", 1, Weather.showing().size());
        same("in words", "The weather service has no forecast for this place.", Weather.why());
        web.warnings.add(new W("s2", "Flood Warning", web.now() + 36000000));
        run(330);
        same("and new ones come", 2, Weather.showing().size());
        check("the radar runs", Weather.rain.pictures().size() == 6);
        run(3000);
        check("the place is not asked all the time: " + web.count("/points/"), web.count("/points/") <= 2);
        run(3600);
        web.errors.clear();
        run(3700);
        check("there is one after all", Weather.why().isEmpty() && Weather.now() != null);
        // there was one, and suddenly there is none: that is trouble, and what is there stays
        web.errors.put("/hourly", 404);
        web.errors.put("/points/", 404);
        run(3700);
        check("still there: " + Weather.why(), Weather.showing().size() == 2 && !Weather.hours().isEmpty() && !Weather.outside() && Weather.why().contains("does not answer"));
        // 400 with other words is an error like others
        radio(WeatherAlerts.ALL, "2027-05-01");
        web.warnings.add(new W("s1", "Tornado Warning", web.now() + 36000000));
        Weather.at(41.12, -95.99);
        run(5);
        web.errors.put("/alerts/", 400);
        run(1200);
        check("the warning stays", Weather.showing().size() == 1 && !Weather.outside());
        web.errors.clear();
        web.warnings.add(new W("s2", "Flood Warning", web.now() + 36000000));
        run(330);
        same("and it goes on", 2, Weather.showing().size());
        // the forecast's address is gone, and they send him there again and again
        radio(WeatherAlerts.ALL, "2027-05-01");
        web.errors.put("/hourly", 404);
        Weather.at(41.12, -95.99);
        Weather.page(true);
        run(1800);
        check("not in a circle: " + web.count("/hourly") + " " + web.count("/points/"), web.count("/hourly") <= 9 && web.count("/points/") <= 10);
        check("and the rest is there", Weather.now() != null && Weather.rain.pictures().size() == 6);
        // the only word of a station is not asked anew each time
        check("the station too: " + web.count("KZZB"), web.count("KZZB") <= 4);
    }

    /** A wrong time in one answer ends no warning, and brings none back. */
    private static void timeIsChecked() {
        final long day = 24 * 3600000L;
        FakePrefs p = radio(WeatherAlerts.ALL, "2027-05-01");
        web.warnings.add(new W("s1", "Tornado Warning", web.now() + 7200000));
        web.warnings.add(new W("s2", "Flood Warning", web.now() + 7200000));
        Weather.at(41.12, -95.99);
        Weather.page(true);
        run(30);
        Weather.dismiss(Weather.showing().get(1));
        came.clear();
        for (long off : new long[]{40 * day, -40 * day}) {
            web.radarOff = off;
            run(900);
            check("the radar's clock is not asked", Math.abs(Weather.clock() - web.now()) < 2000 && Weather.showing().size() == 1);
            web.radarOff = 0;
            // one answer of theirs out of somebody's store, and the next one is right again
            Weather.page(false);
            int n = web.count("alerts");
            web.dateOff = off;
            while (web.count("alerts") == n) run(1);
            web.dateOff = 0;
            run(400);
            check("one odd answer: " + came, Math.abs(Weather.clock() - web.now()) < 2000 && Weather.showing().size() == 1 && Weather.alerts().size() == 2 && came.isEmpty());
            check("he has dismissed the other one", p.getString("weatherSeen", "").contains("away"));
            Weather.page(true);
        }
        // a hotspot's login page, with a clock of its own
        web.wrong = "login";
        web.dateOff = 40 * day;
        run(1200);
        check("not theirs, not their time", Math.abs(Weather.clock() - web.now()) < 2000 && Weather.showing().size() == 1);
        // also when it is the first one that answers at all
        radio(WeatherAlerts.ALL, "2027-05-01");
        web.wrong = "login";
        web.dateOff = 40 * day;
        Weather.at(41.12, -95.99);
        run(5);
        check("nor from the start", Math.abs(Weather.clock() - web.now()) < 2000);
        // said twice it counts: the first one ever was the wrong one
        radio(WeatherAlerts.ALL, "2027-05-01");
        web.dateOff = -40 * day;
        Weather.at(41.12, -95.99);
        run(5);
        web.dateOff = 0;
        run(700);
        check("it finds its way", Math.abs(Weather.clock() - web.now()) < 2000);
    }

    /** What was for later is now: that is news, however serious it was called before. */
    private static void worse() throws Exception {
        radio(WeatherAlerts.ALL, "2027-05-01");
        W w = new W("t1", "Tornado Watch", web.now() + 36000000);
        w.vtec = "KZZZ.TO.A.0009";
        w.urgency = "Future";
        web.warnings.add(w);
        Weather.at(41.12, -95.99);
        run(5);
        Weather.dismiss(Weather.showing().get(0));
        run(330);
        same("dismissed", "[! Tornado Watch] 0", came + " " + Weather.showing().size());
        w.id = "t2";
        w.urgency = "Immediate";
        run(330);
        same("now it is here: it rings again", "[! Tornado Watch, ! Tornado Watch] 1", came + " " + Weather.showing().size());
        Weather.dismiss(Weather.showing().get(0));
        for (String u : new String[]{"Expected", "Immediate", "Future", "Immediate"}) {
            w.id += "x";
            w.ends += 60000;
            w.urgency = u;
            run(330);
        }
        same("once, however it goes on", "2 0", came.size() + " " + Weather.showing().size());
        // the end is further away than anything is remembered, and its own number is very long
        StringBuilder b = new StringBuilder("n");
        for (int i = 0; i < 450; i++) b.append(i % 10);
        for (int k = 0; k < 2; k++) {
            FakePrefs p = radio(WeatherAlerts.ALL, "2027-05-01");
            web.warnings.add(w = new W(k == 0 ? "far" : b.toString(), "Flood Warning", web.now() + (k == 0 ? 200 : 1) * 24 * 3600000L));
            Weather.at(41.12, -95.99);
            run(5);
            Weather.dismiss(Weather.showing().get(0));
            int writes = p.writes;
            run(7200);
            same("dismissed is dismissed", "1 0", came.size() + " " + Weather.showing().size());
            check("and not written down all the time: " + (p.writes - writes), p.writes - writes <= 1);
            List<W> there = web.warnings;
            long c = web.clock;
            start(new FakePrefs(p.m), "2027-05-01");
            web.clock = c;
            web.warnings.addAll(there);
            Weather.at(41.12, -95.99);
            run(330);
            same("also after a start", "0 0", came.size() + " " + Weather.showing().size());
        }
    }

    /** It came before there was a screen to show it: it has not rung yet. */
    private static void beforeTheScreen() {
        radio(WeatherAlerts.ALL, "2027-05-01");
        final Weather.Listener[] screen = new Weather.Listener[1];
        screen[0] = new Weather.Listener() {
            @Override
            public void came(WeatherAlerts.Alert a, boolean first) {
                came.add((first ? "! " : "") + a.event);
            }

            @Override
            public void changed() {
            }
        };
        Weather.listen(null);
        web.warnings.add(new W("s1", "Tornado Warning", web.now() + 36000000));
        Weather.at(41.12, -95.99);
        run(400);
        check("nobody there", came.isEmpty() && Weather.showing().size() == 1);
        Weather.listen(screen[0]);
        run(5);
        same("now it rings", "[! Tornado Warning]", came.toString());
        run(700);
        same("once", 1, came.size());
        // another screen, for instance after the settings came back
        Weather.listen(null);
        Weather.listen(screen[0]);
        run(5);
        same("a new screen shows it, and it does not ring again", "[! Tornado Warning, Tornado Warning]", came.toString());
    }

    /** The GPS is not heard any more. */
    private static void withoutGps() {
        for (boolean cable : new boolean[]{true, false}) {
            none();
            radio(WeatherAlerts.ALL, "2027-05-01");
            if (cable) miles(50000);
            web.warnings.add(new W("s1", "Tornado Warning", web.now() + 36000000));
            Weather.at(41.12, -95.99);
            Weather.page(true);
            run(5);
            gps = false;
            run(3000);
            check("not long enough, or not driven", !Weather.lost() && Weather.why().isEmpty());
            if (cable) {
                run(4 * 3600);
                check("the car stands: it is still there", !Weather.lost() && Weather.why().isEmpty());
                miles(50004);
                check("a few miles", !Weather.lost());
                miles(50006);
            } else run(700);
            check("it does not know where it is", Weather.lost());
            same("in words", "No GPS yet. Is its antenna plugged in?", Weather.why());
            int n = web.asked.size();
            web.warnings.add(new W("s2", "Flood Warning", web.now() + 36000000));
            run(1800);
            same("nothing is asked for a place it has left", n, web.asked.size());
            same("what was said is not taken back", 1, Weather.showing().size());
            gps = true;
            Weather.at(41.5, -95.99);
            run(5);
            check("heard again: at once", !Weather.lost() && Weather.showing().size() == 2 && Weather.why().isEmpty());
        }
        none();
    }

    /** The antenna is not plugged in, or Android has it switched off: that is not "waiting" for ever. */
    private static void noAntenna() {
        radio(WeatherAlerts.SERIOUS, "2027-05-01");
        Weather.page(true);
        run(170);
        same("it takes a while", "Waiting for the GPS.", Weather.why());
        same("nothing to say about the alerts yet", "", Weather.deaf());
        run(20);
        same("after three minutes", "No GPS yet. Is its antenna plugged in?", Weather.why());
        same("in the box too", "No GPS yet. Is its antenna plugged in?", Weather.noRadar());
        same("the storm alerts don't work either", "no GPS", Weather.deaf());
        Weather.gpsOff = true;
        same("switched off", "Location is off in Android's settings. location is off", Weather.why() + " " + Weather.deaf());
        Weather.gpsOff = false;
        Weather.at(41.12, -95.99);
        run(5);
        same("there it is", " ", Weather.why() + " " + Weather.deaf());
        // it was heard all the time, only nobody needed it
        radio(WeatherAlerts.OFF, "2027-05-01");
        for (int i = 0; i < 40; i++) {
            Weather.at(41.12, -95.99);
            run(10);
        }
        same("off: nothing to say", "", Weather.deaf());
        Weather.choice(WeatherAlerts.SERIOUS);
        same("switched on again", "", Weather.deaf());
    }

    /** Without internet the car leaves a warning behind. */
    private static void farBehind() {
        for (int shape = 0; shape < 2; shape++) {
            radio(WeatherAlerts.ALL, "2027-05-01");
            final String area = shape == 1 ? "\"geometry\":{\"type\":\"Polygon\",\"coordinates\":[[[-96.1,41],[-95.9,41],[-95.9,41.2],[-96.1,41.2],[-96.1,41]]]}" : "\"geometry\":null";
            final W w = new W("t1", "Tornado Warning", web.now() + 36000000);
            web.warnings.add(new W("t1", "Tornado Warning", web.now() + 36000000) {
                @Override
                String json() {
                    return w.json().replace("\"geometry\":null", area);
                }
            });
            Weather.at(41.12, -95.99);
            run(5);
            same("there", 1, Weather.showing().size());
            web.wrong = "none";
            // 69 miles are a degree of latitude: ten miles on
            double la = 41.12;
            for (int i = 0; i < 40; i++) {
                Weather.at(la += 0.0036, -95.99);
                run(15);
            }
            same("ten miles on: it stays", 1, Weather.showing().size());
            for (int i = 0; i < 70; i++) {
                Weather.at(la += 0.0036, -95.99);
                run(15);
            }
            // whole counties have no outline, and some are wider than that
            same("27 miles on: only the one with an outline goes, outline " + shape, 1 - shape, Weather.showing().size());
            same("and whether the car is in it is not said there, outline " + shape, false, Weather.asked());
            // back in it with the internet back: it is news no more, but there
            came.clear();
            web.wrong = "";
            Weather.at(41.12, -95.99);
            run(330);
            same("back again", shape == 1 ? "[Tornado Warning]" : "[]", came.toString());
            check("asked for here", Weather.showing().size() == 1 && Weather.asked());
        }
        // one for whole counties, and he leaves for good: it has its own end, and the next answer is about where he is
        for (int back = 0; back < 2; back++) {
            radio(WeatherAlerts.ALL, "2027-05-01");
            web.warnings.add(new W("t1", "Flood Warning", web.now() + 3 * 3600000));
            Weather.at(41.12, -95.99);
            run(5);
            web.wrong = "none";
            double la = 41.12;
            for (int i = 0; i < 480; i++) {
                Weather.at(la += 0.0036, -95.99);
                run(15);
            }
            same("two hours and 119 miles on, without internet: it may still count", 1, Weather.showing().size());
            if (back == 0) {
                run(3500);
                same("until its end", 1, Weather.showing().size());
                run(200);
            } else {
                web.warnings.clear();
                web.wrong = "";
                run(330);
            }
            same("then it is gone, " + (back == 0 ? "by its own end" : "with the next answer"), 0, Weather.alerts().size());
        }
        // whoever stands still keeps it
        radio(WeatherAlerts.ALL, "2027-05-01");
        web.warnings.add(new W("t1", "Tornado Warning", web.now() + 36000000));
        Weather.at(41.12, -95.99);
        run(5);
        web.wrong = "none";
        run(7200);
        same("two hours without internet, and not driven", 1, Weather.showing().size());
    }

    /** A question about storms never waits behind pictures, however slow they are. */
    private static void stormsFirst() {
        final String storms = "/alerts/";
        // the page is opened, nothing is there yet, and all of it is slow
        radio(WeatherAlerts.SERIOUS, "2027-05-01");
        for (String s : new String[]{"opengeo", "tigerweb"}) web.slow.put(s, 40000);
        web.slow.put("api.weather", 1000);
        web.warnings.add(new W("t1", "Tornado Warning", web.now() + 36000000));
        Weather.page(true);
        Weather.at(41.12, -95.99);
        run(2);
        check("first of all: " + web.asked, web.asked.get(0).contains(storms));
        same("and there it is", 1, Weather.showing().size());
        most("the page is opened", 2);
        // the radio is still looking for the roads among its files
        radio(WeatherAlerts.SERIOUS, "2027-05-01");
        Weather.files = new MapFiles(new java.io.File("nowhere"));
        Weather.quick = new java.util.concurrent.Executor() {
            @Override
            public void execute(Runnable r) {
            }
        };
        Weather.page(true);
        Weather.at(41.12, -95.99);
        run(2);
        same("nor for that", 1, web.count(storms));
        // due again while pictures come in all the time: the first line that gets free is for it
        radio(WeatherAlerts.SERIOUS, "2027-05-01");
        web.slow.put("api.weather", 1000);
        Weather.page(true);
        Weather.at(41.12, -95.99);
        run(30);
        for (String s : new String[]{"opengeo", "tigerweb"}) web.slow.put(s, 40000);
        int longest = 0;
        for (int i = 0; i < 8; i++) {
            // a minute after the last time, and then 41 miles at once: it is due, and all pictures are for another place
            run(75);
            int n = web.count(storms), s = 0;
            Weather.at(41.12 + 0.6 * (i + 1), -95.99);
            while (web.count(storms) == n && s < 300) {
                run(1);
                s++;
            }
            longest = Math.max(longest, s);
        }
        check("never longer than one picture takes: " + longest, longest <= 41);
        most("all the time", 2);
    }

    /** The storm alerts are on and can't come: there is a word for it. And only the radar being silent is not "no internet". */
    private static void deaf() {
        radio(WeatherAlerts.SERIOUS, "2027-05-01");
        Weather.at(41.12, -95.99);
        run(60);
        same("all is well", "", Weather.deaf());
        web.wrong = "none";
        run(400);
        same("no internet", "no internet", Weather.deaf());
        web.wrong = "500";
        run(400);
        same("their fault", "the weather service does not answer", Weather.deaf());
        web.wrong = "";
        run(400);
        same("again", "", Weather.deaf());
        web.abroad = true;
        Weather.at(43.65, -79.38);
        run(400);
        same("another country", "they only come in the United States", Weather.deaf());
        // the radar and the roads are silent, the forecast is a minute old
        radio(WeatherAlerts.SERIOUS, "2027-05-01");
        web.errors.put("opengeo", 0);
        web.errors.put("tigerweb", 0);
        Weather.at(41.12, -95.99);
        Weather.page(true);
        boolean off = false;
        for (int i = 0; i < 1200; i++) {
            run(1);
            off |= Weather.offline();
        }
        check("nobody says that there is no internet", !off && Weather.why().isEmpty() && Weather.now() != null);
        same("only the radar", "The radar does not answer right now.", Weather.noRadar());
    }

    /** The radio has slept with the forecast of the evening: until the first answer it says from when that is. */
    private static void morning() {
        radio(WeatherAlerts.SERIOUS, "2027-05-01");
        Weather.at(41.12, -95.99);
        Weather.page(true);
        run(60);
        check("fresh", !Weather.old());
        run(7200);
        check("also after two hours in front", !Weather.old());
        Weather.page(false);
        long d = Today.pretend;
        SystemClock.now += 10 * 3600000L;
        Today.pretend = d + 10 * 3600000L;
        check("the next morning", Weather.old() && !Weather.hours().isEmpty());
        Weather.at(41.12, -95.99);
        Weather.page(true);
        run(5);
        check("and then the new one", !Weather.old());
    }

    /** A list in which nothing makes sense does not say that all is well. */
    private static void unreadable() throws Exception {
        long now = BaseTests.noon("2027-05-01");
        for (String junk : new String[]{"{\"features\":[5]}", "{\"features\":[{}]}", "{\"features\":[{\"properties\":null},{\"properties\":{\"status\":\"Actual\"}}]}", "{\"features\":[{\"properties\":{\"id\":\"x\",\"event\":\"y\"}}]}"}) {
            boolean no = false;
            try {
                WeatherAlerts.read(junk, now);
            } catch (org.json.JSONException e) {
                no = true;
            }
            check("not \"no warnings\": " + junk, no);
        }
        W test = new W("x1", "Test", now + 1000000), over = new W("x2", "Flood Warning", now - 5);
        test.status = "Test";
        same("one that can be read and does not count is an answer", 0, WeatherAlerts.read("{\"features\":[" + test.json() + "," + over.json() + "]}", now).size());
    }

    /** No station has anything any more: the forecast goes on, hour after hour. */
    private static void olderAndOlder() {
        radio(WeatherAlerts.ALL, "2027-05-01");
        web.errors.put("/observations/", 404);
        Weather.at(41.12, -95.99);
        Weather.page(true);
        run(60);
        same("this hour", 60.0, Weather.now().tempF);
        long at = Weather.now().at;
        run(3 * 3600);
        check("three hours on it is another one", Weather.now().at > at && Weather.now().at <= Weather.clock());
        // there was one
        radio(WeatherAlerts.ALL, "2027-05-01");
        Weather.at(41.12, -95.99);
        Weather.page(true);
        run(60);
        same("measured", 68.0, Weather.now().tempF);
        web.errors.put("/observations/", 404);
        run(3600);
        same("an hour later it still counts", 68.0, Weather.now().tempF);
        run(3600);
        check("then the forecast", Weather.now().tempF != 68.0);
        // on to another place whose stations say nothing
        web.errors.clear();
        run(1000);
        same("measured again", 68.0, Weather.now().tempF);
        web.errors.put("/observations/", 404);
        Weather.at(42.12, -95.99);
        run(60);
        check("what was measured 69 miles away is not the weather here", Weather.now().tempF != 68.0);
    }

    /** A box without a map says why, and what to do. */
    private static void emptyRadar() {
        radio(WeatherAlerts.ALL, "2027-05-01");
        Weather.page(true);
        Weather.mayKnow = false;
        same("not allowed", "The launcher may not see where the car is.\nTap to allow it.", Weather.noRadar());
        Weather.mayKnow = true;
        same("not known yet", "Waiting for the GPS.", Weather.noRadar());
        Weather.at(41.12, -95.99);
        same("it is coming", "One moment...", Weather.noRadar());
        run(60);
        same("there it is", "", Weather.noRadar());
        web.wrong = "none";
        run(600);
        same("the internet is gone: the old one is still there", "", Weather.noRadar());
        // never one
        radio(WeatherAlerts.ALL, "2027-05-01");
        web.wrong = "none";
        Weather.at(41.12, -95.99);
        Weather.page(true);
        run(600);
        same("no internet", "No internet right now.\nIt shows up when the radio has internet.", Weather.noRadar());
        radio(WeatherAlerts.ALL, "2018-07-31");
        web.wrong = "none";
        Weather.at(41.12, -95.99);
        Weather.page(true);
        run(600);
        same("a clock that is wrong", "The radio's clock is wrong. Set it to see the weather.", Weather.noRadar());
        radio(WeatherAlerts.ALL, "2027-05-01");
        web.errors.put("opengeo", 500);
        web.noRoads = true;
        Weather.at(41.12, -95.99);
        Weather.page(true);
        run(600);
        same("only the radar has trouble", "The radar does not answer right now.", Weather.noRadar());
        radio(WeatherAlerts.ALL, "2027-05-01");
        web.abroad = true;
        Weather.at(43.65, -79.38);
        Weather.page(true);
        run(60);
        same("another country, also right behind the border", "Weather only works in the United States.", Weather.noRadar());
        radio(WeatherAlerts.OFF, "2027-05-01");
        web.abroad = true;
        Weather.page(true);
        Weather.at(51.5, -0.12);
        run(60);
        same("and far away", "There is no radar for this place.", Weather.noRadar());
    }

    /** the small box on the page */
    private static String box() {
        return Weather.onRadar(420, 372, false);
    }

    /** Never more than so many questions at the same time, and of each kind only one. */
    private static void most(String what, int n) {
        int all = 0, same = 0;
        for (long[] a : web.times) {
            int k = 0, s = 0;
            // both ends count: an answer and the next question are the same millisecond here
            for (long[] o : web.times) if (o[0] <= a[0] && (o[1] > a[0] || o == a)) {
                k++;
                if (o[2] == a[2]) s++;
            }
            all = Math.max(all, k);
            same = Math.max(same, s);
        }
        check(what + ": at most " + n + " at a time, " + all, all <= n);
        same(what + ": one of each kind", 1, same);
    }

    /** How many seconds until this was asked for so many times in all. */
    private static int until(String part, int times) {
        int s = 0;
        while (web.count(part) < times && s < 3600) {
            run(1);
            s++;
        }
        return s;
    }

    private static int notes(String part) {
        int n = 0;
        for (String s : Journal.notes) if (s.startsWith("weather: " + part)) n++;
        return n;
    }

    /** The roads don't come at once: they are asked for again like everything else, and nothing waits for them. */
    private static void roads() {
        final String roads = "Transportation", coast = "State_County";
        for (int code : new int[]{0, 503}) {
            String what = "roads, " + code + ": ";
            Journal.notes = new ArrayList<String>();
            radio(WeatherAlerts.ALL, "2027-05-01");
            web.errors.put(roads, code);
            Weather.at(41.12, -95.99);
            Weather.page(true);
            run(10);
            same(what + "asked once", 1, web.count(roads));
            check(what + "the rest is there", Weather.rain.pictures().size() == 6 && Weather.rain.under(0) == null && Weather.rain.under(1) != null);
            same(what + "in words", "The road map is still loading.", box());
            same(what + "on the large map too", "The road map is still loading.", Weather.onRadar(944, 416, false));
            same(what + "that is not the box without a map", "", Weather.noRadar());
            same(what + "and nothing else is wrong", " false false", Weather.why() + " " + Weather.offline() + " " + Weather.oldRadar());
            same(what + "one line in the journal", 1, notes("no road map, " + (code == 0 ? "IOException" : "error 503")));
            // it looks every 15 seconds for what is due
            int s = 10 + until(roads, 2);
            check(what + "again after half a minute: " + s, s >= 30 && s <= 50);
            web.errors.clear();
            s = until(roads, 3);
            check(what + "and after another minute it comes: " + s, s >= 60 && s <= 75);
            run(1);
            check(what + "there it is", Weather.rain.under(0) != null);
            same(what + "nothing more to say", "", box());
            same(what + "said once, and that it is over", "1 1", notes("no road map") + " " + notes("road map again"));
            run(1800);
            same(what + "it stays", 3, web.count(roads));
        }
        // it never comes: the pauses grow to five minutes, and new rain comes in all the time
        radio(WeatherAlerts.ALL, "2027-05-01");
        web.errors.put("tigerweb", 0);
        Weather.at(41.12, -95.99);
        Weather.page(true);
        run(3600);
        check("an hour without: " + web.count(roads) + " " + web.count(coast), web.count(roads) >= 12 && web.count(roads) <= 16 && web.count(coast) >= 12 && web.count(coast) <= 16);
        check("the rain is as new as ever: " + (Weather.clock() - Weather.rain.pictures().get(5).at) / 1000, Weather.rain.pictures().size() == 6 && Weather.clock() - Weather.rain.pictures().get(5).at < 9 * 60000L);
        check("nobody says that there is no internet", !Weather.offline() && Weather.why().isEmpty() && !Weather.oldRadar());
        // he opens it again: a try now
        int n = web.count(roads);
        web.errors.clear();
        Weather.page(false);
        Weather.page(true);
        run(5);
        check("somebody looks: no waiting", web.count(roads) == n + 1 && Weather.rain.under(0) != null && Weather.rain.under(1) != null);

        // their server lets everybody wait 45 seconds and then says nothing: the rain and the sky don't wait for it
        radio(WeatherAlerts.ALL, "2027-05-01");
        web.errors.put("tigerweb", 0);
        web.slow.put("tigerweb", 45000);
        web.slow.put("api.weather", 1000);
        web.slow.put("opengeo", 1000);
        Weather.at(41.12, -95.99);
        Weather.page(true);
        run(14);
        same("all of it is there, and the roads are still asked for", "6 true 1", Weather.rain.pictures().size() + " " + (Weather.now() != null) + " " + web.count("tigerweb"));
        run(1200);
        check("they get their turns: " + web.count(roads) + " " + web.count(coast), web.count(roads) >= 3 && web.count(coast) >= 3);
        check("nobody says that there is no internet", !Weather.offline());
        most("a slow one", 2);

        // it came and can't be read: the next one would hardly be better, so it has time
        radio(WeatherAlerts.ALL, "2027-05-01");
        Weather.at(41.12, -95.99);
        Weather.page(true);
        run(30);
        Weather.broken(Weather.rain.box().key(), 0, 0);
        run(500);
        same("not again so soon", 1, web.count(roads));
        same("but it is said", "The road map is still loading.", box());
        run(130);
        same("ten minutes later", "2 ", web.count(roads) + " " + box());
        // the internet goes in the middle
        radio(WeatherAlerts.ALL, "2027-05-01");
        web.errors.put(roads, 0);
        Weather.at(41.12, -95.99);
        Weather.page(true);
        run(10);
        web.wrong = "none";
        run(900);
        same("without internet", "No road map without internet.", box());
        web.wrong = "";
        web.errors.clear();
        run(330);
        check("it comes by itself", Weather.rain.under(0) != null && !Weather.offline());
        same("and the words go", "", box());
        Journal.notes = null;
    }

    /** As if it had been unpacked: rain in so many points, from this one on to the right. Points of the picture. */
    private static void look(RainMap.Picture p, int x, int y, int many) {
        RainFrame f = new RainFrame();
        for (int j = 0; j < 384; j++) {
            int[] row = new int[780];
            // clear glass can have a color too
            Arrays.fill(row, 0x00ffffff);
            if (j == y) for (int i = 0; i < many; i++) row[x + i] = 0xff566ca4;
            f.row(j, row);
        }
        Weather.rain.counted(Weather.rain.box().key(), p.at, f.squares);
    }

    /** An empty map says that there is no rain, and only then. */
    private static void noRain() {
        radio(WeatherAlerts.ALL, "2027-05-01");
        Weather.at(41.12, -95.99);
        Weather.page(true);
        same("no map yet: its own words", "", box());
        run(30);
        List<RainMap.Picture> l = Weather.rain.pictures();
        same("nobody has looked at the pictures yet", "", box());
        look(l.get(5), 0, 0, 0);
        same("the newest one is clear", "No rain near you.", box());
        for (RainMap.Picture p : l) look(p, 0, 0, 0);
        same("all are", "No rain near you. | No rain near you.", box() + " | " + Weather.onRadar(944, 416, false));
        look(l.get(5), 390, 192, 5);
        same("a few points in a clear sky", "No rain near you.", box());
        look(l.get(5), 390, 192, 12);
        same("a shower at the car", "", box());
        look(l.get(5), 0, 0, 0);
        look(l.get(0), 390, 192, 12);
        same("it has just gone, and is still seen in the oldest one", "", box());
        // the car stands up to 20 miles beside the middle; the small box shows 87 miles to each side, the large one 196
        look(l.get(0), 40, 192, 40);
        same("far in the west: not in the small box, and seen on the large one", "No rain near you. | ", box() + " | " + Weather.onRadar(944, 416, false));
        look(l.get(0), 390, 2, 40);
        same("beyond the upper edge of the small one", "No rain near you.", box());
        look(l.get(0), 0, 0, 0);
        // today: no roads and no rain, that is an empty box
        web.errors.put("Transportation", 0);
        Weather.at(43.12, -95.99);
        run(30);
        same("another piece of the map, nobody has looked yet", "The road map is still loading.", box());
        for (RainMap.Picture p : Weather.rain.pictures()) look(p, 0, 0, 0);
        same("both", "No rain near you.\nThe road map is still loading.", box());
        web.errors.clear();
        run(60);
        same("the roads are there", "No rain near you.", box());
        // what was looked at for another piece doesn't count
        byte[] squares = new byte[RainFrame.ACROSS * RainFrame.DOWN];
        Arrays.fill(squares, (byte) 9);
        Weather.rain.counted("conus 1 2", Weather.rain.pictures().get(5).at, squares);
        same("not this one", "No rain near you.", box());
        // a newer one is there and nobody has looked at it: it may be full of rain
        long newest = Weather.rain.pictures().get(5).at;
        int s = 0;
        while (Weather.rain.pictures().get(5).at == newest && s++ < 400) run(1);
        same("nothing is said about one nobody has looked at", "", box());
        look(Weather.rain.pictures().get(5), 390, 192, 40);
        same("it rains", "", box());
        look(Weather.rain.pictures().get(5), 0, 0, 0);
        same("it does not", "No rain near you.", box());
        // it can't be read: then the one before it is the newest
        for (RainMap.Picture p : Weather.rain.pictures()) look(p, 0, 0, 0);
        Weather.broken(Weather.rain.box().key(), -1, Weather.rain.pictures().get(5).at);
        same("the one before", "No rain near you.", box());
        // half an hour without internet: what was is not what is
        web.wrong = "none";
        run(600);
        same("ten minutes", "No rain near you.", box());
        run(1500);
        same("half an hour", "There was no rain near you.", box());
        web.wrong = "";
        run(400);
        same("all new, and not looked at", "", box());
        // the GPS is not heard any more: nobody knows where near is
        none();
        radio(WeatherAlerts.ALL, "2027-05-01");
        miles(50000);
        Weather.at(41.12, -95.99);
        Weather.page(true);
        run(30);
        look(Weather.rain.pictures().get(5), 0, 0, 0);
        same("known", "No rain near you.", box());
        gps = false;
        miles(50006);
        same("not known", "true ", Weather.lost() + " " + box());
        gps = true;
        none();
        // the map is there and the radar is not: that must not look like a clear sky
        radio(WeatherAlerts.ALL, "2027-05-01");
        Weather.at(41.12, -95.99);
        Weather.page(true);
        run(30);
        Weather.page(false);
        run(3600);
        web.errors.put("GetMap", 0);
        Weather.page(true);
        run(5);
        same("it is coming", "0 One moment...", Weather.rain.pictures().size() + " " + box());
        run(300);
        same("it is not", "The radar does not answer right now.", box());
        web.errors.clear();
        run(330);
        same("there it is", "6 ", Weather.rain.pictures().size() + " " + box());
    }

    private static final String TIMES = "GetCapabilities", PICTURE = "GetMap";

    /** Once he has looked the newest picture is kept fresh, and nothing else; at the start there is nothing at all. */
    private static void background() {
        final boolean[] spare = {true};
        radio(WeatherAlerts.SERIOUS, "2027-05-01");
        Weather.at(41.12, -95.99);
        run(3600);
        same("nothing but the warnings before he has opened the page", web.asked.size(), web.count("alerts"));
        Weather.car = new Weather.Car() {
            @Override
            public boolean spare() {
                return spare[0];
            }
        };
        web.rain = 140000;
        Weather.page(true);
        run(30);
        check("a wet day, all six: " + Weather.rain.bytes(), Weather.rain.pictures().size() == 6 && Weather.rain.bytes() > 840000 && Weather.rain.bytes() <= 1500000);
        Weather.page(false);
        same("closed: the newest one stays, with the roads", "1 true true", Weather.rain.pictures().size() + " " + (Weather.rain.under(0) != null) + " " + (Weather.rain.under(1) != null));
        check("less than half a megabyte: " + Weather.rain.bytes(), Weather.rain.bytes() < 500000);
        web.asked.clear();
        web.times.clear();
        run(1500);
        same("25 minutes: five times, five pictures, and the warnings", "5 5 5", web.count(TIMES) + " " + web.count(PICTURE) + " " + web.count("alerts"));
        same("nothing else", 15, web.asked.size());
        most("in the background", 1);
        check("it is fresh: " + (Weather.clock() - Weather.rain.pictures().get(0).at) / 1000, Weather.rain.pictures().size() == 1 && Weather.clock() - Weather.rain.pictures().get(0).at < 8 * 60000L);
        // he looks again: there before anything is asked
        web.asked.clear();
        Weather.page(true);
        same("at once", "1 ", Weather.rain.pictures().size() + " " + Weather.noRadar());
        run(20);
        same("and the older ones join", "6 0", Weather.rain.pictures().size() + " " + web.count("tigerweb"));
        // half an hour later nobody has looked again
        Weather.page(false);
        run(1820);
        check("it has stopped, and is gone", Weather.rain.pictures().isEmpty() && Weather.rain.bytes() == 0);
        web.asked.clear();
        run(3600);
        same("only warnings again", web.asked.size(), web.count("alerts"));
        check("the place is still known for them", !Double.isNaN(Weather.lat()));

        // a test of the car, Track, no memory
        Weather.page(true);
        run(20);
        Weather.page(false);
        spare[0] = false;
        web.asked.clear();
        run(1200);
        same("nothing while the radio has something better to do", 0, web.count("opengeo"));
        spare[0] = true;
        run(16);
        same("and then it goes on", "1 1", web.count(TIMES) + " " + web.count(PICTURE));
        // Android needs the memory
        Weather.little();
        check("let go", Weather.rain.bytes() == 0);
        web.asked.clear();
        run(1200);
        same("until he looks again", 0, web.count("opengeo"));
        Weather.page(true);
        run(20);
        Weather.little();
        same("what he looks at stays", 6, Weather.rain.pictures().size());

        // the radar's server is silent: longer and longer
        Weather.page(false);
        web.errors.put("opengeo", 0);
        web.asked.clear();
        run(1700);
        check("not all the time: " + web.count("opengeo"), web.count("opengeo") >= 5 && web.count("opengeo") <= 9);
        web.errors.clear();

        // the key goes off, with the page closed and with the page open
        for (boolean open : new boolean[]{false, true}) {
            radio(WeatherAlerts.SERIOUS, "2027-05-01");
            Weather.at(41.12, -95.99);
            Weather.page(true);
            run(20);
            if (!open) Weather.page(false);
            CarLink.parked = true;
            Weather.sleeps();
            check("all let go", Weather.rain.bytes() == 0 && Weather.rain.pictures().isEmpty());
            web.asked.clear();
            run(3600);
            same("nothing while it sleeps", 0, web.asked.size());
            CarLink.parked = false;
            run(60);
            same("the next session: " + open, open ? 6 : 0, Weather.rain.pictures().size());
        }
        // the screen goes off with the page in front, and Android puts the launcher aside a moment later
        Weather.sleeps();
        Weather.page(false);
        web.asked.clear();
        run(1200);
        same("nothing is kept fresh for a dark screen", 0, web.count("opengeo"));
        Weather.page(true);
        run(20);
        // also when nobody has said so
        Weather.page(false);
        CarLink.parked = true;
        run(20);
        check("the key is off", Weather.rain.bytes() == 0);
        CarLink.parked = false;

        // the warnings are off: the place is known as long as the radar is kept, and not longer
        radio(WeatherAlerts.OFF, "2027-05-01");
        Weather.page(true);
        Weather.at(41.12, -95.99);
        run(20);
        Weather.page(false);
        web.asked.clear();
        run(1500);
        same("only the radar", web.asked.size(), web.count("opengeo"));
        check("fresh: " + web.count(PICTURE), web.count(PICTURE) >= 4 && web.count(PICTURE) <= 5);
        run(700);
        check("then the place is forgotten", Double.isNaN(Weather.lat()) && Weather.rain.bytes() == 0);
        // on the road the piece of the map changes: the picture is for where the car is
        radio(WeatherAlerts.SERIOUS, "2027-05-01");
        Weather.at(41.12, -95.99);
        Weather.page(true);
        run(20);
        Weather.page(false);
        web.asked.clear();
        double lng = -95.99;
        for (int i = 0; i < 160; i++) {
            Weather.at(41.12, lng += 75.0 / 360 / 52.1);
            run(10);
        }
        check("the car is in it: " + Weather.rain.box().x(lng) + " " + Weather.rain.pictures().size(), Math.abs(Weather.rain.box().x(lng) - RainMap.W / 2) < 90 && Weather.rain.pictures().size() == 1);
        same("no roads in the background", 0, web.count("tigerweb"));
        check("not more often: " + web.count("opengeo"), web.count("opengeo") <= 12);
    }

    /** One of a step he has left can't be read: the one he looks at has nothing to do with that. */
    private static void otherStep() throws Exception {
        final String roads = "Transportation";
        java.io.File d = folder();
        radio(WeatherAlerts.OFF, "2027-05-01");
        Weather.files = new MapFiles(d);
        Weather.page(true);
        Weather.at(41.12, -95.99);
        run(20);
        String wide = Weather.rain.box().key();
        long at = Weather.rain.pictures().get(5).at;
        Weather.zoom(1);
        run(20);
        same("four files", 4, d.listFiles().length);
        web.asked.clear();
        Weather.broken(wide, 0, 0);
        Weather.broken(wide, -1, at);
        same("all of this one is still there", "6 true true", Weather.rain.pictures().size() + " " + (Weather.rain.under(0) != null) + " " + (Weather.rain.under(1) != null));
        same("and only the file of the other one is gone", 3, d.listFiles().length);
        run(20);
        same("nothing to fetch here", 0, web.count("GetMap") + web.count("tigerweb"));
        // roads that are missing here don't wait for those over there
        Weather.zoom(2);
        run(1);
        same("asked at once", 1, web.count(roads));
        // back in the wide one: its own roads have to wait, and the picture is not fetched a second time
        web.asked.clear();
        Weather.zoom(0);
        run(20);
        same("the rest of it is there", "5 false true", Weather.rain.pictures().size() + " " + (Weather.rain.under(0) != null) + " " + (Weather.rain.under(1) != null));
        same("nothing is asked again so soon", 0, web.count("GetMap") + web.count("tigerweb"));
        run(500);
        same("the roads not for ten minutes", 0, web.count(roads));
        run(130);
        check("and then they are there", web.count(roads) == 1 && Weather.rain.under(0) != null);
    }

    /** Nothing makes it fetch the same picture again and again, and all that came has one measure. */
    private static void tooLarge() {
        // a picture that is more than may stay while the page is closed
        radio(WeatherAlerts.SERIOUS, "2027-05-01");
        Weather.page(true);
        Weather.at(41.12, -95.99);
        run(20);
        web.rain = 600000;
        Weather.page(false);
        web.asked.clear();
        run(1500);
        same("closed, 25 minutes: five times, five pictures", "5 5", web.count(TIMES) + " " + web.count(PICTURE));
        same("the newest one is there, and the roads made room", "1 false", Weather.rain.pictures().size() + " " + (Weather.rain.under(0) != null));
        check("and that is all of it: " + Weather.rain.bytes(), Weather.rain.bytes() == 600000);
        // roads as large as they can be, in all three steps
        radio(WeatherAlerts.OFF, "2027-05-01");
        web.rain = 140000;
        web.roads = 500000;
        Weather.page(true);
        Weather.at(41.12, -95.99);
        for (int i = 0; i < 6; i++) {
            Weather.zoom(i % 3);
            for (int k = 0; k < 20; k++) {
                run(1);
                if (Weather.rain.bytes() > 1500000) check("too much: " + Weather.rain.bytes(), false);
            }
            List<RainMap.Picture> l = Weather.rain.pictures();
            check("the newest rain is there, with the roads: " + l.size(), l.size() >= 3 && Weather.clock() - l.get(l.size() - 1).at < 8 * 60000L && Weather.rain.under(0) != null && Weather.rain.under(1) != null);
        }
        web.asked.clear();
        run(1800);
        check("half an hour: what had no room is not fetched again: " + web.count(PICTURE), web.count(PICTURE) <= 18);
        same("nor the roads", 0, web.count("tigerweb"));
        check("not too much: " + Weather.rain.bytes(), Weather.rain.bytes() <= 1500000);
        // rain so large that nothing else has room: it is still the newest one that stays
        web.rain = 990000;
        run(330);
        List<RainMap.Picture> l = Weather.rain.pictures();
        check("only the newest: " + l.size() + " " + Weather.rain.bytes(), l.size() == 1 && Weather.clock() - l.get(0).at < 8 * 60000L && Weather.rain.bytes() <= 1500000);
        web.asked.clear();
        run(1500);
        check("each one is fetched once: " + web.count(PICTURE) + " " + web.count("tigerweb"), web.count(PICTURE) <= 15 && web.count("tigerweb") == 0);
        java.util.Set<String> once = new java.util.HashSet<String>();
        for (String s : web.asked) if (s.contains(PICTURE)) check("twice", once.add(s));
        same("and nobody says that the roads are still coming", "", box());
    }

    /** The list of the times is read where it was fetched: once the main thread has it, nothing is left to read. */
    private static void listBeside() {
        radio(WeatherAlerts.OFF, "2027-05-01");
        Weather.worker = new java.util.concurrent.Executor() {
            @Override
            public void execute(Runnable r) {
                web.list = null;
                r.run();
                if (web.list != null) Arrays.fill(web.list, (byte) ' ');
            }
        };
        Weather.page(true);
        Weather.at(41.12, -95.99);
        run(20);
        same("all six", 6, Weather.rain.pictures().size());
        same("the newest first", 10 * 60000L, Weather.rain.pictures().get(5).at - Weather.rain.pictures().get(0).at);
    }

    private static java.io.File folder() throws IOException {
        java.io.File d = java.nio.file.Files.createTempDirectory("roads").toFile();
        d.deleteOnExit();
        return new java.io.File(d, "roads");
    }

    /** The roads are on the radio: fetched once, there at once, checked. */
    private static void kept() throws Exception {
        java.io.File d = folder();
        MapFiles files = new MapFiles(d);
        for (int i = 0; i < 2; i++) {
            radio(WeatherAlerts.OFF, "2027-05-01");
            Weather.files = files;
            Weather.page(true);
            Weather.at(41.12, -95.99);
            if (i == 1) {
                web.wrong = "none";
                run(5);
                check("without internet the roads are there all the same", Weather.rain.under(0) != null && Weather.rain.under(1) != null && Weather.rain.pictures().isEmpty() && Weather.noRadar().isEmpty());
                run(100);
                same("and it is said what is missing", "No internet right now.", box());
                web.wrong = "";
            }
            run(70);
            same("start " + i + ": fetched", i == 0 ? 2 : 0, web.count("tigerweb"));
        }
        same("two files", 2, d.listFiles().length);
        for (java.io.File f : d.listFiles()) check("their names say nothing: " + f.getName(), f.getName().matches("[0-9a-f]+\\.map"));
        // on a very wet day there is no room for them while the page is closed: then they are read again, and not fetched
        radio(WeatherAlerts.OFF, "2027-05-01");
        Weather.files = files;
        web.rain = 490000;
        Weather.page(true);
        Weather.at(41.12, -95.99);
        run(20);
        Weather.page(false);
        check("only the rain stays: " + Weather.rain.bytes(), Weather.rain.under(0) == null && Weather.rain.pictures().size() == 1 && Weather.rain.bytes() <= 500000);
        Weather.page(true);
        run(5);
        check("there again", Weather.rain.under(0) != null && Weather.rain.under(1) != null && web.count("tigerweb") == 0);
        // one is damaged
        java.io.File bad = d.listFiles()[0];
        byte[] all = java.nio.file.Files.readAllBytes(bad.toPath());
        all[all.length / 2] ^= 1;
        java.nio.file.Files.write(bad.toPath(), all);
        radio(WeatherAlerts.OFF, "2027-05-01");
        Weather.files = files;
        Weather.page(true);
        Weather.at(41.12, -95.99);
        run(20);
        check("only that one is fetched again", web.count("tigerweb") == 1 && Weather.rain.under(0) != null && Weather.rain.under(1) != null);
        // Android can't make a picture of it
        Weather.broken(Weather.rain.box().key(), 0, 0);
        same("then it goes", 1, d.listFiles().length);
        // the files alone
        d = folder();
        files = new MapFiles(d);
        check("nothing there", files.read("a") == null);
        long now = System.currentTimeMillis();
        for (int i = 0; i < 12; i++) {
            check("kept", files.write("key " + i, new byte[190000]));
            java.io.File f = null;
            for (java.io.File x : d.listFiles()) if (x.lastModified() > now - 1000000) f = x;
            // an hour between two of them
            for (java.io.File x : d.listFiles()) x.setLastModified(x.lastModified() - 3600000);
            if (i == 9) check("looked at", files.read("key 2") != null);
        }
        long size = 0;
        for (java.io.File f : d.listFiles()) size += f.length();
        check("never more than two megabytes: " + size, size <= 2000000 && size > 1700000);
        check("the oldest went, and not the one that was looked at", files.read("key 0") == null && files.read("key 1") == null && files.read("key 2") != null && files.read("key 11") != null);
        check("no pieces are left", new java.io.File(d, "new.part").exists() == false);
        check("too large is not kept", !files.write("big", new byte[500000]));
        java.io.File no = new java.io.File(d.listFiles()[0], "x");
        check("no place for it", !new MapFiles(no).write("a", new byte[10]) && new MapFiles(no).read("a") == null);
    }

    /** Three steps, and the one he likes is kept. */
    private static void zoom() {
        FakePrefs p = radio(WeatherAlerts.SERIOUS, "2027-05-01");
        Weather.at(41.12, -95.99);
        Weather.zoom(1);
        same("no page, no map", 0, Weather.rain.step());
        Weather.zoom(0);
        Weather.page(true);
        run(20);
        int first = web.count("opengeo");
        RainMap.Box wide = Weather.rain.box();
        for (int s = 1; s <= 2; s++) {
            web.asked.clear();
            Weather.zoom(s);
            check("at once another piece, and nothing of it yet", Weather.rain.box() != wide && Weather.rain.step() == s && Weather.rain.pictures().isEmpty() && Weather.noRadar().equals("One moment..."));
            run(1);
            same("the old one is shown as long, and that needs no words", "", Weather.onRadar(944, 416, true));
            check("it is asked for right away", web.count(PICTURE) >= 1);
            run(15);
            same("six pictures and the roads, and the times are still known", "6 6 2 0", Weather.rain.pictures().size() + " " + web.count(PICTURE) + " " + web.count("tigerweb") + " " + web.count(TIMES));
            RainMap.Box b = Weather.rain.box();
            double miles = (b.east - b.west) * Math.cos(Math.toRadians(41.12)) / 1609.344;
            check("so many miles wide: " + miles, Math.abs(miles - (s == 1 ? 200 : 100)) < 1);
            check("the car is close to the middle", Math.abs(b.x(-95.99) - 520) <= 44 && Math.abs(b.y(41.12) - 256) <= 44);
            check("it lies in the middle of the wide one: " + wide.x(b, false) + " " + wide.x(b, true), wide.x(b, true) - wide.x(b, false) > (s == 1 ? 475 : 235) && wide.x(b, true) - wide.x(b, false) < (s == 1 ? 485 : 245) && wide.y(b, false) > 100 && wide.y(b, true) < 420);
        }
        // on a slow line it is said after two seconds
        web.slow.put("opengeo", 9000);
        web.slow.put("tigerweb", 9000);
        Weather.at(41.6, -95.99);
        run(2);
        Weather.zoom(1);
        Weather.zoom(2);
        run(1);
        same("not at once", "", Weather.onRadar(944, 416, true));
        run(2);
        same("but then", "One moment...", Weather.onRadar(944, 416, true));
        web.slow.clear();
        run(90);
        same("and it comes", "6", "" + Weather.rain.pictures().size());
        Weather.zoom(1);
        run(20);
        Weather.zoom(2);
        run(20);
        web.asked.clear();
        Weather.zoom(1);
        run(10);
        same("back again: it is still there", "6 0", Weather.rain.pictures().size() + " " + web.count("opengeo"));
        same("kept", 1, p.getInt("radarZoom", -1));
        Weather.close(0);
        run(20);
        same("the small box is as wide as ever, and he still wants the other one", "0 1 6", Weather.rain.step() + " " + Weather.zoom() + " " + Weather.rain.pictures().size());
        start(p, "2027-05-01");
        same("after a start", "1 0", Weather.zoom() + " " + Weather.rain.step());
        for (Object junk : new Object[]{7, -1, "x"}) {
            p.m.put("radarZoom", junk);
            start(p, "2027-05-01");
            same("junk", 0, Weather.zoom());
        }
        // a wet day in all three: never more than so much
        web.rain = 140000;
        Weather.at(41.12, -95.99);
        Weather.page(true);
        for (int i = 0; i < 9; i++) {
            Weather.zoom(i % 3);
            run(20);
            check("not too much: " + Weather.rain.bytes(), Weather.rain.bytes() <= 1500000 && Weather.rain.pictures().size() == 6);
        }
        // what is asked of the Census Bureau fits to the scale in which it shows that layer, wherever the car is
        double[][] shows = {{650001, 2500000}, {1001, 650000}, {1001, 650000}}, small = {{650001, 2500000}, {325001, 650000}, {90001, 325000}}, states = {{1400001, 2500000}, {325001, 1400000}, {90001, 325000}};
        int[] big = {1, 2, 2}, less = {3, 4, 5}, edges = {8, 6, 4};
        for (double la : new double[]{18.4, 21.3, 25, 33, 41, 48.9, 61.2, 69}) for (int s = 0; s < 3; s++) {
            RainMap m = new RainMap();
            m.step(s);
            if (!m.at(la, la > 50 ? -150 : la < 19 ? -66 : la < 22 ? -157.9 : -96)) {
                check("there is a sheet: " + la, false);
                continue;
            }
            RainMap.Box b = m.box();
            String u = m.underUrl(0);
            double dots = Double.parseDouble(u.replaceAll(".*&dpi=(\\d+)&.*", "$1")), scale = (b.east - b.west) / 1040.0 * dots / 0.0254;
            check("latitude " + la + ", step " + s + ": " + scale, scale > Math.max(states[s][0], Math.max(shows[s][0], small[s][0])) && scale < Math.min(states[s][1], Math.min(shows[s][1], small[s][1])));
            check("its layers", u.contains("mapLayerId%22%3A" + big[s] + "%7D") && u.contains("mapLayerId%22%3A" + less[s] + "%7D") && m.underUrl(1).contains("mapLayerId%22%3A" + edges[s] + "%7D") && m.underUrl(1).contains("&dpi=" + (int) dots + "&"));
        }
        // nobody hears more than which piece it is
        java.util.Set<String> keys = new java.util.HashSet<String>();
        RainMap m = new RainMap();
        m.step(2);
        for (double la = 41.08; la < 41.12; la += 0.005) for (double ln = -96.02; ln < -95.98; ln += 0.005) {
            RainMap o = new RainMap();
            o.step(2);
            o.at(la, ln);
            keys.add(o.box().key());
        }
        check("closest: one address for three miles around, " + keys.size(), keys.size() <= 4);
        // 75 miles an hour, as close as it gets: the car stays in the piece
        web.rain = 13000;
        double lng = -95.0;
        web.asked.clear();
        web.bytes = 0;
        Weather.zoom(2);
        for (int i = 0; i < 360; i++) {
            Weather.at(41.12, lng += 75.0 / 360 / 52.1);
            run(10);
            if (i > 2 && Math.abs(Weather.rain.box().x(lng) - 520) > 48) check("the car is in the piece: " + Weather.rain.box().x(lng), false);
        }
        check("an hour on the interstate with the closest map in front: " + web.bytes / 1000 + " KB", web.bytes < 4000000);
    }

    /** One picture, unpacked and made again. */
    private static void frame() {
        RainFrame f = new RainFrame();
        int[] row = new int[780], got = new int[780];
        for (int y = 0; y < 384; y++) f.row(y, row);
        check("a clear sky takes nothing", f.clear());
        f.paint(5, got);
        check("and shows nothing", Arrays.equals(row, got));
        // as many colors as there can be, and clear in between
        f = new RainFrame();
        java.util.Random z = new java.util.Random(5);
        int[] colors = new int[255];
        for (int i = 0; i < 255; i++) colors[i] = 0xff000000 | z.nextInt(1 << 24);
        int[][] all = new int[384][780];
        for (int y = 0; y < 384; y++) {
            for (int x = 0; x < 780; x++) all[y][x] = z.nextInt(3) == 0 ? 0 : colors[z.nextInt(255)];
            f.row(y, all[y]);
        }
        boolean same = !f.clear();
        for (int y = 0; y < 384; y++) {
            f.paint(y, got);
            same &= Arrays.equals(all[y], got);
        }
        check("point by point the same", same);
        int wet = 0, sum = 0;
        for (int[] a : all) for (int c : a) if (c != 0) wet++;
        for (byte b : f.squares) sum += b;
        same("each wet point is counted", wet, sum);
        // more colors than a palette has: the closest one
        for (int x = 0; x < 780; x++) row[x] = colors[x % 255] ^ 1;
        f.row(0, row);
        f.paint(0, got);
        int off = 0;
        for (int x = 0; x < 780; x++) off = Math.max(off, Math.abs((got[x] & 255) - (row[x] & 255)));
        check("one too many: the closest, " + off, off <= 1);
    }

    private static void wrongClock() {
        // the radio stands in 2018, the Weather Service does not
        FakePrefs p = radio(WeatherAlerts.ALL, "2018-07-31");
        web.clock = BaseTests.noon("2027-05-01") - SystemClock.now;
        web.warnings.add(new W("s1", "Flood Warning", web.now() + 3600000));
        web.warnings.add(new W("s0", "Flood Watch", web.now() - 60000));
        Weather.at(41.12, -95.99);
        run(5);
        same("by their clock", "[! Flood Warning]", came.toString());
        Weather.dismiss(Weather.showing().get(0));
        check("kept by their clock too", p.getString("weatherSeen", "").contains("away"));
        run(3700);
        same("and over by it", 0, Weather.alerts().size());
        radio(WeatherAlerts.ALL, "2018-07-31");
        web.wrong = "none";
        Weather.at(41.12, -95.99);
        run(60);
        same("why there is nothing", "The radio's clock is wrong. Set it to see the weather.", Weather.why());
        // ahead: nothing is over before its time
        radio(WeatherAlerts.ALL, "2030-01-01");
        web.clock = BaseTests.noon("2027-05-01") - SystemClock.now;
        web.warnings.add(new W("s1", "Flood Warning", web.now() + 3600000));
        Weather.at(41.12, -95.99);
        run(400);
        same("years ahead", 1, Weather.showing().size());
    }

    /** 75 miles an hour, for two hours, with the page open. */
    private static void driving() {
        radio(WeatherAlerts.ALL, "2027-05-01");
        Weather.page(true);
        double lng = -95.0;
        for (int i = 0; i < 720; i++) {
            Weather.at(41.12, lng += 75.0 / 360 / 52.1);
            run(10);
        }
        check("a new forecast every ten miles or so: " + web.count("/points/"), web.count("/points/") >= 12 && web.count("/points/") <= 17);
        check("the warnings keep up: " + web.count("alerts"), web.count("alerts") >= 24 && web.count("alerts") <= 60);
        check("the radar is not fetched anew all the time: " + web.count("GetMap"), web.count("GetMap") <= 130);
        check("two hours with the page open cost less than five megabytes: " + web.bytes, web.bytes < 5000000);
        for (String s : web.asked) if (s.contains("point")) check("never more than two decimals: " + s, !s.matches(".*\\d\\.\\d{3,}.*"));
        check("the car is in the middle of the picture", Math.abs(Weather.rain.box().x(lng) - RainMap.W / 2) < 50);
    }

    private static boolean times(RainMap r, String xml) {
        return r.times("conus", RainMap.newest("conus", xml));
    }

    private static void radar() {
        same("which sheet", "conus alaska hawaii carib guam null null", RainMap.sheet(41, -96) + " " + RainMap.sheet(61.2, -149.9) + " " + RainMap.sheet(21.3, -157.9) + " " + RainMap.sheet(18.4, -66.1) + " " + RainMap.sheet(13.4, 144.8)
                + " " + RainMap.sheet(51.5, -0.1) + " " + RainMap.sheet(-33, 151));
        same("the south of Florida is on the big one", "conus", RainMap.sheet(24.6, -81.8));
        RainMap r = new RainMap();
        check("not there", !r.at(51.5, -0.1) && r.timesUrl() == null && r.pictures().isEmpty());
        check("there", r.at(41.12, -95.99));
        RainMap.Box b = r.box();
        check("the car is close to the middle", Math.abs(b.x(-95.99) - 520) < 18 && Math.abs(b.y(41.12) - 256) < 18);
        // whoever has the map can't work out more than which piece of it: the same one for everybody around
        java.util.Set<String> urls = new java.util.HashSet<String>();
        for (double la = 41.11; la < 41.29; la += 0.02) for (double ln = -96.09; ln < -95.91; ln += 0.02) {
            RainMap o = new RainMap();
            o.at(la, ln);
            urls.add(o.box().key() + o.url(1798282800000L));
            check("and it can all be shown: " + la + " " + ln, Math.abs(o.box().x(ln) - 520) <= 48 && Math.abs(o.box().y(la) - 256) <= 48);
        }
        same("one address for fourteen miles around", 1, urls.size());
        // a degree of latitude is 69 miles
        check("forty miles are the ring of 96: " + (b.y(41.12) - b.y(41.12 + 40 / 69.0)), Math.abs(b.y(41.12) - b.y(41.12 + 40 / 69.0) - 96) < 1.5);
        r.at(41.3, -95.99);
        check("a few miles on it is still the same piece", r.box() == b);
        r.at(41.6, -95.99);
        check("then another one", r.box() != b);
        for (String junk : new String[]{"", "<x/>", "<Name>conus_bref_qcd</Name>", "<Name>conus_bref_qcd</Name><Dimension name=\"time\">", "<Name>conus_bref_qcd</Name><Dimension name=\"time\">x,y</Dimension>"}) check("no times: " + junk, !times(r, junk));
        StringBuilder all = new StringBuilder();
        for (int m = 10; m < 60; m += 2) all.append(all.length() == 0 ? "" : ",").append("2027-05-01T10:").append(m).append(":04.000Z");
        check("times", times(r, "<Name>conus_bref_qcd</Name><Dimension name=\"time\" u=\"1\">" + all + "</Dimension>"));
        check("the newest first", r.url(r.next()).endsWith("&time=2027-05-01T10:58:04.000Z"));
        check("an error as text is no picture", !r.came(r.box().key(), r.next(), "<ServiceException>something went wrong and so on and so on and so on</ServiceException>".getBytes()));
        check("nor is nothing", !r.came(r.box().key(), r.next(), new byte[0]) && !r.came(r.box().key(), r.next(), null));
        byte[] png = png(780, 384, 100), half = java.util.Arrays.copyOf(png, 99), road = png(1040, 512, 100);
        check("half a picture is none, nor one of another size", !r.came(r.box().key(), r.next(), half) && !r.came(r.box().key(), r.next(), road) && !r.came(r.box().key(), r.next(), png(30000, 30000, 100)) && !r.underCame(r.box().key(), 0, png));
        check("one of another square is not taken", r.came("conus 1 2", r.next(), png) && r.pictures().isEmpty());
        int n = 0;
        while (r.next() != 0 && n++ < 20) r.came(r.box().key(), r.next(), png);
        same("the newest six", 6, r.pictures().size());
        times(r, "<Name>conus_bref_qcd</Name><Dimension name=\"time\" u=\"1\">" + all + ",2027-05-01T11:00:04.000Z</Dimension>");
        same("only the new one is fetched", 5, r.pictures().size());
        check("roads", r.underUrl(0).startsWith("https://tigerweb.geo.census.gov/") && r.underUrl(0).matches("[A-Za-z0-9=&.,:_/?%-]+") && r.underUrl(1).contains("State_County"));
        check("no picture of roads", !r.underCame(r.box().key(), 0, "{\"error\":1}".getBytes()) && r.under(0) == null);
        check("there", r.underCame(r.box().key(), 0, road) && r.under(0) != null && r.underUrl(0) == null);
        r.underBroken(r.box().key(), 0, 5000);
        check("it could not be read: as if it had not come", r.under(0) == null && r.underUrl(0) != null && !r.underMay(0, 4999) && r.underMay(0, 5000) && r.underMay(1, 0) && !r.underOut(0));
        long bad = r.pictures().get(4).at;
        n = r.pictures().size();
        r.broken(r.box().key(), bad);
        check("the same with the rain", r.pictures().size() == n - 1 && r.next() != bad);
        r.at(43, -95.99);
        check("another piece has none yet", r.under(0) == null && r.pictures().isEmpty());
        times(r, "<Name>conus_bref_qcd</Name><Dimension name=\"time\" u=\"1\">" + all + "</Dimension>");
        check("no letters too many in its address", r.url(r.next()).matches("https://opengeo\\.ncep\\.noaa\\.gov/geoserver/conus/ows\\?[A-Za-z0-9=&.,:_/-]+"));
    }

    /** The real way out, with a server on this computer. */
    private static void download() throws Exception {
        com.sun.net.httpserver.HttpServer s = com.sun.net.httpserver.HttpServer.create(new java.net.InetSocketAddress("127.0.0.1", 0), 0);
        final String[] head = {""};
        s.createContext("/ok", x -> {
            head[0] = String.valueOf(x.getRequestHeaders().entrySet());
            byte[] b = "{\"features\":[]}".getBytes();
            x.sendResponseHeaders(200, b.length);
            x.getResponseBody().write(b);
            x.close();
        });
        s.createContext("/no", x -> {
            x.sendResponseHeaders(404, -1);
            x.close();
        });
        s.createContext("/big", x -> {
            x.sendResponseHeaders(200, 0);
            try {
                for (int i = 0; i < 100; i++) x.getResponseBody().write(new byte[10000]);
            } catch (IOException e) {
                // it hung up, as it should
            }
            x.close();
        });
        s.createContext("/half", x -> {
            x.sendResponseHeaders(200, 1000);
            x.getResponseBody().write(new byte[10]);
            x.close();
        });
        s.start();
        String at = "http://127.0.0.1:" + s.getAddress().getPort();
        Weather.Answer a = Download.ask(at + "/ok", 1000);
        check("the answer, and its clock", a.code == 200 && a.text().equals("{\"features\":[]}") && Math.abs(a.date - System.currentTimeMillis()) < 5000);
        check("it says what it is, and not whose: " + head[0], head[0].contains("cts-v1-launcher") && !head[0].contains("@") && !head[0].toLowerCase(Locale.US).contains("dalvik"));
        same("a refusal is an answer too", 404, Download.ask(at + "/no", 1000).code);
        for (String bad : new String[]{"/big", "/half"}) {
            boolean no = false;
            try {
                Download.ask(at + bad, 50000);
            } catch (IOException e) {
                no = true;
            }
            check("not taken: " + bad, no);
        }
        s.stop(0);
    }
}
