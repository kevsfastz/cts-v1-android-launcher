package ctsv.dash;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * What the Tech 2 pages are about: the car's computers as sixteen tiles, their trouble codes in a few words, what there is to do in
 * each of them, and the search over all of it. No Android in here, so the tests can play it.
 */
final class Tech2 {
    private Tech2() {
    }

    /** name, then the computers behind it: the five in the doors share one tile */
    static final String[][] TILES = {{"Engine", "10"}, {"Brakes", "28"}, {"Airbag", "58"}, {"Gauge cluster", "60"}, {"Dash", "40"}, {"Rear body", "42"},
            {"Doors", "A0", "A1", "A2", "A3", "A4"}, {"Seats", "A6"}, {"Climate", "99"}, {"Key fobs, tires", "86"}, {"Anti-theft", "C0"}, {"OnStar", "97"},
            {"Radio", "80"}, {"Amplifier", "81"}, {"Satellite radio", "89"}, {"Antenna", "87"}};

    private static final String[][] CALLED = {{"10", "The engine computer."}, {"28", "The brake computer."}, {"58", "The airbag computer."}, {"60", "The gauge cluster."},
            {"40", "The dash computer."}, {"42", "The rear body computer."}, {"A0", "The computer in the driver door."}, {"A1", "The computer in the passenger door."},
            {"A2", "The computer in the left rear door."}, {"A3", "The computer in the right rear door."}, {"A4", "The switches in the driver door."}, {"A6", "The seat computer."},
            {"99", "The climate computer."}, {"86", "The computer for key fobs and tires."}, {"C0", "The anti-theft computer."}, {"97", "The OnStar computer."},
            {"80", "The factory radio."}, {"81", "The amplifier."}, {"89", "The satellite radio."}, {"87", "The antenna computer."}};

    static String called(String computer) {
        for (String[] c : CALLED) if (c[0].equals(computer)) return c[1];
        return "";
    }

    // ---------- the book ----------

    /** Until the car has said its year the pages show what a 2006 has; an engine that talks on the body network is an older one. */
    static int year() {
        int y = ThisCar.year();
        return y != 0 ? y : Engine.way() == Engine.BODY ? 2005 : 2006;
    }

    private static volatile Book book;
    private static volatile boolean reading;

    /** The book of this car's year, or null while it is being read: that takes a moment, so not on the screen's thread. */
    static Book book() {
        Book b = book;
        if (b != null && b.year == year()) return b;
        if (!reading) {
            reading = true;
            new Thread("book") {
                @Override
                public void run() {
                    read();
                    reading = false;
                }
            }.start();
        }
        return null;
    }

    static void read() {
        Book b = Book.of(year());
        // the first page may be there before the launcher has said where its files are: then it is read again
        if (!b.values().isEmpty()) book = b;
    }

    static List<Book.Value> values(Book b, String computer) {
        List<Book.Value> l = new ArrayList<Book.Value>(), gm = new ArrayList<Book.Value>(), late = new ArrayList<Book.Value>();
        for (Book.Value v : b.values()) {
            // the airbag computer is asked for its codes and for nothing else
            if (!v.computer.id.equals(computer) || AskList.not(v.ask) != null) continue;
            (v.fitted ? v.forGm ? gm : l : late).add(v);
        }
        l.addAll(gm);
        l.addAll(late);
        return l;
    }

    /** What is switched on for a moment. What resets or teaches something stands under Setup. */
    static List<Book.Test> tests(Book b, String computer) {
        List<Book.Test> l = new ArrayList<Book.Test>(), gm = new ArrayList<Book.Test>(), late = new ArrayList<Book.Test>();
        for (Book.Test t : b.tests()) if (t.computer.id.equals(computer) && !setup(t)) (t.fitted ? t.forGm ? gm : l : late).add(t);
        l.addAll(gm);
        l.addAll(late);
        return l;
    }

    private static boolean setup(Book.Test t) {
        return t.once || job(t) != null;
    }

    /** The step-by-step jobs of one computer, or of all of them with "": nobody looks for his brakes or his key fob under Setup. */
    static List<JobRun.Kind> jobs(String computer) {
        List<JobRun.Kind> l = new ArrayList<JobRun.Kind>();
        for (JobRun.Kind k : JobRun.Kind.values()) if ((computer.isEmpty() || k.computer.equals(computer)) && k.here(year())) l.add(k);
        return l;
    }

