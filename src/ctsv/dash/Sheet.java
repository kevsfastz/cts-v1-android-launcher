package ctsv.dash;

import android.content.Context;
import android.graphics.Canvas;
import android.view.MotionEvent;
import android.view.VelocityTracker;
import android.view.View;
import android.view.ViewConfiguration;
import android.widget.OverScroller;

/**
 * A page that draws itself, in 1024 x 600. While it draws it says which places can be tapped. A tap is down and up on the same
 * place. It draws again only when what it shows is something else, see show().
 */
abstract class Sheet extends View implements Spots.Has {
    private static final int NONE = Integer.MIN_VALUE, MOST = 120;
    /** x, y, width, height of what can be tapped, as it was drawn last, and which one it is */
    private final float[] place = new float[MOST * 4];
    private final int[] which = new int[MOST];
    private int used, down = NONE;
    private String shown = "";

    Sheet(Context c) {
        super(c);
    }

    /** top, bottom: the part that can be seen. */
    abstract void draw(Canvas c, float top, float bottom);

    /** One of the places that spot() was called for. */
    void tapped(int id) {
    }

    /** Whatever the picture is made of, as one text: another one is drawn. */
    final void show(String what) {
        if (what.equals(shown)) return;
        shown = what;
        invalidate();
    }

    /** This can be tapped. True = the finger is on it now. */
    final boolean spot(float x, float y, float w, float h, int id) {
        if (used < MOST) {
            place[used * 4] = x;
            place[used * 4 + 1] = y;
            place[used * 4 + 2] = w;
            place[used * 4 + 3] = h;
            which[used++] = id;
        }
        return id == down;
    }

    @Override
    public void spots(Spots to) {
        float up = getScrollY() / Ui.s;
        for (int i = 0; i < used; i++) to.add(getClass().getSimpleName() + " " + which[i], place[i * 4], place[i * 4 + 1] - up, place[i * 4 + 2], place[i * 4 + 3]);
    }

    @Override
    protected void onDraw(Canvas c) {
        c.scale(Ui.s, Ui.s);
        used = 0;
        float top = getScrollY() / Ui.s;
        draw(c, top, top + getHeight() / Ui.s);
    }

    private int at(MotionEvent e) {
        return at(e.getX(), e.getY());
    }

    private int at(float px, float py) {
        float x = px / Ui.s, y = (py + getScrollY()) / Ui.s;
        for (int i = used - 1; i >= 0; i--)
            if (x >= place[i * 4] && x < place[i * 4] + place[i * 4 + 2] && y >= place[i * 4 + 1] && y < place[i * 4 + 1] + place[i * 4 + 3]) return which[i];
        return NONE;
    }

    /** Something that can be tapped stands there. In pixels of this view, as it is seen. */
    final boolean takes(float x, float y) {
        return at(x, y) != NONE;
    }

    final void letGo() {
        if (down == NONE) return;
        down = NONE;
        invalidate();
    }

    @Override
    public boolean onTouchEvent(MotionEvent e) {
        switch (e.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                down = at(e);
                if (down != NONE) invalidate();
                return down != NONE;
            case MotionEvent.ACTION_MOVE:
                if (down != NONE && at(e) != down) letGo();
                return true;
            case MotionEvent.ACTION_UP:
                int i = at(e);
                boolean tap = i != NONE && i == down;
                letGo();
                if (tap) tapped(i);
                return true;
            default:
                letGo();
                return true;
        }
    }

    /** A sheet that is longer than its place. It fades out at the end like the app grid, and shows where one is in it. */
    abstract static class Roll extends Sheet {
        private static final float BAR = 4f;
        private final OverScroller scroller;
        private final int slop, fling;
        private VelocityTracker speed;
        private float from, last;
        private boolean moves;
        /** where the bar stands, from the left of this view; under 0 = there is none */
        float barX = -1f;

