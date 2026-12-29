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

    /** two and two numbers for each corner, from the upper left one around */
    public void addRoundRect(RectF r, float[] k, Direction d) {
        p.moveTo(r.left + k[0], r.top);
        p.lineTo(r.right - k[2], r.top);
        p.quadTo(r.right, r.top, r.right, r.top + k[3]);
        p.lineTo(r.right, r.bottom - k[5]);
        p.quadTo(r.right, r.bottom, r.right - k[4], r.bottom);
        p.lineTo(r.left + k[6], r.bottom);
        p.quadTo(r.left, r.bottom, r.left, r.bottom - k[7]);
        p.lineTo(r.left, r.top + k[1]);
        p.quadTo(r.left, r.top, r.left + k[0], r.top);
        p.closePath();
    }

    public void addRoundRect(RectF r, float a, float b, Direction d) {
        p.append(new RoundRectangle2D.Float(r.left, r.top, r.width(), r.height(), 2 * a, 2 * b), false);
    }
}
