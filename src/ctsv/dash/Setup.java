package ctsv.dash;

import android.content.ActivityNotFoundException;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.os.Handler;
import android.os.Looper;
import android.provider.Settings;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.List;

/**
 * The first-start screen. One tap does what a new radio needs: the launcher becomes the home screen, the radio stops asking
 * for a language at every start, the clock gets the right time zone and the steering wheel buttons are put right. It also
 * shows whether the cable was found. It comes up by itself once, and later from Settings, System.
 */
final class Setup extends FrameLayout {
    interface Host {
        void restart();

        void closed();
    }

    private static final String DONE = "setupDone";
    /** Set up was tapped: when the key goes off in the middle, the screen comes back until all of it is done */
    private static final String STARTED = "setupStarted";
    /** the radio's own settings app shows its language box at every start while this is 1, whatever was picked in it */
    private static final String LANGUAGE = "persist.language.state";

    private static final String[] ZONES = {"America/New_York", "America/Chicago", "America/Denver", "America/Los_Angeles", "America/Anchorage"},
            ZONE_NAMES = {"Eastern", "Central", "Mountain", "Pacific", "Alaska"};

    private static final int TODO = 0, BUSY = 1, GOOD = 2, BAD = 3;
    private static final int RIGHTS = 0, HOME = 1, LANG = 2, ZONE = 3, WHEEL = 4, CABLE = 5, RADIO = 6;
    private static final String[] LABELS = {"Permissions", "Home screen", "Language question at start-up", "Time zone", "Steering wheel buttons", "OBD cable", "This radio"};

    private final LauncherActivity a;
    private final Host host;
    private final Handler h = new Handler(Looper.getMainLooper());
    private final int[] state = new int[LABELS.length];
    private final String[] said = new String[LABELS.length];
    private final Rows rows;
    private final TextView hint;
    private final Widgets.Pill[] zonePills = new Widgets.Pill[ZONES.length + 1];
    private final Widgets.Pill main, later;
    private int zone = -1;
    private boolean working, finished, restart;

    static boolean needed(Context c) {
        return !Prefs.of(c).getBoolean(DONE, false)
                && (Prefs.of(c).getBoolean(STARTED, false) || !isHome(c) || "1".equals(HeadUnit.prop(LANGUAGE)));
    }

    /** "Not now" was tapped and Set up never: then the launcher does not help itself to any rights either. */
    static boolean skipped(Context c) {
        return Prefs.of(c).getBoolean(DONE, false) && !Prefs.of(c).getBoolean(STARTED, false);
    }

