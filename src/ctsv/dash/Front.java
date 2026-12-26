package ctsv.dash;

/**
 * Who may come to the front when somebody else is there: a warning while the display is off, a card over the page of a job, a tap on a
 * banner, another app from behind. No Android in here, so the tests can play it.
 */
final class Front {
    private Front() {
    }

    /** The display is off (the moon button) and this warning comes: what is red switches it on. */
    static boolean lights(int kind) {
        return kind == Warn.STOP || kind == Warn.RED;
    }

    /**
     * A card over the whole page may come: "Trunk open", "Headlights suggested", the driver. job: something of the page in front is on in
     * the car. Such a card would hide what to do next, and Stop, so it waits.
     */
    static boolean card(boolean front, boolean booting, boolean stop, boolean other, boolean job) {
        return front && !booting && !stop && !other && !job;
    }

    static final int DOOR = 0, LAMP = 1, DRIVER = 2;

    /**
     * Whose turn is it, when more than one of them would like to come: only one card is up. free: card() says that one may come. An open
     * door or trunk goes before the lights, and the driver comes last, but a driver's card that is up has its three seconds.
     */
    static boolean turn(int card, boolean free, boolean door, boolean lamp, boolean driver) {
        if (!free) return false;
        return card == DOOR ? !driver : card == LAMP ? !driver && !door : !door && !lamp;
    }

    static final int NOTHING = 0, CLOSES = 1, OPENS = 2;

    /** A tap on a banner. weather: it is one of the weather service, which has an OK of its own; says: a tap shows more. A page that opens would end the job; and a storm alert is not read by touching it, so during a job only its OK closes it. */
    static int tap(boolean job, boolean weather, boolean onOk, boolean says) {
        if (job) return weather && !onOk ? NOTHING : CLOSES;
        if (weather) return onOk ? CLOSES : OPENS;
        return says ? OPENS : NOTHING;
    }

    /** From Android 10 on nobody opens anything from behind another app without the right to draw over it, and Android says nothing about it. */
    static boolean behind(int sdk, boolean seen) {
        return sdk >= 29 && !seen;
    }
}
