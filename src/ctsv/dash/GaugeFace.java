package ctsv.dash;

import java.util.ArrayList;
import java.util.List;

/**
 * The looks of the gauge pages and the pages the launcher comes with. A look is a background, one color for the line under the page's
 * name, and for the launcher's own pages where everything stands. Readings are white on every page; yellow and red only ever mean
 * a limit. No Android in here.
 */
enum GaugeFace {
    MAIN("main", "Main", 0, null),
    DAILY("daily", "Daily", 0xff7cc9ff, "face_daily.png"),
    SPORT("sport", "Sport", 0xffe0263f, "face_sport.png"),
    TRACK("track", "Track", 0, "face_track.png"),
    WARM("warm", "Warm-up", 0xffb9a6ff, "face_warm.png"),
    TUNING("tuning", "Tuning", 0xff35e3c4, "face_tuning.png");

    /** key: what is kept in the settings. picture: null = the background of the theme */
    final String key, name, picture;
    private final int accent;

    GaugeFace(String key, String name, int accent, String picture) {
        this.key = key;
        this.name = name;
        this.accent = accent;
        this.picture = picture;
    }

    /** The line under the page's name: on Track it is the color of the shift light. */
    int accent() {
        return this == TRACK ? ShiftLight.color() : accent == 0 ? Theme.cur.acc : accent;
    }

    static GaugeFace of(String key) {
        for (GaugeFace f : values()) if (f.key.equals(key)) return f;
        return MAIN;
    }

    // ---------- where everything stands ----------

    /** What GaugePages.Page.set() says: the launcher's own arrangements. EQUAL is the page of 2.2.0; "" is a page of 1 to 8 places. */
    static final String EQUAL = "equal", TRACK_SET = "track", WARM_SET = "warm";

    static String set(GaugePages.Page p) {
        // 2.2.0 did not know any, and its page stays as it was made
        return p.set().isEmpty() && p.id().equals(GaugePages.MINE) && p.look().isEmpty() ? EQUAL : p.set();
    }

    /** A page that is no page of places. */
    static boolean fixed(GaugePages.Page p) {
        return set(p).equals(TRACK_SET) || set(p).equals(WARM_SET);
    }

    static GaugeSpot[] spots(String set, int n) {
        switch (set) {
            case EQUAL:
                return GaugeSpot.equal(n);
            case "main":
                return GaugeSpot.own(6);
            case "daily":
                GaugeSpot[] d = new GaugeSpot[5];
                d[0] = GaugeSpot.under(250f, 290f, 128f, 420f).area(40f, 98f, 452f, 410f);
                for (int i = 0; i < 4; i++) d[i + 1] = GaugeSpot.row(540f, 96f + 102f * i, 444f);
                return d;
            case "sport":
                return new GaugeSpot[]{GaugeSpot.under(512f, 270f, 156f, 420f).area(302f, 90f, 420f, 356f), GaugeSpot.under(150f, 178f, 60f, 220f), GaugeSpot.under(150f, 388f, 60f, 220f),
                        GaugeSpot.top(874f, 226f, 84f, 310f, 338f, 220f, 400f).area(752f, 192f, 244f, 206f)};
            case "tuning":
                return new GaugeSpot[]{GaugeSpot.wide(), GaugeSpot.top(822f, 122f, 56f, 184f, 204f, 260f, 280f).area(664f, 92f, 322f, 188f),
                        GaugeSpot.top(822f, 330f, 56f, 392f, 412f, 260f, 490f).area(664f, 300f, 322f, 196f), GaugeSpot.top(136f, 386f, 56f, 448f, 462f, 160f, 510f).area(34f, 356f, 196f, 154f),
                        GaugeSpot.top(333f, 386f, 56f, 448f, 462f, 160f, 510f).area(236f, 356f, 194f, 154f), GaugeSpot.top(530f, 386f, 56f, 448f, 462f, 160f, 510f).area(436f, 356f, 196f, 154f)};
            default:
                return GaugeSpot.own(n);
        }
    }

    // ---------- the pages it comes with ----------

    private static GaugePages.Page page(GaugeFace f, String... places) {
        GaugePages.Page p = new GaugePages.Page(f.key, f.name, f.key);
        p.set(f.key);
        for (String x : places) {
            int cut = x.indexOf(' ');
            GaugePages.Place place = new GaugePages.Place(cut < 0 ? x : x.substring(0, cut));
            if (cut > 0) place.style(x.substring(cut + 1));
            p.places.add(place);
        }
        return p;
    }

    /** year: the engine of 2004 and 2005 does not know its oil temperature, there the transmission's takes its place. */
    static List<GaugePages.Page> ready(int year) {
        boolean ls6 = year == 2004 || year == 2005;
        List<GaugePages.Page> l = new ArrayList<GaugePages.Page>();
        l.add(page(MAIN, "oil round", "cool round", "intake round", "batt round", "side round", "fuel bar"));
        l.add(page(DAILY, "cool round", "oil bar", "batt bar", "fuel bar", "outside number"));
        l.add(page(SPORT, "rpm needle", "oil round", (ls6 ? "trans" : GaugeValue.OIL_TEMP) + " round", "side zero"));
        l.add(page(TRACK));
        l.add(page(WARM));
        l.add(page(TUNING, Book.WIDEBAND + " graph", "10.trim_long_1 zero", "10.trim_long_2 zero", "10.knock graph", "10.spark number", "10.maf number"));
        return l;
    }

    static GaugePages.Page ready(String id, int year) {
        for (GaugePages.Page p : ready(year)) if (p.id().equals(id)) return p;
        return null;
    }

    /** How a place looks when nobody has picked anything. */
    static GaugeStyle style(GaugePages.Page p, GaugePages.Place at, GaugeValue v) {
        if (at.style().isEmpty() && set(p).equals(EQUAL) && GaugeStyle.fits(GaugeStyle.ROUND, v)) return GaugeStyle.ROUND;
        return GaugeStyle.of(at.style(), v);
    }

    /** "5 gauges": what stands beside the name in the list of pages. */
    static String what(GaugePages.Page p) {
        if (set(p).equals(TRACK_SET)) return "Shift light";
        if (set(p).equals(WARM_SET)) return "3 bars";
        int n = 0;
        for (GaugePages.Place x : p.places) if (!x.value().isEmpty()) n++;
        return n == 0 ? "Empty" : n == 1 ? "1 gauge" : n + " gauges";
    }
}
