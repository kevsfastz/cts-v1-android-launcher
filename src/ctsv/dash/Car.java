package ctsv.dash;

import android.content.Context;

/**
 * What the screens show right now: gauges, doors, traction mode, driver. CarLink fills it from the car. Without a car it is
 * empty, or holds made-up numbers while demo data is on.
 */
final class Car {
    private Car() {
    }

    static boolean demo = false;

    static boolean demoNow() {
        return demo && !CarLink.open();
    }

    static final int TC_ON = 0, TC_OFF = 1, COMPETITIVE = 2, STABILITY_OFF = 3;

    static int traction = TC_ON;

    interface TractionListener {
        void changed(int from, int to);
    }

    static TractionListener onTraction;

    static void setTraction(int state) {
        if (state < TC_ON || state > STABILITY_OFF || state == traction) return;
        int from = traction;
        traction = state;
        Journal.note("car: traction " + from + " -> " + state);
        if (onTraction != null) onTraction.changed(from, state);
    }

    static final int DOOR_LF = 1, DOOR_RF = 2, DOOR_LR = 4, DOOR_RR = 8, TRUNK = 16, DOORS = 15;

    static int open;

    interface OpenListener {
        void changed(int was, int now);
    }

    static OpenListener onOpen;

    static void setOpen(int part, boolean isOpen) {
        int was = open, now = isOpen ? (open | part) : (open & ~part);
        if (now == was) return;
        open = now;
        if (onOpen != null) onOpen.changed(was, now);
    }

    static int driver = 1;
    static final String[] name = {"Driver 1", "Driver 2"};

    interface DriverListener {
        void changed(int driver);
    }

    static DriverListener onDriver;

    static void setDriver(Context c, int d) {
        if (d < 1 || d > 2 || d == driver) return;
        driver = d;
        Prefs.of(c).edit().putInt("driver", d).apply();
        if (onDriver != null) onDriver.changed(d);
    }

    static String driverName() {
        return name[driver - 1];
    }

    static void setName(Context c, int d, String n) {
        n = n == null ? "" : n.trim();
        if (n.length() == 0) n = d == 1 ? "Driver 1" : "Driver 2";
        if (n.length() > 14) n = n.substring(0, 14);
        name[d - 1] = n;
        Prefs.of(c).edit().putString("name" + d, n).apply();
    }

    static final int COOLANT = 0, TRANS = 1, OIL = 2, BATTERY = 3;

    private static final String[] LIMIT = {Limits.COOLANT, Limits.TRANS, Limits.OIL, Limits.BATTERY};

    /** 0 normal, 1 yellow, 2 red: the owner's own limits, or GM's. */
    static int level(int what, float v) {
        return Limits.level(LIMIT[what], v, rpm);
    }

    static final int HOT_AMBER = 0xfff5a800, HOT_RED = 0xffff3b30;

    static int tone(int level, int normal) {
        return level == 2 ? HOT_RED : level == 1 ? HOT_AMBER : normal;
    }

    static int demoHot;

    static float demoSpeed;

    static float peakG, bestG;

    static void sawG(Context c, float g) {
        g = Math.abs(g);
        if (Float.isNaN(g) || g > 2.5f) return;
        if (g > peakG) peakG = g;
        if (g > bestG + 0.005f) {
            bestG = g;
            Prefs.of(c).edit().putFloat("bestG", g).apply();
        }
    }

    static float oilPsi, coolantF, transF, lateralG, batteryV, zeroSixty, oilLife, mpgAvg, rpm, speed, outsideF, intakeF;

    static float fuelPct, rangeMi, mpgInst, fuelUsedGal, avgSpeedMph, tripAMi, tripBMi;

    /** The speed right now, also when no page is in front that would keep "speed" fresh. NaN when nobody knows it. */
    static float speedNow() {
        if (demoNow()) return demoSpeed;
        float mph = CarLink.speedMph();
        return Float.isNaN(mph) ? Gps.mph() : mph;
    }

