package ctsv.dash;

import java.util.Arrays;

/**
 * The four sensor numbers get other places, or the ones of before go back: what the page shows before it, during it and afterwards. All
 * of the writing, and putting back what was only half written, is up to RotateJob. Main thread only, no Android in here.
 */
final class TireSwap {
    /** where the wheel on each place came from; null = the old numbers go back */
    private final int[] from;
    private String[] old;
    /** the old numbers came with a saved file, and he has not said yet that they are from this car */
    boolean file;
    final Tires.Ids ids = new Tires.Ids();
    private Job job;
    private boolean read;
    private String said = "";

    TireSwap(int[] from, String[] old, boolean file) {
        this.from = from;
        this.old = old;
        this.file = file;
    }

    boolean busy() {
        return job != null && job.state < Job.DONE;
    }

    /** It was tried, and is over. */
    boolean over() {
        return job != null && !busy();
    }

    boolean good() {
        return over() && job.state == Job.DONE;
    }

    /** What the car has, or had before the change that broke off half way: the places are counted from those. */
    private String[] base() {
        return ids.id != null && TireIds.half(ids.id) ? TireIds.old() : ids.id;
    }

    /** The four as they would be. */
    private String[] after() {
        if (from == null) return old;
        String[] b = base();
        if (b == null) return null;
        String[] n = new String[4];
        for (int i = 0; i < 4; i++) n[i] = b[from[i]];
        return n;
    }

    /** The four on the page: how they would be, and after it what the car has. */
    String[] shows() {
        return over() ? ids.id : after();
    }

    private static boolean twice(String[] id) {
        for (int i = 0; i < 4; i++) for (int k = 0; k < i; k++) if (id[i].equals(id[k])) return true;
        return false;
    }

    /** Two wheels with one number: nobody can say any more which is where. */
    private boolean lost() {
        String[] b = base();
        return from != null && b != null && twice(b);
    }

    boolean can() {
        return after() != null && !lost();
    }

    /** "Change it", or "Try again": the same once more, RotateJob knows what it had begun with. */
    void write() {
        ids.look();
        if (busy() || !can()) return;
        if (Car.demoNow()) {
            said = "Demo data is on: nothing goes to the car.";
            return;
        }
        if (file) {
            Kept.trust(old);
            file = false;
        }
        // what "back" means may be something else after one that broke off: then he sees the numbers first
        String[] is = from != null ? null : TireIds.old();
        if (is != null && !Arrays.equals(is, old)) {
            old = is;
            job = null;
            return;
        }
        read = false;
        job = Job.begin(from == null ? RotateJob.back() : new RotateJob(from));
    }

    void left(String why) {
        if (busy()) job.stop(why);
    }

    /** As often as wanted. */
    void look() {
        if (over() && !read) {
            read = true;
            ids.anew();
        }
        ids.look();
    }

    /** LINK's jobs call the button by its first name. */
    static String words(String said) {
        return said.replace("\"Put back\" writes them again.", "Undo puts them back.").replace("\"Put back\" writes them.", "Undo puts them back.");
    }

    /** The message line. */
    String note() {
        return busy() ? job.todo : Car.demoNow() ? said : job == null && ids.id == null ? ids.why : "";
    }

    String big() {
        return good() ? "The car knows it now" : over() ? "It did not work" : file ? "Are they from this car?" : lost() ? "Two wheels have the same number" : "Is this right?";
    }

    /** Under the four numbers. */
    String line() {
        if (over()) return words(job.said);
        if (file) return Kept.FILE;
        if (lost()) return "Undo the last change, or teach the sensors again.";
        return "The old sensor numbers are saved first, so you can put them back.";
    }

    /** Next to the number of this place. */
    String was(int place) {
        return from == null || over() ? "" : from[place] == place ? "stays there" : "was at the " + Tires.NAME[from[place]].toLowerCase(java.util.Locale.US);
    }
}
