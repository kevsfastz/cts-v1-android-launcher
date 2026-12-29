package ctsv.dash;

import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * "Clear all": every computer that has codes is told to clear them, one after the other, each with an answer of its own, and then all of them
 * are read once more: only what is not there any more then is gone. Only while the car stands and nothing else goes on; it ends with the page,
 * the key, the cable and the first turn of a wheel, and then nothing more goes out. The airbag computer too (the owner, 12/29/2026): a fault
 * that is really there is back at once, and what stays for ever after a crash can't be cleared by anybody. Main thread only.
 */
final class ClearAll {
    private ClearAll() {
    }

    static final int IDLE = 0, CLEARS = 1, WAITS = 2, READS = 3, DONE = 4;
    static final String CLEARED = "Cleared", REFUSED = "Refused", SILENT = "No answer";
    /** it was told, and all of it ended before its answer came; and it could not be told */
    static final String SENT = "Sent, result not known", NOT = "Not asked";
    /** the car needs a moment before what is left counts; and so long the read afterwards may take to begin */
    private static final long EACH_MS = 100L, LEFT_MS = 3200L, BEGINS_MS = 6000L;
    private static final Handler H = new Handler(Looper.getMainLooper());

    static int state = IDLE;
    /** what every computer had when it began, and those that are cleared, in their order */
    static Map<String, List<Tech2.Trouble>> before = new LinkedHashMap<String, List<Tech2.Trouble>>();
    static List<String> todo = new ArrayList<String>();
    /** by computer: what it has answered */
    static final LinkedHashMap<String, String> how = new LinkedHashMap<String, String>();
    /** what was read afterwards, or null: nobody knows what is left */
    static Map<String, List<Tech2.Trouble>> after;
    /** the engine's own list did not come then: what is missing in it may still be there */
    static boolean half;
    /** it ended before its time: why, in words */
    static String ended = "";
    /** the one it is at */
    static int at;
    /** that one was told */
    private static boolean out;
    private static long since;
    private static int world;

    static boolean on() {
        return state == CLEARS || state == WAITS || state == READS;
    }

    /** Nobody else reads the codes now: there is a read at the end of it. */
    static boolean clears() {
        return state == CLEARS || state == WAITS;
    }

    /** The computers it is about: all that have codes, in the order of everything. */
    static List<String> computers(Map<String, List<Tech2.Trouble>> found) {
        List<String> l = new ArrayList<String>();
        for (String[] m : Codes.MODULES) if (has(found, m[0])) l.add(m[0]);
        // the factory radio, where there still is one
        for (String c : found.keySet()) if (has(found, c) && !l.contains(c)) l.add(c);
        return l;
    }

    private static boolean has(Map<String, List<Tech2.Trouble>> found, String computer) {
        return found.get(computer) != null && !found.get(computer).isEmpty();
    }

    static int codes(Map<String, List<Tech2.Trouble>> found, List<String> computers) {
        int n = 0;
        for (String c : computers) n += found.get(c).size();
        return n;
    }

    /** Why it can't begin now, in words, or null. */
    static String not() {
        if (Car.demoNow()) return "Demo data is on: nothing goes to the car.";
        String no = Sender.sendNot();
        if (no != null) return no;
        if (Sender.rolls()) return Same.PARKED;
        if (Codes.reading) return "The codes are being read. Try again in a moment.";
        if (Fans.on() != Fans.OFF) return Fans.BUSY;
        if (busy()) return "Something else is still running. Stop that first.";
        return null;
    }

    private static boolean busy() {
        return Job.busy() || Sender.holding() || Sender.showing() || Trial.on() || Trial.compares() || CarDo.now() >= 0 || StayOn.on() || Sender.engineGiving();
    }

    /** Returns why it did not begin, or null. */
    static String start() {
        String no = not();
        if (no != null) return no;
        Map<String, List<Tech2.Trouble>> found = CodeSort.read();
        List<String> l = computers(found);
        if (l.isEmpty()) return "No codes to clear.";
        before = found;
        todo = l;
        how.clear();
        after = null;
        half = out = false;
        ended = "";
        at = 0;
        world = World.now();
        state = CLEARS;
        Journal.note("codes: clear all, " + codes(found, l) + " in " + l.size() + " computers");
        next();
        H.removeCallbacks(look);
        H.postDelayed(look, EACH_MS);
        return null;
    }

    /** Why no other one may be told, in words, or null. */
    private static String over() {
        String no = world != World.now() ? "The car was connected anew." : Sender.sendNot();
        return no != null || state != CLEARS ? no : Sender.rolls() ? "The car began to move." : busy() ? "Something else was started." : null;
    }

