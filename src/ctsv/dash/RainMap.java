package ctsv.dash;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * The radar pictures around the car, from the National Weather Service's own map server: one picture of all radars together, so nobody
 * has to pick one, a new one every two minutes. Under them lie the main roads and the coast, two pictures of the Census Bureau's
 * public map, drawn in our own dark lines and without names. Everything shows the same piece of the map around the car, in the
 * projection every web map uses. The piece stays where it is until the car has come 18 miles out of its middle, so what is there is
 * not fetched again. No Android in here: it says what to fetch and keeps what came; Weather fetches it.
 */
final class RainMap {
    /** the piece of the map in the launcher's own measure: the page shows 944 x 416 of it, the rest is for the car to move */
    static final int W = 1040, H = 512;
    static final double MILE = 2.4;
    /** the newest six pictures run one after the other */
    static final int RUN = 6;
    /** a radar picture has a pixel for each kilometer; larger ones show nothing more */
    private static final int RAIN_W = 780, RAIN_H = 384;
    private static final int MOST_BYTES = 6000000;
    /** the map server's sheets: name, south, north, west, east. The first one that fits */
    private static final Object[][] SHEETS = {{"conus", 21.0, 55.0, -130.0, -60.0}, {"alaska", 50.0, 72.0, -176.0, -126.0}, {"hawaii", 15.0, 26.0, -164.0, -151.0}, {"carib", 10.0, 25.0, -90.0, -60.0},
            {"guam", 9.0, 18.0, 140.0, 150.0}};
    private static final double EARTH = 6378137.0;

    /** One piece of the map. */
    static final class Box {
        final String sheet;
        final double lat, lng;
        final long west, south, east, north;

