package ctsv.dash;

import java.util.List;

/** Why the gauges have nothing to show, in one line for the page: "--" everywhere and no word about it helps nobody. No Android in here. */
final class GaugeWhy {
    static final String NOT_CONNECTED = Same.NO_CAR, GOES_ON = "The launcher has stopped asking the car for a moment. It goes on by itself.",
            UNTIL_KEY = "The launcher has stopped asking the car. Turn the key off and on.";
    /** so long the check of the line at the start may take before anybody is told about it */
    private static final long CHECKS_MS = 10000;
    private long waits = -1;

    /** l: what the page shows. null = there is nothing to say. */
    String look(List<GaugeValue> l, long now) {
        if (Car.demoNow()) return null;
        boolean asks = false, engine = false;
        for (int i = 0; i < l.size(); i++) {
            GaugeValue v = l.get(i);
            if (v == null || GaugeFeed.alone(v)) continue;
            asks = true;
            engine |= v.id.startsWith("10.");
        }
        String no = Sender.sendNot();
        if (!Sender.NOT_READY.equals(no)) waits = -1;
        else if (waits < 0) waits = now;
        if (no == null) return engine ? Engine.not() : null;
        // there is nothing to tap here, so "try again" would be wrong: it goes on by itself, or with the next key
        if (no.equals(Sender.NOT_READY)) return asks && now - waits >= CHECKS_MS ? Sender.untilKey() ? UNTIL_KEY : GOES_ON : null;
        if (no.equals(NOT_CONNECTED)) return no;
        // what the car says by itself comes also when nothing may be sent
        return Sender.allowed || asks ? no : null;
    }
}
