package ctsv.dash;

import java.text.ParsePosition;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * A crash below Java, in Android's own code or a driver: nobody in the launcher hears of that one, it is simply gone. Android writes it
 * down itself, and every app may read what is about itself. Here is found, in that text, what is about one run of ours, and said in the
 * same few lines as any other crash. A message in it can have anything in it, so only words that are code or belong to such messages stay.
 * No Android in here, so the tests can play it with real ones.
 */
final class Deep {
    private Deep() {
    }

    static final int FRAMES = 6;

    static final class Found {
        /** "2026-12-25 22:02:23.539", by the radio's own clock */
        String time = "";
        /** like the ones of Crash, without what the launcher was doing: that is the second line, and comes from the run's own note */
        final List<String> lines = new ArrayList<String>();
    }

    private static final Pattern LINE = Pattern.compile("(\\d\\d-\\d\\d \\d\\d:\\d\\d:\\d\\d\\.\\d{3})\\s+\\d+\\s+\\d+ [A-Z] (DEBUG|libc)\\s*: (.*)"),
            WHO = Pattern.compile("pid: (\\d+), tid: (\\d+), name: (.*?)\\s+>>> (.*?) <<<.*"),
            SIGNAL = Pattern.compile("signal (\\d{1,2}) \\((SIG[A-Z0-9]+)\\), code (-?\\d{1,5})(?: \\((\\w{1,20})\\))?(?:, fault addr (?:(0x[0-9a-f]{1,16})|\\S+))?.*"),
            FATAL = Pattern.compile("Fatal signal (\\d{1,2}) \\((SIG[A-Z0-9]+)\\), code (-?\\d{1,5})(?: \\((\\w{1,20})\\))?(?:, fault addr (?:(0x[0-9a-f]{1,16})|\\S+))? in tid (\\d+) \\((.*?)\\), pid (\\d+) \\((.*?)\\).*"),
            ABORT = Pattern.compile("Abort message: '(.*?)'?"),
            FRAME = Pattern.compile("\\s*#\\d\\d pc [0-9a-f]+\\s+(\\S+)(?: \\(offset \\w+\\))?(?: \\((.*?)(\\+\\d+)?\\))?(?: \\(BuildId: \\w+\\))?");

    /** The last one of this process, null = there is nothing about it. now: the radio's clock, because the text has no year. */
    static Found of(String log, String pkg, int pid, long now) {
        Found best = null;
        String time = "", head = "", says = "";
        List<String> at = new ArrayList<String>();
        boolean ours = false;
        String tail = pkg.length() > 15 ? pkg.substring(pkg.length() - 15) : pkg;
        for (String l : (log + "\n").split("\n")) {
            Matcher m = LINE.matcher(l.trim());
            if (!m.matches()) continue;
            String said = m.group(3);
            Matcher f = FATAL.matcher(said), w = WHO.matcher(said), s = SIGNAL.matcher(said), a = ABORT.matcher(said), r = FRAME.matcher(said);
            if (f.matches()) {
                // the first word about it, and on some radios the only one
                ours = Integer.parseInt(cut(f.group(8))) == pid && tail.endsWith(f.group(9));
                if (ours) {
                    time = m.group(1);
                    head = on(f.group(6).equals(f.group(8)), f.group(7)) + signal(f);
                    says = "";
                    at.clear();
                }
            } else if (m.group(2).equals("DEBUG") && said.startsWith("*** ***")) {
                ours = false;
            } else if (w.matches()) {
                ours = Integer.parseInt(cut(w.group(1))) == pid && w.group(4).equals(pkg);
                if (ours) {
                    time = m.group(1);
                    head = on(w.group(1).equals(w.group(2)), w.group(3));
                    says = "";
                    at.clear();
                }
            } else if (ours && s.matches()) head = head.replaceAll(", signal .*", "") + signal(s);
            else if (ours && a.matches()) says = Scrub.abort(a.group(1));
            else if (ours && at.size() < FRAMES && r.matches()) at.add(place(r));
            if (!ours) continue;
            best = new Found();
            best.time = year(time, now);
            best.lines.add(Crash.SUBJECT + head);
            if (!says.isEmpty()) best.lines.add(Crash.SUBJECT + "  it says: " + says);
            for (String x : at) best.lines.add(Crash.SUBJECT + "  at " + x);
        }
        return best;
    }

    /** What is left when only Android's list of ends has it. signal 0 = it doesn't say. */
    static Found only(int signal, long at) {
        Found f = new Found();
        f.time = new SimpleDateFormat("yyyy-MM-dd HH:mm:ss.SSS", Locale.US).format(new Date(at));
        f.lines.add(Crash.SUBJECT + "on a thread, " + WHERE + (signal > 0 && signal < 65 ? ", signal " + signal : ""));
        return f;
    }

    static final String WHERE = "in Android's own code";

    private static String cut(String number) {
        return number.length() > 9 ? "0" : number;
    }

    private static String on(boolean main, String thread) {
        return "on " + (main ? "main" : Scrub.thread(thread)) + ", " + WHERE;
    }

    private static String signal(Matcher m) {
        return ", signal " + m.group(1) + " (" + m.group(2) + "), code " + m.group(3) + (m.group(4) == null ? "" : " (" + m.group(4) + ")") + (m.group(5) == null ? "" : ", address " + m.group(5));
    }

    /** "libhwui.so, android::uirenderer::RenderThread::threadLoop()+123" */
    private static String place(Matcher m) {
        String file = m.group(1), what = m.group(2);
        file = file.startsWith("[") || file.startsWith("<") ? file.replaceAll(":.*|[^a-z]", "") : file.substring(file.lastIndexOf('/') + 1).replaceAll("[^\\w.-]", "");
        if (file.length() > 40) file = file.substring(0, 40);
        String s = what == null ? "" : what.replaceAll("[^\\w:~<>.$*&(),\\[\\] -]", "");
        // of what it is called with the name is enough
        if (s.length() > 100) s = s.substring(0, 100);
        return Scrub.text(file + (s.isEmpty() ? "" : ", " + s + (m.group(3) == null ? "" : m.group(3))));
    }

    /** "12-31 23:59:00.000" on January 1 was last year. */
    private static String year(String time, long now) {
        SimpleDateFormat f = new SimpleDateFormat("yyyy-MM-dd HH:mm:ss.SSS", Locale.US);
        int y = Integer.parseInt(new SimpleDateFormat("yyyy", Locale.US).format(new Date(now)));
        Date d = f.parse(y + "-" + time, new ParsePosition(0));
        return (d != null && d.getTime() > now + 24 * 3600000L ? y - 1 : y) + "-" + time;
    }
}
