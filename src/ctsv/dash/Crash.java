package ctsv.dash;

import java.util.ArrayList;
import java.util.List;

/**
 * A crash in words, for the log and for a report: on which thread, what it was and what led to it, and where in our own code. Every line
 * is a line of the log for itself. What an exception says of itself can have anything in it, so Scrub looks at it first. It is
 * called when everything is already on its way down: no step of it may take the others with it. No Android in here.
 */
final class Crash {
    private Crash() {
    }

    /** the subject of its lines in the log */
    static final String SUBJECT = "crash: ";
    private static final int CAUSES = 5, OURS = 12;

    /** state: what the launcher was doing, "" = nobody knows */
    static List<String> words(Thread on, Throwable e, String state) {
        List<String> l = new ArrayList<String>(48);
        l.add(SUBJECT + "on " + thread(on) + ", " + what(e));
        if (!state.isEmpty()) l.add(SUBJECT + "  " + state);
        try {
            Throwable[] seen = new Throwable[CAUSES];
            int n = 0;
            for (Throwable t = e; t != null && n < CAUSES; t = cause(t)) {
                boolean again = false;
                for (int i = 0; i < n; i++) again |= seen[i] == t;
                if (again) break;
                if (n > 0) l.add(SUBJECT + "because of " + what(t));
                seen[n++] = t;
                where(t, l);
            }
        } catch (Throwable x) {
            l.add(SUBJECT + "  the rest can't be read");
        }
        return l;
    }

    private static String thread(Thread t) {
        try {
            return Scrub.thread(t.getName());
        } catch (Throwable x) {
            return "a thread";
        }
    }

    private static Throwable cause(Throwable t) {
        try {
            return t.getCause();
        } catch (Throwable x) {
            return null;
        }
    }

    private static String what(Throwable t) {
        if (t == null) return "nothing is known about it";
        String kind = t.getClass().getName(), said;
        if (kind.startsWith("java.lang.")) kind = kind.substring(10);
        try {
            said = said(t);
        } catch (Throwable x) {
            said = "(what it says can't be read)";
        }
        return said.isEmpty() ? kind : kind + ": " + said;
    }

    /** What it says of itself, as far as that may be told: our own words, and Android's when they are known. */
    static String said(Throwable t) {
        String m = t.getMessage();
        if (m == null) return "";
        Throwable c = cause(t);
        // only the words of the one that led to it: it comes next, and is looked at there
        if (c != null && m.equals(c.toString())) return "";
        StackTraceElement[] all = t.getStackTrace();
        return all.length > 0 && ours(all[0]) ? Scrub.error(m) : Scrub.known(m);
    }

    /**
     * The first twelve lines in our own code, and the very first one wherever it is; when it was never in ours, the first twelve there are.
     * Android wraps a crash of ours into one of its own: of that one two lines are enough, the other one comes right after it.
     */
    private static void where(Throwable t, List<String> l) {
        StackTraceElement[] all = null;
        try {
            all = t.getStackTrace();
        } catch (Throwable x) {
            l.add(SUBJECT + "  where it was can't be read");
        }
        boolean wrapped = false;
        if (cause(t) != null && all != null) {
            wrapped = true;
            for (StackTraceElement s : all) wrapped &= !ours(s);
        }
        where(all, wrapped ? 2 : OURS, l, SUBJECT);
    }

    static void where(StackTraceElement[] all, int most, List<String> l, String subject) {
        if (all == null) return;
        int ours = 0;
        for (StackTraceElement s : all) if (ours(s)) ours++;
        int n = 0;
        for (int i = 0; i < all.length && n < most; i++) {
            if (ours > 0 && !ours(all[i])) {
                if (i == 0) l.add(subject + "  at " + place(all[i]));
                continue;
            }
            l.add(subject + "  at " + place(all[i]));
            n++;
        }
    }

    private static boolean ours(StackTraceElement s) {
        return s != null && s.getClassName().startsWith("ctsv.");
    }

    static String place(StackTraceElement s) {
        if (s == null) return "?";
        String c = s.getClassName();
        if (c.startsWith("ctsv.dash.")) c = c.substring(10);
        return c + "." + s.getMethodName() + (s.getLineNumber() > 0 ? ", line " + s.getLineNumber() : "");
    }
}
