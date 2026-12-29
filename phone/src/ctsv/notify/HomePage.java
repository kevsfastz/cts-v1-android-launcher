package ctsv.notify;

import android.content.Intent;
import android.view.Gravity;
import android.view.HapticFeedbackConstants;
import android.view.MotionEvent;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.Space;

/** The car: what is open, fuel, range, battery and oil, where it is parked, and the five controls. */
final class HomePage extends MainActivity.Page {
    private static final int LOCK = 0, UNLOCK = 1, TRUNK = 2, WINDOWS = 3, SHOW = 4;

    private static final Seen NOTHING = new Seen();

    private FrameLayout all;
    private LinearLayout page, first, state, parked, waits, grid, controls;
    private Look.Line line;
    private Look.Text firstLine, stateWord, note, parkedAt, street, waitsFor, why, label;
    private View warn, firstLineRow, last;
    private CarView car;
    private final Look.Text[] value = new Look.Text[4], unit = new Look.Text[4];
    private final Round[] round = new Round[5];
    /** what the radio said to the last request, for a moment */
    private String said = "";
    private boolean saidBad;

    HomePage(MainActivity a) {
        super(a);
    }

    @Override
    View make() {
        page = k.column();
        page.setPadding(0, 0, 0, k.dp(14));

        LinearLayout top = k.column();
        top.setPadding(k.dp(24), 0, k.dp(24), 0);
        top.addView(k.title("CTS-V"), k.at(Look.FULL, Look.WRAP, 12));
        line = new Look.Line(k);
        top.addView(line, k.at(Look.FULL, 24, 2));
        firstLineRow = notYet();
        top.addView(firstLineRow, k.at(Look.FULL, 24, 2));
        page.addView(top);
        spare();

        LinearLayout middle = k.column();
        car = new CarView(k);
        middle.addView(car, k.at(Look.FULL, Look.WRAP, 8));
        state = k.row();
        state.setGravity(Gravity.CENTER);
        warn = k.icon(R.drawable.i_warn, 20, k.amber);
        LinearLayout.LayoutParams p = k.at(20, 20, 0);
        p.rightMargin = k.dp(8);
        state.addView(warn, p);
        stateWord = k.text("", 16, 24, 400, k.soft);
        state.addView(stateWord);
        state.setMinimumHeight(k.dp(28));
        middle.addView(state, k.at(Look.FULL, Look.WRAP, 4));
        note = k.text("", 13, 18, 400, k.dim);
        MainActivity.center(note);
        middle.addView(note, k.at(Look.FULL, Look.WRAP, 2));
        page.addView(middle);
        spare();

        page.addView(values());
        last = spare();
        page.addView(controls());
        first = first();
        page.addView(first);

        all = new FrameLayout(a);
        all.addView(MainActivity.scroll(page), new FrameLayout.LayoutParams(Look.FULL, Look.FULL));
        return all;
    }

    /** The height that is left over is shared by the gaps between the groups. */
    private View spare() {
        Space s = new Space(a);
        s.setMinimumHeight(k.dp(8));
        page.addView(s, new LinearLayout.LayoutParams(1, 0, 1f));
        return s;
    }

    private View notYet() {
        LinearLayout l = k.row();
        View dot = new View(a);
        dot.setBackground(k.shape(0, k.dim, 1.5f, 4));
        LinearLayout.LayoutParams p = k.at(8, 8, 0);
        p.rightMargin = k.dp(10);
        l.addView(dot, p);
        firstLine = k.text("Not set up yet", 16, 24, 400, k.soft);
        l.addView(firstLine);
        return l;
    }

    // ---------- the values ----------

