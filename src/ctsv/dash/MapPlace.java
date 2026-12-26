package ctsv.dash;

import java.util.regex.Pattern;

/** A place from the phone, as the address the radio's map app opens. No Android in here, so the tests can play it. */
final class MapPlace {
    private MapPlace() {
    }

    static final String GOOGLE = "com.google.android.apps.maps", WAZE = "com.waze";

    /** the links Google Maps itself shares, and no others: whatever comes from the phone is opened on the radio */
    private static final Pattern LINK = Pattern.compile("https://(maps\\.app\\.goo\\.gl/|goo\\.gl/maps/|(www\\.)?google\\.com/maps[/?@]|maps\\.google\\.com/)"
            + "[A-Za-z0-9._~:/?#@!$&'()*+,;=%-]{0,500}");

    static boolean isLink(String s) {
        return s != null && LINK.matcher(s).matches();
    }

    /** What to open in that app, or null when it can't do anything with this place. */
    static String uri(String app, String name, String address, String link) {
        // the link is the very place; its name alone may be that of another one
        if (app.equals(GOOGLE) && isLink(link)) return link;
        String q = address.isEmpty() ? name : name.isEmpty() || address.startsWith(name) ? address : name + ", " + address;
        if (q.isEmpty()) return null;
        try {
            return "geo:0,0?q=" + java.net.URLEncoder.encode(q, "UTF-8").replace("+", "%20");
        } catch (java.io.UnsupportedEncodingException e) {
            return null;
        }
    }
}
