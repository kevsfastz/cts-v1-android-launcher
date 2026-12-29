package ctsv.dash;

import java.util.HashMap;

/**
 * With the cable alone the car's own network is not heard for a quarter of the time while the engine's values are read, and what the
 * car says only once in just that moment is lost: a door that closes, the key that is turned off, the last "speed 0". So whatever of
 * that can be asked is asked again, with the Tech 2's own questions, as long as there are visits and for a moment after the last one:
 * the key as soon as the engine computer says nothing any more or it was last heard on start, the speed when nothing was said about it for a while, the doors and
 * the trunk while the car is slow, the headlamps while the car suggests them, stability control while it is said to be off, and the
 * battery while it is said to be low. The traction mode is asked for without visits too, see mode(). Never next to a box, which hears
 * everything. Main thread only.
 */
final class Again {
    private Again() {
    }

    static final String KEY = "40 2A0110", SPEED = "28 2A0120", LAMPS = "40 2A0113", TRUNK = "42 2A0110", STABILITY = "28 2A0121";
    static final String[] DOORS = {"A0 2A0111", "A1 2A0111", "A2 2A0111", "A3 2A0111"};
    private static final int KEY_MS = 1000, SPEED_MS = 1000, DOOR_MS = 3500, LAMP_MS = 2000, STABILITY_MS = 2000;
    private static final long VOLTS_MS = 3000L;
    private static long voltsAt;
    /** on the road the car says its speed ten times a second, in all recordings never less often than every 3.7 s */
    private static final long SPEED_SILENT_MS = 1500L;
    private static final HashMap<String, Asks.Sub> on = new HashMap<String, Asks.Sub>();

    /** A few times a second. visits: the body network was left for the engine in the last moments. */
    static void look(long now, boolean visits) {
        CarState c = visits ? CarLink.state() : null;
        want(KEY, KEY_MS, c != null && !c.keyIsSure(now));
        want(SPEED, SPEED_MS, c != null && c.rolls() && c.speedSilent(now) >= SPEED_SILENT_MS);
        for (String door : DOORS) want(door, DOOR_MS, c != null && c.slow());
        want(TRUNK, DOOR_MS, c != null && c.slow());
        want(LAMPS, LAMP_MS, c != null && c.suggestsHeadlamps());
        want(STABILITY, STABILITY_MS, c != null && c.stabilityOff());
        // the cable was with the engine for the shift light, and lights may have changed meanwhile
        if (c != null && Lane.calm(now)) {
            Sender.idle(Sender.HEADLAMPS);
            Sender.idle(Sender.DASH_LIGHTS);
            // the trunk says once that it is open, at any speed, and that is a warning on the road too
            Asks.again(TRUNK, HEARD);
        }
        if (c != null && c.batteryLow() && now - voltsAt >= VOLTS_MS && Sender.question(Sender.VOLTAGE)) voltsAt = now;
    }

    /** the car says its mode by itself two seconds after the key; a driver on the way to competitive presses the button again within 1.2 s */
    private static final long KEY_LATER_MS = 3000L, KNOWN_MS = 2500L, UNKNOWN_MS = 1000L, RETRY_MS = 2000L, SELDOM_MS = 30000L;
    /** so often in a row without an answer: then only seldom, and then not any more until the key or the button */
    private static final int SOON = 3, MOST = 6;
    private static long changedAt = -1, askedAt = -SELDOM_MS, answeredAt = -1;
    private static int tries;

    /**
     * "Everything off" stands over all pages, or it does not, and either has to be true. The car says that it goes off or on once, when the
     * button is pressed, and a cable that was sending has not heard it: over the 26 recorded drives the tag was missing for up to 456 seconds.
     * So the brake computer is asked a moment after the key and after every press that was heard, and every 30 seconds, for one that was not.
     * Every message of the car comes here, so nothing is asked of one that sleeps.
     */
    static void mode(CarState c, long now) {
        if (c == null || !Sender.alone() || !c.runs()) return;
        long at = c.modeAt();
        if (at != changedAt) {
            changedAt = at;
            tries = 0;
        }
        boolean news = answeredAt < at || !c.tractionKnown();
        // while it is said to be off it is asked every two seconds already, see look()
        long last = news && tries < SOON ? askedAt + RETRY_MS : Math.max(askedAt, answeredAt) + SELDOM_MS;
        if (tries >= MOST || now < last) return;
        if (now - c.runAt() < KEY_LATER_MS || c.button(now, c.tractionKnown() ? KNOWN_MS : UNKNOWN_MS)) return;
        // everything else goes first: what is held or done in the car, whoever waits for one answer, what the car says only once, the shift light
        if (Traction.want() >= 0 || Asks.hushed(now) || Lane.near(c.rpm) || !Asks.free() || !Sender.nothingWaits() || Sender.sendNot() != null) return;
        askedAt = now;
        tries++;
        Asks.again(STABILITY, HEARD);
    }

