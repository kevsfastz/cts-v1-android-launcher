package ctsv.dash;

import android.widget.FrameLayout;

import java.util.Collection;
import java.util.Collections;

/** One of the pages behind My gauges: it lies over the gauges until it is closed. Made new each time it opens. */
abstract class GaugeSheet extends FrameLayout {
    final GaugePage g;
    final LauncherActivity a;

    GaugeSheet(GaugePage g) {
        super(g.a);
        this.g = g;
        a = g.a;
    }

    /** What has to be known while it is open. */
    Collection<GaugeValue> values() {
        return Collections.emptyList();
    }

    void feed(GaugeFeed f, double rpm, long now) {
    }

    /** It is on the glass: for the first time, or again after one that was opened from here. */
    void shown() {
    }

    void left() {
    }

    /** false: it is Edit of another page than this one */
    boolean edits(String id) {
        return true;
    }

    /** The Book has been read just now: there are more values than before. */
    void book() {
    }

    /** Back, or a tap on its title. False: it has nothing of its own to close, so it goes. */
    boolean back() {
        return false;
    }

    final Runnable close = new Runnable() {
        @Override
        public void run() {
            g.closeSheet(GaugeSheet.this);
        }
    };
}
