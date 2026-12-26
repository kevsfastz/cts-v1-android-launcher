package ctsv.dash;

import android.graphics.Canvas;

import java.util.ArrayList;
import java.util.List;

/** What can be reset or changed in one computer: the resets, and the options with what they are now. */
final class Tech2Setup extends Deck.Screen {
    private static final float STEP = 86f, H = 78f;
    private final String computer;
    private List<Object> what = new ArrayList<Object>();
    private Rows rows;
    private float at;

    Tech2Setup(String computer) {
        this.computer = computer;
    }

    /** Where a job begins: the tires have pages of their own for it. */
    static Deck.Screen job(JobRun.Kind k) {
        return k == JobRun.Kind.ROTATE ? new TireRotate() : k == JobRun.Kind.TEACH ? new TireTeach() : new Tech2Job(k);
    }

    @Override
    void build() {
        title = Tech2Computer.word(computer) + " setup";
        rows = new Rows();
        v.addView(rows, Ui.at(0f, 96f, 1024f, 416f));
        fill();
        rows.post(new Runnable() {
            @Override
            public void run() {
                if (rows != null) rows.to(at);
            }
        });
    }

    private Book book;

    private void fill() {
        Book b = Tech2.book();
        if (b == null) return;
        book = b;
        what = Tech2.setup(b, computer);
        for (Object o : what) if (o instanceof Book.Option) OptionSet.ask((Book.Option) o);
        sub = "Tap one to see what it does. Nothing starts yet.";
    }

    @Override
    void gone() {
        at = rows.getScrollY() / Ui.s;
    }

    @Override
    long look() {
        // the car has said its year since, or it is another one
        if (Tech2.book() != null && Tech2.book() != book) {
            rows.letGo();
            fill();
            rows.settle();
        }
        StringBuilder b = new StringBuilder();
        for (Object o : what) if (o instanceof Book.Option) {
            OptionSet.look((Book.Option) o);
            b.append(OptionSet.word((Book.Option) o)).append('|');
        }
        rows.show(b.toString() + what.size());
        return 300L;
    }

    /** The step-by-step jobs, of one computer or of all of them. */
    static final class Steps extends Deck.Screen {
        private static final float TOP = 96f;
        private final String computer;
        private List<JobRun.Kind> jobs;
        private Jobs list;
        private float at;

        Steps(String computer) {
            this.computer = computer;
            jobs = Tech2.jobs(computer);
            title = "Step by step";
            sub = "It tells you what to do, one step at a time. Nothing starts yet.";
        }

        @Override
        void build() {
            list = new Jobs();
            v.addView(list, Ui.at(0f, TOP, 1024f, 416f));
            final Jobs now = list;
            now.post(new Runnable() {
                @Override
                public void run() {
                    now.to(at);
                }
            });
        }

        @Override
        long look() {
            // which year it is may be known only now
            List<JobRun.Kind> l = Tech2.jobs(computer);
            if (!l.equals(jobs)) {
                list.letGo();
                jobs = l;
                list.settle();
                list.invalidate();
            }
            return 500L;
        }

        @Override
        void gone() {
            at = list.getScrollY() / Ui.s;
        }

        private final class Jobs extends Sheet.Roll {
            Jobs() {
                super(Steps.this.a);
                barX = 1000f;
            }

            @Override
            float high() {
                return 8f + jobs.size() * STEP + (jobs.size() > 4 ? 12f : 0f);
            }

            @Override
            void draw(Canvas c, float top, float bottom) {
                for (int i = Math.max(0, (int) ((top - 8f) / STEP)); i < jobs.size() && 8f + i * STEP < bottom; i++) {
                    float y = 8f + i * STEP;
                    Tech2Computer.row(c, y, H, jobs.get(i).name, 28f, jobs.get(i).does + ".", spot(40f, y, 944f, H, i));
                }
            }

            @Override
            void tapped(int i) {
                if (i < jobs.size()) deck.push(job(jobs.get(i)));
            }
        }
    }

    private final class Rows extends Sheet.Roll {
        Rows() {
            super(Tech2Setup.this.a);
            barX = 1000f;
        }

        @Override
        float high() {
            return 8f + what.size() * STEP + 12f;
        }

        @Override
        void draw(Canvas c, float top, float bottom) {
            for (int i = Math.max(0, (int) ((top - 8f) / STEP)); i < what.size() && 8f + i * STEP < bottom; i++) {
                float y = 8f + i * STEP;
                boolean down = spot(40f, y, 944f, H, i);
                Object o = what.get(i);
                if (o instanceof Book.Test) Tech2Computer.row(c, y, H, ((Book.Test) o).name, 28f, ((Book.Test) o).does, down);
                else {
                    Book.Option p = (Book.Option) o;
                    Ink.tile(c, 40f, y, 944f, H, down ? Ink.DOWN : Ink.PLAIN);
                    String now = Ink.cut(OptionSet.word(p), 22f, 300, 106, 420f);
                    Ink.right(c, now, 932f, y + 47f, 22f, 300, 106, Ink.VALUE);
                    Ink.fit(c, p.name, 70f, y + H / 2f + 9.5f, 28f, 20f, 300, 106, Ink.NAME, 932f - Ink.wide(now, 22f, 300, 106) - 30f - 70f);
                    Ink.chevron(c, 958f, y + H / 2f, 18f);
                }
            }
        }

        @Override
        void tapped(int i) {
            if (i >= what.size()) return;
            Object o = what.get(i);
            deck.push(o instanceof Book.Test ? new Tech2Test((Book.Test) o) : new Tech2Option((Book.Option) o));
        }
    }
}
