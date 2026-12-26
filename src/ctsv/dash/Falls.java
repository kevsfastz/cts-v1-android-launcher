package ctsv.dash;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Date;
import java.util.List;
import java.util.Locale;

/**
 * Hears of every crash, on whichever thread, writes it down and hands on to whoever heard of them before. Everything it needs then is
 * there before: a thread that does nothing but wait for it, and a piece of memory to give away. It never throws and never takes longer
 * than two seconds. The crash goes into a small file in the launcher's own folder first, which is always there, and then into the log on the
 * radio's storage; when that one can't be written any more, the next start does it. No Android in here, so the tests can crash it.
 */
final class Falls implements Thread.UncaughtExceptionHandler {
    interface Host {
        /** What the launcher is doing, for the second line. */
        String state();

        /** How long it has run. */
        long ran();

        /** These lines into the log, behind all that is still on its way there; then written. May never come back, may throw. */
        void log(List<String> lines, Runnable written);

        /** Between the crashes: something small, on a thread of its own. Returns how long to wait until the next time. */
        long meanwhile();
    }

    static final long WAIT_MS = 2000L;
    /** the one that is not in the log yet, the one that is, and the last one the start has seen */
    static final String NEW = "crash-new", TOLD = "crash-told", LAST = "crash-last";
    private static final int LONGEST = 64 << 10;

    private final File dir;
    private final Thread.UncaughtExceptionHandler before;
    private final Host host;
    private final long most;
    private final Object door = new Object();
    /** given away when it crashes: one piece to find the words with, one to write them down */
    private volatile byte[] spare = new byte[256 << 10], another = new byte[256 << 10];
    private Thread fell;
    private Throwable how;
    private volatile boolean falling;
    private boolean done;
    private Thread writer;
    volatile boolean warmed;

    Falls(File dir, Thread.UncaughtExceptionHandler before, Host host, long most) {
        this.dir = dir;
        this.before = before;
        this.host = host;
        this.most = most;
    }

    /** From here on it hears of every one. */
    void listen() {
        writer = begin(new Thread("crash") {
            @Override
            public void run() {
                waits();
            }
        });
        // not the same one: a storage that hangs here would keep a crash waiting
        begin(new Thread("still there") {
            @Override
            public void run() {
                meanwhile();
            }
        });
        Thread.setDefaultUncaughtExceptionHandler(this);
    }

    private static Thread begin(Thread t) {
        t.setDaemon(true);
        t.setPriority(Thread.NORM_PRIORITY);
        t.start();
        return t;
    }

    @Override
    public void uncaughtException(Thread t, Throwable e) {
        // before anything else: without memory not even the next line works
        spare = null;
        long end = System.nanoTime() + most * 1000000L;
        try {
            // of two at the same time the first one counts; the other waits, because the end comes with whoever is done first
            if (first()) hand(t, e);
            await(end);
        } catch (Throwable x) {
            // it goes down anyway
        }
        if (before != null) before.uncaughtException(t, e);
    }

    /** Whatever takes time or can get stuck is not done here: this thread only waits, and not for long. */
    private void hand(final Thread t, final Throwable e) {
        Thread w = writer;
        if (w != null && w.isAlive() && Thread.currentThread() != w) {
            synchronized (door) {
                fell = t;
                how = e;
                door.notifyAll();
            }
            return;
        }
        // nobody waits for it any more
        try {
            begin(new Thread("crash") {
                @Override
                public void run() {
                    write(t, e);
                }
            });
        } catch (Throwable x) {
            write(t, e);
        }
    }

    private boolean first() {
        synchronized (door) {
            boolean f = !falling;
            falling = true;
            return f;
        }
    }

    /** Until it is written, or the time is over. Nothing in here takes memory: there may be none. */
    private void await(long end) {
        boolean interrupted = false;
        synchronized (door) {
            while (!done) {
                long left = (end - System.nanoTime()) / 1000000L;
                if (left <= 0) break;
                try {
                    door.wait(left);
                } catch (InterruptedException x) {
                    interrupted = true;
                }
            }
        }
        if (interrupted) Thread.currentThread().interrupt();
    }

    private void done() {
        synchronized (door) {
            done = true;
            door.notifyAll();
        }
    }

    /** What is needed for the words is there from now on: without memory nothing new can be loaded. */
    private static void warm() {
        try {
            stamped(Crash.words(Thread.currentThread(), new RuntimeException("Value a at b of type c 'd' (E) \"f\"", new IOException("/g: h failed: I")), "")).toString().getBytes("UTF-8");
            Scrub.known("warm");
            new File("warm").getPath();
        } catch (Throwable x) {
            // then it is loaded when it is needed
        }
    }

