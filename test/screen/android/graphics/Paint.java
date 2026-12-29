package android.graphics;

import java.awt.font.*;

public class Paint {
    public static final int ANTI_ALIAS_FLAG = 1, SUBPIXEL_TEXT_FLAG = 128, FILTER_BITMAP_FLAG = 2;

    public enum Align {
        LEFT, CENTER, RIGHT
    }

    public enum Cap {
        ROUND, BUTT
    }

    public enum Join {
        ROUND, MITER
    }

    public void setStrokeJoin(Join j) {
    }

    public Shader getShader() {
        return shader;
    }

    public enum Style {
        STROKE, FILL
    }

    public static class FontMetrics {
        public float ascent = -1.135f, descent = 0.44f, leading;
    }
    static final FontRenderContext FRC = new FontRenderContext(null, true, true);
    float size = 12, stroke, spacing;
    int color = 0xff000000;
    Align align = Align.LEFT;
    Cap cap = Cap.BUTT;
    Style style = Style.FILL;
    Shader shader;
    Typeface face;
    PorterDuffColorFilter filter;
    PorterDuffXfermode mode;
    public static int made, sizeWrong;

    public Paint() {
        made++;
    }

    public Paint(int f) {
        this();
    }

    public void setTextSize(float s) {
        if (!(s > 0)) {
            sizeWrong++;
            return;
        }
        size = s;
    }

    public Paint(Paint p) {
        this();
        size = p.size;
        face = p.face;
        color = p.color;
        align = p.align;
        style = p.style;
        stroke = p.stroke;
        cap = p.cap;
        spacing = p.spacing;
    }

    public Align getTextAlign() {
        return align;
    }

    public float getLetterSpacing() {
        return spacing;
    }

    public boolean hasGlyph(String s) {
        return true;
    }

    public float getTextSize() {
        return size;
    }

    public void setTypeface(Typeface t) {
        face = t;
    }

    public void setColor(int c) {
        color = c;
    }

    public void setAlpha(int a) {
        color = color & 0xffffff | a << 24;
    }

    public void setTextAlign(Align a) {
        align = a;
    }

    public void setStyle(Style s) {
        style = s;
    }

    public void setStrokeWidth(float w) {
        stroke = w;
    }

    public void setStrokeCap(Cap c) {
        cap = c;
    }

    public void setLetterSpacing(float f) {
        spacing = f;
    }

    public void setShader(Shader s) {
        shader = s;
    }

    public void setXfermode(PorterDuffXfermode m) {
        mode = m;
    }

    public void setColorFilter(ColorFilter f) {
        filter = (PorterDuffColorFilter) f;
    }

    public int getColor() {
        return color;
    }

    public void setFilterBitmap(boolean b) {
    }

    public void setDither(boolean b) {
    }

    public void setLinearText(boolean b) {
    }

    public void setMaskFilter(BlurMaskFilter f) {
    }

    public void setSubpixelText(boolean b) {
    }

    public FontMetrics getFontMetrics() {
        return new FontMetrics();
    }

    java.awt.Font font() {
        return (face == null ? Typeface.DEFAULT : face).size(size);
    }

    /** Every letter as wide as whole pixels, the way a radio's letters do not shrink evenly with their size. */
    public static boolean whole;

    public float measureText(String s) {
        if (s.isEmpty()) return 0;
        if (whole) {
            float w = spacing * size * s.codePointCount(0, s.length());
            for (int i = 0; i < s.length(); i++) w += Math.round(font().getStringBounds(s.substring(i, i + 1), FRC).getWidth());
            return w;
        }
        return (float) font().getStringBounds(s, FRC).getWidth() + spacing * size * s.codePointCount(0, s.length());
    }

    public float measureText(char[] c, int a, int n) {
        return measureText(new String(c, a, n));
    }

    public int breakText(String s, boolean f, float max, float[] m) {
        int n = 0;
        while (n < s.length() && measureText(s.substring(0, n + 1)) <= max) n++;
        return n;
    }
}
