package android.graphics;

public class LinearGradient extends Shader {
    final float x0, y0, x1, y1;
    final int from, to;

    public LinearGradient(float x0, float y0, float x1, float y1, int from, int to, TileMode m) {
        this.x0 = x0;
        this.y0 = y0;
        this.x1 = x1;
        this.y1 = y1;
        this.from = from;
        this.to = to;
    }
}
