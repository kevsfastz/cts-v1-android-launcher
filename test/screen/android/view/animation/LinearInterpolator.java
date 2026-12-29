package android.view.animation;

public class LinearInterpolator implements android.animation.TimeInterpolator {
    public float getInterpolation(float t) {
        return t;
    }
}
