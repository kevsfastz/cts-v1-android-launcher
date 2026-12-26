package android.view;

import android.content.Context;
import android.graphics.Canvas;
import java.util.ArrayList;

public class ViewGroup extends View {
    public static class LayoutParams {
        public static final int MATCH_PARENT = -1;
        public int width, height;
        public LayoutParams(int w, int h) {
            width = w;
            height = h;
        }
    }

    public static class MarginLayoutParams extends LayoutParams {
        public int leftMargin, topMargin;
        public MarginLayoutParams(int w, int h) {
            super(w, h);
        }
    }
    protected final ArrayList<View> kids = new ArrayList<>();
    private View target;

    public ViewGroup(Context c) {
        super(c);
    }

    public void addView(View v) {
        addView(v, new MarginLayoutParams(-1, -1));
    }

    public void addView(View v, LayoutParams p) {
        addView(v, -1, p);
    }

    public void addView(View v, int at, LayoutParams p) {
        if (v.parent != null) throw new IllegalStateException("The specified child already has a parent. You must call removeView() on the child's parent first.");
        v.parent = this;
        v.lp = p;
        if (at < 0) kids.add(v);
        else kids.add(at, v);
        layout();
        if (isAttachedToWindow()) attach(v, true);
    }

    private static void attach(View v, boolean on) {
        if (on) v.onAttachedToWindow();
        else v.onDetachedFromWindow();
        if (v instanceof ViewGroup) for (View k : new ArrayList<>(((ViewGroup) v).kids)) attach(k, on);
    }

    public void removeView(View v) {
        boolean was = isAttachedToWindow();
        if (!kids.remove(v)) return;
        if (target == v) target = null;
        v.parent = null;
        if (was) attach(v, false);
    }

    public void removeAllViews() {
        while (!kids.isEmpty()) removeView(kids.get(kids.size() - 1));
    }

    public void removeViewAt(int i) {
        removeView(kids.get(i));
    }

    public int getChildCount() {
        return kids.size();
    }

    public View getChildAt(int i) {
        return kids.get(i);
    }

    @Override public void place(int l, int t, int a, int b) {
        super.place(l, t, a, b);
        layout();
    }

    public void layout() {
        for (View v : kids) {
            LayoutParams p = v.lp;
            int l = p instanceof MarginLayoutParams ? ((MarginLayoutParams) p).leftMargin : 0, t = p instanceof MarginLayoutParams ? ((MarginLayoutParams) p).topMargin : 0;
            v.place(l, t, p.width < 0 ? getWidth() - l : p.width, p.height < 0 ? getHeight() - t : p.height);
        }
    }

    @Override protected boolean children(Canvas c, boolean all) {
        boolean did = false;
        for (View v : new ArrayList<>(kids)) did |= v.drawNow(c, all);
        // what somebody paints over them
        if (c != null) dispatchDraw(c);
        return did;
    }

    protected void dispatchDraw(Canvas c) {
    }

    public boolean onInterceptTouchEvent(MotionEvent e) {
        return false;
    }

    public int indexOfChild(View v) {
        return kids.indexOf(v);
    }

    @Override public boolean dispatchTouchEvent(MotionEvent e) {
        if (e.a == 0) {
            target = null;
            if (!onInterceptTouchEvent(e)) for (int i = kids.size() - 1; i >= 0; i--) {
                View v = kids.get(i);
                if (v.getVisibility() != VISIBLE || e.x < v.left || e.y < v.top || e.x >= v.left + v.w || e.y >= v.top + v.h) continue;
                if (v.touch(e.by(v.left, v.top))) {
                    target = v;
                    return true;
                }
            }
            return onTouchEvent(e);
        }
        if (target != null) {
            if (onInterceptTouchEvent(e)) {
                View t = target;
                target = null;
                t.touch(e.as(3).by(t.left, t.top));
                return true;
            }
            View t = target;
            if (e.a != 2) target = null;
            return t.touch(e.by(t.left, t.top));
        }
        return onTouchEvent(e);
    }
}
