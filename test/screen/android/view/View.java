package android.view;

import android.content.Context;
import android.graphics.*;
import android.os.*;

public class View {
    public static final int VISIBLE = 0, INVISIBLE = 4, GONE = 8, LAYER_TYPE_NONE = 0, LAYER_TYPE_HARDWARE = 2, OVER_SCROLL_NEVER = 2;

    public interface OnClickListener {
        void onClick(View v);
    }
    private final Context c;
    private int vis;
    float alpha = 1f;
    int w, h, left, top;
    public ViewGroup parent;
    ViewGroup.LayoutParams lp;
    public interface OnFocusChangeListener {
        void onFocusChange(View v, boolean on);
    }
    private OnFocusChangeListener focuses;

    public void setOnFocusChangeListener(OnFocusChangeListener l) {
        focuses = l;
    }

    public void setFocusableInTouchMode(boolean b) {
    }

    public int getLeft() {
        return left;
    }

    public int getTop() {
        return top;
    }

    public int getRight() {
        return left + w;
    }

    public int getBottom() {
        return top + h;
    }

    public void computeScroll() {
    }
    private OnClickListener click;
    private boolean clickable, enabled = true, pressed, focus;
    private int back, scrollY;
    public int layer;
    public float tx, ty;
    private static final Handler H = new Handler(Looper.getMainLooper());

    /** how often each class was told to draw again, and drew */
    public static final java.util.TreeMap<String, int[]> count = new java.util.TreeMap<>();

    /** how often the views of this class were drawn */
    public static int drawn(String name) {
        int[] a = count.get("ctsv.dash." + name);
        return a == null ? 0 : a[1];
    }
    boolean dirty = true;
    static boolean again;

    public View(Context c) {
        this.c = c;
    }

    private int[] n() {
        int[] a = count.get(getClass().getName());
        if (a == null) count.put(getClass().getName(), a = new int[3]);
        return a;
    }

    public Context getContext() {
        return c;
    }

    public void setVisibility(int v) {
        if (v != vis) {
            vis = v;
            dirty = true;
        }
    }

    public int getVisibility() {
        return vis;
    }

    public void setAlpha(float a) {
        alpha = a;
        n()[2]++;
    }

    public float getAlpha() {
        return alpha;
    }
    public float sx = 1, sy = 1, px, py;

    public void setScaleX(float s) {
        sx = s;
    }

    public void setScaleY(float s) {
        sy = s;
    }

    public void setPivotX(float x) {
        px = x;
    }

    public void setPivotY(float y) {
        py = y;
    }

    public ViewPropertyAnimator animate() {
        return new ViewPropertyAnimator(this);
    }

    public void invalidate() {
        dirty = true;
        n()[0]++;
    }

    public void postInvalidateOnAnimation() {
        invalidate();
    }

    public boolean post(Runnable r) {
        return postDelayed(r, 0);
    }

    public boolean postDelayed(Runnable r, long ms) {
        return H.postDelayed(r, ms);
    }

    public void postOnAnimation(Runnable r) {
        H.postDelayed(r, 16);
    }

    public boolean removeCallbacks(Runnable r) {
        H.removeCallbacks(r);
        return true;
    }

    public void setLayerType(int t, Paint p) {
        layer = t;
    }

    public int getLayerType() {
        return layer;
    }

    public void buildLayer() {
    }

    public boolean isOpaque() {
        return false;
    }

    public void setTranslationX(float x) {
        tx = x;
    }

    public void setTranslationY(float y) {
        ty = y;
    }

    public float getTranslationX() {
        return tx;
    }

    public boolean isShown() {
        View v = this;
        while (v != null) {
            if (v.vis != VISIBLE) return false;
            if (v.root) return true;
            v = v.parent;
        }
        return false;
    }
    public static int window = VISIBLE;

    public int getWindowVisibility() {
        return window;
    }

    protected void onWindowVisibilityChanged(int v) {
    }

    public int getWidth() {
        return w;
    }

    public int getHeight() {
        return h;
    }

    public void setOnClickListener(OnClickListener l) {
        click = l;
        clickable = true;
    }

    public void setClickable(boolean b) {
        clickable = b;
    }

    public void setEnabled(boolean b) {
        enabled = b;
    }

    public boolean isEnabled() {
        return enabled;
    }

