package ctsv.dash;

import org.json.JSONObject;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;

/**
 * How the launcher ended the last times. While it runs it keeps a small note: since when, when it was last alive, on which page. The
 * next start looks at it and says what it was: a crash, the key, an update, or the radio closed it. No Android in here, so the tests
 * can play it.
 */
final class Runs {
    static final char CRASH = 'c', RADIO = 'r', HUNG = 'h', KEY = 'k', UPDATE = 'u', ITSELF = 'p', MEMORY = 'm';
    /** no end: here a row of crashes is over, because something was changed or he wants to try again */
    static final char FRESH = 'f';

    static final int ROW = 3;
    static final long SOON_MS = 60000L, WEEK_MS = 7 * 24 * 3600000L;
    private static final int MOST = 200;

    static final class End {
        /** 0 = the radio didn't know the date */
        long wall;
        char kind;
        /** how long it had run */
        long ran;
        String page = "";
        boolean front;
        /** the number of its process, as long as nobody has looked whether Android knows more about its end; 0 = nothing to look for */
        int pid;
        /** a crash below Java, see Deep */
        boolean deep;
        /** no page was ever in front: Android had only started it for one of its services, and ended it again. After an update it does that once or twice. */
        boolean unseen;

        /** closed by itself: nobody wanted that */
        boolean bad() {
            return kind == CRASH || kind == RADIO || kind == HUNG || kind == MEMORY;
        }

        String words() {
            String s = kind == CRASH ? deep ? "by a crash " + Deep.WHERE : "by a crash" : kind == MEMORY ? "Android closed it because the memory was full" : kind == RADIO ? "the radio closed it" : kind == HUNG ? "the radio closed it after the page had stopped answering"
                    : kind == UPDATE ? "by an update" : kind == ITSELF ? "by itself, to start with other settings" : "by the key or a restart of the radio";
            // where it was stands with the crash itself, and is newer than the note
            if (kind == CRASH && !deep) return s + ", after " + time(ran);
            return s + when(ran) + (page.isEmpty() ? "" : ", page " + page) + (page.isEmpty() && ran < FIRST_MS ? "" : front ? ", in front" : ", behind something else");
        }
    }

    /** The next note comes after a minute: before that nobody knows more than that it was in the first. */
    private static String when(long ran) {
        return ran < FIRST_MS ? ", in its first minute" : ", after " + time(ran);
    }

    /** What the launcher is and where: the same boot and the same version, or not. */
    static final class Now {
        final long wall, up;
        final String boot, version;
        final int pid;

        /** wall 0 = the date can't be believed; up: since the radio was started, with its sleep */
        Now(long wall, long up, String boot, String version) {
            this(wall, up, boot, version, 0);
        }

        Now(long wall, long up, String boot, String version, int pid) {
            this.pid = pid;
            this.wall = wall;
            this.up = up;
            this.boot = boot;
            this.version = version;
        }
    }

    // the run that goes on
    private Now first;
    private long lastWall, lastUp;
    volatile String page = "";
    volatile boolean front, keyOff, hung, planned, seen;

    private final List<End> ends = new ArrayList<End>();

    private static final long FIRST_MS = 60000L, NOTE_MS = 5 * 60000L;

    /** Has the note to be written again? at: when it was the last time. Once after the first minute, and from then on every five: more would only wear out the storage. */
    boolean due(long up, long at) {
        return up - at >= (at - first.up < FIRST_MS ? FIRST_MS : NOTE_MS);
    }

    // ---------- the start ----------

