package ctsv.notify;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.regex.Pattern;

/** The trouble codes as the radio read them last. No Android in here. */
final class CodeList {
    static final class Code {
        /**
         * words: GM's name for it. part and means: the same in plain words, or "" from a radio that does not send them. quiet: why it is
         * non-critical, or "" when it is not or an older radio does not say it; line: with which others it stands together then
         */
        final String number, computer, words, part, means, quiet, line;
        final boolean now;

        Code(String number, String computer, String words, String part, String means, String quiet, String line, boolean now) {
            this.number = number;
            this.computer = computer;
            this.words = words;
            this.part = part;
            this.means = means;
            this.quiet = quiet;
            this.line = line;
            this.now = now;
        }
    }

    static final String ENGINE = "Engine";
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
    /** false: an older radio, which does not say who that was */
    private boolean told;
    /** what the engine has stands apart and first, now and from before; the others in the order of the radio */
    final ArrayList<Code> engine = new ArrayList<Code>();
    final ArrayList<Code> now = new ArrayList<Code>(), before = new ArrayList<Code>(), quiet = new ArrayList<Code>();

    private CodeList(long at, int answered) {
        this.at = at;
        this.answered = answered;
    }

    static CodeList of(JSONObject j, long at) {
        CodeList l = new CodeList(at, Math.max(0, j.optInt("from")));
        JSONArray a = j.optJSONArray("silent");
        l.told = a != null;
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
                    plain(o.optString("q"), 120), plain(o.optString("g"), 80), o.optBoolean("now"));
            (!c.quiet.isEmpty() ? l.quiet : c.computer.equals(ENGINE) ? l.engine : c.now ? l.now : l.before).add(c);
        }
        return l;
    }

    /** This text is copied and sent to others: one line, and never the car's own number in it. */
    private static String plain(String s, int most) {
        String t = VIN.matcher(s.replaceAll("[\\p{Cntrl}\\s]+", " ").trim()).replaceAll("...");
        return t.length() > most ? t.substring(0, most) : t;
    }

    /** The non-critical ones as the radio shows them: what belongs together is one line. From a radio that does not say it each stands alone. */
    ArrayList<ArrayList<Code>> lines() {
        ArrayList<ArrayList<Code>> l = new ArrayList<ArrayList<Code>>();
        for (Code c : quiet) {
            ArrayList<Code> with = null;
            for (ArrayList<Code> x : l) if (!c.line.isEmpty() && x.get(0).line.equals(c.line) && x.get(0).quiet.equals(c.quiet)) with = x;
            if (with == null) l.add(with = new ArrayList<Code>());
            with.add(c);
        }
        return l;
    }

    /** "U1000  U1016": each number once. */
    static String numbers(ArrayList<Code> l) {
        java.util.LinkedHashSet<String> s = new java.util.LinkedHashSet<String>();
        for (Code c : l) s.add(c.number);
        return String.join("  ", s);
    }

    boolean none() {
        return engine.isEmpty() && now.isEmpty() && before.isEmpty() && quiet.isEmpty();
    }

    String text() {
        // it is read somewhere else and later: no "now" in it
        StringBuilder b = new StringBuilder("CTS-V trouble codes, read ").append(Words.full(at)).append('\n');
        ArrayList<Code> is = new ArrayList<Code>(), was = new ArrayList<Code>();
        for (Code c : engine) (c.now ? is : was).add(c);
        part(b, "Engine, at the time of the scan", is);
        part(b, "Engine, old codes", was);
        part(b, "At the time of the scan", now);
        part(b, "Old", before);
        part(b, "Non-critical", quiet);
        if (!silent.isEmpty()) b.append(noAnswer()).append('\n');
        if (lost > 0) b.append("And ").append(lost).append(lost == 1 ? " code" : " codes").append(" the app could not read\n");
        return b.toString();
    }

    /** What stands beside the engine when none of its codes is important, in the words of the radio, or "": nobody knows. */
    String engineSays() {
        for (Code c : quiet) if (c.computer.equals(ENGINE)) return "Only non-critical";
        return !told || answered == 0 ? "" : silent.contains(ENGINE) ? "No answer" : "No codes";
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
            for (ArrayList<Code> l : java.util.Arrays.asList(engine, now, before, quiet)) for (Code c : l) {
                a.put(new JSONObject().put("c", c.number).put("m", c.computer).put("d", c.words.equals(NO_WORDS) ? "" : c.words).put("p", c.part).put("x", c.means)
                        .put("q", c.quiet).put("g", c.line).put("now", c.now));
            }
            JSONObject j = new JSONObject().put("time", at).put("from", answered);
            if (lost >= 0) j.put("list", a);
            if (lost > 0) j.put("lost", lost);
            if (told) j.put("silent", new JSONArray(silent));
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
