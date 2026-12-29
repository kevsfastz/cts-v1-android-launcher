package ctsv.dash;

import android.content.SharedPreferences;

import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;

/**
 * One of the car's options for its page: what the car has, another choice for it, and the way back. The change itself is OptionJob: read,
 * only these bits changed, written, read again. Before the first change of an option its own bits go into the owner's settings. What
 * the car has after one that did not work is read once more, and only then the page says it. With demo data on nothing goes to the car.
 * Main thread only.
 */
final class OptionSet {
    /** what the car said, by question: the options of one computer share a few blocks */
    private static final HashMap<String, int[]> blocks = new HashMap<String, int[]>();
    /** with demo data on: what the car would have, and had. None of it is kept, it would stand in the way of the real one later */
    private static final HashMap<String, int[]> pretend = new HashMap<String, int[]>();
    private static final HashMap<String, String> pretended = new HashMap<String, String>();
    private static final HashMap<String, String> no = new HashMap<String, String>();
    /** the questions that are on their way, by their number: an answer to one of before counts for nothing */
    private static final HashMap<String, Integer> asked = new HashMap<String, Integer>();
    private static int questions;
    /** after a change these had neither what they had before nor what was picked */
    private static final HashSet<String> odd = new HashSet<String>();
    private static final HashMap<String, Long> askedAt = new HashMap<String, Long>();
    private static final long AGAIN_MS = 5000L;

    /** What the option is changed to: one of its choices, or what it was before. */
    static final class Way {
        /** null = none of the choices: all of its block goes back to how it was before the first change */
        final Book.Choice choice;
        final String name;
        /** it comes out of a saved file, so it may be another car's */
        final boolean file;
        /** other options of the same block that go back with it, or "" */
        final String also;
        /** one of those is marked careful */
        boolean careful;
        /** for this car only */
        private final int world = World.now();

        /** Still the same car, and not the demo any more or by now. */
        boolean counts() {
            return world == World.now();
        }

        Way(Book.Choice choice, String name, boolean file, String also) {
            this.choice = choice;
            this.name = name;
            this.file = file;
            this.also = also;
        }

        static Way to(Book.Choice c) {
            return new Way(c, c.name, false, "");
        }

        /** What is asked or said before he says yes. careful: what can happen with this option, "" = nothing. */
        String line(String careful) {
            return file ? FILE : choice != null ? careful.isEmpty() ? SAVED : careful : also.isEmpty() ? "The car gets back what it had before the first change." : "These go back with it: " + also + ".";
        }
    }

    static final String FILE = "This comes from a saved file. Is it from this car?", SAVED = "The old setting is saved first, so you can put it back.",
            AS_IT_WAS = "Something else (as it was)", KEY = "Now turn the key off for 10 seconds, then on.";

    final Book.Option option;
    private final SharedPreferences sp;
    private Job job;
    private int[] want, had;
    /** the job did not work, and what the car has now is being read, until this time at the latest; 0 = no */
    private long checks;
    private static final long CHECK_MS = 8000L;
    private String from = "";
    /** how the last change went, in words, or "" */
    String said = "";
    boolean changed;
    private boolean played;

    OptionSet(Book.Option option, SharedPreferences sp) {
        this.option = option;
        this.sp = sp;
    }

    /** Asks the car for it once more. */
    static void ask(Book.Option o) {
        if (Car.demoNow() || asked.containsKey(o.ask)) return;
        final Integer mine = ++questions;
        asked.put(o.ask, mine);
        askedAt.put(o.ask, android.os.SystemClock.elapsedRealtime());
        Asks.once(o.ask, new Asks.Heard() {
            @Override
            public void answer(String ask, int[] data, long at) {
                if (!mine.equals(asked.get(ask))) return;
                asked.remove(ask);
                no.remove(ask);
                blocks.put(ask, data);
            }

            @Override
            public void no(String ask, String why) {
                if (!mine.equals(asked.get(ask))) return;
                asked.remove(ask);
                no.put(ask, why);
                // what it had once is not what it has now
                blocks.remove(ask);
            }
        });
    }

