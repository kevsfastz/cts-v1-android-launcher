package ctsv.dash;

import java.io.File;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Collections;
import java.util.Comparator;
import java.util.Date;
import java.util.GregorianCalendar;
import java.util.List;
import java.util.Locale;
import java.util.TimeZone;

/**
 * The date, and whether it can be believed. The radio forgets the time when its power was away, and stands in 2018 until Clock has set
 * it right: a day like that is not written down anywhere. Days are texts, "2026-12-25", by the radio's own time zone. No Android in
 * here.
 */
final class Today {
    private Today() {
    }

    /** December 1, 2026: when this was written. No day this version sees can be before it. */
    private static final long EARLIEST = 1796083200000L, DAY = 24 * 3600 * 1000L, LATEST = EARLIEST + 50 * 365 * DAY;

    /** 0 = the radio's clock; the tests set their own */
    static long pretend;

    static long now() {
        return pretend != 0 ? pretend : System.currentTimeMillis();
    }

    static boolean known() {
        return known(now());
    }

    /** Can this time have been written down by a clock that was right? */
    static boolean known(long at) {
        return at >= EARLIEST && at < LATEST;
    }

    /** The time as a part of a file's name; "no date" when nobody knows it: so nothing stands there under a wrong day. */
    static String stamp(String form) {
        return known() ? new SimpleDateFormat(form, Locale.US).format(new Date(now())) : "no date";
    }

    /** The name with its end, and with a number when there is one of that name already. */
    static String free(File dir, String name, String end) {
        String s = name + end;
        for (int i = 2; new File(dir, s).exists(); i++) s = name + " " + i + end;
        return s;
    }

    /**
     * Which of these files make room for a new one, so that no more than most are there with it: the oldest. Those from days nobody knew are
     * at most half of all, or they would stay for ever and every new one would be the next to go.
     */
    static List<File> tooMany(File[] all, int most) {
        List<File> dated = new ArrayList<File>(), others = new ArrayList<File>(), go = new ArrayList<File>();
        for (File f : all) (known(f.lastModified()) ? dated : others).add(f);
        Comparator<File> older = new Comparator<File>() {
            @Override
            public int compare(File a, File b) {
                return Long.compare(a.lastModified(), b.lastModified());
            }
        };
        Collections.sort(dated, older);
        Collections.sort(others, older);
        while (dated.size() + others.size() >= most) go.add((others.size() > most / 2 || dated.isEmpty() ? others : dated).remove(0));
        return go;
    }

    /** It ends in the future, but not further away than such a thing can: when the clock begins in 2018 again it would last for years. */
    static boolean ahead(long until, long most) {
        return until > now() && until - now() <= most;
    }

    private static long minute = -1;
    private static String thisDay = "";

    /** "" when nobody knows it. */
    static String day() {
        if (!known()) return "";
        // a page asks for it many times
        long m = now() / 60000L;
        if (m != minute) {
            thisDay = day(now());
            minute = m;
        }
        return thisDay;
    }

    /** The day of a time in milliseconds. */
    static String day(long at) {
        return new SimpleDateFormat("yyyy-MM-dd", Locale.US).format(new Date(at));
    }

    /**
     * Days since 1970, to count with; -1 when it is none. The owner may write down what he did years ago, so any year from 1990 on is one.
     * Without a calendar: a long list is sorted by it.
     */
    static int number(String day) {
        if (day == null || day.length() != 10 || day.charAt(4) != '-' || day.charAt(7) != '-') return -1;
        int y = digits(day, 0, 4), m = digits(day, 5, 7), d = digits(day, 8, 10);
        if (y < 1990 || y > 2090 || m < 1 || m > 12 || d < 1 || d > days(y, m)) return -1;
        return since(y, m, d);
    }

    private static int digits(String s, int from, int to) {
        int n = 0;
        for (int i = from; i < to; i++) {
            char c = s.charAt(i);
            if (c < '0' || c > '9') return -1;
            n = n * 10 + c - '0';
        }
        return n;
    }

    private static int days(int y, int m) {
        return m == 2 ? y % 4 == 0 && (y % 100 != 0 || y % 400 == 0) ? 29 : 28 : m == 4 || m == 6 || m == 9 || m == 11 ? 30 : 31;
    }

    /** The year begins with March for this: so the 29th of February is its last day. */
    private static int since(int y, int m, int d) {
        if (m <= 2) y--;
        int c = y / 100, of = y - c * 100, day = (153 * (m > 2 ? m - 3 : m + 9) + 2) / 5 + d - 1;
        return 146097 * c / 4 + 1461 * of / 4 + day - 719468;
    }

    /** That many months later; "" when the first one is none. The 31st becomes the last day of a shorter month. */
    static String later(String day, int months) {
        if (number(day) < 0) return "";
        int n = digits(day, 0, 4) * 12 + digits(day, 5, 7) - 1 + months, y = Math.floorDiv(n, 12), m = Math.floorMod(n, 12) + 1;
        return String.format(Locale.US, "%04d-%02d-%02d", y, m, Math.min(digits(day, 8, 10), days(y, m)));
    }

    private static Calendar calendar(String day) {
        if (number(day) < 0) return null;
        Calendar c = new GregorianCalendar(TimeZone.getTimeZone("UTC"), Locale.US);
        c.clear();
        c.set(digits(day, 0, 4), digits(day, 5, 7) - 1, digits(day, 8, 10));
        return c;
    }

    /** "Dec 25, 2026", or "" */
    static String words(String day) {
        return words(day, "MMM d, yyyy");
    }

    /** The same in another form, "MMMM d, yyyy" for December 25, 2026. */
    static String words(String day, String form) {
        Calendar c = calendar(day);
        if (c == null) return "";
        SimpleDateFormat f = new SimpleDateFormat(form, Locale.US);
        f.setTimeZone(TimeZone.getTimeZone("UTC"));
        return f.format(c.getTime());
    }
}
