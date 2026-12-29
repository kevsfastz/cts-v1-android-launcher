package ctsv.dash;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/** What the pages with trouble codes say in each state. No Android in here. */
final class TroubleWords {
    private TroubleWords() {
    }

    static final String BEFORE = "Old", QUIET = "Non-critical", UNKNOWN = "I don't have a description for this one. A shop can look up the number.";

    /** past: from an earlier answer, so nobody knows whether it is still there. */
    static String now(boolean past) {
        return past ? "There when it was read" : "Happening now";
    }

    static String group(int group, boolean past) {
        return group == CodeSort.NOW ? now(past) : group == CodeSort.BEFORE ? BEFORE : QUIET;
    }

    /** The factory radio is where this one is now: when others answer and it does not, that is why. */
    static boolean radioOut(Map<String, List<Tech2.Trouble>> found) {
        return !found.isEmpty() && !found.containsKey(Tech2.RADIO);
    }

    // ---------- one line ----------

    /** In the middle of a sentence. */
    static String low(String name) {
        return name.equals("OnStar") || name.startsWith("Module ") ? name : name.substring(0, 1).toLowerCase(java.util.Locale.US) + name.substring(1);
    }

    /** "Seats", "Driver door and passenger door", "4 computers". */
    static String where(List<String> computers) {
        int n = computers.size();
        if (n > 3) return n + " computers";
        StringBuilder s = new StringBuilder(Codes.name(computers.get(0)));
        for (int i = 1; i < n; i++) s.append(i == n - 1 ? " and " : ", ").append(low(Codes.name(computers.get(i))));
        return s.toString();
    }

    static String title(CodeSort.Line l) {
        switch (l.reason) {
            case CodeSort.VOLTS:
                return "Low voltage, in " + in(l);
            case CodeSort.CONTACT:
                return "Lost communication";
            case CodeSort.OUT:
                String same = CodeSort.title(l.all.get(0)[0], l.all.get(0)[1]);
                for (String[] c : l.all) if (!CodeSort.title(c[0], c[1]).equals(same)) return "Lost communication with parts of the factory radio";
                return same;
            case CodeSort.RADIO:
                return l.computers.size() > 1 ? "Satellite radio and OnStar" : Codes.name(l.computers.get(0));
            case CodeSort.MEMORY:
                return "Memory was reset, in " + in(l);
            default:
                return l.title;
        }
    }

    private static String in(CodeSort.Line l) {
        return l.computers.size() == 1 ? Codes.name(l.computers.get(0)) : l.computers.size() + " computers";
    }

    /** Under it in a list: where it is, or why nobody has to do anything about it. radio: the factory radio was taken out. */
    static String under(CodeSort.Line l, boolean radio) {
        String s = plain(l, radio);
        return !l.now ? s : !CodeSort.named(l.reason) ? "Now. " + s : l.group == CodeSort.QUIET ? s + ", now" : s;
    }

    /** The same without a word about now: the phone app shows it later too. */
    static String plain(CodeSort.Line l, boolean radio) {
        if (l.whole) return "Old, comfort only.";
        if (!CodeSort.named(l.reason)) return why(l.reason, radio);
        return where(l.computers) + (l.computers.size() > 1 && l.codes.size() == 1 ? ", one code each" : "");
    }

    static String why(int reason, boolean radio) {
        return reason == CodeSort.VOLTS ? "A weak or disconnected battery leaves these." : reason == CodeSort.CONTACT ? "Computers missed each other at some time. Not now."
                : reason == CodeSort.OUT ? "The factory radio was taken out." : reason == CodeSort.RADIO ? radio ? "The factory radio was taken out." : "The car doesn't need them to drive." : reason == CodeSort.MEMORY ? "GM: this is normal after the battery was disconnected." : "";
    }

    private static String[] sentences(String s) {
        return s.isEmpty() ? new String[0] : s.split("(?<=\\.) ");
    }

    /** The sentences that all of these codes begin with, and then what each one says more. With one code all of it stands in front. */
    static List<String> shared(List<String[]> codes) {
        List<String[]> says = new ArrayList<String[]>();
        for (String[] c : codes) says.add(sentences(CodeBook.means(c[1], c[0])));
        int k = 0;
        boolean same = says.size() > 1;
        while (same) {
            for (String[] s : says) same = same && s.length > k + 1 && s[k].equals(says.get(0)[k]);
            if (same) k++;
        }
        List<String> l = new ArrayList<String>();
        l.add(says.size() == 1 ? join(says.get(0), 0, says.get(0).length) : join(says.get(0), 0, k));
        for (String[] s : says) l.add(says.size() == 1 ? "" : join(s, k, s.length));
        return l;
    }

