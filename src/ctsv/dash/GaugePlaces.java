package ctsv.dash;

import android.content.Context;
import android.view.View;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;

/** A page of places with a gauge in each. */
final class GaugePlaces extends GaugeContent {
    final GaugeBoard board;
    final GaugeSpot[] spots;
    private final GaugePage g;
    private final List<GaugeValue> values = new ArrayList<GaugeValue>();
    /** the air/fuel ratio in the wide place has more to say than a number; null = it is not there */
    private final WidebandBlock wide;
    private final int wideAt;

    GaugePlaces(Context c, GaugePage g, GaugePages.Page p) {
        super(c, p);
        this.g = g;
        String set = GaugeFace.set(p);
        spots = GaugeFace.spots(set, p.places.size());
        Gauge[] all = new Gauge[spots.length];
        int at = -1;
        for (int i = 0; i < all.length && i < p.places.size(); i++) {
            GaugePages.Place x = p.places.get(i);
            if (x.value().isEmpty()) continue;
            if (spots[i].shape == GaugeSpot.Shape.WIDE && x.value().equals(Book.WIDEBAND) && (x.style().isEmpty() || x.style().equals(GaugeStyle.GRAPH.key))) {
                at = i;
                continue;
            }
            // when this car does not have it the place says what it is, and "--"
            GaugeValue v = g.values().place(x.value());
            all[i] = new Gauge(v, GaugeFace.style(p, x, v), spots[i], x.limits(), null);
            values.add(v);
        }
        wideAt = at;
        addView(board = new GaugeBoard(c, set, spots, all, GaugeFace.of(p.look()), g.a.back), Ui.full());
        wide = at < 0 ? null : new WidebandBlock(c, g, p.places.get(at).limits());
        if (wide == null) return;
        addView(wide, Ui.full());
        values.addAll(wide.values());
    }

    @Override
    Collection<GaugeValue> values() {
        return values;
    }

    @Override
    void feed(GaugeFeed f, double rpm, long now) {
        board.feed(f, rpm, now);
        if (wide != null) wide.feed(f, now);
    }

    @Override
    void rpm(double rpm, long now) {
        board.rpm(rpm);
    }

    @Override
    View still() {
        return board.still;
    }

    @Override
    void shown(boolean grow) {
        keep(true);
        if (grow) board.grow(g.a.dec);
    }

    @Override
    void ground() {
        board.ground();
    }

    @Override
    void hold(boolean on) {
        board.hold(on);
    }

    @Override
    float whyAt() {
        // one large gauge reaches up to the names; under it there is room
        return spots.length == 1 ? 500f : super.whyAt();
    }

    @Override
    int level() {
        return wide == null ? board.level() : Math.max(board.level(), wide.level());
    }

    @Override
    void tap(float x, float y) {
        int i = board.under(x, y);
        if (i >= 0 && i < p.places.size() && !p.places.get(i).value().isEmpty()) g.big(this, i);
    }

    GaugeValue value(int i) {
        return i == wideAt && wide != null ? wide.shown() : board.gauges[i] == null ? null : board.gauges[i].v;
    }
}
