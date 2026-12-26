package ctsv.dash;

import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.RadialGradient;
import android.graphics.RectF;
import android.graphics.Shader;

/**
 * The real car from above in its own color, nose up, with a light at the place of each wheel: the wheels themselves are hidden under the
 * fenders. The lights say what is with the wheel. Places as in TireIds.WHEEL. The eight pictures are made by tools/top_pictures.py.
 */
final class TopCar {
    private TopCar() {
    }

    /** nothing about it or not its turn yet, a fine pressure, a yellow one, a red one, next or to be tapped, the one it is about, done */
    static final int QUIET = 0, FINE = 1, AMBER = 2, RED = 3, NEXT = 4, NOW = 5, DONE = 6;

    static final float W = 180f, H = 360f;
    private static final float SIDE = 71f, FRONT = 76f, REAR = 270f, LIGHT_W = 10f, LIGHT_H = 46f;

    private static Bitmap car;
    private static int color = -1;
    private static final Paint bp = new Paint(Paint.FILTER_BITMAP_FLAG | Paint.ANTI_ALIAS_FLAG), pool = new Paint(Paint.ANTI_ALIAS_FLAG), glow = new Paint(Paint.ANTI_ALIAS_FLAG);
    private static final int[] GLOW = {0xffffffff, Car.HOT_AMBER, Car.HOT_RED};
    private static final RadialGradient[] shine = new RadialGradient[GLOW.length];
    private static final RectF r = new RectF();

    private static Bitmap car() {
        if (car != null && color == CarLook.color) return car;
        color = CarLook.color;
        try (java.io.InputStream in = LauncherActivity.now.getAssets().open("top/" + (CarLook.KEY[color].isEmpty() ? "black" : CarLook.KEY[color]) + ".webp")) {
            car = BitmapFactory.decodeStream(in);
            car.setHasMipMap(true);
        } catch (Exception e) {
            Journal.warn("picture of the car from above", e);
            car = Bitmap.createBitmap(4, 4, Bitmap.Config.ARGB_8888);
        }
        return car;
    }

    /** The middle of a wheel's light. */
    static float x(float cx, int wheel) {
        return wheel % 2 == 0 ? cx - SIDE : cx + SIDE;
    }

    static float y(float top, int wheel) {
        return top + (wheel < 2 ? FRONT : REAR);
    }

    /** order: what stands next to each light, or null. alpha: how much of all of it is there. */
    static void draw(Canvas c, float cx, float top, int[] state, String[] order, float alpha) {
        int save = alpha < 1f ? c.saveLayerAlpha(cx - 152f, top - 34f, cx + 152f, top + H + 34f, Ui.a255(alpha)) : c.save();
        if (pool.getShader() == null) {
            // a dark car keeps its shape on the dark page
            RadialGradient g = new RadialGradient(0f, 0f, 1f, new int[]{0x4dffffff, 0x2bffffff, 0x00ffffff}, new float[]{0f, 0.5f, 1f}, Shader.TileMode.CLAMP);
            pool.setShader(g);
        }
        Matrix m = new Matrix();
        m.setScale(150f, 212f);
        m.postTranslate(cx, top + H / 2f);
        pool.getShader().setLocalMatrix(m);
        c.drawOval(cx - 150f, top + H / 2f - 212f, cx + 150f, top + H / 2f + 212f, pool);
        picture(c, cx - W / 2f, top, W, H);
        for (int i = 0; i < 4; i++) {
            float x = x(cx, i), y = y(top, i), out = i % 2 == 0 ? -1f : 1f;
            light(c, x, y, state[i]);
            if (state[i] == DONE) Ink.check(c, x + out * 24f, y, 1f, Ui.WHITE);
            if (order != null) Ink.mid(c, order[i], x + out * 28f, y + 10f, 28f, 300, 118, Ink.LABEL);
        }
        c.restoreToCount(save);
    }

    static void picture(Canvas c, float x, float y, float w, float h) {
        r.set(x, y, x + w, y + h);
        c.drawBitmap(car(), null, r, bp);
    }

