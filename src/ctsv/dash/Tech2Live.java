package ctsv.dash;

import android.graphics.Canvas;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Everything one computer measures, by topics. Only the readings that can be seen are asked for. Up to four can be picked, also from
 * several computers, and are watched as graphs on the next page. What is picked is kept.
 */
final class Tech2Live extends Deck.Screen {
    static final String MOST = "Four at most. Let one go first.";
    /** lower than a finger needs (Spots.FINGER), on purpose: seven values at once matter more here (12/28/2026) */
    private static final float TOP = 96f, ROW = 56f, GROUP = 58f;
    private static final int EVERY_MS = 1000;
    private static final float MOST_WIDE = 330f;
    private static final long NOTE_MS = 4000L;

    private final String computer;
    /** the one that was looked for: it stands on top */
    private Book.Value first;
    private final Reads reads = new Reads();
    private Book book;
    private List<Book.Value> all = new ArrayList<Book.Value>(), shown = new ArrayList<Book.Value>(), picked = new ArrayList<Book.Value>();
    private final List<String> groups = new ArrayList<String>();
    private final List<Integer> many = new ArrayList<Integer>();
    private int group = 1;
    /** where both lists stood when another page was opened */
    private float at, topicsAt;
    private String words = "";
    private long noteAt;
    private Values values;
    private Groups topics;
    private Widgets.Pill watch;

    Tech2Live(String computer, Book.Value first) {
        this.computer = computer;
        this.first = first;
    }

    @Override
    void build() {
        topics = new Groups();
        values = new Values();
        v.addView(topics, Ui.at(40f, TOP, 222f, 416f));
        v.addView(values, Ui.at(284f, TOP, 726f, 416f));
        SearchBox search = new SearchBox(deck, 300f, "Search", new SearchBox.Host() {
            @Override
            public void typed(String w, boolean use) {
                if (w.equals(words)) return;
                words = w;
                fill();
            }
        });
        v.addView(search, Ui.at(520f, 21f - SearchBox.ROUND, 300f, Spots.FINGER));
        watch = pill("Watch", 836f, 21f, 148f, 46f, 18f, new Runnable() {
            @Override
            public void run() {
                if (!picked.isEmpty()) deck.push(new Tech2Watch(picked));
            }
        });
        noteRight = 984f;
        book = null;
        if (!words.isEmpty()) search.set(words);
        title = Tech2Computer.word(computer) + " live data";
    }

    private void load(Book b) {
        book = b;
        all = Tech2.values(b, computer);
        picked = Reads.picked(b, Prefs.of(a).getString(Reads.PICKED, ""));
        groups.clear();
        groups.add("Watching");
        groups.add("All");
        for (String g : b.groups()) for (Book.Value v : all) if (g.equals(v.group)) {
            groups.add(g);
            break;
        }
        many.clear();
        for (int i = 0; i < groups.size(); i++) many.add(in(i, "").size());
        fill();
        final int at = first == null ? 0 : shown.indexOf(first);
        if (at > 0) this.at = at * ROW;
        first = null;
        // once they know how high they are
        final Values list = values;
        final Groups left = topics;
        list.post(new Runnable() {
            @Override
            public void run() {
                list.to(Tech2Live.this.at);
                left.to(topicsAt);
            }
        });
    }

    private void fill() {
        if (book == null) return;
        // how many there are in each does not change with the words
        many.set(0, picked.size());
        if (group >= groups.size()) group = 1;
        shown = in(group, words);
        values.settle();
        values.invalidate();
        topics.invalidate();
        shown(watch, true);
        word(watch, picked.isEmpty() ? "Watch" : "Watch " + picked.size(), !picked.isEmpty());
        able(watch, !picked.isEmpty());
        deck.look();
    }

    private List<Book.Value> in(int g, String words) {
        List<Book.Value> l = new ArrayList<Book.Value>();
        String[] w = words.toLowerCase(Locale.US).split(" +");
        for (Book.Value v : g == 0 ? picked : all) {
            if (g > 1 && !groups.get(g).equals(v.group)) continue;
            boolean fits = true;
            String t = (v.name + " " + v.gm).toLowerCase(Locale.US);
            for (String x : w) fits &= t.contains(x);
            if (fits) l.add(v);
        }
        return l;
    }

    @Override
    long look() {
        Book b = Tech2.book();
        if (b == null) return 200L;
        if (b != book) load(b);
        if (!values.rolls()) reads.want(values.seen(), EVERY_MS);
        long now = android.os.SystemClock.elapsedRealtime();
        if (noteAt != 0 && now - noteAt >= NOTE_MS) {
            noteAt = 0;
            sub = "";
        }
        if (noteAt == 0) sub = Car.demoNow() || shown.isEmpty() ? "" : reads.why();
        values.show(reads.news() + " " + (Car.demoNow() ? now / 1000 : 0) + Units.metric);
        return 200L;
    }

    @Override
    void gone() {
        reads.stop();
        at = values.getScrollY() / Ui.s;
        topicsAt = topics.getScrollY() / Ui.s;
    }