    /** Their names for the line under "Step by step". */
    static String jobsLine(List<JobRun.Kind> l) {
        StringBuilder s = new StringBuilder();
        // the first ones are what people look for; all of them do not fit into one line
        int n = l.size() > 8 ? 7 : l.size();
        for (int i = 0; i < n; i++) s.append(i == 0 ? "" : ", ").append(l.get(i).brief);
        return s.length() == 0 ? "" : Character.toUpperCase(s.charAt(0)) + s.substring(1) + (n < l.size() ? " and more" : "");
    }

    /** What stands under Setup: resets and options. Each one is a Book.Test or a Book.Option. */
    static List<Object> setup(Book b, String computer) {
        List<Object> l = new ArrayList<Object>(), late = new ArrayList<Object>();
        for (Book.Test t : b.tests()) if (t.computer.id.equals(computer) && setup(t) && job(t) == null) (t.fitted ? l : late).add(t);
        for (Book.Option o : b.options()) if (o.computer.id.equals(computer)) (o.fitted ? l : late).add(o);
        l.addAll(late);
        return l;
    }

    /** The book has these as one button; they are steps here. */
    static JobRun.Kind job(Book.Test t) {
        for (JobRun.Kind k : JobRun.Kind.values()) if (t.id.equals(k.test)) return k;
        return null;
    }

    /** The line of the row "Setup". */
    static String setupLine(List<Object> l) {
        boolean resets = false, options = false;
        for (Object o : l) {
            if (o instanceof Book.Option) options = true;
            else resets = true;
        }
        return resets && options ? "Options you can change, and what can be reset" : options ? "Options you can change" : resets ? "Reset what the car has learned" : "Nothing to reset or to change here";
    }

    // ---------- trouble codes ----------

    /** The engine has a list of its own, and that one did not come: nobody can say that it has no codes. */
    static boolean half(String computer) {
        return computer.equals(CodeBook.ENGINE) && !Car.demoNow() && Codes.engine == Codes.FAILED;
    }

    static final String HALF = "The engine's own list could not be read.";

    /** When they were read, for a page that stands there for longer than a minute, or "": what is old must not look like now. */
    static String readAt() {
        long ago = android.os.SystemClock.elapsedRealtime() - Codes.readAt;
        if (Car.demoNow() || Codes.readAt == 0 || Codes.reading || ago < FRESH_MS) return "";
        return new java.text.SimpleDateFormat("h:mm a", Locale.US).format(new java.util.Date(Today.now() - ago));
    }

    /** Somebody has read them, and none are on their way. */
    static boolean known() {
        return Car.demoNow() || (Codes.readAt != 0 && !Codes.reading);
    }

    /** codes that were read this long ago are read again when a page with them opens; after a clear the car needs a moment first */
    private static final long FRESH_MS = 60000L, CLEARED_MS = 3200L;

    /** They have to be read (again): never were, one computer has cleared its own meanwhile, or, for a page that opens, some time ago. */
    static boolean due(boolean opens) {
        if (Car.demoNow() || Codes.reading) return false;
        long now = android.os.SystemClock.elapsedRealtime();
        return Codes.readAt == 0 || (Codes.clearedAt > Codes.readAt && now - Codes.clearedAt >= CLEARED_MS) || (opens && now - Codes.readAt >= FRESH_MS);
    }

    /** The computer a code belongs to by its letter, or "": body and network codes can be in any of them. */
    private static String home(String code) {
        return code.startsWith("P") ? CodeBook.ENGINE : code.startsWith("C") ? "28" : "";
    }

    /** What can be said about a code that nobody has said: only who has answered knows that he does not have it. */
    static String absent(String code, Scan s) {
        String home = home(code);
        return !s.read ? "Not read yet" : home.isEmpty() ? "Not found" : s.answered.contains(home) ? "Not stored" : "No answer";
    }

    /** The codes as they are now, for the search on its own thread. */
    static final class Scan {
        final Map<String, List<Trouble>> stored;
        /** they were read, and nothing is on its way */
        final boolean read;
        final java.util.HashSet<String> answered = new java.util.HashSet<String>();

        Scan(Map<String, List<Trouble>> stored, boolean read) {
            this.stored = stored;
            this.read = read;
        }
    }

    static Scan scan() {
        Scan s = new Scan(stored(), known());
        for (String[] t : TILES) for (int i = 1; i < t.length; i++) if (codes(t[i]) != null && !half(t[i])) s.answered.add(t[i]);
        return s;
    }

    /** Another one of these is another search: the car, its year, and what its computers have said. */
    static String state(Book b) {
        return World.now() + " " + (b == null ? 0 : b.year) + " " + known() + " " + Codes.readAt + " " + Codes.clearedAt;
    }

