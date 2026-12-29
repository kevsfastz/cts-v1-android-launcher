package ctsv.dash;

import java.util.ArrayList;
import java.util.List;

/** The codes of the brake computer (ABS module, 28): which one to look at first, and what is kept of its last answer. No Android in here. */
final class Brakes {
    private Brakes() {
    }

    static final String MODULE = "28";
    /** the settings: what it said last, and when */
    static final String LAST = "brakeCodes", LAST_AT = "brakeCodesAt";

    /** One code as the brake computer reported it. */
    static final class Code {
        final String code;
        final boolean now;

        Code(String code, boolean now) {
            this.code = code;
            this.now = now;
        }
    }

    /** What is there now comes first; codes that only point at another one come after the ones that name a part. */
    static List<Code> order(List<Code> l) {
        List<Code> out = new ArrayList<Code>();
        for (int pass = 0; pass < 4; pass++) for (Code c : l) if ((c.now ? 0 : 2) + (points(c.code) ? 1 : 0) == pass) out.add(c);
        return out;
    }

    /** GM: the fault is another one, this only says that there is one. */
    static boolean points(String code) {
        return code.equals("C0281") || code.equals("C0242") || code.equals("C0561");
    }

    /** For the settings: "C0196+ C0035-". Nothing stored is "none". */
    static String save(List<Code> l) {
        StringBuilder b = new StringBuilder();
        for (Code c : l) b.append(b.length() == 0 ? "" : " ").append(c.code).append(c.now ? '+' : '-');
        return b.length() == 0 ? "none" : b.toString();
    }

    /** null when there never was an answer, and also when what was kept is damaged: only the word "none" says that there is no code */
    static List<Code> read(String s) {
        if (s == null || s.isEmpty()) return null;
        List<Code> l = new ArrayList<Code>();
        if (s.equals("none")) return l;
        for (String p : s.split(" ", -1)) {
            if (!p.matches("[PCBU][0-3][0-9A-F]{3}[+-]")) return null;
            l.add(new Code(p.substring(0, 5), p.charAt(5) == '+'));
        }
        return l;
    }
}
