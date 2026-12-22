package ctsv.dash;

/** Stands in for the reader: Rig decides what it says. */
final class CarLink {
    static boolean talking() {
        return Rig.talking();
    }

    static long voltsAt() {
        return Rig.car.voltsAt;
    }

    static long oilLifeAt() {
        return Rig.car.oilLifeAt;
    }
}
