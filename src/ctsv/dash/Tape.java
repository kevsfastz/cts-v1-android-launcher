package ctsv.dash;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** The last minute of up to four readings for their graphs, and what is recorded of them: a table with one line per second. No Android. */
final class Tape {
    static final int POINTS = 61, MOST = 4;
    static final long EVERY_MS = 1000L;
    /** two hours, then it stops by itself */
    static final int LONGEST = 7200;

    final List<Book.Value> values;
    private final double[][] last;
    private int filled;
    private long at;
    private ArrayList<String> lines;
    private long since;

    Tape(List<Book.Value> values) {
        this.values = values;
        last = new double[values.size()][POINTS];
    }

    /** As often as wanted; once a second it takes a point. True when it did. */
    boolean take(Reads r, long now) {
        if (at != 0 && now - at < EVERY_MS) return false;
        // a page that was away does not get the time in between as one step: there is a gap
        int missed = at == 0 ? 0 : (int) Math.min(POINTS, (now - at) / EVERY_MS - 1);
        for (int i = 0; i < missed; i++) shift(null);
        at = at == 0 || missed >= POINTS ? now : at + EVERY_MS * (missed + 1);
        shift(r);
        if (lines != null) {
            StringBuilder b = new StringBuilder(String.valueOf((now - since + 500) / 1000));
            for (Book.Value v : values) b.append(',').append(cell(plain(r.text(v))));
            lines.add(b.toString());
        }
        return true;
    }

    /** As a table program wants it: no plus in front, and nothing where nothing was said. */
    private static String plain(String s) {
        return s.equals(Book.NONE) ? "" : s.startsWith("+") ? s.substring(1) : s;
    }

    private void shift(Reads r) {
        for (int i = 0; i < last.length; i++) {
            System.arraycopy(last[i], 1, last[i], 0, POINTS - 1);
            last[i][POINTS - 1] = r == null ? Double.NaN : r.number(values.get(i));
        }
        if (filled < POINTS) filled++;
    }

    int filled() {
        return filled;
    }

    /** One point, 0 = a minute ago. NaN = nothing was said then. In the driver's units. */
    double point(int value, int i) {
        return i < POINTS - filled ? Double.NaN : values.get(value).shown(last[value][i], Units.metric);
    }

    /** The lowest and the highest of the last minute with a tenth of room above and below; null = nothing yet. */
    double[] range(int value) {
        double lo = Double.NaN, hi = Double.NaN;
        for (int i = 0; i < POINTS; i++) {
            double p = point(value, i);
            if (Double.isNaN(p)) continue;
            if (!(lo <= p)) lo = p;
            if (!(hi >= p)) hi = p;
        }
        if (Double.isNaN(lo)) return null;
        // one that stands still is a line in the middle, not its last digit all over the place
        double least = Math.max(Math.pow(10, -values.get(value).digits) * 4, Math.abs(hi) * 0.02);
        if (hi - lo < least) {
            double mid = (hi + lo) / 2;
            lo = mid - least / 2;
            hi = mid + least / 2;
        }
        double room = (hi - lo) / 10;
        return new double[]{lo - room, hi + room};
    }

    // ---------- the recording ----------

    void start(long now) {
        lines = new ArrayList<String>();
        since = now;
        StringBuilder b = new StringBuilder("seconds");
        for (Book.Value v : values) {
            String u = v.unit(Units.metric);
            b.append(',').append(cell(v.name + (u.isEmpty() ? "" : " (" + u + ")")));
        }
        lines.add(b.toString());
    }

    boolean on() {
        return lines != null;
    }

    boolean full() {
        return lines != null && lines.size() > LONGEST;
    }

    long length(long now) {
        return lines == null ? 0 : now - since;
    }

    /** What was recorded, as a file; it ends with that. */
    String stop() {
        String s = soFar();
        lines = null;
        return s;
    }

    /** What is recorded already; it goes on. */
    String soFar() {
        return text(rows());
    }

    /** The same as lines: two hours of them take a moment to put together, and that is not for the screen's thread. */
    List<String> rows() {
        return lines == null ? new ArrayList<String>() : new ArrayList<String>(lines);
    }

    static String text(List<String> rows) {
        StringBuilder b = new StringBuilder();
        for (String l : rows) b.append(l).append("\r\n");
        return b.toString();
    }

    /** the recording goes to the storage about so often, so that a power cut only costs the last minute of it */
    static final int KEEP = 60;

    /** After take(), when that took a point: is it time for the storage again? */
    boolean keep() {
        return lines != null && lines.size() > 1 && (lines.size() - 1) % KEEP == 0;
    }

    /**
     * What is recorded so far is written by a thread of its own, and one of them may come late: after a newer one, or after the end of its
     * recording, also when others have ended since. Then it writes nothing. Whoever writes holds the lock on it.
     */
    static final class Order {
        private final java.util.HashSet<String> ended = new java.util.HashSet<String>();
        private final java.util.concurrent.atomic.AtomicInteger newest = new java.util.concurrent.atomic.AtomicInteger();

        /** The number of one that is on its way from now on. The screen's thread asks, so it waits for no lock. */
        int part() {
            return newest.incrementAndGet();
        }

        boolean late(String name, int part) {
            return part != newest.get() || ended.contains(name);
        }

        void end(String name) {
            ended.add(name);
        }
    }

    private static String cell(String s) {
        return s.indexOf(',') < 0 && s.indexOf('"') < 0 ? s : '"' + s.replace("\"", "\"\"") + '"';
    }

    static String clock(long ms) {
        long s = ms / 1000;
        return String.format(Locale.US, "%d:%02d", s / 60, s % 60);
    }
}
