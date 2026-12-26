package ctsv.notify;

import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Intent;
import android.view.Gravity;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.LinearLayout;

import java.util.ArrayList;

/** The car's trouble codes as the radio read them last, to copy or to send to somebody. Clearing them stays on the radio. */
final class CodesPage extends MainActivity.Page {
    /** read again when the page is opened and they are older than this */
    private static final long AGAIN_MS = 10000L;

    private Look.Line line;
    private Look.Text trouble, emptyTitle, emptyText;
    private LinearLayout list, empty;
    private View tick, foot, scroll;
    private CodeList shown;
    private boolean shownNow, asked, due;
    /** why the last request came to nothing */
    private String no = "";

    CodesPage(MainActivity a) {
        super(a);
    }

    @Override
    View make() {
        FrameLayout f = new FrameLayout(a);
        LinearLayout l = k.column();
        l.setPadding(k.dp(24), 0, k.dp(24), 0);
        l.addView(k.title("Codes"), k.at(Look.FULL, Look.WRAP, 12));
        line = new Look.Line(k);
        l.addView(line, k.at(Look.FULL, 24, 2));
        trouble = k.text("", 13, 18, 400, k.dim);
        l.addView(trouble, k.at(Look.FULL, Look.WRAP, 6));
        list = k.column();
        l.addView(list);
        android.widget.ScrollView s = MainActivity.scroll(l);
        s.setPadding(0, 0, 0, k.dp(16 + 48 + 16));
        scroll = s;
        f.addView(s, new FrameLayout.LayoutParams(Look.FULL, Look.FULL));

        empty = k.column();
        empty.setGravity(Gravity.CENTER_HORIZONTAL);
        empty.setPadding(k.dp(24), 0, k.dp(24), 0);
        tick = k.tick(72, 34);
        empty.addView(tick, k.at(72, 72, 0));
        emptyTitle = k.title("");
        MainActivity.center(emptyTitle);
        empty.addView(emptyTitle, k.at(Look.FULL, Look.WRAP, 22));
        emptyText = k.text("", 17, 25, 400, k.soft);
        MainActivity.center(emptyText);
        empty.addView(emptyText, k.at(Look.FULL, Look.WRAP, 10));
        FrameLayout.LayoutParams p = new FrameLayout.LayoutParams(Look.FULL, Look.WRAP);
        p.topMargin = k.dp(250);
        f.addView(empty, p);

        LinearLayout two = k.row();
        two.setPadding(k.dp(24), k.dp(12), k.dp(24), k.dp(16));
        two.setBackgroundColor(k.page);
        two.addView(new Look.Pill(k, "Copy", R.drawable.i_copy, 48, 16, 8).tap(this::copy), k.rest(48));
        LinearLayout.LayoutParams q = k.rest(48);
        q.leftMargin = k.dp(12);
        two.addView(new Look.Pill(k, "Share", R.drawable.i_share, 48, 16, 8).tap(this::share), q);
        foot = two;
        f.addView(two, new FrameLayout.LayoutParams(Look.FULL, Look.WRAP, Gravity.BOTTOM));
        return f;
    }

    private void copy() {
        CodeList l = Radio.codes();
        if (l == null) return;
        // Android says by itself that it was copied
        a.getSystemService(ClipboardManager.class).setPrimaryClip(ClipData.newPlainText("Trouble codes", l.text()));
    }