    /**
     * A new run begins. was: the note the last one left, null = there is none. crashed: for how long it had run when it crashed, -1 = it
     * did not. Returns how the last one ended, null = nobody knows.
     */
    End begin(String was, long crashed, Now now) {
        first = now;
        lastWall = now.wall;
        lastUp = now.up;
        // what was put down without a date was before today, and not long
        if (now.wall > 0) for (End e : ends) if (e.wall == 0) e.wall = now.wall;
        JSONObject o = null;
        for (Object x : Lines.read(was)) if (x instanceof JSONObject) o = (JSONObject) x;
        End e = null;
        if (o != null || crashed >= 0) {
            e = new End();
            long up = o == null ? 0 : number(o, "up"), last = o == null ? 0 : number(o, "last");
            String boot = o == null ? now.boot : Lines.text(o, "boot", 60), version = o == null ? now.version : Lines.text(o, "version", 60);
            e.wall = o == null ? now.wall : number(o, "wall");
            if (e.wall <= 0) e.wall = now.wall;
            e.page = o == null ? "" : Lines.text(o, "page", 40);
            e.front = o != null && o.optBoolean("front");
            e.ran = crashed >= 0 ? crashed : Math.max(0, last - up);
            if (crashed >= 0) e.kind = CRASH;
            else if (o.optBoolean("planned")) e.kind = ITSELF;
            // a radio that says nothing about its starts still can't have been on for less time than before
            else if (!boot.equals(now.boot) || now.up < last) e.kind = KEY;
            else if (!version.equals(now.version)) e.kind = UPDATE;
            else if (o.optBoolean("keyOff")) e.kind = KEY;
            else {
                e.kind = o.optBoolean("hung") ? HUNG : RADIO;
                e.pid = (int) Math.min(Integer.MAX_VALUE, number(o, "pid"));
                e.unseen = Boolean.FALSE.equals(o.opt("seen"));
            }
            // Android forgets it when the radio is started, and the numbers begin again
            if (!boot.equals(now.boot)) looked();
            add(e);
            // another version: what made the old one crash may be gone
            if (!version.equals(now.version) && e.kind != UPDATE) fresh();
        }
        return e;
    }

    private void add(End e) {
        ends.add(e);
        while (ends.size() > MOST) ends.remove(0);
    }

    /** Three crashes in a row, each within a minute of its start: the next one would only be the fourth. */
    boolean loop() {
        int n = 0;
        for (int i = ends.size() - 1; i >= 0 && ends.get(i).kind == CRASH && ends.get(i).ran < SOON_MS; i--) n++;
        return n >= ROW;
    }

    // ---------- what Android knows about it ----------

    /** Those that ended without a word, and nobody has looked yet whether Android has written something down. */
    List<End> open() {
        List<End> l = new ArrayList<End>();
        for (End e : ends) if (e.pid > 0) l.add(e);
        return l;
    }

    /** It is known now what it was. */
    void found(End e, char kind) {
        e.kind = kind;
        e.deep = kind == CRASH;
    }

    /** Once is enough. What nobody has seen and had no fault is no end anybody has to hear of. */
    void looked() {
        for (int i = ends.size() - 1; i >= 0; i--) {
            End e = ends.get(i);
            e.pid = 0;
            if (nothing(e)) ends.remove(i);
        }
    }

    /** One that stood still is told: it may be the home screen that never came. */
    static boolean nothing(End e) {
        return e.unseen && e.kind == RADIO;
    }

    /** It could be the third in a row, when the open ones were crashes too: then the start waits for that. */
    boolean row() {
        int n = 0;
        for (int i = ends.size() - 1; i >= 0 && (ends.get(i).kind == CRASH || ends.get(i).pid > 0) && ends.get(i).ran < SOON_MS; i--) n++;
        return n >= ROW && !loop();
    }

    /** Of all crashes there were it is the newest. */
    boolean newest(End e) {
        for (int i = ends.size() - 1; i >= 0; i--) if (ends.get(i).kind == CRASH) return ends.get(i) == e;
        return false;
    }

    /** What it was doing, for the second line of a crash. */
    static String state(End e) {
        return (e.page.isEmpty() ? "no page yet" : "page " + e.page) + (e.front ? ", in front" : ", behind something else") + when(e.ran);
    }

    void fresh() {
        End e = new End();
        e.kind = FRESH;
        e.wall = lastWall;
        add(e);
    }

    // ---------- while it runs ----------

    /** The note, as it is to be written now. */
    String note(long wall, long up) {
        lastWall = wall;
        lastUp = up;
        JSONObject o = new JSONObject();
        Lines.put(o, "up", first.up);
        Lines.put(o, "last", up);
        Lines.put(o, "wall", wall);
        Lines.put(o, "boot", first.boot);
        Lines.put(o, "version", first.version);
        Lines.put(o, "page", page);
        if (first.pid > 0) Lines.put(o, "pid", first.pid);
        Lines.put(o, "seen", seen);
        if (front) Lines.put(o, "front", true);
        if (keyOff) Lines.put(o, "keyOff", true);
        if (hung) Lines.put(o, "hung", true);
        if (planned) Lines.put(o, "planned", true);
        return o.toString();
    }