    /** Reads them when they are due. Returns why it could not, or "". */
    static String readCodes(boolean opens) {
        if (!due(opens) || Codes.readAll()) return "";
        String no = Sender.sendNot();
        return no == null ? "" : no;
    }

    /** The computer that has this code stored, or "". */
    static String holds(String code) {
        for (Map.Entry<String, List<Trouble>> e : stored().entrySet()) for (Trouble t : e.getValue()) if (t.code.equals(code)) return e.getKey();
        return "";
    }

    /** QUIET: it only has codes that are non-critical, see CodeSort */
    static final int UNREAD = 0, READING = 1, SILENT = 2, NONE = 3, QUIET = 4, BEFORE = 5, NOW = 6;

    static final String OUT = "Taken out", RADIO = "80";

    /** The codes of one tile. */
    static final class State {
        int kind, codes, now, before, silent;
        String line = "";
    }

    static final class Trouble {
        final String code;
        final boolean now;

        Trouble(String code, boolean now) {
            this.code = code;
            this.now = now;
        }
    }

    /** those of one made-up car: "+" is there now */
    static String[][] demo = {{"10", "P0128+", "P0300+", "P0455-"}, {"28", "C0196-"}};
    private static final List<String> DEMO_SILENT = Arrays.asList("80", "87");

    /** The codes of a computer, those of this moment first; null = it has not answered. */
    static List<Trouble> codes(String computer) {
        List<Trouble> l = new ArrayList<Trouble>(), late = new ArrayList<Trouble>();
        if (Car.demoNow()) {
            if (DEMO_SILENT.contains(computer)) return null;
            for (String[] d : demo) if (d[0].equals(computer)) for (int i = 1; i < d.length; i++) {
                boolean now = d[i].endsWith("+");
                (now ? l : late).add(new Trouble(d[i].substring(0, 5), now));
            }
        } else {
            List<String> found = Codes.found.get(computer);
            if (found == null) return null;
            for (String c : found) {
                boolean now = Codes.current(computer, c);
                (now ? l : late).add(new Trouble(c, now));
            }
        }
        l.addAll(late);
        return l;
    }

    static State state(String... computers) {
        State s = new State();
        for (String c : computers) {
            List<Trouble> l = codes(c);
            if (l == null) s.silent++;
            else for (Trouble t : l) {
                int g = CodeSort.group(c, t.code, t.now, CodeSort.read().keySet());
                s.codes++;
                if (g == CodeSort.NOW) s.now++;
                else if (g == CodeSort.BEFORE) s.before++;
            }
        }
        boolean demo = Car.demoNow(), all = s.silent == computers.length;
        if (s.codes > 0) {
            s.kind = s.now > 0 ? NOW : s.before > 0 ? BEFORE : QUIET;
            s.line = s.now > 0 ? s.before == 0 ? count(s.now) + " now" : s.now + " now, " + s.before + " old" : s.before > 0 ? old(s.before) : s.codes + " non-critical";
        } else if (!demo && s.silent > 0 && (Codes.reading || Codes.readAt == 0)) {
            s.kind = Codes.reading ? READING : UNREAD;
            s.line = Codes.reading ? "Reading..." : "Not read yet";
        } else if (all) {
            s.kind = SILENT;
            s.line = gone(computers[0]) ? OUT : "No answer";
        } else {
            s.kind = NONE;
            s.line = half(computers[0]) ? "Not all read" : computers.length == 1 ? "No codes" : s.silent == 0 ? "No codes in all " + computers.length : s.silent + " of " + computers.length + " did not answer";
        }
        return s;
    }

    /** The factory radio is where this one is now: when others answer and it does not, that is why. */
    private static boolean gone(String computer) {
        return computer.equals(RADIO) && (Car.demoNow() || !Codes.found.isEmpty());
    }

    static String count(int codes) {
        return codes == 1 ? "1 code" : codes + " codes";
    }

    /** The ones that are stored and not there now, the way every scan tool says it. */
    static String old(int codes) {
        return codes == 1 ? "1 old code" : codes + " old codes";
    }

