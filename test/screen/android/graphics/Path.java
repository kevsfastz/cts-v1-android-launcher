package android.graphics;

import java.awt.geom.*;

public class Path {
    public enum Direction {
        CW
    }
    final Path2D.Float p = new Path2D.Float();

    public void moveTo(float x, float y) {
        p.moveTo(x, y);
    }

    public void lineTo(float x, float y) {
        p.lineTo(x, y);
    }

    public void quadTo(float a, float b, float x, float y) {
        p.quadTo(a, b, x, y);
    }

    public void close() {
        p.closePath();
    }

    public void rewind() {
        p.reset();
    }

    public boolean isEmpty() {
        return p.getCurrentPoint() == null;
    }

    public void addRoundRect(RectF r, float a, float b, Direction d) {
        p.append(new RoundRectangle2D.Float(r.left, r.top, r.width(), r.height(), 2 * a, 2 * b), false);
    }
}
