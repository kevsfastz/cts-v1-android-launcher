package ctsv.dash;

import android.app.ActivityManager;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;
import android.media.AudioManager;
import android.media.AudioPlaybackConfiguration;
import android.net.Uri;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.os.PowerManager;
import android.os.SystemClock;
import android.provider.Settings;

import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;

/**
 * Keeps the music going while the driver is on another page. With the radio's helper every player gets Android's permission to run in the
 * background, once, and nobody hears about it. Without the helper it watches: when the music ends right after going home, the driver
 * gets one card with the way to Android's own switch for it. What was seen goes into a problem report. The thinking is in MusicStays.
 * Main thread only.
 */
final class MusicGuard {
    private MusicGuard() {
    }

    interface Card {
        void show(String pkg, String name);
    }

    static Card card;
    private static final Handler h = new Handler(Looper.getMainLooper());
    private static Context app;
    private static NowPlaying np;
    /** players that were seen playing since the start */
    private static final Set<String> met = new HashSet<String>();
    private static MusicStays.Trip trip;
    /** Android has shown the player of this trip: otherwise it is only the app he came from */
    private static boolean seen;
    /** the app the launcher opened last: whose music it is when the launcher may not see players */
    private static String opened = "";
    private static String notification = "";
    /** its player went away in the middle of the music while another app was in front: nobody saw it, so he hears of it when he is home */
    private static String lost = "";
    /** this trip is about such a one: whether it is really quiet is looked at like every other time */
    private static boolean before;
    /** asking: the helper is at it. again: somebody new came up meanwhile */
    private static boolean asking, again;

    /** A few seconds after every start. */
    static void start(Context c, NowPlaying playing) {
        app = c.getApplicationContext();
        np = playing;
        app.registerReceiver(fm, new IntentFilter("xy.android.radio.isplay"));
        allow();
        started();
        // the key went off before he was told
        if (card != null) for (String p : MusicStays.owed(Prefs.of(app))) card.show(p, name(p));
    }

    // ---------- the launcher itself was started again ----------

    private static final long YOUNG_MS = 8000L;
    /** there when a player was heard as the launcher was started: Android had closed it, and he came home */
    private static MusicStays.Memory first;
    private static long firstAt;

    /** The very first of a start, before anything is loaded. */
    static void arrives(Context c) {
        if (app != null || !young()) return;
        AudioManager am = (AudioManager) c.getSystemService(Context.AUDIO_SERVICE);
        first = am != null && am.isMusicActive() ? room(c) : null;
        firstAt = SystemClock.elapsedRealtime();
    }

    private static boolean young() {
        return SystemClock.elapsedRealtime() - android.os.Process.getStartElapsedRealtime() < YOUNG_MS;
    }

    /** What is free right now. */
    private static MusicStays.Memory room(Context c) {
        ActivityManager.MemoryInfo m = memory(c);
        return new MusicStays.Memory(m.availMem >> 20, m.totalMem >> 20, m.threshold >> 20, m.lowMemory, young());
    }

    /** The watch for this way home as well. Which one it was is not known when it is gone by now: then it is only written down. */
    private static void started() {
        MusicStays.Memory m = first;
        first = null;
        if (m == null || trip != null || HeadUnit.reversing() || CarLink.parked) return;
        String p = np == null ? null : np.playingApp();
        if (p == null && seesPlayers() && sound()) return;
        notification = "";
        before = false;
        seen = p != null;
        trip = new MusicStays.Trip(p != null ? p : "", firstAt, m);
        h.postDelayed(look, MusicStays.LOOK_MS);
    }

    /** Right before the card comes: is it still so? With the permission, or without the app, there is nothing to tell. */
    static boolean stillOwed(String pkg) {
        if (!MusicStays.owed(Prefs.of(app)).contains(pkg)) return false;
        if (info(pkg) != null && (MusicStays.why(Prefs.of(app), pkg) == MusicStays.MEMORY || !Boolean.TRUE.equals(free(pkg)))) return true;
        MusicStays.told(Prefs.of(app), pkg);
        return false;
    }

    static void told(String pkg) {
        MusicStays.told(Prefs.of(app), pkg);
    }

    private static ApplicationInfo info(String pkg) {
        // in the first seconds of a start nothing here has begun yet, but an app can be opened already
        if (app == null) return null;
        try {
            return app.getPackageManager().getApplicationInfo(pkg, 0);
        } catch (PackageManager.NameNotFoundException e) {
            return null;
        }
    }

    private static boolean film(String pkg) {
        ApplicationInfo i = info(pkg);
        return i != null && i.category == ApplicationInfo.CATEGORY_VIDEO;
    }

    private static boolean system(String pkg) {
        ApplicationInfo i = info(pkg);
        return i == null || (i.flags & ApplicationInfo.FLAG_SYSTEM) != 0;
    }

