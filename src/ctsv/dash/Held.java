package ctsv.dash;

import java.util.ArrayList;

/**
 * What the launcher holds down in the car right now: a button, several window switches at once, or an output test. Its messages
 * go out, again while they are held when they have to, and whatever ends it: the messages that take it back go out after it,
 * until the adapter has said that they are on the wire. They are never given up: what the car has not heard is still owed.
 *
 * Whoever begins something gets an Op for it, and can end and ask about only that one. Sender asks for the next message on the
 * reader's thread and says there how it fared; everything else comes from the main thread. No Android in here, so the tests can
 * play it.
 */
final class Held {
    /** THERE_MS: once other things go out again next to it, for a computer that has said yes to what is on */
    private static final long BACK_AGAIN_MS = 300L, THERE_MS = 1500L, SLOW_MS = 5000L, GIVE_UP_MS = 3000L;
    /** as often as this the car's network may be busy; as often as this it is told to let go before it is told more slowly */
    private static final int BUSY = 5, TRIES = 30;
    /**
     * So often a give-back goes out that is on the wire each time and never answered. Then nobody is there, or, when that computer has
     * said yes to what is on, it is told on and on, but seldom, and everything else goes on meanwhile.
     */
    private static final int UNANSWERED = 6;
    /** a computer says "busy" to what is given back within this, and not to something else */
    private static final long REFUSES_MS = 2000L;
    /**
     * The computers take back what is on about 5 s after the last "we are here" (4.9 s in the car on 12/25/2026, the engine's). After
     * this long without one that got through nobody knows any more whether it is still on: then it ends here too.
     */
    static final long LAPSE_MS = 4500L;
    static final String LAPSED = "the car did not hear the launcher for too long";

    /** One thing that is held, from its beginning until the car has it back. */
    static final class Op {
        private final ArrayList<Message> messages = new ArrayList<Message>();
        final Held home;
        private long every, most, asked, from = -1;
        private boolean parked, aside;
        /** it is noted for the next start of the launcher: only now it may go out */
        private boolean kept;
        /** whoever holds it has to say so again within so many ms, 0 = does not have to; and when that was said last */
        private long within;
        private String alone;
        private volatile long aliveAt;
        private volatile String why = "";
        /** said again and again while it is held, so that the computer does not let go by itself: "we are here" */
        private Message stay;
        private long stayEvery;
        /** when the last message that keeps it on went out and got there; the next one goes out at once */
        private long hereAt;
        private boolean hurry;
        /** why the last one did not get there */
        private String missing = "";
        /** what the car has to hear before it has it back, and whether it did */
        private final ArrayList<Message> ends = new ArrayList<Message>();
        private boolean unsaid;
        /** the computer answers what gives it back, so that counts as heard only then; it has said yes to it */
        private boolean answers, there;
        /** it ends the moment anything says that the car moves, however slowly */
        private boolean still;
        /** an earlier message of it was on the wire, see turnTo() */
        private boolean owes;
        /** only with the engine off: how fast it may turn once this is on, in rpm. -1 = whatever it does */
        private int turns = -1;
        /** nobody has tapped for it, see byItself() */
        private volatile boolean byItself;

        private Op(Held home) {
            this.home = home;
        }

        /** The launcher has begun it by itself, at the start of the car: its messages may wait for a moment, but never what gives it back. */
        void byItself() {
            byItself = true;
        }

        /** Why it ended by itself, or "". */
        String why() {
            return why;
        }

        /** This is, or is part of, what gives it back. */
        private boolean endsWith(String text) {
            for (Message m : messages) if (m.off != null && ("|" + m.off + "|").contains("|" + text + "|")) return true;
            return false;
        }

        /** Any thread: whoever holds it is still there. */
        void alive(long now) {
            aliveAt = now;
        }

        /** Before it is noted: what keeps it going, and how often. answers: the computer says so when it was given back. */
        void stay(String text, long every, boolean answers) {
            stay = new Message(text, this, null, home);
            stayEvery = every;
            this.answers = answers;
        }

