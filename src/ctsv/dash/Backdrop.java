package ctsv.dash;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.os.SystemClock;
import android.view.View;

/**
 * The picture behind every page, in the color of the theme. The usual strength is a ready-made file; any other step of the
 * Background slider is worked out once by Look and kept on the radio.
 */
final class Backdrop extends View {
    private final Paint paint = new Paint(Paint.FILTER_BITMAP_FLAG);
    private final RectF dst = new RectF();
    private Bitmap pic;
    private Theme shown;
    private int shownStep = -1;

    private int asked;

    Backdrop(Context c) {
        super(c);
        load();
    }

    private Bitmap baked(String name) {
        try {
            BitmapFactory.Options o = new BitmapFactory.Options();
            o.inPreferredConfig = Bitmap.Config.HARDWARE;
            Bitmap b = null;
            try {
                b = BitmapFactory.decodeStream(getContext().getAssets().open(name), null, o);
            } catch (RuntimeException e) {
                b = null;
            }
            return b != null ? b : BitmapFactory.decodeStream(getContext().getAssets().open(name));
        } catch (Exception e) {
            Journal.warn("backdrop " + name, e);
            return null;
        }
    }

    private static Bitmap toGlass(int[] px) {
        Bitmap soft = Bitmap.createBitmap(px, Look.W, Look.H, Bitmap.Config.ARGB_8888);
        try {
            Bitmap hard = soft.copy(Bitmap.Config.HARDWARE, false);
            if (hard != null) {
                soft.recycle();
                return hard;
            }
        } catch (RuntimeException ignored) {
        }
        return soft;
    }

    private void put(Bitmap b) {
        final Bitmap gone = pic;
        pic = b;
        invalidate();
        if (gone != null && gone != b) {
            postDelayed(new Runnable() {
                @Override
                public void run() {
                    gone.recycle();
                }
            }, 1000);
        }
    }

    private void load() {
        final Theme th = Theme.cur;
        final int step = Look.step;
        shown = th;
        shownStep = step;
        final int mine = ++asked;
        final int number = Look.ask();
        if (step == 0) {
            put(null);
            return;
        }
        if (step == Look.DEFAULT) {
            put(baked("bg_" + th.key + ".png"));
            return;
        }
        long t0 = SystemClock.uptimeMillis();
        int[] kept = Look.kept(getContext(), th.key, step);
        if (kept != null) {
            put(toGlass(kept));
            Journal.debug("backdrop: " + th.key + " at step " + step + " read back in " + (SystemClock.uptimeMillis() - t0) + " ms");
            return;
        }
        final Context app = getContext().getApplicationContext();
        new Thread(new Runnable() {
            @Override
            public void run() {
                final long t1 = SystemClock.uptimeMillis();
                final int[] px = Look.render(app, th.key, step);
                if (px == null) return;
                post(new Runnable() {
                    @Override
                    public void run() {
                        if (mine != asked) return;
                        put(toGlass(px));
                        Journal.debug("backdrop: on the glass " + (SystemClock.uptimeMillis() - t1) + " ms after it was asked for");
                    }
                });
                Look.keep(app, th.key, step, px, number);
            }
        }, "backdrop").start();
    }

    @Override
    protected void onDraw(Canvas c) {
        if (shown != Theme.cur || shownStep != Look.step) load();
        if (pic == null) return;
        dst.set(Ui.ox, Ui.oy, Ui.ox + 1024f * Ui.s, Ui.oy + 600f * Ui.s);
        c.drawBitmap(pic, null, dst, Ui.s == 1f ? null : paint);
    }
}
