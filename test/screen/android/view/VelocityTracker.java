package android.view;

/** The speed over the last tenth of a second. */
public class VelocityTracker {
    private final java.util.ArrayList<float[]> l = new java.util.ArrayList<>();
    private float y;

    public static VelocityTracker obtain() {
        return new VelocityTracker();
    }

    public void addMovement(MotionEvent e) {
        l.add(new float[]{e.getEventTime(), e.getY()});
    }

    public void clear() {
        l.clear();
    }

    public void computeCurrentVelocity(int n) {
        y = 0;
        if (l.size() < 2) return;
        float[] b = l.get(l.size() - 1), a = b;
        for (float[] x : l) if (b[0] - x[0] <= 100) {
            a = x;
            break;
        }
        if (b[0] > a[0]) y = (b[1] - a[1]) * n / (b[0] - a[0]);
    }

    public float getYVelocity() {
        return y;
    }

    public void recycle() {
    }
}
