package ctsv.dash;

import android.Manifest;
import android.content.Context;
import android.content.SharedPreferences;
import android.os.Environment;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * A copy of the settings on the radio's shared storage. Updates keep the settings anyway; this one also outlives the app
 * itself. What goes in and comes back is decided in AllSettings. What belongs to this one radio (the phone's pairing code, what
 * was set up) and whom the driver talks to is not in it.
 *
 * And a second copy, inside the launcher's own folder and with everything in it: the radio loses its power whenever it likes, and
 * Android starts with no settings at all when it can't read their file.
 */
final class Keep {
    private Keep() {
    }

    /** More than all the lists together can be. The older versions read no file with more than a million letters. */
    private static final int MOST = 16000000;

    static File file() {
        return new File(Environment.getExternalStorageDirectory(), "CTS-V/settings.json");
    }

    /** The same once more. The older versions don't know this one: after "Go back a version" they write over the first one, without what they don't know. */
    private static File fromThree() {
        return new File(Environment.getExternalStorageDirectory(), "CTS-V/settings-3.json");
    }

    static boolean allowed(Context c) {
        return HeadUnit.allowed(c, Manifest.permission.WRITE_EXTERNAL_STORAGE) && HeadUnit.allowed(c, Manifest.permission.READ_EXTERNAL_STORAGE);
    }

    /** "Dec 23, 10:12 AM", or "" when there is none */
    static String when(Context c) {
        if (!allowed(c) || !file().exists()) return "";
        long at = file().lastModified();
        return Today.known(at) ? new SimpleDateFormat("MMM d, h:mm a", Locale.US).format(new Date(at)) : "Date not known";
    }

    /** Can be told without the right to read it: is there a copy at all, from before the app was taken off the radio? */
    static boolean there() {
        return file().exists();
    }

    /** null = saved */
    static String save(Context c) {
        try {
            String all = AllSettings.copy(Prefs.of(c).getAll(), Journal.version(c), false);
            File f = file();
            if (!f.getParentFile().isDirectory() && !f.getParentFile().mkdirs()) return "The storage can't be written.";
            if (all.getBytes("UTF-8").length > MOST) return "Too much for one file. Delete old entries of the service log first.";
            if (!write(f, all)) return "The storage can't be written.";
            Journal.note("settings: saved, " + all.length() + " letters");
            // this one only helps out: without it the copy is still a whole one
            try {
                if (!write(fromThree(), all)) throw new IOException("not renamed");
            } catch (IOException e) {
                Journal.warn("settings: the second file of the copy was not written: " + e.getClass().getSimpleName());
            }
            return null;
        } catch (Exception e) {
            Journal.warn("settings: not saved: " + e.getClass().getSimpleName());
            return "The settings could not be saved.";
        }
    }

    static final String LOG = "service-log.csv";

