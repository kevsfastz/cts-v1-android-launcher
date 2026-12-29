package ctsv.dash;

import android.content.Intent;
import android.net.Uri;
import android.os.Build;
import android.os.SystemClock;
import android.provider.Settings;

/** What PhoneCar needs the launcher's screen for: the light show's page, and a place in the map app. */
final class PhoneHost implements PhoneCar.Host {
    private static final long FRONT_MS = 5000L, LOOK_MS = 100L;

    private final LauncherActivity a;

    PhoneHost(LauncherActivity a) {
        this.a = a;
    }

    @Override
    public boolean ready() {
        return a.built && !a.booting && a.startup == null;
    }

    @Override
    public String urgent() {
        return HeadUnit.reversing() ? "Not while the car is in reverse" : a.stopOwed() ? "The car has a warning on the radio" : null;
    }

    @Override
    public String front(boolean app) {
        // another page would end the job, and the launcher starts again when the update is on
        if (Update.installing || a.jobOn()) return PhoneCar.JOB;
        // with the map in the page another app can be in front of both: only what can be seen counts
        return app && Front.behind(Build.VERSION.SDK_INT, a.started) && !Settings.canDrawOverlays(a) ? PhoneCar.BEHIND : null;
    }

    @Override
    public String map(String name, String address, String link) {
        if (!ready()) return "The radio is still starting";
        // the driver's own choice of map (Settings, Options); the other one stands in when it is not on the radio
        boolean waze = Prefs.of(a).getInt(MapButton.KEY, 0) == 1;
        String[] apps = waze ? new String[]{MapPlace.WAZE, MapPlace.GOOGLE} : new String[]{MapPlace.GOOGLE, MapPlace.WAZE};
        for (String app : apps) {
            String uri = MapPlace.uri(app, name, address, link);
            if (uri == null || a.getPackageManager().getLaunchIntentForPackage(app) == null) continue;
            try {
                a.startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(uri)).setPackage(app).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
                return null;
            } catch (RuntimeException e) {
                // without the place: it is nobody's business in a log
                Journal.warn("phone: " + app + " did not take the place: " + e.getClass().getSimpleName());
            }
        }
        return "There is no map app on the radio";
    }

    @Override
    public String showNot() {
        return a.show == null ? "The radio is still starting" : a.show.not();
    }

    @Override
    public void showStart(final PhoneCar.Done d) {
        if (!ready()) {
            d.on("The radio is still starting");
            return;
        }
        // the show has a page, and a page has to be in front: a player may be there now
        if (!a.resumed) {
            try {
                a.startActivity(new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME).setPackage(a.getPackageName()).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
            } catch (RuntimeException e) {
                Journal.warn("phone: the launcher could not come to the front: " + e);
            }
        }
        final long since = SystemClock.elapsedRealtime();
        a.h.post(new Runnable() {
            @Override
            public void run() {
                // stopped meanwhile, the phone is gone, or this screen is not the launcher's any more
                if (!d.wanted()) return;
                if (a.resumed) {
                    // what was true when it was asked for has to be true now
                    String no = PhoneCar.not(PhoneCar.SHOW);
                    d.on(no != null ? no : a.show.fromPhone());
                }
                else if (SystemClock.elapsedRealtime() - since > FRONT_MS) d.on("The launcher did not come to the front on the radio");
                else a.h.postDelayed(this, LOOK_MS);
            }
        });
    }

    @Override
    public void showEnd(String why) {
        if (a.show != null) a.show.end(why);
    }

    @Override
    public long showing() {
        return a.show == null ? -1 : a.show.runs();
    }

    @Override
    public String showOver() {
        return a.show == null ? "" : a.show.over;
    }
}
