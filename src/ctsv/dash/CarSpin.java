package ctsv.dash;

import android.content.Context;
import android.content.res.AssetManager;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Rect;
import android.os.Handler;
import android.os.HandlerThread;
import android.os.SystemClock;
import android.view.MotionEvent;
import android.view.VelocityTracker;
import android.view.View;

/**
 * The car on the Vehicle page: 72 pictures, one every 5 degrees, turned with a finger. All of them together take 57 MB, so they are
 * given back to the radio half a minute after the page is left. A radio with little memory (1 GB) only gets the one that stands
 * there in full size, the others in half (14 MB) and not before the page has stood for a moment, and has them back right away: Android
 * would close the music for them.
 */
final class CarSpin extends View {
    static final int N = 72;
    private static final float STEP = 360f / N;

    private static final float DEG_PER_PX = 0.30f;
    private static final long BACK_AFTER_MS = 5000, BACK_MS = 1100;

    private final Bitmap[] low = new Bitmap[N];
    private final Paint paint = new Paint(Paint.FILTER_BITMAP_FLAG);
    private final Rect dst = new Rect();
    private final AssetManager am;
    private final Handler loader;
    private final Bitmap[] full = new Bitmap[N];
    private float angle, vel;
    private boolean touching, coasting, returning;
    private long last, backStart;
    private float lastX, backFrom, backTo;
    private VelocityTracker vt;

    CarSpin(Context c) {
        super(c);
        am = c.getAssets();
        HandlerThread t = new HandlerThread("carspin", android.os.Process.THREAD_PRIORITY_BACKGROUND);
        t.start();
        loader = new Handler(t.getLooper());
        // so that the page has its car at once; where memory is short it comes a moment after the page
        if (!Room.little) loader.post(new Runnable() {
            @Override
            public void run() {
                readFull(0);
            }
        });
    }

    /** counts the changes of color: what was begun for the one before stops */
    private volatile int round;

    /** Another color was chosen. The old picture stays on the glass until the new one is there. */
    void reload() {
        round++;
        loader.removeCallbacksAndMessages(null);
        loader.post(new Runnable() {
            @Override
            public void run() {
                int i = index();
                Bitmap now = null;
                try {
                    now = whole(i);
                } catch (Exception e) {
                    Journal.warn("spin picture " + i, e);
                }
                for (int k = 0; k < N; k++) if (k != i) full[k] = low[k] = null;
                full[i] = now;
                low[i] = null;
                postInvalidate();
            }
        });
        if (!released) readAll();
    }

    /** the other sides of the car, still to be read */
    private Runnable rest;
    /** it is at it, or through */
    private volatile boolean begun;

    private void readAll() {
        final int mine = round;
        loader.post(new Runnable() {
            @Override
            public void run() {
                readFull(0);
            }
        });
        begun = false;
        rest = new Runnable() {
            @Override
            public void run() {
                begun = true;
                for (int k = 1; k <= N / 2; k++) {
                    if (mine != round) return;
                    read(k);
                    if (k < N / 2) read(N - k);
                }
                if (!Room.little) loader.post(fill);
            }
        };
        // the way to Service, Tires and Traction goes over this page: nobody turns the car then
        loader.postDelayed(rest, 1500);
    }

    /** He wants to turn it now. */
    private void hurry() {
        if (rest == null) return;
        loader.removeCallbacks(rest);
        loader.post(rest);
        rest = null;
    }

    private Bitmap decode(int i, BitmapFactory.Options o) throws java.io.IOException {
        try (java.io.InputStream in = CarLook.open(am, name(i))) {
            return BitmapFactory.decodeStream(in, null, o);
        }
    }

    private Bitmap whole(int i) throws java.io.IOException {
        BitmapFactory.Options o = new BitmapFactory.Options();
        o.inPreferredConfig = Bitmap.Config.HARDWARE;
        Bitmap b = null;
        try {
            b = decode(i, o);
        } catch (RuntimeException e) {
            Journal.debug("spin picture " + i + ": the plain way, " + e);
        }
        return b != null ? b : decode(i, null);
    }

    private final Runnable fill = new Runnable() {
        @Override
        public void run() {
            if (released) return;
            int at = index();
            for (int k = 0; k <= N / 2; k++) {
                int a = (at + k) % N, b = (at - k + N) % N;
                int i = full[a] == null ? a : full[b] == null ? b : -1;
                if (i >= 0) {
                    readFull(i);
                    // a picture that cannot be read must not be tried for ever
                    if (full[i] != null) loader.post(this);
                    return;
                }
            }
        }
    };

    private void readFull(int i) {
        if (full[i] != null) return;
        try {
            full[i] = whole(i);
            low[i] = null;
            if (i == index()) postInvalidate();
        } catch (Exception e) {
            Journal.warn("spin picture " + i, e);
        }
    }

    private void read(int i) {
        if (full[i] != null || low[i] != null) return;
        try {
            BitmapFactory.Options o = new BitmapFactory.Options();
            o.inSampleSize = 2;
            // these are gone the moment they are given back. Not together with all 72 in full size: each one holds files open
            if (Room.little) o.inPreferredConfig = Bitmap.Config.HARDWARE;
            Bitmap b = null;
            try {
                b = decode(i, o);
            } catch (RuntimeException e) {
                Journal.debug("spin picture " + i + ": the plain way, " + e);
            }
            if (b == null) {
                o.inPreferredConfig = Bitmap.Config.ARGB_8888;
                b = decode(i, o);
            }
            low[i] = b;
            if (i == index()) postInvalidate();
        } catch (Exception e) {
            Journal.warn("spin picture " + i, e);
        }
    }

