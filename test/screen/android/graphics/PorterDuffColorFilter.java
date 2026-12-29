package android.graphics;

public class PorterDuffColorFilter extends ColorFilter {
    public final int c;

    public PorterDuffColorFilter(int c, PorterDuff.Mode m) {
        this.c = c;
    }
}
