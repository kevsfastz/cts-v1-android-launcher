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
            // soft light without an edge anywhere: in half the size it looks the same and takes 0.6 MB, not 2.4. That one is an ordinary
            // picture: a copy of the screen can end up in one that lies in graphics memory, and in one smaller than the screen that ended
            // the launcher on Android 9. With 16 bits it would be half of that again, but then the wave has steps
            if (Room.little) o.inSampleSize = 2;
            else o.inPreferredConfig = Bitmap.Config.HARDWARE;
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
        if (Room.little) {
            Bitmap whole = soft;
            soft = Bitmap.createScaledBitmap(whole, Look.W / 2, Look.H / 2, true);
            whole.recycle();
            // stays an ordinary one, see baked()
            return soft;
        }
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
        if (onChange != null) onChange.run();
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

    /** a page that has it in a picture of its own, see GaugeGround */
    Runnable onChange;

    @Override
    protected void onDraw(Canvas c) {
        paint(c);
    }

    void paint(Canvas c) {
        if (shown != Theme.cur || shownStep != Look.step) load();
        if (pic == null) return;
        // on a wide screen it goes to the edges, or its light would end in a line
        dst.set(0f, 0f, Ui.W, Ui.H);
        c.drawBitmap(pic, null, dst, pic.getWidth() == Ui.W && pic.getHeight() == Ui.H ? null : paint);
    }
}
