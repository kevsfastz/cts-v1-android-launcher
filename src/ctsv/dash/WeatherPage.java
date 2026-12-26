package ctsv.dash;

import android.graphics.Canvas;
import android.graphics.Paint;
import android.view.View;
import android.widget.ScrollView;
import android.widget.TextView;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;

/**
 * The weather on the screen: now, the next hours and the radar; one warning with all it says; and the warnings that lie over every page
 * until the driver has said OK. Where it comes from, and what is asked when, is up to Weather.
 */
final class WeatherPage implements Weather.Listener {
    private static final int RED = 0xffff3b30, AMBER = 0xfff5a800;

    private final LauncherActivity a;
    final LauncherActivity.Page page, details, wide;
    /** where one comes back to from the details */
    private LauncherActivity.Page from;

    WeatherPage(LauncherActivity a) {
        this.a = a;
        page = a.page("Weather");
        details = a.page("Weather alert");
        wide = a.page("Weather radar");
        build();
        buildDetails();
        buildWide();
        // what came before there was a screen
        for (WeatherAlerts.Alert x : Weather.alerts()) list(x);
        Weather.listen(this);
    }

    /** not behind another app */
    private boolean inFront = true;

    boolean has(LauncherActivity.Page p) {
        return p == page || p == details || p == wide;
    }

    void open() {
        a.go(page);
    }

    void back() {
        if (a.cur == wide) a.go(page);
        else if (a.cur == details) a.go(from == null || from == details ? a.home : from);
        else a.go(a.home);
    }

    void shown(LauncherActivity.Page p) {
        Weather.mayKnow = HeadUnit.allowed(a, android.Manifest.permission.ACCESS_FINE_LOCATION);
        // he may have just allowed it
        if (Weather.mayKnow) Gps.start(a);
        Weather.page(true);
        fill();
    }

    private boolean asked;

    /** The launcher may not know the place: Android asks him, and where it doesn't ask any more, its own page for the launcher opens. False: that is not what is missing. */
    private boolean allow() {
        if (Weather.mayKnow || !Double.isNaN(Weather.lat())) return false;
        if (!asked) a.requestPermissions(new String[]{android.Manifest.permission.ACCESS_FINE_LOCATION}, PLACE);
        else try {
            a.startActivity(new android.content.Intent(android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS, android.net.Uri.parse("package:" + a.getPackageName())));
        } catch (RuntimeException e) {
            Journal.debug("weather: no such page here, " + e.getClass().getSimpleName());
        }
        asked = true;
        return true;
    }

    static final int PLACE = 43;

    /** He has answered. */
    void allowed() {
        if (has(a.cur)) shown(a.cur);
    }

    /** Another app comes to the front, or the launcher is back: what nobody sees is not fetched, not drawn, and not kept in memory. */
    void front(boolean on) {
        inFront = on;
        if (!has(a.cur)) return;
        if (on) shown(a.cur);
        else gone();
    }

    void left(LauncherActivity.Page old, LauncherActivity.Page now) {
        if (has(old) && !has(now)) gone();
    }

    private void gone() {
        for (RadarView v : new RadarView[]{radar, near, far}) v.run(false, false);
        Weather.page(false);
        RadarView.drop();
    }

    // ---------- the page ----------

    private Parts.Head head;
    private View left;
    private Seg alerts;
    private RadarView radar;
    static final int[] CHOICE = {WeatherAlerts.ALL, WeatherAlerts.SERIOUS, WeatherAlerts.OFF};

    private Parts.Head head(LauncherActivity.Page p, String title) {
        Parts.Head h = new Parts.Head(a, title, new Runnable() {
            @Override
            public void run() {
                back();
            }
        });
        p.v.addView(h, Ui.at(0f, 0f, 1024f, 96f));
        p.pieces.add(h);
        return h;
    }

    private void add(LauncherActivity.Page p, View v, float x, float y, float w, float h) {
        p.v.addView(v, Ui.at(x, y, w, h));
        p.pieces.add(v);
    }

    private static boolean known() {
        return Weather.now() != null || !Weather.hours().isEmpty();
    }

    private static String hour(long t) {
        return new SimpleDateFormat("h a", Locale.US).format(new Date(t));
    }

    private static String wind(Weather.Hour h) {
        if (Double.isNaN(h.windMph)) return "";
        long n = Math.round(Units.speed((float) h.windMph));
        return n == 0 ? "No wind." : "Wind " + n + " " + Units.speedU() + ".";
    }

    /** "Light Rain Likely" is written like any other sentence. */
    private static String plain(String s) {
        return s.isEmpty() ? s : s.charAt(0) + s.substring(1).toLowerCase(Locale.US);
    }

