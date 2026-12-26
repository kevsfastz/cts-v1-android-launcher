package ctsv.dash;

import android.graphics.Canvas;
import android.os.SystemClock;

import java.util.ArrayList;
import java.util.List;

/** The trouble codes of one computer, each with what is wrong in plain words, and "Clear codes" with a second tap. */
final class Tech2Codes extends Deck.Screen {
    private static final float STEP = 136f, H = 128f, TOP = 96f;
    private final String computer;
    private List<Tech2.Trouble> codes = new ArrayList<Tech2.Trouble>();
    private Blocks blocks;
    private Widgets.Pill clear;
    private long sureUntil;
    /** sent, and not answered yet; answered, and what is left has not been read yet */
    private boolean clearing, waits;
    private float at;
    private String said = "";

    Tech2Codes(String computer) {
        this.computer = computer;
    }

    @Override
    void build() {
        title = Tech2Computer.word(computer) + " codes";
        noteRight = 812f;
        blocks = new Blocks();
        v.addView(blocks, Ui.at(0f, TOP, 1024f, 416f));
        final Blocks now = blocks;
        now.post(new Runnable() {
            @Override
            public void run() {
                now.to(at);
            }
        });
        clear = pill("Clear codes", 828f, 21f, 156f, 46f, 18f, new Runnable() {
            @Override
            public void run() {
                tap();
            }
        });
        clear.weight(300);
    }

    /** the ones he was asked about: others are another question */
    private String sureOf = "";

    private boolean sure() {
        return SystemClock.elapsedRealtime() < sureUntil && sureOf.equals(World.now() + blocks());
    }

    /** Not while they are being read or cleared: nobody knows then what it would be about. */
    private boolean may() {
        return !clearing && !waits && (Car.demoNow() || !Codes.reading);
    }

    /** Twice within four seconds, and only while the car stands. */
    private void tap() {
        if (!may()) return;
        said = "";
        if (!sure()) {
            sureUntil = SystemClock.elapsedRealtime() + Traction.SURE_MS;
            sureOf = World.now() + blocks();
        } else {
            sureUntil = 0;
            if (Car.demoNow()) said = "Demo data is on: nothing goes to the car.";
            else if (Car.moving()) said = Same.PARKED;
            else if (!Codes.clear(computer)) said = Sender.why();
            else clearing = true;
        }
        deck.look();
    }

    @Override
    long look() {
        String how = Codes.cleared.get(computer);
        if (clearing && !"Clearing".equals(how)) {
            clearing = false;
            waits = "Cleared".equals(how);
            said = waits ? "Cleared. Reading them again..." : "Refused".equals(how) ? "The car refused to clear them." : Same.NO_ANSWER;
        }
        Tech2.readCodes(false);
        if (waits && Tech2.known() && Codes.readAt > Codes.clearedAt) {
            waits = false;
            said = Tech2.codes(computer) == null ? "Cleared. It has not said what is left." : "Cleared. This is what is left.";
        }
        List<Tech2.Trouble> l = Tech2.codes(computer);
        // while it reads again the ones of before stay there
        if (l != null || !Codes.reading) codes = l == null ? new ArrayList<Tech2.Trouble>() : l;
        blocks.settle();
        sub = Codes.reading && !Car.demoNow() ? "Reading..." : Tech2.stored(computer);
        boolean sure = sure();
        clear.weight(sure ? 500 : 300);
        word(clear, clearing ? "Clearing..." : sure ? "Tap again" : "Clear codes", sure);
        shown(clear, !codes.isEmpty() || clearing);
        able(clear, may());
        note = sure ? codes.size() == 1 ? "Tap again to clear this code." : "Tap again to clear all " + codes.size() + " codes." : said;
        blocks.show(blocks());
        return sure ? 40L : 250L;
    }

    private String blocks() {
        StringBuilder b = new StringBuilder();
        for (Tech2.Trouble t : codes) b.append(t.code).append(t.now);
        return b.toString();
    }

    @Override
    String now() {
        return sure() ? String.valueOf(SystemClock.elapsedRealtime() / 40) : "";
    }

    @Override
    void left(String why) {
        sureUntil = 0;
    }

    @Override
    void gone() {
        at = blocks.getScrollY() / Ui.s;
    }

    @Override
    void draw(Canvas c) {
        if (sure()) Ink.box(c, 850f, 71f, 112f * (sureUntil - SystemClock.elapsedRealtime()) / Traction.SURE_MS, 4f, Theme.cur.acc);
    }

    private final class Blocks extends Sheet.Roll {
        Blocks() {
            super(Tech2Codes.this.a);
            barX = 1000f;
        }

        @Override
        float high() {
            // three fit exactly
            return codes.size() * STEP + (codes.size() > 3 ? 16f : 0f);
        }