    private static String join(String[] s, int from, int to) {
        StringBuilder b = new StringBuilder();
        for (int i = from; i < to; i++) b.append(i == from ? "" : " ").append(s[i]);
        return b.toString();
    }

    /** The sentence under a large one. */
    static String about(CodeSort.Line l) {
        if (!CodeSort.named(l.reason)) return "";
        List<String[]> one = each(l);
        List<String> s = shared(one);
        String about = s.get(0).isEmpty() ? s.get(1) : s.get(0);
        return !about.isEmpty() ? about : CodeBook.of(one.get(0)[1], one.get(0)[0]) == null ? UNKNOWN : "";
    }

    /** {computer, code}, each code once: the same one in two computers says the same. */
    static List<String[]> each(CodeSort.Line l) {
        List<String[]> out = new ArrayList<String[]>();
        List<String> seen = new ArrayList<String>();
        for (String[] c : l.all) if (!seen.contains(c[1])) {
            seen.add(c[1]);
            out.add(c);
        }
        return out;
    }

    /** What he can do about it himself, or "". GM: Window Motor Programming, Express Function, for the car whose battery was off. */
    static String todo(CodeSort.Line l) {
        if (!l.codes.contains("B3832") && !l.codes.contains("B3833")) return "";
        return "Hold the switch of the window until it is all the way down, and 3 seconds longer. Then hold it until it is all the way up, and 3 seconds longer. Nothing may be in its way."
                + (l.computers.size() > 1 ? " Do that with both windows." : "");
    }

    // ---------- the engine, and who has answered ----------

    /** At the end of the row of the engine. now, before: so many codes. */
    static String engine(Map<String, List<Tech2.Trouble>> found, int now, int before) {
        List<Tech2.Trouble> l = found.get(CodeSort.ENGINE);
        if (l == null) return "No answer";
        if (now + before > 0) return now > 0 ? Tech2.count(now + before) : Tech2.old(before);
        return CodeSort.half(CodeSort.ENGINE) ? "Not all read" : l.isEmpty() ? "No codes" : "Only non-critical";
    }

    /** "18 computers answered", or who has not. The engine has a row of its own. */
    static String answered(Map<String, List<Tech2.Trouble>> found) {
        List<String> not = new ArrayList<String>();
        for (String[] m : Codes.MODULES) if (!found.containsKey(m[0]) && !m[0].equals(CodeSort.ENGINE)) not.add(m[1]);
        int n = not.size();
        if (n == 0) return found.size() + (found.size() == 1 ? " computer answered" : " computers answered");
        return "No answer: " + not.get(0) + (n == 1 ? "" : n == 2 ? ", " + not.get(1) : " and " + (n - 1) + " others");
    }

    /** The row of all the others when none of them has a code: {who, what}. Nobody knows what those have that did not answer. */
    static String[] others(Map<String, List<Tech2.Trouble>> found) {
        int there = 0, all = 0;
        for (String[] m : Codes.MODULES) if (!m[0].equals(CodeSort.ENGINE)) {
            all++;
            if (found.containsKey(m[0])) there++;
        }
        return there == 0 ? new String[]{ALL, "No answer"} : new String[]{there == all ? ALL : "Other computers that answered", "No codes"};
    }

    static final String ALL = "All other computers";

    /** Nobody has said anything. not: why the car can't be asked now, or null; asked: it was, and nobody has answered. {title, a sentence} */
    static String[] nobody(boolean reading, String not, boolean asked) {
        if (reading) return new String[]{"Asking every computer...", "It takes about three seconds."};
        if (not != null) return new String[]{"Not read yet", not.equals(Sender.NOT_READY) ? "They are read as soon as the car can be asked." : not};
        return asked ? new String[]{"No computer has answered", "Tap Read again."} : new String[]{"Not read yet", "They are read in a moment."};
    }

    /** What the brake computer said last, from an earlier drive. */
    static String kept(String when) {
        return "Brakes, read " + when;
    }
}