    private View values() {
        grid = k.column();
        grid.setPadding(k.dp(24), 0, k.dp(24), 0);
        grid.addView(k.line(), k.at(Look.FULL, 1, 0));

        parked = k.row();
        LinearLayout l = k.column();
        parkedAt = k.text("", 13, 18, 400, k.dim);
        l.addView(parkedAt);
        street = k.text("", 17, 24, 400, k.text);
        l.addView(street);
        parked.addView(l, k.rest(Look.WRAP));
        parked.addView(new Look.Pill(k, "Directions", R.drawable.i_dir, 48, 15, 20).main(true).tap(() -> {
            Intent i = Body.directions(a);
            if (i != null) a.open(i);
        }), gap(k.at(Look.WRAP, 48, 0)));
        View forget = k.icon(R.drawable.i_close, 20, k.dim);
        forget.setPadding(k.dp(12), k.dp(14), 0, k.dp(14));
        forget.setClickable(true);
        forget.setContentDescription("Forget where it is parked");
        forget.setOnClickListener(v -> {
            Radio.forgetSpot();
            fill();
        });
        parked.addView(forget, k.at(32, 48, 0));
        parked.setMinimumHeight(k.dp(67));
        parked.setPadding(0, k.dp(8), 0, k.dp(8));
        grid.addView(parked, k.at(Look.FULL, Look.WRAP, 0));
        grid.addView(under(parked), k.at(Look.FULL, 1, 0));

        waits = k.row();
        l = k.column();
        l.addView(k.text("Goes to the radio next time", 13, 18, 400, k.dim));
        waitsFor = k.text("", 17, 24, 400, k.text);
        waitsFor.setSingleLine();
        waitsFor.setEllipsize(android.text.TextUtils.TruncateAt.END);
        l.addView(waitsFor);
        waits.addView(l, k.rest(Look.WRAP));
        LinearLayout.LayoutParams p = k.at(Look.WRAP, 48, 0);
        p.leftMargin = k.dp(14);
        waits.addView(new Look.Pill(k, "Cancel", 0, 48, 15, 20).tap(() -> Radio.hold(null)), p);
        waits.setMinimumHeight(k.dp(67));
        grid.addView(waits, k.at(Look.FULL, Look.WRAP, 0));
        grid.addView(under(waits), k.at(Look.FULL, 1, 0));

        String[] name = {"Fuel", "Range", "Battery", "Oil life"}, u = {"%", "mi", "V", "%"};
        for (int r = 0; r < 2; r++) {
            LinearLayout two = k.row();
            for (int i = r * 2; i < r * 2 + 2; i++) {
                LinearLayout cell = k.column();
                cell.addView(k.text(name[i], 13, 16, 400, k.dim), k.at(Look.WRAP, Look.WRAP, 11));
                LinearLayout v = new LinearLayout(a);
                value[i] = k.spaced(k.text("--", 34, 40, 300, k.strong), 0.006f);
                unit[i] = k.text(u[i], 15, 22, 400, k.dim);
                v.addView(value[i]);
                LinearLayout.LayoutParams q = k.at(Look.WRAP, Look.WRAP, 0);
                q.leftMargin = k.dp(6);
                v.addView(unit[i], q);
                cell.addView(v);
                Space s = new Space(a);
                cell.addView(s, new LinearLayout.LayoutParams(1, 0, 1f));
                cell.addView(k.line(), k.at(Look.FULL, 1, 0));
                cell.setMinimumHeight(k.dp(76));
                LinearLayout.LayoutParams c = new LinearLayout.LayoutParams(0, Look.WRAP, 1f);
                if (i % 2 == 1) c.leftMargin = k.dp(20);
                two.addView(cell, c);
            }
            grid.addView(two);
        }
        return grid;
    }

    private LinearLayout.LayoutParams gap(LinearLayout.LayoutParams p) {
        p.leftMargin = k.dp(10);
        return p;
    }

    /** the line under a row that is not always there: it comes and goes with it */
    private View under(final View row) {
        View v = k.line();
        row.setTag(v);
        return v;
    }

    private static void show(View row, boolean yes) {
        MainActivity.show(row, yes);
        MainActivity.show((View) row.getTag(), yes);
    }

    // ---------- the controls ----------

    private View controls() {
        controls = k.column();
        LinearLayout head = k.row();
        head.setPadding(k.dp(24), 0, k.dp(24), 0);
        label = k.text("Controls", 13, 20, 400, k.dim);
        head.addView(label);
        why = k.text("", 13, 20, 500, k.text);
        why.setGravity(Gravity.END);
        head.addView(why, k.rest(Look.WRAP));
        controls.addView(head, k.at(Look.FULL, Look.WRAP, 0));

        LinearLayout l = new LinearLayout(a);
        l.setPadding(k.dp(20), 0, k.dp(20), 0);
        round[LOCK] = new Round(k, R.drawable.c_lock, "Lock", false, () -> ask(LOCK, Radio.LOCK));
        round[UNLOCK] = new Round(k, R.drawable.c_unlock, "Unlock", true, () -> ask(UNLOCK, Radio.UNLOCK));
        round[TRUNK] = new Round(k, R.drawable.c_trunk, "Trunk", true, () -> ask(TRUNK, Radio.TRUNK));
        round[WINDOWS] = new Round(k, R.drawable.c_window, "Windows", true, this::openSheet);
        round[SHOW] = new Round(k, R.drawable.c_lamp, "Light show", false, () -> a.go(MainActivity.LIGHTS));
        boolean narrow = a.getResources().getConfiguration().screenWidthDp < 390;
        for (int i = 0; i < 5; i++) {
            if (i > 0 && !narrow) l.addView(new Space(a), new LinearLayout.LayoutParams(0, 1, 1f));
            l.addView(round[i], narrow ? k.rest(78) : k.at(68, 78, 0));
        }
        controls.addView(l, k.at(Look.FULL, Look.WRAP, 12));
        return controls;
    }

