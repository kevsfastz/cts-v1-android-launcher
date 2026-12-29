package ctsv.notify;

import android.Manifest;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.os.PowerManager;
import android.os.SystemClock;
import android.provider.Settings;
import android.view.Gravity;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.LinearLayout;

import java.util.ArrayList;

/** The four steps, each with a tick once it is done, and how the link is doing. */
final class SetupPage extends MainActivity.Page {
    /** without these four messages do not work as they should; the other two only add something */
    private static final String[] MESSAGES = {Manifest.permission.RECORD_AUDIO, Manifest.permission.READ_CONTACTS,
            Manifest.permission.READ_MEDIA_AUDIO, Manifest.permission.CALL_PHONE};
    private static final String PLACE = Manifest.permission.ACCESS_FINE_LOCATION, COARSE = Manifest.permission.ACCESS_COARSE_LOCATION,
            ALWAYS = Manifest.permission.ACCESS_BACKGROUND_LOCATION, NOTES = Manifest.permission.POST_NOTIFICATIONS;
    private static final String[][] WHY = {{"Microphone", "to speak a reply in the car"}, {"Contacts", "for your favorites"},
            {"Audio", "for each app's own sound"}, {"Phone", "to call back from the radio"}, {"Location", "to remember where you parked"},
            {"Notifications", "to tell you what you left open"}};
    private static final int FIRST = 1, PLACES = 2;

    /** Android starts the part that reads the notifications by itself: it gets so long for it before anything is said */
    private static final long STARTS_MS = 6000L;

    private Look.Text lead, radio, access;
    private long since = SystemClock.elapsedRealtime();
    private View radioRow, radioLine;
    private final Step[] steps = new Step[4];
    private long askedAt;

    SetupPage(MainActivity a) {
        super(a);
    }

    // ---------- what is done ----------

    private static boolean code(Context c) {
        return Pairing.done(c);
    }

    private static boolean access(Context c) {
        String on = Settings.Secure.getString(c.getContentResolver(), "enabled_notification_listeners");
        return on != null && on.contains(new ComponentName(c, Listener.class).flattenToString());
    }

    private static boolean has(Context c, String permission) {
        return c.checkSelfPermission(permission) == PackageManager.PERMISSION_GRANTED;
    }

    private static boolean kept(Context c, String what) {
        return c.getSharedPreferences("setup", Context.MODE_PRIVATE).getBoolean(what, false);
    }

    /** Nobody has to allow the place and the notifications: a no is an answer too, and only what needs them is missing. */
    private static boolean permissions(Context c) {
        for (String p : MESSAGES) if (!has(c, p)) return false;
        return (has(c, PLACE) || kept(c, "askedPlace")) && (has(c, NOTES) || kept(c, "askedNotes"));
    }

    private static boolean runs(Context c) {
        return ((PowerManager) c.getSystemService(Context.POWER_SERVICE)).isIgnoringBatteryOptimizations(c.getPackageName());
    }

    static boolean open(Context c) {
        return !code(c) || !access(c) || !permissions(c) || !runs(c);
    }

    // ---------- the page ----------

    private final class Step {
        final LinearLayout view = new LinearLayout(a);
        private final View tick, circle;
        private final Look.Text state;
        private final Look.Pill pill;
        private final LinearLayout buttons;

        /** One more button, before the other one: it is tapped first. */
        Look.Pill first(String button, Runnable tap) {
            Look.Pill p = new Look.Pill(k, button, 0, 48, 15, 20).tap(tap);
            LinearLayout.LayoutParams l = k.at(Look.WRAP, 48, 0);
            l.rightMargin = k.dp(10);
            buttons.addView(p, 0, l);
            return p;
        }

        Step(String name, View why, String button, Runnable tap) {
            view.setBaselineAligned(false);
            view.setPadding(0, k.dp(16), 0, k.dp(18));
            FrameLayout mark = new FrameLayout(a);
            tick = k.icon(R.drawable.i_check, 24, k.accent);
            mark.addView(tick, new FrameLayout.LayoutParams(k.dp(24), k.dp(24)));
            circle = new View(a);
            circle.setBackground(k.shape(0, k.dim, 1.5f, 7));
            mark.addView(circle, new FrameLayout.LayoutParams(k.dp(14), k.dp(14), Gravity.CENTER));
            view.addView(mark, k.at(24, 24, 0));
            LinearLayout l = k.column();
            LinearLayout top = k.row();
            top.addView(k.text(name, 17, 24, 400, k.strong), k.rest(Look.WRAP));
            state = k.text("", 14, 24, 400, k.soft);
            LinearLayout.LayoutParams p = k.at(Look.WRAP, Look.WRAP, 0);
            p.leftMargin = k.dp(12);
            top.addView(state, p);
            l.addView(top);
            l.addView(why, k.at(Look.FULL, Look.WRAP, 5));
            pill = new Look.Pill(k, button, 0, 48, 15, 20).tap(tap);
            buttons = k.row();
            buttons.addView(pill, k.at(Look.WRAP, 48, 0));
            l.addView(buttons, k.at(Look.FULL, 48, 14));
            p = k.rest(Look.WRAP);
            p.leftMargin = k.dp(14);
            view.addView(l, p);
        }

