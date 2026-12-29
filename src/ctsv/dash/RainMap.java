package ctsv.dash;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * The radar pictures around the car, from the National Weather Service's own map server: one picture of all radars together, so nobody
 * has to pick one, a new one every two minutes. Under them lie the main roads and the coast, two pictures of the Census Bureau's
 * public map, drawn as plain lines and without names. Everything shows the same piece of the map around the car, in the projection
 * every web map uses, in three steps: 430, 200 and 100 miles wide. The piece stays where it is until the car has come out of its
 * middle, 18 miles in the widest one, so what is there is not fetched again. No Android in here: it says what to fetch and keeps what
 * came, as the small files they are; Weather fetches it.
 */
final class RainMap {
    /** the piece of the map in the launcher's own measure: the page shows 944 x 416 of it, the rest is for the car to move */
    static final int W = 1040, H = 512;
    /** the steps, the widest first: how much of that measure a mile is */
    private static final double[] MILE = {2.4, 5.2, 10.4};
    static final int STEPS = MILE.length;
    /** the circle around the car, in miles */
    private static final int[] RING = {40, 20, 10};
    /** the newest six pictures run one after the other */
    static final int RUN = 6;
    /** a radar picture has a pixel for each kilometer; larger ones show nothing more */
    static final int RAIN_W = 780, RAIN_H = 384;
    /** all that came, of all steps together: six pictures of a wet day are 900 KB. While the page is closed it is only the newest one, the roads and the coast */
    private static final int MOST_BYTES = 1500000, MOST_CLOSED = 500000;
    /** the map server's sheets: name, south, north, west, east. The first one that fits */
    private static final Object[][] SHEETS = {{"conus", 21.0, 55.0, -130.0, -60.0}, {"alaska", 50.0, 72.0, -176.0, -126.0}, {"hawaii", 15.0, 26.0, -164.0, -151.0}, {"carib", 10.0, 25.0, -90.0, -60.0},
            {"guam", 9.0, 18.0, 140.0, 150.0}};
    private static final double EARTH = 6378137.0;

    /** One piece of the map. */
    static final class Box {
        final String sheet;
        final int step;
        final long west, south, east, north;

        private Box(String sheet, int step, double lat, double lng) {
            this.sheet = sheet;
            this.step = step;
            double x = mx(lng), y = my(lat), one = 1609.344 / Math.cos(Math.toRadians(lat)) / MILE[step];
            west = Math.round(x - W / 2 * one);
            east = Math.round(x + W / 2 * one);
            south = Math.round(y - H / 2 * one);
            north = Math.round(y + H / 2 * one);
        }

        /** Where a place is in the piece, from the left */
        double x(double lng) {
            return (mx(lng) - west) / (east - west) * W;
        }

        /** and from the top */
        double y(double lat) {
            return (north - my(lat)) / (north - south) * H;
        }

        /** The edge of another piece in this one: until the new pictures are there the old ones are shown larger or smaller. */
        double x(Box o, boolean right) {
            return ((right ? o.east : o.west) - west) / (double) (east - west) * W;
        }

        double y(Box o, boolean lower) {
            return (north - (lower ? o.south : o.north)) / (double) (north - south) * H;
        }

        /** the circle around the car */
        double ring() {
            return RING[step] * MILE[step];
        }

        String key() {
            return sheet + " " + step + " " + west + " " + south;
        }
    }

    static final class Picture {
        /** when the radars saw it, by their clock */
        final long at;
        final byte[] png;

        private Picture(long at, byte[] png) {
            this.at = at;
            this.png = png;
        }
    }

    private static double mx(double lng) {
        return EARTH * Math.toRadians(lng);
    }

    private static double my(double lat) {
        return EARTH * Math.log(Math.tan(Math.PI / 4 + Math.toRadians(lat) / 2));
    }

    static String sheet(double lat, double lng) {
        for (Object[] s : SHEETS) if (lat >= (Double) s[1] && lat <= (Double) s[2] && lng >= (Double) s[3] && lng <= (Double) s[4]) return (String) s[0];
        return null;
    }

    /** degrees: in the widest step up to seven miles beside the car, and the piece of the map is twenty wider than what is shown of it */
    private static final double[] ROUGH = {0.2, 0.1, 0.05};

    /** One step, and what is there of it. */
    private static final class Piece {
        Box box;
        final Map<Long, byte[]> have = new LinkedHashMap<Long, byte[]>();
        /** where it rains in those that were unpacked, see RainFrame */
        final Map<Long, byte[]> wet = new LinkedHashMap<Long, byte[]>();
        /** those that can't be read or have no room: they are not asked for again in this step */
        final java.util.Set<Long> skip = new java.util.HashSet<Long>();
        /** what lies under the rain: the roads, and the coast with the borders of the states; and when it may be asked for again */
        final byte[][] under = new byte[2][];
        final long[] wait = new long[2];

