package ctsv.dash;

import java.util.Arrays;
import java.util.HashSet;

/**
 * The numbers of the four tire sensors, which the car keeps by wheel: block 9C of computer 86 has left front and right front, 9D
 * left rear and right rear, three bytes each. Written back is only a number that came from this car.
 */
final class TireIds {
    private TireIds() {
    }

    static final String FRONT = "86 3C9C", REAR = "86 3C9D";
    static final String[] WHEEL = {"left front", "right front", "left rear", "right rear"};
    /** on the shelf: the four numbers as they were before the last change that went all the way, "AABBCC AABBCC AABBCC AABBCC" */
    static final String OLD = "tireIds";
    /**
     * On the shelf from before the first number is written until the last one is in the car: the four of before, and of a rotation the
     * four that are to come, and those of one before it that broke off half way. While it is there the car may have some of each, and
     * those are never taken for the old ones.
     */
    static final String CHANGE = "tireChange";
    private static final String FOUR = "[0-9A-F]{6}( [0-9A-F]{6}){3}";

    private static final HashSet<String> known = new HashSet<String>();

    /** The car has said a block: its two numbers, or null when it is not one. */
    static synchronized String[] said(int[] d) {
        if (d.length < 6) return null;
        String[] id = {Signals.hex(d[0]) + Signals.hex(d[1]) + Signals.hex(d[2]), Signals.hex(d[3]) + Signals.hex(d[4]) + Signals.hex(d[5])};
        known.addAll(Arrays.asList(id));
        return id;
    }

    /** Another connection may be another car: only its own numbers, and those that are kept, may be written. */
    static synchronized void forget() {
        known.clear();
    }

    /** What "Put back" writes, places as in WHEEL, or null: of a change that broke off half way the four of before it. */
    static synchronized String[] old() {
        String[] id = kept(CHANGE);
        return id != null ? Arrays.copyOf(id, 4) : kept(OLD);
    }

    private static String[] kept(String name) {
        String s = Job.shelf == null ? null : Job.shelf.get(name);
        if (s == null || !s.matches(FOUR + "( " + FOUR + "){0,2}")) return null;
        String[] id = s.split(" ");
        known.addAll(Arrays.asList(id));
        return id;
    }

    /** The last change broke off half way, and the car has some of the old numbers and some of the new ones. */
    static synchronized boolean half(String[] is) {
        String[] c = kept(CHANGE);
        if (c == null || c.length < 8) return false;
        // all four of one of them: that is a whole one. Else each half has to be one of them
        for (int s = 0; s < c.length; s += 4) if (same(c, s, is, 0) && same(c, s, is, 2)) return false;
        for (int i = 0; i < 4; i += 2) {
            boolean one = false;
            for (int s = 0; s < c.length; s += 4) one |= same(c, s, is, i);
            if (!one) return false;
        }
        return true;
    }

    /** The front two or the rear two are those of this four. */
    private static boolean same(String[] c, int from, String[] is, int i) {
        return c[from + i].equals(is[i]) && c[from + i + 1].equals(is[i + 1]);
    }

    /**
     * What stands on the shelf before the first number is written: the four of before, and those that are to come. half: what broke off
     * before is not cleared up yet, the car may still have some of those, so they stay in it.
     */
    static synchronized String change(String[] was, String[] want, boolean half) {
        String now = joined(was) + " " + joined(want);
        String[] c = half ? kept(CHANGE) : null;
        return c == null || c.length < 8 ? now : now + " " + joined(Arrays.copyOfRange(c, 4, 8));
    }

    /**
     * The car has said what it has now, and it is not half of something: a change that was not finished here is one now, or never
     * began. Returns the ones to go back to: the four of before it, or still the ones of before that, or null.
     */
    static synchronized String[] settle(String[] is) {
        String[] c = kept(CHANGE);
        if (c == null) return kept(OLD);
        String[] before = Arrays.copyOf(c, 4);
        if (Arrays.equals(before, is)) {
            over();
            return kept(OLD);
        }
        finished(before);
        return before;
    }

    /** The change is in the car: from now on these are the ones to go back to. */
    static void finished(String[] before) {
        final String mine = Job.shelf.get(CHANGE);
        Job.shelf.put(OLD, joined(before), new Runnable() {
            @Override
            public void run() {
                // meanwhile the next one may have begun
                if (mine != null && mine.equals(Job.shelf.get(CHANGE))) over();
            }
        });
    }

    /** Reads all four once more, and clears up what is kept when they are the same as before. No answer: it stays kept, and the next job looks. */
    static void look() {
        final String mine = Job.shelf.get(CHANGE);
        final String[] is = new String[4];
        Asks.Heard to = new Asks.Heard() {
            @Override
            public void answer(String ask, int[] d, long at) {
                String[] id = said(d);
                if (id == null) return;
                System.arraycopy(id, 0, is, ask.equals(FRONT) ? 0 : 2, 2);
                if (is[0] != null && is[2] != null && mine != null && mine.equals(Job.shelf.get(CHANGE))) settle(is);
            }

            @Override
            public void no(String ask, String why) {
            }
        };
        Asks.jobOnce(FRONT, to);
        Asks.jobOnce(REAR, to);
    }

    /** The car has what it had before, or never got anything. */
    static void over() {
        if (kept(CHANGE) == null) return;
        Job.shelf.put(CHANGE, "", new Runnable() {
            @Override
            public void run() {
            }
        });
    }

    static String joined(String[] id) {
        return id[0] + " " + id[1] + " " + id[2] + " " + id[3];
    }

    /** For the page: "left front 11 22 33, right front 44 55 66" and so on. */
    static String told(String[] id) {
        StringBuilder s = new StringBuilder();
        for (int i = 0; i < 4; i++) s.append(i > 0 ? ", " : "").append(WHEEL[i]).append(' ').append(Signals.spaced(id[i]));
        return s.toString();
    }

    /** The front ones or the rear ones. */
    static String frame(String[] id, boolean front) {
        return "6C 86 F1 3B " + (front ? "9C " : "9D ") + Signals.spaced(front ? id[0] + id[1] : id[2] + id[3]);
    }

    /** A block with two numbers of this car's own, and nothing else. */
    static synchronized boolean mayWrite(String f) {
        if (f.length() != 32 || !(f.startsWith("6C 86 F1 3B 9C ") || f.startsWith("6C 86 F1 3B 9D "))) return false;
        String d = f.substring(15).replace(" ", "");
        return d.length() == 12 && known.contains(d.substring(0, 6)) && known.contains(d.substring(6));
    }
}