    private final Runnable quiet = new Runnable() {
        @Override
        public void run() {
            said = "";
            fill();
        }
    };

    /** What the radio said, in the line over the controls. */
    private void say(String s, boolean bad) {
        said = s;
        saidBad = bad;
        a.h.removeCallbacks(quiet);
        a.h.postDelayed(quiet, 4000);
        fill();
    }

    private void ask(final int which, String name) {
        Radio.ask(name, null, (how, no) -> {
            if (how.equals(Radio.SENT)) round[which].say("Sent", k.soft, true, 2000);
            else if (how.equals(Radio.YES)) say("The car answered", false);
            else if (how.equals(Radio.SILENT) || how.equals(Radio.NOTHING)) {
                round[which].say("No answer", k.amber, false, 3000);
                say(no.isEmpty() ? Words.NO_ANSWER : no, true);
            } else say(no.isEmpty() ? "It didn't work. Try again." : no, true);
        });
    }

    // ---------- the windows ----------

    /** nobody has touched the sheet for so long: it goes, so no pocket finds it open */
    private static final long SHEET_MS = 20000L;

    private FrameLayout sheet;
    private Look.Text sheetSays, swapped;
    private final Look.Text[] way = new Look.Text[2];
    private String windows = "";

    boolean sheetUp() {
        return sheet != null && sheet.getVisibility() == View.VISIBLE;
    }

    private void openSheet() {
        if (sheet == null) makeSheet();
        windows = "";
        sheet.setVisibility(View.VISIBLE);
        sheet.setAlpha(0f);
        sheet.animate().alpha(1f).setDuration(150);
        fill();
        a.backs();
        used();
    }

    private final Runnable unused = new Runnable() {
        @Override
        public void run() {
            // while they move there is a Stop on it
            if (Radio.moves()) used();
            else closeSheet();
        }
    };

    private void used() {
        a.h.removeCallbacks(unused);
        a.h.postDelayed(unused, SHEET_MS);
    }

    private void closeSheet() {
        a.h.removeCallbacks(unused);
        Radio.halt();
        if (sheetUp()) sheet.setVisibility(View.GONE);
        a.backs();
    }

    private void makeSheet() {
        sheet = new FrameLayout(a);
        sheet.setBackgroundColor(k.page & 0xffffff | 0xb3000000);
        sheet.setOnClickListener(v -> closeSheet());
        LinearLayout l = k.column();
        l.setBackgroundColor(k.page);
        l.setClickable(true);
        l.addView(k.line(), k.at(Look.FULL, 1, 0));
        LinearLayout in = k.column();
        in.setPadding(k.dp(24), k.dp(20), k.dp(24), k.dp(8));
        in.addView(k.spaced(k.text("Windows", 20, 28, 400, k.strong), 0.01f));
        in.addView(k.text("One tap goes all the way. Tap again to stop.", 14, 20, 400, k.dim), k.at(Look.FULL, Look.WRAP, 6));
        // it stays there whatever else is said: nobody has seen yet which way they go
        swapped = k.text("Not tried on every car yet: up and down may be swapped.", 14, 20, 400, k.text);
        in.addView(swapped, k.at(Look.FULL, Look.WRAP, 4));
        LinearLayout two = new LinearLayout(a);
        two.setGravity(Gravity.CENTER);
        for (int i = 0; i < 2; i++) {
            final boolean up = i == 1;
            final Look.Text b = way[i] = k.spaced(k.text(up ? "All up" : "All down", 24, 32, 300, k.strong), 0.011f);
            b.setGravity(Gravity.CENTER);
            b.setBackground(k.shape(k.fill, k.edge, 1.5f, 72));
            b.setClickable(true);
            b.setOnTouchListener(new Tap(up, b));
            // for a screen reader: its double tap is meant
            b.setOnClickListener(v -> {
                if (Radio.moves()) Radio.halt();
                else if (can) move(b, up);
                fill();
            });
            LinearLayout.LayoutParams p = k.at(144, 144, 0);
            if (i == 1) p.leftMargin = k.dp(28);
            two.addView(b, p);
        }
        in.addView(two, k.at(Look.FULL, Look.WRAP, 24));
        sheetSays = k.text("", 14, 20, 400, k.dim);
        MainActivity.center(sheetSays);
        sheetSays.setMinHeight(k.dp(40));
        in.addView(sheetSays, k.at(Look.FULL, Look.WRAP, 20));
        in.addView(k.word("Done", this::closeSheet), k.at(Look.FULL, 48, 4));
        l.addView(in);
        all.addView(sheet, new FrameLayout.LayoutParams(Look.FULL, Look.FULL));
        sheet.addView(l, new FrameLayout.LayoutParams(Look.FULL, Look.WRAP, Gravity.BOTTOM));
    }

