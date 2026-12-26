package ctsv.notify;

import android.graphics.Color;
import android.view.Gravity;
import android.view.View;
import android.view.WindowManager;
import android.widget.FrameLayout;
import android.widget.LinearLayout;

/** The light show: one large button that can be hit without looking. The radio plays it and ends it by itself. */
final class LightsPage extends MainActivity.Page {
    private Look.Line line;
    private Look.Text say, note, go;
    private CarView car;
    /** Start is on its way, which can take a few seconds; Stop was tapped meanwhile; why the last request came to nothing */
    private boolean starts, stopped;
    private String no = "";

    LightsPage(MainActivity a) {
        super(a);
    }

    @Override
    View make() {
        FrameLayout f = new FrameLayout(a);
        LinearLayout l = k.column();
        LinearLayout bar = k.bar("Light show", R.drawable.i_back, "Back", a::back);
        bar.setPadding(k.dp(12), 0, k.dp(12), 0);
        l.addView(bar, k.at(Look.FULL, 56, 0));
        car = new CarView(k);
        l.addView(car, k.at(Look.FULL, Look.WRAP, 8));
        LinearLayout in = k.column();
        in.setPadding(k.dp(24), 0, k.dp(24), 0);
        line = new Look.Line(k);
        in.addView(line, k.at(Look.FULL, 24, 14));
        say = k.text("", 20, 28, 400, k.text);
        in.addView(say, k.at(Look.FULL, Look.WRAP, 18));
        note = k.text("", 14, 20, 400, k.dim);
        in.addView(note, k.at(Look.FULL, Look.WRAP, 6));
        l.addView(in);
        go = k.spaced(k.text("Start", 44, 60, 300, k.strong), 0.0136f);
        go.setGravity(Gravity.CENTER);
        go.setClickable(true);
        go.setOnClickListener(v -> tap());
        l.addView(new android.widget.Space(a), new LinearLayout.LayoutParams(1, 0, 1f));
        LinearLayout.LayoutParams p = k.at(232, 232, 16);
        p.gravity = Gravity.CENTER_HORIZONTAL;
        p.bottomMargin = k.dp(44);
        l.addView(go, p);
        f.addView(MainActivity.scroll(l), new FrameLayout.LayoutParams(Look.FULL, Look.FULL));
        return f;
    }

    private void tap() {
        final boolean stop = Radio.showing() >= 0 || starts;
        go.performHapticFeedback(android.view.HapticFeedbackConstants.CONFIRM);
        no = "";
        stopped = stop;
        if (!stop) starts = true;
        Radio.ask(stop ? Radio.END : Radio.SHOW, null, (how, why) -> {
            if (how.equals(Radio.SENT)) return;
            if (!stop) starts = false;
            // "stopped before it began" is no news for whoever has stopped it
            if (!how.equals(Radio.YES) && (stop || !stopped)) no = why.isEmpty() ? "No answer from the radio" : why;
            fill();
        });
        fill();
    }

    @Override
    void shown() {
        no = "";
        front = true;
        fill();
    }

    @Override
    void left() {
        front = false;
        stayOn(false);
    }

    private boolean front, stays;

    /** The screen stays on for as long as the lights play and Stop is on it, and not a moment longer. */
    private void stayOn(boolean yes) {
        if (stays == yes) return;
        stays = yes;
        if (yes) a.getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        else a.getWindow().clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
    }

    private static String sentence(String s) {
        return s.endsWith(".") ? s : s + ".";
    }

    private Boolean lit;

    @Override
    void fill() {
        car.set("headlamps", true);
        long s = Radio.showing();
        boolean on = s >= 0;
        stayOn(on && front);
        String not = Radio.old() ? "The radio needs the new version" : Radio.not("show"), over = Radio.showOver();
        if (on) line.set(true, "Running", Words.minutes(s));
        else line.set(Words.how(Radio.now(), Radio.not("lock")));
        say.say(on ? "The lights are playing along." : starts ? stopped ? "Stopping..." : "Starting..." : not != null ? sentence(not)
                : !no.isEmpty() ? sentence(no) : !over.isEmpty() ? "Stopped: " + sentence(over) : "Play a song on the radio, then tap Start.");
        note.say(on ? Body.mayTellShow(a) ? "Stop is also in this phone's notifications, so you can film with the camera open."
                : "Stop is only here and on the radio: this app may not show notifications."
                : "The car's lights play along. It stops by itself when the car moves.");
        // Stop is there from the moment Start was tapped
        go.say(on || starts ? "Stop" : "Start");
        go.setEnabled(on || starts || not == null);
        go.setAlpha(go.isEnabled() ? 1f : 0.35f);
        if (lit != null && lit == on) return;
        lit = on;
        go.setBackground(on ? k.shape(k.live, k.accent, 1.5f, 116) : k.shape(k.fill, k.edge, 1.5f, 116));
        go.setTextColor(k.strong == Color.WHITE ? Color.WHITE : k.strong);
    }
}
