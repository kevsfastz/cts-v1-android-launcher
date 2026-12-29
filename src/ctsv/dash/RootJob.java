package ctsv.dash;

import android.content.Context;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.util.concurrent.TimeUnit;

/**
 * Runs a short script as root through the radio's own helper: whatever is put into the property sys.external.xycommand gets
 * run. The helper takes at most 91 characters and tells nothing back, so the script is written to a file and leaves its
 * answer in another one. One job at a time, four tries. Another radio may have no such helper: once a job got no answer there,
 * the next ones ask only once, so nobody waits for minutes to hear that something is not possible.
 */
final class RootJob {
    private RootJob() {
    }

    /** has the helper ever answered since the start; is this another radio on which it did not */
    private static volatile boolean answered, deaf;

    /** It has done something since the start: then it does the next one too. */
    static boolean answers() {
        return answered;
    }

    // ---------- what went wrong, in words: somebody with another radio has to be able to tell ----------

    static final String NO_ANSWER = "the radio's helper did not answer";
    private static final String ASK = "sys.external.xycommand", ECHO = "sys.ctsv.helper";
    /** what is known about the helper since the start, "" = it was not asked yet */
    private static volatile String helper = "";
    private static final java.util.concurrent.ConcurrentHashMap<String, String> WHY = new java.util.concurrent.ConcurrentHashMap<String, String>();

    /** Why the last job of this name did not work, "" when it did or never ran. */
    static String why(String name) {
        String w = WHY.get(name);
        return w == null ? "" : w;
    }

    /** Does the radio's helper answer? Asks it when nobody has yet. Not on the main thread. */
    static String helper() {
        if (helper.isEmpty()) {
            try {
                JOBS.submit(new Runnable() {
                    @Override
                    public void run() {
                        if (helper.isEmpty()) probe();
                    }
                }).get(15, TimeUnit.SECONDS);
            } catch (Exception e) {
                if (helper.isEmpty()) return "has not answered so far";
            }
        }
        return helper;
    }

    /** Hands a command to the helper. Returns what the radio had against it, or "". */
    private static String hand(String cmd) throws Exception {
        Process p = Runtime.getRuntime().exec(new String[]{"/system/bin/setprop", ASK, cmd});
        boolean over = p.waitFor(5, TimeUnit.SECONDS);
        if (over && p.exitValue() == 0) return "";
        // the start of it is enough, the rest repeats the question
        byte[] b = new byte[40];
        int n = over ? p.getErrorStream().read(b) : 0;
        return "the radio did not take the question" + (n > 0 ? ": " + HelperSays.plain(new String(b, 0, n, "UTF-8")) : "");
    }

    private static int questions = new java.util.Random().nextInt(900000);

    /** The smallest question there is: it needs no file, so a helper that cannot read ours still answers. */
    private static void probe() {
        try {
            // an answer of before is still there, also when nobody answers any more
            int question = ++questions;
            String no = hand("setprop " + ECHO + " " + question + "-$(id -u)");
            String got = "";
            for (int i = 0; i < 20 && got.isEmpty(); i++) {
                Thread.sleep(200L);
                got = HelperSays.echo(HeadUnit.prop(ECHO), question);
            }
            helper = got.isEmpty() ? "does not answer" + (no.isEmpty() ? "" : ", " + no) : as(got);
        } catch (Exception e) {
            helper = "could not be asked: " + e.getClass().getSimpleName();
        }
        Journal.note("helper: " + helper);
    }

    private static String as(String user) {
        return user.equals("0") ? "answers" : "answers, but without the rights it needs (user " + user + ")";
    }