        void clear() {
            box = null;
            have.clear();
            wet.clear();
            skip.clear();
            under[0] = under[1] = null;
            wait[0] = wait[1] = 0;
        }

        /** It was there, or came, and does not stay. */
        void skip(long at) {
            have.remove(at);
            wet.remove(at);
            skip.add(at);
        }

        int bytes() {
            int n = (under[0] == null ? 0 : under[0].length) + (under[1] == null ? 0 : under[1].length);
            for (byte[] b : have.values()) n += b.length;
            return n;
        }
    }

    private final Piece[] pieces = {new Piece(), new Piece(), new Piece()};
    private int step;
    /** the times to show, the newest first, and how many of them are fetched */
    private final List<Long> want = new ArrayList<Long>();
    private int most = RUN;
    /** the list of the times has come, for this sheet */
    private boolean listed;

    private Piece now() {
        return pieces[step];
    }

    /** From here on it is about this step. What the others have stays: he goes back and forth. */
    void step(int s) {
        step = Math.max(0, Math.min(STEPS - 1, s));
    }

    int step() {
        return step;
    }

    /** The car is here. False when there is no radar picture of this place. */
    boolean at(double lat, double lng) {
        String s = sheet(lat, lng);
        if (s == null) {
            forget();
            return false;
        }
        Box b = now().box;
        if (b != null && !b.sheet.equals(s)) {
            forget();
            b = null;
        }
        if (b != null && Math.abs(b.x(lng) - W / 2) < 44 && Math.abs(b.y(lat) - H / 2) < 44) return true;
        now().clear();
        // whoever has the map needs to know no more than which piece of it
        double rough = ROUGH[step];
        now().box = new Box(s, step, Math.round(lat / rough) * rough, Math.round(lng / rough) * rough);
        return true;
    }

    Box box() {
        return now().box;
    }

    int bytes() {
        int n = 0;
        for (Piece p : pieces) n += p.bytes();
        return n;
    }

    /** The page is open: all of the run is wanted. */
    void open() {
        most = RUN;
    }

    /** The page is closed: of all that came only the newest picture of the widest step stays, with its roads and its coast, and only the newest one is wanted. */
    void rest() {
        for (int i = 1; i < STEPS; i++) pieces[i].clear();
        step = 0;
        most = 1;
        newest();
    }

    /** Not more than what may stay while the page is closed. */
    private void newest() {
        Piece p = now();
        for (int i = 0, n = 0; i < want.size(); i++) if (p.have.containsKey(want.get(i)) && ++n > most) p.have.remove(want.get(i));
        p.wet.keySet().retainAll(p.have.keySet());
        // the roads are kept as files too. The newest picture stays, however large: without it the same one would be fetched again and again
        for (int i = 0; i < 2 && p.bytes() > MOST_CLOSED; i++) p.under[i] = null;
    }

    /**
     * Room for so much more of this piece. There is one measure for all that came: the steps nobody looks at go first, then its own pictures
     * from before that time, the oldest first.
     */
    private boolean room(Piece p, int more, long before) {
        for (int i = 0; i < STEPS && bytes() + more > MOST_BYTES; i++) if (pieces[i] != p && i != step) pieces[i].clear();
        for (int i = want.size() - 1; i >= 0 && want.get(i) < before && bytes() + more > MOST_BYTES; i--) if (p.have.containsKey(want.get(i))) p.skip(want.get(i));
        return bytes() + more <= MOST_BYTES;
    }

    /** The list of the times there are. */
    String timesUrl() {
        Box box = box();
        return box == null ? null : "https://opengeo.ncep.noaa.gov/geoserver/" + box.sheet + "/ows?service=WMS&version=1.3.0&request=GetCapabilities";
    }

    /** Reads the times to show out of that list, the newest first; none when it is not in there. It is long: not on the main thread. */
    static List<Long> newest(String sheet, String xml) {
        List<Long> all = new ArrayList<Long>();
        int i = xml.indexOf("<Name>" + sheet + "_bref_qcd</Name>"), d = i < 0 ? -1 : xml.indexOf("<Dimension name=\"time\"", i), a = d < 0 ? -1 : xml.indexOf('>', d), b = a < 0 ? -1 : xml.indexOf('<', a);
        if (b < 0) return all;
        for (String s : xml.substring(a + 1, b).split(",")) {
            long t = WeatherAlerts.time(s.trim());
            if (t > 0) all.add(t);
        }
        java.util.Collections.sort(all, java.util.Collections.reverseOrder());
        return new ArrayList<Long>(all.subList(0, Math.min(RUN, all.size())));
    }

