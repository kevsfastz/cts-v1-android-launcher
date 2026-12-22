package ctsv.dash;

import android.content.Context;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.util.concurrent.TimeUnit;

/**
 * Runs a short script as root through the radio's own helper: whatever is put into the property sys.external.xycommand gets
 * run. The helper takes at most 91 characters and tells nothing back, so the script is written to a file and leaves its
 * answer in another one. One job at a time, four tries.
 */
final class RootJob {
    private RootJob() {
    }

    /** one after the other, in the order they were asked for */
    private static final java.util.concurrent.ExecutorService JOBS = java.util.concurrent.Executors.newSingleThreadExecutor();

    static String path(Context c, String name) {
        return new File(c.getApplicationContext().createDeviceProtectedStorageContext().getFilesDir(), name).getPath();
    }

    static String mark(Context c, String name, String value) {
        File f = new File(path(c, name));
        try {
            FileOutputStream o = new FileOutputStream(f);
            o.write(value.getBytes("UTF-8"));
            o.close();
            f.setReadable(true, false);
        } catch (Exception e) {
            Journal.warn(name + ": " + e);
        }
        return f.getPath();
    }

    static void run(Context c, final String name, final String body, final String want, final String why) {
        run(c, name, body, want, why, 4000L);
    }

    static void run(Context c, String name, String body, String want, String why, long waitMs) {
        run(c, name, body, want, why, waitMs, 4, null);
    }

    static void run(Context c, String name, String body, String want, String why, long waitMs, Done done) {
        run(c, name, body, want, why, waitMs, 4, done);
    }

    /** Hears what the script left in $STATE, or null when it never said what was wanted. Not on the main thread. */
    interface Done {
        void on(String state);
    }

    static void run(Context c, final String name, final String body, final String want, final String why, final long waitMs, final int tries, final Done done) {
        final File dir = c.getApplicationContext().createDeviceProtectedStorageContext().getFilesDir();
        JOBS.execute(new Runnable() {
            @Override
            public void run() {
                String said = job();
                if (done != null) done.on(said);
            }

            private String job() {
                {
                    File script = new File(dir, name + ".sh"), state = new File(dir, name + ".state");
                    try {
                        FileOutputStream o = new FileOutputStream(script);
                        o.write(("STATE=" + state.getPath() + "\n(\n" + body + "\n)\nchmod 644 $STATE\n").getBytes("UTF-8"));
                        o.close();
                        script.setReadable(true, false);
                        String cmd = "sh " + script.getPath();
                        if (cmd.length() > 91) {
                            Journal.warn(name + ": the script's path is too long for the unit's helper: " + cmd);
                            return null;
                        }
                        for (int attempt = 1; attempt <= tries; attempt++) {
                            state.delete();
                            Process p = Runtime.getRuntime().exec(new String[]{"/system/bin/setprop", "sys.external.xycommand", cmd});
                            p.waitFor(5, TimeUnit.SECONDS);
                            if (done == null) Thread.sleep(waitMs);
                            else {
                                // somebody is looking at the screen: go on as soon as the answer is there
                                for (long at = 0; at < waitMs && !read(state).startsWith(want); at += 200L) Thread.sleep(200L);
                            }
                            String got = read(state);
                            if (got.startsWith(want)) {
                                Journal.debug(name + ": " + got + " (" + why + ", try " + attempt + ")");
                                return got;
                            }
                            Thread.sleep(2000L * attempt);
                        }
                        Journal.warn(name + ": not confirmed after " + tries + " tries (" + why + ")");
                    } catch (Exception e) {
                        Journal.warn(name + ": " + e);
                    }
                }
                return null;
            }
        });
    }

    private static String read(File f) {
        try {
            byte[] b = new byte[200];
            FileInputStream in = new FileInputStream(f);
            int n = in.read(b);
            in.close();
            return n > 0 ? new String(b, 0, n, "UTF-8").trim() : "";
        } catch (Exception e) {
            return "";
        }
    }
}
