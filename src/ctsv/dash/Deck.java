package ctsv.dash;

import android.graphics.Canvas;
import android.view.View;
import android.view.inputmethod.InputMethodManager;
import android.widget.FrameLayout;

import java.util.ArrayList;

/**
 * Pages that open one out of the other: the Tech 2, and the tires. One of the launcher's pages holds all of them. They come and go like
 * every page of the launcher: the old one fades, the new one fades and slides in. Only what ends something is a straight cut, and what
 * a job shows while it runs. The chevron or Back goes one step back. Only the one in front exists on the screen, so forty pages cost
 * nothing while nobody looks. Whatever is in front hears it when it is not any more, and gives back what it has switched on in the car.
 */
final class Deck {
    final LauncherActivity a;
    final LauncherActivity.Page page;
    private final FrameLayout box;
    private final ArrayList<Screen> stack = new ArrayList<Screen>();
    private LauncherActivity.Page from;

    Deck(LauncherActivity a, String name) {
        this.a = a;
        page = a.page(name);
        box = new FrameLayout(a);
        // so that a search box is not the first thing Android gives the keyboard to
        box.setFocusableInTouchMode(true);
        page.v.addView(box, Ui.full());
    }

    /** From another page: the way back leads there, and in here from the last of these to the ones before it. */
    void open(LauncherActivity.Page from, Screen... first) {
        // what it showed when it was here last is over by now, and what goes on without a page still does
        if (front() != null && front().on) {
            front().on = false;
            front().away("another page was opened");
            front().gone();
        }
        box.removeAllViews();
        stack.clear();
        told = "";
        this.from = from;
        for (Screen s : first) put(s);
        // its pieces come in one after the other, as those of every page: go() does that
        uncover(false);
        page.pieces.clear();
        page.pieces.addAll(pieces(front()));
        a.go(page);
    }

    Screen front() {
        return stack.isEmpty() ? null : stack.get(stack.size() - 1);
    }

    /** The one Back leads to, or null. */
    Screen under() {
        return stack.size() < 2 ? null : stack.get(stack.size() - 2);
    }

    private void put(Screen s) {
        s.deck = this;
        s.a = a;
        stack.add(s);
    }

    void push(Screen s) {
        boolean soft = cover("another page was opened", true);
        put(s);
        uncover(soft);
    }

    /** In the place of the one in front: Back does not lead there any more. */
    void swap(Screen s) {
        boolean soft = cover("another page was opened", true);
        stack.remove(stack.size() - 1);
        put(s);
        uncover(soft);
    }

    void back() {
        if (front() != null && front().back()) return;
        if (stack.size() < 2) {
            a.go(from != null ? from : a.home);
            return;
        }
        boolean soft = cover("the page was left", true);
        stack.remove(stack.size() - 1);
        uncover(soft);
    }

    /** Back over all of these at once: what a job was started from is no way back once it is done. */
    void back(Class<?>... kinds) {
        java.util.List<Class<?>> l = java.util.Arrays.asList(kinds);
        boolean soft = cover("the page was left", true);
        while (stack.size() > 1 && l.contains(front().getClass())) stack.remove(stack.size() - 1);
        uncover(soft);
    }

    /** The page in front shows something else, like the question whether he is sure: that comes like a page of its own. */
    void turn(Runnable change) {
        Screen s = front();
        View old = s.v;
        still(old);
        change.run();
        fade(old);
        uncover(true);
    }

    /** What the one in front has switched on ends with it. */
    boolean ends() {
        return front() != null && front().on && front().runs();
    }

    /** soft: it may fade. Returns whether it did: when something ends with it, it is gone at once. */
    private boolean cover(String why, boolean soft) {
        Screen s = front();
        if (s == null || !s.on) return soft;
        soft &= !s.runs();
        View old = s.v;
        // as it looks now: what happens to it from here on is not seen any more
        if (soft) still(old);
        s.on = false;
        s.left(why);
        s.gone();
        keyboard(null);
        if (soft) fade(old);
        else box.removeAllViews();
        return soft;
    }

    private static void still(View v) {
        v.setLayerType(View.LAYER_TYPE_HARDWARE, null);
        if (v.isAttachedToWindow()) v.buildLayer();
        ((Leaf) v).old = true;
    }

    private void fade(final View old) {
        old.animate().alpha(0f).scaleX(1.04f).scaleY(1.04f).setStartDelay(0).setDuration(Ui.d(200)).withEndAction(new Runnable() {
            @Override
            public void run() {
                box.removeView(old);
            }
        });
    }

    private void uncover(boolean soft) {
        Screen s = front();
        s.v = new Leaf(s);
        s.body = new Body(s);
        s.v.addView(s.body, Ui.at(0f, 0f, 1024f, Widgets.Dock.TOP));
        s.on = true;
        s.build();
        box.addView(s.v, Ui.full());
        look();
        if (soft) a.settleViews(pieces(s), 120);
    }

    private static ArrayList<View> pieces(Screen s) {
        ArrayList<View> l = new ArrayList<View>();
        for (int i = 0; i < s.v.getChildCount(); i++) l.add(s.v.getChildAt(i));
        return l;
    }

