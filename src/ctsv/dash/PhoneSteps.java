package ctsv.dash;

import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.drawable.GradientDrawable;
import android.provider.Settings;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.List;

/**
 * How a phone gets connected for CarPlay or Android Auto the first time. The radio's own app only says "connect with USB or Bluetooth", and a
 * phone that was paired before the app was used never asks for it: it has to be paired once more (seen on 12/29/2026: connected for 23 seconds
 * without a word, and five seconds after pairing anew it asked). It comes when the button is tapped, until a phone has been connected once.
 */
final class PhoneSteps extends FrameLayout {
    /** the settings: a phone was connected on this radio, and "Don't show again" */
    static final String ONCE = PhoneThere.ONCE, QUIET = "_phoneStepsQuiet";
    private final Runnable closed;

    static boolean owed(SharedPreferences sp) {
        return !sp.getBoolean(ONCE, false) && !sp.getBoolean(QUIET, false);
    }

    /** The name stands in his phone's list. pin: what this radio asks for, "" = not known. */
    static String[] steps(String name, String pin) {
        String n = name.isEmpty() ? "this radio" : name;
        return new String[]{"On your phone, open Bluetooth.", "Is " + n + " already in the list? Forget it first.",
                "Tap " + n + " to pair it." + (pin.isEmpty() ? "" : " PIN: " + pin), "Say yes to everything your phone asks.", "Wait a minute. It comes up by itself."};
    }

    /** What other phones see. */
    static String name(Context c) {
        String s = Settings.Secure.getString(c.getContentResolver(), "bluetooth_name");
        return s == null ? "" : s.trim();
    }

    PhoneSteps(final LauncherActivity a, final Runnable open, Runnable onClosed) {
        super(a);
        closed = onClosed;
        setBackgroundColor(0xd0000000);
        setClickable(true);
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(0xff0a0b0c);
        bg.setStroke(Math.max(1, Ui.px(1f)), 0x38ffffff);
        bg.setCornerRadius(6f * Ui.s);
        View card = new View(a);
        card.setBackground(bg);
        final float x = 122f, y = 14f, w = 780f, in = 36f;
        addView(card, Ui.at(x, y, w, 572f));
        addView(Ui.text(a, "Connect your phone", 30f, 300, 106, Ui.WHITE), Ui.at(x + in, y + 22f, w - 2f * in, 44f));
        String[] s = steps(name(a), RadioKind.same(a) ? "0000" : "");
        for (int i = 0; i < s.length; i++) {
            float top = y + 82f + 56f * i;
            addView(Ui.text(a, String.valueOf(i + 1), 34f, 250, 118, Ui.WHITE), Ui.at(x + in, top, 40f, 48f));
            addView(Ui.text(a, s[i], 25f, 300, 104, Ui.TEXT), Ui.at(x + in + 48f, top + 6f, w - 2f * in - 48f, 40f));
        }
        TextView t = Ui.text(a, "Or plug your phone into the radio's USB.\nWithout a wire the radio's own internet is off while it's connected.", 20f, 300, 104, 0xffb4bac1);
        t.setSingleLine(false);
        addView(t, Ui.at(x + in, y + 376f, w - 2f * in, 66f));
        List<View> none = new ArrayList<View>();
        Widgets.Pill p = a.pillIn(this, none, "Open it", x + in, y + 466f, 200f, 76f, new Runnable() {
            @Override
            public void run() {
                close();
                open.run();
            }
        });
        p.big(24f);
        p.set("Open it", true);
        a.pillIn(this, none, "Don't show again", x + in + 216f, y + 466f, 264f, 76f, new Runnable() {
            @Override
            public void run() {
                Prefs.of(a).edit().putBoolean(QUIET, true).apply();
                close();
                open.run();
            }
        }).big(24f);
    }

    void close() {
        closed.run();
    }
}