        private Box(String sheet, double lat, double lng) {
            this.sheet = sheet;
            this.lat = lat;
            this.lng = lng;
            double x = mx(lng), y = my(lat), one = 1609.344 / Math.cos(Math.toRadians(lat)) / MILE;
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

        String key() {
            return sheet + " " + west + " " + south;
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

    /** degrees: up to seven miles beside the car, and the piece of the map is twenty wider than what is shown of it */
    private static final double ROUGH = 0.2;
    private Box box;
    /** the times to show, the newest first, and what is there of them */
    private final List<Long> want = new ArrayList<Long>();
    private final Map<Long, byte[]> have = new LinkedHashMap<Long, byte[]>();
    /** what lies under the rain: the roads, and the coast with the borders of the states */
    private final byte[][] under = new byte[2][];

    /** The car is here. False when there is no radar picture of this place. */
    boolean at(double lat, double lng) {
        String s = sheet(lat, lng);
        if (s == null) {
            box = null;
            have.clear();
            want.clear();
            under[0] = under[1] = null;
            return false;
        }
        if (box != null && box.sheet.equals(s) && Math.abs(box.x(lng) - W / 2) < 44 && Math.abs(box.y(lat) - H / 2) < 44) return true;
        // whoever has the map needs to know no more than which piece of it
        box = new Box(s, Math.round(lat / ROUGH) * ROUGH, Math.round(lng / ROUGH) * ROUGH);
        have.clear();
        under[0] = under[1] = null;
        return true;
    }

    Box box() {
        return box;
    }

    /** The list of the times there are. */
    String timesUrl() {
        return box == null ? null : "https://opengeo.ncep.noaa.gov/geoserver/" + box.sheet + "/ows?service=WMS&version=1.3.0&request=GetCapabilities";
    }

    /** Reads that list. False when it is not in there. */
    boolean times(String xml) {
        if (box == null) return false;
        int i = xml.indexOf("<Name>" + box.sheet + "_bref_qcd</Name>"), d = i < 0 ? -1 : xml.indexOf("<Dimension name=\"time\"", i), a = d < 0 ? -1 : xml.indexOf('>', d), b = a < 0 ? -1 : xml.indexOf('<', a);
        if (b < 0) return false;
        List<Long> all = new ArrayList<Long>();
        for (String s : xml.substring(a + 1, b).split(",")) {
            long t = WeatherAlerts.time(s.trim());
            if (t > 0) all.add(t);
        }
        if (all.isEmpty()) return false;
        java.util.Collections.sort(all);
        want.clear();
        for (int k = all.size() - 1; k >= 0 && want.size() < RUN; k--) want.add(all.get(k));
        have.keySet().retainAll(want);
        return true;
    }

    /** The next picture to fetch, the newest first; 0 when all are there. */
    long next() {
        for (long t : want) if (!have.containsKey(t)) return t;
        return 0;
    }

    String url(long at) {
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

    /** False when it is no picture. */
    boolean came(String box, long at, byte[] png) {
        if (!isPicture(png, RAIN_W, RAIN_H)) return false;
        if (this.box == null || !this.box.key().equals(box) || !want.contains(at)) return true;     // for where the car was: nobody needs it any more
        int all = png.length;
        for (byte[] b : have.values()) all += b.length;
        if (all <= MOST_BYTES) have.put(at, png);
        else want.remove(at);
        return true;
    }

    /** It looked like a picture and can't be read: as if it had not come. It is asked for again with the next list of times. */
    void broken(long at) {
        want.remove(at);
        have.remove(at);
    }

    /** What there is, the oldest first: to run through. */
    List<Picture> pictures() {
        List<Picture> l = new ArrayList<Picture>();
        for (int i = want.size() - 1; i >= 0; i--) if (have.containsKey(want.get(i))) l.add(new Picture(want.get(i), have.get(want.get(i))));
        return l;
    }

    // ---------- what lies under it ----------

    private static final String CENSUS = "https://tigerweb.geo.census.gov/arcgis/rest/services/TIGERweb/", MAIN = "44,52,60", MIDDLE = "61,71,81";

    private static String line(int id, int layer, String color, String width) {
        return "{\"id\":" + id + ",\"source\":{\"type\":\"mapLayer\",\"mapLayerId\":" + layer + "},\"drawingInfo\":{\"showLabels\":false,\"renderer\":{\"type\":\"simple\",\"symbol\":"
                + "{\"type\":\"esriSLS\",\"style\":\"esriSLSSolid\",\"color\":[" + color + ",255],\"width\":" + width + "}}}}";
    }

    /** 0 = the roads, 1 = the coast. null = it is there. */
    String underUrl(int which) {
        if (box == null || under[which] != null) return null;
        // the interstates wide with a line in the middle, the highways thin; then the edges of the states and nothing in them
        String what = which == 0 ? "[" + line(1, 1, MIDDLE, "1.8") + "," + line(2, 1, MAIN, "7.5") + "," + line(3, 3, MAIN, "3") + "]"
                : "[{\"id\":1,\"source\":{\"type\":\"mapLayer\",\"mapLayerId\":8},\"drawingInfo\":{\"showLabels\":false,\"renderer\":{\"type\":\"simple\",\"symbol\":{\"type\":\"esriSFS\",\"style\":\"esriSFSNull\",\"outline\":"
                + "{\"type\":\"esriSLS\",\"style\":\"esriSLSSolid\",\"color\":[" + MIDDLE + ",255],\"width\":2}}}}}]";
        StringBuilder b = new StringBuilder();
        for (char c : what.toCharArray()) b.append("{}[]\":,".indexOf(c) < 0 ? String.valueOf(c) : "%" + Integer.toHexString(c).toUpperCase(Locale.US));
        // 48 dots an inch: at more the server leaves the highways out
        return CENSUS + (which == 0 ? "Transportation" : "State_County") + "/MapServer/export?bbox=" + box.west + "," + box.south + "," + box.east + "," + box.north + "&bboxSR=3857&imageSR=3857&size=" + W + "," + H
                + "&dpi=48&transparent=true&format=png32&f=image&dynamicLayers=" + b;
    }

    boolean underCame(String box, int which, byte[] png) {
        if (!isPicture(png, W, H)) return false;
        if (this.box != null && this.box.key().equals(box)) under[which] = png;
        return true;
    }

    void underBroken(int which) {
        under[which] = null;
    }

    /** null = not there */
    byte[] under(int which) {
        return under[which];
    }

    /** The place is not known any more. */
    void forget() {
        box = null;
        want.clear();
        have.clear();
        under[0] = under[1] = null;
    }
}