    /** What there is to look at, in one line: the engine first, and then how many others there are. */
    static String all() {
        if (!Car.demoNow() && (Codes.readAt == 0 || Codes.reading)) return Codes.reading ? "Reading the codes of every computer" : "";
        int now = 0, before = 0, quiet = 0, answered = 0, all = 0;
        for (String[] t : TILES) for (int i = 1; i < t.length; i++) {
            List<Trouble> l = codes(t[i]);
            // the one that was taken out is not missing
            if (l != null || !gone(t[i])) all++;
            if (l != null) answered++;
            int kind = state(t[i]).kind;
            if (kind == QUIET) quiet++;
            else if (t[i].equals(CodeSort.ENGINE)) continue;
            else if (kind == NOW) now++;
            else if (kind == BEFORE) before++;
        }
        State e = state(CodeSort.ENGINE);
        if (now + before > 0 || e.kind >= BEFORE) {
            int n = now > 0 ? now : before;
            return "Engine: " + (e.kind == NONE || e.kind == SILENT ? low(e.line) : e.line) + (n == 0 ? "" : (n == 1 ? ". 1 other computer has " : ". " + n + " others have ") + (now > 0 ? "codes now" : "old codes"));
        }
        if (half(CodeSort.ENGINE)) return HALF;
        return answered == 0 ? Sender.sendNot() == null ? "No computer has answered" : "No computer has answered. Is the key on?" : (quiet > 0 ? "Only non-critical codes" : "No trouble codes") + (answered < all ? ", " + (all - answered) + " did not answer" : "");
    }

    private static String low(String s) {
        return s.substring(0, 1).toLowerCase(Locale.US) + s.substring(1);
    }

    /** What stands under the title of one computer. */
    static String about(String computer) {
        State s = state(computer);
        return called(computer) + (s.kind == READING ? " Its codes are being read." : s.kind == UNREAD ? " Its codes were not read yet." : s.kind == SILENT ? gone(computer) ? " It was taken out." : " It does not answer."
                : s.codes == 0 ? half(computer) ? " " + HALF : " It has no trouble codes." : s.kind == QUIET ? s.codes == 1 ? " Its code is non-critical." : " Its " + s.codes + " codes are non-critical." : " It has " + (s.codes == 1 ? "1 trouble code." : s.codes + " trouble codes."));
    }

    // ---------- the search ----------

    /** One thing that was found: what it is, its name, where it belongs, and the thing itself. */
    static final class Hit {
        final String kind, name, where;
        final Object what;

        Hit(String kind, String name, String where, Object what) {
            this.kind = kind;
            this.name = name;
            this.where = where;
            this.what = what;
        }
    }

    /** A trouble code that was found: in the car, or only in the list of what they mean. */
    static final class Code {
        final String code, computer;

        Code(String code, String computer) {
            this.code = code;
            this.computer = computer;
        }
    }

    private static final int MOST_CODES = 40;

    static String name(Book b, String computer) {
        Book.Computer c = b.computer(computer);
        return c == null ? "" : c.name;
    }

    /** The codes of all computers as they are now: the search runs on a thread of its own, and new ones may come in meanwhile. */
    static Map<String, List<Trouble>> stored() {
        LinkedHashMap<String, List<Trouble>> m = new LinkedHashMap<String, List<Trouble>>();
        for (String[] t : TILES) for (int i = 1; i < t.length; i++) {
            List<Trouble> l = codes(t[i]);
            if (l != null && !l.isEmpty()) m.put(t[i], l);
        }
        return m;
    }

    /** What people type when the light in the dash is on: they want to know what is stored, not a test that switches it on. */
    private static final List<String> LIGHT = Arrays.asList("check", "engine", "light", "lamp", "service", "vehicle", "soon", "cel", "mil", "code", "codes", "trouble", "dtc", "dtcs", "warning", "is", "on", "the", "my"),
            ASKS = Arrays.asList("light", "lamp", "cel", "mil", "code", "codes", "soon", "dtc", "dtcs");

    private static boolean light(String[] w) {
        boolean asks = false;
        for (String x : w) {
            if (!LIGHT.contains(x)) return false;
            asks |= ASKS.contains(x);
        }
        return asks;
    }

