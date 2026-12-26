package ctsv.notify;

import android.Manifest;
import android.app.AlarmManager;
import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.graphics.drawable.Icon;
import android.location.Address;
import android.location.Geocoder;
import android.location.Location;
import android.location.LocationManager;
import android.location.LocationRequest;
import android.net.Uri;
import android.os.PowerManager;
import android.os.SystemClock;
import android.service.notification.StatusBarNotification;
import android.text.format.DateFormat;
import android.util.Log;

import org.json.JSONObject;

import java.util.Locale;

/** What Radio needs of the phone: its storage, its place, its notifications, and that it stays awake at the end of a drive. */
final class Body implements Radio.Phone {
    private static final String LEFT = "left", SHOW = "lights";
    private static final int LEFT_ID = 1, SHOW_ID = 2;
    private static final long FIND_MS = 25000L;
    /** this one is as exact as a parked car needs it */
    private static final float GOOD_M = 50f;

    private final Context c;
    private final SharedPreferences kept;
    private final PowerManager.WakeLock awake;

    private Body(Context c) {
        this.c = c;
        kept = c.getSharedPreferences("car", Context.MODE_PRIVATE);
        awake = ((PowerManager) c.getSystemService(Context.POWER_SERVICE)).newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "ctsv:drive");
        awake.setReferenceCounted(false);
        NotificationManager n = c.getSystemService(NotificationManager.class);
        NotificationChannel left = new NotificationChannel(LEFT, "Left open", NotificationManager.IMPORTANCE_HIGH);
        left.setDescription("A door or the trunk was open when the car switched off");
        n.createNotificationChannel(left);
        // silent, but not among the silent ones: Stop has to be there without unfolding anything
        NotificationChannel show = new NotificationChannel(SHOW, "Light show", NotificationManager.IMPORTANCE_DEFAULT);
        show.setSound(null, null);
        show.enableVibration(false);
        show.setDescription("Stop, while the lights play along");
        n.createNotificationChannel(show);
    }

    private static Body one;

    /** Main thread, from whatever of the app comes up first. */
    static void start(Context context) {
        Words.hours24 = DateFormat.is24HourFormat(context);
        if (one == null) {
            one = new Body(context.getApplicationContext());
            Radio.start(one);
            // from before this app was stopped: nobody knows yet whether the lights still play. When they do, it comes back with the radio
            one.tellShow(false);
        }
        // not allowed any more: then it is not kept either
        if (!mayLocate(context) && !Double.isNaN(Radio.lat)) Radio.forgetSpot();
    }

    @Override
    public boolean paired() {
        return Pairing.done(c);
    }

    @Override
    public long clock() {
        return System.currentTimeMillis();
    }

    @Override
    public void keep(String name, String text) {
        SharedPreferences.Editor e = kept.edit();
        (text == null ? e.remove(name) : e.putString(name, text)).apply();
    }

    @Override
    public String kept(String name) {
        return kept.getString(name, null);
    }

    @Override
    public void awake(long ms) {
        awake.acquire(ms);
    }

    @Override
    public void wake(long ms) {
        AlarmManager m = c.getSystemService(AlarmManager.class);
        PendingIntent p = PendingIntent.getBroadcast(c, 3, new Intent(c, Later.class), PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
        m.cancel(p);
        if (ms <= 0) return;
        long at = SystemClock.elapsedRealtime() + ms;
        try {
            // to the minute only for an app the owner lets run ("Keep it running" in Set up); for another one it comes a little later
            m.setExactAndAllowWhileIdle(AlarmManager.ELAPSED_REALTIME_WAKEUP, at, p);
        } catch (SecurityException e) {
            m.setAndAllowWhileIdle(AlarmManager.ELAPSED_REALTIME_WAKEUP, at, p);
        }
    }

    @Override
    public boolean send(JSONObject j) {
        Listener l = Listener.live;
        return l != null && l.server.toRadio(j.toString());
    }

    @Override
    public void hangUp() {
        Listener l = Listener.live;
        if (l != null) l.server.dropAll();
    }

    // ---------- where the phone is ----------

    static boolean mayLocate(Context c) {
        return c.checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED;
    }

    /** this app is on the screen: then "Allow all the time" is not needed */
    static boolean front;

    private boolean mayLocateNow() {
        return mayLocate(c) && (front || c.checkSelfPermission(Manifest.permission.ACCESS_BACKGROUND_LOCATION) == PackageManager.PERMISSION_GRANTED);
    }

    @Override
    public void whereAmI(final int stay) {
        if (!mayLocateNow()) {
            Radio.noSpot(stay);
            return;
        }
        final LocationManager m = c.getSystemService(LocationManager.class);
        try {
            String by = m.hasProvider(LocationManager.FUSED_PROVIDER) ? LocationManager.FUSED_PROVIDER : LocationManager.GPS_PROVIDER;
            LocationRequest r = new LocationRequest.Builder(0).setQuality(LocationRequest.QUALITY_HIGH_ACCURACY).setDurationMillis(FIND_MS).build();
            awake(FIND_MS + 5000L);
            m.getCurrentLocation(by, r, null, c.getMainExecutor(), l -> {
                try {
                    if (l == null || l.getAccuracy() > GOOD_M) l = better(l, newest(m));
                    // Radio decides whether it is good enough
                    if (l == null) Radio.noSpot(stay);
                    else Radio.spot(stay, l.getLatitude(), l.getLongitude(), l.hasAccuracy() ? l.getAccuracy() : Float.NaN, age(l));
                } catch (RuntimeException e) {
                    // taken away meanwhile
                    Radio.noSpot(stay);
                } finally {
                    if (awake.isHeld()) awake.release();
                }
            });
        } catch (RuntimeException e) {
            Log.w(Server.TAG, "location: " + e.getClass().getSimpleName());
            Radio.noSpot(stay);
        }
    }

    private static long age(Location l) {
        return (SystemClock.elapsedRealtimeNanos() - l.getElapsedRealtimeNanos()) / 1000000L;
    }

    /** The newest, not the most exact one: that may be of the road. */
    @SuppressWarnings("MissingPermission")
    private static Location newest(LocationManager m) {
        Location best = null;
        for (String p : m.getProviders(true)) {
            Location l = m.getLastKnownLocation(p);
            if (l != null && l.hasAccuracy() && (best == null || age(l) < age(best))) best = l;
        }
        return best;
    }

    /** now: what the phone just measured, not exact, or null. */
    private static Location better(Location now, Location last) {
        return now == null || last != null && age(last) < 15000L && last.getAccuracy() < now.getAccuracy() ? last : now;
    }

    private static double askedLat = Double.NaN, askedLng = Double.NaN;

    /**
     * The street of the place, by the phone's own address lookup. That one goes online (on most phones to Google) with the place, so
     * it is only done when the owner looks at Home, and once for each place.
     */
    static void street(Context context) {
        final double la = Radio.lat, ln = Radio.lng;
        if (Double.isNaN(la) || !Radio.street.isEmpty() || la == askedLat && ln == askedLng || !mayLocate(context) || !Geocoder.isPresent()) return;
        askedLat = la;
        askedLng = ln;
        final Context c = context.getApplicationContext();
        new Geocoder(c, Locale.getDefault()).getFromLocation(la, ln, 1, new Geocoder.GeocodeListener() {
            @Override
            public void onGeocode(java.util.List<Address> l) {
                if (l.isEmpty() || l.get(0).getThoroughfare() == null) return;
                String number = l.get(0).getSubThoroughfare(), street = l.get(0).getThoroughfare();
                final String near = "Near " + (number == null ? "" : number + " ") + street;
                c.getMainExecutor().execute(() -> Radio.street(la, ln, near));
            }

            @Override
            public void onError(String why) {
                // its words are somebody else's, and may have the place in them
                Log.i(Server.TAG, "no street");
                // the next time Home is opened it is tried again
                c.getMainExecutor().execute(() -> askedLat = askedLng = Double.NaN);
            }
        });
    }

    /** Walking directions to the car in the phone's map app, or null when nobody knows where it is. */
    static Intent directions(Context c) {
        if (Double.isNaN(Radio.lat)) return null;
        String to = String.format(Locale.US, "%.6f,%.6f", Radio.lat, Radio.lng), maps = "com.google.android.apps.maps";
        Intent i = new Intent(Intent.ACTION_VIEW, Uri.parse("https://www.google.com/maps/dir/?api=1&destination=" + to + "&travelmode=walking"))
                .setPackage(maps).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        // without Google Maps any other map app shows the point
        return i.resolveActivity(c.getPackageManager()) != null ? i
                : new Intent(Intent.ACTION_VIEW, Uri.parse("geo:" + to + "?q=" + to + "(Car)")).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
    }

    // ---------- notifications ----------

    private Notification.Builder note(String channel, String title) {
        Intent home = new Intent(c, MainActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_SINGLE_TOP)
                .putExtra(MainActivity.PAGE, channel.equals(SHOW) ? MainActivity.LIGHTS : MainActivity.HOME);
        return new Notification.Builder(c, channel).setSmallIcon(R.drawable.n_car).setColor(0xff45d2ff).setContentTitle(title)
                .setContentIntent(PendingIntent.getActivity(c, channel.equals(SHOW) ? 1 : 0, home, PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT));
    }

    @Override
    public void tellOpen(String title, String text) {
        Notification.Builder b = note(LEFT, title).setContentText(text).setAutoCancel(true).setCategory(Notification.CATEGORY_STATUS);
        Intent way = directions(c);
        if (way != null) {
            b.addAction(new Notification.Action.Builder((Icon) null, "Directions",
                    PendingIntent.getActivity(c, 2, way, PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT)).build());
        }
        c.getSystemService(NotificationManager.class).notify(LEFT_ID, b.build());
    }

    @Override
    public void untellOpen() {
        c.getSystemService(NotificationManager.class).cancel(LEFT_ID);
    }

    /** The warning stays, without the way to a place that is not kept any more. */
    @Override
    public void untellPlace() {
        askedLat = askedLng = Double.NaN;
        NotificationManager n = c.getSystemService(NotificationManager.class);
        for (StatusBarNotification s : n.getActiveNotifications()) {
            Notification was = s.getNotification();
            if (s.getId() != LEFT_ID || was.actions == null) continue;
            n.notify(LEFT_ID, note(LEFT, String.valueOf(was.extras.getCharSequence(Notification.EXTRA_TITLE))).setContentText(was.extras.getCharSequence(Notification.EXTRA_TEXT))
                    .setAutoCancel(true).setOnlyAlertOnce(true).setCategory(Notification.CATEGORY_STATUS).build());
        }
    }

    /** Whether a notification with Stop would be seen. */
    static boolean mayTellShow(Context c) {
        NotificationManager n = c.getSystemService(NotificationManager.class);
        NotificationChannel show = n.getNotificationChannel(SHOW);
        return n.areNotificationsEnabled() && show != null && show.getImportance() > NotificationManager.IMPORTANCE_NONE;
    }

    @Override
    public void tellStop(String text) {
        NotificationManager n = c.getSystemService(NotificationManager.class);
        if (text == null) n.cancel(SHOW_ID);
        else n.notify(SHOW_ID, note(SHOW, "Light show: not stopped yet").setContentText(text).setStyle(new Notification.BigTextStyle().bigText(text))
                .setAutoCancel(true).setOnlyAlertOnce(true).setCategory(Notification.CATEGORY_STATUS).build());
    }

    @Override
    public void tellShow(boolean on) {
        NotificationManager n = c.getSystemService(NotificationManager.class);
        if (!on) {
            n.cancel(SHOW_ID);
            return;
        }
        PendingIntent stop = PendingIntent.getBroadcast(c, 0, new Intent(c, Stop.class), PendingIntent.FLAG_IMMUTABLE);
        n.notify(SHOW_ID, note(SHOW, "Light show is running").setOngoing(true).setOnlyAlertOnce(true).setCategory(Notification.CATEGORY_STATUS)
                .addAction(new Notification.Action.Builder((Icon) null, "Stop", stop).build()).build());
    }
}
