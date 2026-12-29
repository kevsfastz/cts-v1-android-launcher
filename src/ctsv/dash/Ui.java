package ctsv.dash;

import android.animation.ValueAnimator;
import android.app.Activity;
import android.content.Context;
import android.content.res.AssetManager;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Paint;
import android.graphics.PorterDuff;
import android.graphics.PorterDuffColorFilter;
import android.graphics.Typeface;
import android.util.Log;
import android.util.TypedValue;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.TextView;

import java.util.HashMap;
import java.util.concurrent.ConcurrentHashMap;

/** Sizes, fonts, colors and pictures. All pages are drawn for 1024 x 600 and scaled. */
final class Ui {
    static final String TAG = "CTSV";
    static final int WHITE = 0xffffffff, TEXT = 0xffe9ebed, SOFT = 0xffcbcdd0, DIM = 0xff9da0a4, FAINT = 0xff9da0a4;
    static final int RED = 0xffff3b46, AMBER = 0xfff5a800;

    static float s = 1f, ox, oy;
    static int W = 1024, H = 600;

    static float durScale = 1f;
    private static volatile AssetManager am;
    /** by weight and width */
    private static final ConcurrentHashMap<Integer, Typeface> FACES = new ConcurrentHashMap<Integer, Typeface>();
    private static final HashMap<String, Bitmap> BITMAPS = new HashMap<String, Bitmap>();

    private Ui() {
    }

    static void init(Activity a, int w, int h) {
        am = a.getAssets();
        W = w;
        H = h;
        s = Math.min(w / 1024f, h / 600f);
        ox = (w - 1024 * s) / 2f;
        oy = (h - 600 * s) / 2f;
        try {
            durScale = (Float) ValueAnimator.class.getMethod("getDurationScale").invoke(null);
        } catch (Throwable t) {
            durScale = 1f;
        }
        if (durScale <= 0f) durScale = 1f;
    }

    static long d(long ms) {
        return Math.round(ms / durScale);
    }

    /** What the pages of the start are written in, in the order they need it: weight and width. */
    private static final int[] FIRST = {300, 104, 320, 100, 300, 100, 250, 118, 400, 100, 500, 106, 300, 106, 200, 118, 500, 100, 400, 106, 300, 118, 300, 108, 400, 104, 600, 100, 400, 112};

    /**
     * Android works out every weight of the font once, and that was a seventh of what the screen's thread did at a start. Now another
     * thread is ahead of it: the radio has four cores, and one that comes too early for a weight waits for that one only.
     */
    static void ahead(Context c) {
        if (am != null) return;
        am = c.getAssets();
        new Thread("fonts") {
            @Override
            public void run() {
                for (int i = 0; i < FIRST.length; i += 2) face(FIRST[i], FIRST[i + 1]);
            }
        }.start();
    }

    static Typeface face(int wght, int wdth) {
        Integer k = wght * 1000 + wdth;
        Typeface t = FACES.get(k);
        if (t == null) {
            try {
                t = new Typeface.Builder(am, "saira.ttf").setFontVariationSettings("'wght' " + wght + ", 'wdth' " + wdth).build();
            } catch (Throwable e) {
                t = Typeface.DEFAULT;
            }
            FACES.put(k, t);
        }
        return t;
    }

    static Bitmap bmp(String name) {
        Bitmap b = BITMAPS.get(name);
        if (b == null) {
            try {
                b = BitmapFactory.decodeStream(am.open(name));
            } catch (Exception e) {
                Journal.warn("asset " + name, e);
                b = Bitmap.createBitmap(4, 4, Bitmap.Config.ARGB_8888);
            }
            BITMAPS.put(name, b);
        }
        return b;
    }

    /** The large ones of the cache are read again when somebody looks: colors, looks, the car. Whoever still draws one has it. */
    static void trim() {
        for (java.util.Iterator<Bitmap> i = BITMAPS.values().iterator(); i.hasNext(); ) if (i.next().getByteCount() > 100000) i.remove();
    }

    static int px(float v) {
        return Math.round(v * s);
    }

    static FrameLayout.LayoutParams at(float x, float y, float w, float h) {
        FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(px(w), px(h));
        lp.leftMargin = Math.round(ox + x * s);
        lp.topMargin = Math.round(oy + y * s);
        return lp;
    }

    /** In a box that stands at a place of its own: the margins of a screen that is wider or higher are in that one already. */
    static FrameLayout.LayoutParams in(float x, float y, float w, float h) {
        FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(px(w), px(h));
        lp.leftMargin = px(x);
        lp.topMargin = px(y);
        return lp;
    }

    /** The same for one that has got its place on the page already. */
    static <V extends View> V in(V v) {
        FrameLayout.LayoutParams lp = (FrameLayout.LayoutParams) v.getLayoutParams();
        lp.leftMargin -= Math.round(ox);
        lp.topMargin -= Math.round(oy);
        return v;
    }

    static FrameLayout.LayoutParams full() {
        return new FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT);
    }

    static TextView text(Context c, String t, float size, int wght, int wdth, int color) {
        TextView v = new TextView(c);
        v.setText(t);
        v.setTextSize(TypedValue.COMPLEX_UNIT_PX, size * s);
        v.setTypeface(face(wght, wdth));
        v.setTextColor(color);
        v.setIncludeFontPadding(false);
        return v;
    }

    static Paint paint(float size, int wght, int wdth, int color, Paint.Align align) {
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.SUBPIXEL_TEXT_FLAG);
        p.setTextSize(size);
        p.setTypeface(face(wght, wdth));
        p.setColor(color);
        p.setTextAlign(align);
        return p;
    }

    static Paint stroke(float width, int color) {
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(width);
        p.setColor(color);
        return p;
    }

    static float base(Paint p, float top, float lineHeight) {
        Paint.FontMetrics fm = p.getFontMetrics();
        float content = fm.descent - fm.ascent;
        float lh = lineHeight > 0 ? lineHeight : content + fm.leading;
        return top + (lh - content) / 2f - fm.ascent;
    }

    static int alpha(int color, float a) {
        int v = Math.max(0, Math.min(255, Math.round(a * 255)));
        return (color & 0x00ffffff) | (v << 24);
    }

    static int dim(int color, float k) {
        int r = Math.min(255, Math.round(((color >> 16) & 255) * k)), g = Math.min(255, Math.round(((color >> 8) & 255) * k)),
                b = Math.min(255, Math.round((color & 255) * k));
        return (color & 0xff000000) | (r << 16) | (g << 8) | b;
    }

    static int a255(float a) {
        return Math.max(0, Math.min(255, Math.round(a * 255)));
    }

    static PorterDuffColorFilter tint(int color) {
        return new PorterDuffColorFilter(color | 0xff000000, PorterDuff.Mode.SRC_IN);
    }

    static float clamp(float x, float a, float b) {
        return Math.max(a, Math.min(b, x));
    }

    static float sm(float t, float a, float b) {
        float x = clamp((t - a) / (b - a), 0f, 1f);
        return x * x * (3f - 2f * x);
    }
}
