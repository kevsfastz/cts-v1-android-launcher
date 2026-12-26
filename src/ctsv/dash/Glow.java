package ctsv.dash;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Rect;
import android.graphics.RectF;

/**
 * Light for the Track page: small pictures that are made once for a color and then only stretched, moved and faded. Nothing is
 * blurred while it runs. How a glow falls off is what makes it read as light: full at its source, quickly down, then a long faint tail.
 */
final class Glow {
    /** distance and strength: before the shift point, and at it */
    private static final float[] FALL = {0f, 1f, 0.035f, 0.94f, 0.10f, 0.66f, 0.20f, 0.40f, 0.34f, 0.21f, 0.52f, 0.09f, 0.75f, 0.03f, 1f, 0f},
            FULL = {0f, 1f, 0.045f, 0.96f, 0.12f, 0.74f, 0.23f, 0.47f, 0.37f, 0.25f, 0.55f, 0.11f, 0.76f, 0.035f, 1f, 0f},
            RED = {0f, 0.88f, 0.28f, 0.62f, 0.52f, 0.30f, 0.78f, 0.08f, 1f, 0f};

    final int color;
    private final Paint p = new Paint(Paint.FILTER_BITMAP_FLAG);
    private final RectF to = new RectF();
    private final Rect from = new Rect();
    private Bitmap side, sideNow, down, downNow, under, over, near, far, soft;

    Glow(int color) {
        this.color = color;
    }

    /** counts up when the pictures are let go: what was still being made for them is too late then */
    private int life;

    /** The pictures this style needs are made beside the screen, so the light does not begin with a wait. style: ShiftLight's, -1 = trouble */
    void ready(final int style) {
        final int mine = life;
        final android.os.Handler h = new android.os.Handler(android.os.Looper.getMainLooper());
        new Thread(new Runnable() {
            @Override
            public void run() {
                final Glow g = new Glow(color);
                g.make(style);
                h.post(new Runnable() {
                    @Override
                    public void run() {
                        if (mine == life) take(g);
                    }
                });
            }
        }, "glow").start();
    }

    private void make(int style) {
        if (style < 0) makeOver();
        else if (style == ShiftLight.EDGES) makeSides();
        else if (style == ShiftLight.BAR) {
            makeUnder();
            makeSoft();
        } else makeRing();
        if (style == ShiftLight.EDGES || style == ShiftLight.BAR) makeEnds();
    }

    private void take(Glow g) {
        if (side == null) {
            side = g.side;
            sideNow = g.sideNow;
        }
        if (down == null) {
            down = g.down;
            downNow = g.downNow;
        }
        if (under == null) under = g.under;
        if (over == null) over = g.over;
        if (soft == null) soft = g.soft;
        if (near == null) {
            near = g.near;
            far = g.far;
        }
    }

    /** All of them together, in bytes. */
    int bytes() {
        int n = 0;
        for (Bitmap b : new Bitmap[]{side, sideNow, down, downNow, under, over, near, far, soft}) if (b != null) n += b.getByteCount();
        return n;
    }

    /** The page is gone: its pictures are made again when they are needed. */
    void free() {
        life++;
        side = sideNow = down = downNow = under = over = near = far = soft = null;
    }

    static float curve(float[] c, float at) {
        if (at <= 0f) return c[1];
        for (int i = 2; i < c.length; i += 2) if (at <= c[i]) return c[i - 1] + (c[i + 1] - c[i - 1]) * (at - c[i - 2]) / (c[i] - c[i - 2]);
        return 0f;
    }

    /** The brightest part is half white, and goes over into the color with the next step of the curve. */
    private int light(float[] c, float at, float k) {
        float hot = 0f;
        for (int i = 2; i < c.length && at < 1f; i += 2) {
            if (at > c[i]) continue;
            float a = c[i - 1] > 0.9f ? 1f : 0f, b = c[i + 1] > 0.9f ? 1f : 0f;
            hot = a + (b - a) * (at - c[i - 2]) / (c[i] - c[i - 2]);
            break;
        }
        return Ui.alpha(hot > 0f ? Gauge.mix(color, Ui.WHITE, 0.5f * hot) : color, curve(c, at) * k);
    }

    private interface Dot {
        int at(int x, int y);
    }

    private static Bitmap make(int w, int h, Dot d) {
        int[] px = new int[w * h];
        for (int y = 0; y < h; y++) for (int x = 0; x < w; x++) px[y * w + x] = d.at(x, y);
        return Bitmap.createBitmap(px, w, h, Bitmap.Config.ARGB_8888);
    }

    private Bitmap ramp(final float[] c, final boolean lying) {
        return make(lying ? 256 : 1, lying ? 1 : 256, new Dot() {
            @Override
            public int at(int x, int y) {
                return light(c, (lying ? x : y) / 255f, 1f);
            }
        });
    }

    private void makeSides() {
        side = ramp(FALL, true);
        sideNow = ramp(FULL, true);
    }

    private void makeEnds() {
        down = ramp(FALL, false);
        downNow = ramp(FULL, false);
    }

    private void makeUnder() {
        under = make(160, 96, new Dot() {
            @Override
            public int at(int x, int y) {
                float in = x / 159f;
                return light(FALL, y / 95f, in < 0.76f ? 1f : 1f - (in - 0.76f) / 0.24f);
            }
        });
    }

    private void makeSoft() {
        soft = make(65, 65, new Dot() {
            @Override
            public int at(int x, int y) {
                return Ui.alpha(color, edge(x) * edge(y));
            }

            /** half at the rim of the rectangle, which is 24 from the rim of the picture */
            private float edge(int i) {
                float d = Math.min(i, 64 - i) - 24f;
                return 1f / (1f + (float) Math.exp(-d / 5f));
            }
        });
    }

