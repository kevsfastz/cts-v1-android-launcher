package ctsv.dash;

import android.os.*;
import android.view.View;
import android.widget.FrameLayout;
import java.util.*;

class LauncherActivity extends android.app.Activity {
    static final class Page {
        final String name;
        final FrameLayout v;
        final List<View> pieces = new ArrayList<View>();
        Page(android.content.Context c, String n) {
            name = n;
            v = new FrameLayout(c);
            v.setVisibility(View.INVISIBLE);
        }
    }
    final Handler h = new Handler(Looper.getMainLooper());
    final android.view.animation.DecelerateInterpolator dec = new android.view.animation.DecelerateInterpolator(2.2f);
    final FrameLayout root = new FrameLayout(this);
    final Backdrop back = new Backdrop(this);
    Page home, perf, vehicle, cur;
    static LauncherActivity now;
    /** the Tech 2 and the tires; "Car controls" with nothing but the fans on it */
    Deck tech2, tires;
    TroublePage trouble;
    /** the question that is up: its title, its text, and what "yes" does */
    String[] asked;
    Runnable yes;

    /** what was said in a card over the page */
    String told = "";

    boolean info(String title, String text, Object... buttons) {
        told = title + ": " + text;
        return true;
    }

    void ask(String title, String text, String word, Runnable what) {
        asked = new String[]{title, text, word};
        yes = what;
    }
    Controls controls;
    boolean stops;

    static final class Controls {
        Page page;
        FanPanel fans;
    }

    interface Say {
        void say(String s);
    }
    /** what waits until the storage may be used; null = it may be used at once */
    Runnable whenAllowed;
    boolean storageAsks;

    void storage(Runnable act, Say said) {
        if (storageAsks) whenAllowed = act;
        else act.run();
    }

    boolean stopOwed() {
        return stops;
    }

    void carShown(boolean is, boolean soft) {
    }

    void settleViews(List<View> l, int first) {
    }

    private Deck deck(Page p) {
        return p == tech2.page ? tech2 : p == tires.page ? tires : p == trouble.page ? trouble.deck : null;
    }

    /** Another app comes to the front, or goes. */
    void front(boolean is) {
        resumed = is;
        if (!is) {
            tech2.left("something else came to the front");
            tires.left("something else came to the front");
            trouble.deck.left("something else came to the front");
        } else if (deck(cur) != null) deck(cur).look();
    }
    boolean resumed = true;
    Dark dark;
    GaugePage mine;

    LauncherActivity() {
        root.root = true;
        root.place(0, 0, Ui.W, Ui.H);
        root.addView(back, Ui.full());
        home = page("Home");
        perf = page("Performance");
        cur = home;
        home.v.setVisibility(View.VISIBLE);
        now = this;
        vehicle = page("Vehicle");
        mine = new GaugePage(this);
        tech2 = new Deck(this, "Tech 2");
        tires = new Deck(this, "Tires");
        trouble = new TroublePage(this);
        controls = new Controls();
        controls.page = page("Car controls");
        controls.fans = new FanPanel(this);
        controls.page.v.addView(controls.fans.v, Ui.full());
    }

    Page page(String n) {
        Page p = new Page(this, n);
        root.addView(p.v, Ui.full());
        return p;
    }

    Widgets.Pill pillIn(android.view.ViewGroup to, List<View> pieces, String text, float x, float y, float w, float h, final Runnable tap) {
        Widgets.Pill p = new Widgets.Pill(this, text);
        p.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                tap.run();
            }
        });
        to.addView(p, Ui.at(x, y, w, h));
        p.at(x, y, w, h);
        pieces.add(p);
        return p;
    }

    void immersive() {
    }

    android.widget.TextView textAt(String t, float size, int wght, int wdth, int color, float x, float baseline, float w) {
        android.widget.TextView v = Ui.text(this, t, size, wght, wdth, color);
        android.graphics.Paint.FontMetrics fm = Ui.paint(size, wght, wdth, color, android.graphics.Paint.Align.LEFT).getFontMetrics();
        v.setLayoutParams(Ui.at(x, baseline + fm.ascent, w, fm.descent - fm.ascent + 4f));
        return v;
    }

    android.widget.TextView title(Page p, String t) {
        android.widget.TextView v = Ui.text(this, t, 24f, 250, 118, 0xfff2f3f4);
        p.v.addView(v, Ui.at(40f, 21f, 600f, 40f));
        p.pieces.add(v);
        return v;
    }

    void go(Page p) {
        if (p == cur) return;
        Page old = cur;
        cur = p;
        if (old == mine.page) mine.left();
        tech2.left("the page was left");
        tires.left("the page was left");
        trouble.deck.left("the page was left");
        old.v.setVisibility(View.INVISIBLE);
        tick();
        p.v.setVisibility(View.VISIBLE);
        if (p == mine.page) mine.shown();
        else if (deck(p) != null) deck(p).look();
    }

    void tick() {
        if (cur == mine.page) mine.feed();
        else mine.keep();
    }

    boolean onBack() {
        if (cur == mine.page) {
            if (!mine.back()) go(mine.from);
            return true;
        }
        if (deck(cur) != null) {
            deck(cur).back();
            return true;
        }
        return false;
    }
}
