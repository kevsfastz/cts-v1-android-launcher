package ctsv.dash;

import android.graphics.drawable.GradientDrawable;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.List;

/** "Spotify stopped in the background": once for each app, when the radio's helper can't set it right by itself, or the memory was gone. */
final class MusicCard extends FrameLayout {
    private final Runnable closed;

    MusicCard(final LauncherActivity a, final String pkg, String name, Runnable onClosed) {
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
        // the switch for the battery does not help against too little memory
        int why = MusicStays.why(Prefs.of(a), pkg);
        boolean battery = why != MusicStays.MEMORY;
        float more = why == MusicStays.BOTH ? 34f : battery ? 0f : -68f, y = 116f - more / 2f, b = y + 280f + more;
        addView(card, Ui.at(162f, y, 700f, 352f + more));
        addView(Ui.text(a, name + " stopped in the background", 26f, 300, 106, Ui.WHITE), Ui.at(198f, y + 24f, 628f, 40f));
        TextView t = Ui.text(a, MusicStays.words(Prefs.of(a), pkg, name), 18f, 300, 104, Ui.TEXT);
        t.setSingleLine(false);
        t.setLineSpacing(0f, 1.2f);
        addView(t, Ui.at(198f, y + 72f, 628f, 190f + more));
        List<View> none = new ArrayList<View>();
        if (battery) a.pillIn(this, none, "Open Android's page", 198f, b, 240f, 48f, new Runnable() {
            @Override
            public void run() {
                close();
                MusicGuard.openSettings(a, pkg);
            }
        }).set("Open Android's page", true);
        a.pillIn(this, none, "Close", battery ? 452f : 198f, b, 110f, 48f, new Runnable() {
            @Override
            public void run() {
                close();
            }
        }).set("Close", !battery);
        a.pillIn(this, none, "Don't show this again", battery ? 576f : 322f, b, 250f, 48f, new Runnable() {
            @Override
            public void run() {
                MusicStays.quiet(Prefs.of(a));
                close();
            }
        });
    }

    void close() {
        closed.run();
    }
}