    private static String deg(double f) {
        return Math.round(Units.temp((float) f)) + "°";
    }

    private void build() {
        left = new View(a) {
            private final Paint now = Ui.paint(132f, 200, 118, Ui.WHITE, Paint.Align.LEFT), words = Ui.paint(34f, 300, 106, Ui.WHITE, Paint.Align.LEFT), line = Ui.paint(21f, 300, 106, 0xffc9d0d8, Paint.Align.LEFT),
                    when = Parts.label(Paint.Align.CENTER), temp = Ui.paint(34f, 250, 118, Ui.WHITE, Paint.Align.CENTER), rain = Ui.paint(18f, 300, 100, 0xff9da0a4, Paint.Align.CENTER), small = Parts.label(Paint.Align.LEFT),
                    none = Ui.paint(52f, 250, 118, Ui.WHITE, Paint.Align.LEFT), al = Ui.paint(24f, 300, 106, 0xffd5d7da, Paint.Align.LEFT), fill = new Paint();

            {
                small.setColor(0xff6d757f);
            }

            private void words(Canvas c, String s, float x, float y, float w, Paint p, float size) {
                p.setTextSize(size);
                float is = p.measureText(s);
                if (is > w) p.setTextSize(Math.max(size * 0.6f, size * w / is * 0.985f));
                c.drawText(Parts.fit(s, p, w), x, y, p);
                p.setTextSize(size);
            }

            @Override
            protected void onDraw(Canvas c) {
                c.scale(Ui.s, Ui.s);
                c.drawText("Alerts", 40f, 478f, al);
                fill.setColor(0x24ffffff);
                c.drawRect(40f, 430f, 524f, 431f, fill);
                if (!known()) {
                    boolean out = Weather.outside();
                    c.drawText(out ? "No weather here" : "No weather yet", 38f, 214f, none);
                    c.drawText(out ? Weather.why() : Weather.why().isEmpty() ? "One moment..." : Weather.offline() && Today.known() && !Double.isNaN(Weather.lat()) ? "It shows up when the radio has internet." : Weather.why(), 40f, 256f, line);
                    if (!Weather.mayKnow && Double.isNaN(Weather.lat())) c.drawText("Tap to allow it.", 40f, 290f, line);
                    return;
                }
                boolean old = Weather.offline() || Weather.trouble() || Weather.lost();
                int save = old ? c.saveLayerAlpha(0f, 90f, 1024f, 512f, 140) : c.save();
                Weather.Hour n = Weather.now();
                if (n != null) {
                    String t = deg(n.tempF);
                    c.drawText(t, 34f, 216f, now);
                    float x = Math.max(270f, 34f + now.measureText(t) + 24f);
                    words(c, plain(n.words), x, 166f, 552f - x, words, 34f);
                    String feels = Double.isNaN(n.feelsF) || Math.round(n.feelsF) == Math.round(n.tempF) ? "" : "Feels like " + deg(n.feelsF) + ". ";
                    words(c, feels + wind(n), x, 204f, 552f - x, line, 21f);
                }
                fill.setColor(0x24ffffff);
                c.drawRect(40f, 246f, 524f, 247f, fill);
                int i = 0;
                for (Weather.Hour h : Weather.hours()) {
                    if (h.at <= Weather.clock() || i >= 5) continue;
                    float x = 40f + 97f * i++, m = x + 43f;
                    Parts.label(c, hour(h.at), m, 282f, when);
                    c.drawText(deg(h.tempF), m, 326f, temp);
                    fill.setColor(0xff1a1e24);
                    c.drawRect(x + 14f, 344f, x + 72f, 352f, fill);
                    if (Double.isNaN(h.rain)) continue;
                    fill.setColor(0xffffffff);
                    c.drawRect(x + 14f, 344f, x + 14f + 58f * Ui.clamp((float) h.rain / 100f, 0f, 1f), 352f, fill);
                    c.drawText(Math.round(h.rain) + "%", m, 378f, rain);
                }
                Parts.label(c, "RAIN", 40f, 406f, small);
                c.restoreToCount(save);
            }
        };
        add(page, left, 0f, 0f, 1024f, 512f);
        View says = new View(a);
        says.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                allow();
            }
        });
        add(page, says, 40f, 160f, 484f, 150f);
        head = head(page, "Weather");
        alerts = new Seg(a, 1.44f, "All", "Serious only", "Off");
        alerts.pick = new Seg.Pick() {
            @Override
            public void on(int i) {
                Weather.choice(CHOICE[i]);
            }
        };
        add(page, alerts, 160f, 440f, 364f, 60f);
        radar = new RadarView(a, 420f, 372f);
        radar.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                if (!allow()) a.go(wide);
            }
        });
        add(page, radar, 564f, 96f, 420f, 372f);
        time = new View(a) {
            private final Paint l = Parts.label(Paint.Align.LEFT), t = Ui.paint(18f, 300, 100, 0xff9da0a4, Paint.Align.RIGHT);

            @Override
            protected void onDraw(Canvas c) {
                c.scale(Ui.s, Ui.s);
                l.setColor(0xff6d757f);
                Parts.label(c, "RADAR", 0f, 22f, l);
                c.drawText(radar.when(), 420f, 22f, t);
            }
        };
        add(page, time, 564f, 472f, 420f, 34f);
    }

    private View time;

    private void fill() {
        boolean lost = Weather.lost(), old = Weather.offline() && !lost, had = known();
        for (int i = 0; i < CHOICE.length; i++) if (CHOICE[i] == Weather.choice()) alerts.set(i);
        String why = Weather.why();
        if (had && (lost || old || Weather.trouble()) && Weather.freshAt() > 0) head.line((lost ? "Waiting for the GPS. " : !old ? "The weather service does not answer. " : Today.known() ? "No internet. " : "The radio's clock is wrong. ") + "This is from " + RadarView.day(Weather.freshAt())
                + RadarView.clock(Weather.freshAt()) + ".", AMBER);
        else head.line(had || why.isEmpty() ? "Where the car is now" : "");
        left.invalidate();
        RadarView v = a.cur == page ? radar : a.cur == details ? near : a.cur == wide ? far : null;
        for (RadarView x : new RadarView[]{radar, near, far}) if (x != v) x.run(false, old);
        if (v != null) {
            v.run(true, Weather.oldRadar());
            v.look();
            v.invalidate();
        }
        time.invalidate();
        wideHead.say(far.when(), 984f);
        if (a.cur == details) fillDetails();
    }

    // ---------- the radar on the whole page ----------

    private Parts.Head wideHead;
    private RadarView far;

    private void buildWide() {
        far = new RadarView(a, 944f, 416f);
        far.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                if (!allow()) back();
            }
        });
        add(wide, far, 40f, 96f, 944f, 416f);
        wideHead = head(wide, "Weather");
    }

    // ---------- one warning ----------

    private WeatherAlerts.Alert one;
    /** it has ended, was taken back, or the car has left the place it is for */
    private boolean over;
    /** what lay on the glass when he opened it: only what comes after that comes over it */
    private final java.util.Set<String> then = new java.util.HashSet<String>();
    private Parts.Head oneHead;
    private View oneBack;
    private TextView says;
    private ScrollView box;
    private RadarView near;

    /** The details of this one, from the banner or from the list behind the bell. */
    void open(WeatherAlerts.Alert x) {
        one = x;
        if (a.cur != details) from = a.cur;
        then.clear();
        for (WeatherAlerts.Alert y : Weather.showing()) then.add(y.key);
        box.scrollTo(0, 0);
        if (a.cur == details) fillDetails();
        else a.go(details);
    }

    private static int color(WeatherAlerts.Alert x) {
        return x.serious() ? RED : AMBER;
    }

    /** "2:45 PM", and with the day when it is another one */
    static String until(WeatherAlerts.Alert x) {
        if (x.until == 0) return "";
        String day = new SimpleDateFormat("EEE", Locale.US).format(new Date(x.until)), today = new SimpleDateFormat("EEE", Locale.US).format(new Date(Weather.clock()));
        return (day.equals(today) && x.until - Weather.clock() < 24 * 3600000L ? "" : day + " ") + RadarView.clock(x.until);
    }

    private void buildDetails() {
        oneBack = new View(a) {
            private final Paint big = Ui.paint(60f, 250, 118, Ui.WHITE, Paint.Align.LEFT), label = Parts.label(Paint.Align.LEFT), text = Ui.paint(22f, 300, 106, 0xffc9cbce, Paint.Align.LEFT), here = Ui.paint(22f, 400, 106, Ui.WHITE, Paint.Align.LEFT),
                    fill = new Paint(Paint.ANTI_ALIAS_FLAG);

            @Override
            protected void onDraw(Canvas c) {
                if (one == null) return;
                c.scale(Ui.s, Ui.s);
                fill.setColor(over ? 0xff6d757f : color(one));
                c.drawCircle(53f, 150f, 11f, fill);
                String t = over ? "Over" : one.until == 0 ? "Now" : "Until " + until(one);
                big.setTextSize(60f);
                float is = big.measureText(t);
                if (is > 450f) big.setTextSize(60f * 450f / is);
                c.drawText(t, 78f, 172f, big);
                fill.setColor(0x24ffffff);
                c.drawRect(40f, 336f, 524f, 337f, fill);
                Parts.label(c, "WHERE", 40f, 374f, label);
                boolean shape = one.shape != null && !over;
                c.drawText(shape ? "The " + (one.serious() ? "red" : "yellow") + " outline on the map." : Parts.fit(one.area, text, 484f), 40f, 410f, text);
                double lat = Weather.lat(), lng = Weather.lng();
                if (Double.isNaN(lat) || over || Weather.lost()) return;
                // the place is rounded to a kilometer: closer than that nobody can say on which side of the line it is
                double mi = one.away(lat, lng);
                c.drawText(mi == 0 ? "You are inside it." : mi < 1.5 ? "You are at its edge." : "You are " + ServiceLog.distance(mi).replace(" mi", " miles") + " from it.", 40f, 440f, here);
            }
        };
        add(details, oneBack, 0f, 0f, 1024f, 512f);
        // three lines of it can be seen, the rest is under the finger
        says = Ui.text(a, "", 24f, 300, 106, 0xffdfe1e4);
        says.setSingleLine(false);
        says.setLineSpacing(0f, 34f / (24f * 1.57f));
        box = new ScrollView(a) {
            // of a long text its bar would be a dot: it is never shorter than a third
            @Override
            protected int computeVerticalScrollRange() {
                return Math.min(super.computeVerticalScrollRange(), 3 * computeVerticalScrollExtent());
            }

            @Override
            protected int computeVerticalScrollOffset() {
                int all = super.computeVerticalScrollRange(), seen = computeVerticalScrollExtent();
                return all <= seen ? 0 : (int) ((long) super.computeVerticalScrollOffset() * (Math.min(all, 3 * seen) - seen) / (all - seen));
            }
        };
        box.setScrollbarFadingEnabled(false);
        box.addView(says, new ScrollView.LayoutParams(ScrollView.LayoutParams.MATCH_PARENT, ScrollView.LayoutParams.WRAP_CONTENT));
        add(details, box, 40f, 208f, 496f, 3f * 34f + 2f);
        near = new RadarView(a, 420f, 400f);
        near.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                allow();
            }
        });
        add(details, near, 564f, 96f, 420f, 400f);
        oneHead = head(details, "");
        Widgets.Pill ok = a.pillIn(details.v, details.pieces, "OK, got it", 828f, 21f, 156f, 46f, new Runnable() {
            @Override
            public void run() {
                if (one != null) Weather.dismiss(one);
                back();
            }
        });
        ok.big(18f);
        ok.set("OK, got it", true);
    }

    private void fillDetails() {
        if (one == null) return;
        // the newest word about it
        over = true;
        for (WeatherAlerts.Alert x : Weather.alerts()) if (x.key.equals(one.key)) {
            one = x;
            over = false;
        }
        oneHead.title(plain(one.event));
        oneHead.line(over ? "This alert no longer counts where the car is." : "From the weather service" + (one.sent == 0 ? "" : ", " + RadarView.clock(one.sent)));
        String all = one.brief();
        // what stands in the short words is not said twice
        if (!one.text.equals(all) && one.text.length() > all.length()) all += "\n\n" + one.text;
        if (!all.contentEquals(says.getText())) says.setText(all);
        near.outline(over ? null : one.shape, color(one));
        oneBack.invalidate();
    }

    // ---------- the warnings over every page ----------

    private Warn.Entry list(WeatherAlerts.Alert x) {
        return Warn.weather(x.key, x.event.toUpperCase(Locale.US), x.serious(), x.until == 0 ? "" : "until " + until(x), x);
    }

    @Override
    public void came(WeatherAlerts.Alert x, boolean first) {
        Warn.Entry e = list(x);
        if (first && x.serious()) Sender.chime();
        a.alertCame(e);
    }

    @Override
    public void changed() {
        List<String> there = new ArrayList<String>();
        for (WeatherAlerts.Alert x : Weather.alerts()) {
            there.add(x.key);
            list(x);
        }
        Warn.weatherLeft(there);
        a.alertLook();
        if (inFront && has(a.cur)) fill();
    }

    /** The one that lies over the page now, or null. */
    WeatherAlerts.Alert top() {
        for (WeatherAlerts.Alert x : Weather.showing()) if (a.cur != details || !then.contains(x.key)) return x;
        return null;
    }

    void ok(WeatherAlerts.Alert x) {
        Weather.dismiss(x);
    }
}
