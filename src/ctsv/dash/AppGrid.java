package ctsv.dash;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.Drawable;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewTreeObserver;
import android.widget.AdapterView;
import android.widget.GridView;

/** The grid of the All Apps page. In "My order" an app that is held comes off the page and follows the finger. */
final class AppGrid extends GridView {
    interface Host {
        /** the page is in "My order" and nothing else goes on */
        boolean mayDrag();

        void lifted();

        void moved(int from, int to);

        void dropped(int at);
    }

    static final int COLUMNS = 6;
    /** while one is in the air the others step back */
    static final float BACK = 0.5f;
    private static final float ICON = 35f, RING = 52f, EDGE = 56f, SCROLL = 7f;
    private final Paint disc = new Paint(Paint.ANTI_ALIAS_FLAG), line = Ui.stroke(1.5f, 0);
    private final RectF place = new RectF();
    private final Host host;
    /** the place of the app in the air, or -1 */
    private int held = -1;
    private Drawable air;
    private float x, y;

    AppGrid(Context c, Host host) {
        super(c);
        this.host = host;
        setNumColumns(COLUMNS);
        setStretchMode(STRETCH_COLUMN_WIDTH);
        setVerticalSpacing(Ui.px(10f));
        setSelector(new ColorDrawable(Color.TRANSPARENT));
        setVerticalScrollBarEnabled(false);
        setOverScrollMode(OVER_SCROLL_NEVER);
        setOnItemLongClickListener(new AdapterView.OnItemLongClickListener() {
            @Override
            public boolean onItemLongClick(AdapterView<?> p, View v, int i, long id) {
                return AppGrid.this.host.mayDrag() && lift(v, i);
            }
        });
    }

    boolean dragging() {
        return held >= 0;
    }

    /** Is this the place that is empty because its app is in the air? */
    boolean empty(int i) {
        return i == held;
    }

    private boolean lift(View v, int i) {
        // only its icon moves: the cell itself stays with the grid, which uses it again for others
        Widgets.AppCell from = (Widgets.AppCell) v;
        air = from.icon;
        held = i;
        v.setPressed(false);
        for (int k = 0; k < getChildCount(); k++) getChildAt(k).setAlpha(getChildAt(k) == v ? 0f : BACK);
        performHapticFeedback(android.view.HapticFeedbackConstants.LONG_PRESS);
        MotionEvent e = MotionEvent.obtain(0L, 0L, MotionEvent.ACTION_CANCEL, x, y, 0);
        super.onTouchEvent(e);
        e.recycle();
        postOnAnimation(creep);
        invalidate();
        host.lifted();
        return true;
    }

    @Override
    public boolean dispatchTouchEvent(MotionEvent e) {
        x = e.getX();
        y = e.getY();
        return super.dispatchTouchEvent(e);
    }

    @Override
    public boolean onInterceptTouchEvent(MotionEvent e) {
        return held >= 0 || super.onInterceptTouchEvent(e);
    }

    @Override
    public boolean onTouchEvent(MotionEvent e) {
        if (held < 0) return super.onTouchEvent(e);
        int what = e.getActionMasked();
        if (what == MotionEvent.ACTION_MOVE) follow();
        else if (what == MotionEvent.ACTION_UP || what == MotionEvent.ACTION_CANCEL) drop();
        return true;
    }

    /** The place under the middle of the app in the air. Between two rows and beside the last app it is the nearest one. */
    private int under() {
        View first = getChildAt(0);
        if (first == null) return held;
        float wide = getWidth() / (float) COLUMNS, high = first.getHeight() + getVerticalSpacing();
        int col = Math.max(0, Math.min(COLUMNS - 1, (int) (x / wide)));
        // the icon it is closest to: their middles are 34 below the tops of the cells
        int row = (int) Math.floor((y - first.getTop() - 34f * Ui.s) / high + 0.5f);
        int at = getFirstVisiblePosition() + row * COLUMNS + col;
        return Math.max(0, Math.min(getCount() - 1, at));
    }

