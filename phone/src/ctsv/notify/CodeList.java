package ctsv.notify;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.regex.Pattern;

/** The trouble codes as the radio read them last. No Android in here. */
final class CodeList {
    static final class Code {
        /** words: GM's name for it. part and means: the same in plain words, or "" from a radio that does not send them */
        final String number, computer, words, part, means;
        final boolean now;

        Code(String number, String computer, String words, String part, String means, boolean now) {
            this.number = number;
            this.computer = computer;
            this.words = words;
            this.part = part;
            this.means = means;
            this.now = now;
        }
    }

    static final String NO_WORDS = "No description for this code yet";
    private static final Pattern NUMBER = Pattern.compile("[PCBU][0-3][0-9A-F]{3}"), VIN = Pattern.compile("(?i)\\b[A-HJ-NPR-Z0-9]{17}\\b");
    private static final int MOST = 200;

    /** the phone's clock when they were read */
    final long at;
    /** so many of the car's computers answered */
    final int answered;
    /** so many codes that could not be read; -1: there was no list at all */
    int lost;
    /** the computers that did not answer: nobody knows anything about those */
    final ArrayList<String> silent = new ArrayList<String>();
    final ArrayList<Code> now = new ArrayList<Code>(), before = new ArrayList<Code>();

    private CodeList(long at, int answered) {
        this.at = at;
        this.answered = answered;
    }

    static CodeList of(JSONObject j, long at) {
        CodeList l = new CodeList(at, Math.max(0, j.optInt("from")));
        JSONArray a = j.optJSONArray("silent");
        for (int i = 0; a != null && i < a.length() && i < 40; i++) {
            String s = plain(a.optString(i), 40);
            if (!s.isEmpty()) l.silent.add(s);
        }
        a = j.optJSONArray("list");
        l.lost = a == null ? -1 : Math.max(Math.max(0, j.optInt("lost")), a.length() - MOST);
        for (int i = 0; a != null && i < a.length() && i < MOST; i++) {
            JSONObject o = a.optJSONObject(i);
            if (o == null || !NUMBER.matcher(o.optString("c")).matches()) {
                l.lost++;
                continue;
            }
            String words = plain(o.optString("d"), 160);
            Code c = new Code(o.optString("c"), plain(o.optString("m"), 40), words.isEmpty() ? NO_WORDS : words, plain(o.optString("p"), 80), plain(o.optString("x"), 300),
                    o.optBoolean("now"));
            (c.now ? l.now : l.before).add(c);
        }
        return l;
    }

    /** This text is copied and sent to others: one line, and never the car's own number in it. */
    private static String plain(String s, int most) {
        String t = VIN.matcher(s.replaceAll("[\\p{Cntrl}\\s]+", " ").trim()).replaceAll("...");
        return t.length() > most ? t.substring(0, most) : t;
    }

    boolean none() {
        return now.isEmpty() && before.isEmpty();
    }

    String text() {
        // it is read somewhere else and later: no "now" in it
        StringBuilder b = new StringBuilder("CTS-V trouble codes, read ").append(Words.full(at)).append('\n');
        part(b, "At the time of the scan", now);
        part(b, "From before", before);
        if (!silent.isEmpty()) b.append(noAnswer()).append('\n');
        if (lost > 0) b.append("And ").append(lost).append(lost == 1 ? " code" : " codes").append(" the app could not read\n");
        return b.toString();
    }

    /** "No answer from OnStar, XM.", or "" when all of them did or an older radio does not say it. */
    String noAnswer() {
        return silent.isEmpty() ? "" : "No answer from " + String.join(", ", silent) + ".";
    }

    private static void part(StringBuilder b, String title, ArrayList<Code> l) {
        if (l.isEmpty()) return;
        b.append(title).append('\n');
        for (Code c : l) {
            b.append(c.number).append(' ').append(c.computer).append(": ").append(c.words).append('\n');
            if (!c.means.isEmpty()) b.append("   ").append(c.part.isEmpty() ? "" : c.part + ". ").append(c.means).append('\n');
        }
    }

    String save() {
        try {
            JSONArray a = new JSONArray();
            for (ArrayList<Code> l : java.util.Arrays.asList(now, before)) for (Code c : l) {
                a.put(new JSONObject().put("c", c.number).put("m", c.computer).put("d", c.words.equals(NO_WORDS) ? "" : c.words).put("p", c.part).put("x", c.means)
                        .put("now", c.now));
            }
            JSONObject j = new JSONObject().put("time", at).put("from", answered);
            if (lost >= 0) j.put("list", a);
            if (lost > 0) j.put("lost", lost);
            if (!silent.isEmpty()) j.put("silent", new JSONArray(silent));
            return j.toString();
        } catch (JSONException e) {
            return null;
        }
    }

    static CodeList load(String s) {
        try {
            JSONObject j = new JSONObject(s);
            return j.optLong("time") <= 0 ? null : of(j, j.optLong("time"));
        } catch (Exception e) {
            return null;
        }
    }
}