    private void share() {
        CodeList l = Radio.codes();
        if (l != null) a.open(Intent.createChooser(new Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, l.text()), null));
    }

    @Override
    void shown() {
        due = true;
        fill();
    }

    /** Opening the page reads them once, as on the radio: at once, or as soon as the car is there. */
    private void read() {
        if (!due || !Radio.live()) return;
        due = false;
        long old = Radio.codesAge();
        if (asked || old >= 0 && old < AGAIN_MS) return;
        asked = true;
        no = "";
        Radio.ask(Radio.CODES, null, (how, why) -> {
            if (how.equals(Radio.SENT)) return;
            asked = false;
            if (!how.equals(Radio.YES)) no = why.isEmpty() ? "Couldn't read the codes. Try again." : why;
            fill();
        });
    }

    @Override
    void fill() {
        read();
        CodeList l = Radio.old() ? null : Radio.codes();
        long wall = System.currentTimeMillis();
        boolean fresh = l != null && Radio.codesNow();
        String read = l == null ? "" : fresh ? "Read just now" : "Read " + Words.when(l.at, wall);
        if (Radio.old()) line.set("");
        else line.set(Radio.here(), Radio.here() ? "Connected" : "Not connected", asked ? "Reading..." : read);
        boolean none = l == null || l.none();
        trouble.say(!no.isEmpty() ? no : none || l.lost <= 0 ? "" : l.lost == 1 ? "One more code came in that this app can't read." : l.lost + " more codes came in that this app can't read.");
        MainActivity.show(trouble, trouble.length() > 0 && !asked);
        MainActivity.show(scroll, true);
        MainActivity.show(empty, none);
        MainActivity.show(foot, !none);
        if (none) {
            // a list that did not come, or that nobody here can read, is not a car without codes
            boolean broken = l != null && l.lost != 0, good = l != null && l.answered > 0 && !broken;
            MainActivity.show(tick, good);
            emptyTitle.say(good ? "No codes" : l == null ? "Not read yet" : broken ? "Not readable" : "No answer");
            emptyText.say(Radio.old() ? "With the new version on the radio they show here." : l == null ? "Codes are read while the car is on."
                    : broken ? "This app can't read what the radio sent. Look at Troubleshooting on the radio." : !good ? "None of the car's computers answered. Turn the key on and try again."
                    : l.answered + " of the car's computers answered.\n" + (fresh ? "None of them has a code stored." : "None of them had a code stored then.")
                    + (l.silent.isEmpty() ? "" : "\n\n" + l.noAnswer()));
            list.removeAllViews();
            shown = null;
            return;
        }
        if (l == shown && fresh == shownNow) return;
        shown = l;
        shownNow = fresh;
        list.removeAllViews();
        // the phone never says "now" about something it only heard earlier
        part(fresh ? "Now" : "When last read", fresh ? "The car reports these right now." : "The car reported these at " + Words.clock(l.at) + ".", l.now, true);
        part(fresh ? "From before" : "Before that", fresh ? "Stored in the car. Not happening now." : "Stored in the car. Were not happening then.", l.before, false);
        if (!l.silent.isEmpty()) list.addView(k.text(l.noAnswer(), 13, 18, 400, k.dim), k.at(Look.FULL, Look.WRAP, 18));
    }

    private void part(String title, String means, ArrayList<CodeList.Code> codes, boolean now) {
        if (codes.isEmpty()) return;
        LinearLayout head = k.row();
        head.addView(k.text(title, 15, 18, 500, k.text), k.rest(Look.WRAP));
        head.addView(k.text(Integer.toString(codes.size()), 13, 18, 400, k.dim));
        list.addView(head, k.at(Look.FULL, Look.WRAP, 22));
        list.addView(k.text(means, 13, 18, 400, k.dim));
        list.addView(k.line(), k.at(Look.FULL, 1, 6));
        for (CodeList.Code c : codes) {
            LinearLayout row = new LinearLayout(a);
            row.setBaselineAligned(false);
            row.setPadding(0, k.dp(13), 0, k.dp(13));
            View dot = new View(a);
            dot.setBackground(now ? k.shape(k.amber, 0, 0, 5) : k.shape(0, k.dim, 1.5f, 5));
            row.addView(dot, k.at(9, 9, 8));
            LinearLayout words = k.column();
            words.addView(k.text(c.part.isEmpty() ? c.words : c.part, 17, 24, 400, now ? k.text : k.soft));
            if (!c.means.isEmpty()) words.addView(k.text(c.means, 14, 20, 400, k.soft), k.at(Look.FULL, Look.WRAP, 3));
            words.addView(k.spaced(k.text(c.number + "  " + c.computer + (c.part.isEmpty() ? "" : "\n" + c.words), 13, 18, 400, k.dim), 0.023f), k.at(Look.FULL, Look.WRAP, 4));
            LinearLayout.LayoutParams p = k.rest(Look.WRAP);
            p.leftMargin = k.dp(14);
            row.addView(words, p);
            list.addView(row);
            list.addView(k.line(), k.at(Look.FULL, 1, 0));
        }
    }
}
