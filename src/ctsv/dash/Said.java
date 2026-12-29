package ctsv.dash;

import android.os.Handler;
import android.os.Looper;

import java.util.LinkedHashSet;

/**
 * How a button went, or why the car was left alone at a start, is told in a sentence on its page. It belongs to that one start and that one
 * tap: on 12/28/2026 "You drove off first, so nothing was changed." stood on the traction page for 24 minutes and five more starts, because
 * the radio comes back with the page it went to sleep with. So such a sentence goes when the key is turned, and after two minutes by itself.
 * Main thread only.
 */
final class Said {
    private Said() {
    }

    static final long MS = 120000L;
    private static final Handler h = new Handler(Looper.getMainLooper());
    private static final LinkedHashSet<Runnable> all = new LinkedHashSet<Runnable>();

    /** A new sentence: this takes it away. The same one again for the next sentence of that page. */
    static void keep(Runnable gone) {
        all.add(gone);
        h.removeCallbacks(gone);
        h.postDelayed(gone, MS);
    }

    private static int keys;

    /** So many times the key was turned on. */
    static int keys() {
        return keys;
    }

    /** This is why nothing could be sent, and now it can: nobody has to read that any more. */
    static boolean over(String s) {
        return why(s) && Sender.sendNot() == null || s.equals(Same.PARKED) && !Sender.rolls();
    }

    /** One of the words of Sender.sendNot(). */
    static boolean why(String s) {
        return Sender.isWhy(s);
    }

    /** For a page that looks by itself, many times a second: whether the sentence it shows is from before. */
    static final class Watch {
        private String last = "";
        private int of;
        private long at;

        /** s: what stands there now, "" = nothing. */
        private void see(String s) {
            if (s.equals(last)) return;
            last = s;
            of = keys;
            at = android.os.SystemClock.elapsedRealtime();
        }

        /** True: it has to go. */
        boolean over(String s) {
            see(s);
            return !s.isEmpty() && (of != keys || android.os.SystemClock.elapsedRealtime() - at >= MS || Said.over(s));
        }

        /** The same for one that counts until the key is turned, however long that takes. */
        boolean otherKey(String s) {
            see(s);
            return !s.isEmpty() && of != keys;
        }
    }

    /** Another start: whatever is told is from before. */
    static void newKey() {
        keys++;
        for (Runnable gone : all) {
            h.removeCallbacks(gone);
            gone.run();
        }
        all.clear();
    }
}
