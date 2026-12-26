package ctsv.dash;

/** Stands in for the reader: Rig decides what it says. */
final class CarLink {
    static boolean talking() {
        return Rig.talking();
    }

    static boolean tractionKnown() {
        return Rig.car.tractionKnown();
    }

    static long tractionSaidAt() {
        return Rig.car.tractionSaidAt();
    }

    static volatile boolean parked;

    static void tractionDoubt() {
        Rig.car.tractionDoubt();
    }

    static CarState state() {
        return Rig.car;
    }

    static void engineSaid(int rpm, int oil, int coolant) {
        Rig.car.engineSaid(rpm, oil, coolant, android.os.SystemClock.now);
    }

    static boolean rolls() {
        return Rig.car.rolls();
    }

    static int named() {
        return Rig.car.named();
    }

    static boolean headlampsOn() {
        return Rig.car.headlampsOn();
    }

    static long stands() {
        return Rig.car.stands(android.os.SystemClock.now);
    }

    static boolean engineOff() {
        return Rig.car.engineOff();
    }

    static boolean engineRuns() {
        return Rig.car.engineRuns();
    }

    static double volts() {
        return Rig.car.volts;
    }

    static long voltsAt() {
        return Rig.car.voltsAt;
    }

    static long oilLifeAt() {
        return Rig.car.oilLifeAt;
    }
}