    /** They have come. False when there are none, or when they are for another sheet than the car is on. */
    boolean times(String sheet, List<Long> newest) {
        Box box = box();
        if (box == null || !box.sheet.equals(sheet) || newest.isEmpty()) return false;
        listed = true;
        want.clear();
        want.addAll(newest);
        for (Piece p : pieces) {
            p.have.keySet().retainAll(want);
            p.wet.keySet().retainAll(want);
            p.skip.retainAll(want);
        }
        return true;
    }

    boolean listed() {
        return listed;
    }

    /** The next picture to fetch, the newest first; 0 when all are there. */
    long next() {
        for (int i = 0, n = 0; i < want.size() && n < most; i++) {
            if (now().skip.contains(want.get(i))) continue;
            if (!now().have.containsKey(want.get(i))) return want.get(i);
            n++;
        }
        return 0;
    }

    String url(long at) {
        Box box = box();
        java.text.SimpleDateFormat f = new java.text.SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss.SSS'Z'", Locale.US);
        f.setTimeZone(java.util.TimeZone.getTimeZone("UTC"));
        // png8 is a third of the size and looks the same
        return "https://opengeo.ncep.noaa.gov/geoserver/" + box.sheet + "/ows?service=WMS&version=1.3.0&request=GetMap&layers=" + box.sheet + "_bref_qcd&styles=&crs=EPSG:3857&bbox=" + box.west + "," + box.south + ","
                + box.east + "," + box.north + "&width=" + RAIN_W + "&height=" + RAIN_H + "&format=image/png8&transparent=true&time=" + f.format(new java.util.Date(at));
    }

    /** The servers send their errors as text, with "all right" on the outside. */
    private static boolean isPicture(byte[] png, int w, int h) {
        // whole, from its first letters to its last ones, and of the size that was asked for: a larger one would take all the memory
        return png != null && png.length >= 60 && (png[0] & 255) == 0x89 && png[1] == 'P' && png[2] == 'N' && png[3] == 'G' && number(png, 16) == w && number(png, 20) == h
                && png[png.length - 8] == 'I' && png[png.length - 7] == 'E' && png[png.length - 6] == 'N' && png[png.length - 5] == 'D';
    }

    private static int number(byte[] b, int at) {
        return (b[at] & 255) << 24 | (b[at + 1] & 255) << 16 | (b[at + 2] & 255) << 8 | b[at + 3] & 255;
    }

    /** The piece this was asked for, when it is still one of ours. */
    private Piece of(String key) {
        for (Piece p : pieces) if (p.box != null && p.box.key().equals(key)) return p;
        return null;
    }

    /** False when it is no picture. */
    boolean came(String box, long at, byte[] png) {
        if (!isPicture(png, RAIN_W, RAIN_H)) return false;
        Piece p = of(box);
        if (p == null || !want.contains(at)) return true;     // for where the car was: nobody needs it any more
        // without it there would be no rain at all: then the coast and the roads make room, which are kept as files
        for (int i = 1; !room(p, png.length, at) && p.have.isEmpty() && i >= 0; i--) if (p.under[i] != null) {
            p.under[i] = null;
            p.wait[i] = Long.MAX_VALUE;
        }
        if (room(p, png.length, at)) p.have.put(at, png);
        else p.skip(at);
        if (most < RUN) newest();
        return true;
    }

    /** It looked like a picture and can't be read: as if it had not come. The same time in another step has nothing to do with that. */
    void broken(String box, long at) {
        Piece p = of(box);
        if (p != null && want.contains(at)) p.skip(at);
    }

    /** What there is, the oldest first: to run through. */
    List<Picture> pictures() {
        List<Picture> l = new ArrayList<Picture>();
        Map<Long, byte[]> have = now().have;
        for (int i = want.size() - 1; i >= 0; i--) if (have.containsKey(want.get(i))) l.add(new Picture(want.get(i), have.get(want.get(i))));
        return l;
    }

    // ---------- does it rain at all ----------

    /** a few single points in a clear sky are no rain: real pictures have them */
    private static final int STRAY = 8;

    /** The picture of that time was unpacked: so many wet points are in its squares. */
    void counted(String box, long at, byte[] squares) {
        Piece p = of(box);
        if (p != null && p.have.containsKey(at)) p.wet.put(at, squares);
    }

    /** None of the pictures that were looked at has rain in this piece around the car. False as long as nobody has looked at the newest one. */
    boolean dry(double lat, double lng, double w, double h) {
        Box box = box();
        List<Picture> l = pictures();
        if (box == null || l.isEmpty() || !now().wet.containsKey(l.get(l.size() - 1).at)) return false;
        int across = RainFrame.ACROSS;
        double x = box.x(lng), y = box.y(lat), one = W / (double) across;
        int left = Math.max(0, (int) ((x - w / 2) / one)), right = Math.min(across - 1, (int) ((x + w / 2) / one)), top = Math.max(0, (int) ((y - h / 2) / one)), end = Math.min(RainFrame.DOWN - 1, (int) ((y + h / 2) / one));
        for (byte[] b : now().wet.values()) {
            int n = 0;
            for (int j = top; j <= end; j++) for (int i = left; i <= right; i++) n += b[j * across + i];
            if (n > STRAY) return false;
        }
        return true;
    }

