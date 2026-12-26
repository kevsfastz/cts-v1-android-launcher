package ctsv.dash;

import java.util.ArrayList;
import java.util.Collection;

/**
 * The car's warnings that wait for the banner. One after another, and a red one goes first. While the display is off only a red one
 * comes, because it switches the display on; the others wait until somebody can see them. No Android in here, so the tests can play it.
 */
final class WarnQueue {
    private final ArrayList<Warn.Entry> l = new ArrayList<Warn.Entry>();

    void add(Warn.Entry e) {
        l.add(e);
    }

    void clear() {
        l.clear();
    }

    /** The next one for the glass, or null. active: the ones that are still on. A light that only comes for a moment is not in there, and says nothing any more later. */
    Warn.Entry next(Collection<Warn.Entry> active, boolean dark) {
        Warn.Entry best = null;
        for (int i = 0; i < l.size(); i++) {
            Warn.Entry e = l.get(i);
            if (!active.contains(e) && (dark || e.kind != Warn.LIGHT)) l.remove(i--);
            else if (best == null || Front.lights(e.kind) && !Front.lights(best.kind)) best = e;
        }
        if (best == null || dark && !Front.lights(best.kind)) return null;
        l.remove(best);
        return best;
    }
}