    /** ran: the user the script ran as, "" when it never began; err: what its commands complained about */
    private static String reason(String ran, String err, String got, String no) {
        if (ran.isEmpty()) {
            if (!no.isEmpty()) return no;
            // it did not run this one: whatever it answered before says nothing about now
            if (helper.isEmpty() || helper.startsWith("answers")) probe();
            return !helper.startsWith("answers") ? NO_ANSWER : helper.equals("answers") ? "the radio's helper answers, but did not run the launcher's file" : "the radio's helper " + helper;
        }
        helper = as(ran);
        if (!ran.equals("0")) return "the radio's helper " + helper;
        return "the radio's helper ran it, but it did not work" + (err.isEmpty() ? got.isEmpty() ? "" : ": " + HelperSays.plain(got) : ": " + HelperSays.plain(err));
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

    static void run(Context c, String name, String body, String want, String why, long waitMs, int most, Done done) {
        run(c, name, body, want, why, waitMs, most, done, false);
    }

    /** what Done hears when the car began to move before it was this job's turn */
    static final String MOVING = "moving";

    /**
     * Puts another version of the launcher on. It may be asked for twice, but the script itself lets only the first one
     * through; it does not begin while the car moves, and not any more once somebody has stopped waiting for it.
     */
    static void install(Context c, String name, String body, String why, Done done) {
        run(c, name, "[ -f $STATE.off ] && exit\nmkdir $STATE.run 2>/dev/null || exit\necho began > $STATE\nchmod 644 $STATE\n" + body, "began", why, 6000L, 2, done, true);
    }

    private static void run(Context c, final String name, final String body, final String want, final String why, final long waitMs, final int most, final Done done,
                            final boolean parked) {
        final Context app = c.getApplicationContext();
        final File dir = c.getApplicationContext().createDeviceProtectedStorageContext().getFilesDir();
        JOBS.execute(new Runnable() {
            @Override
            public void run() {
                String said = job();
                if (done != null) done.on(said);
            }

            private String job() {
                {
                    File off = new File(dir, name + ".state.off");
                    if (parked) {
                        off.delete();
                        new File(dir, name + ".state.run").delete();
                    }
                    int tries = deaf && !answered ? 1 : most;
                    File script = new File(dir, name + ".sh"), state = new File(dir, name + ".state"), ran = new File(dir, name + ".state.ran"), err = new File(dir, name + ".state.err");
                    String no = "", got = "";
                    WHY.remove(name);
                    try {
                        FileOutputStream o = new FileOutputStream(script);
                        o.write(("STATE=" + state.getPath() + "\nid -u > $STATE.ran\nchmod 644 $STATE.ran\n(\n" + body + "\n) 2> $STATE.err\nchmod 644 $STATE $STATE.err\n").getBytes("UTF-8"));
                        o.close();
                        script.setReadable(true, false);
                        String cmd = "sh " + script.getPath();
                        ran.delete();
                        err.delete();
                        if (cmd.length() > 91) {
                            WHY.put(name, "the script's path is too long");
                            Journal.warn(name + ": the script's path is too long for the unit's helper: " + cmd);
                            return null;
                        }
                        for (int attempt = 1; attempt <= tries; attempt++) {
                            if (parked && Car.moving()) return MOVING;
                            if (!parked || attempt == 1) state.delete();
                            no = hand(cmd);
                            if (done == null) Thread.sleep(waitMs);
                            else {
                                // somebody is looking at the screen: go on as soon as the answer is there
                                for (long at = 0; at < waitMs && !right(read(state), want, parked); at += 200L) Thread.sleep(200L);
                            }
                            got = read(state);
                            if (!got.isEmpty()) answered = true;
                            if (right(got, want, parked)) {
                                String user = read(ran);
                                if (!user.isEmpty()) helper = as(user);
                                keepErr(name, err);
                                Journal.debug(name + ": " + got + " (" + why + ", try " + attempt + ")");
                                return got;
                            }
                            // nothing ran at all: ask right away whether there is anybody
                            if (helper.isEmpty() && no.isEmpty() && read(ran).isEmpty()) probe();
                            if (attempt < tries) Thread.sleep(2000L * attempt);
                        }
                        // if the helper wakes up after all, it finds that nobody waits any more
                        if (parked && !off.createNewFile()) Journal.debug(name + ": was off already");
                        if (!answered && !RadioKind.same(app)) deaf = true;
                        String wrong = reason(read(ran), keepErr(name, err), got, no);
                        WHY.put(name, wrong);
                        Journal.warn(name + ": not confirmed after " + tries + (tries == 1 ? " try (" : " tries (") + why + "): " + wrong);
                    } catch (Exception e) {
                        WHY.put(name, e.getClass().getSimpleName());
                        Journal.warn(name + ": " + e.getClass().getSimpleName());
                    }
                }
                return null;
            }
        });
    }

    /** what the last job of each name complained about, in plain words */
    private static final java.util.concurrent.ConcurrentHashMap<String, String> ERR = new java.util.concurrent.ConcurrentHashMap<String, String>();

    /** Reads it once, and the file is gone. */
    private static String keepErr(String name, File err) {
        String s = HelperSays.plain(read(err));
        ERR.put(name, s);
        // one that cannot be deleted (root made it) is at least emptied by the next job
        if (!err.delete() && err.exists()) Journal.debug(name + ": its notes are still there");
        return s;
    }

    /** It has begun, or is already through. */
    private static boolean right(String got, String want, boolean parked) {
        return got.startsWith(want) || parked && got.startsWith("done");
    }

    /** What the commands of the last job of this name complained about, or "". */
    static String complaint(String name) {
        String s = ERR.get(name);
        return s == null ? "" : s;
    }

    /** What a script that is still running has said so far. */
    static String said(Context c, String name) {
        return read(new File(path(c, name + ".state")));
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
