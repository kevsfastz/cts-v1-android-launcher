package android.widget;

import android.view.*;
import java.util.ArrayList;

public abstract class AbsListView extends AdapterView<BaseAdapter> {
    public interface OnScrollListener {
        int SCROLL_STATE_IDLE = 0;
        void onScrollStateChanged(AbsListView v, int s);
        void onScroll(AbsListView v, int a, int b, int c);
    }
    protected BaseAdapter ad;
    protected int first, cols = 1, gapX, gapY;
    private float dx, dy;
    private int down = -1;

    public AbsListView(android.content.Context c) {
        super(c);
    }

    public void setSelector(Object d) {
    }

    public void setCacheColorHint(int c) {
    }

    public void setOnScrollListener(OnScrollListener l) {
    }

    public void setAdapter(BaseAdapter a) {
        ad = a;
        a.of = this;
        fill();
    }

    public int getCount() {
        return ad.getCount();
    }

    public BaseAdapter getAdapter() {
        return ad;
    }

    public void setSelection(int i) {
        first = Math.max(0, i / cols * cols);
        fill();
    }

    public int getFirstVisiblePosition() {
        return first;
    }

    public int getLastVisiblePosition() {
        return first + kids.size() - 1;
    }

    @Override public void place(int l, int t, int a, int b) {
        super.place(l, t, a, b);
        fill();
    }

    @Override public void layout() {
    }

    private int high() {
        return kids.isEmpty() ? 1 : kids.get(0).getHeight() + gapY;
    }

    @Override protected int computeVerticalScrollRange() {
        return ad == null ? 0 : (ad.getCount() + cols - 1) / cols * high() - gapY;
    }

    @Override protected int computeVerticalScrollExtent() {
        return Math.min(getHeight(), computeVerticalScrollRange());
    }

    @Override protected int computeVerticalScrollOffset() {
        return first / cols * high();
    }

    void fill() {
        if (ad == null || getHeight() == 0) return;
        ArrayList<View> old = new ArrayList<>(kids);
        kids.clear();
        int y = 0, n = ad.getCount();
        if (first >= n) first = 0;
        for (int i = first; i < n && y < getHeight(); ) {
            int hi = 0, x = 0;
            for (int k = 0; k < cols && i < n; k++, i++) {
                View v = ad.getView(i, old.isEmpty() ? null : old.remove(0), this);
                v.parent = this;
                v.measureNow();
                int w = v.getWidth(), h = v.getHeight();
                v.place(x, y, w, h);
                v.invalidate();
                kids.add(v);
                x += w + gapX;
                hi = Math.max(hi, h);
            }
            y += hi + gapY;
        }
    }

    @Override public boolean dispatchTouchEvent(MotionEvent e) {
        if (e.a == 0) {
            dx = e.x;
            dy = e.y;
            down = at(e);
            return true;
        }
        if (e.a == 1 && down >= 0 && at(e) == down && Math.abs(e.y - dy) < 10) item.onItemClick(this, kids.get(down), first + down, 0);
        return true;
    }

    private int at(MotionEvent e) {
        for (int i = 0; i < kids.size(); i++) {
            View v = kids.get(i);
            if (e.x >= v.leftAt() && e.x < v.leftAt() + v.getWidth() && e.y >= v.topAt() && e.y < v.topAt() + v.getHeight()) return i;
        }
        return -1;
    }
}
