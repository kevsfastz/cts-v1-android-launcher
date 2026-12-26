package ctsv.dash;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * What this car can be asked, what can be tested in it and what can be set, in plain words: the values and how a number is made
 * out of the bytes, the tests, the options and the computers they belong to. Read once from book.txt, and of that only the part
 * of the car's year. Pure data: nothing in here asks or sends. No Android, so the tests can play it.
 *
 * The ids are kept in the settings of the owner (gauge pages, limits). They never change, whatever happens to a name.
 */
final class Book {
    static final String FILE = "book.txt";
    static final int FIRST = 2004, LAST = 2007;

    /** The kind of gauge that fits. WORD: a word out of several, or a part number. */
    enum Kind {SWITCH, ROUND, NUMBER, BAR, MIDDLE_BAR, GRAPH, COUNT, WORD}

    static final class Computer {
        /** id: its address, "10" is the engine. does: what it looks after */
        final String id, name, gm, does;
        final boolean fitted;

        Computer(String id, String name, String gm, String does, boolean fitted) {
            this.id = id;
            this.name = name;
            this.gm = gm;
            this.does = does;
            this.fitted = fitted;
        }
    }

    /** The range GM calls normal. An end that GM does not name is NaN. */
    static final class Range {
        final double lo, hi;
        /** "idle" = warm engine, idling, everything off; "warm", "run" = engine running, "always" */
        final String when;

        Range(double lo, double hi, String when) {
            this.lo = lo;
            this.hi = hi;
            this.when = when;
        }
    }

    /** Where GM says a value is not good any more, in the units of number(). NaN = GM names none. */
    static final class Limits {
        final double yellowUnder, yellowOver, redUnder, redOver;
        /** red under a line that goes with the engine speed: rpm, value, rpm, value ... or null */
        final double[] redByRpm;
        /** where the numbers come from */
        final String from;

        Limits(String[] p) {
            yellowUnder = num(p[0]);
            yellowOver = num(p[1]);
            double[] line = null;
            if (p[2].indexOf('=') > 0) {
                String[] a = p[2].split("[ =]");
                line = new double[a.length];
                for (int i = 0; i < a.length; i++) line[i] = num(a[i]);
            }
            redByRpm = line;
            redUnder = line == null ? num(p[2]) : Double.NaN;
            redOver = num(p[3]);
            from = p[4];
        }

        /** Where red begins at this engine speed, NaN = nowhere. */
        double redUnder(double rpm) {
            if (redByRpm == null) return redUnder;
            if (!(rpm >= RUNNING)) return Double.NaN;
            double[] l = redByRpm;
            if (rpm <= l[0]) return l[1];
            for (int i = 2; i < l.length; i += 2)
                if (rpm <= l[i]) return l[i - 1] + (l[i + 1] - l[i - 1]) * (rpm - l[i - 2]) / (l[i] - l[i - 2]);
            return l[l.length - 1];
        }

        /** 0 = fine or not known, 1 = yellow, 2 = red. What goes by the engine speed says nothing while the engine stands. */
        int level(double v, double rpm) {
            if (Double.isNaN(v) || (redByRpm != null && !(rpm >= RUNNING))) return 0;
            return v < redUnder(rpm) || v > redOver ? 2 : v < yellowUnder || v > yellowOver ? 1 : 0;
        }
    }

    /** from this engine speed on the engine runs */
    static final double RUNNING = 400;

    static final class Value {
        final String id;
        final Computer computer;
        /** computer, space, bytes: "10 22000C" */
        final String ask;
        /** face: up to 16 letters for under a gauge, or null. gm: GM's own name for it. note: one more sentence, or "" */
        final String name, face, gm, note;
        /** the title of its group */
        final String group;
        /** the unit of number(): "°F", "psi", "inHg" ... */
        final String unit;
        final Kind kind;
        /** the ends of a gauge, in the unit of number() */
        final double lo, hi;
        /** behind the point, in US units */
        final int digits;
        final Range normal;
        final Limits limits;
        /** most: one of those people really use. fitted: this car has it. sure: what it means is certain. tried: a real car has answered it */
        final boolean most, fitted, sure, tried;
        /** nobody can do anything with it but GM: it stands at the end of its group */
        final boolean forGm;

