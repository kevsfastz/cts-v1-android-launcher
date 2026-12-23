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
 * The car on the Vehicle page: 72 pictures, one every 5 degrees, turned with a finger. They are given back to the radio half
 * a minute after the page is left, because it has little memory.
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
        loader.post(new Runnable() {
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

    private void readAll() {
        final int mine = round;
        loader.post(new Runnable() {
            @Override
            public void run() {
                readFull(0);
                for (int k = 1; k <= N / 2; k++) {
                    if (mine != round) return;
                    read(k);
                    if (k < N / 2) read(N - k);
                }
                loader.post(fill);
            }
        });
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
            low[i] = decode(i, o);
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
        if (b == null) b = Ui.bmp("car.png");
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

    private boolean released = true;
    private final Runnable release = new Runnable() {
        @Override
        public void run() {
            for (int i = 1; i < N; i++) {
                Bitmap b = full[i];
                full[i] = null;
                low[i] = null;
                if (b != null) b.recycle();
            }
            released = true;
            Journal.debug("car pictures given back");
        }
    };

    @Override
    protected void onVisibilityChanged(View changed, int visibility) {
        super.onVisibilityChanged(changed, visibility);
        removeCallbacks(release);
        if (visibility == VISIBLE && released) {
            released = false;
            Journal.debug("car pictures read");
            readAll();
        }
        if (visibility != VISIBLE) {
            postDelayed(release, 30000);
            removeCallbacks(back);
            removeCallbacks(step);
            touching = coasting = returning = false;
            angle = 0f;
        }
    }
}
