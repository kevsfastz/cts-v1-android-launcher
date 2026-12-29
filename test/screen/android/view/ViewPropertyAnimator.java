package android.view;

public class ViewPropertyAnimator {
    final View v;

    ViewPropertyAnimator(View v) {
        this.v = v;
    }

    public void cancel() {
    }

    public ViewPropertyAnimator scaleX(float x) {
        v.sx = x;
        return this;
    }

    public ViewPropertyAnimator scaleY(float y) {
        v.sy = y;
        return this;
    }

    public ViewPropertyAnimator alpha(float a) {
        v.alpha = a;
        return this;
    }

    public ViewPropertyAnimator setDuration(long d) {
        return this;
    }

    public ViewPropertyAnimator translationX(float x) {
        v.tx = x;
        return this;
    }

    public ViewPropertyAnimator translationY(float y) {
        v.ty = y;
        return this;
    }

    public ViewPropertyAnimator setStartDelay(long d) {
        return this;
    }

    public ViewPropertyAnimator setInterpolator(android.animation.TimeInterpolator i) {
        return this;
    }

    /** here it is over at once */
    public ViewPropertyAnimator withEndAction(Runnable r) {
        v.post(r);
        return this;
    }

    public ViewPropertyAnimator withLayer() {
        return this;
    }
}