    /** A player came up. One nobody knew gets the same as the others. */
    static void met(String pkg) {
        // a film, or what belongs to the radio, gets no right to go on in the background
        if (app == null || met.contains(pkg) || !MusicStays.shouldPlay(pkg, players(), true, film(pkg), system(pkg))) return;
        if (met.add(pkg) && !MusicStays.players(players(), new HashSet<String>()).contains(pkg)) allow();
    }

    private static Map<String, Long> there() {
        Map<String, Long> m = new TreeMap<String, Long>();
        PackageManager pm = app.getPackageManager();
        for (String p : MusicStays.players(players(), met)) {
            try {
                PackageInfo i = pm.getPackageInfo(p, 0);
                // what belongs to the radio itself is not closed, and is none of ours
                if ((i.applicationInfo.flags & ApplicationInfo.FLAG_SYSTEM) == 0 && !p.equals(app.getPackageName())) m.put(p, i.firstInstallTime);
            } catch (PackageManager.NameNotFoundException e) {
                continue;
            }
        }
        return m;
    }

    /** Does Android let it run in the background? null = it doesn't say. */
    private static Boolean free(String pkg) {
        try {
            return ((PowerManager) app.getSystemService(Context.POWER_SERVICE)).isIgnoringBatteryOptimizations(pkg);
        } catch (RuntimeException e) {
            return null;
        }
    }

    private static void allow() {
        if (asking) {
            again = true;
            return;
        }
        again = false;
        final Map<String, Long> there = there();
        Set<String> free = new HashSet<String>();
        for (String p : there.keySet()) if (Boolean.TRUE.equals(free(p))) free.add(p);
        final List<String> need = MusicStays.need(Prefs.of(app), there, free, Build.DISPLAY);
        if (need.isEmpty()) return;
        asking = true;
        RootJob.run(app, "music", MusicStays.script(need), "kept " + need.size(), "players may run in the background", 5000L, 2, new RootJob.Done() {
            @Override
            public void on(final String state) {
                h.post(new Runnable() {
                    @Override
                    public void run() {
                        asking = false;
                        if (state != null) {
                            MusicStays.given(Prefs.of(app), need, there, Build.DISPLAY);
                            Journal.note("setup: " + need.size() + " music apps may run in the background now");
                        }
                        if (again) allow();
                    }
                });
            }
        });
    }

    /** The players of the settings file, and the app he has picked for the Music button. One for films, or the one for CarPlay, gets nothing for that. */
    private static String players() {
        String own = app == null ? "" : MusicButton.app(Prefs.of(app).getString(MusicButton.KEY, ""));
        return own.isEmpty() || own.equals(ZLink.PKG) || film(own) || MusicStays.isFilm(own) ? Config.MUSIC_APPS : Config.MUSIC_APPS + " " + own;
    }

    /** Another app was picked for the Music button. */
    static void picked() {
        if (app != null) allow();
    }

    // ---------- going home ----------

    /** The launcher opens an app, or the driver touches the player: whatever happens to the music now, he has done it. */
    static void touched(String pkg) {
        // a map or the like doesn't stop the music: the one that played is watched on, as long as Android shows it
        if (pkg == null || trip == null || !seen || pkg.equals(trip.pkg) || MusicStays.shouldPlay(pkg, players(), true, film(pkg), false) && sounds(pkg)) end();
        if (pkg != null) opened = pkg;
    }

    // ---------- the radio's own list of who makes the sound ----------

    /**
     * These radios keep a list of the apps that asked for the sound. When the next one asks, every app on it is force-stopped, where
     * Android would only have it pause (NewkeypadMonitor.xy_kill_media_app in the radio's own code, read on 12/28/2026). An app gets off that
     * list with the message Android's own AudioManager sends there whenever an app gives the sound back. So before somebody else gets the
     * sound the players are taken off it: they pause then, and go on where they were. Only the players: the radio's own FM app does not
     * hear when it loses the sound and has to stay on it. No other radio listens to this message.
     * next: who gets the sound now, null = the launcher itself.
     */
    static void spare(String next) {
        if (app != null) for (String p : there().keySet()) if (!p.equals(next)) off(p);
    }

    private static void off(String pkg) {
        app.sendBroadcast(new Intent("xy.release.mediaappres").putExtra("pkgname", pkg));
    }

    /** The launcher has just asked for the sound itself. It comes off that list right away, or the next one to ask has the launcher stopped. */
    static void asked() {
        if (app != null) off(app.getPackageName());
    }

    /** Is this a radio with such a list? Its maker's code writes this number at every start. Then a short sound is played without asking: asking would end the radio's FM app too. */
    static boolean stopsOthers(Context c) {
        return Settings.Global.getInt(c.getContentResolver(), "xy_thirdapp_config_maxnum", 0) > 0;
    }