    private static String name(int i) {
        return String.format(java.util.Locale.US, "spin/%03d.webp", i);
    }

    int index() {
        int i = Math.round(angle / STEP) % N;
        return i < 0 ? i + N : i;
    }

    @Override
    protected void onDraw(Canvas c) {
        int i = index();
        Bitmap b = full[i] != null ? full[i] : low[i];
        for (int k = 1; b == null && k <= N / 2; k++) {
            int a = (i + k) % N, z = (i - k + N) % N;
            b = full[a] != null ? full[a] : low[a] != null ? low[a] : full[z] != null ? full[z] : low[z];
        }
        if (b == null) {
            // it comes in a moment, and is drawn then
            if (Room.little) return;
            b = Ui.bmp("car.png");
        }
        dst.set(0, 0, getWidth(), getHeight());
        c.drawBitmap(b, null, dst, paint);
    }

    private final Runnable step = new Runnable() {
        @Override
        public void run() {
            long now = SystemClock.uptimeMillis();
            float dt = Math.min((now - last) / 1000f, 0.05f);
            last = now;
            if (returning) {
                float t = Math.min(1f, (now - backStart) / (float) BACK_MS), e = 1f - (1f - t) * (1f - t) * (1f - t);
                angle = backFrom + (backTo - backFrom) * e;
                if (t >= 1f) {
                    returning = false;
                    angle = 0f;
                }
            } else if (coasting) {
                angle += vel * dt;
                vel *= (float) Math.pow(0.04, dt);
                if (Math.abs(vel) < 6f) {
                    coasting = false;
                    rest();
                }
            }
            invalidate();
            if (returning || coasting) postOnAnimation(this);
        }
    };

    private final Runnable back = new Runnable() {
        @Override
        public void run() {
            if (touching || coasting || index() == 0) return;
            returning = true;
            backFrom = angle;
            backTo = Math.round(angle / 360f) * 360f;
            backStart = last = SystemClock.uptimeMillis();
            postOnAnimation(step);
        }
    };

    private void rest() {
        removeCallbacks(back);
        postDelayed(back, BACK_AFTER_MS);
    }

    @Override
    public boolean onTouchEvent(MotionEvent e) {
        switch (e.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                hurry();
                touching = true;
                coasting = returning = false;
                removeCallbacks(back);
                removeCallbacks(step);
                lastX = e.getX();
                if (vt != null) vt.recycle();
                vt = VelocityTracker.obtain();
                vt.addMovement(e);
                if (getParent() != null) getParent().requestDisallowInterceptTouchEvent(true);
                return true;
            case MotionEvent.ACTION_MOVE:
                if (vt != null) vt.addMovement(e);
                angle += (e.getX() - lastX) / Ui.s * DEG_PER_PX;
                lastX = e.getX();
                invalidate();
                return true;
            case MotionEvent.ACTION_UP:
            case MotionEvent.ACTION_CANCEL:
                touching = false;
                vel = 0f;
                if (vt != null) {
                    vt.addMovement(e);
                    vt.computeCurrentVelocity(1000);
                    vel = Math.max(-900f, Math.min(900f, vt.getXVelocity() / Ui.s * DEG_PER_PX));
                    vt.recycle();
                    vt = null;
                }
                if (Math.abs(vel) > 30f) {
                    coasting = true;
                    last = SystemClock.uptimeMillis();
                    postOnAnimation(step);
                } else {
                    rest();
                }
                return true;
            default:
                return super.onTouchEvent(e);
        }
    }

    /** Android runs out of memory, or another app is in front: what nobody sees goes now. */
    void giveBack() {
        if (released || isShown()) return;
        removeCallbacks(release);
        release.run();
    }

    private volatile boolean released = true;
    private final Runnable release = new Runnable() {
        @Override
        public void run() {
            released = true;
            // the loader may be in the middle of it: it stops, and only then they go, or the last ones would stay for ever
            round++;
            loader.removeCallbacksAndMessages(null);
            loader.post(new Runnable() {
                @Override
                public void run() {
                    post(gone);
                }
            });
        }
    };

    private final Runnable gone = new Runnable() {
        @Override
        public void run() {
            // the page is open again already
            if (!released) return;
            for (int i = Room.little ? 0 : 1; i < N; i++) {
                Bitmap b = full[i], s = low[i];
                full[i] = null;
                low[i] = null;
                if (b != null) b.recycle();
                if (s != null) s.recycle();
            }
            Journal.debug("car pictures given back");
            Room.back();
        }
    };

    @Override
    protected void onVisibilityChanged(View changed, int visibility) {
        super.onVisibilityChanged(changed, visibility);
        // Android says VISIBLE to every view of the window when the launcher comes back from another app, also to those of a page that is
        // not open: nobody needs 72 pictures then, and the player that was just left may be ended for them
        boolean seen = isShown();
        // left before they were read: then nobody needs them, and whoever comes back waits as long as the first time
        if (rest != null && !begun) loader.removeCallbacks(rest);
        if (seen) {
            removeCallbacks(release);
            if (!released) {
                if (rest != null && !begun) loader.postDelayed(rest, 1500);
                return;
            }
            released = false;
            Journal.debug("car pictures read");
            readAll();
            return;
        }
        if (!released) {
            removeCallbacks(release);
            postDelayed(release, Room.little ? 2000 : 30000);
        }
        removeCallbacks(back);
        removeCallbacks(step);
        touching = coasting = returning = false;
        angle = 0f;
    }
}