    /** The one it is at is told. One that could not go out, and nobody can say why, is left out and named, and the next one is told. */
    private static void next() {
        while (state == CLEARS) {
            since = SystemClock.elapsedRealtime();
            out = Codes.clear(todo.get(at));
            if (out) return;
            String no = over();
            if (no != null) stop(no);
            else answered(NOT);
        }
    }

    private static void answered(String what) {
        out = false;
        how.put(todo.get(at), what);
        since = SystemClock.elapsedRealtime();
        if (++at == todo.size()) state = WAITS;
    }

    /** Whatever ended it: nothing more goes out. What was told already stays told. */
    static void stop(String why) {
        if (!on()) return;
        H.removeCallbacks(look);
        // the one that is on its way may still do it: nobody may say that it was not asked
        if (out) {
            String said = Codes.cleared.get(todo.get(at));
            how.put(todo.get(at), said == null || said.equals("Clearing") ? SENT : said);
            out = false;
        }
        ended = why.isEmpty() ? why : Character.toUpperCase(why.charAt(0)) + why.substring(1);
        state = DONE;
        Journal.note("codes: clear all ended early, " + how.size() + " of " + todo.size() + " computers: " + why);
    }

    /** The result was seen. */
    static void forget() {
        if (on()) return;
        state = IDLE;
    }

    private static final Runnable look = new Runnable() {
        @Override
        public void run() {
            H.removeCallbacks(this);
            if (!on()) return;
            String no = over();
            if (no != null) {
                stop(no);
                return;
            }
            long now = SystemClock.elapsedRealtime();
            if (state == CLEARS) {
                String said = Codes.cleared.get(todo.get(at));
                if (said != null && !said.equals("Clearing")) {
                    answered(said);
                    if (state == CLEARS) next();
                }
            } else if (state == WAITS && now - since >= LEFT_MS) {
                state = READS;
                since = now;
                Codes.readAll();
            } else if (state == READS && !Codes.reading) {
                if (Codes.readAt >= since) {
                    after = CodeSort.read();
                    half = Tech2.half(CodeSort.ENGINE);
                    // nobody has answered: that is not "all gone"
                    if (after.isEmpty()) after = null;
                    state = DONE;
                    Journal.note("codes: clear all, " + took().size() + " of " + todo.size() + " computers took it, " + again().size() + " codes are there again");
                    return;
                }
                if (now - since > BEGINS_MS) {
                    stop("The codes could not be read again.");
                    return;
                }
                Codes.readAll();
            }
            // it may have ended just now
            if (on()) H.postDelayed(this, EACH_MS);
        }
    };

    // ---------- what came of it ----------

    static List<String> which(String answer) {
        List<String> l = new ArrayList<String>();
        for (String c : todo) if (answer.equals(how.get(c))) l.add(c);
        return l;
    }

    /** The ones that said so. And one whose word got lost: when something it had is really not there any more, it did it. */
    static List<String> took() {
        List<String> l = new ArrayList<String>();
        for (String c : todo) if (CLEARED.equals(how.get(c)) || SILENT.equals(how.get(c)) && !lost(c).isEmpty()) l.add(c);
        return l;
    }

    /** All that it has was read afterwards. */
    private static boolean whole(String c) {
        return after != null && after.containsKey(c) && !(half && c.equals(CodeSort.ENGINE));
    }

    /** What it had and has not any more. */
    private static List<Tech2.Trouble> lost(String c) {
        List<Tech2.Trouble> l = new ArrayList<Tech2.Trouble>();
        if (whole(c)) for (Tech2.Trouble t : before.get(c)) if (!in(after, c, t.code)) l.add(t);
        return l;
    }

    /** It took the clear, but said nothing when all of them were read again: nobody knows what is left. */
    static List<String> unsaid() {
        List<String> l = new ArrayList<String>();
        for (String c : took()) if (!whole(c)) l.add(c);
        return l;
    }

    private static boolean in(Map<String, List<Tech2.Trouble>> found, String computer, String code) {
        List<Tech2.Trouble> l = found == null ? null : found.get(computer);
        if (l != null) for (Tech2.Trouble t : l) if (t.code.equals(code)) return true;
        return false;
    }

    /** What is not there any more, by its group before: only of computers that took it and were read again. */
    static int[] gone() {
        int[] n = new int[3];
        for (String c : took()) for (Tech2.Trouble t : lost(c)) n[CodeSort.group(c, t.code, t.now, before.keySet())]++;
        return n;
    }

    /** {computer, code} of what a computer has again right after it took the clear. */
    static List<String[]> again() {
        List<String[]> l = new ArrayList<String[]>();
        for (Map.Entry<String, List<Tech2.Trouble>> e : left().entrySet()) for (Tech2.Trouble t : e.getValue()) if (in(before, e.getKey(), t.code)) l.add(new String[]{e.getKey(), t.code});
        return l;
    }

