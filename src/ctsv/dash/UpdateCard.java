package ctsv.dash;

import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.text.SpannableStringBuilder;
import android.text.Spanned;
import android.text.style.ForegroundColorSpan;
import android.text.style.RelativeSizeSpan;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.List;

/** "Version 2.2.0 is out": everything that is new since the version on this radio, and the driver's choice. */
final class UpdateCard extends FrameLayout implements Update.Host {
    private final LauncherActivity a;
    private final Runnable closed;
    private final TextView words;
    private final Widgets.Pill update, later, skip;
    /** what the driver sees is what he gets, also when something newer is found meanwhile */
    private final List<News.Part> parts = Update.news;

    UpdateCard(LauncherActivity act, Runnable onClosed) {
        super(act);
        a = act;
        closed = onClosed;
        setBackgroundColor(0xd0000000);
        setClickable(true);
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(0xff0a0b0c);
        bg.setStroke(Math.max(1, Ui.px(1f)), 0x38ffffff);
        bg.setCornerRadius(6f * Ui.s);
        View card = new View(a);
        card.setBackground(bg);
        addView(card, Ui.at(162f, 40f, 700f, 510f));
        addView(Ui.text(a, "Version " + parts.get(0).version + " is out", 26f, 300, 106, Ui.WHITE), Ui.at(198f, 62f, 620f, 40f));
        addView(Ui.text(a, "You have " + Update.have(a) + ". This is new since then:", 15f, 300, 104, Ui.DIM), Ui.at(198f, 104f, 620f, 24f));

        TextView news = Ui.text(a, "", 17f, 300, 104, Ui.TEXT);
        news.setSingleLine(false);
        news.setLineSpacing(0f, 1.25f);
        news.setText(text(parts));
        ScrollView box = new ScrollView(a);
        box.setScrollbarFadingEnabled(false);
        box.addView(news, new ScrollView.LayoutParams(ScrollView.LayoutParams.MATCH_PARENT, ScrollView.LayoutParams.WRAP_CONTENT));
        addView(box, Ui.at(198f, 142f, 630f, 296f));

        words = Ui.text(a, "Your settings stay as they are.", 15f, 300, 104, Ui.DIM);
        addView(words, Ui.at(198f, 446f, 630f, 24f));
        List<View> none = new ArrayList<View>();
        update = a.pillIn(this, none, "Update", 198f, 480f, 190f, 48f, new Runnable() {
            @Override
            public void run() {
                start();
            }
        });
        update.set("Update", true);
        later = a.pillIn(this, none, "Later", 404f, 480f, 150f, 48f, new Runnable() {
            @Override
            public void run() {
                Update.later(a);
                closed.run();
            }
        });
        skip = a.pillIn(this, none, "Skip this version", 570f, 480f, 220f, 48f, new Runnable() {
            @Override
            public void run() {
                Update.skip(a, parts.get(0).version);
                closed.run();
            }
        });
    }

    void close() {
        closed.run();
    }

    private static CharSequence text(List<News.Part> parts) {
        SpannableStringBuilder b = new SpannableStringBuilder();
        for (News.Part p : parts) {
            if (parts.size() > 1) {
                int from = b.length();
                b.append(b.length() == 0 ? "" : "\n").append(p.version).append('\n');
                b.setSpan(new ForegroundColorSpan(Color.WHITE), from, b.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
                b.setSpan(new RelativeSizeSpan(1.1f), from, b.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
            }
            for (String l : p.lines) b.append(l).append('\n');
        }
        return b;
    }

    private void start() {
        if (Update.installing) return;
        if (Car.moving()) {
            words.setText("Only while the car is parked.");
            return;
        }
        buttons(false);
        at("Downloading", 0);
        Update.install(a.getApplicationContext(), parts.get(0).version, this);
    }

    private void buttons(boolean shown) {
        for (View v : new View[]{update, later, skip}) v.setVisibility(shown ? VISIBLE : INVISIBLE);
    }

    @Override
    public void at(String w, int percent) {
        words.setTextColor(Ui.TEXT);
        words.setText(percent < 0 ? w : w + " " + percent + " %");
    }

    @Override
    public void failed(String w) {
        words.setTextColor(0xffffa800);
        words.setText(w);
        buttons(true);
    }
}
