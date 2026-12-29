package ctsv.dash;

import android.graphics.Canvas;

import java.util.List;

/** One computer of the car: what it measures, its codes, its tests, and what can be reset, taught or changed in it. */
final class Tech2Computer extends Deck.Screen {
    private static final int JOBS = 4;
    private static final String[] NAME = {"Live data", "Codes", "Tests", "Setup", "Step by step"};
    private final String computer;
    private final int[] many = new int[5];
    /** the rows from top to bottom: with steps they come before Setup */
    private final int[] rows;
    private String line = "";
    private Tech2.State state = new Tech2.State();
    private Book book;

    Tech2Computer(String computer) {
        this.computer = computer;
        many[JOBS] = Tech2.jobs(computer).size();
        rows = many[JOBS] > 0 ? new int[]{0, 1, 2, JOBS, 3} : new int[]{0, 1, 2, 3};
    }

    /** The word in front of "live data", "codes" and so on. */
    static String word(String computer) {
        return computer.equals("28") ? "Brake" : computer.equals("86") ? "Key fob and tire" : computer.equals("A6") ? "Seat" : name(computer);
    }

    static String name(String computer) {
        Book b = Tech2.book();
        String n = b == null ? "" : Tech2.name(b, computer);
        if (n.isEmpty()) n = Codes.name(computer);
        return n;
    }

    @Override
    long look() {
        Book b = Tech2.book();
        title = name(computer);
        sub = Tech2.about(computer);
        state = Tech2.state(computer);
        if (b != null && b != book) {
            book = b;
            List<Object> setup = Tech2.setup(b, computer);
            many[0] = Tech2.values(b, computer).size();
            many[2] = Tech2.tests(b, computer).size();
            many[3] = setup.size();
            line = Tech2.setupLine(setup);
        }
        many[1] = state.codes;
        Tech2.readCodes(false);
        Book.Computer gm = book == null ? null : book.computer(computer);
        // the last row stands where this stands on the others
        note = many[JOBS] > 0 && gm != null ? "GM calls it the " + gm.gm : "";
        // two names and their short ones are more than there is room for
        if (note.contains(") and ")) note = note.replaceAll(" \\([A-Z]+\\)", "");
        return 300L;
    }

    @Override
    String now() {
        return java.util.Arrays.toString(many) + state.kind + line;
    }

    private boolean can(int i) {
        return i == 1 || many[i] > 0;
    }

    /** A row with a name, a line under it, and a chevron at its end. */
    static void row(Canvas c, float y, float high, String name, float size, String line, boolean down) {
        row(c, y, high, name, size, line, down, true);
    }

    private static void row(Canvas c, float y, float high, String name, float size, String line, boolean down, boolean opens) {
        Ink.tile(c, 40f, y, 944f, high, down ? Ink.DOWN : Ink.PLAIN);
        if (line.isEmpty()) Ink.left(c, name, 70f, y + high / 2f + size * 0.34f, size, 300, 106, Ink.NAME);
        else {
            // in a lower row both stand a little closer
            float up = (78f - high) * 0.5f;
            Ink.fit(c, name, 70f, y + 34f - up * 0.8f, size, 20f, 300, 106, Ink.NAME, 820f);
            Ink.fit(c, line, 70f, y + 61f - up * 1.3f, 20f, 18f, 300, 100, Ink.QUIET, 820f);
        }
        if (opens) Ink.chevron(c, 958f, y + high / 2f, 18f);
    }

    @Override
    void draw(Canvas c) {
        String[] lines = {"Live readings", "Trouble codes in plain words", "Turn a part on to see if it works", line, Tech2.jobsLine(Tech2.jobs(computer))};
        if (computer.equals("58")) lines[0] = lines[2] = "The airbag computer is only asked for its codes";
        boolean five = rows.length > 4;
        float top = five ? 100f : 104f, step = five ? 82f : 86f, H = five ? 75f : 78f;
        for (int k = 0; k < rows.length; k++) {
            int i = rows[k];
            float y = top + k * step;
            boolean can = can(i);
            if (!can) c.saveLayerAlpha(40f, y, 984f, y + H, Tech2Start.PALE);
            row(c, y, H, NAME[i], five ? 28f : 30f, lines[i], can && body.spot(40f, y, 944f, H, i), can);
            boolean codes = i == 1 && state.kind >= Tech2.BEFORE;
            if (many[i] > 0 || (i == 1 && state.kind == Tech2.NONE)) {
                String n = String.valueOf(many[i]);
                Ink.right(c, n, 932f, y + 49f, 30f, 300, 118, codes ? Ui.WHITE : Ink.VALUE);
                if (codes) Ink.state(c, 932f - Ink.wide(n, 30f, 300, 118) - 18f, y + H / 2f, state.kind == Tech2.NOW, 7f);
            }
            if (!can) c.restore();
        }
        Book.Computer b = book == null ? null : book.computer(computer);
        // "GM calls it the Radio" says nothing
        if (b != null && !five && !b.gm.equalsIgnoreCase(b.name)) Ink.fit(c, "GM calls it the " + b.gm + ".", 40f, 484f, 20f, 18f, 300, 100, Ink.QUIET, 944f);
    }

    @Override
    void tapped(int i) {
        deck.push(i == 0 ? new Tech2Live(computer, null) : i == 1 ? new Tech2Codes(computer) : i == 2 ? new Tech2Test.All(computer) : i == JOBS ? new Tech2Setup.Steps(computer) : new Tech2Setup(computer));
    }
}
