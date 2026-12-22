package ctsv.dash;

import android.content.Context;
import android.content.Intent;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.PixelFormat;
import android.graphics.RectF;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.WindowManager;

/**
 * The Camera button. It asks the radio's own controller for the reverse camera, the same way the reverse wire does, and
 * closes it again by the Close button, once the car moves, or after three minutes.
 */
final class CameraView {
    private CameraView() {
    }

    private static final byte[] SOFT_REVERSE_ON = {2, 7, 5, 0, 0, 0, 0, 0, 0, 0}, SOFT_REVERSE_OFF = {2, 7, 6, 0, 0, 0, 0, 0, 0, 0};

    private static final float MOVING_MPH = 10f;

    private static final long CLOSE_AFTER_MS = 180000L;
    private static final Handler h = new Handler(Looper.getMainLooper());
    private static Context app;
    private static View closeBtn;

    private static boolean ours;
    private static long openedAt;

    static void open(Context c) {
        app = c.getApplicationContext();
        if (ours) return;
        if (HeadUnit.reversing()) {
            Journal.debug("camera: already up (reverse): nothing sent");
            return;
        }
        ours = true;
        openedAt = SystemClock.uptimeMillis();
        app.sendBroadcast(toMcu(SOFT_REVERSE_ON));
        Journal.debug("camera: up by the Camera button (the MCU's software reverse, 02 07 05)");
        h.postDelayed(showClose, 600);
        h.postDelayed(watch, 1500);
        h.postDelayed(timeout, CLOSE_AFTER_MS);
    }

    static void close(String why) {
        if (!ours) return;
        if (app != null) app.sendBroadcast(toMcu(SOFT_REVERSE_OFF));
        end(why + " (the MCU's software reverse off, 02 07 06)");
    }

    private static Intent toMcu(byte[] bytes) {
        return new Intent(MCU_SET).putExtra("mcu_key", bytes.clone()).addFlags(Intent.FLAG_RECEIVER_FOREGROUND);
    }

    static final String MCU_SET = "action.mcukey.set";

    static boolean open() {
        return ours;
    }

    private static void end(String why) {
        ours = false;
        h.removeCallbacks(showClose);
        h.removeCallbacks(watch);
        h.removeCallbacks(timeout);
        if (closeBtn != null && app != null) {
            try {
                ((WindowManager) app.getSystemService(Context.WINDOW_SERVICE)).removeViewImmediate(closeBtn);
            } catch (Throwable t) {
                Journal.warn("camera: close button " + t);
            }
        }
        closeBtn = null;
        Journal.debug("camera: " + why);
    }

    private static final Runnable watch = new Runnable() {
        @Override
        public void run() {
            if (!ours) return;
            if (!HeadUnit.reversing() && SystemClock.uptimeMillis() - openedAt > 2500) {
                end("the camera went away by itself");
                return;
            }
            float mph = Car.speedNow();
            if (mph > MOVING_MPH) {
                close("the car is moving (" + Math.round(mph) + " mph)");
                return;
            }
            h.postDelayed(this, 500);
        }
    };

    private static final Runnable timeout = new Runnable() {
        @Override
        public void run() {
            close("three minutes open");
        }
    };

    private static final Runnable showClose = new Runnable() {
        @Override
        public void run() {
            if (!ours || closeBtn != null || app == null) return;
            final float w = 168f * Ui.s, ht = 60f * Ui.s;
            final Paint bg = new Paint(Paint.ANTI_ALIAS_FLAG), edge = new Paint(Paint.ANTI_ALIAS_FLAG), tx = new Paint(Paint.ANTI_ALIAS_FLAG);
            bg.setColor(Color.argb(200, 12, 12, 14));
            edge.setStyle(Paint.Style.STROKE);
            edge.setStrokeWidth(2f * Ui.s);
            edge.setColor(Color.argb(160, 255, 255, 255));
            tx.setColor(Color.WHITE);
            tx.setTextSize(24f * Ui.s);
            tx.setTextAlign(Paint.Align.CENTER);
            tx.setTypeface(Ui.face(600, 100));
            final RectF r = new RectF();
            View v = new View(app) {
                @Override
                protected void onDraw(Canvas cv) {
                    r.set(edge.getStrokeWidth(), edge.getStrokeWidth(), getWidth() - edge.getStrokeWidth(), getHeight() - edge.getStrokeWidth());
                    float rad = r.height() / 2f;
                    cv.drawRoundRect(r, rad, rad, bg);
                    cv.drawRoundRect(r, rad, rad, edge);
                    cv.drawText("Close", r.centerX(), r.centerY() - (tx.descent() + tx.ascent()) / 2f, tx);
                }

                @Override
                public boolean onTouchEvent(MotionEvent e) {
                    if (e.getAction() == MotionEvent.ACTION_UP) close("Close tapped");
                    return true;
                }
            };
            WindowManager.LayoutParams lp = new WindowManager.LayoutParams((int) w, (int) ht,
                    WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
                    WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE | WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN
                            | WindowManager.LayoutParams.FLAG_HARDWARE_ACCELERATED,
                    PixelFormat.TRANSLUCENT);
            lp.gravity = Gravity.TOP | Gravity.END;
            lp.x = (int) (24f * Ui.s);
            lp.y = (int) (24f * Ui.s);
            lp.windowAnimations = 0;
            lp.setTitle("CTS-V camera close");
            try {
                ((WindowManager) app.getSystemService(Context.WINDOW_SERVICE)).addView(v, lp);
                closeBtn = v;
            } catch (Throwable t) {
                Journal.warn("camera: no close button (" + t + "), closing");
                close("no close button");
            }
        }
    };
}