        @Override
        void draw(Canvas c, float top, float bottom) {
            for (int i = Math.max(0, (int) ((top - 8f) / STEP)); i < codes.size() && 8f + i * STEP < bottom; i++) {
                Tech2.Trouble t = codes.get(i);
                float y = 8f + i * STEP;
                CodeBook.Entry e = CodeBook.of(t.code, computer);
                Ink.tile(c, 40f, y, 944f, H, spot(40f, y, 944f, H, i) ? Ink.DOWN : Ink.PLAIN);
                if (t.now) Ink.box(c, 40f, y, 6f, H, Car.HOT_AMBER);
                Ink.left(c, t.code, 66f, y + 58f, 40f, 250, 118, Ui.WHITE);
                Ink.state(c, 75f, y + 91f, t.now, 7f);
                Ink.left(c, t.now ? "Now" : "From before", 92f, y + 98f, 20f, 300, 100, t.now ? Ui.WHITE : Ink.VALUE);
                Ink.fit(c, CodeBook.title(t.code, computer), 290f, y + 46f, 26f, 19f, 400, 106, Ui.WHITE, 674f);
                String means = CodeBook.means(e);
                if (means.isEmpty()) means = e == null ? "I don't have a description for this one. A shop can look up the number." : e.name + ".";
                String[] l = Ink.lines(means, 20f, 300, 100, 674f, 2);
                for (int k = 0; k < l.length; k++) Ink.left(c, l[k], 290f, y + 78f + k * 27f, 20f, 300, 100, Ink.LINE);
            }
        }

        @Override
        void tapped(int i) {
            if (i < codes.size()) deck.push(new One(codes.get(i).code, computer));
        }
    }

    /** One code with everything the launcher knows about it. computer "" = it was only looked up; when one has it after all, that one. */
    static final class One extends Deck.Screen {
        private final String code;
        private String computer;
        private boolean here, there;
        private Widgets.Pill all;

        One(String code, String computer) {
            this.code = code;
            this.computer = computer;
            title = code;
        }

        @Override
        void build() {
            all = pill("All its codes", 828f, 21f, 156f, 46f, 18f, new Runnable() {
                @Override
                public void run() {
                    Deck.Screen under = deck.under();
                    if (under instanceof Tech2Codes && ((Tech2Codes) under).computer.equals(computer)) deck.back();
                    else deck.swap(new Tech2Codes(computer));
                }
            });
        }

        @Override
        long look() {
            here = there = false;
            Tech2.readCodes(false);
            if (computer.isEmpty()) computer = Tech2.holds(code);
            shown(all, !computer.isEmpty());
            List<Tech2.Trouble> l = computer.isEmpty() ? null : Tech2.codes(computer);
            if (l != null) for (Tech2.Trouble t : l) if (t.code.equals(code)) {
                here = true;
                there = t.now;
            }
            sub = computer.isEmpty() ? "" : Tech2.called(computer);
            return 300L;
        }

        @Override
        String now() {
            return here + " " + there + computer + nowhere();
        }

        private String nowhere() {
            if (!Tech2.known()) return Codes.reading ? "The codes are being read" : "Codes not read yet";
            String s = Tech2.absent(code, Tech2.scan());
            return s.equals("Not stored") ? "Not stored in the car" : s.equals("No answer") ? "Its computer did not answer, so nobody knows whether it is stored" : "Not found in any computer that answered";
        }

        @Override
        void draw(Canvas c) {
            String m = computer.isEmpty() ? CodeBook.ENGINE : computer;
            CodeBook.Entry e = CodeBook.of(code, m);
            String[] big = Ink.lines(CodeBook.title(code, m), 48f, 250, 118, 944f, 2);
            float y = 160f;
            for (String s : big) {
                Ink.left(c, s, 38f, y, 48f, 250, 118, Ui.WHITE);
                y += 54f;
            }
            if (here) Ink.state(c, 49f, y - 7f, there, 7f);
            Ink.left(c, here ? there ? "Now" : "From before" : nowhere(), here ? 66f : 40f, y, 21f, 300, 106, there ? Ui.WHITE : Ink.VALUE);
            y += 44f;
            for (String s : Ink.lines(CodeBook.means(e), 24f, 300, 106, 944f, 5)) {
                Ink.left(c, s, 40f, y, 24f, 300, 106, Ui.TEXT);
                y += 33f;
            }
            if (e == null) return;
            y = Math.max(y + 16f, 420f);
            Ink.caps(c, e.general ? "ITS NAME" : "GM CALLS IT", 40f, y);
            for (String s : Ink.lines(e.name, 20f, 300, 100, 944f, 2)) Ink.left(c, s, 40f, y += 30f, 20f, 300, 100, Ink.QUIET);
        }
    }
}
