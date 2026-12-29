package ctsv.dash;

final class Car {
    static final int TC_ON = 0, TC_OFF = 1, COMPETITIVE = 2, STABILITY_OFF = 3;
    static final int COOLANT = 0, OIL = 2;
    static boolean moves;
    static int traction;

    static void setTraction(int state) {
        traction = state;
    }

    static final int BATTERY = 3, TRUNK = 16;
    static boolean demo;
    static int open;
    static float fuelPct = Float.NaN, rangeMi = Float.NaN, batteryV = Float.NaN, oilLife = Float.NaN;

    static boolean demoNow() {
        return demo;
    }

    /** As CarLink.fill() does it; range needs the average economy, which nobody asks for here. */
    static void tick(float t) {
        fuelPct = (float) Rig.car.fuelPct;
        batteryV = (float) Rig.car.volts;
        oilLife = (float) Rig.car.oilLifePct;
    }

    static float rpm = Float.NaN;
    static int driver = 1;
    static float oilPsi = Float.NaN, coolantF = Float.NaN, transF = Float.NaN, lateralG = Float.NaN, speed = Float.NaN, outsideF = Float.NaN, intakeF = Float.NaN;

    static int level(int what, float v) {
        return Limits.level(what == BATTERY ? Limits.BATTERY : what == OIL ? Limits.OIL : Limits.COOLANT, v, rpm);
    }

    static final int HOT_AMBER = 0xfff5a800, HOT_RED = 0xffff3b30;

    static int tone(int level, int normal) {
        return level == 2 ? HOT_RED : level == 1 ? HOT_AMBER : normal;
    }

    static float speedNow() {
        return speed;
    }

    static boolean moving() {
        return moves;
    }
}