    /** The car's own speed and the GPS: when one of them says it moves, it moves. */
    static boolean moving() {
        return speedNow() >= 3f || (!demoNow() && Gps.mph() >= 3f);
    }

    static final boolean[] demoZero = new boolean[3];
    private static android.content.SharedPreferences loaded;

    static void load(Context c) {
        android.content.SharedPreferences sp = Prefs.of(c);
        demo = sp.getBoolean("demo", false);
        driver = sp.getInt("driver", 1) == 2 ? 2 : 1;
        name[0] = sp.getString("name1", "Driver 1");

        name[1] = sp.getString("name2", "Driver 2");
        bestG = sp.getFloat("bestG", 0f);
        Units.metric = sp.getBoolean("metric", false);
        // once: the screen can come again without the process, and what the car has said since then still counts
        if (loaded != sp) {
            loaded = sp;
            ThisCar.load(sp);
            Counters.load(sp, Prefs.counters(c));
            Trip.load();
            Miles.load(Prefs.counters(c));
            Fluids.load(sp);
            Limits.load(sp);
            ServiceLog.load(sp);
            Weather.files = new MapFiles(new java.io.File(c.getApplicationContext().createDeviceProtectedStorageContext().getCacheDir(), "roads"));
            Weather.load(sp);
        }
        tick(0f);
    }

    static void setDemo(Context c, boolean on) {
        demo = on;
        Prefs.of(c).edit().putBoolean("demo", on).apply();
        if (!on) {
            setTraction(TC_ON);
            setOpen(DOORS | TRUNK, false);
            demoHot = 0;
            demoSpeed = 0f;
        }
        demoZero[0] = demoZero[1] = demoZero[2] = false;
        tick(0f);
    }

    static void tick(float t) {
        if (!demoNow()) {
            oilPsi = coolantF = transF = lateralG = batteryV = zeroSixty = oilLife = mpgAvg = rpm = speed = outsideF = intakeF = Float.NaN;
            fuelPct = rangeMi = mpgInst = avgSpeedMph = Float.NaN;

            tripAMi = Trip.fed ? Trip.tripA : Float.NaN;
            tripBMi = Trip.fed ? Trip.tripB : Float.NaN;
            fuelUsedGal = Trip.fed ? Trip.fuelUsed : Float.NaN;

            CarLink.fill();
            return;
        }

        oilPsi = 42f + 1.6f * (float) Math.sin(t * 0.9f);
        intakeF = 104f;
        coolantF = 196f + 1.2f * (float) Math.sin(t * 0.11f);
        transF = 148f + 0.8f * (float) Math.sin(t * 0.07f + 1f);
        lateralG = 0f;
        batteryV = 14.1f + 0.05f * (float) Math.sin(t * 0.5f);
        zeroSixty = 4.9f;
        oilLife = 62f;
        mpgAvg = 17.8f;
        rpm = 860f + 22f * (float) Math.sin(t * 2.3f) + 9f * (float) Math.sin(t * 7.1f);
        speed = demoSpeed;
        outsideF = 81f;
        if (demoHot == 1) transF = 271f;
        else if (demoHot == 2) {
            coolantF = 244f;
            transF = 271f;
            oilPsi = 17f;
            batteryV = 11.2f;
        } else if (demoHot == 3) {
            coolantF = 259f;
            transF = 292f;
            oilPsi = 5f;
            batteryV = 9.8f;
        }

        fuelPct = 62f;
        rangeMi = 212f;
        mpgInst = 24.1f;
        fuelUsedGal = demoZero[Trip.FUEL] ? 0f : 6.4f;
        avgSpeedMph = 38f;
        tripAMi = demoZero[Trip.A] ? 0f : 139.8f;
        tripBMi = demoZero[Trip.B] ? 0f : 1204.6f;
    }
}
