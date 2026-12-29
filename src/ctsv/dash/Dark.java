package ctsv.dash;

import android.content.Context;
import android.content.Intent;
import android.graphics.Color;
import android.os.Handler;
import android.os.SystemClock;
import android.provider.Settings;
import android.view.MotionEvent;
import android.view.View;
import android.widget.FrameLayout;

/**
 * The moon button: the whole display off while the music plays on. The radio's own service switches the light behind
 * the panel, and it is asked directly. The radio's "Screen off" tile also writes that down in a setting, and then every
 * button brings the light back, the steering wheel's volume too. Without the setting the radio does not light the
 * panel for the reverse camera by itself, so that is done here, by its message and by its state. At key-on the radio
 * always lights the panel. A black page lies over the launcher meanwhile, so no touch lands on a button.
 */
final class Dark {
    private static final String LIGHT = "xy.android.lightscreen", LEVEL = "cur_light_level";
    private static final int LIT = 0, OFF = 2;
    /** The radio's own tile: its setting is 2 while it has the display off, and this message takes it back. */
    private static final String TILE = "xy_light_level", TILE_SWITCH = "xy.android.setScreenState", TILE_TO = "screenstate";
    private static final String TOUCH = "a touch";
    private static final String LEFT_OFF = "displayOff";
    private static final long LOOK_MS = 200L;
    /** The panel comes on at the radio's own brightness; ours follows this much later (Dim.again), so black stays till then. */
    private static final long SETTLE_MS = 400L;

    private final Context c;
    private final Handler h;
    private final View page;
    /** the display is on again */
    Runnable lit;
    private boolean off, swallow;
    private long since;

    Dark(Context c, FrameLayout root, Handler h) {
        this.c = c;
        this.h = h;
        page = new View(c);
        page.setBackgroundColor(Color.BLACK);
        page.setVisibility(View.GONE);
        root.addView(page, Ui.full());
        if (Prefs.of(c).getBoolean(LEFT_OFF, false)) {
            light(true);
            Journal.warn("dark: the launcher had stopped with the display off, it is on again");
        }
    }

    void close() {
        on("the launcher closes");
    }

    boolean up() {
        return off;
    }

    void off() {
        if (up()) return;
        off = true;
        since = SystemClock.elapsedRealtime();
        h.removeCallbacks(clear);
        page.bringToFront();
        page.setVisibility(View.VISIBLE);
        light(false);
        h.postDelayed(look, LOOK_MS);
        Journal.note("dark: the display is off (the moon button)");
    }

    void on(String why) {
        if (!up()) return;
        off = false;
        h.removeCallbacks(look);
        light(true);
        if (why.equals(TOUCH)) h.postDelayed(clear, SETTLE_MS);
        else page.setVisibility(View.GONE);
        if (lit != null) h.post(lit);
        Journal.note("dark: the display is on again after " + (SystemClock.elapsedRealtime() - since) / 1000 + " s (" + why + ")");
    }

    /** The first touch only wakes the display, whoever switched it off. True when the touch was that one. */
    boolean touch(MotionEvent e) {
        int a = e.getActionMasked();
        if (a == MotionEvent.ACTION_DOWN) {
            boolean tile = Settings.System.getInt(c.getContentResolver(), TILE, 0) == OFF;
            swallow = up() || tile;
            if (tile) {
                c.sendBroadcast(new Intent(TILE_SWITCH).putExtra(TILE_TO, 0));
                Dim.again(c);
            }
            on(TOUCH);
            return swallow;
        }
        boolean mine = swallow;
        if (a == MotionEvent.ACTION_UP || a == MotionEvent.ACTION_CANCEL) swallow = false;
        return mine;
    }

    private void light(boolean lit) {
        Prefs.of(c).edit().putBoolean(LEFT_OFF, !lit).commit();
        c.sendBroadcast(new Intent(LIGHT).putExtra(LEVEL, lit ? LIT : OFF).addFlags(Intent.FLAG_RECEIVER_FOREGROUND));
        // the radio lights the panel at its own brightness
        if (lit) Dim.again(c);
    }

    private final Runnable clear = new Runnable() {
        @Override
        public void run() {
            page.setVisibility(View.GONE);
        }
    };

    private final Runnable look = new Runnable() {
        @Override
        public void run() {
            if (!up()) return;
            if (HeadUnit.reversing()) on("the reverse camera");
            else h.postDelayed(this, LOOK_MS);
        }
    };
}