    /** All that the computers that took it have now, with what is new. */
    static Map<String, List<Tech2.Trouble>> left() {
        LinkedHashMap<String, List<Tech2.Trouble>> m = new LinkedHashMap<String, List<Tech2.Trouble>>();
        for (String c : took()) if (after != null && has(after, c)) m.put(c, after.get(c));
        return m;
    }

    /** What stands large. */
    static String title() {
        int n = took().size(), all = todo.size();
        // only one that has refused did not take it for sure
        String not = which(SILENT).isEmpty() && which(SENT).isEmpty() ? " take" : " confirm";
        return n == all ? all == 1 ? Codes.name(todo.get(0)) + " took the clear" : all == 2 ? "Both computers took the clear" : "All " + all + " computers took the clear"
                : n == 0 ? all == 1 ? Codes.name(todo.get(0)) + " did not" + not + " the clear" : "No computer" + (not.equals(" take") ? " took" : " confirmed") + " the clear" : n + " of " + all + " computers took the clear";
    }

    /** The sentences under it: what is gone, and who did not take it. */
    static String says() {
        List<String> l = new ArrayList<String>();
        if (!ended.isEmpty()) l.add(ended.endsWith(".") ? ended : ended + ".");
        int[] g = gone();
        int all = g[0] + g[1] + g[2];
        if (after != null) {
            boolean known = true;
            for (String c : todo) if (how.get(c) != null && !NOT.equals(how.get(c))) known &= whole(c);
            if (all == 0 && known) l.add("No code is gone.");
            else if (all > 0) l.add((all == 1 ? "1 code is gone: " : all + " codes are gone: ") + parts(g) + ".");
        } else if (!took().isEmpty()) l.add("What is left was not read.");
        names(l, REFUSED, which(REFUSED));
        List<String> silent = which(SILENT), rest = new ArrayList<String>(), unread = unsaid();
        silent.removeAll(took());
        names(l, SILENT, silent);
        names(l, SENT, which(SENT));
        for (String c : todo) if (how.get(c) == null || NOT.equals(how.get(c))) rest.add(c);
        names(l, NOT, rest);
        if (half && todo.contains(CodeSort.ENGINE)) {
            unread.remove(CodeSort.ENGINE);
            l.add(Tech2.HALF);
        }
        if (after != null) names(l, "Not read again", unread);
        StringBuilder s = new StringBuilder();
        for (String x : l) s.append(s.length() == 0 ? "" : " ").append(x);
        return s.toString();
    }

    private static String parts(int[] g) {
        List<String> l = new ArrayList<String>();
        if (g[CodeSort.NOW] > 0) l.add(g[CodeSort.NOW] + " that " + (g[CodeSort.NOW] == 1 ? "was" : "were") + " happening now");
        if (g[CodeSort.BEFORE] > 0) l.add(g[CodeSort.BEFORE] + " old");
        if (g[CodeSort.QUIET] > 0) l.add(g[CodeSort.QUIET] + " non-critical");
        StringBuilder s = new StringBuilder();
        for (int i = 0; i < l.size(); i++) s.append(i == 0 ? "" : i == l.size() - 1 ? " and " : ", ").append(l.get(i));
        return s.toString();
    }

    private static void names(List<String> to, String head, List<String> computers) {
        if (computers.isEmpty()) return;
        StringBuilder s = new StringBuilder(head).append(": ");
        int n = computers.size() > 4 ? 3 : computers.size();
        for (int i = 0; i < n; i++) s.append(i == 0 ? "" : ", ").append(Codes.name(computers.get(i)));
        to.add(s.append(n < computers.size() ? " and " + (computers.size() - n) + " others." : ".").toString());
    }

    /** Above what is there again. */
    static String back() {
        int n = again().size(), all = 0;
        for (List<Tech2.Trouble> l : left().values()) all += l.size();
        int news = all - n;
        String s = n == 0 ? "" : n == 1 ? "1 came straight back, so it is really there" : n + " came straight back, so they are really there";
        return news == 0 ? s : n == 0 ? Tech2.count(news) + (news == 1 ? " is new" : " are new") : n + " came straight back" + ", and " + news + (news == 1 ? " is new" : " are new");
    }

    /** The question before it. {title, text} */
    static String[] question(Map<String, List<Tech2.Trouble>> found) {
        List<String> l = computers(found);
        int n = codes(found, l);
        return new String[]{n == 1 ? "Clear 1 code?" : "Clear all " + n + " codes?", (l.size() == 1 ? "In " + Codes.name(l.get(0)) + "." : "In " + l.size() + " computers, the non-critical ones too.")
                + "\nCodes that are really there come back.\n" + Same.PARKED};
    }
}
