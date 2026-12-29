package android.graphics.drawable;

public class InsetDrawable extends Drawable {
    public InsetDrawable(Drawable d, int left, int top, int right, int bottom) {
    }

    public boolean getPadding(android.graphics.Rect r) {
        return true;
    }
}
