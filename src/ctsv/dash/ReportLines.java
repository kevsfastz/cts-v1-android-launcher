package ctsv.dash;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;

/**
 * Which log lines go into a problem report. Every crash that is in the log; of the others the latest ones, but nothing that repeats
 * itself all day may push out what was said about setting the radio up: that is what somebody with another radio needs help with, or
 * how the launcher ended. No Android in here, so the tests can play it.
 */
final class ReportLines {
    static final int MOST = 160, SETUP = 60, CHATTY = 6, ENDS = 30;
    /** letters, all lines together: the other side takes no more than that and the rest of the report */
    static final int LETTERS = 45000;
    private static final Pattern STAMP = Pattern.compile("(\\d{4}-\\d\\d-\\d\\d \\d\\d:\\d\\d):\\d\\d\\.\\d{3}  (?:PROBLEM )?");
    private static final Pattern ABOUT_SETUP = Pattern.compile("(setup|allow|wheel|helper|radio|home)\\b.*"), REPEATS = Pattern.compile("dim\\b.*"),
            HOW = Pattern.compile("launcher: (started|the last run|the page|\\d+ crashes).*");

    private static final class Line {
        final long number;
        final String text;

        Line(long number, String text) {
            this.number = number;
            this.text = text;
        }
    }

    /** One crash: all its lines have the same time. */
    private static final class Fall {
        long number;
        String stamp, second = "";
        final List<String> lines = new ArrayList<String>();
        final StringBuilder what = new StringBuilder();
    }

    private long count;
    private final ArrayDeque<Line> setup = new ArrayDeque<Line>(), chatty = new ArrayDeque<Line>(), rest = new ArrayDeque<Line>(), ends = new ArrayDeque<Line>();
    private final List<Fall> falls = new ArrayList<Fall>();

    /** Every line of the log, the oldest first, as it stands there. */
    void add(String line) {
        java.util.regex.Matcher m = STAMP.matcher(line);
        boolean has = m.lookingAt();
        String said = has ? line.substring(m.end()) : line;
        if (has && said.startsWith(Crash.SUBJECT)) fall(line, line.substring(0, 23), said);
        else if (REPEATS.matcher(said).matches()) keep(chatty, CHATTY, line);
        else if (ABOUT_SETUP.matcher(said).matches()) keep(setup, SETUP, line);
        else if (HOW.matcher(said).matches()) keep(ends, ENDS, line);
        else keep(rest, MOST, line);
    }

    private void keep(ArrayDeque<Line> to, int most, String line) {
        to.add(new Line(count++, line));
        if (to.size() > most) to.remove();
    }

    private void fall(String line, String stamp, String said) {
        Fall f = falls.isEmpty() ? null : falls.get(falls.size() - 1);
        if (f == null || !f.stamp.equals(stamp)) {
            f = new Fall();
            f.stamp = stamp;
            f.number = count++;
            falls.add(f);
        }
        f.lines.add(line);
        // the second line says what the launcher was doing: another page or another time is still the same crash
        if (said.startsWith(Crash.SUBJECT + "  ") && f.second.isEmpty() && !said.startsWith(Crash.SUBJECT + "  at ")) f.second = said.substring(Crash.SUBJECT.length()).trim();
        else f.what.append(said).append('\n');
    }

    /** What goes out, the oldest first. */
    List<String> pick() {
        ArrayList<Line> l = new ArrayList<Line>(setup);
        l.addAll(chatty);
        l.addAll(ends);
        ArrayList<Line> others = new ArrayList<Line>(rest);
        l.addAll(others.subList(Math.max(0, others.size() - Math.max(0, MOST - l.size())), others.size()));
        java.util.Collections.sort(l, BY_AGE);
        // one that came again and again is there whole once, the first time
        ArrayList<Line> crashes = new ArrayList<Line>();
        Map<String, Fall> known = new LinkedHashMap<String, Fall>();
        int letters = 0;
        for (Fall f : falls) {
            Fall was = known.get(f.what.toString());
            if (was == null) known.put(f.what.toString(), f);
            List<String> say = was == null ? f.lines : java.util.Collections.singletonList(f.stamp + "  " + Crash.SUBJECT + "the same as at " + was.stamp.substring(11, 19) + ", " + f.second);
            for (String s : say) {
                crashes.add(new Line(f.number, s));
                letters += s.length() + 1;
            }
        }
        for (Line x : l) letters += x.text.length() + 1;
        while (letters > LETTERS && !l.isEmpty()) letters -= l.remove(0).text.length() + 1;
        l.addAll(crashes);
        java.util.Collections.sort(l, BY_AGE);
        List<String> out = new ArrayList<String>();
        for (Line x : l) out.add(x.text);
        return out;
    }

    private static final java.util.Comparator<Line> BY_AGE = new java.util.Comparator<Line>() {
        @Override
        public int compare(Line a, Line b) {
            return Long.compare(a.number, b.number);
        }
    };

    /** After a power cut the end of the log is a row of zeros, and the first line of the next start stands behind them. */
    static String whole(String line) {
        return line.indexOf('\0') < 0 ? line : line.replace("\0", "");
    }

    /** A line without its time. */
    static String said(String line) {
        java.util.regex.Matcher m = STAMP.matcher(line);
        return m.lookingAt() ? line.substring(m.end()) : line;
    }

    /** Its time in words, "Dec 25, 2:03 PM"; "" when there is none, or a wrong one. */
    static String when(String line) {
        java.util.regex.Matcher m = STAMP.matcher(line);
        try {
            long at = m.lookingAt() ? new java.text.SimpleDateFormat("yyyy-MM-dd HH:mm", java.util.Locale.US).parse(m.group(1)).getTime() : 0;
            // from a radio that had lost the date
            return Today.known(at) ? Runs.date(at) : "";
        } catch (java.text.ParseException e) {
            return "";
        }
    }
}