    /** The launcher opens this app: does it take the sound for itself? A map does not. */
    static void opens(String pkg) {
        if (app == null || pkg == null || !(LauncherActivity.unitPlays(pkg) || sounds(pkg) || film(pkg) || MusicStays.isFilm(pkg))) return;
        waits = pkg.equals(FM) && np != null ? np.playingApp() : null;
        spare(pkg);
    }

    // ---------- the music goes on when the radio is closed ----------

    private static final String FM = "com.android.fmradio";
    /** who played when the FM radio was opened from here */
    private static String waits;

    /** The FM app says when it begins and when it ends. Back closes it; with Home it plays on, and then nothing happens here. */
    private static final BroadcastReceiver fm = new BroadcastReceiver() {
        @Override
        public void onReceive(Context c, Intent i) {
            h.removeCallbacks(goOn);
            if (i.getIntExtra("isplay", 1) == 0) h.postDelayed(goOn, 1200L);
        }
    };

    private static final Runnable goOn = new Runnable() {
        @Override
        public void run() {
            String p = waits;
            waits = null;
            if (p == null || CarLink.parked || HeadUnit.reversing() || sound() || talks() || np.playerOf(p) != MusicStays.SILENT) return;
            Journal.debug("music: the radio was closed, " + p + " goes on");
            np.play(p);
        }
    };

    /** Has it to do with sound at all? */
    private static boolean sounds(String pkg) {
        ApplicationInfo i = info(pkg);
        return met.contains(pkg) || MusicStays.players(players(), new HashSet<String>()).contains(pkg) || i != null && (i.category == ApplicationInfo.CATEGORY_AUDIO || i.category == ApplicationInfo.CATEGORY_GAME);
    }

    /** The player went away while it played. What happens in front of the launcher is up to the watch after going home. */
    static void vanished(String pkg) {
        if (app != null && !CarLink.parked && LauncherActivity.now != null && !LauncherActivity.now.started) lost = pkg;
    }

    /** The key goes off: then the radio ends its apps itself. */
    static void keyOff() {
        lost = "";
    }

    /** The launcher comes to the front from another app. */
    static void home() {
        String gone = lost;
        lost = "";
        if (app == null || HeadUnit.reversing() || CarLink.parked) return;
        MusicStays.Memory room = room(app);
        end();
        boolean sound = sound();
        String p = np == null ? null : np.playingApp();
        before = p == null && !gone.isEmpty() && np != null && np.playerOf(gone) == MusicStays.GONE;
        if (p == null && !before && (seesPlayers() || !sound)) return;
        notification = "";
        trip = new MusicStays.Trip(p != null ? p : before ? gone : opened, SystemClock.elapsedRealtime(), room);
        seen = p != null || before;
        h.postDelayed(look, MusicStays.LOOK_MS);
    }

    private static void end() {
        trip = null;
        h.removeCallbacks(look);
    }

    private static boolean sound() {
        AudioManager am = (AudioManager) app.getSystemService(Context.AUDIO_SERVICE);
        return am != null && am.isMusicActive();
    }

    private static boolean talks() {
        AudioManager am = (AudioManager) app.getSystemService(Context.AUDIO_SERVICE);
        if (am == null) return false;
        List<AudioPlaybackConfiguration> l = am.getActivePlaybackConfigurations();
        int[] usages = new int[l.size()];
        for (int i = 0; i < usages.length; i++) usages[i] = l.get(i).getAudioAttributes().getUsage();
        return MusicStays.talks(am.getMode(), usages);
    }

    private static boolean seesPlayers() {
        return np != null && np.sees();
    }

    private static final Runnable look = new Runnable() {
        @Override
        public void run() {
            final MusicStays.Trip t = trip;
            if (t == null) return;
            // the radio itself makes it quiet then, or a call does
            if (CarLink.parked || HeadUnit.reversing() || talks()) {
                end();
                return;
            }
            // another one plays now: that is why this one is quiet
            String other = np == null ? null : np.playingApp();
            if (other != null && !other.equals(t.pkg)) {
                end();
                return;
            }
            long now = SystemClock.elapsedRealtime();
            int became = t.look(!seesPlayers() ? MusicStays.CANT_TELL : np.playerOf(t.pkg), sound(), now);
            if (became < 0) {
                h.postDelayed(this, t.pause(now));
                return;
            }
            end();
            became(t, became, before ? -1 : now);
        }
    };