        private final String si, shape;
        private final int at, size, mask, low, bad;
        /** the number that stands there until the engine runs, -1 = none */
        private final int early;
        private final boolean signed, blank;
        private final double k, c;
        private final Map<Integer, String> words;
        /** the short one of a long word, for all values that have the same words; null = none is long */
        private final Map<String, String> brief;
        private final Wideband.Gauge gauge;

        private Value(Computer computer, String[] p, Map<String, String> groups, Words said) {
            this.computer = computer;
            id = computer.id.toLowerCase(Locale.US) + "." + p[2];
            ask = computer.id + " " + p[3];
            // "2ws&3F": from byte 2, two bytes, signed, only these bits; "1x5": from byte 1, five letters
            String a = p[4], how = p[5];
            int amp = a.indexOf('&');
            mask = amp < 0 ? 0 : Integer.parseInt(a.substring(amp + 1), 16);
            low = mask == 0 ? 0 : Integer.numberOfTrailingZeros(mask);
            if (amp >= 0) a = a.substring(0, amp);
            int n = 0;
            while (n < a.length() && Character.isDigit(a.charAt(n))) n++;
            at = Integer.parseInt(a.substring(0, n));
            String rest = a.substring(n);
            shape = rest.startsWith("d") || rest.startsWith("h") || rest.startsWith("x") ? rest.substring(0, 1) : "";
            size = !shape.isEmpty() ? Integer.parseInt(rest.substring(1)) : rest.startsWith("w") ? 2 : rest.startsWith("t") ? 3 : rest.startsWith("q") ? 4 : 1;
            signed = shape.isEmpty() && rest.endsWith("s");
            words = said == null ? null : said.say;
            brief = said == null ? null : said.brief;
            double k = 1, c = 0;
            if (words == null && !how.isEmpty()) {
                int cut = Math.max(how.lastIndexOf('+'), how.lastIndexOf('-'));
                // not the sign in front, and not the one of an exponent
                if (cut > 0 && how.charAt(cut - 1) != 'e') c = Double.parseDouble(how.substring(cut));
                else cut = how.length();
                k = Double.parseDouble(how.substring(0, cut));
            }
            this.k = k;
            this.c = c;
            si = p[6];
            unit = unitOf(si, false);
            name = p[7];
            gm = p[8].isEmpty() ? name : p[8];
            group = groups.get(p[9]);
            kind = Kind.valueOf(p[10]);
            String f = p[11];
            most = f.indexOf('m') >= 0;
            fitted = f.indexOf('n') < 0 && computer.fitted;
            sure = f.indexOf('u') < 0;
            tried = f.indexOf('t') >= 0;
            blank = f.indexOf('f') >= 0;
            forGm = f.indexOf('g') >= 0;
            String face = null, note = "";
            double lo = 0, hi = 1;
            int digits = 0, bad = 0, early = -1;
            Range normal = null;
            Limits limits = null;
            for (int i = 12; i < p.length; i++) {
                String x = p[i].substring(2);
                switch (p[i].charAt(0)) {
                    case 'f':
                        face = x;
                        break;
                    case 's':
                        lo = num(x.substring(0, x.indexOf(':')));
                        hi = num(x.substring(x.indexOf(':') + 1));
                        break;
                    case 'd':
                        digits = Integer.parseInt(x);
                        break;
                    case 'r':
                        String[] r = x.split(":");
                        normal = new Range(num(r[0]), num(r[1]), r[2]);
                        break;
                    case 'b':
                        bad = Integer.parseInt(x, 16);
                        break;
                    case 'e':
                        early = Integer.parseInt(x, 16);
                        break;
                    case 'l':
                        limits = new Limits(x.split("\\|", -1));
                        break;
                    case 'n':
                        note = x;
                        break;
                    default:
                }
            }
            this.face = face;
            this.note = note;
            this.lo = lo;
            this.hi = hi;
            this.digits = digits;
            this.bad = bad;
            this.early = early;
            this.normal = normal;
            this.limits = limits;
            gauge = null;
        }

