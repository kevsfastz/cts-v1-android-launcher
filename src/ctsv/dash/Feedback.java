package ctsv.dash;

import android.content.SharedPreferences;

import org.json.JSONObject;

import java.util.List;

/**
 * What an owner sends about the launcher: "How's it going?", and the words of "Something doesn't work". Without internet it waits in the settings and goes out later, the oldest
 * first. No Android in here but the settings' own interface.
 */
final class Feedback {
    private Feedback() {
    }

    /** the setting: what has not gone out yet, one line each */
    static final String KEY = "feedbackOwed";
    static final String[] ANSWER = {"Yes", "Mostly", "No"};
    private static final int MOST = 5, LONGEST = 3000;

    // ---------- who it is ----------

    /** the setting: his name, if he wants an answer. Only in what he sends himself with "Send", and nowhere else, also not in the log. */
    static final String NAME = "_replyName", ASK_NAME = "Your name on Facebook, if you want an answer";
    static final int NAME_MOST = 60;

    static String name(SharedPreferences sp) {
        Object v = sp.getAll().get(NAME);
        return v instanceof String ? clean((String) v) : "";
    }

    /** Remembered for the next time; empty = forgotten. */
    static void name(SharedPreferences sp, String name) {
        String n = clean(name);
        if (n.equals(name(sp)) && n.isEmpty() != sp.contains(NAME)) return;
        sp.edit().putString(NAME, n.isEmpty() ? null : n).apply();
    }

    /** One line, however it was typed. */
    private static String clean(String name) {
        String n = name.replaceAll("[\\s\\p{Cntrl}\\u2028\\u2029]+", " ").trim();
        if (n.length() > NAME_MOST) n = n.substring(0, NAME_MOST).trim();
        return n;
    }

    /** The same text with his name in the first line; without one it stays as it is. */
    static String from(String name, String text) {
        String n = clean(name);
        // numbers and mail addresses go, as everywhere; a long name in one word is not one of those
        if (n.matches(".*[\\d@].*")) n = Scrub.text(n).replaceAll("^[. ]+$", "");
        return n.isEmpty() ? text : "From: " + n + "\n" + text;
    }

    private static final int MOST_BYTES = 60000;
    /** what somebody can write himself about a problem */
    static final int WORDS = 1500;

    /** What goes out with "Something doesn't work": his name if he wants, his own words, then exactly what the card has shown. */
    static String problem(String name, String words, String about) {
        String p = Scrub.text(words.trim());
        String all = from(name, (p.length() > WORDS ? p.substring(0, WORDS) : p) + "\n\n" + about);
        // the other side counts bytes
        while (bytes(all) > MOST_BYTES) all = all.substring(0, all.length() - Math.max(1, (bytes(all) - MOST_BYTES) / 4));
        return all;
    }

    private static int bytes(String s) {
        return s.getBytes(java.nio.charset.StandardCharsets.UTF_8).length;
    }

    // ---------- "How's it going?" ----------

    /** What goes out: his name if he wants, his answer, his words, and about the car, the radio and the version. answer -1 = he picked none. */
    static String text(String name, int answer, String words, String about) {
        String w = Scrub.text(words.trim());
        if (w.length() > LONGEST) w = w.substring(0, LONGEST);
        return from(name, "How's it going?\nEverything working: " + (answer < 0 ? "not said" : ANSWER[answer]) + "\n" + (w.isEmpty() ? "" : w + "\n") + "\n" + about.trim());
    }

    /**
     * The same questions on his phone, where it is easier to type: what the radio knows stands in the address already, behind the "#", which
     * a browser keeps to itself. Nothing about him is in it. year 0 = not known. "" = this build has nowhere to send it.
     */
    static String link(String reports, String version, int year, String radio) {
        if (!reports.startsWith("https://") || !reports.endsWith("/report")) return "";
        String r = radio.replaceAll("[^A-Za-z0-9,._-]+", " ").trim();
        if (r.length() > 60) r = r.substring(0, 60).trim();
        return reports.substring(0, reports.length() - "/report".length()) + "/feedback#v=" + version.replaceAll("[^A-Za-z0-9.-]", "") + (year > 0 ? "&y=" + year : "") + (r.isEmpty() ? "" : "&x=" + r.replace(' ', '+'));
    }

    private static List<Object> all(SharedPreferences sp) {
        Object v = sp.getAll().get(KEY);
        return Lines.read(v instanceof String ? (String) v : "");
    }

    /** Before it is sent, so it is not lost when the key goes off meanwhile; it goes with out(). Of more than a few the oldest goes. False: the radio could not save it. */
    static boolean later(SharedPreferences sp, String code, String text) {
        List<Object> l = all(sp);
        for (int i = l.size() - 1; i >= 0; i--) if (l.get(i) instanceof JSONObject && code.equals(((JSONObject) l.get(i)).opt("code"))) l.remove(i);
        JSONObject o = new JSONObject();
        Lines.put(o, "code", code);
        Lines.put(o, "text", text);
        l.add(o);
        while (l.size() > MOST) l.remove(0);
        // on the storage before anything goes out: the key may go off in the next second
        return sp.edit().putString(KEY, Lines.write(l)).commit();
    }

    /** They did not take this one: the others are not kept waiting by it. */
    static void last(SharedPreferences sp, String code) {
        List<Object> l = all(sp);
        for (int i = 0; i < l.size() - 1; i++) if (l.get(i) instanceof JSONObject && code.equals(((JSONObject) l.get(i)).opt("code"))) {
            l.add(l.remove(i));
            sp.edit().putString(KEY, Lines.write(l)).apply();
            return;
        }
    }

    /** The oldest one that waits: its code and its text, or null. */
    static String[] next(SharedPreferences sp) {
        for (Object o : all(sp)) {
            Object c = o instanceof JSONObject ? ((JSONObject) o).opt("code") : null, t = o instanceof JSONObject ? ((JSONObject) o).opt("text") : null;
            if (c instanceof String && t instanceof String) return new String[]{(String) c, (String) t};
        }
        return null;
    }

    /** That one is out. What can't be read goes with it. */
    static void out(SharedPreferences sp, String code) {
        List<Object> l = all(sp);
        for (int i = l.size() - 1; i >= 0; i--) if (!(l.get(i) instanceof JSONObject) || code.equals(((JSONObject) l.get(i)).opt("code"))) l.remove(i);
        sp.edit().putString(KEY, l.isEmpty() ? null : Lines.write(l)).apply();
    }
}