    private static void became(MusicStays.Trip t, int became, long now) {
        Boolean free = free(t.pkg);
        String s = MusicStays.note(t, became, now, free, memory(app).availMem >> 20, notification);
        if (became == MusicStays.GOES_ON) {
            Journal.debug("music: " + s);
            return;
        }
        Journal.note("launcher: music, " + s);
        final String pkg = t.pkg;
        if (MusicStays.shouldPlay(pkg, players(), seen, film(pkg), system(pkg)) && MusicStays.tell(Prefs.of(app), t, became, free)) {
            soon.add(pkg);
            // the helper may know more; where there is none nobody waits for it
            h.postDelayed(new Runnable() {
                @Override
                public void run() {
                    say(pkg);
                }
            }, became == MusicStays.CLOSED ? 6000L : 0L);
        }
        // one that was gone before he came home: somewhere in the last ten minutes
        if (became == MusicStays.CLOSED) why(pkg, now < 0 ? 600000L : t.age(now) + 3000L);
    }

    private static final Set<String> soon = new HashSet<String>();

    /** The card, once. */
    private static void say(String pkg) {
        if (soon.remove(pkg) && card != null) card.show(pkg, name(pkg));
    }

    /** What Android wrote down about its end: only somebody with the helper's rights may read that. */
    private static void why(final String pkg, long ms) {
        if (!MusicStays.isName(pkg)) return;
        String since = new java.text.SimpleDateFormat("MM-dd HH:mm:ss.SSS", java.util.Locale.US).format(new java.util.Date(System.currentTimeMillis() - ms));
        RootJob.run(app, "musicwhy", MusicStays.ask(pkg, since), "why", "music ended", 4000L, 1, new RootJob.Done() {
            @Override
            public void on(final String state) {
                if (state != null) Journal.note("launcher: music, Android says about its end: " + MusicStays.event(state.substring(3)) + (MusicStays.outOfMemory(state) ? ", and then it was out of memory" : ""));
                h.post(new Runnable() {
                    @Override
                    public void run() {
                        if (MusicStays.outOfMemory(state)) MusicStays.known(Prefs.of(app), pkg);
                        say(pkg);
                    }
                });
            }
        });
    }

    /** A notification of a player went away, and what Android says about it. */
    static void notificationGone(String pkg, int reason) {
        if (trip != null && trip.pkg.equals(pkg)) notification = MusicStays.away(reason);
    }

    private static String name(String pkg) {
        try {
            PackageManager pm = app.getPackageManager();
            return String.valueOf(pm.getApplicationLabel(pm.getApplicationInfo(pkg, 0)));
        } catch (PackageManager.NameNotFoundException e) {
            return "The music app";
        }
    }

    /** Android's own list of the apps it saves battery with; where a radio has none, the page of the app itself. */
    static void openSettings(Context c, String pkg) {
        Intent list = new Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS), page = new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:" + pkg));
        for (Intent i : new Intent[]{list, page}) {
            try {
                c.startActivity(i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
                return;
            } catch (RuntimeException e) {
                Journal.debug("music: no such page, " + e.getClass().getSimpleName());
            }
        }
    }

    // ---------- for a report ----------

    static ActivityManager.MemoryInfo memory(Context c) {
        ActivityManager.MemoryInfo m = new ActivityManager.MemoryInfo();
        ActivityManager am = (ActivityManager) c.getSystemService(Context.ACTIVITY_SERVICE);
        if (am != null) am.getMemoryInfo(m);
        return m;
    }

    /** 1 GB or so. Android itself says it only of the smallest. */
    static boolean littleMemory(Context c) {
        ActivityManager am = (ActivityManager) c.getSystemService(Context.ACTIVITY_SERVICE);
        return am != null && am.isLowRamDevice() || memory(c).totalMem < 1400L << 20;
    }

    /** Memory, and what became of the music. */
    static String report(Context c) {
        ActivityManager am = (ActivityManager) c.getSystemService(Context.ACTIVITY_SERVICE);
        ActivityManager.MemoryInfo m = memory(c);
        StringBuilder b = new StringBuilder("  memory ").append(m.totalMem >> 20).append(" MB, ").append(m.availMem >> 20).append(" free, Android closes apps under ").append(m.threshold >> 20)
                .append(am != null && am.isLowRamDevice() ? ", a radio with little memory" : "").append(m.lowMemory ? ", low right now" : "").append('\n');
        android.os.Debug.MemoryInfo me = new android.os.Debug.MemoryInfo();
        android.os.Debug.getMemoryInfo(me);
        b.append("  the launcher itself ").append(me.getTotalPss() >> 10).append(" MB\n");
        if (app != null) for (String p : there().keySet()) b.append("Music: ").append(p).append(Boolean.TRUE.equals(free(p)) ? " may" : " may not").append(" run in the background\n");
        if (np != null && !np.sees()) b.append("Music: the launcher may not see players\n");
        for (String s : MusicStays.seen()) b.append("Music: ").append(s).append('\n');
        return b.toString();
    }
}
