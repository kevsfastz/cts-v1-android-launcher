package ctsv.dash;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** What the page "Troubleshooting" says in each state. No Android in here. */
final class TroubleWords {
    private TroubleWords() {
    }

    static final String ABS = Brakes.MODULE;

    /** The codes of the demo are those of the Tech 2 pages: it is one car. */
    static LinkedHashMap<String, List<Brakes.Code>> demo() {
        LinkedHashMap<String, List<Brakes.Code>> m = new LinkedHashMap<String, List<Brakes.Code>>();
        for (String[] n : Codes.MODULES) {
            List<Tech2.Trouble> said = Tech2.codes(n[0]);
            if (said == null) continue;
            List<Brakes.Code> l = new ArrayList<Brakes.Code>();
            for (Tech2.Trouble t : said) l.add(new Brakes.Code(t.code, t.now));
            m.put(n[0], Brakes.order(l));
        }
        return m;
    }

    /** The line under the title. kept: when the brake computer answered last, or "" when it never did. */
    static String sub(String note, boolean reading, boolean demo, boolean asked, boolean here, Map<String, List<Brakes.Code>> found, String kept) {
        if (!note.isEmpty()) return note;
        if (reading) return "Asking every computer...";
        if (demo || (asked && !found.isEmpty())) {
            int with = 0;
            for (List<Brakes.Code> l : found.values()) if (!l.isEmpty()) with++;
            return (demo ? "Demo data. " : "") + found.size() + (found.size() == 1 ? " computer answered, " : " computers answered, ")
                    + (with == 0 ? "none has a code." : with + (with == 1 ? " has codes." : " have codes."));
        }
        if (!kept.isEmpty()) return (here ? "No answer now. " : "Not connected now. ") + "Last read " + kept + ".";
        return here ? "The car can't be asked right now. Turn the key on and tap Read again." : Same.NO_CAR;
    }

    /**
     * What stands large at the top left, and the words under it. abs: null = the brake computer never answered. then: when it
     * said this, if that was not just now: the other computers may have answered, and it may not.
     */
    static String[] brakes(List<Brakes.Code> abs, boolean reading, boolean here, String then) {
        if (abs == null) return new String[]{reading ? "Asking..." : "Not read yet", reading ? "" : here ? "The brake computer has not answered. Turn the key on and tap Read again."
                : "It shows here when the car is connected and the key is on."};
        if (abs.isEmpty()) return then.isEmpty() ? new String[]{"No brake codes", "The brake computer answered and has no code."}
                : new String[]{"No fault then", "That was " + then + ". " + (here ? "The brake computer isn't answering right now." : "The car isn't connected now.")};
        String c = abs.get(0).code;
        return new String[]{CodeBook.title(c, ABS), CodeBook.means(c, ABS)};
    }

    /** old: from an earlier answer, so nobody knows whether it is still there */
    static String status(boolean now, boolean old) {
        return !now ? "From before" : old ? "There when it was read" : "Now";
    }

    /**
     * Which computer stands large at the top: the brakes when they have a code, or when nobody has one; otherwise the first one that has.
     * With the check engine light on, "No brake codes" up there looks as if all were well.
     */
    static String first(List<Brakes.Code> abs, Map<String, List<Brakes.Code>> found) {
        if (abs == null || abs.isEmpty()) for (Map.Entry<String, List<Brakes.Code>> m : found.entrySet()) if (!m.getValue().isEmpty()) return m.getKey();
        return ABS;
    }

    /** The other computers without a code, or those that did not answer. first: the one at the top has its own words. */
    static List<String> names(Map<String, List<Brakes.Code>> found, boolean answered, String first) {
        List<String> l = new ArrayList<String>();
        for (String[] m : Codes.MODULES) if (answered ? found.containsKey(m[0]) && found.get(m[0]).isEmpty() && !m[0].equals(first) : !found.containsKey(m[0])) l.add(m[1]);
        return l;
    }
}
