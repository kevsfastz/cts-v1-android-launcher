package ctsv.dash;

import android.content.Context;
import android.os.Handler;
import android.os.HandlerThread;
import android.os.Looper;

import java.io.BufferedWriter;
import java.io.File;
import java.io.FileWriter;
import java.text.SimpleDateFormat;
import java.util.ArrayDeque;
import java.util.Arrays;
import java.util.Date;
import java.util.Locale;

/**
 * The car's messages for whoever wants to find out what an unknown one means: the last few thousand on the Bus log page,
 * and, when the driver switches it on there, all of them to a file. The car's position and VIN never come here.
 *
 * Recordings are Android/data/&lt;app id&gt;/files/recordings/bus-*.txt: time, frame, sender, meaning. They stop at the
 * next start of the launcher, and only the newest are kept.
 */
final class BusLog {
    private BusLog() {
    }

    static final class Line {
        String time, bytes, module, note;
        boolean known;
    }

    private static final int MOST_LINES = 4000, FILES_KEPT = 10;
    private static final long FILE_BYTES = 20L << 20;

    static final ArrayDeque<Line> lines = new ArrayDeque<Line>();
    static long heard;
    static boolean connected;
    static Runnable onChange;
    private static int unknown;

    private static final Handler H = new Handler(Looper.getMainLooper());
    private static boolean telling;
    private static final SimpleDateFormat CLOCK = new SimpleDateFormat("HH:mm:ss.SSS", Locale.US);

    static void connected(boolean on) {
        connected = on;
        tell();
    }

    static void add(String bytes, int[] f, String name) {
        heard++;
        Line l = new Line();
        l.time = CLOCK.format(new Date());
        l.bytes = bytes;
        l.module = f.length > 2 ? Signals.module(f[2]) : "";
        l.known = name != null;
        l.note = name == null ? "" : name;
        lines.addLast(l);
        if (!l.known) unknown++;
        if (lines.size() > MOST_LINES && !lines.removeFirst().known) unknown--;
        if (recording) record(l);
        tell();
    }

    static int unknown() {
        return unknown;
    }

    static void clear() {
        lines.clear();
        unknown = 0;
        tell();
    }

    /** the bus says fifty things a second: the screen hears about it five times a second */
    private static void tell() {
        if (telling) return;
        telling = true;
        H.postDelayed(new Runnable() {
            @Override
            public void run() {
                telling = false;
                if (onChange != null) onChange.run();
            }
        }, 200L);
    }

    private static String text(Line l) {
        return l.time + "\t" + l.bytes + "\t" + l.module + "\t" + (l.known ? l.note : "?") + "\n";
    }

    // ---------- to a file ----------

    static boolean recording;
    private static Handler io;
    private static BufferedWriter out;
    private static long written;

    private static File dir(Context c) {
        File d = c.getExternalFilesDir("recordings");
        return d != null ? d : new File(c.getFilesDir(), "recordings");
    }

    /** Starts or ends a recording. Returns what to tell the driver. */
    static String record(Context c, boolean on) {
        if (on == recording) return "";
        recording = on;
        if (!on) {
            io.post(new Runnable() {
                @Override
                public void run() {
                    end();
                }
            });
            return "Recording saved.";
        }
        if (io == null) {
            HandlerThread t = new HandlerThread("bus-recorder");
            t.start();
            io = new Handler(t.getLooper());
        }
        final File d = dir(c);
        final String name = "bus-" + new SimpleDateFormat("yyyyMMdd-HHmmss", Locale.US).format(new Date()) + ".txt";
        io.post(new Runnable() {
            @Override
            public void run() {
                try {
                    d.mkdirs();
                    tidy(d);
                    out = new BufferedWriter(new FileWriter(new File(d, name)));
                    written = 0;
                } catch (Exception e) {
                    Journal.warn("recording: " + e);
                    full();
                }
            }
        });
        Journal.note("recording: " + name);
        return "Recording to " + name;
    }

    private static void record(final Line l) {
        io.post(new Runnable() {
            @Override
            public void run() {
                if (out == null) return;
                try {
                    String s = text(l);
                    out.write(s);
                    written += s.length();
                    if (written > FILE_BYTES) full();
                } catch (Exception e) {
                    Journal.warn("recording: " + e);
                    full();
                }
            }
        });
    }

    /** The file is full or could not be written: the page must not say that it goes on. */
    private static void full() {
        end();
        H.post(new Runnable() {
            @Override
            public void run() {
                recording = false;
                tell();
            }
        });
    }

    private static void end() {
        try {
            if (out != null) out.close();
        } catch (Exception ignored) {
        }
        out = null;
    }

    private static void tidy(File d) {
        File[] all = d.listFiles();
        if (all == null || all.length < FILES_KEPT) return;
        Arrays.sort(all, new java.util.Comparator<File>() {
            @Override
            public int compare(File a, File b) {
                return Long.compare(a.lastModified(), b.lastModified());
            }
        });
        for (int i = 0; i <= all.length - FILES_KEPT; i++) all[i].delete();
    }

    /** Writes the lines on the page to a file and returns its path, or null. */
    static String save(Context c) {
        try {
            File d = dir(c);
            d.mkdirs();
            tidy(d);
            File f = new File(d, "page-" + new SimpleDateFormat("yyyyMMdd-HHmmss", Locale.US).format(new Date()) + ".txt");
            FileWriter w = new FileWriter(f);
            for (Line l : lines) w.write(text(l));
            w.close();
            return f.getAbsolutePath();
        } catch (Exception e) {
            Journal.warn("bus log: not saved: " + e);
            return null;
        }
    }
}
