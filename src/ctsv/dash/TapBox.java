package ctsv.dash;

import android.content.Context;
import android.view.MotionEvent;
import android.view.View;
import android.widget.FrameLayout;

/** Buttons and drawn pages that take no tap which was meant for something else, see Taps. */
class TapBox extends FrameLayout {
    private final Taps taps = new Taps();
    /** some of this touch has gone on to what is in here */
    private boolean passed;

    TapBox(Context c) {
        super(c);
    }

    /** The word a button counts with: another one is another button. */
    String word(Widgets.Pill p) {
        return p.text;
    }

    /** All of it is something else now. */
    final void anew() {
        taps.news(android.os.SystemClock.uptimeMillis());
    }

    /** As it stands on the screen now, to be said each time something may have changed. */
    final void stands() {
        long now = android.os.SystemClock.uptimeMillis();
        taps.shows(now);
        for (int i = 0; i < getChildCount(); i++) {
            View v = getChildAt(i);
            if (!(v instanceof Widgets.Pill)) continue;
            boolean can = v.getVisibility() == VISIBLE && v.isEnabled();
            taps.place(v, can ? word((Widgets.Pill) v) : null, new int[]{v.getLeft(), v.getTop(), v.getRight(), v.getBottom()}, now);
        }
    }

    @Override
    public boolean dispatchTouchEvent(MotionEvent e) {
        if (taps.takes(e.getActionMasked(), e.getX(), e.getY(), e.getEventTime())) {
            passed = true;
            return super.dispatchTouchEvent(e);
        }
        if (passed && e.getActionMasked() != MotionEvent.ACTION_DOWN) {
            // whoever has it already hears that nothing comes of it
            MotionEvent c = MotionEvent.obtain(e);
            c.setAction(MotionEvent.ACTION_CANCEL);
            super.dispatchTouchEvent(c);
            c.recycle();
        }
        passed = false;
        // swallowed, not passed on: it was not meant for what lies behind it either
        return true;
    }
}
