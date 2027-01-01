package ctsv.dash;

import android.content.Intent;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;

import java.util.HashSet;
import java.util.Set;

/** The page that asks which app a button opens: from Settings, Options, and from the button itself while nobody knows it. */
final class AppPage {
    private final LauncherActivity a;
    final LauncherActivity.Page page;
    private final AppPicker picker;
    /** where he came from; now: he has tapped the button, so the app opens as soon as it is picked */
    private LauncherActivity.Page from;
    private boolean now;

    AppPage(LauncherActivity act) {
        a = act;
        page = a.page("Pick an app");
        picker = new AppPicker(a, new AppPicker.Host() {
            @Override
            public void back() {
                AppPage.this.back();
            }

            @Override
            public void picked(AppButton b) {
                // he has gone on to something else by now
                if (a.cur != page) return;
                back();
                if (now) a.openApp(b);
            }
        }, Spots.BAR);
        page.v.addView(picker, Ui.full());
    }

    /** From the settings: he picks, and is back there. */
    void open(AppButton b) {
        open(b, a.settings, false);
    }

    /** From the button: he picks, and it opens. */
    void ask(AppButton b, LauncherActivity.Page from) {
        open(b, from == page ? a.home : from, true);
    }

    private void open(AppButton b, LauncherActivity.Page from, boolean now) {
        this.from = from;
        this.now = now;
        picker.ask(b);
        page.pieces.clear();
        page.pieces.addAll(picker.pieces);
        a.loadApps(null);
        a.go(page);
    }

    void back() {
        a.go(from == null ? a.home : from);
    }

    void fill() {
        picker.fill();
    }

    /** Who can play music here: whoever offers its music to a car or a watch, calls itself a music app, or is a known one. Not on the main thread. */
    static Set<String> players(PackageManager pm) {
        Set<String> s = new HashSet<String>(java.util.Arrays.asList(MusicButton.order("", Config.MUSIC_APPS)));
        for (ResolveInfo r : pm.queryIntentServices(new Intent("android.media.browse.MediaBrowserService"), 0)) if (r.serviceInfo != null) s.add(r.serviceInfo.packageName);
        for (ResolveInfo r : pm.queryIntentActivities(new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_APP_MUSIC), 0)) s.add(r.activityInfo.packageName);
        // Google's search app has podcasts in it, but nobody means that one
        s.remove("com.google.android.googlequicksearchbox");
        return s;
    }

    /** For a report. Not on the main thread: it reads the names of the apps. */
    static String report(android.content.Context c) {
        java.util.Map<String, String> here = new java.util.TreeMap<String, String>();
        PackageManager pm = c.getPackageManager();
        for (ResolveInfo r : pm.queryIntentActivities(new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER), 0))
            here.put(new android.content.ComponentName(r.activityInfo.packageName, r.activityInfo.name).flattenToString(), String.valueOf(r.loadLabel(pm)));
        String[] opens = new String[AppButton.ASKS.length];
        for (int i = 0; i < opens.length; i++) opens[i] = AppButton.ASKS[i].opens(Prefs.of(c).getString(AppButton.ASKS[i].key, ""), here, ZLink.here(c));
        return AppButton.report(opens);
    }
}