        /** The air/fuel ratio of the owner's wideband gauge, out of the voltage it gives to the engine computer. */
        private Value(Computer engine, String group, String ask, Wideband.Gauge g) {
            computer = engine;
            id = WIDEBAND;
            this.ask = ask;
            name = "Air/fuel ratio, wideband";
            face = "AIR/FUEL";
            gm = name;
            note = g.name;
            this.group = group;
            si = unit = ":1";
            kind = Kind.ROUND;
            lo = 10;
            hi = 20;
            digits = 1;
            normal = null;
            limits = null;
            most = fitted = sure = true;
            tried = forGm = false;
            shape = "";
            at = mask = low = bad = 0;
            early = -1;
            size = 1;
            signed = blank = false;
            k = 1;
            c = 0;
            words = null;
            brief = null;
            gauge = g;
        }

        /** It is the number that stands there until the engine runs. After that it may be a real one that is the same. */
        boolean early(int[] data) {
            return early >= 0 && raw(data) == early;
        }

        /**
         * The number in an answer: Fahrenheit, psi, mph, miles, gallons, inches of mercury and of water, whatever the screen shows. For a switch 1 when the thing the
         * name says is so, and 0 when not; for a word its code. NaN = the answer does not say it.
         */
        double number(int[] data) {
            if (gauge != null) return gauge.afr(Wideband.volts(ask, data));
            long raw = raw(data);
            if (raw < 0 || !(shape.isEmpty() || shape.equals("d"))) return Double.NaN;
            if (words != null) {
                String w = words.get((int) raw);
                return w == null ? Double.NaN : kind == Kind.SWITCH ? (w.endsWith("*") ? 1 : 0) : raw;
            }
            if (signed && raw >= 1L << (8 * size - 1)) raw -= 1L << (8 * size);
            double v = raw * k + c;
            switch (si) {
                case "F":
                    return v * 9 / 5 + 32;
                case "psi":
                    return v / KPA;
                case "inHg":
                    return v / INHG;
                case "inH2O":
                    return v / INH2O;
                case "mph":
                case "mi":
                    return v / KM;
                case "gal":
                    return v / LITERS;
                case "lb-ft":
                    return v / NM;
                case "time":
                    return v < 0 ? Double.NaN : v;
                default:
                    return v;
            }
        }

        /** What stands on the screen, without the unit. "--" = not known, never a 0. */
        String text(int[] data, boolean metric) {
            if (gauge != null) {
                double v = Wideband.volts(ask, data);
                String why = gauge.says(v);
                return why.isEmpty() ? show(gauge.afr(v), metric) : Double.isNaN(v) ? NONE : why;
            }
            if (words != null) {
                long raw = raw(data);
                String w = raw < 0 ? null : words.get((int) raw);
                return w == null ? NONE : w.endsWith("*") ? w.substring(0, w.length() - 1) : w;
            }
            if (!shape.isEmpty() && !shape.equals("d")) return letters(data);
            return show(number(data), metric);
        }

        /** The same for a number that was kept: the highest one, a limit. */
        String show(double v, boolean metric) {
            if (Double.isNaN(v)) return NONE;
            if (words != null) {
                if (kind == Kind.SWITCH) {
                    for (String w : words.values()) if (w.endsWith("*") == (v != 0)) return w.endsWith("*") ? w.substring(0, w.length() - 1) : w;
                    return NONE;
                }
                String w = words.get((int) v);
                return w == null ? NONE : w.endsWith("*") ? w.substring(0, w.length() - 1) : w;
            }
            if (si.equals("time")) {
                long s = Math.round(v);
                return s >= 3600 ? String.format(Locale.US, "%d:%02d:%02d", s / 3600, s / 60 % 60, s % 60) : String.format(Locale.US, "%d:%02d", s / 60, s % 60);
            }
            double s = shown(v, metric);
            int digits = digits(metric);
            // no "-0"
            if (Math.abs(s) < 0.5 * Math.pow(10, -digits)) s = 0;
            return String.format(Locale.US, "%." + digits + "f", s);
        }

        /** It is a time, "1:02:03", and has no unit. */
        boolean time() {
            return si.equals("time");
        }

        /** A number in the units the driver chose. */
        double shown(double v, boolean metric) {
            if (!metric) return v;
            switch (si) {
                case "F":
                    return (v - 32) * 5 / 9;
                case "psi":
                    return v * KPA;
                case "inHg":
                    return v * INHG;
                case "inH2O":
                    return v * INH2O;
                case "mph":
                case "mi":
                    return v * KM;
                case "gal":
                    return v * LITERS;
                case "lb-ft":
                    return v * NM;
                default:
                    return v;
            }
        }

