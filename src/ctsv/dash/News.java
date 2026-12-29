package ctsv.dash;

import java.util.ArrayList;
import java.util.List;

/** Reads CHANGELOG.md: "## 2.1.0", then what is new in it. No Android in here, so the tests can play it. */
final class News {
    private News() {
    }

    static final class Part {
        String version;
        final List<String> lines = new ArrayList<String>();
    }

    /** nobody reads more than this many versions, or lines of one */
    private static final int MOST = 40;

    private static int[] numbers(String v) {
        String[] p = v.trim().split("\\.");
        if (p.length != 3) return null;
        int[] n = new int[3];
        for (int i = 0; i < 3; i++) {
            if (!p[i].matches("\\d{1,4}")) return null;
            n[i] = Integer.parseInt(p[i]);
        }
        return n;
    }

    /** True when a is a later version than b. What is no version is never later. */
    static boolean later(String a, String b) {
        int[] x = numbers(a), y = numbers(b);
        if (x == null || y == null) return false;
        for (int i = 0; i < 3; i++) if (x[i] != y[i]) return x[i] > y[i];
        return false;
    }

    /** Everything after the version somebody has, the newest first. */
    static List<Part> since(String changelog, String have) {
        List<Part> all = new ArrayList<Part>();
        Part now = null;
        for (String raw : changelog.split("\n")) {
            String s = raw.trim();
            if (s.startsWith("## ")) {
                now = null;
                String v = s.substring(3).trim();
                if (later(v, have) && all.size() < MOST) {
                    now = new Part();
                    now.version = v;
                    int at = 0;
                    while (at < all.size() && later(all.get(at).version, v)) at++;
                    all.add(at, now);
                }
            } else if (now != null && s.length() > 0 && now.lines.size() < MOST) now.lines.add(plain(s.length() > 1000 ? s.substring(0, 1000) : s));
        }
        return all;
    }

    /** without the signs a web page turns into bold and links */
    static String plain(String s) {
        boolean point = s.startsWith("- ") || s.startsWith("* ");
        if (point) s = s.substring(2);
        s = s.replaceAll("\\[([^\\]]*)\\]\\([^)]*\\)", "$1").replace("**", "").replace("`", "");
        return point ? "•  " + s : s;
    }

    /** How often something was done for the installation of this moment, by what was written down of it: "1798412345678 2". For another one it was never done. */
    static int times(String was, long installed) {
        try {
            String[] w = was.split(" ");
            return w.length == 2 && Long.parseLong(w[0]) == installed ? Math.max(0, Integer.parseInt(w[1])) : 0;
        } catch (NumberFormatException e) {
            return 0;
        }
    }
}