        /** Before it is noted: not even a wheel may turn. */
        void still() {
            still = parked = true;
        }

        /** Before it is noted: not with an engine that runs. turns: so fast this itself may turn it, 0 = not at all. */
        void engineOff(int turns) {
            this.turns = turns;
        }
    }

    /** One message to the car. */
    static final class Message {
        final String text;
        /** what it is part of; null = it takes something back */
        private final Op of;
        /** the one that takes it back, or null when nothing does */
        private final String off;
        /** out: the adapter has it. tried: it may be on the wire, so it has to be taken back. sent: it is on the wire */
        private boolean out, tried, sent, before;
        private long at;
        private int busy, tries, unanswered;
        /** it takes something back, and only the computer's own answer says that it has heard it; that computer is there; it did say it */
        private boolean answer, there, done;
        /** of two that belong together the second one ends everything: it waits for the first, and goes out again when that was heard late */
        private Message after, then;

        private void comesAfter(Message m) {
            // never in a circle
            if (m == null || m == this || m.after == this) return;
            after = m;
            m.then = this;
        }

        /** Not heard for so long that nothing waits for it any more. */
        private boolean late() {
            return unanswered >= UNANSWERED;
        }
        /** the network was busy too often for it */
        private volatile boolean stuck;
        /** who has it: the engine's things and the body's do not wait for each other */
        final Held home;

        private Message(String text, Op of, String off, Held home) {
            this.text = text;
            this.of = of;
            this.off = off;
            this.home = home;
        }

        boolean stuck() {
            return stuck;
        }

        /** It takes something back. */
        boolean back() {
            return of == null;
        }

        /** Nobody waits for it: while the car is about to say something that it says only once it can wait. What takes something back never does. */
        boolean canWait() {
            return of != null && of.byItself;
        }
    }

    /** what is held; the last one, which back may still belong to */
    private Op now, last;
    private final ArrayList<Message> back = new ArrayList<Message>();
    /** the last one that nobody has to answer: it counts as heard once it is on the wire, unless the computer says "busy" */
    private Message gone;
    private volatile long lastAt = -10000L;

    /**
     * every: said again after so many ms, 0 = once. most: let go after so many ms by itself. parked: let go when the car moves.
     * aside: it takes long, and the launcher goes on with its questions meanwhile. within: it is held from far away, by the
     * phone, or needs somebody to look after it: let go, with these words, when alive() was not said for so long. That is looked at
     * on the reader's thread, so it also works while the radio's screen hangs. Nothing of it goes out before kept(). Null when it
     * can't be now.
     */
    synchronized Op hold(String[] on, String[] off, long every, long most, boolean parked, boolean aside, long within, String alone, long time) {
        if (busy()) return null;
        Op o = new Op(this);
        for (int i = 0; i < on.length; i++) o.messages.add(new Message(on[i], o, off[i], this));
        o.every = every;
        o.most = most;
        o.parked = parked;
        o.aside = aside;
        o.within = within;
        o.alone = alone;
        o.asked = o.aliveAt = time;
        last = now = o;
        return o;
    }

    /**
     * The next thing of the same one, in the place of the first message: nothing is taken back in between, and what takes back the
     * first one takes back this one too. False: it is over already.
     */
    synchronized boolean turnTo(Op o, String text) {
        if (o == null || o != now) return false;
        Message m = o.messages.get(0);
        // what gives it back is for the computer, and the wire, on which it began
        if (text.startsWith("7E0 ") != m.text.startsWith("7E0 ")) return false;
        o.owes |= m.tried;
        o.messages.set(0, new Message(text, o, m.off, this));
        return true;
    }

    /** One of its messages goes out once more: the computer it is for has not said anything to it. False: it is over already. */
    synchronized boolean again(Op o, int i) {
        if (o == null || o != now) return false;
        o.messages.get(i).out = false;
        return true;
    }