    /** For a crash: "page Vehicle, in front, after 2 h 14 min". */
    String state(long up) {
        return (page.isEmpty() ? "no page yet" : "page " + page) + (front ? ", in front" : ", behind something else") + ", after " + time(ran(up));
    }

    long ran(long up) {
        return first == null ? 0 : Math.max(0, up - first.up);
    }

    // ---------- the ends, one on each line ----------

    void read(String all) {
        ends.clear();
        for (Object x : Lines.read(all)) {
            if (!(x instanceof JSONObject)) continue;
            JSONObject o = (JSONObject) x;
            String kind = Lines.text(o, "end", 1);
            if (kind.isEmpty() || (CRASH + "" + RADIO + HUNG + KEY + UPDATE + ITSELF + MEMORY + FRESH).indexOf(kind.charAt(0)) < 0) continue;
            End e = new End();
            e.kind = kind.charAt(0);
            e.wall = number(o, "wall");
            e.ran = number(o, "ran");
            e.page = Lines.text(o, "page", 40);
            e.front = o.optBoolean("front");
            e.pid = (int) Math.min(Integer.MAX_VALUE, number(o, "pid"));
            e.deep = o.optBoolean("deep");
            e.unseen = o.optBoolean("unseen");
            add(e);
        }
    }

    String write() {
        List<Object> l = new ArrayList<Object>();
        for (End e : ends) {
            JSONObject o = new JSONObject();
            Lines.put(o, "end", String.valueOf(e.kind));
            if (e.wall > 0) Lines.put(o, "wall", e.wall);
            Lines.put(o, "ran", e.ran);
            Lines.put(o, "page", e.page);
            if (e.front) Lines.put(o, "front", true);
            if (e.pid > 0) Lines.put(o, "pid", e.pid);
            if (e.deep) Lines.put(o, "deep", true);
            if (e.unseen) Lines.put(o, "unseen", true);
            l.add(o);
        }
        return Lines.write(l);
    }

    private static long number(JSONObject o, String name) {
        double d = Lines.number(o, name);
        return d >= 0 && d < 1e15 ? (long) d : 0;
    }

    // ---------- for a report ----------

    /** "In the last 7 days: closed by the radio 3 times, by a crash 1 time." */
    String counts(long wall) {
        int radio = 0, crash = 0, memory = 0, all = 0;
        for (End e : ends) {
            if (nothing(e)) continue;
            if (wall > 0 && (e.wall < wall - WEEK_MS || e.wall > wall + WEEK_MS / 7)) continue;
            if (e.kind != FRESH) all++;
            if (e.kind == CRASH) crash++;
            else if (e.kind == MEMORY) memory++;
            else if (e.bad()) radio++;
        }
        return (wall > 0 ? "In the last 7 days: " : "Lately (the radio does not know the date): ") + "closed by the radio " + times(radio) + ", by a crash " + times(crash) + (memory > 0 ? ", because the memory was full " + times(memory) : "") + ", started " + times(all + 1);
    }

    private static String times(int n) {
        return n + (n == 1 ? " time" : " times");
    }

    /** What stands near the top of a report. crash: the lines of the last one there was, may be empty; when: its time. */
    List<String> report(long wall, String when, List<String> crash) {
        List<String> l = new ArrayList<String>();
        End last = null;
        for (End e : ends) if (e.bad() && !nothing(e)) last = e;
        if (last == null) l.add("It has not closed by itself so far");
        else l.add("Last time it closed by itself: " + (last.wall > 0 ? date(last.wall) + ", " : "") + last.words());
        l.add(counts(wall));
        if (!crash.isEmpty()) {
            l.add("The last crash" + (when.isEmpty() ? "" : ", " + when) + ":");
            for (String s : crash) l.add("  " + (s.startsWith(Crash.SUBJECT) ? s.substring(Crash.SUBJECT.length()) : s));
        }
        return l;
    }

    /** Not as the log writes it: a row of numbers would be taken out as a phone number. */
    static String date(long wall) {
        return new SimpleDateFormat("MMM d, h:mm a", Locale.US).format(new Date(wall));
    }

    static String time(long ms) {
        long s = ms / 1000, m = s / 60;
        return s < 60 ? s + " s" : m < 60 ? m + " min" : m / 60 + " h " + m % 60 + " min";
    }
}
