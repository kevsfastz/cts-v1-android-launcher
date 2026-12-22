package ctsv.dash;

import android.content.Context;
import android.content.res.AssetManager;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.os.SystemClock;
import android.view.Choreographer;
import android.view.View;

import java.io.InputStream;
import java.lang.reflect.Method;
import java.util.Locale;

/** The start-up show. LIVE goes on where the radio's boot animation stops, WAKE plays the whole show from pictures. */
final class Startup extends View implements Choreographer.FrameCallback {
    interface Events {
        void asked();

        void gone();

        void home();

        void done(String note);
    }

    static final int LIVE = 0, LATE = 1, REPLAY = 2, WAKE = 3;

    static final int MAIN = 250, COUNT = 40;
    static final float FPS = 20f;

    static final float OVERHEAD = 1.1f;

    static final float HOME = 0.5f, END = COUNT / FPS;

    private static Method propGet;

    static String prop(String key) {
        try {
            if (propGet == null) propGet = Class.forName("android.os.SystemProperties").getMethod("get", String.class);
            return (String) propGet.invoke(null, key);
        } catch (Throwable t) {
            return "";
        }
    }

    static boolean bootAnimationRunning() {
        return "running".equals(prop("init.svc.bootanim"));
    }

    private final Events ev;
    private final AssetManager am;
    private final int mode;

    private final int main, total;

    private int[] trimX, trimY;
    private final Bitmap[] buf = new Bitmap[2];
    private final int[] bufX = new int[2], bufY = new int[2];
    private final Object lock = new Object();
    private Bitmap first;
    private int front = -1, frontIdx = -1, want = -1, readyIdx = -1;
    private boolean shown = true, primed;
    private final long bornNs;
    private long handNs = -1, firstDrawNs = -1, askedNs = -1;
    private float lead, p0;
    private boolean alive = true, started, homeSent, doneSent;
    private float lastAlpha = -1f;
    private String note = "";
    private final Paint bmpPaint = new Paint(Paint.FILTER_BITMAP_FLAG);

    private final Runnable watch = new Runnable() {
        @Override
        public void run() {
            if (!alive || handNs >= 0) return;
            long now = SystemClock.elapsedRealtimeNanos();
            if (bootAnimationRunning() && now - bornNs < 40000000000L) {
                if (askedNs < 0 && "1".equals(prop("service.bootanim.exit"))) {
                    askedNs = now;
                    ev.asked();
                    prime();
                }
                postDelayed(this, askedNs < 0 ? 100 : 16);
                return;
            }
            long start = parse(prop("ro.boottime.bootanim"));

            float askedAt = askedNs < 0 || start <= 0 ? 0f : (askedNs - start) / 1e9f;
            float played = start > 0 ? ((now - start) / 1e9f - OVERHEAD) * FPS : MAIN;
            boolean late = askedAt > MAIN / FPS + 0.9f && played < 2000;
            p0 = late ? Math.max(0f, Math.min(COUNT - 1, played - MAIN)) : 0f;
            note = String.format(Locale.US, "boot animation from %.2f s, launcher drawn at %.2f s, asked to leave %.2f s in, gone at %.2f s, %s",
                    start / 1e9f, (firstDrawNs < 0 ? now : firstDrawNs) / 1e9f, askedAt, now / 1e9f,
                    late ? "asked late: went on from picture " + Math.round(p0) + " by the clock" : "went on from its last frame");
            Journal.debug("start-up: " + note);
            ev.gone();
            begin();
        }
    };

    Startup(Context c, int mode, Events ev) {
        super(c);
        this.ev = ev;
        this.mode = mode;
        am = c.getAssets();
        bornNs = SystemClock.elapsedRealtimeNanos();
        main = mode == WAKE ? MAIN : 0;
        total = main + COUNT;
        if (mode == WAKE) {
            readTrim();

            buf[0] = Bitmap.createBitmap(1024, 600, Bitmap.Config.ARGB_8888);
            buf[1] = Bitmap.createBitmap(1024, 600, Bitmap.Config.ARGB_8888);
        }

        first = load(mode == LIVE ? "su/last.png" : name(0), null);
        if (mode != LIVE) {
            lead = mode == WAKE ? 0.15f : 0.35f;
            setAlpha(0f);
        }
    }

