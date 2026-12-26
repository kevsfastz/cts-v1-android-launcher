package ctsv.dash;

import android.content.Context;
import android.content.res.AssetFileDescriptor;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Matrix;
import android.graphics.SurfaceTexture;
import android.media.MediaPlayer;
import android.view.Choreographer;
import android.view.Surface;
import android.view.TextureView;
import android.view.View;
import android.widget.FrameLayout;

/**
 * The full-screen show when traction control or the stability system is switched: black comes up, the clip plays, the page
 * comes back.
 */
final class ModeScreen extends FrameLayout implements TextureView.SurfaceTextureListener, Choreographer.FrameCallback {
    interface Host {
        void covered(int state);

        void tag(int state);

        void ended();
    }

    static final float IN = 0.22f, OUT0 = 2.6f, OUT1 = 3.2f, TAG = 2.7f;

    static final float LEAD = 5f / 30f;

    static final float SWAP = 0.125f;
    private static final String[] CLIP = {null, "mode/tcoff.mp4", "mode/comp.mp4", "mode/staboff.mp4"};

    private static final class Sheet extends View {
        Sheet(Context c) {
            super(c);
        }

        @Override
        public boolean hasOverlappingRendering() {
            return false;
        }

        @Override
        protected void onDraw(Canvas c) {
            c.drawColor(Color.BLACK);
        }
    }

    private final Host host;
    private final Sheet sheet;
    private final TextureView tex;
    private Surface surface;
    private MediaPlayer mp;

    private boolean active, prepared, started, hasFrame, leaving, toldCovered, toldTag, waitSurface;

    private int state, next;

    private double now, riseAt, startAt, askedAt, zeroAt, leaveAt, swapAt = -1, preparedAt, startedAt;

    private float cover, riseFrom, leaveFrom, clipShare;

    ModeScreen(Context c, Host host) {
        super(c);
        this.host = host;
        sheet = new Sheet(c);
        sheet.setAlpha(0f);
        addView(sheet, Ui.full());
        tex = new TextureView(c);
        tex.setOpaque(true);
        tex.setAlpha(0f);
        tex.setSurfaceTextureListener(this);
        addView(tex, Ui.full());
    }

    /** the clip covers all of the screen: then the black under it need not be there */
    private boolean fills = true;

    @Override
    protected void onSizeChanged(int w, int h, int oldW, int oldH) {
        super.onSizeChanged(w, h, oldW, oldH);
        if (w <= 0 || h <= 0) return;
        // by itself the clip is pulled to the shape of the screen: that is taken back, and costs no picture more
        Matrix m = new Matrix();
        float s = ModeSize.of(w, h);
        if (w * 600 != h * 1024) m.setScale(s * ModeSize.W / w, s * ModeSize.H / h, w / 2f, h / 2f);
        tex.setTransform(m);
        fills = ModeSize.fills(w, h);
    }

    boolean active() {
        return active;
    }

    void show(int st) {
        if (st <= 0 || st >= CLIP.length) return;
        now = System.nanoTime() / 1e9;
        if (!active) {
            active = true;
            setClickable(true);
            cover = riseFrom = 0f;
            riseAt = now;
            leaving = toldCovered = false;
            startAt = now;
            begin(st);
            Choreographer.getInstance().postFrameCallback(this);
            return;
        }
        if (st == state && !leaving && swapAt < 0) return;

        riseFrom = cover;
        riseAt = now;
        leaving = false;
        toldCovered = false;
        startAt = now;
        next = st;
        if (hasFrame) {
            if (swapAt < 0) swapAt = now;
        } else begin(st);
    }

    void leave() {
        if (!active || leaving) return;
        now = System.nanoTime() / 1e9;
        if (swapAt >= 0) {
            closePlayer();
            hasFrame = false;
            clipShare = 0f;
            swapAt = -1;
        }
        next = 0;
        leaving = true;
        leaveAt = now;
        leaveFrom = cover;
    }

    void cancel() {
        if (!active) return;
        finish(false);
    }

    private void begin(int st) {
        closePlayer();
        state = st;
        next = 0;
        swapAt = -1;
        prepared = started = hasFrame = toldTag = false;
        clipShare = 0f;
        askedAt = now;
        if (surface == null) {
            waitSurface = true;
            return;
        }
        open();
    }

    private void open() {
        waitSurface = false;
        try {
            mp = new MediaPlayer();
            mp.setSurface(surface);
            java.io.File f = CarLook.file(CLIP[state]);
            if (f != null) {
                try (java.io.FileInputStream in = new java.io.FileInputStream(f)) {
                    mp.setDataSource(in.getFD());
                }
            } else {
                AssetFileDescriptor fd = getContext().getAssets().openFd(CLIP[state]);
                mp.setDataSource(fd.getFileDescriptor(), fd.getStartOffset(), fd.getLength());
                fd.close();
            }
            final MediaPlayer mine = mp;
            mp.setOnPreparedListener(new MediaPlayer.OnPreparedListener() {
                @Override
                public void onPrepared(MediaPlayer p) {
                    if (p == mp) {
                        prepared = true;
                        preparedAt = System.nanoTime() / 1e9;
                    }
                }
            });
            mp.setOnErrorListener(new MediaPlayer.OnErrorListener() {
                @Override
                public boolean onError(MediaPlayer p, int what, int extra) {
                    Journal.warn("mode screen: player error " + what + " " + extra);
                    if (p == mine && p == mp) giveUp();
                    return true;
                }
            });
            mp.prepareAsync();
        } catch (Exception e) {
            Journal.warn("mode screen: " + CLIP[state], e);
            giveUp();
        }
    }

