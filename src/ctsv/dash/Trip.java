package ctsv.dash;

/** Trip A, trip B and fuel used, counted from the messages on the bus. Counters keeps them. */
final class Trip {
    private Trip() {
    }

    static final int A = 0, B = 1, FUEL = 2;

    static float tripA, tripB, fuelUsed;

    static boolean fed;

    static void load() {
        tripA = known(Counters.TRIP_A);
        tripB = known(Counters.TRIP_B);
        fuelUsed = known(Counters.FUEL);
        fed = Counters.yes(Counters.FED);
    }

    private static float known(String name) {
        float v = Counters.number(name);
        return Float.isNaN(v) ? 0f : v;
    }

    static void add(float miles, float gallons) {
        if (miles > 0f) {
            tripA += miles;
            tripB += miles;
        }
        if (gallons > 0f) fuelUsed += gallons;
        fed = true;
        put();
        Counters.look();
    }

    static void reset(int which) {
        if (which == A) tripA = 0f;
        else if (which == B) tripB = 0f;
        else if (which == FUEL) fuelUsed = 0f;
        put();
        Counters.settle();
    }

    private static void put() {
        Counters.put(Counters.TRIP_A, tripA);
        Counters.put(Counters.TRIP_B, tripB);
        Counters.put(Counters.FUEL, fuelUsed);
        Counters.put(Counters.FED, fed);
    }
}
