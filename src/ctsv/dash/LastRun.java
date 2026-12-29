package ctsv.dash;

import android.app.Application;
import android.content.Context;
import android.content.pm.PackageInfo;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.provider.Settings;

import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

/**
 * How the launcher itself is doing: every crash is written down, the next start says how the last run ended, and a page that hangs is
 * noticed. It starts before everything else, reads no settings, and keeps its few lines in files of its own. The thinking is in Falls,
 * Runs, Crash and StillThere.
 */
final class LastRun {
    private LastRun() {
    }

    private static final String NOTE = "run", ENDS = "run-ends";

    private static final Runs runs = new Runs();
    private static final StillThere still = new StillThere();
    private static File dir;
    private static Handler main;
    private static volatile boolean loop, dirty, ready, byKey;
    private static boolean on;

    /** As early as anything of ours runs. Whatever goes wrong here, the launcher starts. */
    static void start(Application c) {
        if (on) return;
        on = true;
        main = new Handler(Looper.getMainLooper());
        dir = c.createDeviceProtectedStorageContext().getFilesDir();
        new Falls(dir, Thread.getDefaultUncaughtExceptionHandler(), host, Falls.WAIT_MS).listen();
        Journal.start(c);
        Falls.Left left = Falls.left(dir);
        runs.read(Falls.get(new File(dir, ENDS)));
        String was = Falls.get(new File(dir, NOTE));
        Runs.End e = runs.begin(was.isEmpty() ? null : was, left == null ? -1 : left.ran, new Runs.Now(wall(), SystemClock.elapsedRealtime(), boot(c), version(c), android.os.Process.myPid()));
        loop = runs.loop();
        byKey = e != null && e.kind == Runs.KEY;
        dirty = e != null;
        // at once: a crash in the first second belongs to this run and to this version
        try {
            write();
        } catch (IOException x) {
            Journal.debug("last run: " + x);
        }
        note.at = SystemClock.elapsedRealtime();
        ready = true;
        if (left != null && left.untold) Journal.lines(left.lines, null);
        if (runs.open().isEmpty()) told(e);
        else look(c, e);
        if (loop) Journal.warn("launcher: " + Runs.ROW + " crashes right after the start, one after the other: this time it only opens the page for it");
    }

    private static void told(Runs.End e) {
        if (e != null && !Runs.nothing(e)) Journal.note("launcher: the last run ended: " + e.words());
    }

    // ---------- it was simply gone: does Android know more? ----------

    private static final long LOOK_MS = 2000L;

    /** Not here: it takes its time. Only when it could be the third crash in a row this start waits, because then another page comes. */
    private static void look(final Context c, final Runs.End last) {
        boolean wait = runs.row();
        Thread t = new Thread("last run") {
            @Override
            public void run() {
                try {
                    looked(c);
                } catch (Throwable x) {
                    Journal.debug("last run: " + x.getClass().getSimpleName());
                }
                told(last);
            }
        };
        t.setDaemon(true);
        t.start();
        if (!wait) return;
        try {
            t.join(LOOK_MS + 500L);
        } catch (InterruptedException x) {
            Thread.currentThread().interrupt();
        }
        synchronized (LastRun.class) {
            loop = runs.loop();
        }
    }

