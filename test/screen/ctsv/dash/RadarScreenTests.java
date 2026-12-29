package ctsv.dash;

import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.os.Handler;
import android.os.SystemClock;
import java.io.ByteArrayOutputStream;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.concurrent.Executor;

/** The radar as it is unpacked and shown, also on a radio that has no memory left. The pictures are real ones, and small ones: it only matters whether something is in them. */
final class RadarScreenTests {
    private static void check(String what, boolean ok) {
        ScreenTests.check(what, ok);
    }

    private static final List<String> asked = new ArrayList<>();
    /** how often something was unpacked or made ready; after so many it is without end, and the test goes on without it */
    private static int tasks;
    private static final int ENDLESS = 300;

    private static byte[] png(int w, int h, int color) {
        try {
            java.awt.image.BufferedImage i = new java.awt.image.BufferedImage(w, h, 2);
            for (int x = 0; x < 60; x++) for (int y = 0; y < 60; y++) i.setRGB(w / 2 - 30 + x, h / 2 - 30 + y, color);
            ByteArrayOutputStream o = new ByteArrayOutputStream();
            javax.imageio.ImageIO.write(i, "png", o);
            return o.toByteArray();
        } catch (java.io.IOException e) {
            throw new IllegalStateException(e);
        }
    }

    private static final byte[] RAIN = png(RainMap.RAIN_W, RainMap.RAIN_H, 0xff00a000), ROADS = png(RainMap.W, RainMap.H, 0xffd7d7d7);

    private static int count(String part) {
        int n = 0;
        for (String s : asked) if (s.contains(part)) n++;
        return n;
    }

    private static RadarView radar;
    private static boolean front;
    /** how often the page was told that something is different */
    private static int told;

    /** The weather page is opened, with the radar in front. */
    private static void open() {
        front = true;
        Weather.page(true);
        fill();
    }

    /** what the page does with it each time */
    private static void fill() {
        radar.run(true, Weather.oldRadar());
        radar.look();
    }

    private static void close() {
        front = false;
        radar.run(false, false);
        Weather.page(false);
        RadarView.drop();
    }

    private static void run(int ms) {
        for (int i = 0; i < ms; i += 50) {
            SystemClock.now += 50;
            Handler.run();
        }
    }

