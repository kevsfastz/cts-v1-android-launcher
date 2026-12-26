package ctsv.dash;

/**
 * What a copy of the settings may not bring back by itself. The file lies on the radio's shared storage, where any app can write,
 * and it may be an old one: "Everything off" at every start takes the same second tap again. No Android in here.
 */
final class Restored {
    private Restored() {
    }

    static final String START = "startTraction", ASK = "startTractionAsk";

    /** What the setting is after a restore. */
    static int start(int saved) {
        return asks(saved) || saved < AtStart.LEAVE || saved > AtStart.EVERYTHING_OFF ? AtStart.LEAVE : saved;
    }

    /** It is only offered again. */
    static boolean asks(int saved) {
        return saved == AtStart.EVERYTHING_OFF;
    }

    static final String LINE = "Your saved settings had \"Everything off\" here. Tap it twice to have it again.";
}
