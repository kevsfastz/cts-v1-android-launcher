package ctsv.dash;

import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.List;

/**
 * What the trouble codes mean. GM's own list for this car (codes.txt) always comes first; codes-general.txt only fills in
 * generic engine codes (P0...) that GM's list does not have, and only when the engine computer itself has sent them: it knows
 * nothing about this car, and has the left front wheel on the right. Where there are no words there is no guess. No Android in
 * here, so the tests can play it.
 */
final class CodeBook {
    private CodeBook() {
    }

    static final String GM = "codes.txt", GENERAL = "codes-general.txt";
    static final String NO_WORDS = "No description for this code";

    /** where the two files are */
    interface Shelf {
        InputStream open(String name) throws IOException;
    }

    static final class Entry {
        /** the name GM or the general list has for it, the part it is about or "", and what it means in plain words or "" */
        final String name, part, means;
        /** not from GM */
        final boolean general;

        Entry(String name, String part, String means, boolean general) {
            this.name = name;
            this.part = part;
            this.means = means;
            this.general = general;
        }
    }

    /** the module the general list is for */
    static final String ENGINE = "10";

    static volatile Shelf shelf;

    /**
     * The two files as they are, and where the line of each code begins, in the order of the codes. As objects of their own the words of
     * two thousand codes take five times as much, all the time, and hardly anybody has more than three.
     */
    private static final class Pages {
        byte[] text = new byte[0];
        int[] key = new int[0], at = new int[0];
        /** what begins from here on is the general list */
        int general = Integer.MAX_VALUE;
    }

    private static Pages pages;

    static synchronized void shelve(Shelf s) {
        shelf = s;
        pages = null;
    }

    /** Read once, before the first code has to be explained: not by the screen's thread, it takes a moment. */
    static synchronized void read() {
        pages();
    }

    private static synchronized Pages pages() {
        if (pages != null) return pages;
        Pages p = new Pages();
        if (shelf == null) return p;
        // each for itself: without the general list there is still GM's. Only what was read to its end is kept
        boolean gm = load(p, GM, false), all = load(p, GENERAL, true) && gm;
        if (all) pages = p;
        return p;
    }

    private static boolean load(Pages p, String name, boolean general) {
        try {
            byte[] more = whole(name), both = java.util.Arrays.copyOf(p.text, p.text.length + more.length + 1);
            int from = p.text.length;
            System.arraycopy(more, 0, both, from, more.length);
            // the last line of a file may have no end of its own
            both[both.length - 1] = '\n';
            p.text = both;
            if (general) p.general = from;
            list(p, from, general);
            return true;
        } catch (IOException e) {
            Journal.warn("codes: " + name + " could not be read: " + e);
            return false;
        }
    }

    private static byte[] whole(String name) throws IOException {
        try (InputStream in = shelf.open(name)) {
            byte[] b = new byte[Math.max(4096, in.available() + 1)];
            int n = 0;
            for (int k; (k = in.read(b, n, b.length - n)) >= 0; ) {
                n += k;
                if (n == b.length) b = java.util.Arrays.copyOf(b, n * 2);
            }
            return java.util.Arrays.copyOf(b, n);
        }
    }

    private static void list(Pages p, int from, boolean general) {
        byte[] t = p.text;
        // one number for each: the code in front and the place of its line behind, so sorting them sorts the lines
        long[] l = new long[p.key.length + 256];
        int n = 0;
        for (int i = 0; i < p.key.length; i++) l[n++] = (long) p.key[i] << 32 | p.at[i];
        for (int a = from, e; a < t.length; a = e + 1) {
            for (e = a; t[e] != '\n'; ) e++;
            if (e - a < 7 || t[a] == '#' || t[a + 5] != '\t') continue;
            boolean code = true;
            for (int i = a; i < a + 5; i++) code &= t[i] >= '0' && t[i] <= 'Z';
            if (!code) continue;
            int k = key(t, a);
            // GM's words are never replaced, and of the general list only what is the same for every engine counts
            if (general && (t[a] != 'P' || t[a + 1] != '0' || java.util.Arrays.binarySearch(p.key, k) >= 0)) continue;
            if (n == l.length) l = java.util.Arrays.copyOf(l, n * 2);
            l[n++] = (long) k << 32 | a;
        }
        java.util.Arrays.sort(l, 0, n);
        p.key = new int[n];
        p.at = new int[n];
        for (int i = 0; i < n; i++) {
            p.key[i] = (int) (l[i] >> 32);
            p.at[i] = (int) l[i];
        }
    }

    /** "P0115" as a number: six bits for each of the five, so the order stays the one of the alphabet. */
    private static int key(byte[] t, int a) {
        int k = 0;
        for (int i = 0; i < 5; i++) k = k << 6 | (t[a + i] - '0');
        return k;
    }

    private static Entry entry(Pages p, int i) {
        int a = p.at[i] + 6, e = a;
        while (p.text[e] != '\n') e++;
        if (e > a && p.text[e - 1] == '\r') e--;
        String[] w = new String(p.text, a, e - a, java.nio.charset.StandardCharsets.UTF_8).split("\t", -1);
        return new Entry(w[0], w.length > 1 ? w[1] : "", w.length > 2 ? w[2] : "", p.at[i] >= p.general);
    }

    /** Every code there are words for, in order. */
    static List<String> codes() {
        Pages p = pages();
        List<String> l = new ArrayList<String>(p.at.length);
        for (int a : p.at) l.add(new String(p.text, a, 5, java.nio.charset.StandardCharsets.US_ASCII));
        return l;
    }

    /** A code as the engine computer sent it; null = nobody has words for it. */
    static Entry of(String code) {
        return of(code, ENGINE);
    }

    /** A code and the module that sent it. */
    static Entry of(String code, String module) {
        if (code == null || code.length() != 5) return null;
        byte[] c = new byte[5];
        for (int i = 0; i < 5; i++) {
            char x = code.charAt(i);
            if (x < '0' || x > 'Z') return null;
            c[i] = (byte) x;
        }
        Pages p = pages();
        int i = java.util.Arrays.binarySearch(p.key, key(c, 0));
        if (i < 0) return null;
        Entry e = entry(p, i);
        return e.general && !ENGINE.equals(module) ? null : e;
    }

    static boolean known(String code) {
        return of(code) != null;
    }

    static String name(String code) {
        Entry e = of(code);
        return e == null ? NO_WORDS : e.name;
    }

    /** What stands large: the part when there is one, otherwise the name. */
    static String title(String code) {
        return title(code, ENGINE);
    }

    static String title(String code, String module) {
        Entry e = of(code, module);
        return e == null ? NO_WORDS : e.part.isEmpty() ? e.name : e.part;
    }

    /** What stands under it: the plain words; for a code from the general list it is said that it is not from GM. */
    static String means(String code) {
        return means(of(code));
    }

    static String means(String code, String module) {
        return means(of(code, module));
    }

    static String means(Entry e) {
        if (e == null) return "";
        return e.general ? "General description, not from GM." : e.means;
    }
}