        String unit(boolean metric) {
            return unitOf(si, metric);
        }

        /** Behind the point: a kilopascal is a small step for a manifold and a large one for a fuel tank. */
        int digits(boolean metric) {
            return metric && si.equals("inHg") ? 0 : metric && si.equals("inH2O") ? 2 : digits;
        }

        /** The short one of a word that text() or show() gave, for a list: at most 20 letters. Everything else comes back as it is. */
        String brief(String text) {
            String b = brief == null ? null : brief.get(text);
            return b == null ? text : b;
        }

        /** 0 = fine, 1 = yellow, 2 = red, by GM's own limits. Without one always 0. */
        int level(double v, double rpm) {
            return limits == null ? 0 : limits.level(v, rpm);
        }

        /** How many bytes the answer has to have at least. */
        int needs() {
            return gauge != null ? (ask.endsWith("0032") ? 2 : 1) : at + size;
        }

        /** Every word it can say, without doubles. Empty for a number. */
        List<String> says() {
            List<String> l = new ArrayList<String>();
            if (words != null) for (int i = 0, n = words.size(), x = 0; i < n; x++) {
                String w = words.get(x);
                if (w == null) continue;
                i++;
                if (w.endsWith("*")) w = w.substring(0, w.length() - 1);
                if (!l.contains(w)) l.add(w);
            }
            return l;
        }

        /** The bits that belong to it, or -1. */
        private long raw(int[] d) {
            if (d == null || d.length < at + size || (shape.isEmpty() ? size > 4 : size > 4 && shape.equals("d"))) return -1;
            if (bad != 0 && (d[at] & bad) != 0) return -1;
            long v = 0;
            boolean all = blank;
            for (int i = 0; i < Math.min(size, 4); i++) {
                v = v << 8 | d[at + i] & 0xFF;
                all &= (d[at + i] & 0xFF) == 0xFF;
            }
            return all ? -1 : mask == 0 ? v : (v & mask) >> low;
        }

        /** A part number: letters, or the bytes as they are. */
        private String letters(int[] d) {
            if (d == null || d.length < at + size) return NONE;
            StringBuilder b = new StringBuilder();
            boolean any = false;
            for (int i = at; i < at + size; i++) {
                int x = d[i] & 0xFF;
                any |= x != 0 && x != 0xFF;
                if (shape.equals("h")) b.append(String.format(Locale.US, "%02X", x));
                else if (x > 32 && x < 127) b.append((char) x);
            }
            return !any || b.length() == 0 ? NONE : b.toString();
        }

        @Override
        public String toString() {
            return id;
        }
    }

    static final class Test {
        final String id;
        final Computer computer;
        /** does: one line, what will happen */
        final String name, gm, does;
        /** what is sent, in the form of an ask. off: switched off while it is still in our hands, or null */
        final String on, off;
        /** what gives it back to the car, all of them, in this order. Empty when there is nothing to give back */
        final List<String> back;
        /** the ids of the values that show it, the switched part first */
        final List<String> watch;
        /** engineOff: only with the engine off. running: only with it running. standing: only while the car stands */
        final boolean engineOff, running, standing;
        /** once: a reset or a learn job, nothing is held. steps: one button is not enough */
        final boolean once, steps;
        /** it can hurt somebody or the car, also because it is started while the car drives: only with a warning */
        final boolean careful;
        /** nobody can do anything with it but GM: it stands last */
        final boolean forGm;
        /** fitted: this car has the part. tried: done on a real car */
        final boolean fitted, tried;
        /** at most so many seconds */
        final int most;