    boolean wake() {
        return mode == WAKE;
    }

    private String name(int i) {
        return i < main ? String.format(Locale.US, "su/m/%05d.jpg", i) : String.format(Locale.US, "su/t%03d.jpg", i - main);
    }

    private void readTrim() {
        trimX = new int[MAIN];
        trimY = new int[MAIN];
        java.io.BufferedReader r = null;
        try {
            r = new java.io.BufferedReader(new java.io.InputStreamReader(am.open("su/m/trim.txt"), "UTF-8"));
            for (int i = 0; i < MAIN; i++) {
                String line = r.readLine();
                if (line == null) break;
                String[] p = line.trim().split("\\+");
                if (p.length == 3) {
                    trimX[i] = Integer.parseInt(p[1]);
                    trimY[i] = Integer.parseInt(p[2]);
                }
            }
        } catch (Throwable t) {
            Journal.warn("start-up: su/m/trim.txt", t);
        } finally {
            try {
                if (r != null) r.close();
            } catch (Exception ignored) {
            }
        }
    }

    private int ox(int i) {
        return trimX != null && i >= 0 && i < main ? trimX[i] : 0;
    }

    private int oy(int i) {
        return trimY != null && i >= 0 && i < main ? trimY[i] : 0;
    }

    private Bitmap decode(String name, Bitmap reuse) {
        BitmapFactory.Options o = new BitmapFactory.Options();
        o.inMutable = true;
        o.inPreferredConfig = Bitmap.Config.ARGB_8888;
        o.inBitmap = reuse;
        InputStream in = null;
        try {
            in = am.open(name);
            return BitmapFactory.decodeStream(in, null, o);
        } catch (Throwable t) {
            Journal.warn("start-up picture " + name + (reuse != null ? " (into the bitmap in use)" : ""), t);
            return null;
        } finally {
            try {
                if (in != null) in.close();
            } catch (Exception ignored) {
            }
        }
    }

    private Bitmap load(String name, Bitmap reuse) {
        Bitmap b = decode(name, reuse);
        if (b == null && reuse != null) b = decode(name, null);
        if (b != null) return b;
        return reuse != null ? reuse : Bitmap.createBitmap(1024, 600, Bitmap.Config.ARGB_8888);
    }

