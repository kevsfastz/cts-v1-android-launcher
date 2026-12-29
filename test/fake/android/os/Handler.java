package android.os;

import java.util.ArrayList;

/** One queue for every handler; run() does what is due, in the order of its times. */
public class Handler {
    private static final class Job {
        Runnable r;
        long at, number;
    }

    private static final ArrayList<Job> jobs = new ArrayList<Job>();
    private static long count;
    /** so much later comes what the thread that reads the Book hands over, as on a slow radio; and how often it has */
    public static volatile long wait;
    public static volatile int posted;
    /** the next one that is handed over comes so much later: the answer of a slow server */
    public static long slow;

    public Handler(Looper l) {
    }

    public boolean post(Runnable r) {
        return postDelayed(r, 0);
    }

    public boolean postDelayed(Runnable r, long ms) {
        Job j = new Job();
        j.r = r;
        boolean other = Thread.currentThread().getName().equals("gauges");
        if (other) posted++;
        j.at = SystemClock.now + ms + (other ? wait : 0) + slow;
        slow = 0;
        // the phone link has threads of its own
        synchronized (jobs) {
            j.number = count++;
            jobs.add(j);
        }
        return true;
    }

    public void removeCallbacks(Runnable r) {
        synchronized (jobs) {
            for (int i = jobs.size() - 1; i >= 0; i--) if (jobs.get(i).r == r) jobs.remove(i);
        }
    }

    /** Whatever was still to come does not come: the next test begins. */
    public static void clear() {
        synchronized (jobs) {
            jobs.clear();
        }
    }

    public static void run() {
        while (true) {
            Job next = null;
            synchronized (jobs) {
                for (Job j : jobs) {
                    if (j.at > SystemClock.now) continue;
                    if (next == null || j.at < next.at || (j.at == next.at && j.number < next.number)) next = j;
                }
                if (next == null) return;
                jobs.remove(next);
            }
            next.r.run();
        }
    }
}