    /** From now on it may take `most` again. False: it is over already. */
    synchronized boolean prolong(Op o, long most, long time) {
        if (o == null || o != now) return false;
        o.most = o.from < 0 ? most : time - o.from + most;
        return true;
    }

    /** The message that is held now is on the wire. */
    synchronized boolean sent(Op o) {
        return o != null && o.messages.get(0).sent;
    }

    /** Any thread: should the launcher be killed from here on, its next start knows what to take back. */
    synchronized void kept(Op o) {
        o.kept = true;
    }

    /** The first of its messages has gone out. */
    synchronized boolean out(Op o) {
        return o != null && o.from >= 0;
    }

    /** Something is held, or has not been taken back yet. */
    synchronized boolean busy() {
        return now != null || backs();
    }

    /** The same for this one alone. */
    synchronized boolean busy(Op o) {
        return o != null && (o == now || (o == last && backs()));
    }

    /** This one is still held: nobody has let go of it, and nothing has ended it. */
    synchronized boolean on(Op o) {
        return o != null && o == now;
    }

    /** Something is held now, and not only being taken back. */
    synchronized boolean holds() {
        return now != null;
    }

    /** Nothing else may go out now: it would keep a button down for longer than it should be. */
    synchronized boolean first() {
        return backs() || (now != null && !now.aside);
    }

    /**
     * Several at once: they have to go out, and above all back, one right after the other. And a test or a step of a job: what ends it,
     * the car that begins to move, must not wait for the adapter's usual pause.
     */
    synchronized boolean quick() {
        return (now != null && (now.messages.size() > 1 || now.stay != null)) || back.size() > 1;
    }

    synchronized boolean aside() {
        return now != null && now.aside;
    }

    /** Only when it is this one that is held. */
    synchronized void letGo(Op o, String why) {
        if (o != null && o == now) letGo(why);
    }

    /** Whatever it is. */
    synchronized void letGo(String why) {
        if (now == null) return;
        now.why = why;
        // also when nobody knows whether it got out
        // what gives something back can be two messages, with a | in between
        for (Message m : now.messages) if ((m.tried || now.owes) && m.off != null) {
            Message first = null;
            for (String off : m.off.split("\\|")) {
                Message b = owe(off, now.answers, now.there);
                now.ends.add(b);
                b.comesAfter(first);
                first = b;
            }
        }
        now = null;
    }

    /** This one still has to go out: also from before the connection was lost, or from a launcher that did not get to it. */
    synchronized void owe(String message) {
        owe(message, false, false);
    }

    /** answer: the computer answers this one, and until it has it goes out again. there: it has said yes to what this takes back. */
    synchronized Message owe(String message, boolean answer, boolean there) {
        for (Message b : back) if (b.text.equals(message)) {
            b.answer |= answer;
            b.there |= there;
            b.unanswered = 0;
            return b;
        }
        Message m = new Message(message, null, null, this);
        m.answer = answer;
        m.there = there;
        back.add(m);
        return m;
    }

    /** From before the connection was lost: what one computer has to hear goes out in the order it was owed. */
    synchronized void owe(Message m, Message before) {
        if (before != null && before.text.regionMatches(0, m.text, 0, 6)) m.comesAfter(before);
    }

    /** The computer has answered this one. */
    synchronized void answered(Message m) {
        if (m.of != null) {
            m.of.there |= m != m.of.stay;
            sent(m);
            return;
        }
        m.done = true;
        back.remove(m);
    }

