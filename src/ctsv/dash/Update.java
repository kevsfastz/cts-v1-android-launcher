package ctsv.dash;

import android.app.PendingIntent;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.SharedPreferences;
import android.content.pm.PackageInfo;
import android.content.pm.PackageInstaller;
import android.content.pm.PackageManager;
import android.os.Handler;
import android.os.Looper;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.OutputStream;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * Looks once a day whether the project's GitHub page has a newer version, by reading its CHANGELOG.md. It only tells;
 * the driver decides (UpdateCard). Nothing is sent, and nothing is installed that was not asked for, that is signed with
 * another key than this app, or while the car moves.
 */
final class Update {
    private Update() {
    }

    private static final String RAW = "https://raw.githubusercontent.com/" + Config.REPO + "/";
    private static final long DAY = 24 * 3600 * 1000L;
    private static final Handler H = new Handler(Looper.getMainLooper());

    /** the versions after this one, the newest first; empty = none is known */
    static List<News.Part> news = new ArrayList<News.Part>();
    /** what the settings page says next to the version */
    static String said = "";
    static boolean checking, installing;
    /** counts up when the driver changes what he wants to hear about: an answer that is older than that does not count */
    private static int look;

    static boolean on() {
        return Config.UPDATES.equals("yes") && Config.REPO.length() > 0;
    }

    static String have(Context c) {
        try {
            return c.getPackageManager().getPackageInfo(c.getPackageName(), 0).versionName;
        } catch (PackageManager.NameNotFoundException e) {
            return "";
        }
    }

    /** Asked: the button in the settings. Otherwise once a day. then runs on the main thread. */
    static void check(final Context c, boolean asked, final Runnable then) {
        if (!on() || checking || installing) return;
        final SharedPreferences sp = Prefs.of(c);
        long now = System.currentTimeMillis(), last = sp.getLong("updateLooked", 0);
        if (!asked && now >= last && now - last < DAY) return;
        checking = true;
        said = "Looking";
        final String have = have(c);
        final int mine = ++look;
        final boolean beta = beta(c);
        new Thread("update check") {
            @Override
            public void run() {
                List<News.Part> found = null;
                String wrong = null;
                try {
                    found = News.since(Download.text(RAW + "main/CHANGELOG.md", 300000), have);
                    if (beta) {
                        // the branch for the testers; when it is older than what everybody gets, or gone, that one counts
                        try {
                            List<News.Part> b = News.since(Download.text(RAW + "beta/CHANGELOG.md", 300000), have);
                            if (!b.isEmpty() && (found.isEmpty() || News.later(b.get(0).version, found.get(0).version))) found = b;
                        } catch (java.io.IOException e) {
                            Journal.debug("update: no beta, " + e.getMessage());
                        }
                    }
                } catch (Exception e) {
                    wrong = String.valueOf(e);
                }
                final List<News.Part> f = found;
                final String w = wrong;
                H.post(new Runnable() {
                    @Override
                    public void run() {
                        if (mine != look) return;
                        checking = false;
                        if (f != null) {
                            news = f;
                            sp.edit().putLong("updateLooked", System.currentTimeMillis()).apply();
                        }
                        said = f == null ? Today.known() ? "No internet" : "The clock is wrong" : f.isEmpty() ? "Up to date" : f.get(0).version + " is out";
                        Journal.note("update: " + (f == null ? "not looked, " + w : said));
                        then.run();
                    }
                });
            }
        }.start();
    }

    /** The driver has not put this version off. */
    static boolean wanted(Context c) {
        if (!on() || news.isEmpty()) return false;
        SharedPreferences sp = Prefs.of(c);
        String v = news.get(0).version;
        if (v.equals(sp.getString("updateSkip", ""))) return false;
        long later = sp.getLong("updateLater", 0), now = System.currentTimeMillis();
        return now >= later || later - now > 3 * DAY;
    }

