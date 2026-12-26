package ctsv.dash;

import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;

/**
 * One of the launcher's own buttons was sent to the car: what went out, and what the computers it is about said in the three seconds after
 * it, with the time of each, as one line in the log. So one tap is enough to see whether the car took it, whoever missed the answer.
 * Nothing in here has the car's place or its number. Main thread only.
 */
final class Trace {
    private Trace() {
    }

    /** what the line begins with: a word that may go into a report, because it is there that it is needed */
    static final String WORDS = "car: sent and heard, ";
    private static final long MS = 3000L;
    private static final int MOST = 30;
    private static final Handler h = new Handler(Looper.getMainLooper());
    private static StringBuilder line;
    private static long from;
    private static int n;

    static void begin(String what) {
        end.run();
        line = new StringBuilder(WORDS).append(what).append(':');
        from = SystemClock.elapsedRealtime();
        n = 0;
        h.postDelayed(end, MS);
    }

    private static void add(String how, String bytes) {
        if (line == null || n++ > MOST) return;
        line.append(" +").append(SystemClock.elapsedRealtime() - from).append(how).append(bytes).append(n > MOST ? " ..." : ";");
    }

    /** One of ours is on the wire. Each one gives the car its three seconds again. */
    static void sent(String frame) {
        if (line == null) return;
        add(" OUT ", frame);
        h.removeCallbacks(end);
        h.postDelayed(end, MS);
    }

    /** What a computer says about a button, a warning, a lock or a door, or to us. The engine speed and the like are not wanted here. */
    static void heard(String bytes) {
        if (line == null || bytes.length() < 8) return;
        String fn = bytes.substring(3, 5);
        if (fn.equals("F1") || fn.equals("2B") || fn.equals("EA") || fn.equals("EB") || fn.equals("C4") || fn.equals("C5") || fn.equals("C7")) add(" ", bytes);
    }

    private static final Runnable end = new Runnable() {
        @Override
        public void run() {
            h.removeCallbacks(this);
            if (line != null) Journal.note(line.toString());
            line = null;
        }
    };
}
