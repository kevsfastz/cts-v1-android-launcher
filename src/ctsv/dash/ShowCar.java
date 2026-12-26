package ctsv.dash;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RadialGradient;
import android.graphics.RectF;
import android.graphics.Shader;
import android.view.View;

/** The car on the Light show page: two of the turntable's pictures, from the front and from behind, with the lamps on top. */
final class ShowCar extends View {
    static final float W = 1024f, H = 264f;

    private static final int FRONT = 0, BACK = 1;
    /** which of the 72 pictures, and where it stands on the page */
    private static final int[] PICTURE = {60, 33};
    private static final float[] X = {-26f, 423f};
    private static final float Y = -62f, PW = 612f, PH = 339f;

    private static final int WHITE = 0, AMBER = 1, RED = 2;
    private static final int[] COLOR = {0xffeaf2ff, 0xffffa21f, 0xffff1e14};

    /** light, picture, x and y in it, how far it shines, color */
    private static final float[][] LAMP = {
            {LightShow.PARK, FRONT, 318, 255, 17, AMBER}, {LightShow.PARK, BACK, 348, 204, 40, RED}, {LightShow.PARK, BACK, 526, 188, 32, RED},
            {LightShow.FRONT, FRONT, 284, 272, 38, AMBER}, {LightShow.FRONT, FRONT, 103, 254, 32, AMBER},
            {LightShow.HAZARD, FRONT, 284, 272, 50, AMBER}, {LightShow.HAZARD, FRONT, 103, 254, 42, AMBER},
            {LightShow.HAZARD, BACK, 349, 216, 72, RED}, {LightShow.HAZARD, BACK, 526, 200, 58, RED},
            {LightShow.FOG, FRONT, 284, 284, 50, WHITE}, {LightShow.FOG, FRONT, 103, 265, 42, WHITE},
            {LightShow.HIGH, FRONT, 296, 234, 92, WHITE}, {LightShow.HIGH, FRONT, 108, 220, 78, WHITE},
            {LightShow.REVERSE, BACK, 403, 210, 46, WHITE}, {LightShow.REVERSE, BACK, 490, 200, 42, WHITE},
    };

    private final Bitmap[] pic = new Bitmap[2];
    private final Paint paint = new Paint(Paint.FILTER_BITMAP_FLAG);
    private final Paint[] glow = new Paint[COLOR.length];
    private final RectF r = new RectF();
    private volatile int lights;
    private volatile int loads;

    ShowCar(Context c) {
        super(c);
        for (int i = 0; i < glow.length; i++) {
            glow[i] = new Paint(Paint.ANTI_ALIAS_FLAG);
            glow[i].setShader(new RadialGradient(0f, 0f, 1f, new int[]{0xffffffff, COLOR[i], Ui.alpha(COLOR[i], 0.32f), Ui.alpha(COLOR[i], 0f)},
                    new float[]{0f, 0.16f, 0.42f, 1f}, Shader.TileMode.CLAMP));
        }
    }

    /** Any thread. */
    void set(int on) {
        if (on == lights) return;
        lights = on;
        postInvalidateOnAnimation();
    }

    /** one after the other, however fast somebody goes in and out: a page that is left again has nothing to read any more */
    private static final java.util.concurrent.ExecutorService LOADER = java.util.concurrent.Executors.newSingleThreadExecutor();

    /** The page comes up: in the color that is chosen now. The pictures are as large as they are drawn, so there is nothing to scale. */
    void load() {
        final int mine = ++loads;
        LOADER.execute(new Runnable() {
            @Override
            public void run() {
                final Bitmap[] b = new Bitmap[2];
                for (int i = 0; i < 2; i++) {
                    if (mine != loads) return;
                    try (java.io.InputStream in = CarLook.open(getContext().getAssets(), String.format(java.util.Locale.US, "spin/%03d.webp", PICTURE[i]))) {
                        b[i] = BitmapFactory.decodeStream(in);
                    } catch (Exception e) {
                        Journal.warn("open picture " + PICTURE[i], e);
                    }
                }
                post(new Runnable() {
                    @Override
                    public void run() {
                        if (mine != loads) return;
                        pic[0] = b[0];
                        pic[1] = b[1];
                        invalidate();
                    }
                });
            }
        });
    }

    /** The page is left: the radio has little memory. */
    void drop() {
        loads++;
        pic[0] = pic[1] = null;
        lights = 0;
    }

    @Override
    protected void onDraw(Canvas c) {
        c.scale(Ui.s, Ui.s);
        for (int i = 0; i < 2; i++) {
            if (pic[i] == null) continue;
            // the lamps below are measured on the black car
            CarLook.place(r, X[i], Y, PW, PH);
            c.drawBitmap(pic[i], null, r, paint);
        }
        int on = lights;
        for (float[] l : LAMP) {
            if ((on & (int) l[0]) == 0 || pic[(int) l[1]] == null) continue;
            c.save();
            c.translate(X[(int) l[1]] + l[2], Y + l[3]);
            c.scale(l[4], l[4]);
            c.drawCircle(0f, 0f, 1f, glow[(int) l[5]]);
            c.restore();
        }
    }
}