    static boolean beta(Context c) {
        return Prefs.of(c).getBoolean("updateBeta", false);
    }

    static void beta(Context c, boolean on) {
        Prefs.of(c).edit().putBoolean("updateBeta", on).remove("updateLooked").apply();
        news = new ArrayList<News.Part>();
        said = "";
        look++;
        checking = false;
    }

    static void later(Context c) {
        Prefs.of(c).edit().putLong("updateLater", System.currentTimeMillis() + 2 * DAY).apply();
    }

    static void skip(Context c, String version) {
        Prefs.of(c).edit().putString("updateSkip", version).apply();
    }

    interface Host {
        /** percent below 0: only words */
        void at(String words, int percent);

        void failed(String words);
    }

    private static final String ITSELF = "Installing. The launcher starts again by itself.";

    /** v: the version the driver was shown, not whatever has been found since. */
    static void install(final Context c, final String v, final Host host) {
        if (installing) return;
        installing = true;
        final File apk = new File(CarLook.home, "update.apk");
        final String url = "https://github.com/" + Config.REPO + "/releases/download/v" + v + "/cts-v1-launcher-" + v + ".apk";
        new Thread("update") {
            @Override
            public void run() {
                try {
                    Download.file(url, apk, null, 150000000L, new Download.Progress() {
                        @Override
                        public void at(int p) {
                            tell(host, "Downloading", p);
                        }
                    });
                    String no = strange(c, apk, v, true);
                    if (no != null) {
                        fail(host, no, null);
                        return;
                    }
                } catch (Download.NoRoom e) {
                    fail(host, "Not enough room on the radio. Delete something and try again.", e);
                    return;
                } catch (Exception e) {
                    fail(host, "The download didn't work. " + Same.noNet(), e);
                    return;
                }
                if (Car.moving()) {
                    fail(host, Same.PARKED, null);
                    return;
                }
                // Android's question covers all of this: what he has to know stands here before it comes
                tell(host, RootJob.answers() ? ITSELF : "This can take half a minute. If Android asks, allow it." + (AfterUpdate.comes(c) ? "" : " Then press Home."), -1);
                keepThis(c);
                byRoot(c, apk, v, host);
            }
        }.start();
    }

    /** What speaks against this file, or null. */
    private static String strange(Context c, File apk, String version, boolean newer) throws Exception {
        PackageManager pm = c.getPackageManager();
        PackageInfo i = pm.getPackageArchiveInfo(apk.getPath(), PackageManager.GET_SIGNATURES);
        PackageInfo me = pm.getPackageInfo(c.getPackageName(), PackageManager.GET_SIGNATURES);
        if (i == null || !me.packageName.equals(i.packageName) || !version.equals(i.versionName)) return "That was not the right file. Try again later.";
        if (i.signatures == null || !Arrays.equals(i.signatures, me.signatures)) return "You built this version yourself, so it can't update by itself.";
        if (newer ? i.versionCode <= me.versionCode : i.versionCode >= me.versionCode) return "That was not the right file. Try again later.";
        return null;
    }

    private static File before() {
        return new File(CarLook.home, "previous.apk");
    }

    /** this version while the next one is being put on */
    private static File leaving() {
        return new File(CarLook.home, "leaving.apk");
    }

    /** the version that was here when he tapped Update, until the launcher has started again */
    private static final String LEFT = "leavingVersion";

    /** This version stays on the radio, so there is a way back. It only takes the older one's place when the update has worked: settle(). */
    private static void keepThis(Context c) {
        Prefs.of(c).edit().remove(LEFT).commit();
        try (FileInputStream in = new FileInputStream(c.getApplicationInfo().sourceDir); FileOutputStream o = new FileOutputStream(leaving())) {
            byte[] b = new byte[65536];
            for (int n; (n = in.read(b)) > 0; ) o.write(b, 0, n);
            o.getFD().sync();
        } catch (Exception e) {
            Journal.warn("update: this version could not be kept: " + e);
            leaving().delete();
            return;
        }
        Prefs.of(c).edit().putString(LEFT, have(c)).commit();
    }

