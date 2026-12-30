package ctsv.dash;

import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;

import java.util.Locale;

/**
 * The daytime running lights setting, which lives in the dash module. The block that holds it is read first, only the two bits
 * of this setting are changed, and it is read back afterwards. It takes two taps, and the car has to be parked.
 */
final class Drl {
    private Drl() {
    }

    static final String READ = "6C 40 F1 3C 80";
    static final int NONE = 0, DOMESTIC = 1, CANADIAN = 2, NORWAY = 3;

    static final int[] ORDER = {DOMESTIC, CANADIAN, NONE};
    static final String[] LABELS = {"On, US", "On, Canada", "Off"};

    /** the same option on the Tech 2 page: its name in the book, and what its choices are called there: none, as in the United States, in Canada, in Norway */
    static final String OPTION = "40.set.drl", TITLE = "Daytime running lights";
    static final String[] NAMES = {"Off", "On, United States", "On, Canada", "On, Norway and Sweden"};
    /** where it is kept how the car was before the first change; set with the launcher's start */
    static android.content.SharedPreferences sp;

    static int[] block;

    static String status = "";
    static Runnable onChange;
    private static int want = -1;
    private static boolean reading, writing, taken;
    private static int armed = -1;
    private static long armedAt;
    private static final Handler H = new Handler(Looper.getMainLooper());
    private static final long ANSWER_MS = 3000L, ARM_MS = 4000L;

    /** In a sentence. */
    private static String said(int i) {
        return "\"" + (i == DOMESTIC ? LABELS[0] : NAMES[i]) + "\"";
    }

    static int current() {
        // three bits belong to it, the third is Norway's
        return block == null ? -1 : (block[4] & 0x40) != 0 ? NORWAY : (block[4] >> 4) & 3;
    }

    private static final Said.Watch told = new Said.Watch(), key = new Said.Watch();
    private static final String THEN = " Now turn the key off for 10 s, then on.";

    /** What was read belongs to a connection that is gone, or was never read: the car is still to be asked once it can be. */
    private static boolean owed;

    /** The cable is gone, or the car sleeps: what it has now nobody knows. What is on its way to it ends as it always does. */
    static void forget(String why) {
        block = null;
        owed = true;
        if (writing) return;
        H.removeCallbacks(noAnswer);
        H.removeCallbacks(disarm);
        reading = false;
        want = armed = -1;
        status = why;
        tell();
    }

    /**
     * Once a second while its row can be seen. As long as the car was not asked: as soon as it can be, and until then why not. After that what was
     * told before the last start goes, and so does a reason that is over.
     */
    static void look() {
        if (reading || writing || armed >= 0) return;
        if (owed) {
            String no = Sender.sendNot();
            if (no == null) read();
            else if (!no.equals(status)) {
                status = no;
                tell();
            }
            return;
        }
        if (status.endsWith(THEN) ? !key.otherKey(status) : !told.over(status) || status.startsWith("The car has ")) return;
        int now = current();
        status = now < 0 ? "" : "The car has " + said(now) + ".";
        tell();
    }

    static boolean read() {
        owed = !Sender.tech(READ);
        if (owed) {
            if (!writing) status = Sender.why();
            tell();
            return false;
        }
        reading = true;
        if (!writing) status = "Reading from the car...";
        H.removeCallbacks(noAnswer);
        H.postDelayed(noAnswer, ANSWER_MS);
        tell();
        return true;
    }

    static void choose(int setting) {
        if (setting != DOMESTIC && setting != CANADIAN && setting != NONE) return;
        if (writing) {
            status = "Saving " + said(want) + ", one moment...";
            tell();
            return;
        }
        if (Car.moving()) {
            status = Same.PARKED;
            tell();
            return;
        }
        String no = Sender.sendNot();
        if (no != null) {
            armed = -1;
            owed = true;
            status = no;
            tell();
            return;
        }
        if (setting == current()) {
            armed = -1;
            status = "The car already has " + said(setting) + ".";
            tell();
            return;
        }
        long now = SystemClock.elapsedRealtime();
        if (armed != setting || now - armedAt > ARM_MS) {
            armed = setting;
            armedAt = now;
            status = "Tap " + said(setting) + " again to save it to the car.";
            H.removeCallbacks(disarm);
            H.postDelayed(disarm, ARM_MS);
            tell();
            return;
        }
        armed = -1;
        H.removeCallbacks(disarm);
        want = setting;
        // always from what the car says now: the block holds other settings too
        if (!read()) want = -1;
    }

