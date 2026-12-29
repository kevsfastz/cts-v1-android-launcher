package android.widget;

/** Nothing rolls on by itself here; where it is sent it is at once. */
public class OverScroller {
    private int to;
    private boolean goes;

    public void startScroll(int x, int y, int dx, int dy, int ms) {
        to = y + dy;
        goes = dy != 0;
    }

    public OverScroller(android.content.Context c) {
    }

    public boolean isFinished() {
        return !goes;
    }

    public void forceFinished(boolean b) {
        goes = false;
    }

    public boolean computeScrollOffset() {
        boolean was = goes;
        goes = false;
        return was;
    }

    public int getCurrY() {
        return to;
    }

    public void fling(int a, int b, int c, int d, int e, int f, int g, int h) {
    }
}