    /**
     * One of the body's computers has answered: "6C F1 28 EE 01", "6C F1 28 60", or no. What it was told to give back it has heard, but
     * "busy" is not that: 11 of 159 times the computers 40 and 99 said so to a Tech 2 on 12/24/2026. Then it is told again.
     */
    synchronized void heard(String bytes, long time) {
        if (now != null && now.answers) {
            String on = now.messages.get(0).text;
            now.there |= on.length() > 13 && bytes.startsWith("6C F1 " + on.substring(3, 5) + " EE " + on.substring(12, 14));
        }
        if (gone != null && time - gone.at < REFUSES_MS && now == null && !back.contains(gone) && refused(gone, bytes) && !gone.there && busy(bytes)) {
            gone.answer = gone.there = true;
            back.add(gone);
            return;
        }
        for (int i = back.size() - 1; i >= 0; i--) {
            Message m = back.get(i);
            if (!m.answer || !m.sent || m.text.length() < 11 || !bytes.startsWith("6C F1 " + m.text.substring(3, 5) + " ")) continue;
            String said = bytes.substring(9), did = m.text.substring(9, 11);
            boolean no = said.startsWith("7F " + did);
            // "not now" from one that never said yes to it: nothing is on, it says no to all of that
            if (refused(m, bytes) && (m.there || busy(bytes))) {
                // it is there, and still has it: that goes before everything else for a while
                m.there = true;
                if (m.tries < TRIES) m.unanswered = 0;
                continue;
            }
            if (said.startsWith(did.equals("20") ? "60" : "EE" + m.text.substring(11, Math.min(14, m.text.length()))) || no) {
                back.remove(i);
                // one that has said yes to it, and now says that it never gives it back, has not given it back
                m.done = !(no && m.there);
                // "60": it has everything back. What still owes it "all off" would take control once more
                if (did.equals("20") && !no && m.after != null) {
                    m.after.done |= back.remove(m.after);
                    return;
                }
                Message b = m.then;
                if (b == null) continue;
                // whatever became of the second one before: it is the last word
                b.at = 0;
                b.unanswered = 0;
                b.sent = b.done = false;
                if (!back.contains(b)) back.add(b);
                return;
            }
        }
    }

    /** The computer has said no to this one, and may say yes in a moment. */
    private static boolean refused(Message m, String bytes) {
        return m.text.length() >= 11 && bytes.startsWith("6C F1 " + m.text.substring(3, 5) + " 7F " + m.text.substring(9, 11)) && !AskList.forGood(code(bytes));
    }

    private static int code(String bytes) {
        return Integer.parseInt(bytes.substring(bytes.length() - 2), 16);
    }

    /** It has not even looked at it: busy, still at something else, or its answer comes later. */
    private static boolean busy(String bytes) {
        int c = code(bytes);
        return c == 0x21 || c == 0x23 || c == 0x78;
    }

    /** The engine computer, on its own network: it will never do that. Nothing is told again, but whether it is off nobody knows. */
    synchronized void refused(Message m) {
        m.done = !m.there;
        back.remove(m);
    }

    /** when something that a computer had said yes to was kept on last, by whatever says it to that network */
    private static volatile long bodyAt = -100000L, engineAt = -100000L;

    /**
     * A computer that has said yes to something has not said that it has it back, and the last "we are here" is not so long ago that it
     * has let go by itself. One for something else is heard by all of them, and would keep that on as well.
     */
    synchronized boolean lingers(boolean can, long time) {
        if (time - (can ? engineAt : bodyAt) >= LAPSE_MS + 1000L) return false;
        for (Message b : back) if (b.there && b.text.startsWith("7E0 ") == can) return true;
        return false;
    }

    static final int GIVING = 0, GIVEN = 1, UNSAID = 2;

    /**
     * Whether the car has it back: GIVING as long as it is on or still has to hear the end of it, GIVEN once it has said so (or once that
     * is on the wire, where nobody answers), UNSAID when nobody has said anything to it for so long that nothing waits for it any more.
     */
    synchronized int given(Op o) {
        if (o == null) return GIVEN;
        if (o == now) return GIVING;
        boolean unsaid = o.unsaid;
        for (Message m : o.ends) if (back.contains(m) || (m.after != null && back.contains(m.after))) {
            if (!m.late()) return GIVING;
            unsaid = true;
        } else if (m.answer && !m.done) unsaid = true;
        return unsaid ? UNSAID : GIVEN;
    }

