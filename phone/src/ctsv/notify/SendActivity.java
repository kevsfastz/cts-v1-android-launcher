package ctsv.notify;

import android.app.Activity;
import android.content.Intent;
import android.graphics.Insets;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.view.WindowInsets;
import android.widget.FrameLayout;
import android.widget.LinearLayout;

/** "Send to the radio" in the phone's share list: a place from Google Maps goes to the radio's map, now or the next time the car is on. */
public class SendActivity extends Activity {
    private Look k;
    private Place place;
    private FrameLayout stage;
    private View ask, done;
    private Look.Line line;
    private Look.Text note, name, address, doneTitle, doneText;
    private Look.Pill send;
    private View doneCancel;
    private boolean asked;
    private String no = "";
    private final Runnable changed = this::fill;

    @Override
    protected void onCreate(Bundle saved) {
        super.onCreate(saved);
        Body.start(this);
        k = new Look(this);
        MainActivity.edges(this, k);
        Intent i = getIntent();
        CharSequence text = i.getCharSequenceExtra(Intent.EXTRA_TEXT);
        place = Place.of(i.getStringExtra(Intent.EXTRA_SUBJECT), text == null ? null : text.toString());

        FrameLayout root = new FrameLayout(this);
        root.setBackgroundColor(k.page);
        LinearLayout l = k.column();
        LinearLayout bar = k.bar("Send to the radio", R.drawable.i_close, "Close", this::finish);
        bar.setPadding(k.dp(12), 0, k.dp(12), 0);
        l.addView(bar, k.at(Look.FULL, 56, 0));
        stage = new FrameLayout(this);
        l.addView(stage, new LinearLayout.LayoutParams(Look.FULL, 0, 1f));
        root.addView(l);
        ask = place == null ? nothing() : ask();
        done = done();
        done.setVisibility(View.GONE);
        stage.addView(ask);
        stage.addView(done);
        root.setOnApplyWindowInsetsListener((v, in) -> {
            Insets b = in.getInsets(WindowInsets.Type.systemBars() | WindowInsets.Type.displayCutout());
            l.setPadding(b.left, b.top, b.right, b.bottom);
            return WindowInsets.CONSUMED;
        });
        setContentView(root);
        if (saved != null && saved.getInt("done") > 0) done(saved.getInt("done") == 2);
        fill();
    }

    private interface Then {
        void on(Place p);
    }

    /**
     * Asks Google where its own short link leads: the address is in there. Without it the name and the link do as well. Only after
     * Send was tapped: until then nothing of it leaves the phone.
     */
    private void follow(final Place p, final Then then) {
        final android.content.Context c0 = getApplicationContext();
        new Thread(() -> {
            Place found = p;
            try {
                java.net.HttpURLConnection c = (java.net.HttpURLConnection) new java.net.URL(p.link).openConnection();
                c.setInstanceFollowRedirects(false);
                c.setConnectTimeout(4000);
                c.setReadTimeout(4000);
                c.setRequestProperty("User-Agent", "Mozilla/5.0");
                found = p.led(c.getHeaderField("Location"));
                c.disconnect();
            } catch (java.io.IOException | RuntimeException e) {
                android.util.Log.i(Server.TAG, "no address: " + e.getClass().getSimpleName());
            }
            final Place led = found;
            // this page may be closed meanwhile: the radio gets it all the same
            c0.getMainExecutor().execute(() -> {
                place = led;
                name.say(led.name);
                address.say(led.lines());
                MainActivity.show(address, !led.address.isEmpty());
                then.on(led);
            });
        }, "address").start();
    }

    private LinearLayout body() {
        LinearLayout l = k.column();
        l.setPadding(k.dp(24), 0, k.dp(24), 0);
        return l;
    }

    private View nothing() {
        LinearLayout l = body();
        l.addView(k.text("This is not a place.", 30, 38, 300, k.strong), k.at(Look.FULL, Look.WRAP, 28));
        l.addView(k.text("Share a place from Google Maps.", 17, 25, 400, k.soft), k.at(Look.FULL, Look.WRAP, 8));
        return l;
    }