        private Test(Computer computer, String[] p, String[] sends) {
            this.computer = computer;
            id = computer.id.toLowerCase(Locale.US) + ".do." + p[2];
            name = p[3];
            gm = p[4].isEmpty() ? name : p[4];
            does = p[5];
            most = Integer.parseInt(p[6]);
            List<String> w = new ArrayList<String>();
            if (!p[7].isEmpty()) for (String x : p[7].split(" ")) w.add(computer.id.toLowerCase(Locale.US) + "." + x);
            watch = Collections.unmodifiableList(w);
            String f = p[8];
            engineOff = f.indexOf('e') >= 0;
            running = f.indexOf('r') >= 0;
            standing = f.indexOf('s') >= 0;
            once = f.indexOf('o') >= 0;
            steps = f.indexOf('p') >= 0;
            careful = f.indexOf('c') >= 0;
            forGm = f.indexOf('g') >= 0;
            fitted = f.indexOf('n') < 0 && computer.fitted;
            tried = f.indexOf('t') >= 0;
            on = computer.id + " " + sends[3];
            off = sends[4].isEmpty() ? null : computer.id + " " + sends[4];
            List<String> b = new ArrayList<String>();
            for (int i = 5; i < sends.length; i++) b.add(computer.id + " " + sends[i]);
            back = Collections.unmodifiableList(b);
        }

        @Override
        public String toString() {
            return id;
        }
    }

    static final class Choice {
        final String name;
        /** the six bytes of the block, only the bits of the option */
        final int[] bits;

        Choice(String name, int[] bits) {
            this.name = name;
            this.bits = bits;
        }
    }

    static final class Option {
        final String id;
        final Computer computer;
        /** does: one line, what it changes */
        final String name, gm, does;
        /** ask reads the block, write is the beginning of the message that writes it: all bytes of the block have to follow */
        final String ask, write;
        /** the bits of the block that belong to this option */
        final int[] mask;
        final List<Choice> choices;
        /** careful: the wrong one can do harm: only with a warning. sure: what the choices do is certain */
        final boolean fitted, careful, sure;

        private Option(Computer computer, String[] p, String[] sends) {
            this.computer = computer;
            id = computer.id.toLowerCase(Locale.US) + ".set." + p[2];
            ask = computer.id + " " + p[3];
            name = p[4];
            gm = p[5].isEmpty() ? name : p[5];
            does = p[6];
            careful = p[7].indexOf('c') >= 0;
            fitted = p[7].indexOf('n') < 0 && computer.fitted;
            sure = p[7].indexOf('u') < 0;
            write = computer.id + " " + sends[2];
            mask = bytes(sends[3]);
            String[] names = p[8].split("\\|");
            List<Choice> l = new ArrayList<Choice>();
            for (int i = 0; i < names.length; i++) l.add(new Choice(names[i], bytes(sends[4 + i])));
            choices = Collections.unmodifiableList(l);
        }

        /** The car keeps this option in the block it has said. Some computers have a shorter one, and what would come behind its end they do not have. */
        boolean in(int[] block) {
            for (int i = 0; i < mask.length; i++) if (mask[i] != 0 && (block == null || i >= block.length)) return false;
            return true;
        }

        /** What the block that was read is set to, or null when it is none of the choices. */
        Choice now(int[] block) {
            if (!in(block)) return null;
            for (Choice c : choices) {
                boolean same = true;
                for (int i = 0; i < Math.min(mask.length, block.length); i++) same &= (block[i] & mask[i]) == c.bits[i];
                if (same) return c;
            }
            return null;
        }

        /** The whole block with this choice in it, every other bit as it was; null when the block was not read as a whole. */
        int[] with(int[] block, Choice c) {
            if (block == null || block.length != mask.length || !choices.contains(c)) return null;
            int[] b = new int[block.length];
            for (int i = 0; i < b.length; i++) b[i] = block[i] & 0xFF & ~mask[i] | c.bits[i];
            return b;
        }

        private static int[] bytes(String hex) {
            int[] b = new int[hex.length() / 2];
            for (int i = 0; i < b.length; i++) b[i] = Integer.parseInt(hex.substring(2 * i, 2 * i + 2), 16);
            return b;
        }

        @Override
        public String toString() {
            return id;
        }
    }

    static final String NONE = "--", WIDEBAND = "10.wideband";
    private static final double KPA = 6.894757, INHG = 3.386389, INH2O = 0.2490819, KM = 1.609344, LITERS = 3.785412, NM = 1.355818;