    private static void looked(Context c) {
        List<Runs.End> open;
        synchronized (LastRun.class) {
            open = runs.open();
        }
        String log = crashes();
        for (Runs.End e : open) {
            Deep.Found f = Deep.of(log, c.getPackageName(), e.pid, System.currentTimeMillis());
            char kind = f != null ? Runs.CRASH : 0;
            if (Build.VERSION.SDK_INT >= 30) try {
                android.app.ApplicationExitInfo x = Exits.of(c, e.pid);
                if (f == null && x != null && x.getReason() == android.app.ApplicationExitInfo.REASON_CRASH_NATIVE) f = Deep.only(x.getStatus(), x.getTimestamp());
                kind = f != null ? Runs.CRASH : x != null && x.getReason() == android.app.ApplicationExitInfo.REASON_LOW_MEMORY ? Runs.MEMORY : 0;
            } catch (RuntimeException x) {
                Journal.debug("last run: " + x.getClass().getSimpleName());
            }
            if (kind == 0) continue;
            synchronized (LastRun.class) {
                runs.found(e, kind);
            }
            if (f == null) continue;
            List<String> l = new ArrayList<String>();
            f.lines.add(1, Crash.SUBJECT + "  " + Runs.state(e));
            for (String s : f.lines) l.add(f.time + "  " + (l.isEmpty() ? "PROBLEM " : "") + s);
            Journal.lines(l, null);
            try {
                if (runs.newest(e)) Falls.put(new File(dir, Falls.LAST), e.ran + "\n" + android.text.TextUtils.join("\n", l), false);
            } catch (IOException x) {
                Journal.debug("last run: " + x);
            }
        }
        synchronized (LastRun.class) {
            runs.looked();
            dirty = true;
        }
        try {
            write();
        } catch (IOException x) {
            Journal.debug("last run: " + x);
        }
    }

    /** Android 11 and newer keep a list of how each app ended. In a class of its own: older ones don't know what this is made of. */
    private static final class Exits {
        static android.app.ApplicationExitInfo of(Context c, int pid) {
            List<android.app.ApplicationExitInfo> l = ((android.app.ActivityManager) c.getSystemService(Context.ACTIVITY_SERVICE)).getHistoricalProcessExitReasons(null, pid, 1);
            return l.isEmpty() ? null : l.get(0);
        }
    }

    /** What Android has written down about crashes. An app only gets to read what is about itself. "" = this radio does not give it. */
    private static String crashes() {
        Process p = null;
        java.io.ByteArrayOutputStream o = new java.io.ByteArrayOutputStream();
        long end = System.nanoTime() + LOOK_MS * 1000000L;
        try {
            p = new ProcessBuilder("logcat", "-d", "-b", "crash", "-v", "threadtime", "-t", "200").redirectErrorStream(true).start();
            java.io.InputStream in = p.getInputStream();
            byte[] b = new byte[8192];
            while (System.nanoTime() < end && o.size() < 200000) {
                boolean over = !p.isAlive();
                int n = in.available();
                if (n > 0) o.write(b, 0, Math.max(0, in.read(b, 0, Math.min(n, b.length))));
                else if (over) break;
                else Thread.sleep(15L);
            }
            return o.toString("UTF-8");
        } catch (IOException x) {
            return "";
        } catch (InterruptedException x) {
            return "";
        } finally {
            if (p != null) p.destroy();
        }
    }

    private static long wall() {
        return Today.known() ? Today.now() : 0;
    }

    /** The number of this start of the radio, "-1" when it does not say. */
    static String boot(Context c) {
        return String.valueOf(Settings.Global.getInt(c.getContentResolver(), Settings.Global.BOOT_COUNT, -1));
    }

    /** Also another build with the same number is another one. */
    private static String version(Context c) {
        try {
            PackageInfo i = c.getPackageManager().getPackageInfo(c.getPackageName(), 0);
            return i.versionCode + "/" + i.lastUpdateTime;
        } catch (Exception e) {
            return "?";
        }
    }

    // ---------- what the others say ----------

    /** It has crashed right after the start again and again. */
    static boolean loop() {
        return loop;
    }

    /** The key was off, or the radio itself was, when the last run ended. */
    static boolean byKey() {
        return byKey;
    }

    /** He wants to try again. */
    static void again() {
        loop = false;
        synchronized (LastRun.class) {
            runs.fresh();
            dirty = true;
        }
        note.now = true;
    }

    static void page(String name) {
        runs.page = name;
    }

