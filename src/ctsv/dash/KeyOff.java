package ctsv.dash;

/**
 * What the launcher does with the car ends when the key goes off, all of it in one place. The car says so with the key's
 * position, and the radio with its own signal; whichever comes first counts. Main thread only.
 */
final class KeyOff {
    private KeyOff() {
    }

    private static final int ACCESSORY = 0x06, RUN = 0x07, CRANK = 0x08;
    static final String WHY = "the key is off";

    /** The key's position, every time the car says a new one. */
    static void position(int p) {
        boolean on = p == RUN || p == CRANK;
        // with the key on accessory the brake computer sleeps; windows, locks, lights and music still work, as in the car itself
        if (!on) {
            Traction.stop(WHY);
            // the engine computer sleeps too
            Fans.stop(WHY);
        }
        if (!on && p != ACCESSORY) all(WHY);
        AtStart.key(p);
        // the one thing that begins now
        StayOn.key(p);
    }

    /** Everything, whoever began it: nothing stays on, and nothing that still waits begins. */
    static void all(String why) {
        Traction.stop(why);
        CarDo.stop(why);
        CarTest.stop(why);
        Fans.stop(why);
        Trial.stop(why);
        Job.keyOff(why);
        AtStart.lost(why);
        PhoneCar.keyOff();
        Sender.showEnd(why);
    }

    /** The radio's own key signal: its power goes away. drive: this was a drive, and not only the box switched off in Settings. */
    static void radio(boolean drive) {
        StayOn.radioOff();
        all(WHY);
        if (drive) AtStart.over();
        Sender.letGo(WHY);
        Sender.letGoEngine(WHY);
    }
}