    /** What the car has to hear should everything end here: what takes back the one that is held, and what is still owed. */
    synchronized String all() {
        StringBuilder s = new StringBuilder();
        if (now != null) for (Message m : now.messages) if (m.off != null) s.append(s.length() > 0 ? "|" : "").append(m.off);
        String owed = owed();
        return s.append(s.length() > 0 && !owed.isEmpty() ? "|" : "").append(owed).toString();
    }

    /** Before the car is asked for something that takes a while: "we are here" goes first, and then does not have to in between. */
    synchronized void hurry(long time) {
        if (now != null) now.hurry = now.stay != null && time - Math.max(now.stay.at, now.from) >= BACK_AGAIN_MS;
    }

    /** This is only "we are here", and nothing happens when it goes a little later. */
    synchronized boolean canWait(Message m, long time) {
        return now != null && m == now.stay && !now.hurry && time - now.hereAt < WAITS_MS;
    }

    /** It should have gone out a second ago: nothing else goes before it any more. */
    synchronized boolean late(long time) {
        return now != null && now.stay != null && now.hereAt > 0 && time - now.hereAt >= now.stayEvery + LATE_MS;
    }

    private static final long WAITS_MS = 3000L, LATE_MS = 1000L;

    /** Something still has to be taken back, however long ago that was. */
    synchronized boolean owes() {
        return !back.isEmpty();
    }

    /** All of that, with a | in between, or "". */
    synchronized String owed() {
        StringBuilder s = new StringBuilder();
        for (String t : texts()) s.append(s.length() > 0 ? "|" : "").append(t);
        return s.toString();
    }

    private ArrayList<String> texts() {
        ArrayList<String> l = new ArrayList<String>();
        for (Message b : back) {
            // the last word of two always comes after the first
            l.remove(b.text);
            l.add(b.text);
            if (b.then == null) continue;
            l.remove(b.then.text);
            l.add(b.then.text);
        }
        return l;
    }

    /** Something has to be taken back right now, and everything else waits for it. */
    private boolean backs() {
        for (Message b : back) if (!b.late()) return true;
        return false;
    }

    /** Nothing can go out for now. Returns what the car still has to hear later. */
    synchronized ArrayList<String> cut(String why) {
        Op o = now;
        letGo(why);
        ArrayList<String> later = texts();
        if (last != null && given(last) == GIVING) last.unsaid = true;
        back.clear();
        return later;
    }

    synchronized Message next(long time, boolean moving) {
        return next(time, moving, moving);
    }

    /** What has to go out now, or null. rolls: something says that the car moves, however slowly. */
    synchronized Message next(long time, boolean moving, boolean rolls) {
        return next(time, moving, rolls, 0);
    }

    /** rpm: so fast the engine turns, as far as anybody has just heard. */
    synchronized Message next(long time, boolean moving, boolean rolls, int rpm) {
        Op o = now;
        if (o != null) {
            if ((o.parked && moving) || (o.still && rolls)) letGo("the car moves");
            else if (o.turns >= 0 && rpm > (o.from < 0 ? 0 : o.turns)) letGo(o.turns > 0 ? "the engine runs" : "the engine is being started");
            else if (o.within > 0 && time - o.aliveAt >= o.within) letGo(o.alone);
            else if (o.from >= 0 && time - o.from >= o.most) letGo("");
            else if (o.stay != null && o.hereAt > 0 && time - o.hereAt >= LAPSE_MS) letGo(o.missing.isEmpty() ? LAPSED : o.missing);
            else if (o.from < 0 && time - o.asked >= GIVE_UP_MS) letGo("it did not go out");
            else {
                if (!o.kept) return owed(time, o);
                for (Message m : o.messages) if (!m.out) return m;
                if (o.every > 0) for (Message m : o.messages) if (time - m.at >= o.every) return m;
                if (o.stay != null) {
                    // one that did not get through is made up for at once
                    long since = time - Math.max(o.stay.at, o.from), after = o.hurry || (o.stay.at > 0 && !o.stay.sent) ? BACK_AGAIN_MS : o.stayEvery;
                    if (since >= after) return o.stay;
                }
                return owed(time, o);
            }
        }
        return owed(time, null);
    }

