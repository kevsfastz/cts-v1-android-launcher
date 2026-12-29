package ctsv.dash;

import android.os.SystemClock;

/**
 * The button that clears the codes of one computer, on every page that has one: two taps within four seconds, only while the car stands, and
 * then what is left is read again.
 */
final class ClearOne {
    static final float Y = 5f, H = 72f, RIGHT = 984f, SIZE = 24f;
    private final Deck.Screen s;
    private final String computer, word;
    private Widgets.Pill pill;
    private float x, w;
    private long sureUntil;
    /** the ones he was asked about: others are another question */
    private String sureOf = "", has = "";
    private int codes;
    /** sent, and not answered yet; answered, and what is left has not been read yet */
    private boolean clearing, waits;
    private String said = "";
    private final Said.Watch told = new Said.Watch();
    /** the connection it was sent in: what comes of it is said by no other one */
    private int world;

    ClearOne(Deck.Screen s, String computer) {
        this.s = s;
        this.computer = computer;
        word = "Clear " + TroubleWords.low(Tech2Computer.word(computer)) + " codes";
    }

    void build() {
        w = Math.max(150f, Ink.wide(word, SIZE, 300, 100) + 70f);
        x = RIGHT - w;
        s.noteRight = x - 20f;
        pill = s.pill(word, x, Y, w, H, SIZE, new Runnable() {
            @Override
            public void run() {
                tap();
            }
        });
        pill.weight(300);
    }

    boolean sure() {
        return SystemClock.elapsedRealtime() < sureUntil && sureOf.equals(World.now() + has);
    }

    /** Not while they are being read or cleared: nobody knows then what it would be about. */
    private boolean may() {
        return !clearing && !waits && (Car.demoNow() || !Codes.reading);
    }

    private void tap() {
        if (!may()) return;
        said = "";
        // what it has at this moment, not when the page was looked at last: it clears all of them
        has(Tech2.codes(computer));
        if (codes == 0) sureUntil = 0;
        else if (!sure()) {
            sureUntil = SystemClock.elapsedRealtime() + Traction.SURE_MS;
            sureOf = World.now() + has;
        } else {
            sureUntil = 0;
            if (Car.demoNow()) said = "Demo data is on: nothing goes to the car.";
            else if (Car.moving()) said = Same.PARKED;
            else if (!Codes.clear(computer)) said = Sender.why();
            else {
                clearing = true;
                world = World.now();
            }
        }
        s.deck.look();
    }

    private void has(java.util.List<Tech2.Trouble> l) {
        StringBuilder b = new StringBuilder();
        if (l != null) for (Tech2.Trouble t : l) b.append(t.code).append(t.now);
        has = b.toString();
        codes = l == null ? 0 : l.size();
    }

    /** Its page looks at it. l: what the computer has now, or null. Returns in how many ms again. */
    long look(java.util.List<Tech2.Trouble> l) {
        has(l);
        if ((clearing || waits) && world != World.now()) clearing = waits = false;
        String how = Codes.cleared.get(computer);
        if (clearing && !"Clearing".equals(how)) {
            clearing = false;
            waits = "Cleared".equals(how);
            said = waits ? "Cleared. Reading them again..." : "Refused".equals(how) ? "The car refused to clear them." : Same.noAnswer();
        }
        if (waits && Tech2.known() && Codes.readAt > Codes.clearedAt) {
            waits = false;
            said = Tech2.codes(computer) == null ? "Cleared. It has not said what is left." : "Cleared. " + (Tech2.half(computer) ? Tech2.HALF : "This is what is left.");
        }
        if (told.over(clearing || waits ? "" : said)) said = "";
        boolean sure = sure();
        pill.weight(sure ? 500 : 300);
        Deck.Screen.word(pill, clearing ? "Clearing..." : sure ? "Tap again" : word, sure);
        Deck.Screen.shown(pill, codes > 0 || clearing);
        Deck.Screen.able(pill, may());
        s.note = sure ? codes == 1 ? "Tap again to clear this code." : "Tap again to clear all " + codes + " codes." : said;
        return sure ? 40L : 250L;
    }

    /** What its page draws of it: how long the second tap has. */
    void draw(android.graphics.Canvas c) {
        if (sure()) Ink.box(c, x + 36f, Y + 58f, (w - 72f) * (sureUntil - SystemClock.elapsedRealtime()) / Traction.SURE_MS, 4f, Theme.cur.acc);
    }

    String now() {
        return sure() ? String.valueOf(SystemClock.elapsedRealtime() / 40) : "";
    }

    void left() {
        sureUntil = 0;
    }
}