    final int year;
    private final List<Computer> computers = new ArrayList<Computer>();
    private final List<Test> tests = new ArrayList<Test>();
    private final List<Option> options = new ArrayList<Option>();
    private final List<String> groups = new ArrayList<String>();
    private final Map<String, Object> byId = new HashMap<String, Object>(2048);
    private volatile List<Value> values = new ArrayList<Value>();
    private Find find;

    private static Book open;

    private Book(int year) {
        this.year = year;
    }

    /** The book of one year, read once: not by the screen's thread, it takes a moment. A year outside 2004 to 2007 has an empty one. */
    static synchronized Book of(int year) {
        if (open != null && open.year == year) return open;
        Book b = new Book(year);
        if (year < FIRST || year > LAST || CodeBook.shelf == null) return b;
        try {
            BufferedReader r = new BufferedReader(new InputStreamReader(CodeBook.shelf.open(FILE), "UTF-8"), 1 << 15);
            try {
                b.read(r);
            } finally {
                r.close();
            }
        } catch (IOException e) {
            Journal.warn("book: could not be read: " + e);
            return new Book(year);
        }
        // only one that was read to its end is kept
        open = b;
        return b;
    }

    private void read(BufferedReader r) throws IOException {
        char mine = (char) ('0' + year % 10);
        Map<String, String> titles = new HashMap<String, String>();
        List<String> words = new ArrayList<String>();
        List<Words> sets = new ArrayList<Words>();
        Map<String, String[]> does = new HashMap<String, String[]>(), sets2 = new HashMap<String, String[]>();
        for (String[] t : BookSends.TESTS) if (t[0].indexOf(mine) >= 0) does.put(t[1] + t[2], t);
        for (String[] o : BookSends.OPTIONS) sets2.put(o[0] + o[1], o);
        List<Value> all = new ArrayList<Value>(900);
        Computer now = null;
        for (String l = r.readLine(); l != null; l = r.readLine()) {
            if (l.length() < 2 || l.charAt(1) != '\t') continue;
            char what = l.charAt(0);
            if (what == 'C') {
                String[] p = cells(l);
                now = null;
                if (p[1].indexOf(mine) < 0) continue;
                now = new Computer(p[2], p[3], p[4], p[5], p[6].isEmpty());
                computers.add(now);
            } else if (what == 'G') {
                String[] p = cells(l);
                titles.put(p[1], p[2]);
                groups.add(p[2]);
            } else if (what == 'S') {
                // most of them are never needed: only kept as they are
                words.add(l);
                sets.add(null);
            } else if (now != null) {
                // the years of a line stand first, so the lines of other years cost nothing
                int end = l.indexOf('\t', 2);
                if (end > 2 && l.substring(2, end).indexOf(mine) < 0) continue;
                String[] p = cells(l);
                if (what == 'V') {
                    Words set = null;
                    if (p[5].startsWith("#")) {
                        int n = Integer.parseInt(p[5].substring(1));
                        set = sets.get(n);
                        if (set == null) sets.set(n, set = new Words(words.get(n)));
                    }
                    Value v = new Value(now, p, titles, set);
                    all.add(v);
                    byId.put(v.id, v);
                } else if (what == 'T') {
                    String[] s = does.get(now.id + p[2]);
                    // without its bytes in the code there is no test
                    if (s == null) continue;
                    Test t = new Test(now, p, s);
                    tests.add(t);
                    byId.put(t.id, t);
                } else if (what == 'O') {
                    String[] s = sets2.get(now.id + p[2]);
                    if (s == null) continue;
                    Option o = new Option(now, p, s);
                    options.add(o);
                    byId.put(o.id, o);
                }
            }
        }
        values = Collections.unmodifiableList(all);
    }

    /** The words a value can say: "1=Shorted to ground or open*~Ground or open". * = lights up, behind ~ the short one. */
    private static final class Words {
        final Map<Integer, String> say = new HashMap<Integer, String>();
        final Map<String, String> brief;

        Words(String line) {
            String[] p = cells(line);
            Map<String, String> b = null;
            for (int i = 2; i < p.length; i++) {
                int eq = p[i].indexOf('='), cut = p[i].indexOf('~');
                String w = p[i].substring(eq + 1, cut < 0 ? p[i].length() : cut);
                say.put(Integer.parseInt(p[i].substring(0, eq)), w);
                if (cut < 0) continue;
                if (b == null) b = new HashMap<String, String>();
                b.put(w.endsWith("*") ? w.substring(0, w.length() - 1) : w, p[i].substring(cut + 1));
            }
            brief = b;
        }
    }

