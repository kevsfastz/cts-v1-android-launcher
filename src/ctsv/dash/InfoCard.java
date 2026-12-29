package ctsv.dash;

import android.graphics.drawable.GradientDrawable;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.List;

/** A few sentences over the page, and what can be done about it. It is as high as its text. */
final class InfoCard extends FrameLayout {
    private static final float IN = 36f;
    private final Runnable closed;

    void close() {
        closed.run();
    }

    /** buttons: a word and what it does, and so on; null = only close. The first one is the one that is lit. */
    InfoCard(final LauncherActivity a, String title, String text, final Runnable closed, boolean large, Object... buttons) {
        this(a, title, text, closed, large, false, buttons);
    }

    /** warns: something is wrong with the car. Then its edge is amber, and its words are as large as those of a warning have to be. */
    InfoCard(final LauncherActivity a, String title, String text, final Runnable closed, boolean large, boolean warns, Object[] buttons) {
        super(a);
        this.closed = closed;
        setBackgroundColor(0xd0000000);
        setClickable(true);
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(0xff0a0b0c);
        bg.setStroke(Math.max(1, Ui.px(warns ? 1.5f : 1f)), warns ? Ui.AMBER : 0x38ffffff);
        bg.setCornerRadius(6f * Ui.s);
        final float W = large ? 700f : 760f, TOP = large ? 82f : 76f, HIGH = large ? 72f : 48f;
        TextView t = Ui.text(a, text, warns ? 24f : large ? 22f : 20f, 300, 104, Ui.TEXT);
        t.setSingleLine(false);
        t.setLineSpacing(0f, large ? 1f : 1.15f);
        t.measure(MeasureSpec.makeMeasureSpec(Ui.px(W - 2 * IN), MeasureSpec.EXACTLY), MeasureSpec.makeMeasureSpec(0, MeasureSpec.UNSPECIFIED));
        float high = t.getMeasuredHeight() / Ui.s, all = TOP + high + 24f + HIGH + 28f, x = (1024f - W) / 2f, y = Math.max(8f, (600f - all) / 2f);
        View card = new View(a);
        card.setBackground(bg);
        addView(card, Ui.at(x, y, W, all));
        addView(Ui.text(a, title, large ? 30f : 27f, 300, 106, Ui.WHITE), Ui.at(x + IN, y + 24f, W - 2 * IN, 42f));
        addView(t, Ui.at(x + IN, y + TOP, W - 2 * IN, high + 4f));
        List<View> none = new ArrayList<View>();
        float at = x + IN;
        for (int i = 0; i + 1 < buttons.length; i += 2) {
            final String word = (String) buttons[i];
            final Runnable what = (Runnable) buttons[i + 1];
            float w = large ? Math.max(150f, 176f + 13f * (word.length() - 9)) : Math.max(130f, 52f + 9.6f * word.length());
            Widgets.Pill p = a.pillIn(this, none, word, at, y + TOP + high + 24f, w, HIGH, new Runnable() {
                @Override
                public void run() {
                    closed.run();
                    if (what != null) what.run();
                }
            });
            if (large) p.big(24f);
            p.set(word, i == 0);
            at += w + (large ? 16f : 14f);
        }
    }
}
