package ctsv.dash;

import android.graphics.Canvas;
import android.graphics.Paint;
import android.text.SpannableStringBuilder;
import android.text.Spanned;
import android.text.style.ForegroundColorSpan;
import android.view.Gravity;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.List;

/**
 * "Get the phone app": a QR code the phone's camera reads. It leads to the app of the same version as this launcher, on the project's GitHub
 * page. Beside it stands every warning the phone
 * comes up with, what to tap there, and the code the app asks for.
 */
final class PhoneApp extends FrameLayout {
    private final LauncherActivity a;
    private final Runnable closed;
    private final TextView good;

    /** What the phone says, in its own words, and under it what to tap. Played from the first to the last screen on Android 14 with Chrome, 12/29/2026. */
    private static final String[][] STEPS = {{"Point your phone's camera at the code", "Tap the link"},
            {"\"File might be harmful\"", "Tap Download anyway, then Open"},
            {"\"Your phone isn't allowed to install unknown apps\"", "Tap Settings, turn on Allow from this source"},
            {"\"Do you want to install this app?\"", "Tap Install, then Open"},
            {"In the app", "Tap Set up and type in your code"}};
    private static final String STUCK = "*Open is gone?* In Chrome tap the three dots, then Downloads.\n"
            + "*Play Protect stops it?* Tap More details, then Install anyway or Install without scanning.\n"
            + "*Samsung blocks it?* Settings, Security and privacy, turn off Auto Blocker. Turn it back on after.";

    private static CharSequence marked(String s) {
        SpannableStringBuilder b = new SpannableStringBuilder();
        String[] parts = s.split("\\*");
        for (int i = 0; i < parts.length; i++) {
            int from = b.length();
            b.append(parts[i]);
            if (i % 2 == 1) b.setSpan(new ForegroundColorSpan(Ui.WHITE), from, b.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        }
        return b;
    }

    private TextView add(CharSequence s, float size, float x, float y, float w, float h, int color) {
        TextView t = Ui.text(a, "", size, 300, 104, color);
        t.setText(s);
        t.setSingleLine(false);
        addView(t, Ui.at(x, y, w, h));
        return t;
    }

    /** Where the app is; "" when this build does not know a page. */
    static String link(String version) {
        return Config.REPO.isEmpty() ? "" : "https://github.com/" + Config.REPO + "/releases/download/v" + version + "/ctsv-notify-" + version + ".apk";
    }

    void close() {
        closed.run();
    }

    PhoneApp(final LauncherActivity a, String version, Runnable closed) {
        super(a);
        this.a = a;
        this.closed = closed;
        setBackgroundColor(0xff000000);
        setClickable(true);
        addView(Ui.text(a, "Get the phone app", 24f, 250, 118, 0xfff2f3f4), Ui.at(40f, 21f, 600f, 40f));
        add("Your phone will warn you a few times. That's normal.", 20f, 40f, 76f, 564f, 34f, Ui.WHITE);
        float y = 122f;
        for (int i = 0; i < STEPS.length; i++) {
            addView(Ui.text(a, String.valueOf(i + 1), 34f, 250, 118, Ui.WHITE), Ui.at(40f, y + 5f, 36f, 46f));
            add(STEPS[i][0], 16f, 84f, y, 520f, 26f, 0xff9da0a4);
            add(STEPS[i][1], 22f, 84f, y + 23f, 520f, 36f, Ui.WHITE);
            y += 63f;
        }
        good = add("", 16f, 40f, 446f, 564f, 136f, 0xff9da0a4);
        addView(new Code(link(version)), Ui.at(628f, 78f, 356f, 356f));
        TextView[] under = {add("Your code for step 5", 16f, 628f, 440f, 356f, 26f, 0xff9da0a4), add(Wire.shown(PhoneLink.code(a)), 35f, 628f, 464f, 356f, 52f, Ui.WHITE),
                add("Android 14 or newer, not for the iPhone.\nSame Wi-Fi as the radio, or your hotspot.", 16f, 628f, 526f, 356f, 56f, 0xff9da0a4)};
        for (TextView t : under) t.setGravity(Gravity.CENTER_HORIZONTAL);
        List<View> none = new ArrayList<View>();
        a.headButton(this, none, "Done", 984f, 134f, new Runnable() {
            @Override
            public void run() {
                close();
            }
        });
        look.run();
    }

    /** As soon as the phone is there, that stands here. */
    private final Runnable look = new Runnable() {
        @Override
        public void run() {
            boolean there = PhoneLink.connected();
            CharSequence s = there ? "Your phone is connected. That's it." : marked(STUCK);
            if (!s.toString().contentEquals(good.getText())) {
                good.setText(s);
                good.setTextColor(there ? Ui.WHITE : 0xff9da0a4);
            }
            removeCallbacks(this);
            postDelayed(this, 1000L);
        }
    };

    @Override
    protected void onDetachedFromWindow() {
        super.onDetachedFromWindow();
        removeCallbacks(look);
    }

    /** Dark squares on white, with the white edge a camera needs, each a whole number of points of the glass. */
    private final class Code extends View {
        private final boolean[][] dark;
        private final Paint white = new Paint(), black = new Paint();

        Code(String link) {
            super(a);
            dark = link.isEmpty() ? null : Qr.of(link);
            white.setColor(0xffffffff);
            black.setColor(0xff000000);
            setContentDescription("QR code for the phone app");
        }

        @Override
        protected void onDraw(Canvas c) {
            if (dark == null) return;
            int all = dark.length + 8, one = Math.min(getWidth(), getHeight()) / all, x0 = (getWidth() - one * all) / 2, y0 = (getHeight() - one * all) / 2;
            c.drawRect(x0, y0, x0 + one * all, y0 + one * all, white);
            for (int y = 0; y < dark.length; y++) for (int x = 0; x < dark.length; x++) if (dark[y][x]) {
                int l = x0 + (x + 4) * one, t = y0 + (y + 4) * one;
                c.drawRect(l, t, l + one, t + one, black);
            }
        }
    }
}