    private static final float FINGER = 72f, STOPS = 92f;
    private static final long WORK_MS = 50L;

    /** All of one page. While it fades away it can't be touched any more, and when it has just come not yet, see Taps. */
    private static final class Leaf extends TapBox {
        private final Screen s;
        private boolean old;

        Leaf(Screen s) {
            super(s.a);
            this.s = s;
        }

        /** how far this touch is moved, so that the button gets it that it was meant for */
        private float dx, dy;

        @Override
        public boolean dispatchTouchEvent(android.view.MotionEvent e) {
            if (old) return false;
            if (e.getActionMasked() == android.view.MotionEvent.ACTION_DOWN) aim(e.getX(), e.getY());
            if (dx == 0f && dy == 0f) return super.dispatchTouchEvent(e);
            android.view.MotionEvent m = android.view.MotionEvent.obtain(e);
            m.offsetLocation(dx, dy);
            boolean takes = super.dispatchTouchEvent(m);
            m.recycle();
            return takes;
        }

        /**
         * In a car a finger needs 15 mm, and 20 for what stops something: more than a button looks good with. Right beside one it means that
         * one too, as long as nothing else can be touched there.
         */
        private void aim(float x, float y) {
            dx = dy = 0f;
            View best = null;
            float least = Float.MAX_VALUE;
            for (int i = 0; i < getChildCount(); i++) {
                View v = getChildAt(i);
                if (v.getVisibility() != VISIBLE) continue;
                boolean in = x >= v.getLeft() && x < v.getRight() && y >= v.getTop() && y < v.getBottom();
                if (in && (v instanceof Sheet.Roll || !(v instanceof Sheet) || ((Sheet) v).takes(x - v.getLeft(), y - v.getTop()))) return;
                if (!v.isEnabled() || !(v instanceof Widgets.Pill || v instanceof SearchBox)) continue;
                float need = Ui.s * (v instanceof Widgets.Pill && ((Widgets.Pill) v).text.startsWith("Stop") ? STOPS : FINGER);
                float outX = Math.max(0f, Math.max(v.getLeft() - x, x - v.getRight() + 1)), outY = Math.max(0f, Math.max(v.getTop() - y, y - v.getBottom() + 1));
                if (outX > Math.max(0f, (need - v.getWidth()) / 2f) || outY > Math.max(0f, (need - v.getHeight()) / 2f)) continue;
                if (outX + outY >= least) continue;
                least = outX + outY;
                best = v;
            }
            if (best == null) return;
            dx = Math.max(best.getLeft() + 1f, Math.min(best.getRight() - 2f, x)) - x;
            dy = Math.max(best.getTop() + 1f, Math.min(best.getBottom() - 2f, y)) - y;
        }

        @Override
        String word(Widgets.Pill p) {
            return p.text + s.about(p);
        }
    }

    /** Another page or another app came to the front. The page itself stays as it is, for the way back. */
    void left(String why) {
        told = "";
        a.h.removeCallbacks(look);
        if (front() == null || !front().on) return;
        front().away(why);
        front().gone();
        keyboard(null);
    }

    void look() {
        look.run();
    }

    private String told = "";

    private final Runnable look = new Runnable() {
        @Override
        public void run() {
            a.h.removeCallbacks(this);
            Screen s = front();
            if (s == null || !s.on) return;
            if (a.cur == page && a.resumed && a.dark != null && a.dark.up() && !s.unseen()) {
                // the display is off: nobody looks, so the car is not asked
                s.gone();
                a.h.postDelayed(this, 500L);
                return;
            }
            if (a.cur == page && a.resumed) {
                if (a.stopOwed()) s.calm("the car has a warning");
                else if (HeadUnit.reversing() && !Trial.reverses()) s.calm("the car is in reverse");
            }
            boolean works = s.works();
            long next = works ? Math.min(WORK_MS, s.look()) : s.look();
            // for the log, should it end here: the page alone could be any of forty
            if (a.cur == page && !s.title.equals(told)) LastRun.page(page.name + ((told = s.title).equals(page.name) ? "" : ", " + told));
            s.body.show(Car.demoNow() + s.title + '\n' + s.sub + '\n' + s.note + '\n' + s.noteRight + '\n' + s.now() + (works ? "\n" + android.os.SystemClock.elapsedRealtime() / WORK_MS : ""));
            // built for the page that comes up in a moment, or behind another app: go() and onResume() begin it again
            if (a.cur != page || !a.resumed) return;
            ((Leaf) s.v).stands();
            a.h.postDelayed(this, next);
        }
    };

    /** The radio's keyboard for this one, null = away with it. */
    void keyboard(View v) {
        InputMethodManager m = (InputMethodManager) a.getSystemService(android.content.Context.INPUT_METHOD_SERVICE);
        if (v != null) m.showSoftInput(v, 0);
        else {
            m.hideSoftInputFromWindow(box.getWindowToken(), 0);
            box.requestFocus();
        }
    }