    /** At the start: what an update has left behind. */
    static void settle(Context c) {
        new File(CarLook.home, "update.apk").delete();
        new File(CarLook.home, "update.apk.part").delete();
        new File(CarLook.home, "previous.apk.part").delete();
        String left = Prefs.of(c).getString(LEFT, "");
        if (left.isEmpty()) {
            leaving().delete();
            return;
        }
        if (News.later(have(c), left) && leaving().renameTo(before())) Prefs.of(c).edit().putString("previousVersion", left).remove(LEFT).commit();
        else {
            // the update did not come: the one from before stays what it was
            leaving().delete();
            Prefs.of(c).edit().remove(LEFT).commit();
        }
    }

    /** The version before this one, or "" when there is none to go back to. */
    static String previous(Context c) {
        String v = Prefs.of(c).getString("previousVersion", "");
        return before().exists() && News.later(have(c), v) ? v : "";
    }

    /**
     * Puts the version before this one over this one. The launcher is never taken off for it: where Android does not allow
     * the way back, everything stays as it is.
     */
    static void goBack(final Context c, final Host host) {
        final String v = previous(c);
        if (installing || v.isEmpty()) return;
        if (Car.moving()) {
            host.failed(Same.PARKED);
            return;
        }
        installing = true;
        host.at("Going back. The launcher starts again by itself.", -1);
        new Thread("go back") {
            @Override
            public void run() {
                try {
                    String no = strange(c, before(), v, false);
                    if (no != null) throw new Exception(no);
                } catch (Exception e) {
                    fail(host, "The copy of " + v + " on this radio is damaged. You still have " + have(c) + ".", e);
                    return;
                }
                RootJob.install(c, "goback", put(c, before(), "-r -d"), "to " + v, new RootJob.Done() {
                    @Override
                    public void on(String state) {
                        if (state == null) fail(host, "This radio can't do that. You still have " + have(c) + ".", null);
                        else if (state.equals(RootJob.MOVING)) fail(host, Same.PARKED, null);
                        else {
                            waitFor(c, "goback");
                            fail(host, "This radio doesn't allow going back. You still have " + have(c) + ".", new Exception(RootJob.said(c, "goback")));
                        }
                    }
                });
            }
        }.start();
    }

    /** The script that puts this file on. It goes straight from the launcher's own folder into Android, so nobody can swap it on the way. */
    private static String put(Context c, File apk, String how) {
        return "R=$(cat " + apk.getPath() + " | pm install " + how + " -S " + apk.length() + " 2>&1 | tail -n 1)\n"
                + "echo \"done $R\" > $STATE\n"
                + "case \"$R\" in Success*) am start -n " + c.getPackageName() + "/ctsv.dash.LauncherActivity >/dev/null 2>&1;; esac";
    }

    /** When it works, this app is gone before it can read the answer. */
    private static void waitFor(Context c, String job) {
        try {
            for (int s = 0; s < 180; s++) {
                Thread.sleep(1000);
                String said = RootJob.said(c, job);
                if (said.startsWith("done") && !said.contains("Success")) return;
            }
        } catch (InterruptedException e) {
            Journal.warn("update: " + e);
        }
    }

    /** The radio's own helper installs without another question. */
    private static void byRoot(final Context c, final File apk, final String v, final Host host) {
        RootJob.install(c, "update", put(c, apk, "-r"), "version " + v, new RootJob.Done() {
            @Override
            public void on(String state) {
                if (state == null) byAndroid(c, apk, host);
                else if (state.equals(RootJob.MOVING)) fail(host, Same.PARKED, null);
                else {
                    tell(host, ITSELF, -1);
                    waitFor(c, "update");
                    String said = RootJob.said(c, "update");
                    fail(host, said.startsWith("done") ? "The radio didn't install it. Try again, or tap Report." : "It took too long. Try again.", null);
                }
            }
        });
    }