    /** The brake computer's packet, whoever has asked for it. */
    static void mode(int[] d, long at) {
        CarState c = CarLink.state();
        if (c == null || Traction.want() >= 0) return;
        boolean known = c.tractionKnown();
        if (!c.tractionAsked(d, at)) return;
        answeredAt = at;
        tries = 0;
        if (!known) Traction.found();
    }

    /** so long after our last message: more of them may follow. Then once, and while the engine is visited every 30 s */
    private static final long STILL_MS = 2000L, ROUND_MS = 10000L;
    private static final java.util.HashSet<String> LOOKS = new java.util.HashSet<String>(java.util.Arrays.asList(Sender.HEADLAMPS, Sender.DASH_LIGHTS));

    static {
        for (String a : new String[]{DOORS[0], DOORS[1], DOORS[2], DOORS[3], TRUNK, LAMPS, STABILITY}) LOOKS.add(AskList.frame(a, 0));
    }

    /** One of ours that only looks at what may have been missed: that is no reason for another look. */
    static boolean isLook(String f) {
        return LOOKS.contains(f);
    }

    private static long roundAt = -SELDOM_MS;

    /**
     * On a page without engine values nobody visits the engine, but the launcher itself sends for some ten seconds after each key: its first
     * questions and the amplifier's settings. A door that is closed in that time was lost in 3 of 10 cases and stood open for the whole drive, and
     * the screen stayed bright in the dark. So once that is over, and after everything else that goes out, all of it is looked at once.
     */
    static void round(CarState c, long now) {
        if (c == null || !Sender.alone() || !c.runs()) return;
        boolean ours = Sender.otherAt() > roundAt && now - Sender.otherAt() >= STILL_MS && now - roundAt >= ROUND_MS;
        if (!ours && !(Asks.visits(now) && now - roundAt >= SELDOM_MS)) return;
        if (Traction.want() >= 0 || Asks.hushed(now) || Lane.near(c.rpm) || !Asks.free() || !Sender.nothingWaits() || Sender.sendNot() != null) return;
        roundAt = now;
        Asks.again(LAMPS, HEARD);
        // next to the engine's values the doors and the trunk are looked at all the time, see look()
        if (Asks.visits(now)) return;
        if (c.slow() || c.anyOpen()) for (String door : DOORS) Asks.again(door, HEARD);
        Asks.again(TRUNK, HEARD);
    }

    private static void want(String ask, int every, boolean is) {
        Asks.Sub s = on.get(ask);
        if (is == (s != null)) return;
        // the key and the speed at once, the others not right after one another
        if (is) on.put(ask, every > SPEED_MS ? Asks.again(ask, every, HEARD) : Asks.watch(new String[]{ask}, every, HEARD));
        else on.remove(ask).stop();
    }

    private static final Asks.Heard HEARD = new Asks.Heard() {
        @Override
        public void answer(String ask, int[] d, long at) {
            CarState c = CarLink.state();
            if (c == null) return;
            if (ask.equals(KEY)) {
                // the same numbers as in the car's own message about the key, and nothing else: whatever is not one of these is no key
                if (d.length > 2 && CarState.isKey(d[2])) c.frame(new int[]{0x28, 0xFF, Signals.DASH, 0x06, d[2]}, at);
            } else if (ask.equals(SPEED)) {
                // the four wheels, and what the brake computer makes of them
                if (d.length > 4) c.speedSaid((d[0] | d[1] | d[2] | d[3] | d[4]) == 0, at);
            } else if (ask.equals(LAMPS)) {
                if (d.length > 1 && (d[1] & 0x40) != 0) c.frame(new int[]{0xAA, 0xDB, Signals.DASH, 0x80 | Signals.LAMP_HEAD, 0x08}, at);
                // the parking lamps come with the dash lights, 93 of 93 times in the recordings; how bright those are the car has to say itself
                if (d.length > 1 && c.lampsSaid((d[1] & 0x40) != 0 || (d[0] & 0x02) != 0, (d[1] & 0x20) != 0)) Sender.idle(Sender.DASH_LIGHTS);
            } else if (ask.equals(STABILITY)) {
                mode(d, at);
            } else if (ask.equals(TRUNK)) {
                if (d.length > 0) c.looked(CarState.TRUNK, (d[0] & 0x80) != 0);
            } else {
                // two switches in each door: only when they agree
                int door = Integer.parseInt(ask.substring(0, 2), 16) - 0xA0;
                if (d.length > 0 && ((d[0] & 3) == 0 || (d[0] & 3) == 3)) c.looked(door, (d[0] & 3) == 3);
            }
        }

        @Override
        public void no(String ask, String why) {
        }
    };
}