    private void pick(Book.Value v) {
        if (!picked.remove(v)) {
            if (picked.size() >= Tape.MOST) {
                sub = MOST;
                noteAt = android.os.SystemClock.elapsedRealtime();
                deck.look();
                return;
            }
            picked.add(v);
        }
        Prefs.of(a).edit().putString(Reads.PICKED, Reads.saved(book, picked, Prefs.of(a).getString(Reads.PICKED, ""))).apply();
        fill();
    }

    /** "Watching", "All", then the topics. */
    private final class Groups extends Sheet.Roll {
        Groups() {
            super(Tech2Live.this.a);
        }

        @Override
        float high() {
            return 8f + groups.size() * GROUP + 16f;
        }

        @Override
        void draw(Canvas c, float top, float bottom) {
            for (int i = 0; i < groups.size() && i < many.size(); i++) {
                float y = 8f + i * GROUP;
                if (y > bottom || y + 52f < top) continue;
                // what takes the finger goes on until the next one
                boolean on = i == group, down = spot(0f, y - (GROUP - 52f) / 2f, 220f, GROUP, i);
                Ink.tile(c, 0f, y, 220f, 52f, on ? Ink.ON : down ? Ink.DOWN : Ink.PLAIN);
                String n = String.valueOf(many.get(i));
                float w = Ink.wide(n, 18f, 300, 100);
                // a long one stands in two lines: its letters stay as large as they can be read
                String[] l = Ink.wide(groups.get(i), 18f, on ? 400 : 300, 100) <= 176f - w ? new String[]{groups.get(i)} : Ink.lines(groups.get(i), 18f, on ? 400 : 300, 100, 176f - w, 2);
                if (l.length == 1) Ink.fit(c, l[0], 18f, y + 33f, 21f, 18f, on ? 400 : 300, 100, on ? Ui.WHITE : Ink.NAME, 176f - w);
                else for (int k = 0; k < l.length; k++) Ink.left(c, l[k], 18f, y + 22.5f + k * 20f, 18f, on ? 400 : 300, 100, on ? Ui.WHITE : Ink.NAME);
                Ink.left(c, n, 204f - w, y + 32.5f, 18f, 300, 100, on ? Ui.WHITE : Ink.QUIET);
            }
        }

        @Override
        void tapped(int i) {
            group = i;
            values.top();
            fill();
        }
    }

    private final class Values extends Sheet.Roll {
        Values() {
            super(Tech2Live.this.a);
            barX = 716f;
        }

        @Override
        float high() {
            return 8f + shown.size() * ROW + 16f;
        }

        /** The ones on the screen, and the next one on each side. */
        List<Book.Value> seen() {
            float top = getScrollY() / Ui.s, high = getHeight() == 0 ? 416f : getHeight() / Ui.s;
            int from = Math.max(0, (int) ((top - 8f) / ROW) - 1), to = Math.min(shown.size(), (int) ((top + high - 8f) / ROW) + 2);
            return from >= to ? new ArrayList<Book.Value>() : new ArrayList<Book.Value>(shown.subList(from, to));
        }

        @Override
        void draw(Canvas c, float top, float bottom) {
            if (shown.isEmpty() && book != null)
                Ink.left(c, group == 0 && words.isEmpty() ? "Nothing picked yet. Tap a value under \"All\" to watch it." : "Nothing found. Try another word.", 0f, 40f, 20f, 300, 100, Ink.QUIET);
            for (int i = Math.max(0, (int) ((top - 8f) / ROW)); i < shown.size() && 8f + i * ROW < bottom; i++) {
                Book.Value v = shown.get(i);
                float y = 8f + i * ROW;
                boolean on = picked.contains(v), down = spot(0f, y, 700f, ROW, i);
                if (down) Ink.box(c, 0f, y, 700f, ROW - 1f, 0x14ffffff);
                if (on) {
                    Ink.disc(c, 20f, y + 27f, 13f, Theme.cur.acc);
                    Ink.line(c, 2.5f, 0xff0b0c0d, 13.5f, y + 27.5f, 18.5f, y + 32.5f, 27f, y + 22f);
                } else Ink.ring(c, 20f, y + 27f, 12.25f, 1.5f, 0xff7f8892);
                String t = reads.text(v);
                // a long word gives way to its short one, then it gets smaller, and only then it is cut
                if (Ink.wide(t, 26f, 300, 118) > MOST_WIDE) t = v.brief(t);
                float size = Ink.fits(t, 26f, 18f, 300, 118, MOST_WIDE);
                float at = Ink.reading(c, Ink.cut(t, size, 300, 118, MOST_WIDE), Reads.unit(v, t), 700f, y + 36f, size, t.equals(Book.NONE) ? 0xff9da0a4 : Ui.WHITE);
                if (v.forGm) {
                    Tech2Test.forGm(c, at - 18f, y + 34f);
                    at -= 18f + Ink.capsWide("FOR GM", 18f);
                }
                Ink.fit(c, v.name, 52f, y + 35f, 22f, 18f, 300, 106, on ? Ui.WHITE : Ui.TEXT, at - 20f - 52f);
                Ink.rule(c, 0f, y + 55f, 700f);
            }
        }

        @Override
        void tapped(int i) {
            if (i < shown.size()) pick(shown.get(i));
        }
    }
}
