package ctsv.notify;

import org.json.JSONException;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** A place that was shared to the app. No Android in here. */
final class Place {
    /** the radio takes these links and no others: src/ctsv/dash/MapPlace.java */
    private static final Pattern LINK = Pattern.compile("https://(maps\\.app\\.goo\\.gl/|goo\\.gl/maps/|(www\\.)?google\\.com/maps[/?@]|maps\\.google\\.com/)"
            + "[A-Za-z0-9._~:/?#@!$&'()*+,;=%-]{0,500}");
    /** the ones that say nothing by themselves: only Google knows where they lead */
    private static final Pattern SHORT = Pattern.compile("https://(maps\\.app\\.goo\\.gl/|goo\\.gl/maps/).+");
    private static final Pattern PHONE = Pattern.compile("\\+?[\\d() .-]{7,20}");
    private static final int MOST = 200;
    private static final String NO_NAME = "Place from Google Maps";

    final String name, address, link;
    /** the same place keeps its number when its address is added, so it is not sent twice */
    final long id;
    /** the phone's clock when it began to wait for the radio, 0 = it does not */
    long at;

    Place(String name, String address, String link, long id) {
        this.name = name;
        this.address = address;
        this.link = link;
        this.id = id;
    }

    /** From what an app hands over when somebody taps Share: a subject, and lines of text with a link. Null when it is no place. */
    static Place of(String subject, String text) {
        String all = text == null ? "" : text.trim(), title = one(subject);
        Matcher m = LINK.matcher(all);
        String link = m.find() ? m.group() : "";
        if (!link.isEmpty()) all = all.replace(link, "\n");
        // a page from somewhere else
        if (all.contains("://")) return null;
        ArrayList<String> lines = new ArrayList<String>();
        for (String l : all.split("\n")) {
            String s = one(l);
            if (!s.isEmpty() && !PHONE.matcher(s).matches()) lines.add(s);
        }
        if (link.isEmpty() && (lines.isEmpty() || lines.size() > 3 || all.length() > MOST)) return null;
        if (title.isEmpty() && !lines.isEmpty()) title = lines.get(0);
        lines.remove(title);
        StringBuilder a = new StringBuilder();
        for (int i = 0; i < lines.size() && i < 3; i++) a.append(i > 0 ? ", " : "").append(lines.get(i));
        // the name may be in front of the address once more
        String address = a.toString();
        if (!title.isEmpty() && address.startsWith(title + ", ")) address = address.substring(title.length() + 2);
        if (title.isEmpty()) title = NO_NAME;
        Place p = new Place(cut(title), cut(address), link, 1 + (new java.util.Random().nextLong() >>> 12));
        // a long link has the address in itself: nobody has to be asked for it
        return p.address.isEmpty() && !link.isEmpty() && !p.isShort() ? p.led(link) : p;
    }

    private boolean isShort() {
        return SHORT.matcher(link).matches();
    }

    /** Its address is only known to Google. */
    boolean asks() {
        return address.isEmpty() && isShort();
    }

    /** Google Maps shares a name and a short link. Where the link leads has the address in it: this place with it, or the same one. */
    Place led(String to) {
        Matcher m = Pattern.compile("https://(www\\.)?google\\.com/maps/?(place/|\\?q=|search/)([^/?&]+)").matcher(to == null ? "" : to);
        if (!m.lookingAt()) return this;
        String s;
        try {
            s = one(java.net.URLDecoder.decode(m.group(3), "UTF-8"));
        } catch (java.io.UnsupportedEncodingException | IllegalArgumentException e) {
            return this;
        }
        String n = name;
        int c = s.indexOf(", ");
        // shared without a name: the first part of what stands there is one
        if (n.equals(NO_NAME) && !s.isEmpty()) n = cut(c < 0 ? s : s.substring(0, c));
        if (s.startsWith(n + ", ")) s = s.substring(n.length() + 2);
        else if (s.equals(n)) s = "";
        return s.isEmpty() && n.equals(name) ? this : new Place(n, cut(s), link, id);
    }

    private static String one(String s) {
        return s == null ? "" : s.replaceAll("[\\p{Cntrl}\\s]+", " ").trim();
    }

    private static String cut(String s) {
        return s.length() > MOST ? s.substring(0, MOST) : s;
    }

    /** Two lines on the screen: the street, and the rest. */
    String lines() {
        int c = address.indexOf(", ");
        return c < 0 ? address : address.substring(0, c) + "\n" + address.substring(c + 2);
    }

    /** place: the radio can see that it has this one already, when only its answer was lost */
    JSONObject json() throws JSONException {
        return new JSONObject().put("name", name).put("addr", address).put("link", link).put("place", id);
    }

    String save() {
        try {
            return json().put("time", at).toString();
        } catch (JSONException e) {
            return null;
        }
    }

    static Place load(String s) {
        try {
            JSONObject j = new JSONObject(s);
            String name = j.optString("name");
            if (name.isEmpty()) return null;
            Place p = new Place(name, j.optString("addr"), j.optString("link"), j.optLong("place"));
            p.at = j.optLong("time");
            return p;
        } catch (Exception e) {
            return null;
        }
    }
}