    /** One of them. */
    abstract static class Screen {
        Deck deck;
        LauncherActivity a;
        FrameLayout v;
        Sheet body;
        /** it is the one on the screen */
        boolean on;
        String title = "", sub = "", note = "";
        /** where the message line ends; and the page that has no chevron because it is the first one */
        float noteRight = 984f;
        boolean first;
        /** what it shows begins right under the title: there is no line between them */
        boolean tight;
        /** the line under the title is a warning */
        int subColor = Ink.LINE;

        /** Puts its buttons and lists on v. Every time it comes to the front. */
        void build() {
        }

        /** What a button with the same word is about now: "next wheel" is another button at each wheel. */
        String about(Widgets.Pill p) {
            return "";
        }

        /** What stands on it besides the title. */
        void draw(Canvas c) {
        }

        void tapped(int id) {
        }

        /** Looks at what is new, and says in how many ms again. */
        long look() {
            return 250L;
        }

        /** What draw() is made of, as one text. */
        String now() {
            return "";
        }

        /** It is not in front any more: what it has switched on in the car is given back. */
        void left(String why) {
        }

        /** The launcher is somewhere else now, or behind another app. That may also have been the radio itself, when the key went off. */
        void away(String why) {
            left(why);
        }

        /** It is still there, but the driver has something more important in front of him now. */
        void calm(String why) {
            left(why);
        }

        /** Something of it is on in the car now, or a job of it goes on: leaving it ends that. */
        boolean runs() {
            return false;
        }

        /** It goes on while the display is off. */
        boolean unseen() {
            return runs();
        }

        /** The car is asked for something that takes longer than two seconds: that has to be seen. */
        boolean works() {
            return false;
        }

        /** It is off the screen: nothing is asked for it any more. */
        void gone() {
        }

        /** True: it went one step back in itself. */
        boolean back() {
            return false;
        }

        final Widgets.Pill pill(String text, float x, float y, float w, float h, float size, Runnable action) {
            Widgets.Pill p = a.pillIn(v, new ArrayList<View>(), text, x, y, w, h, action);
            p.big(size);
            return p;
        }

        /** Cannot be tapped now, and looks like it. Not by its alpha: that belongs to whoever lets the pages fade. */
        static void able(Widgets.Pill p, boolean can) {
            if (p.isEnabled() == can) return;
            p.setEnabled(can);
            p.pale(!can);
        }

        static void shown(View v, boolean is) {
            int want = is ? View.VISIBLE : View.INVISIBLE;
            if (v.getVisibility() != want) v.setVisibility(want);
        }

        static void word(Widgets.Pill p, String text, boolean on) {
            if (!p.text.equals(text) || p.on != on) p.set(text, on);
        }
    }

    private static final int BACK = Integer.MIN_VALUE + 1;
    private static final String DEMO = "Demo data";

    private final class Body extends Sheet {
        private final Screen s;

        Body(Screen s) {
            super(a);
            this.s = s;
        }

        @Override
        void draw(Canvas c, float top, float bottom) {
            float x = s.first ? 40f : 66f, w = Ink.wide(s.title, 24f, 250, 118);
            if (!s.first) {
                boolean down = spot(0f, 0f, x + w + 24f, 76f, BACK);
                Ink.line(c, 2f, down ? 0x99f2f3f4 : 0xfff2f3f4, 51f, 30.5f, 42f, 40f, 51f, 49.5f);
            }
            Ink.left(c, s.title, x, 48.3f, 24f, 250, 118, 0xfff2f3f4);
            // nobody takes what is made up for his own car; on the page with the search box there is no line under the title
            boolean demo = Car.demoNow();
            // beside the title where there is no line under it, or no room in it
            boolean side = s.first || s.tight || Ink.wide(DEMO + ". " + s.sub, 18f, 300, 106) > 944f;
            if (demo && side) {
                String made = DEMO.toUpperCase(java.util.Locale.US);
                Ink.caps(c, made, x + w + 16f, 48f, 18f, Ink.LINE);
                w += 16f + Ink.capsWide(made, 18f);
            }
            String sub = !demo || side ? s.sub : s.sub.isEmpty() ? DEMO : DEMO + ". " + s.sub;
            if (!sub.isEmpty()) Ink.fit(c, sub, 40f, 86f, 21f, 18f, 300, 106, s.subColor, 944f);
            if (!s.note.isEmpty()) {
                float size = Ink.fits(s.note, 21f, 18f, 300, 106, s.noteRight - x - w - 24f);
                Ink.right(c, Ink.cut(s.note, size, 300, 106, s.noteRight - x - w - 24f), s.noteRight, 48.3f, size, 300, 106, Ink.LINE);
            }
            s.draw(c);
            if (!s.works()) return;
            // nobody knows how long it takes, so it only goes from side to side
            float at = android.os.SystemClock.elapsedRealtime() % 1600L / 800f;
            Ink.box(c, 40f, 80f, 944f, 3f, Ink.TRACK);
            Ink.box(c, 40f + 744f * (at > 1f ? 2f - at : at), 80f, 200f, 3f, Theme.cur.acc);
        }

        @Override
        void tapped(int id) {
            if (id == BACK) back();
            else s.tapped(id);
        }
    }
}
