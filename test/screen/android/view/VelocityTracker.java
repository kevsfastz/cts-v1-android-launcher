package android.view;

public class VelocityTracker {
    public static VelocityTracker obtain() {
        return new VelocityTracker();
    }

    public void addMovement(MotionEvent e) {
    }

    public void computeCurrentVelocity(int n) {
    }

    public float getYVelocity() {
        return 0;
    }

    public void recycle() {
    }
}