    @Override
    protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        if (started) return;
        started = true;
        if (lead > 0f) begin();
        else postDelayed(watch, 100);
    }

    private void prime() {
        Thread t = new Thread("ctsv-startup-prime") {
            @Override
            public void run() {
                Bitmap a = load("su/t000.jpg", null), b = load("su/t001.jpg", null);
                synchronized (lock) {
                    if (handNs >= 0 || !alive) return;
                    buf[0] = a;
                    buf[1] = b;
                    primed = true;
                }
            }
        };
        t.setPriority(Thread.MIN_PRIORITY);
        t.start();
    }

    private int back() {
        return front == 0 ? 1 : 0;
    }

    private void flip() {
        front = back();
        frontIdx = readyIdx;
        readyIdx = -1;
        shown = false;
        lock.notifyAll();
    }

    private void begin() {
        synchronized (lock) {
            handNs = SystemClock.elapsedRealtimeNanos();
            if (primed && p0 < 1f) {
                front = 0;
                frontIdx = 0;
                readyIdx = 1;
                want = 0;
                shown = false;
            }
        }
        invalidate();
        Thread t = new Thread("ctsv-startup") {
            @Override
            public void run() {
                while (true) {
                    int idx, back;
                    synchronized (lock) {
                        long t0 = SystemClock.uptimeMillis();

                        while (alive && (readyIdx >= 0 || Math.max(frontIdx + 1, want) >= total
                                || (!shown && SystemClock.uptimeMillis() - t0 < 200))) {
                            try {
                                lock.wait(40);
                            } catch (InterruptedException ignored) {
                            }
                            if (readyIdx >= 0 || shown) t0 = SystemClock.uptimeMillis();
                        }
                        if (!alive) return;
                        idx = Math.max(frontIdx + 1, want);
                        back = back();
                    }
                    Bitmap b = load(name(idx), buf[back]);
                    boolean late;
                    synchronized (lock) {
                        buf[back] = b;
                        bufX[back] = ox(idx);
                        bufY[back] = oy(idx);
                        readyIdx = idx;
                        late = want >= idx;
                        if (late) flip();
                    }
                    if (late) postInvalidate();
                }
            }
        };
        t.setPriority(Thread.NORM_PRIORITY + 1);
        t.start();
        Choreographer.getInstance().postFrameCallback(this);
    }

    @Override
    protected void onDetachedFromWindow() {
        stop();
        super.onDetachedFromWindow();
    }

    void stop() {
        synchronized (lock) {
            alive = false;
            lock.notifyAll();
        }
        removeCallbacks(watch);
        Choreographer.getInstance().removeFrameCallback(this);
    }

    @Override
    public void doFrame(long frameTimeNanos) {
        if (!alive || handNs < 0) return;
        float tau = (SystemClock.elapsedRealtimeNanos() - handNs) / 1e9f, t = tau - lead;

        int idx = Math.min(total - 1, Math.max(0, (int) (p0 + Math.max(t, 0f) * FPS)));

        float homeAt = main / FPS + HOME, endAt = total / FPS;
        boolean turned = false;
        synchronized (lock) {
            if (idx != want) {
                want = idx;
                lock.notifyAll();
            }
            if (readyIdx >= 0 && want >= readyIdx) {
                flip();
                turned = true;
            }
        }
        if (turned) invalidate();
        float alpha = (lead > 0f ? Ui.sm(tau, 0f, lead) : 1f) * (1f - Ui.sm(t, homeAt, endAt));
        if (alpha != lastAlpha) setAlpha(alpha);
        lastAlpha = alpha;
        if (t >= homeAt && !homeSent) {
            homeSent = true;
            ev.home();
        }
        if (t >= endAt && !doneSent) {
            doneSent = true;
            stop();
            ev.done(note);
            return;
        }
        Choreographer.getInstance().postFrameCallback(this);
    }

    void end() {
        if (doneSent) return;
        doneSent = true;
        stop();
        if (!homeSent) {
            homeSent = true;
            ev.home();
        }
        ev.done(note);
    }

    @Override
    public boolean onTouchEvent(android.view.MotionEvent e) {
        if (mode != WAKE) return super.onTouchEvent(e);
        if (e.getActionMasked() == android.view.MotionEvent.ACTION_UP) {
            Journal.debug("wake: the start-up show was touched away");
            end();
        }
        return true;
    }

    private static long parse(String s) {
        try {
            return Long.parseLong(s);
        } catch (Throwable t) {
            return 0L;
        }
    }

    @Override
    public boolean hasOverlappingRendering() {
        return false;
    }

    @Override
    protected void onDraw(Canvas c) {
        Bitmap b;
        int x, y;
        synchronized (lock) {
            b = front >= 0 ? buf[front] : first;
            x = front >= 0 ? bufX[front] : ox(0);
            y = front >= 0 ? bufY[front] : oy(0);
            shown = true;
            lock.notifyAll();
        }
        if (firstDrawNs < 0) firstDrawNs = SystemClock.elapsedRealtimeNanos();
        c.drawColor(Color.BLACK);
        float s = Math.min(getWidth() / 1024f, getHeight() / 600f);
        c.save();
        c.translate((getWidth() - 1024f * s) / 2f, (getHeight() - 600f * s) / 2f);
        c.scale(s, s);
        if (b != null) c.drawBitmap(b, x, y, s == 1f ? null : bmpPaint);
        c.restore();
    }
}