    private static int unpacked() {
        try {
            java.lang.reflect.Field now = RadarView.class.getDeclaredField("now");
            now.setAccessible(true);
            java.lang.reflect.Field rain = now.getType().getDeclaredField("rain");
            rain.setAccessible(true);
            return ((java.util.Map<?, ?>) rain.get(now.get(null))).size();
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
    }

    static void all() {
        final Weather.Web web = Weather.web;
        final Executor worker = Weather.worker, quick = Weather.quick;
        try {
            begin();
            runs();
            noMemory();
            noMemoryToRead();
        } finally {
            Bitmap.none = false;
            BitmapFactory.widest = Integer.MAX_VALUE;
            if (radar != null) close();
            Weather.listen(null);
            Weather.load(new FakePrefs());
            Weather.web = web;
            Weather.worker = worker;
            Weather.quick = quick;
        }
    }

    private static void begin() {
        SystemClock.now += 600000;
        Handler.clear();
        asked.clear();
        final long clock = 1809000000000L - SystemClock.now;
        Weather.web = (url, most) -> {
            asked.add(url);
            byte[] b;
            if (url.contains("GetCapabilities")) {
                java.text.SimpleDateFormat f = new java.text.SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss.SSS'Z'", java.util.Locale.US);
                f.setTimeZone(java.util.TimeZone.getTimeZone("UTC"));
                StringBuilder s = new StringBuilder();
                for (int i = 9; i >= 0; i--) s.append(s.length() == 0 ? "" : ",").append(f.format(new Date(((clock + SystemClock.now) / 120000 - i) * 120000)));
                b = ("<Name>conus_bref_qcd</Name><Dimension name=\"time\" u=\"1\">" + s + "</Dimension>").getBytes(java.nio.charset.StandardCharsets.UTF_8);
            } else if (url.contains("GetMap")) b = RAIN;
            else if (url.contains("tigerweb")) b = ROADS;
            else return new Weather.Answer(500, new byte[0], 0);
            return new Weather.Answer(200, b, clock + SystemClock.now);
        };
        Weather.worker = Runnable::run;
        Weather.quick = r -> {
            if (++tasks < ENDLESS) r.run();
        };
        FakePrefs p = new FakePrefs();
        p.m.put(Weather.ALERTS, WeatherAlerts.OFF);
        Weather.load(p);
        radar = new RadarView(new Screen(new FakePrefs()).a, 944f, 416f);
        Weather.listen(new Weather.Listener() {
            @Override
            public void came(WeatherAlerts.Alert x, boolean first) {
            }

            @Override
            public void changed() {
                told++;
                if (front) fill();
            }
        });
        open();
        Weather.at(41.12, -95.99);
    }

    /** All six, one after the other; and what stands beside them says the same as what is seen. */
    private static void runs() {
        run(5000);
        String a = RadarView.at();
        check("there is one on the glass", !a.isEmpty());
        check("all six are unpacked: " + unpacked(), unpacked() == 6);
        run(600);
        check("they run", !RadarView.at().equals(a));
        check("and it says so: " + radar.when(), radar.plays() && radar.when().endsWith(", moving"));
        // Android needs memory while he looks
        told = 0;
        RadarView.little();
        check("the page hears of it, for the words and the button", told > 0);
        run(3000);
        a = RadarView.at();
        run(5000);
        check("the newest one stands", RadarView.at().equals(a) && unpacked() == 1);
        check("and nobody says that it moves or can be played: " + radar.when(), !radar.plays() && radar.when().equals("from " + a));
        run(900000);
        check("a quarter of an hour later it is a newer one, and still only one: " + unpacked(), !RadarView.at().equals(a) && unpacked() == 1);
        close();
        open();
        run(5000);
        check("opened again: all of them", radar.plays() && unpacked() == 6);
        // the radar is not heard any more
        radar.run(true, true);
        check("an old one doesn't move either: " + radar.when(), !radar.plays() && radar.when().startsWith("from "));
        radar.run(true, false);
        close();
    }

    /** No memory for the picture on the glass: it is tried again now and then, and not all the time. */
    private static void noMemory() {
        Bitmap.none = true;
        tasks = 0;
        open();
        run(5000);
        check("no memory: it gives up for now, " + tasks, tasks < 12);
        check("only the newest one is kept: " + unpacked(), unpacked() <= 1);
        check("and it does not say that it moves", !radar.plays() && radar.when().startsWith("from "));
        int n = tasks;
        run(20000);
        check("not again so soon: " + (tasks - n), tasks == n);
        run(120000);
        check("but now and then: " + (tasks - n), tasks - n >= 3 && tasks - n <= 12);
        n = tasks;
        Weather.zoom(1);
        run(1000);
        check("he goes closer: a new try at once, and no more than that: " + (tasks - n), tasks > n && tasks - n < 6);
        Weather.zoom(0);
        Bitmap.none = false;
        run(33000);
        check("and when there is memory it is on the glass", !RadarView.at().isEmpty());
        close();
    }

    /** No memory to unpack one: the picture is as good as it was. */
    private static void noMemoryToRead() {
        open();
        run(5000);
        RadarView.drop();
        int rain = Weather.rain.pictures().size();
        asked.clear();
        tasks = 0;
        BitmapFactory.widest = 0;
        radar.look();
        run(200000);
        check("no memory to unpack: now and then, " + tasks, tasks >= 3 && tasks <= 12);
        check("nothing is thrown away: " + Weather.rain.pictures().size(), rain == 6 && Weather.rain.pictures().size() == 6 && Weather.rain.under(0) != null && Weather.rain.under(1) != null);
        check("nor fetched again: " + count("tigerweb") + " " + count("GetMap"), count("tigerweb") == 0 && count("GetMap") <= 3);
        BitmapFactory.widest = Integer.MAX_VALUE;
        run(33000);
        check("and then it is there", !RadarView.at().isEmpty());
        // the rain is small enough, and the roads are not
        close();
        BitmapFactory.widest = 1000;
        asked.clear();
        tasks = 0;
        open();
        run(60000);
        check("the rain is on the glass without them, " + tasks, !RadarView.at().isEmpty() && tasks < 20);
        run(700000);
        check("the roads are as good as they were: " + count("tigerweb"), Weather.rain.under(0) != null && Weather.rain.under(1) != null && count("tigerweb") == 0);
        BitmapFactory.widest = Integer.MAX_VALUE;
        // one that is broken goes, and it is not tried again
        close();
        open();
        run(5000);
        long at = Weather.rain.pictures().get(5).at;
        Weather.broken(Weather.rain.box().key(), -1, at);
        run(5000);
        check("a broken one is out of the loop", Weather.rain.pictures().size() == 5 && radar.plays());
        close();
    }
}