    /** the radio would move them now */
    private boolean can;

    /** Stop works at the touch: it should not wait for anything. To move them takes a tap: down and up again on the same button. */
    private final class Tap implements View.OnTouchListener {
        private final boolean up;
        private final Look.Text b;
        private boolean on;

        Tap(boolean up, Look.Text b) {
            this.up = up;
            this.b = b;
        }

        @Override
        public boolean onTouch(View v, MotionEvent e) {
            used();
            switch (e.getActionMasked()) {
                case MotionEvent.ACTION_DOWN:
                    on = !Radio.moves();
                    if (!on) Radio.halt();
                    break;
                case MotionEvent.ACTION_MOVE:
                    if (e.getX() < 0 || e.getY() < 0 || e.getX() > v.getWidth() || e.getY() > v.getHeight()) on = false;
                    return true;
                case MotionEvent.ACTION_UP:
                    if (on && can && !Radio.moves()) move(b, up);
                    on = false;
                    break;
                default:
                    on = false;
            }
            fill();
            return true;
        }
    }

    private void move(View b, final boolean up) {
        windows = "";
        pressed = up ? 1 : 0;
        b.performHapticFeedback(HapticFeedbackConstants.CONFIRM);
        Radio.windows(up, (how, no) -> {
            if (how.equals(Radio.SENT)) windows = "Sent";
            else if (how.equals(Radio.YES)) windows = "The car answered";
            else windows = no.isEmpty() ? Words.NO_ANSWER : no;
            windowsBad = !how.equals(Radio.SENT) && !how.equals(Radio.YES);
            lit();
            fill();
        });
    }

    private boolean windowsBad;
    private int pressed;

    /** The one that moves them now has the color, and says what the next tap does. */
    private void lit() {
        for (int i = 0; i < 2; i++) {
            boolean on = Radio.moves() && i == pressed;
            way[i].say(on ? "Stop" : i == 1 ? "All up" : "All down");
            way[i].setBackground(k.shape(on ? k.live : k.fill, on ? k.accent : k.edge, 1.5f, 72));
        }
    }

    @Override
    boolean back() {
        if (!sheetUp()) return false;
        closeSheet();
        return true;
    }

    @Override
    void shown() {
        Body.street(a);
    }

    @Override
    void left() {
        closeSheet();
    }

    // ---------- the first start ----------

    private LinearLayout first() {
        LinearLayout l = k.column();
        l.setPadding(k.dp(24), 0, k.dp(24), 0);
        l.addView(k.text("This phone does not know your car yet.", 24, 32, 300, k.strong), k.at(Look.FULL, Look.WRAP, 6));
        l.addView(k.text("Connect it to the radio once. After that you see fuel, battery and what is open here, and this phone's messages show on the radio.",
                16, 24, 400, k.soft), k.at(Look.FULL, Look.WRAP, 10));
        l.addView(new Look.Pill(k, "Set up", 0, 56, 17, 22).main(true).tap(() -> a.go(MainActivity.SETUP)), k.at(Look.FULL, 56, 24));
        Look.Text t = k.text("Four steps, about two minutes. No account.", 14, 20, 400, k.dim);
        MainActivity.center(t);
        l.addView(t, k.at(Look.FULL, Look.WRAP, 14));
        return l;
    }

    // ---------- filled ----------