    private static final Runnable disarm = new Runnable() {
        @Override
        public void run() {
            if (armed >= 0 && !writing) {
                armed = -1;
                int now = current();
                status = now < 0 ? "" : "The car has " + said(now) + ".";
                tell();
            }
        }
    };

    private static int[] wrote;
    private static int was;
    private static String sentAs;

    private static void write() {
        if (Car.moving()) {
            want = -1;
            status = Same.PARKED;
            tell();
            return;
        }
        // the first time: "Put it back" on the Tech 2 page goes back to this one, also when it was changed here
        if (sp != null && !Setups.keep(sp, OPTION, String.format(Locale.US, "00000000%02X00", block[4] & 0x70), Kept.day())) {
            want = -1;
            status = "The old setting can't be saved on the radio, so nothing was changed.";
            tell();
            return;
        }
        was = current();
        int[] b = block.clone();
        b[4] = (b[4] & ~0x70) | (want << 4);
        wrote = b;
        StringBuilder f = new StringBuilder("6C 40 F1 3B 80");
        for (int x : b) f.append(String.format(Locale.US, " %02X", x));
        sentAs = f.toString();
        if (!Sender.tech(sentAs)) {
            want = -1;
            status = Sender.why();
            tell();
            return;
        }
        writing = true;
        taken = false;
        status = "Saving " + said(want) + "...";
        Journal.note("drl: saving " + NAMES[want] + ": " + f);
        H.removeCallbacks(noAnswer);
        H.postDelayed(noAnswer, ANSWER_MS);
        tell();
    }

    private static final Runnable noAnswer = new Runnable() {
        @Override
        public void run() {
            if (writing && taken) status = "Saved, but the dash module did not answer the read-back. Open this page again to see it.";
            else if (writing) status = "No answer to the save (it may not have gone out). Nothing changed that we know of.";
            else status = "The dash module did not answer.";
            if (writing) Journal.note("drl: " + status);
            if (writing && !taken) Sender.forget(sentAs);
            Sender.forget(READ);
            reading = false;
            writing = false;
            taken = false;
            want = -1;
            tell();
        }
    };

    static void heard(String bytes) {
        if (bytes == null || !bytes.startsWith("6C F1 40 ")) return;
        String[] p = bytes.split(" ");
        if (p.length >= 11 && p[3].equals("7C") && p[4].equals("80")) {
            int[] b = new int[6];
            try {
                for (int i = 0; i < 6; i++) b[i] = Integer.parseInt(p[5 + i], 16);
            } catch (NumberFormatException e) {
                return;
            }
            block = b;
            // what may be written back is measured against this, see Sender
            CarOptions.said("40 80", b, SystemClock.elapsedRealtime());
            reading = false;
            int now = current();
            if (writing && !taken) {
                tell();
                return;
            }
            H.removeCallbacks(noAnswer);
            if (writing) {
                writing = false;
                taken = false;
                boolean ok = java.util.Arrays.equals(b, wrote);
                if (ok) ServiceLog.option(TITLE, NAMES[was], NAMES[now]);
                status = ok ? "Saved: " + said(now) + "." + THEN
                        : "Not saved: the car still has " + said(now) + ".";
                Journal.note("drl: read back after the save: " + NAMES[now] + (ok ? " (saved)" : " (NOT what was asked)"));
                want = -1;
            } else if (want >= 0) {
                if (want == now) {
                    status = "The car already has " + said(now) + ".";
                    want = -1;
                } else {
                    write();
                    return;
                }
            } else {
                status = "The car has " + said(now) + (now == NORWAY ? ". It can only be changed in Tech 2, Dash." : ".");
            }
            tell();
        } else if (p.length >= 5 && p[3].equals("7B") && p[4].equals("80") && writing && !taken) {
            taken = true;
            H.removeCallbacks(noAnswer);
            H.postDelayed(new Runnable() {
                @Override
                public void run() {
                    if (writing && !read()) {
                        writing = false;
                        taken = false;
                        want = -1;
                        status = "Saved, but it could not be read back (car not connected now).";
                        tell();
                    }
                }
            }, 400);
            H.postDelayed(noAnswer, 400 + ANSWER_MS);
        } else if (p.length >= 6 && p[3].equals("7F") && (p[4].equals("3B") || p[4].equals("3C")) && (writing || reading)) {
            if (p[p.length - 1].equals("78") || (p.length >= 7 && p[6].equals("78"))) return;
            H.removeCallbacks(noAnswer);
            status = "The dash module refused it (" + bytes + ").";
            Journal.note("drl: refused: " + bytes);
            reading = false;
            writing = false;
            taken = false;
            want = -1;
            tell();
        }
    }

    private static void tell() {
        if (onChange != null) onChange.run();
    }
}