    /** While a page shows it: asked again when nothing came, perhaps the key is on by now. */
    static void look(Book.Option o) {
        Long at = askedAt.get(o.ask);
        // no time yet: a new connection has begun since, or it was the demo until now
        if (!blocks.containsKey(o.ask) && (at == null || android.os.SystemClock.elapsedRealtime() - at >= AGAIN_MS)) ask(o);
    }

    /** Another connection may be another car. */
    static void forget() {
        odd.clear();
        blocks.clear();
        no.clear();
        asked.clear();
        askedAt.clear();
    }

    static int[] block(String ask, Book.Option o) {
        if (!Car.demoNow()) return blocks.get(ask);
        int[] b = pretend.get(o.id);
        if (b == null) pretend.put(o.id, b = o.with(new int[o.mask.length], Pretend.set(o)));
        return b;
    }

    /** What the car has, null = not known, or none of the choices. */
    static Book.Choice now(Book.Option o) {
        return o.now(block(o.ask, o));
    }

    /** The same in words. */
    static String word(Book.Option o) {
        Book.Choice c = now(o);
        int[] b = block(o.ask, o);
        return c != null ? c.name : b != null ? o.in(b) ? "Something else" : "Not in this car" : !no.containsKey(o.ask) ? Book.NONE : Same.isNoAnswer(no.get(o.ask)) ? "No answer" : "Not read";
    }

    /** Its block came with fewer bytes than the launcher knows: it can be read, but nothing is written into it. */
    static boolean onlyLook(Book.Option o) {
        int[] b = block(o.ask, o);
        return b != null && b.length != o.mask.length;
    }

    /** Why none of the choices has "Now" on it, or why none can be picked; "" = all is as usual. */
    static String why(Book.Option o) {
        String w = no.get(o.ask);
        // the reason is over: it is asked again in a moment
        if (w != null) return Said.over(w) ? "" : w;
        int[] b = block(o.ask, o);
        if (b == null) return "";
        if (!o.in(b)) return "The computer of this car has no such setting.";
        if (onlyLook(o)) return "You can only look at this one: this car keeps it in another form than the launcher can change.";
        return now(o) == null ? "What the car has now is none of these. It is saved before you change it." : "";
    }

    private static String bits(Book.Option o, int[] block) {
        StringBuilder b = new StringBuilder();
        for (int i = 0; i < o.mask.length; i++) b.append(Signals.hex(block[i] & o.mask[i]));
        return b.toString();
    }

    /** What it was before the first change, when that is something else than now; null = there is nothing to put back. */
    Way before() {
        int[] b = block(option.ask, option);
        if (b == null || b.length < option.mask.length) return null;
        if (Car.demoNow()) {
            // by its name: the book may have been read again since, and then its choices are other ones
            String was = pretended.get(option.id);
            for (Book.Choice c : option.choices) if (c.name.equals(was)) return c == option.now(b) ? null : Way.to(c);
            return null;
        }
        for (Setups.Before x : Setups.before(sp)) {
            if (!x.option.equals(option.id) || x.bits.length() != option.mask.length * 2 || x.bits.equals(bits(option, b))) continue;
            for (Book.Choice c : option.choices) if (bits(option, c.bits).equals(x.bits)) return new Way(c, c.name, x.fromFile, "");
            // none of the choices: only the block this radio has kept itself can bring that back
            int[] old = old(b);
            if (old != null && bits(option, old).equals(x.bits)) return whole(b, old, AS_IT_WAS);
        }
        int[] old = odd.contains(option.ask) ? old(b) : null;
        if (old == null) return null;
        Book.Choice c = option.now(old);
        return whole(b, old, c == null ? AS_IT_WAS : c.name + " (as it was)");
    }

    /** The whole block as it was before the first change of anything in it, when that is something else than now. */
    private int[] old(int[] now) {
        int[] old = CarOptions.old(option.ask.substring(0, 2) + " " + option.ask.substring(5));
        return old == null || old.length != now.length || Arrays.equals(old, now) ? null : old;
    }

