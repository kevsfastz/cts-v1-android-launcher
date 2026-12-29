package ctsv.notify;

import android.animation.ArgbEvaluator;
import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.util.Log;
import android.view.View;

import java.io.InputStream;

/** The car in its color: closed, on its ring, or the picture of what is open in a frame. 236 dp high, as wide as the screen. */
final class CarView extends View {
    private static final float HIGH = 236, W = 364, H = 228, PICTURE = 380;

    private final Look k;
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
    private final RectF r = new RectF();
    private final Path round = new Path();
    private String name;
    /** shadow: only under the closed car */
    private Bitmap picture, shadow;
    private int ring;
    private ValueAnimator fade;

    CarView(Look k) {
        super(k.c);
        this.k = k;
        ring = was();
    }

    private int was() {
        return k.dim & 0x80ffffff;
    }

    /** picture: the one of what is open, or null. live: connected now. */
    void set(String open, boolean live) {
        String want = Radio.color() + "/" + (open == null ? "closed" : open);
        if (!want.equals(name)) {
            name = want;
            picture = open == null ? null : colored(open);
            // a picture that is missing must not hide that something is open: the words under it say it
            shadow = picture != null ? null : read(k.c, k.dark ? "shadow" : "shadow_light");
            if (picture == null) picture = colored("closed");
            invalidate();
        }
        final int to = live ? k.accent & 0x99ffffff : was();
        if (fade != null && fade.isRunning() ? to == (Integer) fade.getAnimatedValue() : to == ring) return;
        if (fade != null) fade.cancel();
        if (!isShown()) {
            ring = to;
            invalidate();
            return;
        }
        fade = ValueAnimator.ofObject(new ArgbEvaluator(), ring, to).setDuration(300);
        fade.addUpdateListener(a -> {
            ring = (Integer) a.getAnimatedValue();
            invalidate();
        });
        fade.start();
    }

    /** A radio that is newer than this app may have a color that is not here yet. */
    private Bitmap colored(String what) {
        Bitmap b = read(k.c, Radio.color() + "/" + what);
        return b != null || Radio.color().equals(Radio.BLACK) ? b : read(k.c, Radio.BLACK + "/" + what);
    }

    static Bitmap read(Context c, String name) {
        try (InputStream in = c.getAssets().open("car/" + name + ".webp")) {
            return BitmapFactory.decodeStream(in);
        } catch (java.io.IOException e) {
            Log.w(Server.TAG, "no picture " + name);
            return null;
        }
    }

    /** One dp of the design, which is 412 of them wide: on a narrower screen the whole picture is smaller. */
    private float one(int width) {
        return Math.min(k.px(1), width / 412f);
    }

    @Override
    protected void onMeasure(int w, int h) {
        setMeasuredDimension(MeasureSpec.getSize(w), Math.round(HIGH * one(MeasureSpec.getSize(w))));
    }

    @Override
    protected void onDraw(Canvas c) {
        float mid = getWidth() / 2f, one = one(getWidth());
        if (name == null || picture == null) return;
        paint.setAlpha(255);
        if (shadow != null) {
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(one);
            paint.setColor(ring);
            r.set(mid - 184 * one, 148 * one, mid + 184 * one, 216 * one);
            c.drawOval(r, paint);
            paint.setAlpha(255);
            r.set(mid - 193 * one, 22 * one, mid + (PICTURE - 193) * one, 22 * one + PICTURE * one * picture.getHeight() / picture.getWidth());
            c.drawBitmap(shadow, null, r, paint);
            c.drawBitmap(picture, null, r, paint);
            return;
        }
        r.set(mid - W / 2 * one, 6 * one, mid + W / 2 * one, (6 + H) * one);
        round.reset();
        round.addRoundRect(r, 8 * one, 8 * one, Path.Direction.CW);
        c.save();
        c.clipPath(round);
        c.drawBitmap(picture, null, r, paint);
        c.restore();
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(k.px(1));
        // the picture is dark in both looks: its edge has to show against the page
        paint.setColor(k.edge);
        r.inset(one / 2, one / 2);
        c.drawRoundRect(r, 7.5f * one, 7.5f * one, paint);
    }
}
