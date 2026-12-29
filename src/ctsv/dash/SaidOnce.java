package ctsv.dash;

import java.util.ArrayList;
import java.util.List;

/**
 * Performance and Vehicle show some things the car says once when the key is turned on, and then only when they change. When the launcher
 * has missed that one message (it was started with the key on, or the cable was with the engine) they are asked for, the way My gauges does
 * it: see GaugeFeed.unsaid(). Nothing is asked, and the Book is not even read, as long as the car has said them. Main thread only.
 */
final class SaidOnce {
    static final String[] PERFORMANCE = {"cool", "intake", "life"}, VEHICLE = {"life"};
    /** right after the key is turned on nothing has been said yet, and most of it comes in this time */
    private static final long WAIT_MS = 3000L;

    private final GaugeFeed feed = new GaugeFeed();
    private String[] page;
    private GaugeValues from;
    private long since, lookedAt;

    /**
     * As often as wanted. page: what of it is on the glass, null = neither page is, or there is no car. values: what My gauges has. now:
     * elapsedRealtime. True: the Book has to be read, because something is missing.
     */
    boolean look(String[] page, GaugeValues values, long now) {
        if (page != this.page) {
            feed.stop();
            from = null;
            this.page = page;
            since = now;
        }
        if (page == null) return false;
        boolean lacks = false;
        for (String id : page) lacks |= Double.isNaN(GaugeFeed.car(id));
        if (!lacks) since = now;
        if (from == null && now - since < WAIT_MS) return false;
        if (!values.read()) return true;
        if (from != values) {
            from = values;
            lookedAt = now;
            List<GaugeValue> l = new ArrayList<GaugeValue>();
            for (String id : page) l.add(values.find(id));
            feed.show(l, false);
        } else if (now - lookedAt >= GaugeFeed.SLOW) {
            lookedAt = now;
            feed.unsaid();
        }
        return false;
    }

    /** What the car says, or what it has answered; not a number while nobody knows it. */
    float now(String id, long now) {
        GaugeValue v = from == null ? null : from.find(id);
        return (float) (v == null ? GaugeFeed.car(id) : feed.now(v, now));
    }

    boolean asking() {
        return feed.asking();
    }
}