    private Way whole(int[] now, int[] old, String name) {
        StringBuilder also = new StringBuilder();
        boolean careful = false;
        Book b = Tech2.book();
        // without the book nobody can say what else goes back with it
        if (b == null) return null;
        for (Book.Option o : b.options()) {
            if (o == option || !o.ask.equals(option.ask) || o.id.equals(option.id) || o.mask.length > now.length || bits(o, now).equals(bits(o, old))) continue;
            also.append(also.length() == 0 ? "" : ", ").append(o.name);
            careful |= o.careful;
        }
        Way w = new Way(null, name, false, also.toString());
        w.careful = careful;
        return w;
    }

    boolean busy() {
        return job != null || checks > 0;
    }

    /** One of its choices, or the way back, see before(). */
    void change(Way w) {
        // he has said yes to something about another car, or in the demo
        if (!w.counts()) return;
        if (w.choice != null) {
            change(w.choice);
            return;
        }
        int[] has = block(option.ask, option);
        if (busy() || Car.demoNow() || has == null || (want = old(has)) == null) return;
        said = "";
        changed = false;
        had = has;
        from = word(option);
        job = Job.begin(OptionJob.back(option.ask));
        look();
    }

    void change(Book.Choice c) {
        if (busy()) return;
        said = "";
        changed = false;
        int[] has = block(option.ask, option);
        if (has == null || has.length != option.mask.length) {
            said = "The car did not say what it has, so nothing was changed.";
            return;
        }
        had = has;
        want = option.with(has, c);
        from = word(option);
        if (Car.demoNow()) {
            if (!pretended.containsKey(option.id)) pretended.put(option.id, word(option));
            pretend.put(option.id, want);
            changed = played = true;
            said = "Changed, but only here: demo data is on.";
            return;
        }
        if (!Setups.keep(sp, option.id, bits(option, has), Kept.day())) {
            said = "The old setting can't be saved on the radio, so nothing was changed.";
            return;
        }
        job = Job.begin(new OptionJob(option.ask, option.mask, c.bits));
        look();
    }

    private final Said.Watch told = new Said.Watch(), key = new Said.Watch();

    /** As often as wanted while the page is there. */
    void look() {
        // "turn the key off, then on" counts until he has done it, and how it went for a while
        if (key.otherKey(changed ? KEY : "")) changed = false;
        if (told.over(busy() ? "" : said)) said = "";
        // what was only changed in the demo says nothing about the car that is there now
        if (played && !Car.demoNow()) {
            played = changed = false;
            said = "";
        }
        if (checks > 0) check();
        if (job == null || job.state < Job.DONE) return;
        boolean good = job.state == Job.DONE;
        said = job.said;
        OptionJob j = (OptionJob) job;
        job = null;
        // whatever is still on its way was asked before this
        asked.remove(option.ask);
        if (good) {
            // the block as the car has it now: another option in it may be another one than when this page came up
            if (j.has() != null) want = j.has();
            if (!j.wrote()) had = want;
            took();
            return;
        }
        // nobody knows what it has now
        checks = android.os.SystemClock.elapsedRealtime() + CHECK_MS;
        no.remove(option.ask);
        blocks.remove(option.ask);
        ask(option);
    }

    private void took() {
        odd.remove(option.ask);
        blocks.put(option.ask, want);
        if (Arrays.equals(want, had)) return;
        changed = true;
        ServiceLog.option(option.name, from, word(option));
        said = "Changed. The car confirmed it.";
    }

    /** What the car has after a change that did not work. */
    private void check() {
        int[] is = blocks.get(option.ask);
        boolean other = said.equals(OptionJob.OTHER);
        if (is == null) {
            if (!no.containsKey(option.ask) && android.os.SystemClock.elapsedRealtime() < checks) return;
            if (other) said = "The car did not take it, and does not say what it has now.";
        } else if (Arrays.equals(is, want)) took();
        else if (!Arrays.equals(is, had)) {
            odd.add(option.ask);
            said = "Not saved: the car has something else now." + (before() == null ? "" : " You can put it back.");
        } else if (other) said = "The car did not take it. Nothing was changed.";
        checks = 0;
    }

    void left(String why) {
        if (job != null) job.stop(why);
        look();
    }
}