    private void waits() {
        warm();
        warmed = true;
        while (true) {
            Thread t;
            Throwable e;
            synchronized (door) {
                if (how == null) try {
                    door.wait();
                } catch (InterruptedException x) {
                    continue;
                }
                t = fell;
                e = how;
            }
            if (e == null) continue;
            write(t, e);
            return;
        }
    }

    private void meanwhile() {
        while (!falling) {
            long pause;
            try {
                pause = Math.max(50L, host.meanwhile());
            } catch (Throwable x) {
                // whatever that was: it is not worth a crash
                pause = 60000L;
            }
            try {
                Thread.sleep(pause);
            } catch (InterruptedException x) {
                // then a little earlier
            }
        }
    }

    private void write(Thread t, Throwable e) {
        String state;
        try {
            state = host.state();
        } catch (Throwable x) {
            state = "what it was doing can't be read";
        }
        long ran;
        try {
            ran = host.ran();
        } catch (Throwable x) {
            ran = 0;
        }
        List<String> l;
        try {
            l = stamped(Crash.words(t, e, state));
        } catch (Throwable x) {
            l = Collections.singletonList(stamp() + "PROBLEM " + Crash.SUBJECT + "it can't be described");
        }
        another = null;
        try {
            StringBuilder b = new StringBuilder(4096).append(ran);
            for (String s : l) b.append('\n').append(s);
            put(new File(dir, NEW), b.toString(), true);
        } catch (Throwable x) {
            // then only the log has it
        }
        try {
            host.log(l, new Runnable() {
                @Override
                public void run() {
                    new File(dir, NEW).renameTo(new File(dir, TOLD));
                    done();
                }
            });
        } catch (Throwable x) {
            done();
        }
    }

    // ---------- the lines ----------

    private static String stamp() {
        return new SimpleDateFormat("yyyy-MM-dd HH:mm:ss.SSS", Locale.US).format(new Date()) + "  ";
    }

    /** All of one crash have the same time: so they are found together again. */
    private static List<String> stamped(List<String> l) {
        String s = stamp();
        List<String> out = new ArrayList<String>(l.size());
        for (int i = 0; i < l.size(); i++) out.add(s + (i == 0 ? "PROBLEM " : "") + l.get(i));
        return out;
    }

    // ---------- the next start ----------

    /** What the last run left behind: null = no crash. */
    static final class Left {
        /** for how long it had run */
        long ran;
        /** as they stand in the log, with their time */
        List<String> lines = new ArrayList<String>();
        /** they are not in the log yet */
        boolean untold;
    }

    static Left left(File dir) {
        File n = new File(dir, NEW), told = new File(dir, TOLD);
        boolean untold = n.exists();
        if (!untold && !told.exists()) return null;
        Left l = read(untold ? n : told);
        l.untold = untold;
        (untold ? n : told).renameTo(new File(dir, LAST));
        told.delete();
        n.delete();
        return l;
    }

    /** The last one there ever was, for a report. */
    static Left last(File dir) {
        File f = new File(dir, LAST);
        return f.exists() ? read(f) : null;
    }

    private static Left read(File f) {
        Left l = new Left();
        String[] all = get(f).split("\n");
        try {
            l.ran = Math.max(0, Long.parseLong(all[0].trim()));
        } catch (NumberFormatException e) {
            l.ran = 0;
        }
        for (int i = 1; i < all.length; i++) if (!all[i].isEmpty()) l.lines.add(all[i]);
        return l;
    }

    // ---------- small files ----------

    /** "" when there is none. */
    static String get(File f) {
        try (FileInputStream in = new FileInputStream(f)) {
            ByteArrayOutputStream o = new ByteArrayOutputStream();
            byte[] b = new byte[4096];
            for (int n; (n = in.read(b)) > 0 && o.size() < LONGEST; ) o.write(b, 0, n);
            return o.toString("UTF-8");
        } catch (IOException e) {
            return "";
        }
    }

    /** Whole under its name or not at all. sure: it has to be there also when the power goes right after. */
    static void put(File f, String text, boolean sure) throws IOException {
        File part = new File(f.getPath() + ".part");
        try (FileOutputStream out = new FileOutputStream(part)) {
            out.write(text.getBytes("UTF-8"));
            if (sure) out.getFD().sync();
        }
        if (!part.renameTo(f)) throw new IOException("not renamed");
    }
}
