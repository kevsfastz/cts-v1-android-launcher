package ctsv.dash;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;

/**
 * The rows of the warnings page: which ones are on it, where each one stands, and which one a finger means. The worst are on top, and a
 * finger that goes up brings the ones that did not fit. No Android in here, so the tests can play it. All numbers are the page's own.
 */
final class WarnRows {
    static final float ROW = 38f;
    private static final float HEAD = 22f, UNDER = 15f, MORE = 20f, SLOP = 12f;

    static final class Row {
        final Warn.Entry e;
        final float y;
        /** it is over */
        final boolean gone;

        private Row(Warn.Entry e, float y, boolean gone) {
            this.e = e;
            this.y = y;
            this.gone = gone;
        }
    }

    final List<Row> rows = new ArrayList<Row>();
    /** where "Cleared this drive" stands, -1 = nowhere */
    float head;
    /** so many more below the last one, and where that stands */
    int more;
    float moreY;
    /** so many are above the first one that is shown */
    private int first;
    private Warn.Entry top;

    private Warn.Entry under;
    private float downX, downY;
    private int downFirst;

    /** From the first one on again. */
    void home() {
        first = 0;
    }

    void lay(List<Warn.Entry> active, List<Warn.Entry> cleared, float h) {
        List<Warn.Entry> on = new ArrayList<Warn.Entry>(active);
        // a warning of the car goes before one of the weather that is as bad, and otherwise they stay as they came
        Collections.sort(on, new Comparator<Warn.Entry>() {
            @Override
            public int compare(Warn.Entry a, Warn.Entry b) {
                return rank(a) - rank(b);
            }

            private int rank(Warn.Entry e) {
                return 2 * e.kind + (e.key != null ? 1 : 0);
            }
        });
        Warn.Entry worst = on.isEmpty() ? null : on.get(0);
        if (worst != top) first = 0;
        top = worst;
        int total = on.size() + cleared.size();
        first = Math.max(0, Math.min(first, total - 1));
        put(on, cleared, h);
        // never further than the last one
        while (first > 0 && more == 0) {
            first--;
            put(on, cleared, h);
            if (more == 0) continue;
            first++;
            put(on, cleared, h);
            break;
        }
    }

    private void put(List<Warn.Entry> on, List<Warn.Entry> cleared, float h) {
        rows.clear();
        head = -1f;
        float y = 0f;
        int left = on.size() + cleared.size() - first;
        for (int i = first; i < on.size() && fits(y, left, h); i++, left--, y += ROW) rows.add(new Row(on.get(i), y, false));
        boolean none = rows.isEmpty();
        if (left > 0 && left <= cleared.size() && y + (none ? 0f : HEAD) + UNDER + ROW <= h) {
            if (!none) y += HEAD;
            head = y;
            y += UNDER;
            for (int i = cleared.size() - left; i < cleared.size() && fits(y, left, h); i++, left--, y += ROW) rows.add(new Row(cleared.get(i), y, true));
        }
        more = left;
        moreY = y;
    }

    private static boolean fits(float y, int left, float h) {
        return y + ROW <= h - (left > 1 ? MORE : 0f);
    }

    private Warn.Entry at(float y) {
        for (Row r : rows) if (!r.gone && y >= r.y && y < r.y + ROW) return r.e;
        return null;
    }

    /** False: there is nothing to touch or to move. */
    boolean down(float x, float y) {
        under = at(y);
        downX = x;
        downY = y;
        downFirst = first;
        return under != null || more > 0 || first > 0;
    }

    /** The finger moves the rows, one by one: then it means none of them. True when others have to be drawn now. */
    boolean move(float x, float y, List<Warn.Entry> active, List<Warn.Entry> cleared, float h) {
        if (Math.abs(x - downX) > SLOP || Math.abs(y - downY) > SLOP) under = null;
        int was = first;
        first = Math.max(0, downFirst + Math.round((downY - y) / ROW));
        if (first == was) return false;
        lay(active, cleared, h);
        return first != was;
    }

    /** The one the finger means: it went down on it, and it is still there where it lets go. */
    Warn.Entry up(float x, float y) {
        Warn.Entry e = under;
        under = null;
        return e != null && Math.abs(x - downX) <= SLOP && Math.abs(y - downY) <= SLOP && at(y) == e ? e : null;
    }

    void cancel() {
        under = null;
    }
}
