package ctsv.dash;

import android.content.Context;
import android.os.Handler;
import android.os.HandlerThread;
import android.util.Log;

import java.io.BufferedWriter;
import java.io.File;
import java.io.FileOutputStream;
import java.io.OutputStreamWriter;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;

/**
 * The launcher's one log: Android/data/&lt;app id&gt;/files/launcher.log on the unit's storage, readable without root.
 *
 * note(): something happened that is worth knowing tomorrow (a warning, the box coming and going, the clock set).
 * warn(): something went wrong.
 * debug(): only for whoever is watching logcat; never written to the file.
 *
 * Writing happens on a thread of its own. The file is cut at 1 MB and one older file is kept, so it can never fill the
 * unit. Every line starts with its subject ("car:", "box:", "clock:"), so it can be searched.
 */
final class Journal {
    private Journal() {
    }

    private static final long MOST_BYTES = 1L << 20;
    private static final int MOST_WAITING = 500;
    private static final long FLUSH_MS = 1000L;

    private static Handler io;
    private static Context app;
    private static BufferedWriter out;
    private static File file;
    private static boolean flushDue;
    /** lines from before the unit's storage is there (it comes a few seconds after a cold start) */
    private static final ArrayList<String> waiting = new ArrayList<String>();

    static synchronized void start(Context c) {
        if (io != null) return;
        // the application itself has none yet when it starts this
        app = c.getApplicationContext() != null ? c.getApplicationContext() : c;
        HandlerThread t = new HandlerThread("journal");
        t.start();
        io = new Handler(t.getLooper());
        note("launcher: started, version " + version(app));
    }

    static void note(String text) {
        Log.i(Ui.TAG, text);
        keep(text);
    }

    static void warn(String text) {
        Log.w(Ui.TAG, text);
        keep("PROBLEM " + text);
    }

    static void warn(String text, Throwable t) {
        Log.w(Ui.TAG, text, t);
        String said = t == null ? "" : Crash.said(t);
        keep("PROBLEM " + text + ": " + (t == null ? "" : t.getClass().getName()) + (said.isEmpty() ? "" : ": " + said));
    }

    static void debug(String text) {
        Log.i(Ui.TAG, text);
    }

    private static synchronized void keep(String text) {
        if (io == null) return;
        final String line = new SimpleDateFormat("yyyy-MM-dd HH:mm:ss.SSS", Locale.US).format(new Date()) + "  " + text;
        io.post(new Runnable() {
            @Override
            public void run() {
                write(line);
            }
        });
    }

    /** Lines that already have their time, of a crash, behind everything that is on its way; written: they are in the file, not only in memory. */
    static void lines(final List<String> l, final Runnable written) {
        final Handler to;
        synchronized (Journal.class) {
            to = io;
        }
        if (to == null) return;
        Runnable r = new Runnable() {
            @Override
            public void run() {
                for (String s : l) write(s);
                if (out == null || !waiting.isEmpty()) return;
                try {
                    out.flush();
                } catch (Exception e) {
                    return;
                }
                if (written != null) written.run();
            }
        };
        if (Thread.currentThread() == to.getLooper().getThread()) r.run();
        else to.post(r);
    }

    private static void write(String line) {
        waiting.add(line);
        if (waiting.size() > MOST_WAITING) waiting.remove(0);
        try {
            if (out == null && !open()) return;
            for (String l : waiting) {
                out.write(l);
                out.write('\n');
            }
            waiting.clear();
        } catch (Exception e) {
            Log.w(Ui.TAG, "journal: " + e);
            close();
            return;
        }
        if (flushDue) return;
        flushDue = true;
        io.postDelayed(new Runnable() {
            @Override
            public void run() {
                flushDue = false;
                try {
                    if (out == null) return;
                    out.flush();
                    if (file.length() > MOST_BYTES) turn();
                } catch (Exception e) {
                    Log.w(Ui.TAG, "journal: " + e);
                    close();
                }
            }
        }, FLUSH_MS);
    }

    private static boolean open() throws Exception {
        File dir = app.getExternalFilesDir(null);
        if (dir == null) return false;
        file = new File(dir, "launcher.log");
        out = new BufferedWriter(new OutputStreamWriter(new FileOutputStream(file, true), "UTF-8"));
        return true;
    }

    private static void turn() {
        close();
        File older = new File(file.getParentFile(), "launcher-older.log");
        older.delete();
        if (!file.renameTo(older)) file.delete();
    }

    private static void close() {
        try {
            if (out != null) out.close();
        } catch (Exception ignored) {
        }
        out = null;
    }

    static String version(Context c) {
        try {
            return c.getPackageManager().getPackageInfo(c.getPackageName(), 0).versionName;
        } catch (Exception e) {
            return "?";
        }
    }
}
