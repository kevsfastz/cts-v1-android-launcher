package ctsv.dash;

import android.os.Handler;
import android.os.Looper;
import android.os.Parcel;

/**
 * Room for the music. What the launcher lets go of is not the radio's again right away: pictures wait for the next tidying up of the Java
 * side, and what they leave stays with the part of Android that hands out memory (jemalloc, Android 8 and 9), which only gives it back
 * while it is busy, a second after it became free. A launcher that lies behind a player is not busy, so 15 MB and more stayed for minutes
 * (measured 12/25/2026 on a virtual Android 9 with 1 GB). Here both is done once, when something large was let go.
 */
final class Room {
    private Room() {
    }

    /** 1 GB or so: nothing is prepared that nobody has asked for yet, and pictures are smaller where nobody sees it */
    static boolean little;

    /** the memory rests for a second before it may go back; the count it takes until somebody looks, a bit more; and there are two places it comes from, a new thread gets the emptier one */
    private static final int REST_MS = 1300, TURNS = 1200, THREADS = 3, SIZE = 256 * 1024;
    private static final long WAIT_MS = 1500L, EVERY_MS = 10000L;
    private static final Handler h = new Handler(Looper.getMainLooper());
    private static long doneAt = -EVERY_MS;

    /** Something large was let go, or the launcher went to the back. Main thread. Often in a row is once. */
    static void back() {
        h.removeCallbacks(tidy);
        h.postDelayed(tidy, Math.max(WAIT_MS, doneAt + EVERY_MS - android.os.SystemClock.elapsedRealtime()));
    }

    private static final Runnable tidy = new Runnable() {
        @Override
        public void run() {
            doneAt = android.os.SystemClock.elapsedRealtime();
            Thread t = new Thread("room") {
                @Override
                public void run() {
                    Runtime.getRuntime().gc();
                    try {
                        // the pictures go on a thread of Android's own
                        Thread.sleep(REST_MS);
                    } catch (InterruptedException e) {
                        return;
                    }
                    for (int i = 1; i < THREADS; i++) {
                        Thread one = new Thread(turn, "room");
                        one.setPriority(MIN_PRIORITY);
                        one.start();
                    }
                    turn.run();
                }
            };
            t.setPriority(Thread.MIN_PRIORITY);
            t.start();
        }
    };

    /** Takes a piece and gives it back, many times: it is never written to, so it costs nothing but the turns. */
    private static final Runnable turn = new Runnable() {
        @Override
        public void run() {
            Parcel p = Parcel.obtain();
            try {
                for (int i = 0; i < TURNS; i++) {
                    p.setDataCapacity(SIZE);
                    p.recycle();
                    p = Parcel.obtain();
                }
            } finally {
                p.recycle();
            }
        }
    };
}