    static void front(boolean front) {
        runs.front = front;
        if (!front || runs.seen) return;
        // from now on it is a run somebody has seen: that has to be in the note before the first minute is over
        runs.seen = true;
        note.now = true;
    }

    /** The key goes off: the radio ends its apps right after it. So this is written down at once. */
    static void key(boolean on) {
        if (runs.keyOff == !on) return;
        runs.keyOff = !on;
        if (!on) note.now = true;
    }

    /** The launcher ends itself, to start with other settings. */
    static void planned() {
        runs.planned = true;
        try {
            write();
        } catch (IOException e) {
            Journal.debug("last run: " + e);
        }
    }

    // ---------- while it runs, on a thread of its own ----------

    private static final class Note {
        volatile boolean now;
        long at, again;
    }

    private static final Note note = new Note();
    private static final Runnable answer = new Runnable() {
        @Override
        public void run() {
            still.answer();
        }
    };

    private static final Falls.Host host = new Falls.Host() {
        @Override
        public String state() {
            Runtime r = Runtime.getRuntime();
            return runs.state(SystemClock.elapsedRealtime()) + ", memory " + ((r.totalMemory() - r.freeMemory()) >> 20) + " of " + (r.maxMemory() >> 20) + " MB";
        }

        @Override
        public long ran() {
            return runs.ran(SystemClock.elapsedRealtime());
        }

        @Override
        public void log(List<String> lines, Runnable written) {
            Journal.lines(lines, written);
        }

        @Override
        public long meanwhile() {
            if (!ready) return StillThere.SOON_MS;
            long up = SystemClock.elapsedRealtime();
            int what = still.look(SystemClock.uptimeMillis());
            if (what == StillThere.HANGS) hangs();
            else if (what == StillThere.ANSWERS_AGAIN) {
                runs.hung = false;
                Journal.note("launcher: the page answers again after " + still.was() / 1000 + " s");
            }
            if (what == StillThere.ASK || what == StillThere.ANSWERS_AGAIN) main.post(answer);
            // one that hangs is not alive: the time of the last answer stays
            if (up >= note.again && (note.now || dirty || runs.due(up, note.at) && !still.hangs())) {
                note.now = false;
                note.at = up;
                try {
                    write();
                } catch (IOException e) {
                    // the storage takes nothing: not every second again
                    note.again = up + 30000L;
                    Journal.debug("last run: " + e);
                }
            }
            return still.pause();
        }
    };

    private static void hangs() {
        List<String> l = new ArrayList<String>();
        Crash.where(Looper.getMainLooper().getThread().getStackTrace(), 5, l, "");
        StringBuilder b = new StringBuilder();
        for (String s : l) b.append(b.length() == 0 ? "" : " <").append(s.replace("  at ", " "));
        Journal.warn("launcher: the page has not answered for 5 seconds, " + runs.state(SystemClock.elapsedRealtime()) + ", it stands in" + b);
        runs.hung = true;
        note.now = true;
    }

    private static synchronized void write() throws IOException {
        if (dir == null) return;
        Falls.put(new File(dir, NOTE), runs.note(wall(), SystemClock.elapsedRealtime()), false);
        if (!dirty) return;
        Falls.put(new File(dir, ENDS), runs.write(), false);
        dirty = false;
    }

    // ---------- for a report ----------

    /** Near its top. */
    static synchronized String report() {
        if (dir == null) return "";
        Falls.Left l = Falls.last(dir);
        List<String> crash = new ArrayList<String>();
        String when = "";
        if (l != null) for (String s : l.lines) {
            if (when.isEmpty() && s.length() > 16) when = ReportLines.when(s);
            crash.add(ReportLines.said(s));
        }
        StringBuilder b = new StringBuilder();
        for (String s : runs.report(wall(), when, crash)) b.append(s).append('\n');
        return b.toString();
    }

    /** One line of it, for a word about how it is going. */
    static synchronized String brief() {
        return dir == null ? "" : runs.counts(wall()) + "\n";
    }
}
