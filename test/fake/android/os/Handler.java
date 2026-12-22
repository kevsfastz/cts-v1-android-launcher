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

    public Handler(Looper l) {
    }

    public boolean post(Runnable r) {
        return postDelayed(r, 0);
    }

    public boolean postDelayed(Runnable r, long ms) {
        Job j = new Job();
        j.r = r;
        j.at = SystemClock.now + ms;
        j.number = count++;
        jobs.add(j);
        return true;
    }

    public void removeCallbacks(Runnable r) {
        for (int i = jobs.size() - 1; i >= 0; i--) if (jobs.get(i).r == r) jobs.remove(i);
    }

    public static void run() {
        while (true) {
            Job next = null;
            for (Job j : jobs) {
                if (j.at > SystemClock.now) continue;
                if (next == null || j.at < next.at || (j.at == next.at && j.number < next.number)) next = j;
            }
            if (next == null) return;
            jobs.remove(next);
            next.r.run();
        }
    }
}