    @Override
    void fill() {
        // paired by the version of before: it was here already, and only has to hear from the radio once more
        boolean known = Radio.paired(), waiting = known && !Radio.known();
        MainActivity.show(line, known);
        MainActivity.show(firstLineRow, !known);
        MainActivity.show(state, known);
        MainActivity.show(grid, known);
        MainActivity.show(last, known);
        MainActivity.show(controls, known);
        MainActivity.show(first, !known);
        if (!known) {
            MainActivity.show(note, false);
            car.set(null, false);
            return;
        }
        boolean here = Radio.here(), live = Radio.live();
        // while the car sleeps the radio has nothing new: what it said last stands there as last known
        // a radio of before says nothing about the car: what another one said is not from now
        Seen now = Radio.now(), s = live ? now : Radio.old() ? NOTHING : Radio.last();
        line.set(Words.how(now, Radio.not("lock")));

        String open = Words.open(s.open);
        boolean lamps = open.isEmpty() && live && s.lamps && s.how.equals(Seen.PARKED), bad = !open.isEmpty() || lamps;
        car.set(Words.picture(s.open), here || Radio.old());
        stateWord.say(!open.isEmpty() ? open : lamps ? "Headlights are on" : Words.closed(s.named, !live));
        stateWord.color(bad ? k.amber : k.soft);
        stateWord.setTypeface(k.font(bad ? 500 : 400));
        MainActivity.show(warn, bad);
        // connected, and the car says nothing: these are not from now
        boolean before = here && !live && s.at > 0;
        MainActivity.show(note, before || !here && !open.isEmpty() && s.at > 0);
        if (before) note.say("Last seen " + Words.when(s.at, System.currentTimeMillis()));
        else if (note.getVisibility() == View.VISIBLE) note.say("Seen at " + Words.clock(s.at) + ". It can only be closed at the car.");
        if (waiting) {
            stateWord.say(Server.wrong ? "The codes don't match." : "Paired. Waiting for the radio.");
            MainActivity.show(note, true);
            note.say(Server.wrong ? "Open Set up and type the one on the radio." : SetupPage.open(a) ? "One step is left. Open Set up." : "It connects when the car is on and both are on the same Wi-Fi.");
        }

        boolean spot = !here && !Radio.old() && !Double.isNaN(Radio.lat);
        show(parked, spot);
        if (spot) {
            boolean street = !Radio.street.isEmpty();
            String when = Words.when(Radio.spotAt, System.currentTimeMillis());
            parkedAt.say(Radio.near ? "Not exact, " + when : street ? "Parked" : Character.toUpperCase(when.charAt(0)) + when.substring(1));
            this.street.say(street ? Radio.street : Radio.near ? "Near here" : "Parked");
            // it came in while the owner is looking
            Body.street(a);
        }
        Place p = Radio.place();
        show(waits, p != null);
        if (p != null) waitsFor.say(p.name);

        String[] v = {Seen.whole(s.fuel), s.distance(), Seen.tenth(s.volts), Seen.whole(s.oil)}, amber = {"fuel", "", "volts", "oil"};
        for (int i = 0; i < 4; i++) {
            value[i].say(v[i]);
            value[i].color(s.amber.contains(amber[i]) && !v[i].equals("--") ? k.amber : live ? k.strong : k.soft);
        }
        unit[1].say(s.unit());
        fillControls(here, now);
    }

    private void fillControls(boolean here, Seen now) {
        String lock = Radio.not("lock"), doors = Radio.not("doors"), windows = Radio.not("windows");
        round[LOCK].can(lock == null);
        round[UNLOCK].can(doors == null);
        round[TRUNK].can(doors == null);
        round[WINDOWS].can(windows == null);
        // its page says why when only this is not possible
        round[SHOW].can(lock == null || Radio.showing() >= 0);
        String no = Radio.old() ? "The radio needs the new version" : lock != null ? lock
                : doors != null ? now.how.equals(Seen.DRIVING) ? doors : "Unlock, trunk and windows: in a moment"
                : windows != null ? "Windows: " + windows.substring(0, 1).toLowerCase(java.util.Locale.US) + windows.substring(1) : "";
        String s = said.isEmpty() ? no : said;
        why.say(s);
        why.color(!said.isEmpty() && saidBad ? k.amber : k.text);
        // a long reason gets the whole line
        boolean fits = s.length() < 42;
        MainActivity.show(label, fits);
        why.setGravity(fits ? Gravity.END : Gravity.START);
        if (!sheetUp()) return;
        // the button stays a button for as long as something moves: it is the one that stops it
        can = windows == null;
        for (Look.Text t : way) t.setAlpha(can || Radio.moves() ? 1f : 0.35f);
        // while they move it is about that, not about why they could not be moved
        String stops = Radio.moves() ? null : windows;
        MainActivity.show(swapped, now.untried);
        sheetSays.say(stops != null ? stops : this.windows);
        boolean trouble = stops != null || windowsBad && !this.windows.isEmpty();
        sheetSays.color(trouble ? k.amber : k.dim);
        lit();
    }
}