    public boolean isPressed() {
        return pressed;
    }

    public boolean performClick() {
        if (click == null) return false;
        click.onClick(this);
        return true;
    }

    public void setBackgroundColor(int col) {
        back = col;
    }

    public boolean isAttachedToWindow() {
        View v = this;
        while (v.parent != null) v = v.parent;
        return v.root;
    }
    public boolean root;

    protected void onAttachedToWindow() {
    }

    protected void onDetachedFromWindow() {
    }

    public boolean hasOverlappingRendering() {
        return true;
    }

    private static View focused;

    /** one of them has it, as on the glass */
    public boolean requestFocus() {
        if (focused == this) return true;
        View was = focused;
        focused = this;
        focus = true;
        if (was != null) {
            was.focus = false;
            if (was.focuses != null) was.focuses.onFocusChange(was, false);
        }
        if (focuses != null) focuses.onFocusChange(this, true);
        return true;
    }

    public boolean hasFocus() {
        return focus;
    }

    public Object getWindowToken() {
        return this;
    }

    public ViewGroup.LayoutParams getLayoutParams() {
        return lp;
    }

    public void setLayoutParams(ViewGroup.LayoutParams p) {
        lp = p;
        if (parent != null) parent.layout();
    }

    protected void setMeasuredDimension(int a, int b) {
        w = a;
        h = b;
    }

    protected void onMeasure(int a, int b) {
    }

    public void measureNow() {
        onMeasure(0, 0);
    }

    protected void drawableStateChanged() {
    }

    public int getScrollY() {
        return scrollY;
    }

    public void scrollTo(int x, int y) {
        scrollY = y;
    }

    protected int computeVerticalScrollRange() {
        return h;
    }

    protected int computeVerticalScrollExtent() {
        return h;
    }

    protected int computeVerticalScrollOffset() {
        return scrollY;
    }

    public void setVerticalScrollBarEnabled(boolean b) {
    }

    public void setOverScrollMode(int n) {
    }

    public void setPadding(int a, int b, int c, int d) {
    }

    public int getPaddingLeft() {
        return 0;
    }

    public int getPaddingTop() {
        return 0;
    }

    public int getPaddingRight() {
        return 0;
    }

    public int getPaddingBottom() {
        return 0;
    }

    public void place(int l, int t, int a, int b) {
        left = l;
        top = t;
        w = a;
        h = b;
    }

    public int leftAt() {
        return left;
    }

    public int topAt() {
        return top;
    }

    /** a frame: only what was told to draws again, as the graphics chip keeps the rest */
    public boolean drawNow(Canvas cv, boolean all) {
        if (vis != VISIBLE || alpha <= 0f) return false;
        boolean did = false;
        if (cv != null) {
            cv.save();
            cv.translate(left + tx, top + ty);
            if (sx != 1f) cv.scale(sx, sy, px, py);
            cv.clipRect(0, 0, w, h);
            cv.fade(alpha);
            cv.translate(0, -scrollY);
        }
        if (all || dirty) {
            dirty = false;
            n()[1]++;
            did = true;
            Canvas k = cv != null ? cv : Canvas.nowhere();
            k.save();
            if (back != 0) {
                Paint p = new Paint();
                p.setColor(back);
                k.drawRect(0, scrollY, w, scrollY + h, p);
            }
            onDraw(k);
            k.restore();
        }
        did |= children(cv, all);
        if (cv != null) {
            cv.unfade();
            cv.restore();
        }
        return did;
    }

    protected boolean children(Canvas cv, boolean all) {
        return false;
    }

    protected void onDraw(Canvas c) {
    }

    public boolean onTouchEvent(MotionEvent e) {
        if (!clickable || !enabled) return clickable;
        if (e.a == 0) {
            pressed = true;
            drawableStateChanged();
        } else if (e.a == 1) {
            boolean in = pressed && e.x >= 0 && e.y >= 0 && e.x < w && e.y < h;
            pressed = false;
            drawableStateChanged();
            if (in) performClick();
        } else if (e.a == 3) pressed = false;
        return true;
    }

    public boolean dispatchTouchEvent(MotionEvent e) {
        return onTouchEvent(e);
    }

    public boolean touch(MotionEvent e) {
        return dispatchTouchEvent(e);
    }
}