    private View ask() {
        FrameLayout f = new FrameLayout(this);
        LinearLayout l = body();
        l.setPadding(k.dp(24), 0, k.dp(24), k.dp(140));
        l.addView(k.icon(R.drawable.i_pin, 32, k.dim), k.at(32, 32, 28));
        name = k.spaced(k.text(place.name, 30, 38, 300, k.strong), 0.0067f);
        name.setMaxLines(4);
        name.setEllipsize(android.text.TextUtils.TruncateAt.END);
        l.addView(name, k.at(Look.FULL, Look.WRAP, 20));
        address = k.text(place.lines(), 17, 25, 400, k.soft);
        l.addView(address, k.at(Look.FULL, Look.WRAP, 8));
        MainActivity.show(address, !place.address.isEmpty());
        l.addView(k.line(), k.at(Look.FULL, 1, 18));
        if (!place.link.isEmpty()) l.addView(k.text("From Google Maps", 13, 22, 400, k.dim), k.at(Look.FULL, Look.WRAP, 12));
        line = new Look.Line(k);
        l.addView(line, k.at(Look.FULL, 24, 26));
        note = k.text("", 14, 20, 400, k.dim);
        l.addView(note, k.at(Look.FULL, Look.WRAP, 6));
        f.addView(MainActivity.scroll(l), new FrameLayout.LayoutParams(Look.FULL, Look.FULL));

        LinearLayout foot = body();
        foot.setBackgroundColor(k.page);
        send = new Look.Pill(k, "Send", 0, 56, 17, 22).main(true).tap(this::send);
        foot.addView(send, k.at(Look.FULL, 56, 12));
        foot.addView(k.word("Cancel", this::finish), k.at(Look.FULL, 48, 0));
        foot.setPadding(k.dp(24), 0, k.dp(24), k.dp(16));
        f.addView(foot, new FrameLayout.LayoutParams(Look.FULL, Look.WRAP, Gravity.BOTTOM));
        return f;
    }

    private View done() {
        FrameLayout f = new FrameLayout(this);
        LinearLayout l = body();
        l.setGravity(Gravity.CENTER_HORIZONTAL);
        l.addView(k.tick(88, 40), k.at(88, 88, 134));
        doneTitle = k.title("Sent");
        MainActivity.center(doneTitle);
        l.addView(doneTitle, k.at(Look.FULL, Look.WRAP, 26));
        doneText = k.text("", 17, 25, 400, k.soft);
        MainActivity.center(doneText);
        l.addView(doneText, k.at(Look.FULL, Look.WRAP, 10));
        f.addView(l);
        LinearLayout foot = body();
        foot.addView(new Look.Pill(k, "Done", 0, 56, 17, 22).tap(this::finish), k.at(Look.FULL, 56, 0));
        doneCancel = k.word("Don't send it", () -> {
            Radio.hold(null);
            finish();
        });
        foot.addView(doneCancel, k.at(Look.FULL, 48, 0));
        foot.setPadding(k.dp(24), 0, k.dp(24), k.dp(16));
        f.addView(foot, new FrameLayout.LayoutParams(Look.FULL, Look.WRAP, Gravity.BOTTOM));
        return f;
    }

    private void send() {
        no = "";
        if (!Radio.here()) {
            Radio.hold(place);
            if (place.asks()) follow(place, Radio::better);
            done(true);
            return;
        }
        asked = true;
        fill();
        // the address first: the radio's map may not know Google's link
        if (place.asks()) follow(place, this::go);
        else go(place);
    }

    private void go(Place p) {
        Radio.send(p, (how, why) -> {
            if (how.equals(Radio.SENT)) return;
            asked = false;
            if (how.equals(Radio.YES)) done(false);
            else no = why.isEmpty() ? "No answer from the radio" : why;
            fill();
        });
    }

    private void done(boolean later) {
        doneTitle.say(later ? "Saved" : "Sent");
        doneText.say(later ? "It goes to the radio the next time the car is on, for up to 24 hours." : place.name + "\nis on the radio now.");
        doneCancel.setVisibility(later ? View.VISIBLE : View.INVISIBLE);
        ask.setVisibility(View.GONE);
        done.setVisibility(View.VISIBLE);
        done.setAlpha(0f);
        done.animate().alpha(1f).setDuration(150);
    }

    private void fill() {
        if (place == null) return;
        boolean here = Radio.here(), old = Radio.old();
        line.set("");
        note.say(!no.isEmpty() ? no + "." : old ? "Then a place from this phone opens in its map." : here ? "It opens in the map on the radio right away."
                : "The radio gets it the next time the car is on, while this phone is in the car.");
        note.color(no.isEmpty() ? k.dim : k.amber);
        send.word.say(here || old ? "Send" : "Send when the car is on");
        send.can(!asked && !old);
    }

    @Override
    protected void onResume() {
        super.onResume();
        Radio.watch(changed);
        fill();
    }

    @Override
    protected void onPause() {
        Radio.unwatch(changed);
        super.onPause();
    }

    @Override
    protected void onSaveInstanceState(Bundle b) {
        super.onSaveInstanceState(b);
        if (done.getVisibility() == View.VISIBLE) b.putInt("done", doneCancel.getVisibility() == View.VISIBLE ? 2 : 1);
    }
}
