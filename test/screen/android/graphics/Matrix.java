package android.graphics;

public class Matrix {
    public enum ScaleToFit {
        FILL
    }

    public boolean setRectToRect(RectF from, RectF to, ScaleToFit how) {
        return true;
    }

    public void setScale(float x, float y) {
    }

    public boolean postTranslate(float x, float y) {
        return true;
    }

    public void setTranslate(float x, float y) {
    }

    public boolean preScale(float x, float y) {
        return true;
    }
}