    private void makeRing() {
        near = make(380, 380, new Dot() {
            @Override
            public int at(int x, int y) {
                float r = (float) Math.hypot(x - 189.5f, y - 189.5f) * 2f;
                return light(FALL, (r - RR) / (NEAR - RR), in(r));
            }
        });
        // as many points as 256 x 150, whatever the shape of the screen is
        final float w = 1024f + 2f * beside(), h = 600f + 2f * above();
        final int nx = Math.round((float) Math.sqrt(256 * 150 * w / h)), ny = 256 * 150 / nx;
        far = make(nx, ny, new Dot() {
            @Override
            public int at(int x, int y) {
                float r = (float) Math.hypot((x + 0.5f) * w / nx - w / 2f, (y + 0.5f) * h / ny - h / 2f);
                return light(FULL, (r - RR) / (FAR - RR), 0.9f * in(r));
            }
        });
    }

    private void makeOver() {
        over = make(240, 170, new Dot() {
            @Override
            public int at(int x, int y) {
                return Ui.alpha(color, curve(RED, (float) Math.hypot((x - 119.5f) / 120f, (y - 84.5f) / 85f)));
            }
        });
    }

    private void put(Canvas c, Bitmap b, float x, float y, float w, float h, float strength) {
        p.setAlpha(Ui.a255(strength));
        to.set(x, y, x + w, y + h);
        c.drawBitmap(b, null, to, p);
    }

    /** So far the screen goes on beside the page, left and right, and above and below it. The light comes from the edges of the screen. */
    private static float beside() {
        return Ui.ox / Ui.s;
    }

    private static float above() {
        return Ui.oy / Ui.s;
    }

    /** Light from the left and the right edge, wide pixels deep. */
    void sides(Canvas c, float wide, float strength, boolean now) {
        if (side == null) makeSides();
        Bitmap b = now ? sideNow : side;
        float x = -beside(), y = -above();
        put(c, b, x, y, wide, 600f - 2f * y, strength);
        c.save();
        c.scale(-1f, 1f, 512f, 0f);
        put(c, b, x, y, wide, 600f - 2f * y, strength);
        c.restore();
    }

    /** From the top edge down and from the bottom edge up. */
    void ends(Canvas c, float top, float bottom, float strength, boolean now) {
        if (down == null) makeEnds();
        Bitmap b = now ? downNow : down;
        float x = -beside(), y = -above();
        if (top > 0f) put(c, b, x, y, 1024f - 2f * x, top, strength);
        if (bottom <= 0f) return;
        c.save();
        c.scale(1f, -1f, 0f, 300f);
        put(c, b, x, y, 1024f - 2f * x, bottom, strength);
        c.restore();
    }

    /** What falls from the two lit parts of the light bar: each picture is 640 wide, or as far as the edge is, and gets weaker toward the middle. y: the bar. */
    void falling(Canvas c, float reach, float y, float high, float strength) {
        if (under == null) makeUnder();
        float wide = Math.max(640f, 80f + reach + beside());
        for (int i = 0; i < 2; i++) {
            c.save();
            if (i == 1) c.scale(-1f, 1f, 512f, 0f);
            c.translate(80f + reach - wide, 0f);
            put(c, under, 0f, y, wide, high, strength);
            c.scale(1f, -1f, 0f, y);
            put(c, under, 0f, y, wide, y, strength);
            c.restore();
        }
    }

    /** A soft shine around a rectangle, as if it was blurred by about 10. */
    void around(Canvas c, float x, float y, float w, float h, float strength) {
        if (soft == null) makeSoft();
        p.setAlpha(Ui.a255(strength));
        float r = Math.min(8f, Math.min(w, h) / 2f);
        // nine parts: the corners keep their size, the middle of the picture is stretched
        for (int i = 0; i < 3; i++) for (int k = 0; k < 3; k++) {
            from.set(CUT[i], CUT[k], CUT[i + 1], CUT[k + 1]);
            to.set(part(i, x, w, r), part(k, y, h, r), part(i + 1, x, w, r), part(k + 1, y, h, r));
            if (to.width() > 0f && to.height() > 0f) c.drawBitmap(soft, from, to, p);
        }
    }

    private static final int[] CUT = {0, 32, 33, 65};

    private static float part(int i, float x, float w, float r) {
        return i == 0 ? x - 24f : i == 1 ? x + r : i == 2 ? x + w - r : x + w + 24f;
    }

    static final float RX = 512f, RY = 300f, RR = 168f;
    private static final float NEAR = 380f, FAR = 900f;

    /** Under the ring it goes on a little, so no edge of the picture is seen beside it. */
    private static float in(float r) {
        return Ui.clamp((r - RR + 20f) / 12f, 0f, 1f);
    }

    /** Light that spreads outward from the ring: a near picture and a far one, only faded. */
    void ring(Canvas c, float near, float far) {
        if (this.near == null) makeRing();
        float x = -beside(), y = -above();
        if (far > 0f) put(c, this.far, x, y, 1024f - 2f * x, 600f - 2f * y, far);
        if (near > 0f) put(c, this.near, RX - NEAR, RY - NEAR, 2f * NEAR, 2f * NEAR, near);
    }

    /** The red light behind a reading in trouble: the edges of the screen stay dark, light there belongs to the shift light. */
    void trouble(Canvas c) {
        if (over == null) makeOver();
        put(c, over, 512f - 480f, 322f - 340f, 960f, 680f, 1f);
    }
}
