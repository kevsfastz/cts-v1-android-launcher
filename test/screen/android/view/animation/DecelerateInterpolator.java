package android.view.animation;

public class DecelerateInterpolator implements android.animation.TimeInterpolator {
    final float f;

    public DecelerateInterpolator(float f) {
        this.f = f;
    }

    public float getInterpolation(float t) {
        return (float) (1 - Math.pow(1 - t, 2 * f));
    }
}
