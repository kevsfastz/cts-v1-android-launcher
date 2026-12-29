package android.graphics;

import java.awt.*;
import java.awt.geom.*;
import java.util.*;

public class Canvas {
    public final Graphics2D g;
    private final ArrayDeque<Object[]> st = new ArrayDeque<>();
    private final ArrayDeque<Float> fades = new ArrayDeque<>();
    private float a = 1f;
    public static final TreeSet<String> cut = new TreeSet<>();

    /** every text that was drawn: text, left, baseline, width, size, clip left, clip right, how strong, how far its top is under the rim of the clip */
    public static ArrayList<Object[]> texts;
    public static ArrayList<String> odd = new ArrayList<>();

    public Canvas(Graphics2D g) {
        this.g = g;
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
    }
    private static Canvas none;

    public static Canvas nowhere() {
        if (none == null) none = new Canvas(new java.awt.image.BufferedImage(8, 8, 2).createGraphics());
        return none;
    }

    public void fade(float x) {
        fades.push(a);
        a *= x;
    }

    public void unfade() {
        a = fades.pop();
    }

    public int save() {
        st.push(new Object[]{g.getTransform(), g.getClip(), null, null});
        return st.size();
    }

    private int layers;

    /** drawn as if there was none */
    public int saveLayer(float l, float t, float r, float b, Paint p) {
        int n = save();
        st.peek()[3] = this;
        layers++;
        return n;
    }

    /** the layers of this fade, until restore() */
    public int saveLayerAlpha(float l, float t, float r, float b, int alpha) {
        int n = save();
        st.peek()[2] = a;
        a *= alpha / 255f;
        return n;
    }

    public Canvas(Bitmap b) {
        this(b.i.createGraphics());
    }

    public void drawOval(RectF r, Paint p) {
        drawOval(r.left, r.top, r.right, r.bottom, p);
    }

    public void drawBitmap(Bitmap b, float x, float y, Paint p) {
        drawBitmap(b, null, new RectF(x, y, x + b.getWidth(), y + b.getHeight()), p);
    }

    public void drawOval(float l, float t, float r, float b, Paint p) {
        put(new Ellipse2D.Float(l, t, r - l, b - t), p);
    }

    public void restore() {
        Object[] o = st.pop();
        g.setTransform((AffineTransform) o[0]);
        g.setClip((Shape) o[1]);
        if (o[2] != null) a = (Float) o[2];
        if (o[3] != null) layers--;
    }

    public void restoreToCount(int n) {
        while (st.size() >= n) restore();
    }

    public void translate(float x, float y) {
        g.translate(x, y);
    }

    public void scale(float x, float y) {
        g.scale(x, y);
    }

    public void scale(float x, float y, float px, float py) {
        g.translate(px, py);
        g.scale(x, y);
        g.translate(-px, -py);
    }

    public void rotate(float d) {
        g.rotate(Math.toRadians(d));
    }

    public void clipRect(float l, float t, float r, float b) {
        g.clip(new Rectangle2D.Float(l, t, r - l, b - t));
    }

    public void clipPath(Path p) {
        g.clip(p.p);
    }

    private void pen(Paint p) {
        int c = p.color, al = Math.round((c >>> 24) * a);
        g.setColor(new java.awt.Color(c >> 16 & 255, c >> 8 & 255, c & 255, Math.max(0, Math.min(255, al))));
    }

    /** every shade that was drawn: left, top, right, bottom on the glass, 1 = its end is below, 1 = the rows fade and nothing is painted over them */
    public static ArrayList<float[]> shades;

    private java.awt.Color seen(int c) {
        return new java.awt.Color(c >> 16 & 255, c >> 8 & 255, c & 255, Math.max(0, Math.min(255, Math.round((c >>> 24) * a))));
    }

    private void put(Shape s, Paint p) {
        Rectangle2D b = s.getBounds2D();
        if (Double.isNaN(b.getX() + b.getY() + b.getWidth() + b.getHeight())) {
            String w = "";
            int n = 0;
            for (StackTraceElement t : new Throwable().getStackTrace()) if (t.getClassName().startsWith("ctsv") && n++ < 4) w += t.getFileName() + ":" + t.getLineNumber() + " ";
            odd.add("not a number in a shape " + w);
        }
        pen(p);
        if (p.shader instanceof LinearGradient) {
            LinearGradient l = (LinearGradient) p.shader;
            g.setPaint(new GradientPaint(l.x0, l.y0, seen(l.from), l.x1, l.y1, seen(l.to)));
            Rectangle2D on = g.getTransform().createTransformedShape(b).getBounds2D();
            if (shades != null) shades.add(new float[]{(float) on.getX(), (float) on.getY(), (float) on.getMaxX(), (float) on.getMaxY(), g.getTransform().getScaleY() < 0 ? 1f : 0f, p.mode != null ? 1f : 0f});
            if (p.mode != null) {
                // it takes away from what is under it: without a layer that is the page itself
                if (layers == 0) odd.add("a fade without a layer");
                return;
            }
        }
        if (p.style == Paint.Style.STROKE) {
            g.setStroke(new BasicStroke(Math.max(0.1f, p.stroke), p.cap == Paint.Cap.ROUND ? 1 : 0, 0));
            g.draw(s);
        } else g.fill(s);
    }