    private static final long ANDROID_MS = 10 * 60000L;

    /** On another radio: Android asks the driver itself. */
    private static void byAndroid(final Context c, File apk, final Host host) {
        // nobody else can know this name, so only Android answers
        final String action = c.getPackageName() + ".INSTALL." + java.util.UUID.randomUUID();
        final Context app = c.getApplicationContext();
        final PackageInstaller pi = c.getPackageManager().getPackageInstaller();
        final int[] id = {-1};
        final BroadcastReceiver[] ear = new BroadcastReceiver[1];
        // once, whoever comes first: the answer, the time or an error
        final Runnable deaf = new Runnable() {
            @Override
            public void run() {
                if (ear[0] != null) app.unregisterReceiver(ear[0]);
                ear[0] = null;
            }
        };
        final Runnable late = new Runnable() {
            @Override
            public void run() {
                if (ear[0] == null) return;
                deaf.run();
                drop(pi, id[0]);
                fail(host, "Android has not answered. Try again.", null);
            }
        };
        try {
            id[0] = pi.createSession(new PackageInstaller.SessionParams(PackageInstaller.SessionParams.MODE_FULL_INSTALL));
            try (PackageInstaller.Session s = pi.openSession(id[0])) {
                try (OutputStream o = s.openWrite("launcher", 0, apk.length()); FileInputStream in = new FileInputStream(apk)) {
                    byte[] b = new byte[65536];
                    for (int n; (n = in.read(b)) > 0; ) o.write(b, 0, n);
                    s.fsync(o);
                }
                if (Car.moving()) {
                    drop(pi, id[0]);
                    fail(host, Same.PARKED, null);
                    return;
                }
                ear[0] = new BroadcastReceiver() {
                    @Override
                    public void onReceive(Context x, Intent i) {
                        int st = i.getIntExtra(PackageInstaller.EXTRA_STATUS, PackageInstaller.STATUS_FAILURE);
                        if (st == PackageInstaller.STATUS_PENDING_USER_ACTION) {
                            Intent ask = i.getParcelableExtra(Intent.EXTRA_INTENT);
                            if (ask != null) x.startActivity(ask.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
                            return;
                        }
                        H.removeCallbacks(late);
                        deaf.run();
                        if (st != PackageInstaller.STATUS_SUCCESS) fail(host, st == PackageInstaller.STATUS_FAILURE_ABORTED ? "Not installed."
                                : "The radio didn't install it. Try again, or tap Report.", null);
                    }
                };
                app.registerReceiver(ear[0], new IntentFilter(action));
                H.postDelayed(late, ANDROID_MS);
                tell(host, "Android asks you now. " + (AfterUpdate.comes(c) ? "The launcher starts again by itself." : "Allow it, then press Home."), -1);
                s.commit(PendingIntent.getBroadcast(c, id[0], new Intent(action).setPackage(c.getPackageName()), PendingIntent.FLAG_UPDATE_CURRENT).getIntentSender());
            }
        } catch (Exception e) {
            H.removeCallbacks(late);
            H.post(deaf);
            drop(pi, id[0]);
            fail(host, "The radio didn't install it. Try again, or tap Report.", e);
        }
    }

    private static void drop(PackageInstaller pi, int id) {
        try {
            if (id >= 0) pi.abandonSession(id);
        } catch (RuntimeException e) {
            Journal.debug("update: session " + id + " is gone already");
        }
    }

    private static void tell(final Host host, final String words, final int percent) {
        H.post(new Runnable() {
            @Override
            public void run() {
                host.at(words, percent);
            }
        });
    }

    private static void fail(final Host host, final String words, Exception e) {
        Journal.warn("update: " + words + (e == null ? "" : " " + e));
        H.post(new Runnable() {
            @Override
            public void run() {
                installing = false;
                host.failed(words);
            }
        });
    }
}
