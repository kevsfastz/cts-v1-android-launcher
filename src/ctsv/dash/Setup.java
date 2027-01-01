package ctsv.dash;

import android.content.ActivityNotFoundException;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.graphics.Canvas;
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

    private static final String DONE = SetupWhen.DONE, STARTED = SetupWhen.STARTED;
    /** the radio's own settings app shows its language box at every start while this is 1, whatever was picked in it */
    private static final String LANGUAGE = "persist.language.state";

    private static final String[] ZONES = {"America/New_York", "America/Chicago", "America/Denver", "America/Los_Angeles", "America/Anchorage"},
            ZONE_NAMES = {"Eastern", "Central", "Mountain", "Pacific", "Alaska"};

    private static final int TODO = 0, BUSY = 1, GOOD = 2, BAD = 3;
    private static final int RIGHTS = 0, HOME = 1, LANG = 2, ZONE = 3, WHEEL = 4, CABLE = 5, RADIO = 6;
    private static final String[] LABELS = {"Permissions", "Home screen", "Language question at start-up", "Time zone", "Steering wheel buttons", "OBD cable", "This radio"};

    /** one step less than opaque: that is drawn in its place, and nobody sees the difference */
    private static final int NEARLY_BLACK = 0xfe000000;

    private final LauncherActivity a;
    private final Host host;
    private final Handler h = new Handler(Looper.getMainLooper());
    private final int[] state = new int[LABELS.length];
    private final String[] said = new String[LABELS.length];
    private final Checks rows;
    private final TextView hint;
    private final Widgets.Pill[] zonePills = new Widgets.Pill[ZONES.length + 1];
    private final Widgets.Pill main, later;
    private int zone = -1;
    private boolean working, finished, restart;

    static boolean needed(Context c) {
        return SetupWhen.now(Prefs.of(c), isHome(c), "1".equals(HeadUnit.prop(LANGUAGE)), LastRun.boot(c));
    }

    /** He has picked the launcher in Android's own question, so nothing of the above is left, but it has no rights. */
    static boolean neededLater(Context c) {
        return SetupWhen.later(Prefs.of(c), !HeadUnit.allAllowed(c));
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
        // not Color.BLACK: Android 10 draws an opaque fill over the whole page too late here, after the title and the line under it, and both are gone
        setBackgroundColor(NEARLY_BLACK);
        setClickable(true);
        label("Set up your radio", 30f, Ui.WHITE, 40f, 26f);
        label("Pick your time zone and tap Set up. You only do this once.", 20f, Ink.LINE, 40f, 68f);

        final List<View> none = new ArrayList<View>();
        for (int i = 0; i < zonePills.length; i++) {
            final int n = i;
            zonePills[i] = a.pillIn(this, none, i < ZONES.length ? ZONE_NAMES[i] : "Other", 40f + i * 159f, 108f, 149f, 44f, new Runnable() {
                @Override
                public void run() {
                    pick(n);
                }
            });
        }
        rows = new Checks(a);
        addView(rows, Ui.at(40f, 168f, 944f, 276f));
        hint = label("", 18f, Ui.TEXT, 40f, 456f);
        main = a.pillIn(this, none, "Set up", 40f, 510f, 264f, 54f, new Runnable() {
            @Override
            public void run() {
                tapped();
            }
        });
        main.set("Set up", true);
        main.big(22f);
        later = a.pillIn(this, none, "Not now", 320f, 510f, 180f, 54f, new Runnable() {
            @Override
            public void run() {
                if (!working) close();
            }
        });
        later.big(22f);
        String now = HeadUnit.prop("persist.sys.timezone");
        for (int i = 0; i < ZONES.length; i++) if (ZONES[i].equals(now)) pick(i);
        look();
        h.post(cable);
        SetupWhen.Open open = SetupWhen.Open.of(Prefs.of(a));
        // the year the car says itself; the color it can't say
        if (open != null && open.zone < zonePills.length) goOn(open);
        else if (CarLook.year == 0 || ThisCar.automatic() && !Prefs.of(a).contains("carColor")) askCar();
    }

    /** Set up has run, but nobody has closed it, and Android has opened a new launcher: everything is as it was, or as it is by now. */
    private void goOn(SetupWhen.Open open) {
        zone = open.zone;
        for (int i = 0; i < zonePills.length; i++) zonePills[i].set(zonePills[i].text, i == zone);
        noHelp = open.noHelp;
        restart = open.restarts(LastRun.boot(a));
        lines(zone < ZONES.length ? ZONES[zone] : null);
        set(WHEEL, open.wheel == GOOD ? GOOD : BAD, open.restart.isEmpty() || restart ? open.said : "Fixed");
        later.setVisibility(INVISIBLE);
        over();
    }

    /** Set up is through. As long as he has something to do here, a new launcher opens it again. Both in one go: the key may go off at any moment. */
    private void keepOpen() {
        boolean todo = false;
        for (int i = 0; i <= ZONE; i++) todo |= state[i] != GOOD;
        android.content.SharedPreferences sp = Prefs.of(a);
        String line = todo || restart ? new SetupWhen.Open(zone, state[WHEEL], restart ? LastRun.boot(a) : "", todo, String.valueOf(said[WHEEL]), noHelp).line() : "";
        if (!sp.getBoolean(DONE, false) || !line.equals(sp.getString(SetupWhen.OPEN, ""))) sp.edit().putBoolean(DONE, true).putString(SetupWhen.OPEN, line).commit();
    }

    /** First of all: whose car is it. Lies over the rest until it is answered. */
    private void askCar() {
        final FrameLayout page = new FrameLayout(a);
        // not Color.BLACK here either: Android 10 draws that one too early, and the page below shows through
        page.setBackgroundColor(NEARLY_BLACK);
        // nothing of the other page lies under it
        rest(INVISIBLE);
        page.setClickable(true);
        page.addView(Ui.text(a, "Which car do you have?", 30f, 300, 104, Ui.WHITE), Ui.at(40f, 26f, 944f, 48f));
        page.addView(Ui.text(a, "Automatic takes the year from the car. You can change all of this later in Settings.", 20f, 300, 100, Ink.LINE), Ui.at(40f, 70f, 944f, 32f));
        final List<View> none = new ArrayList<View>();
        final Widgets.Pill[] next = new Widgets.Pill[1];
        final CarPicker[] pick = new CarPicker[1];
        final Rows list = Rows.big(a, 2f * Rows.BIG + CarPicker.BIG);
        pick[0] = new CarPicker(a, new CarPicker.Host() {
            @Override
            public void carChanged(boolean color) {
                a.carHost.carChanged(color);
                pick[0].fill();
            }

            @Override
            public void editLine() {
            }
        }, list, false);
        final MapButton.Before before = new MapButton.Before(a.mapPick(), ZLink.on(a));
        list.change = new Rows.Change() {
            @Override
            public void on(Rows.Item it, int button) {
                if (it.id.equals("phoneUse")) {
                    boolean yes = it.value != 0;
                    a.pickMapButton(before.pick(yes));
                    if (before.off(yes, ZLink.on(a))) ZLink.set(a, false);
                    list.sub("phoneUse", "");
                    if (yes) a.unless(AppButton.CARPLAY, new Runnable() {
                        @Override
                        public void run() {
                            // he may have changed his mind, or gone on
                            if (page.getParent() != null && list.find("phoneUse").value != 0) whichApp(list);
                        }
                    });
                } else pick[0].touched(it);
            }
        };
        // then the Map button on the home screen is that one, see MapButton
        list.seg("phoneUse", "Do you use CarPlay or Android Auto?", "No", "Yes");
        list.set("phoneUse", MapButton.phone(a.mapPick()) ? 1 : 0);
        page.addView(list, Rows.place(108f, 2f * Rows.BIG + CarPicker.BIG));
        next[0] = a.pillIn(page, none, "Next", 40f, 510f, 264f, 54f, new Runnable() {
            @Override
            public void run() {
                // black is a choice too: it is not asked again
                CarLook.setColor(a, CarLook.color);
                removeView(page);
                rest(VISIBLE);
            }
        });
        next[0].set("Next", true);
        next[0].big(22f);
        if (Keep.there()) {
            final TextView words = Ui.text(a, "There is a copy of your settings on this radio.", 20f, 300, 104, Ui.TEXT);
            page.addView(words, Ui.at(40f, 475f, 640f, 28f));
            a.pillIn(page, none, "Restore my settings", 320f, 510f, 264f, 54f, new Runnable() {
                @Override
                public void run() {
                    a.restoreInSetup(words);
                }
            }).big(22f);
        }
        addView(page, Ui.full());
    }

    /** which app is his CarPlay: over the first question, on a radio whose app nobody knows */
    private AppPicker picker;

    private void whichApp(final Rows list) {
        if (picker != null) return;
        picker = new AppPicker(a, new AppPicker.Host() {
            @Override
            public void back() {
                over(picker);
            }

            @Override
            public void picked(AppButton b) {
                if (picker == null) return;
                list.sub("phoneUse", a.opensName(b));
                back();
            }
        }, 600f);
        picker.setBackgroundColor(NEARLY_BLACK);
        picker.setClickable(true);
        picker.ask(AppButton.CARPLAY);
        addView(picker, Ui.full());
    }

    private void over(AppPicker p) {
        if (p != null) removeView(p);
        picker = null;
    }

    /** The apps are known now, or others than before. */
    void apps() {
        if (picker != null) picker.fill();
    }

    /** Back closes what lies over the question first. */
    boolean back() {
        if (picker == null) return false;
        over(picker);
        return true;
    }

    /** All that is on this page, without the one that may lie over it. */
    private void rest(int visibility) {
        for (int i = 0; i < getChildCount(); i++) getChildAt(i).setVisibility(visibility);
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
            String text = on ? "Found: " + CarLink.adapter() : CarLink.notAllowed() ? "Android has to allow it. Plug it in again and tap OK" : "Not found yet. Plug it into the radio's USB, now or later";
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

    /** What can be looked up of the first four. */
    private String lines(String id) {
        if (HeadUnit.allAllowed(a)) set(RIGHTS, GOOD, "Given");
        else set(RIGHTS, BAD, missing());
        if (isHome(a)) set(HOME, GOOD, "CTS-V");
        else set(HOME, BAD, "Tap here and pick CTS-V");
        if (!"1".equals(HeadUnit.prop(LANGUAGE))) set(LANG, GOOD, "Off");
        else set(LANG, BAD, "Still on. It only asks at start-up");
        String now = HeadUnit.prop("persist.sys.timezone");
        if (id == null) set(ZONE, GOOD, now);
        else if (id.equals(now)) set(ZONE, GOOD, ZONE_NAMES[zone]);
        else set(ZONE, BAD, "Tap here to set it");
        return now;
    }

    private void settled(String id, boolean helped) {
        String now = lines(id);
        Journal.note("setup: helper " + (helped ? "answered" : "did not answer") + ", home " + isHome(a) + ", language " + HeadUnit.prop(LANGUAGE) + ", zone " + now);
        noHelp = helped ? "" : RootJob.why("setup");
        String why = helped ? "the radio's helper ran it, but nothing changed" : noHelp, err = RootJob.complaint("setup");
        if (helped && !err.isEmpty()) why = "the radio's helper ran it, but it did not work: " + err;
        for (int i = 0; i <= ZONE; i++) {
            if (state[i] == BAD) Journal.note("setup: " + LABELS[i] + ": not done, " + why + (i == RIGHTS ? ". Missing: " + HeadUnit.missingRights(a) : ""));
        }
        if (helped) WheelButtons.look(a, seen);
        else wheel(WheelButtons.OTHER);
    }

    /** why nothing could be set up, "" when the radio's helper did its part */
    private String noHelp = "";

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
        else if (!noHelp.isEmpty()) set(WHEEL, BAD, "Not possible on this radio");
        else if (s.equals(WheelButtons.OTHER)) set(WHEEL, BAD, "Not possible on this radio, or it's set to another car");
        else set(WHEEL, BAD, "Did not work. Try again in Settings, System");
        Journal.note("setup: wheel buttons " + s);
        if (state[WHEEL] == BAD) {
            String why = !noHelp.isEmpty() ? noHelp : s.equals(WheelButtons.OTHER) ? WheelButtons.whyOther(a) : RootJob.why("wheel");
            Journal.note("setup: " + LABELS[WHEEL] + ": not done, " + why);
        }
        working = false;
        over();
        a.fillSystem();
    }

    private void over() {
        finished = true;
        keepOpen();
        boolean all = true;
        for (int i = 0; i < CABLE; i++) all &= state[i] == GOOD;
        hint.setText(restart ? (all ? "All set. Restart the radio once and you're done." : "Restart the radio once. Then take care of the orange lines.")
                : all ? "All set." : !noHelp.isEmpty() ? "This radio wants you to do the orange lines yourself. Tap a line."
                : "Tap the orange lines, one after the other. Everything else is done.");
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
        Prefs.of(a).edit().putBoolean(DONE, true).remove(SetupWhen.OPEN).apply();
        h.removeCallbacks(cable);
        host.closed();
    }

    // ---------- an orange line opens the page it is about ----------

    private String missing() {
        String all = HeadUnit.missingRights(a);
        return all.isEmpty() ? "Given" : "Tap here to allow it: " + all.split(", ")[0];
    }

    private static final int ASK = 77;
    /** the right that was asked for last: when it is still not there, Android's own page for the app is next */
    private String asked = "";

    private void open(int row) {
        android.net.Uri me = android.net.Uri.parse("package:" + a.getPackageName());
        if (row == RIGHTS) {
            String first = HeadUnit.missingRights(a).split(", ")[0];
            if ((first.equals("location") || first.equals("microphone")) && !first.equals(asked)) {
                asked = first;
                a.requestPermissions(new String[]{first.equals("location") ? android.Manifest.permission.ACCESS_FINE_LOCATION : android.Manifest.permission.RECORD_AUDIO}, ASK);
                return;
            }
            page(first.equals("display over other apps") ? new Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, me)
                    : first.equals("modify system settings") ? new Intent(Settings.ACTION_MANAGE_WRITE_SETTINGS, me)
                    : first.equals("notification access") ? new Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS) : new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, me));
        } else if (row == HOME) page(new Intent(Settings.ACTION_HOME_SETTINGS));
        else if (row == LANG) page(new Intent(Settings.ACTION_LOCALE_SETTINGS));
        else if (row == ZONE) page(new Intent(Settings.ACTION_DATE_SETTINGS));
        else if (row == WHEEL) a.info("Steering wheel buttons", "The radio's own box has to be set to the right car. In the radio's car settings open Factory Settings (the password is 8888), then 101 Protocol Settings, "
                + "and pick LuZheng, Cadillac, Escalade/GMC/SLS. The same page has to say \"Protocol is connected\".\n\nOn a radio of another make the launcher can't change them.", "OK, got it", null);
        else if (row == RADIO) a.info("A different radio", RadioKind.MAY_NOT + " If something doesn't work, send me a report. It is in Settings, Options.", "OK, got it", null);
    }

    private void page(Intent i) {
        try {
            a.startActivity(i);
        } catch (RuntimeException e) {
            // some radios have not all of Android's pages
            Journal.warn("setup: no such page here, " + e.getClass().getSimpleName());
            try {
                a.startActivity(new Intent(Settings.ACTION_SETTINGS));
            } catch (RuntimeException x) {
                hint.setText("This radio has no page for that.");
            }
        }
    }

    /** He is back from one of those pages. */
    @Override
    public void onWindowFocusChanged(boolean has) {
        super.onWindowFocusChanged(has);
        if (!has || !finished) return;
        if (state[RIGHTS] == BAD) set(RIGHTS, HeadUnit.allAllowed(a) ? GOOD : BAD, missing());
        if (state[HOME] == BAD && isHome(a)) set(HOME, GOOD, "CTS-V");
        if (state[ZONE] == BAD && zone >= 0 && zone < ZONES.length && ZONES[zone].equals(java.util.TimeZone.getDefault().getID())) set(ZONE, GOOD, ZONE_NAMES[zone]);
        keepOpen();
        boolean all = true;
        for (int i = 0; i < CABLE; i++) all &= state[i] == GOOD;
        if (all) hint.setText(restart ? "All set. Restart the radio once and you're done." : "All set.");
    }

    private final class Checks extends View implements Spots.Has {
        private static final float STEP = 39f;
        private final Paint name = Ui.paint(20f, 300, 104, Ui.TEXT, Paint.Align.LEFT), text = Ui.paint(18f, 300, 104, Ui.DIM, Paint.Align.RIGHT),
                fill = new Paint(), way = Parts.more(), line = Ui.stroke(1f, 0x14ffffff), mark = Ui.stroke(2.4f, 0xff6fd38a), ring = Ui.stroke(1.4f, 0x55ffffff);

        Checks(Context c) {
            super(c);
            mark.setStrokeCap(Paint.Cap.ROUND);
        }

        private int pressed = -1;

        /** The line under the finger, -1 = none. They are low, and most of them can't be tapped: then the next one takes the finger beside it too. */
        private int row(float y) {
            int best = -1;
            float near = Spots.FINGER / 2f;
            for (int i = 0; i < LABELS.length && !working; i++) {
                float far = Math.abs(y - (i + 0.5f) * STEP);
                if (state[i] != BAD || far > near) continue;
                best = i;
                near = far;
            }
            return best;
        }

        @Override
        public void spots(Spots to) {
            for (int i = 0; i < LABELS.length && !working; i++) {
                if (state[i] != BAD) continue;
                // up to the middle between it and another one that can be tapped, or as far as a finger needs
                float mid = (i + 0.5f) * STEP, from = mid - Spots.FINGER / 2f, till = mid + Spots.FINGER / 2f;
                for (int k = 0; k < LABELS.length; k++) {
                    if (k == i || state[k] != BAD) continue;
                    float half = (i + k + 1) * STEP / 2f;
                    if (k < i) from = Math.max(from, half);
                    else till = Math.min(till, half);
                }
                to.add(LABELS[i], 0f, i * STEP, 944f, STEP, 0f, from, 944f, till - from);
            }
        }

        @Override
        public boolean onTouchEvent(android.view.MotionEvent e) {
            int i = row(e.getY() / Ui.s);
            boolean can = i >= 0;
            if (e.getAction() == android.view.MotionEvent.ACTION_DOWN) pressed = can ? i : -1;
            else if (e.getAction() == android.view.MotionEvent.ACTION_UP) {
                int was = pressed;
                pressed = -1;
                invalidate();
                if (can && was == i) open(i);
                return true;
            } else if (e.getAction() == android.view.MotionEvent.ACTION_CANCEL) pressed = -1;
            invalidate();
            return pressed >= 0;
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
                float right = state[i] == BAD ? 916f : 940f;
                if (i == pressed) {
                    fill.setColor(0x14ffffff);
                    c.drawRect(0f, i * STEP + 1f, 944f, (i + 1) * STEP, fill);
                }
                if (state[i] == BAD) Parts.more(c, 932f, y, way);
                if (said[i] != null) c.drawText(said[i], right, y + 6f, text);
                c.drawLine(0f, (i + 1) * STEP, 944f, (i + 1) * STEP, line);
            }
        }
    }
}