        void set(boolean done, boolean next, String word, boolean more) {
            MainActivity.show(tick, done);
            MainActivity.show(circle, !done);
            state.say(done ? word : "");
            MainActivity.show(buttons, !done || more);
            pill.main(next);
        }
    }

    private Look.Text why(String s) {
        return k.text(s, 14, 20, 400, k.dim);
    }

    private View reasons() {
        LinearLayout l = k.column();
        for (int i = 0; i < WHY.length; i++) {
            LinearLayout r = new LinearLayout(a);
            r.setBaselineAligned(false);
            r.addView(k.text(WHY[i][0], 14, 20, 400, k.soft), new LinearLayout.LayoutParams(Math.round(k.px(104) * k.sp(14) / k.px(14)), Look.WRAP));
            r.addView(why(WHY[i][1]), k.rest(Look.WRAP));
            l.addView(r, k.at(Look.FULL, Look.WRAP, 2));
        }
        return l;
    }

    @Override
    View make() {
        LinearLayout l = k.column();
        l.setPadding(k.dp(24), 0, k.dp(24), k.dp(16));
        l.addView(k.title("Set up"), k.at(Look.FULL, Look.WRAP, 12));
        lead = k.text("", 15, 22, 400, k.dim);
        l.addView(lead, k.at(Look.FULL, Look.WRAP, 2));
        l.addView(k.line(), k.at(Look.FULL, 1, 16));
        steps[0] = new Step("Code from the radio", why("So nobody else on the same Wi-Fi can read your messages."), "Enter the code", () -> a.go(MainActivity.CODE));
        access = why(ACCESS);
        steps[1] = new Step("Notification access", access, "Turn on", () -> {
            a.getSharedPreferences("setup", Context.MODE_PRIVATE).edit().putBoolean(TRIED, true).apply();
            a.open(new Intent(Settings.ACTION_NOTIFICATION_LISTENER_DETAIL_SETTINGS)
                    .putExtra(Settings.EXTRA_NOTIFICATION_LISTENER_COMPONENT_NAME, new ComponentName(a, Listener.class).flattenToString()));
        });
        info = steps[1].first("App info", () -> {
            seenInfo = true;
            a.open(new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:" + a.getPackageName())));
        });
        steps[2] = new Step("Permissions", reasons(), "Allow", this::allow);
        steps[3] = new Step("Keep it running", why("So the phone does not stop the app while it is in your pocket."), "Allow",
                () -> a.open(new Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS, Uri.parse("package:" + a.getPackageName()))));
        for (Step s : steps) {
            l.addView(s.view);
            l.addView(k.line(), k.at(Look.FULL, 1, 0));
        }
        LinearLayout r = k.row();
        LinearLayout w = k.column();
        w.addView(k.text("The radio", 13, 18, 400, k.dim));
        radio = k.text("", 17, 24, 400, k.soft);
        w.addView(radio);
        r.addView(w, k.rest(Look.WRAP));
        r.addView(new Look.Pill(k, "Change the code", 0, 48, 15, 20).tap(() -> a.go(MainActivity.CODE)), k.at(Look.WRAP, 48, 0));
        r.setMinimumHeight(k.dp(64));
        radioRow = r;
        l.addView(r, k.at(Look.FULL, Look.WRAP, 0));
        radioLine = k.line();
        l.addView(radioLine, k.at(Look.FULL, 1, 0));
        return MainActivity.scroll(l);
    }

    // ---------- permissions ----------

    private void allow() {
        ArrayList<String> ask = new ArrayList<String>();
        for (String p : MESSAGES) if (!has(a, p)) ask.add(p);
        if (!has(a, PLACE)) {
            ask.add(PLACE);
            ask.add(COARSE);
        }
        if (!has(a, NOTES)) ask.add(NOTES);
        askedAt = SystemClock.elapsedRealtime();
        if (!ask.isEmpty()) a.requestPermissions(ask.toArray(new String[0]), FIRST);
        else always();
    }

