package ctsv.dash;

/**
 * Which car a page talks about: the made-up one of the demo data, or the one behind this connection. What was asked, confirmed or shown
 * in one of them counts for nothing in the next: a page that is open while the cable is plugged in goes on with the real car. Main
 * thread only, no Android in here.
 */
final class World {
    private World() {
    }

    private static int connection;

    /** A connection has begun: it may be another car. */
    static void anew() {
        connection++;
    }

    /** -1 = made up. */
    static int now() {
        return Car.demoNow() ? -1 : connection;
    }
}