    private void follow() {
        invalidate();
        int to = under();
        if (to == held) return;
        int from = held;
        held = to;
        host.moved(from, to);
        glide(from, to);
    }

    /** The others make room: each one that got a new place slides there from its old one. */
    private void glide(final int from, final int to) {
        getViewTreeObserver().addOnPreDrawListener(new ViewTreeObserver.OnPreDrawListener() {
            @Override
            public boolean onPreDraw() {
                getViewTreeObserver().removeOnPreDrawListener(this);
                View one = getChildAt(0);
                if (one == null) return true;
                float wide = getWidth() / (float) COLUMNS, high = one.getHeight() + getVerticalSpacing();
                for (int k = 0; k < getChildCount(); k++) {
                    int i = getFirstVisiblePosition() + k;
                    if (i == to || i < Math.min(from, to) || i > Math.max(from, to)) continue;
                    int was = from < to ? i + 1 : i - 1;
                    View v = getChildAt(k);
                    v.animate().cancel();
                    v.setTranslationX((was % COLUMNS - i % COLUMNS) * wide);
                    v.setTranslationY((was / COLUMNS - i / COLUMNS) * high);
                    v.animate().translationX(0f).translationY(0f).setStartDelay(0).setDuration(Ui.d(170));
                }
                return true;
            }
        });
    }

    /** At the upper and lower edge the page moves on under the finger. */
    private final Runnable creep = new Runnable() {
        @Override
        public void run() {
            if (held < 0) return;
            float edge = EDGE * Ui.s;
            int by = y < edge ? -1 : y > getHeight() - edge ? 1 : 0;
            if (by != 0 && canScrollList(by)) {
                scrollListBy(Math.round(by * SCROLL * Ui.s));
                follow();
            }
            postOnAnimation(this);
        }
    };

    private void drop() {
        int at = held;
        held = -1;
        removeCallbacks(creep);
        // the grid still thinks of the cell he touched first as pressed, wherever that one is now
        setPressed(false);
        for (int i = 0; i < getChildCount(); i++) {
            getChildAt(i).setPressed(false);
            getChildAt(i).setAlpha(1f);
        }
        View v = getChildAt(at - getFirstVisiblePosition());
        if (v != null) {
            // the icon's middle is 34 below the top of its cell
            v.setTranslationX(x - v.getLeft() - v.getWidth() / 2f);
            v.setTranslationY(y - v.getTop() - 34f * Ui.s);
            v.animate().translationX(0f).translationY(0f).setStartDelay(0).setDuration(Ui.d(150));
        }
        air = null;
        invalidate();
        host.dropped(at);
    }

    @Override
    protected void dispatchDraw(Canvas c) {
        super.dispatchDraw(c);
        if (air != null) carried(c);
        SoftEdge.over(c, this, true);
    }

    /** The app in the air, and where it would land. */
    private void carried(Canvas c) {
        c.save();
        c.scale(Ui.s, Ui.s);
        line.setColor(Theme.cur.acc);
        // where it would land: 4 around the icon's own square
        View v = getChildAt(held - getFirstVisiblePosition());
        if (v != null) {
            float px = v.getLeft() / Ui.s + 43f, py = v.getTop() / Ui.s + 2f;
            place.set(px, py, px + 64f, py + 64f);
            c.drawRoundRect(place, 16f, 16f, line);
        }
        float cx = x / Ui.s, cy = y / Ui.s;
        disc.setColor(0x99000000);
        c.drawCircle(cx, cy, RING, disc);
        c.drawCircle(cx, cy, RING, line);
        air.setAlpha(255);
        air.setBounds(Math.round(cx - ICON), Math.round(cy - ICON), Math.round(cx + ICON), Math.round(cy + ICON));
        air.draw(c);
        c.restore();
    }
}
