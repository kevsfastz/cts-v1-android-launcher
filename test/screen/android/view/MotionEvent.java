package android.view;

public class MotionEvent {
    public static final int ACTION_DOWN = 0, ACTION_UP = 1, ACTION_MOVE = 2, ACTION_CANCEL = 3;
    public int a;
    public float x, y;

    public MotionEvent(int a, float x, float y) {
        this.a = a;
        this.x = x;
        this.y = y;
    }

    public static MotionEvent obtain(MotionEvent e) {
        return new MotionEvent(e.a, e.x, e.y);
    }

    public void offsetLocation(float dx, float dy) {
        x += dx;
        y += dy;
    }

    public void setAction(int k) {
        a = k;
    }

    public void recycle() {
    }

    public long getEventTime() {
        return android.os.SystemClock.uptimeMillis();
    }

    public int getAction() {
        return a;
    }

    public int getActionMasked() {
        return a;
    }

    public float getRawX() {
        return x;
    }

    public float getRawY() {
        return y;
    }

    public float getX() {
        return x;
    }

    public float getY() {
        return y;
    }

    MotionEvent by(float dx, float dy) {
        return new MotionEvent(a, x - dx, y - dy);
    }

    MotionEvent as(int k) {
        return new MotionEvent(k, x, y);
    }
}