    /**
     * What takes something back, if one is due. The one that waits longest, so that the last window has its turn before the first is told
     * again. beside: something else is held already, and only what a computer has said yes to goes out next to it.
     */
    private Message owed(long time, Op beside) {
        Message next = null;
        for (Message b : back) {
            if (beside != null && (!b.there || beside.endsWith(b.text))) continue;
            if (back.contains(b.after) && !b.after.late()) continue;
            if (b.at != 0 && time - b.at < (b.tries >= TRIES ? SLOW_MS : !b.late() ? BACK_AGAIN_MS : b.there ? THERE_MS : SLOW_MS)) continue;
            if (next == null || b.at < next.at) next = b;
        }
        return next;
    }

    /**
     * The last gate, right before the adapter gets it. False: it is not wanted any more. From here on it counts as one that may
     * be on the wire: whoever lets go while the adapter still writes it owes the car the end of it.
     */
    synchronized boolean begins(Message m) {
        if (m.of == null) return back.contains(m);
        // also not one whose next step has come up in this very moment
        if (m.of != now || (m != now.stay && !now.messages.contains(m))) return false;
        m.before = m.tried;
        m.tried = true;
        return true;
    }

    /** The adapter has not taken it yet: nothing of it went out. */
    synchronized void later(Message m) {
        m.tried = m.before;
    }

    /** The adapter has taken it. */
    synchronized void went(long time, Message m) {
        lastAt = time;
        m.at = time;
        m.tries++;
        m.out = true;
        if (m.of == null) return;
        if (m.of.from < 0) m.of.from = time;
        if (m.of.stay != null && m.text.startsWith("7E0 ")) engineAt = time;
        else if (m.of.stay != null) bodyAt = time;
        if (m == m.of.stay) m.sent = m.of.hurry = false;
    }

    /** when one of ours went out last: the adapter may hand it back like any other message */
    long lastAt() {
        return lastAt;
    }

    /** It is on the wire. */
    synchronized void sent(Message m) {
        if (m.of == null) {
            m.sent = true;
            // on the wire is not heard yet
            m.unanswered++;
            if (!m.answer) gone = m;
            if (!m.answer || (m.late() && !m.there)) back.remove(m);
            return;
        }
        m.sent = true;
        m.busy = 0;
        m.of.hereAt = Math.max(m.of.hereAt, m.at);
        if (m.of != now) return;
        // nothing takes these back: it is over as soon as they are out
        for (Message x : now.messages) if (!x.sent || x.off != null) return;
        now = null;
    }

    /** The computer said no to it, or never said anything: what it may have done is taken back. */
    synchronized void failed(Message m, String why) {
        if (m.of != null) letGo(m.of, why);
    }

    /**
     * Nobody said anything to it, and it may have got there all the same. "We are here" and what gives something back are said again. What
     * switches something on is not: it is given back.
     */
    synchronized void unheard(Message m, String why) {
        if (m.of != null && m != m.of.stay) letGo(m.of, why);
        else missed(m, why);
    }

    /** The car's network was busy: it did not go out, and goes out again at the next turn if it is still wanted then. */
    synchronized void wasBusy(Message m) {
        missed(m, "the car's network is busy");
    }

    /** It did not get there, or nobody said anything to it. why: what is told when it goes on like that. */
    synchronized void missed(Message m, String why) {
        if (m.of == null) {
            m.stuck = m.tries >= TRIES;
            return;
        }
        // how long that may go on with this one is up to the time since the last one that got through
        if (m == m.of.stay) {
            m.of.missing = why;
            return;
        }
        // the first time has to be made up for at once; one that is only said again waits for its next turn
        if (!m.sent) m.out = false;
        if (++m.busy > BUSY) letGo(m.of, why);
    }
}
