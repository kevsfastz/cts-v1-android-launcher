package ctsv.dash;

import java.util.HashMap;

/**
 * With the cable alone the car's own network is not heard for a quarter of the time while the engine's values are read, and what the
 * car says only once in just that moment is lost: a door that closes, the key that is turned off, the last "speed 0". So whatever of
 * that can be asked is asked again, with the Tech 2's own questions, as long as there are visits and for a moment after the last one:
 * the key as soon as the engine computer says nothing any more or it was last heard on start, the speed when nothing was said about it for a while, the doors and
 * the trunk while the car is slow, the headlamps while the car suggests them, stability control while it is said to be off, and the
 * battery while it is said to be low. Never next to a box, which hears everything.
 * Main thread only.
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
            Asks.once(TRUNK, HEARD);
        }
        if (c != null && c.batteryLow() && now - voltsAt >= VOLTS_MS && Sender.question(Sender.VOLTAGE)) voltsAt = now;
    }

    private static void want(String ask, int every, boolean is) {
        Asks.Sub s = on.get(ask);
        if (is == (s != null)) return;
        if (is) on.put(ask, Asks.watch(new String[]{ask}, every, HEARD));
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
            } else if (ask.equals(STABILITY)) {
                if (d.length > 1 && (d[1] & 0x02) != 0) c.stabilityOn(at);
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