    /** True when Android opens this launcher at the Home button without asking. */
    static boolean isHome(Context c) {
        ResolveInfo r = c.getPackageManager().resolveActivity(new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME), PackageManager.MATCH_DEFAULT_ONLY);
        return r != null && r.activityInfo != null && c.getPackageName().equals(r.activityInfo.packageName);
    }

    Setup(LauncherActivity a, Host host) {
        super(a);
        this.a = a;
        this.host = host;
        setBackgroundColor(Color.BLACK);
        setClickable(true);
        label("Set up your radio", 30f, Ui.WHITE, 40f, 26f);
        label("Pick your time zone and tap Set up. You only do this once.", 15f, Ui.DIM, 40f, 70f);

        final List<View> none = new ArrayList<View>();
        for (int i = 0; i < zonePills.length; i++) {
            final int n = i;
            zonePills[i] = a.pillIn(this, none, i < ZONES.length ? ZONE_NAMES[i] : "Another one", 40f + i * 159f, 108f, 149f, 44f, new Runnable() {
                @Override
                public void run() {
                    pick(n);
                }
            });
        }
        rows = new Rows(a);
        addView(rows, Ui.at(40f, 168f, 944f, 276f));
        hint = label("", 16f, Ui.TEXT, 40f, 456f);
        main = a.pillIn(this, none, "Set up", 40f, 510f, 264f, 54f, new Runnable() {
            @Override
            public void run() {
                tapped();
            }
        });
        main.set("Set up", true);
        later = a.pillIn(this, none, "Not now", 320f, 510f, 180f, 54f, new Runnable() {
            @Override
            public void run() {
                if (!working) close();
            }
        });
        String now = HeadUnit.prop("persist.sys.timezone");
        for (int i = 0; i < ZONES.length; i++) if (ZONES[i].equals(now)) pick(i);
        look();
        h.post(cable);
        if (CarLook.year == 0) askCar();
    }

    /** First of all: whose car is it. Lies over the rest until it is answered. */
    private void askCar() {
        final FrameLayout page = new FrameLayout(a);
        page.setBackgroundColor(Color.BLACK);
        page.setClickable(true);
        page.addView(Ui.text(a, "Which car do you have?", 30f, 300, 104, Ui.WHITE), Ui.at(40f, 26f, 944f, 48f));
        page.addView(Ui.text(a, "Pick the year and the color. You can change both later in Settings, Vehicle.", 15f, 300, 104, Ui.DIM), Ui.at(40f, 70f, 944f, 24f));
        final List<View> none = new ArrayList<View>();
        final Widgets.Pill[] next = new Widgets.Pill[1];
        final CarPicker[] pick = new CarPicker[1];
        pick[0] = new CarPicker(a, new CarPicker.Host() {
            @Override
            public void carChanged(boolean color) {
                a.carHost.carChanged(color);
                pick[0].fill();
                next[0].set("Next", CarLook.year != 0);
            }

            @Override
            public void editLine() {
            }
        }, false);
        page.addView(pick[0], Ui.at(40f, 150f, CarPicker.W, CarPicker.H));
        next[0] = a.pillIn(page, none, "Next", 40f, 510f, 264f, 54f, new Runnable() {
            @Override
            public void run() {
                removeView(page);
            }
        });
        next[0].set("Next", false);
        if (Keep.there()) {
            final TextView words = Ui.text(a, "There is a copy of your settings on this radio.", 16f, 300, 104, Ui.TEXT);
            page.addView(words, Ui.at(40f, 456f, 640f, 28f));
            a.pillIn(page, none, "Restore my settings", 320f, 510f, 264f, 54f, new Runnable() {
                @Override
                public void run() {
                    a.restoreInSetup(words);
                }
            });
        }
        addView(page, Ui.full());
    }

    private TextView label(String t, float size, int color, float x, float y) {
        TextView v = Ui.text(a, t, size, 300, 104, color);
        addView(v, Ui.at(x, y, 944f, size * 1.6f));
        return v;
    }

    private void pick(int n) {
        if (working) return;
        zone = n;
        for (int i = 0; i < zonePills.length; i++) zonePills[i].set(zonePills[i].text, i == n);
        if (n == ZONES.length) {
            try {
                a.startActivity(new Intent(Settings.ACTION_DATE_SETTINGS));
            } catch (ActivityNotFoundException e) {
                Journal.warn("setup: no date settings here");
            }
        }
        if (!finished) hint.setText("");
    }

    private void set(int row, int s, String text) {
        state[row] = s;
        said[row] = text;
        rows.invalidate();
    }

    /** What is right already, before anything was tapped. */
    private void look() {
        boolean same = RadioKind.same(a);
        set(RADIO, same ? GOOD : BAD, RadioKind.words(a));
        if (!same) {
            hint.setText(RadioKind.MAY_NOT);
        }
        if (HeadUnit.allAllowed(a)) set(RIGHTS, GOOD, "Given");
        if (isHome(a)) set(HOME, GOOD, "CTS-V");
        if (!"1".equals(HeadUnit.prop(LANGUAGE))) set(LANG, GOOD, "Off");
    }

    private final Runnable cable = new Runnable() {
        @Override
        public void run() {
            if (getParent() == null && isLaidOut()) return;
            boolean on = CarLink.open();
            String text = on ? "Found: " + CarLink.adapter() : "Not found yet. You can plug it in any time";
            if (!text.equals(said[CABLE])) set(CABLE, on ? GOOD : TODO, text);
            h.postDelayed(this, 1000);
        }
    };

    private void tapped() {
        if (working) return;
        if (finished) {
            if (restart) {
                main.set("Restarting", true);
                host.restart();
            } else close();
            return;
        }
        if (zone < 0) {
            hint.setText("Pick your time zone first.");
            return;
        }
        working = true;
        Prefs.of(a).edit().putBoolean(STARTED, true).putBoolean(DONE, false).commit();
        main.set("One moment", true);
        later.setVisibility(INVISIBLE);
        hint.setText("Working on it. This can take a minute.");
        for (int i = 0; i < CABLE; i++) if (state[i] != GOOD || i == ZONE || i == WHEEL) set(i, BUSY, "One moment");
        final String id = zone < ZONES.length ? ZONES[zone] : null;
        String me = new ComponentName(a, LauncherActivity.class).flattenToString();
        String body = HeadUnit.rights(a) + "cmd package set-home-activity " + me + " >/dev/null 2>&1\n"
                + "setprop " + LANGUAGE + " 0\nsetprop persist.language.first.state 0\n"
                // the broadcast tells every running app
                + (id == null ? "" : "settings put global auto_time_zone 0\nsetprop persist.sys.timezone " + id + "\n"
                + "am broadcast -a android.intent.action.TIMEZONE_CHANGED --es time-zone " + id + " >/dev/null 2>&1\n")
                + "echo setup > $STATE";
        RootJob.run(a, "setup", body, "setup", "first start", 10000L, 2, new RootJob.Done() {
            @Override
            public void on(final String answer) {
                h.post(new Runnable() {
                    @Override
                    public void run() {
                        settled(id, answer != null);
                    }
                });
            }
        });
    }

    private void settled(String id, boolean helped) {
        if (HeadUnit.allAllowed(a)) set(RIGHTS, GOOD, "Given");
        else set(RIGHTS, BAD, "By hand: Android settings, Apps, Special access");
        if (isHome(a)) set(HOME, GOOD, "CTS-V");
        else set(HOME, BAD, "Press Home, pick CTS-V and Always");
        if (!"1".equals(HeadUnit.prop(LANGUAGE))) set(LANG, GOOD, "Off");
        else set(LANG, BAD, "Could not be switched off");
        String now = HeadUnit.prop("persist.sys.timezone");
        if (id == null) set(ZONE, GOOD, now);
        else if (id.equals(now)) set(ZONE, GOOD, ZONE_NAMES[zone]);
        else set(ZONE, BAD, "Set it in the Android settings");
        Journal.note("setup: helper " + (helped ? "answered" : "did not answer") + ", home " + isHome(a) + ", language " + HeadUnit.prop(LANGUAGE) + ", zone " + now);
        if (helped) WheelButtons.look(a, seen);
        else wheel(WheelButtons.OTHER);
    }

    private final WheelButtons.Done seen = new WheelButtons.Done() {
        @Override
        public void on(String s) {
            if (s.equals(WheelButtons.STOCK)) WheelButtons.fix(a, new WheelButtons.Done() {
                @Override
                public void on(String t) {
                    wheel(t);
                }
            });
            else wheel(s);
        }
    };

    private void wheel(String s) {
        restart = s.equals(WheelButtons.RESTART);
        if (s.equals(WheelButtons.FIXED)) set(WHEEL, GOOD, "Fixed");
        else if (restart) set(WHEEL, GOOD, "Fixed, works after the restart");
        else if (s.equals(WheelButtons.OTHER)) set(WHEEL, BAD, "Not for this radio, or it is set to another car");
        else set(WHEEL, BAD, "Did not work. Try again in Settings, System");
        Journal.note("setup: wheel buttons " + s);
        working = false;
        finished = true;
        Prefs.of(a).edit().putBoolean(DONE, true).commit();
        boolean all = true;
        for (int i = 0; i < CABLE; i++) all &= state[i] == GOOD;
        a.fillSystem();
        hint.setText(restart ? (all ? "All set. Restart the radio once and you're done." : "Restart the radio once. Then see to the orange lines.")
                : all ? "All set." : "See to the orange lines. Everything else is done.");
        main.set(restart ? "Restart the radio" : "Done", true);
        if (restart) {
            later.set("Later", false);
            later.setVisibility(VISIBLE);
        }
    }

    /** the wheel buttons are changed and wait for a restart of the radio */
    boolean wantsRestart() {
        return restart;
    }

    boolean busy() {
        return working;
    }

    void close() {
        Prefs.of(a).edit().putBoolean(DONE, true).apply();
        h.removeCallbacks(cable);
        host.closed();
    }

    private final class Rows extends View {
        private static final float STEP = 39f;
        private final Paint name = Ui.paint(18f, 300, 104, Ui.TEXT, Paint.Align.LEFT), text = Ui.paint(17f, 300, 104, Ui.DIM, Paint.Align.RIGHT),
                line = Ui.stroke(1f, 0x14ffffff), mark = Ui.stroke(2.4f, 0xff6fd38a), ring = Ui.stroke(1.4f, 0x55ffffff);

        Rows(Context c) {
            super(c);
            mark.setStrokeCap(Paint.Cap.ROUND);
        }

        @Override
        protected void onDraw(Canvas c) {
            c.scale(Ui.s, Ui.s);
            for (int i = 0; i < LABELS.length; i++) {
                float y = i * STEP + STEP / 2f;
                if (state[i] == GOOD) {
                    c.drawLine(4f, y, 9f, y + 6f, mark);
                    c.drawLine(9f, y + 6f, 19f, y - 6f, mark);
                } else {
                    ring.setColor(state[i] == BAD ? 0xffffa800 : 0x55ffffff);
                    c.drawCircle(11f, y, 6f, ring);
                }
                c.drawText(LABELS[i], 40f, y + 6f, name);
                text.setColor(state[i] == BAD ? 0xffffa800 : state[i] == GOOD ? Ui.TEXT : Ui.DIM);
                if (said[i] != null) c.drawText(said[i], 940f, y + 6f, text);
                c.drawLine(0f, (i + 1) * STEP, 944f, (i + 1) * STEP, line);
            }
        }
    }
}