    private void giveUp() {
        closePlayer();
        if (!active) return;
        hasFrame = false;
        clipShare = 0f;
        swapAt = -1;
        next = 0;
        if (!leaving) {
            leaving = true;
            leaveAt = System.nanoTime() / 1e9;
            leaveFrom = cover;
        }
    }

    private void closePlayer() {
        if (mp == null) return;
        try {
            mp.setOnPreparedListener(null);
            mp.setOnErrorListener(null);
            mp.release();
        } catch (Exception ignored) {
        }
        mp = null;
    }

    private void finish(boolean tell) {
        active = false;
        Choreographer.getInstance().removeFrameCallback(this);
        closePlayer();
        setClickable(false);
        sheet.setAlpha(0f);
        tex.setAlpha(0f);
        cover = 0f;
        clipShare = 0f;
        hasFrame = started = prepared = leaving = false;
        swapAt = -1;
        int st = state;
        state = next = 0;
        if (tell) {
            if (!toldTag) host.tag(st);
            host.ended();
        }
    }

    @Override
    public void doFrame(long frameTimeNanos) {
        if (!active) return;
        now = frameTimeNanos / 1e9;
        if (!started && prepared && mp != null && now >= startAt - 0.004) {
            try {
                mp.start();
                started = true;
                startedAt = System.nanoTime() / 1e9;
            } catch (Exception e) {
                Journal.warn("mode screen: start", e);
                giveUp();
            }
        }

        if (!hasFrame && !leaving && swapAt < 0 && now - askedAt > 1.5) {
            Journal.warn("mode screen: no picture after 1.5 s, handing the page back");
            giveUp();
        }
        float tc = hasFrame ? (float) (now - zeroAt) : -1f;
        if (!leaving && swapAt < 0 && tc >= OUT0) {
            leaving = true;
            leaveAt = zeroAt + OUT0;
            leaveFrom = cover;
        }

        if (leaving) cover = leaveFrom * (1f - Ui.sm((float) (now - leaveAt), 0f, OUT1 - OUT0));
        else {
            float span = IN * (1f - riseFrom);
            cover = span < 0.004f ? 1f : riseFrom + (1f - riseFrom) * Ui.sm((float) (now - riseAt), 0f, span);
        }

        if (swapAt >= 0) {
            clipShare = 1f - Ui.clamp((float) ((now - swapAt) / SWAP), 0f, 1f);
            if (clipShare <= 0f) begin(next);
        } else clipShare = hasFrame ? 1f : 0f;
        float clip = cover * clipShare;
        float sh = clip >= 0.999f ? 0f : 1f - (1f - cover) / (1f - clip);
        sheet.setAlpha(Ui.clamp(fills ? sh : cover, 0f, 1f));
        tex.setAlpha(Ui.clamp(clip, 0f, 1f));
        if (!toldCovered && !leaving && cover >= 0.999f) {
            toldCovered = true;
            host.covered(next != 0 ? next : state);
        }
        if (!toldTag && leaving && now - leaveAt >= TAG - OUT0) {
            toldTag = true;
            host.tag(state);
        }
        if (leaving && now - leaveAt >= OUT1 - OUT0) {
            finish(true);
            return;
        }
        Choreographer.getInstance().postFrameCallback(this);
    }

    @Override
    public void onSurfaceTextureAvailable(SurfaceTexture st, int w, int h) {
        surface = new Surface(st);
        if (active && waitSurface) {
            now = System.nanoTime() / 1e9;
            open();
        }
    }

    @Override
    public void onSurfaceTextureSizeChanged(SurfaceTexture st, int w, int h) {
    }

    @Override
    public boolean onSurfaceTextureDestroyed(SurfaceTexture st) {
        closePlayer();
        if (surface != null) surface.release();
        surface = null;
        if (active) giveUp();
        return true;
    }

    @Override
    public void onSurfaceTextureUpdated(SurfaceTexture st) {
        if (!active || !started || hasFrame || swapAt >= 0) return;

        hasFrame = true;
        double t = System.nanoTime() / 1e9;
        float pos = 0f;
        try {
            pos = mp.getCurrentPosition() / 1000f;
        } catch (Exception ignored) {
        }
        zeroAt = t - LEAD - Math.min(pos, 0.1f);
        Journal.debug(String.format(java.util.Locale.US, "mode screen %d: ready after %.0f ms, started at %.0f ms, first picture at %.0f ms; the takeover runs %.0f ms behind the button",
                state, (preparedAt - askedAt) * 1000.0, (startedAt - askedAt) * 1000.0, (t - askedAt) * 1000.0, (zeroAt - riseAt) * 1000.0));
    }
}