    // ---------- what lies under it ----------

    private static final String CENSUS = "https://tigerweb.geo.census.gov/arcgis/rest/services/TIGERweb/";
    /** their brightness is all that is read of them: the wide band of an interstate, the line in its middle, the highways and the coast. The colors are RadarView's */
    private static final String BAND = "150,150,150", LINE = "215,215,215";
    /**
     * Their layers with the interstates, the highways and the states, for every step the finer ones: more roads closer in. Each only shows between two
     * scales, and what counts as the scale hangs on the dots an inch: they are chosen so that it fits at every latitude.
     */
    private static final int[] BIG = {1, 2, 2}, SMALL = {3, 4, 5}, STATES = {8, 6, 4};
    private static final double[] SCALE = {1500000, 480000, 210000};

    private static String line(int id, int layer, String color, double width) {
        return "{\"id\":" + id + ",\"source\":{\"type\":\"mapLayer\",\"mapLayerId\":" + layer + "},\"drawingInfo\":{\"showLabels\":false,\"renderer\":{\"type\":\"simple\",\"symbol\":"
                + "{\"type\":\"esriSLS\",\"style\":\"esriSLSSolid\",\"color\":[" + color + ",255],\"width\":" + String.format(Locale.US, "%.1f", width) + "}}}}";
    }

    /** 0 = the roads, 1 = the coast. null = it is there. */
    String underUrl(int which) {
        Box box = box();
        if (box == null || now().under[which] != null) return null;
        int s = box.step, dots = (int) Math.max(8, Math.round(SCALE[s] * 0.0254 / ((box.east - box.west) / (double) W)));
        double k = 48.0 / dots;
        // the interstates wide with a line in the middle, the highways thin; then the edges of the states and nothing in them
        String what = which == 0 ? "[" + line(1, BIG[s], LINE, 1.8 * k) + "," + line(2, BIG[s], BAND, 7.5 * k) + "," + line(3, SMALL[s], BAND, 3 * k) + "]"
                : "[{\"id\":1,\"source\":{\"type\":\"mapLayer\",\"mapLayerId\":" + STATES[s] + "},\"drawingInfo\":{\"showLabels\":false,\"renderer\":{\"type\":\"simple\",\"symbol\":{\"type\":\"esriSFS\",\"style\":\"esriSFSNull\",\"outline\":"
                + "{\"type\":\"esriSLS\",\"style\":\"esriSLSSolid\",\"color\":[" + BAND + ",255],\"width\":" + String.format(Locale.US, "%.1f", 2 * k) + "}}}}}]";
        StringBuilder b = new StringBuilder();
        for (char c : what.toCharArray()) b.append("{}[]\":,".indexOf(c) < 0 ? String.valueOf(c) : "%" + Integer.toHexString(c).toUpperCase(Locale.US));
        // with a palette it is less than half as large and looks the same
        return CENSUS + (which == 0 ? "Transportation" : "State_County") + "/MapServer/export?bbox=" + box.west + "," + box.south + "," + box.east + "," + box.north + "&bboxSR=3857&imageSR=3857&size=" + W + "," + H
                + "&dpi=" + dots + "&transparent=true&format=png8&f=image&dynamicLayers=" + b;
    }

    boolean underCame(String box, int which, byte[] png) {
        if (!isPicture(png, W, H)) return false;
        Piece p = of(box);
        if (p == null) return true;
        // the newest rain is worth more than they are, and they are worth more than the older rain
        if (room(p, png.length, want.isEmpty() ? 0 : want.get(0))) p.under[which] = png;
        else p.wait[which] = Long.MAX_VALUE;
        if (most < RUN) newest();
        return true;
    }

    /** It can't be read: this one is not asked for again before then. */
    void underBroken(String box, int which, long until) {
        Piece p = of(box);
        if (p == null) return;
        p.under[which] = null;
        p.wait[which] = until;
    }

    /** It may be asked for, when it is not there. */
    boolean underMay(int which, long t) {
        return t >= now().wait[which];
    }

    /** There is no room for it: it does not come any more. */
    boolean underOut(int which) {
        return now().wait[which] == Long.MAX_VALUE;
    }

    /** null = not there */
    byte[] under(int which) {
        return now().under[which];
    }

    /** The place is not known any more. The step stays. */
    void forget() {
        want.clear();
        listed = false;
        for (Piece p : pieces) p.clear();
    }
}