    /** The service log as a table for people, in the folder where they look first. null = saved */
    static String saveLog() {
        try {
            File f = new File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS), LOG);
            if (!f.getParentFile().isDirectory() && !f.getParentFile().mkdirs()) return "The storage can't be written.";
            if (!write(f, ServiceLog.table())) return "The storage can't be written.";
            Journal.note("settings: the service log was saved");
            return null;
        } catch (Exception e) {
            Journal.warn("settings: service log not saved: " + e.getClass().getSimpleName());
            return "The service log could not be saved.";
        }
    }

    private static File tables() {
        return new File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS), "Tech 2");
    }

    /** nothing of what was on its way before comes over a recording that has ended */
    private static final Tape.Order order = new Tape.Order();

    /** What the Tech 2 pages have recorded, as a table any program can open: in Download, folder "Tech 2". null = saved */
    static String table(String name, String text) {
        synchronized (order) {
            order.end(name);
            try {
                if (!tables().isDirectory() && !tables().mkdirs()) return "The storage can't be written.";
                if (!write(new File(tables(), name), text)) return "The storage can't be written.";
                Journal.note("tech 2: a recording was saved, " + text.length() + " letters");
                return null;
            } catch (Exception e) {
                Journal.warn("tech 2: recording not saved: " + e.getClass().getSimpleName());
                return "The recording could not be saved.";
            }
        }
    }

    /** A recording that goes on, as far as it is: it may run for two hours, and the radio can lose its power in the last minute of them. */
    static void soFar(final String name, final java.util.List<String> rows) {
        final int part = order.part();
        new Thread("recording") {
            @Override
            public void run() {
                synchronized (order) {
                    if (order.late(name, part)) return;
                    try {
                        if (tables().isDirectory() || tables().mkdirs()) write(new File(tables(), name), Tape.text(rows));
                    } catch (IOException e) {
                        // at its end it is said when nothing can be saved
                        Journal.debug("tech 2: recording not saved so far: " + e);
                    }
                }
            }
        }.start();
    }

    /** A name nobody has in that folder yet: with a clock that begins anew at every start the same time comes again. */
    static String tableName(String wanted) {
        return Today.free(tables(), wanted, ".csv");
    }

    /** null = restored; it shows after the launcher was started again */
    static String restore(Context c) {
        final String no = "That file is not a copy of the settings.";
        Map<String, Object> all;
        try {
            all = AllSettings.back(read(file()), old(fromThree()), Prefs.of(c).getAll());
        } catch (AllSettings.TooLong x) {
            Journal.warn("settings: not restored: too long together");
            return "Not restored. Both service logs together are too long. Delete old entries first.";
        } catch (Exception x) {
            Journal.warn("settings: not restored: " + x.getClass().getSimpleName());
            return no;
        }
        if (all == null) return no;
        Context early = c.getApplicationContext().createDeviceProtectedStorageContext();
        try {
            // what is there now is written out and put aside, for the case that the launcher can't live with the others
            if (!Prefs.of(c).edit().commit()) throw new IOException("the storage took nothing");
            copy(prefs(early), aside(early));
            if (!mark(early).createNewFile() && mark(early).length() > 0) throw new IOException("the mark is still there");
        } catch (IOException x) {
            forget(early);
            Journal.warn("settings: not restored: " + x);
            return "The settings could not be saved.";
        }
        if (!AllSettings.into(Prefs.of(c).edit(), all).commit()) {
            forget(early);
            return "The settings could not be saved.";
        }
        // until the launcher starts again it goes on writing, and then into the log that came back
        ServiceLog.load(Prefs.of(c));
        Journal.note("settings: restored, " + all.size());
        return null;
    }

    /** Whole under its name, or not at all. */
    private static boolean write(File f, String text) throws IOException {
        File part = new File(f.getPath() + ".part");
        try (FileOutputStream out = new FileOutputStream(part)) {
            out.write(text.getBytes("UTF-8"));
            out.getFD().sync();
        }
        return part.renameTo(f);
    }

    private static String read(File f) throws IOException {
        try (FileInputStream in = new FileInputStream(f)) {
            ByteArrayOutputStream o = new ByteArrayOutputStream();
            byte[] b = new byte[16384];
            for (int n; (n = in.read(b)) > 0; ) {
                o.write(b, 0, n);
                if (o.size() > MOST) throw new IOException("too long");
            }
            return o.toString("UTF-8");
        }
    }

    // ---------- a way out when the launcher can't live with what came back ----------

    private static File prefs(Context early) {
        return new File(early.getDataDir(), "shared_prefs/ctsv.xml");
    }

    private static File aside(Context early) {
        return new File(early.getFilesDir(), "settings-before.xml");
    }

    /** there since a restore: empty = not started with it yet, longer = the starts that have begun, see AfterCut.again() */
    private static File mark(Context early) {
        return new File(early.getFilesDir(), "settings-restored");
    }

    private static void copy(File from, File to) throws IOException {
        try (FileInputStream in = new FileInputStream(from); FileOutputStream o = new FileOutputStream(to)) {
            byte[] b = new byte[16384];
            for (int n; (n = in.read(b)) > 0; ) o.write(b, 0, n);
            o.getFD().sync();
        }
    }

    private static void forget(Context early) {
        mark(early).delete();
        aside(early).delete();
    }

    /** Before the settings are read for the first time. When the start before this one did not get far with restored settings, the old ones come back. */
    static void guard(Context early) {
        File m = mark(early);
        if (!m.exists()) return;
        try {
            String now = AfterCut.again(old(m), LastRun.boot(early));
            if (now != null) {
                if (!write(m, now)) throw new IOException("not renamed");
                return;
            }
            copy(aside(early), prefs(early));
            new File(prefs(early).getPath() + ".bak").delete();
            Journal.warn("settings: the restored ones did not work, the ones from before are back");
        } catch (IOException e) {
            Journal.warn("settings: " + e);
        }
        forget(early);
    }

    /** The launcher runs well with them. */
    static void well(Context c) {
        final Context early = c.getApplicationContext().createDeviceProtectedStorageContext();
        forget(early);
        second(c);
    }

    /** The second copy, when something is different: at a start that went well, and when the key goes off. Some radios only sleep for weeks. */
    static void second(Context c) {
        final Context early = c.getApplicationContext().createDeviceProtectedStorageContext();
        final Map<String, ?> all = Prefs.of(c).getAll();
        final String version = Journal.version(c);
        final int mine = copies.incrementAndGet();
        new Thread("settings") {
            @Override
            public void run() {
                synchronized (copies) {
                    // one after the other, and never an older one over a newer one
                    if (mine != copies.get()) return;
                    try {
                        String now = AllSettings.copy(all, version, true);
                        if (!now.equals(old(secondFile(early))) && !write(secondFile(early), now)) Journal.warn("settings: no second copy: not renamed");
                    } catch (Exception e) {
                        Journal.warn("settings: no second copy: " + e.getClass().getSimpleName());
                    }
                }
            }
        }.start();
    }

    private static final AtomicInteger copies = new AtomicInteger();

    /** "" when there is none, or nobody can read it: then the new one takes its place. */
    private static String old(File f) {
        try {
            return f.exists() ? read(f) : "";
        } catch (IOException e) {
            return "";
        }
    }

    // ---------- at every start, before anybody reads them ----------

    private static File secondFile(Context early) {
        return new File(early.getFilesDir(), "settings-second.json");
    }

    /**
     * Brings the settings of whatever version was here before up to this one. When there are none at all although there were some, their
     * file was damaged: the second copy takes its place.
     */
    static void ready(Context early, SharedPreferences sp) {
        try {
            if (sp.getAll().isEmpty() && secondFile(early).exists()) {
                Map<String, Object> all = AllSettings.back(read(secondFile(early)), sp.getAll(), true);
                boolean on = all != null && AllSettings.into(sp.edit(), Counters.asLast(all, Prefs.counters(early).getAll())).commit();
                Journal.warn("settings: the file was gone or damaged, " + (all == null ? "and so is the second copy" : all.size() + " came back from the second copy" + (on ? "" : ", and the storage did not take them")));
            }
            Map<String, Object> to = AllSettings.steps(sp.getAll());
            if (!to.isEmpty()) {
                AllSettings.into(sp.edit(), to).commit();
                Journal.note("settings: brought up to version " + AllSettings.VERSION + ", " + to.size() + " changed");
            }
        } catch (Exception e) {
            // as they are they still work: every reader has its own idea of what to do without one
            Journal.warn("settings: not brought up to this version: " + e.getClass().getSimpleName());
        }
    }
}
