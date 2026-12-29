package ctsv.dash;

import android.Manifest;
import android.content.Context;
import android.location.Location;
import android.location.LocationListener;
import android.location.LocationManager;
import android.os.Bundle;
import android.os.Looper;
import android.os.SystemClock;

/**
 * The car's speed when the Class 2 box does not give it. The position itself is never kept or logged, and it goes to nobody but Weather:
 * that one rounds it, and only looks at it while the driver has the weather on.
 */
final class Gps {
    private Gps() {
    }

    interface Fix {
        void at(double lat, double lng, float mph, float bearing);
    }

    /** for an add-on that needs more than the speed */
    static Fix listener;

    private static final long FRESH_MS = 5000L;
    private static boolean on;
    private static float speed;
    private static long speedAt = -FRESH_MS;

    static float mph() {
        return on && SystemClock.elapsedRealtime() - speedAt < FRESH_MS ? speed : Float.NaN;
    }

    /** Main thread. Safe to call again: it starts as soon as the right is there. */
    static void start(Context c) {
        if (on || !HeadUnit.allowed(c, Manifest.permission.ACCESS_FINE_LOCATION)) return;
        try {
            LocationManager lm = (LocationManager) c.getApplicationContext().getSystemService(Context.LOCATION_SERVICE);
            lm.requestLocationUpdates(LocationManager.GPS_PROVIDER, 1000L, 0f, new LocationListener() {
                @Override
                public void onLocationChanged(Location l) {
                    Weather.at(l.getLatitude(), l.getLongitude());
                    // the satellites know the date the radio has lost with its power
                    if (!Today.known()) Clock.gps(l.getTime(), l.getElapsedRealtimeNanos() / 1000000L);
                    if (!l.hasSpeed()) return;
                    speed = l.getSpeed() * 2.23694f;
                    speedAt = SystemClock.elapsedRealtime();
                    if (listener != null && l.hasBearing()) listener.at(l.getLatitude(), l.getLongitude(), speed, l.getBearing());
                }

                @Override
                public void onStatusChanged(String provider, int status, Bundle extras) {
                }

                @Override
                public void onProviderEnabled(String provider) {
                    Weather.gpsOff = false;
                }

                // also right at the start, when it is off by then
                @Override
                public void onProviderDisabled(String provider) {
                    Weather.gpsOff = true;
                }
            }, Looper.getMainLooper());
            on = true;
        } catch (RuntimeException e) {
            Journal.warn("gps: " + e);
        }
    }
}