    /**
     * What is stored in this car first, then tests, setup, live data, the codes there could be, computers. For the light in the dash all
     * of the stored codes, then live data, and tests last. What has the word in its name stands before what only means the same.
     */
    static List<Hit> search(Book b, String words, Scan scan) {
        Map<String, List<Trouble>> stored = scan.stored;
        List<Hit> tests = new ArrayList<Hit>(), setup = new ArrayList<Hit>(), live = new ArrayList<Hit>(), codes = new ArrayList<Hit>(), computers = new ArrayList<Hit>();
        String[] w = words.toLowerCase(Locale.US).trim().split("[^a-z0-9/.]+");
        if (w.length == 0 || (w.length == 1 && w[0].isEmpty())) return tests;
        for (JobRun.Kind k : jobs("")) if (fits(w, k.name + " " + k.does + " " + k.words)) setup.add(new Hit("STEP BY STEP", k.name, name(b, k.computer), k));
        List<Object> of = b.search(words);
        // nothing in the book has the word as it stands, so it has looked for a misspelled one. But a job has it
        if (!setup.isEmpty()) {
            boolean stands = false;
            for (Object o : of) stands |= fits(w, words(o));
            if (!stands) of.clear();
        }
        for (Object o : of) {
            if (o instanceof Book.Test) {
                Book.Test t = (Book.Test) o;
                JobRun.Kind k = job(t);
                if (k != null) {
                    boolean there = false;
                    for (Hit h : setup) there |= h.what == k;
                    if (!there) setup.add(new Hit("STEP BY STEP", k.name, name(b, k.computer), k));
                } else if (t.once) setup.add(new Hit("SETUP", t.name, t.computer.name, t));
                else tests.add(new Hit("TEST", t.name, t.computer.name, t));
            } else if (o instanceof Book.Option) setup.add(new Hit("SETUP", ((Book.Option) o).name, ((Book.Option) o).computer.name, o));
            else if (o instanceof Book.Value) {
                Book.Value v = (Book.Value) o;
                if (AskList.not(v.ask) == null) live.add(new Hit("LIVE DATA", v.name, v.computer.name, v));
            } else if (o instanceof Book.Computer) computers.add(new Hit("COMPUTER", ((Book.Computer) o).name, "", o));
        }
        named(w, tests);
        named(w, setup);
        named(w, live);
        LinkedHashMap<String, Hit> found = new LinkedHashMap<String, Hit>();
        boolean light = light(w);
        for (Map.Entry<String, List<Trouble>> e : stored.entrySet()) for (Trouble x : e.getValue()) {
            String c = e.getKey();
            if (light || fits(w, x.code + " " + text(x.code, c))) found.put(x.code + c, new Hit("CODE", x.code + ", " + CodeBook.title(x.code, c), name(b, c), new Code(x.code, c)));
        }
        List<Hit> here = new ArrayList<Hit>(found.values());
        if (light && here.isEmpty()) here.add(new Hit("CODES", !scan.read ? "Trouble codes, not read yet" : scan.answered.contains(CodeBook.ENGINE) ? "No trouble codes stored" : "The engine computer did not answer", name(b, "10"), new Code("", "10")));
        if (w.length > 1 || w[0].length() > 2) {
            List<String> all = new ArrayList<String>();
            for (String c : CodeBook.codes()) {
                CodeBook.Entry e = CodeBook.of(c);
                if (!e.general && fits(w, c + " " + e.name + " " + e.part)) all.add(c);
            }
            for (String c : all) {
                if (found.size() >= MOST_CODES) break;
                boolean there = false;
                for (Hit h : found.values()) there |= ((Code) h.what).code.equals(c);
                if (!there) found.put(c, new Hit("CODE", c + ", " + CodeBook.title(c), absent(c, scan), new Code(c, "")));
            }
        }
        codes.addAll(found.values());
        codes.removeAll(here);
        List<Hit> all = new ArrayList<Hit>(here);
        if (light) {
            all.addAll(live);
            all.addAll(setup);
            all.addAll(tests);
        } else {
            all.addAll(tests);
            all.addAll(setup);
            all.addAll(live);
        }
        all.addAll(codes);
        all.addAll(computers);
        return all;
    }

    /** What has the words in its own name comes first, everything else keeps its order. */
    private static void named(String[] w, List<Hit> l) {
        List<Hit> late = new ArrayList<Hit>();
        for (Hit h : l) if (!fits(w, h.name)) late.add(h);
        l.removeAll(late);
        l.addAll(late);
    }

    private static String words(Object o) {
        if (o instanceof Book.Test) return ((Book.Test) o).name + " " + ((Book.Test) o).gm + " " + ((Book.Test) o).does;
        if (o instanceof Book.Option) return ((Book.Option) o).name + " " + ((Book.Option) o).gm + " " + ((Book.Option) o).does;
        if (o instanceof Book.Value) return ((Book.Value) o).name + " " + ((Book.Value) o).gm + " " + ((Book.Value) o).group;
        return ((Book.Computer) o).name + " " + ((Book.Computer) o).gm + " " + ((Book.Computer) o).does;
    }

    private static String text(String code, String computer) {
        CodeBook.Entry e = CodeBook.of(code, computer);
        return e == null ? "" : e.name + " " + e.part + " " + e.means;
    }

    private static boolean fits(String[] words, String text) {
        String t = " " + text.toLowerCase(Locale.US);
        for (String w : words) if (!t.contains(" " + w) && !(w.length() > 3 && t.contains(w))) return false;
        return true;
    }
}