        Roll(Context c) {
            super(c);
            scroller = new OverScroller(c);
            slop = ViewConfiguration.get(c).getScaledTouchSlop();
            fling = ViewConfiguration.get(c).getScaledMinimumFlingVelocity();
            setOverScrollMode(OVER_SCROLL_NEVER);
        }

        /** How long it is now. */
        abstract float high();

        @Override
        protected int computeVerticalScrollRange() {
            return Math.max(getHeight(), Ui.px(high()));
        }

        private int most() {
            return Math.max(0, Ui.px(high()) - getHeight());
        }

        /** It has become shorter, perhaps. */
        final void settle() {
            if (getScrollY() <= most()) return;
            scroller.forceFinished(true);
            scrollTo(0, most());
        }

        final void top() {
            scroller.forceFinished(true);
            scrollTo(0, 0);
        }

        final void to(float y) {
            scroller.forceFinished(true);
            scrollTo(0, Math.max(0, Math.min(most(), Ui.px(y))));
        }

        /** The same, but to be followed with the eyes. */
        final void glide(float y) {
            int to = Math.max(0, Math.min(most(), Ui.px(y))), from = getScrollY();
            scroller.forceFinished(true);
            scroller.startScroll(0, from, 0, to - from, (int) Ui.d(260));
            postInvalidateOnAnimation();
        }

        final boolean rolls() {
            return moves || !scroller.isFinished();
        }

        @Override
        protected void onDraw(Canvas c) {
            int save = c.save();
            super.onDraw(c);
            c.restoreToCount(save);
            int most = most(), y = getScrollY();
            if (most == 0) return;
            if (barX >= 0f) {
                float all = computeVerticalScrollRange(), h = getHeight() - Ui.px(16f), len = Math.max(Ui.px(40f), h * getHeight() / all);
                c.save();
                c.scale(Ui.s, Ui.s);
                Ink.round(c, barX, 8f + (y + (h - len) * y / most) / Ui.s, BAR, len / Ui.s, 2f, 0x57ffffff);
                c.restore();
            }
            SoftEdge.draw(c, 0f, y, getWidth(), y + getHeight(), y, most - y);
        }

        @Override
        public void computeScroll() {
            if (!scroller.computeScrollOffset()) return;
            scrollTo(0, scroller.getCurrY());
            postInvalidateOnAnimation();
        }

        @Override
        public boolean onTouchEvent(MotionEvent e) {
            if (speed == null) speed = VelocityTracker.obtain();
            speed.addMovement(e);
            switch (e.getActionMasked()) {
                case MotionEvent.ACTION_DOWN:
                    // a finger on a list that still rolls stops it, and is no tap
                    moves = !scroller.isFinished();
                    scroller.forceFinished(true);
                    from = last = e.getY();
                    if (!moves) super.onTouchEvent(e);
                    return true;
                case MotionEvent.ACTION_MOVE:
                    if (!moves && Math.abs(e.getY() - from) > slop) {
                        moves = true;
                        last = e.getY();
                        letGo();
                    }
                    if (moves) {
                        int to = Math.max(0, Math.min(most(), Math.round(getScrollY() + last - e.getY())));
                        last = e.getY();
                        scrollTo(0, to);
                    } else super.onTouchEvent(e);
                    return true;
                default:
            }
            speed.computeCurrentVelocity(1000);
            float v = speed.getYVelocity();
            boolean rolled = moves;
            // before the tap: it may take this list off the screen, and then Android ends the touch a second time
            moves = false;
            speed.recycle();
            speed = null;
            if (e.getActionMasked() != MotionEvent.ACTION_UP) letGo();
            else if (!rolled) super.onTouchEvent(e);
            else if (Math.abs(v) > fling && most() > 0) {
                scroller.fling(0, getScrollY(), 0, -Math.round(v), 0, 0, 0, most());
                postInvalidateOnAnimation();
            }
            return true;
        }
    }
}