    private static String[] cells(String l) {
        int n = 1;
        for (int i = l.indexOf('\t'); i >= 0; i = l.indexOf('\t', i + 1)) n++;
        String[] p = new String[n];
        int from = 0;
        for (int i = 0; i < n; i++) {
            int to = i == n - 1 ? l.length() : l.indexOf('\t', from);
            p[i] = l.substring(from, to);
            from = to + 1;
        }
        return p;
    }

    private static double num(String s) {
        return s.isEmpty() ? Double.NaN : Double.parseDouble(s);
    }

    private static String unitOf(String u, boolean metric) {
        switch (u) {
            case "F":
                return metric ? "°C" : "°F";
            case "psi":
                return metric ? "kPa" : "psi";
            case "inHg":
            case "inH2O":
                return metric ? "kPa" : u;
            case "mph":
                return metric ? "km/h" : "mph";
            case "mi":
                return metric ? "km" : "mi";
            case "gal":
                return metric ? "L" : "gal";
            case "lb-ft":
                return metric ? "Nm" : "lb-ft";
            case "time":
                return "";
            default:
                return u;
        }
    }

    List<Value> values() {
        return values;
    }

    List<Computer> computers() {
        return Collections.unmodifiableList(computers);
    }

    List<Test> tests() {
        return Collections.unmodifiableList(tests);
    }

    List<Option> options() {
        return Collections.unmodifiableList(options);
    }

    /** null = this year does not have it. */
    Value value(String id) {
        Object o = get(id);
        return o instanceof Value ? (Value) o : null;
    }

    Test test(String id) {
        Object o = get(id);
        return o instanceof Test ? (Test) o : null;
    }

    Option option(String id) {
        Object o = get(id);
        return o instanceof Option ? (Option) o : null;
    }

    private synchronized Object get(String id) {
        return byId.get(id);
    }

    Computer computer(String id) {
        for (Computer c : computers) if (c.id.equals(id)) return c;
        return null;
    }

    /** The roughly 30 people really use, in the order of the groups. */
    List<Value> mostUsed() {
        List<Value> l = new ArrayList<Value>();
        for (String g : groups) for (Value v : values) if (v.most && v.fitted && v.group.equals(g)) l.add(v);
        return l;
    }

    /** The titles of the groups that have something this car has, in the order of a page. */
    List<String> groups() {
        List<String> l = new ArrayList<String>();
        for (String g : groups) if (!group(g).isEmpty()) l.add(g);
        return l;
    }

    /** The values of a group this car has. What is only for GM stands last. */
    List<Value> group(String title) {
        List<Value> l = new ArrayList<Value>();
        for (Value v : values) if (v.fitted && !v.forGm && title.equals(v.group)) l.add(v);
        for (Value v : values) if (v.fitted && v.forGm && title.equals(v.group)) l.add(v);
        return l;
    }

    /**
     * The owner has a wideband gauge on an input of the engine computer: from now on its air/fuel ratio is a value like all others,
     * with the id WIDEBAND. ac: on the A/C pressure input instead of the fuel tank pressure. g null = there is none.
     */
    synchronized Value wideband(Wideband.Gauge g, boolean ac) {
        List<Value> l = new ArrayList<Value>();
        for (Value v : values) if (!v.id.equals(WIDEBAND)) l.add(v);
        byId.remove(WIDEBAND);
        Value w = null;
        Computer engine = computer("10");
        if (g != null && engine != null) {
            Value fuel = value("10.trim_short_1");
            w = new Value(engine, fuel == null ? "Fuel" : fuel.group, Wideband.ask(year, ac), g);
            l.add(0, w);
            byId.put(WIDEBAND, w);
        }
        values = Collections.unmodifiableList(l);
        find = null;
        return w;
    }

    /** What fits these words: tests first, then options, values and computers. Only what this car has. */
    List<Object> search(String words) {
        return search(words, false);
    }

    /** all: also what this car does not have. */
    synchronized List<Object> search(String words, boolean all) {
        if (find == null) find = new Find(tests, options, values, computers);
        return find.what(words, all);
    }
}
