package ctsv.dash;

import android.content.Context;
import android.content.SharedPreferences;

/** Trip A, trip B and fuel used, counted from the messages on the bus and saved every ten seconds. */
final class Trip {
    private Trip() {
    }

    static final int A = 0, B = 1, FUEL = 2;

    static float tripA, tripB, fuelUsed;

    static boolean fed;
    private static long savedAt;
    private static boolean loaded;

    static void load(Context c) {
        if (loaded) return;
        loaded = true;
        SharedPreferences sp = Prefs.of(c);
        tripA = sp.getFloat("tripA", 0f);
        tripB = sp.getFloat("tripB", 0f);
        fuelUsed = sp.getFloat("fuelUsed", 0f);
        fed = sp.getBoolean("tripFed", false);
    }

    static void add(Context c, float miles, float gallons) {
        if (miles > 0f) {
            tripA += miles;
            tripB += miles;
        }
        if (gallons > 0f) fuelUsed += gallons;
        fed = true;
        long now = android.os.SystemClock.elapsedRealtime();
        if (now - savedAt > 10000L) save(c);
    }

    static void reset(Context c, int which) {
        if (which == A) tripA = 0f;
        else if (which == B) tripB = 0f;
        else if (which == FUEL) fuelUsed = 0f;
        save(c);
    }

    static void save(Context c) {
        savedAt = android.os.SystemClock.elapsedRealtime();
        Prefs.of(c).edit().putFloat("tripA", tripA).putFloat("tripB", tripB).putFloat("fuelUsed", fuelUsed)
                .putBoolean("tripFed", fed).apply();
    }
}
