package android.widget;

/** Nothing rolls on by itself here. */
public class OverScroller {
    public OverScroller(android.content.Context c) {
    }

    public boolean isFinished() {
        return true;
    }

    public void forceFinished(boolean b) {
    }

    public boolean computeScrollOffset() {
        return false;
    }

    public int getCurrY() {
        return 0;
    }

    public void fling(int a, int b, int c, int d, int e, int f, int g, int h) {
    }
}