    private static void light(Canvas c, float x, float y, int state) {
        float l = x - LIGHT_W / 2f, t = y - LIGHT_H / 2f, k = LIGHT_W / 2f;
        switch (state) {
            case QUIET:
                Ink.outline(c, l, t, LIGHT_W, LIGHT_H, k, 1.5f, 0xff7f8892);
                break;
            case NEXT:
                Ink.outline(c, l, t, LIGHT_W, LIGHT_H, k, 2.5f, Ui.WHITE);
                break;
            case FINE:
                Ink.round(c, l, t, LIGHT_W, LIGHT_H, k, Ink.NAME);
                break;
            case AMBER:
                shine(c, x, y, 1, 0.60f);
                Ink.round(c, l, t, LIGHT_W, LIGHT_H, k, Car.HOT_AMBER);
                break;
            case RED:
                shine(c, x, y, 2, 0.70f);
                Ink.round(c, l, t, LIGHT_W, LIGHT_H, k, Car.HOT_RED);
                break;
            case NOW:
                shine(c, x, y, 0, 0.55f);
                Ink.round(c, l, t, LIGHT_W, LIGHT_H, k, Ui.WHITE);
                Ink.outline(c, l - 6f, t - 6f, LIGHT_W + 12f, LIGHT_H + 12f, k + 6f, 1.6f, Theme.cur.acc);
                break;
            default:
                Ink.round(c, l, t, LIGHT_W, LIGHT_H, k, 0x6bffffff);
        }
    }

    private static void shine(Canvas c, float x, float y, int which, float alpha) {
        if (shine[which] == null) {
            int g = GLOW[which];
            shine[which] = new RadialGradient(0f, 0f, 48f, new int[]{Ui.alpha(g, 0.90f), Ui.alpha(g, 0.42f), Ui.alpha(g, 0.12f), Ui.alpha(g, 0f)}, new float[]{0f, 0.3f, 0.65f, 1f},
                    Shader.TileMode.CLAMP);
        }
        glow.setShader(shine[which]);
        glow.setAlpha(Ui.a255(alpha));
        c.save();
        c.translate(x, y);
        c.scale(40f / 48f, 1f);
        c.drawCircle(0f, 0f, 48f, glow);
        c.restore();
    }

    /** Half the size, with arrows from where each wheel was to where it is now. cy: the car's middle. */
    static void small(Canvas c, float cx, float cy, int[] from) {
        picture(c, cx - W / 4f, cy - H / 4f, W / 2f, H / 2f);
        float[] x = {cx - 40f, cx + 40f, cx - 40f, cx + 40f}, y = {cy - 52.05f, cy - 52.05f, cy + 44.7f, cy + 44.7f};
        for (int i = 0; i < 4; i++) Ink.round(c, x[i] - 3f, y[i] - 11.5f, 6f, 23f, 3f, Ink.NAME);
        // a black casing under all the white lines: they show on a white car as on a black one
        for (int k = 0; k < 2; k++) for (int to = 0; to < 4; to++) arrow(c, cx, x[from[to]], y[from[to]], x[to], y[to], k == 0 ? 6f : 2.5f, k == 0 ? 0xff000000 : Ui.WHITE);
    }

    private static void arrow(Canvas c, float cx, float x1, float y1, float x2, float y2, float width, int color) {
        float sx, sy, ex, ey;
        if (x1 == x2) {
            // straight: beside the car, outside the lights. One that stayed has none
            if (y1 == y2) return;
            float way = y2 > y1 ? 10f : -10f;
            sx = ex = x1 + (x1 < cx ? -16f : 16f);
            sy = y1 + way;
            ey = y2 - way;
        } else {
            // crossed: over the car, from light to light
            float dx = x2 - x1, dy = y2 - y1, n = (float) Math.hypot(dx, dy);
            sx = x1 + dx / n * 12f;
            sy = y1 + dy / n * 12f;
            ex = x2 - dx / n * 14f;
            ey = y2 - dy / n * 14f;
        }
        float n = (float) Math.hypot(ex - sx, ey - sy), ux = (ex - sx) / n, uy = (ey - sy) / n;
        Ink.line(c, width, color, sx, sy, ex, ey);
        Ink.line(c, width, color, ex - ux * 9f - uy * 6f, ey - uy * 9f + ux * 6f, ex, ey, ex - ux * 9f + uy * 6f, ey - uy * 9f - ux * 6f);
    }
}