    /** Only with "Allow all the time": when the car is switched off, this app is not in front. Android asks for that on a page of its own. */
    private void always() {
        if (!has(a, PLACE) || has(a, ALWAYS)) return;
        a.say("Choose \"Allow all the time\". Then the phone remembers where you parked.");
        a.requestPermissions(new String[]{ALWAYS}, PLACES);
    }

    @Override
    void answered(String[] names, int[] results) {
        if (names.length == 0) return;
        android.content.SharedPreferences.Editor e = a.getSharedPreferences("setup", Context.MODE_PRIVATE).edit();
        boolean first = false;
        for (String n : names) {
            first |= !n.equals(ALWAYS);
            if (n.equals(PLACE)) e.putBoolean("askedPlace", true);
            if (n.equals(NOTES)) e.putBoolean("askedNotes", true);
        }
        e.apply();
        boolean missing = false;
        for (int r : results) missing |= r != PackageManager.PERMISSION_GRANTED;
        // Android did not even ask: it was refused before, and only the phone's settings can change that
        if (first && missing && SystemClock.elapsedRealtime() - askedAt < 400) {
            a.open(new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:" + a.getPackageName())));
            return;
        }
        if (first) always();
    }

    /** What of the two is missing, for the word at the right. */
    private String missing() {
        boolean place = has(a, PLACE) && has(a, ALWAYS), notes = has(a, NOTES);
        return place && notes ? "Allowed" : place ? "No notifications" : notes ? "No location" : "Messages only";
    }

    // ---------- filled ----------

    private static final String READS = "Lets the app read this phone's notifications and pass them to the radio.",
            ACCESS = READS + " Tap Turn on, then the switch, then Allow. If your phone says \"Restricted setting\", tap OK and come back here.";
    /**
     * Android 13 and newer keep this from every app that was installed from a downloaded file, with only an OK under it. The way out is in a
     * menu that is there only after somebody has run into it once. Played on Android 14, 12/29/2026.
     */
    private static final String BLOCKED = "Did your phone say \"Restricted setting\"? That's normal for an app that isn't from the Play Store. Do this:\n\n"
            + "1.  Tap App info below.\n2.  Tap the three dots at the top right, then Allow restricted settings.\n3.  Come back here, tap Turn on, then the switch, then Allow.";
    /** somebody was on that page of Android's already */
    private static final String TRIED = "triedAccess";
    private Look.Pill info;
    private boolean seenInfo;

    @Override
    void shown() {
        since = SystemClock.elapsedRealtime();
        // allowed, and still not running: Android has let go of it
        if (access(a) && Listener.live == null) {
            android.service.notification.NotificationListenerService.requestRebind(new ComponentName(a, Listener.class));
        }
    }

    @Override
    void fill() {
        // it is allowed, but Android does not run it: then nothing gets to the radio, whatever is ticked here
        boolean dead = access(a) && Listener.live == null && SystemClock.elapsedRealtime() - since > STARTS_MS;
        boolean blocked = !access(a) && kept(a, TRIED);
        access.say(dead ? "It is on, but Android does not run it right now. Turn it off and on again." : access(a) ? READS : blocked ? BLOCKED : ACCESS);
        MainActivity.show(info, blocked);
        access.color(dead ? k.amber : k.dim);
        boolean[] done = {code(a), access(a) && !dead, permissions(a), runs(a)};
        String[] word = {"Saved", "On", missing(), "On"};
        boolean all = true;
        for (int i = 0; i < 4; i++) {
            steps[i].set(done[i], all && !done[i], word[i], i == 2 && done[i] && !word[i].equals("Allowed"));
            if (i == 1) {
                // the dark one is the one to tap next: first App info, and after it Turn on
                info.main(all && blocked && !seenInfo);
                steps[1].pill.main(all && !done[1] && !(blocked && !seenInfo));
            }
            all &= done[i];
        }
        lead.say(all ? "All set. There is nothing else to do." : "Four steps. You only do this once.");
        // a wrong code has to be seen before everything else is done
        boolean other = Server.wrong && !Radio.joined();
        MainActivity.show(radioRow, all || other);
        MainActivity.show(radioLine, all || other);
        boolean on = Radio.here() || Radio.old();
        radio.say(other ? "The codes don't match" : on ? "Connected" : "Not connected");
        radio.color(other ? k.amber : on ? k.accent : k.soft);
    }
}