    public void drawColor(int c) {
        Paint p = new Paint();
        p.setColor(c);
        put(new Rectangle2D.Float(-9999, -9999, 19999, 19999), p);
    }

    public void drawRect(RectF r, Paint p) {
        drawRect(r.left, r.top, r.right, r.bottom, p);
    }

    public void drawRect(float l, float t, float r, float b, Paint p) {
        if (r < l && p.style == Paint.Style.FILL) {
            float x = l;
            l = r;
            r = x;
        }
        put(new Rectangle2D.Float(l, t, r - l, b - t), p);
    }

    public void drawRoundRect(RectF r, float x, float y, Paint p) {
        drawRoundRect(r.left, r.top, r.right, r.bottom, x, y, p);
    }

    public void drawRoundRect(float l, float t, float r, float b, float x, float y, Paint p) {
        put(new RoundRectangle2D.Float(l, t, r - l, b - t, 2 * x, 2 * y), p);
    }

    public void drawCircle(float x, float y, float r, Paint p) {
        if (r > 0) put(new Ellipse2D.Float(x - r, y - r, 2 * r, 2 * r), p);
    }

    public void drawLine(float a, float b, float c, float d, Paint p) {
        Paint.Style s = p.style;
        p.style = Paint.Style.STROKE;
        put(new Line2D.Float(a, b, c, d), p);
        p.style = s;
    }

    public void drawLines(float[] f, Paint p) {
        drawLines(f, 0, f.length, p);
    }

    public void drawLines(float[] f, int o, int n, Paint p) {
        for (int i = o; i + 3 < o + n; i += 4) drawLine(f[i], f[i + 1], f[i + 2], f[i + 3], p);
    }

    public void drawArc(RectF r, float from, float sweep, boolean mid, Paint p) {
        put(new Arc2D.Float(r.left, r.top, r.width(), r.height(), -from, -sweep, Arc2D.OPEN), p);
    }

    public void drawPath(Path q, Paint p) {
        put(q.p, p);
    }

    public void drawBitmap(Bitmap b, Rect from, RectF to, Paint p) {
        if (b == null || b.i == null) return;
        java.awt.image.BufferedImage i = b.i;
        float al = a * (p == null ? 1f : (p.color >>> 24) / 255f);
        Composite c = g.getComposite();
        if (p != null && p.filter != null) {
            java.awt.image.BufferedImage n = new java.awt.image.BufferedImage(i.getWidth(), i.getHeight(), 2);
            for (int y = 0; y < i.getHeight(); y++) for (int x = 0; x < i.getWidth(); x++) n.setRGB(x, y, i.getRGB(x, y) & 0xff000000 | p.filter.c & 0xffffff);
            i = n;
        }
        g.setComposite(AlphaComposite.getInstance(3, Math.max(0, Math.min(1, al))));
        AffineTransform t = g.getTransform();
        if (from == null) {
            g.translate(to.left, to.top);
            g.scale(to.width() / i.getWidth(), to.height() / i.getHeight());
            g.drawImage(i, 0, 0, null);
        } else {
            java.awt.image.BufferedImage s = i.getSubimage(from.left, from.top, from.right - from.left, from.bottom - from.top);
            g.translate(to.left, to.top);
            g.scale(to.width() / s.getWidth(), to.height() / s.getHeight());
            g.drawImage(s, 0, 0, null);
        }
        g.setTransform(t);
        g.setComposite(c);
    }

    public void drawText(char[] c, int o, int n, float x, float y, Paint p) {
        drawText(new String(c, o, n), x, y, p);
    }

    public void drawText(String s, float x, float y, Paint p) {
        if (s.isEmpty()) return;
        if (Float.isNaN(x + y)) odd.add("text at not a number: " + s);
        float w = p.measureText(s), left = p.align == Paint.Align.CENTER ? x - w / 2 : p.align == Paint.Align.RIGHT ? x - w : x;
        pen(p);
        if (texts != null) {
            AffineTransform t = g.getTransform();
            Shape cl = g.getClip();
            Rectangle2D k = cl == null ? new Rectangle(-9999, -9999, 19999, 19999) : cl.getBounds2D();
            texts.add(new Object[]{s, t.getTranslateX() + left * t.getScaleX(), t.getTranslateY() + y * t.getScaleY(), w * t.getScaleX(), p.size, t.getTranslateX() + k.getX() * t.getScaleX(), t.getTranslateX() + (k.getX() + k.getWidth()) * t.getScaleX(), a * (p.color >>> 24) / 255f, (float) (y * t.getScaleY() - 0.72 * p.size * t.getScaleY() - k.getY() * t.getScaleY()), p.color});
        }
        Font f = p.font();
        if (p.spacing == 0f) {
            g.setFont(f);
            g.drawString(s, left, y);
            return;
        }
        float at = left + p.spacing * p.size / 2;
        g.setFont(f);
        for (int i = 0; i < s.length(); i++) {
            String q = s.substring(i, i + 1);
            g.drawString(q, at, y);
            at += (float) f.getStringBounds(q, Paint.FRC).getWidth() + p.spacing * p.size;
        }
    }
}
