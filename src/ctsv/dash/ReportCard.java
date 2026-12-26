package ctsv.dash;

import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.text.InputType;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.inputmethod.EditorInfo;
import android.view.inputmethod.InputMethodManager;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.List;

/** "Report a problem": what does not work, in the driver's words, everything that is sent with it, and the code afterwards. */
final class ReportCard extends FrameLayout {
    private final LauncherActivity a;
    private final Runnable closed;
    private final EditText said;
    private final Parts.Name name;
    /** one for the whole card: sent again, because the answer got lost, it is still the same report */
    private final String code = Report.code();
    private final TextView words, what;
    private final Widgets.Pill send, cancel;
    private boolean busy;
    /** what is shown is what is sent */
    private String about;

    ReportCard(LauncherActivity act, Runnable onClosed) {
        super(act);
        a = act;
        closed = onClosed;
        setBackgroundColor(0xe0000000);
        setClickable(true);
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(0xff0a0b0c);
        bg.setStroke(Math.max(1, Ui.px(1f)), 0x38ffffff);
        bg.setCornerRadius(6f * Ui.s);
        View card = new View(a);
        card.setBackground(bg);
        addView(card, Ui.at(112f, 24f, 800f, 552f));
        addView(Ui.text(a, "Report a problem", 26f, 300, 106, Ui.WHITE), Ui.at(148f, 44f, 700f, 40f));
        said = new EditText(a);
        said.setHint("What doesn't work? Tap here and write it down.");
        said.setHintTextColor(0xff7d8289);
        said.setTextColor(0xffeceef0);
        said.setTextSize(TypedValue.COMPLEX_UNIT_PX, 19f * Ui.s);
        said.setTypeface(Ui.face(300, 104));
        said.setGravity(Gravity.TOP | Gravity.START);
        said.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_MULTI_LINE | InputType.TYPE_TEXT_FLAG_CAP_SENTENCES);
        said.setImeOptions(EditorInfo.IME_FLAG_NO_EXTRACT_UI | EditorInfo.IME_FLAG_NO_FULLSCREEN);
        GradientDrawable box = new GradientDrawable();
        box.setColor(0x10ffffff);
        box.setStroke(Math.max(1, Ui.px(1f)), 0x30ffffff);
        box.setCornerRadius(4f * Ui.s);
        said.setFilters(new android.text.InputFilter[]{new android.text.InputFilter.LengthFilter(Feedback.WORDS)});
        said.setBackground(box);
        said.setPadding(Ui.px(12f), Ui.px(9f), Ui.px(12f), Ui.px(9f));
        addView(said, Ui.at(148f, 92f, 728f, 96f));

        name = new Parts.Name(a, this, this, 148f, 198f, 728f, 42f, 330f, 17f);
        addView(Ui.text(a, "This is sent too. No names, places or messages:", 15f, 300, 104, Ui.DIM), Ui.at(148f, 252f, 728f, 24f));
        what = Ui.text(a, "One moment...", 13f, 300, 100, 0xffa9adb3);
        what.setSingleLine(false);
        ScrollView s = new ScrollView(a);
        s.setScrollbarFadingEnabled(false);
        s.addView(what, new ScrollView.LayoutParams(ScrollView.LayoutParams.MATCH_PARENT, ScrollView.LayoutParams.WRAP_CONTENT));
        addView(s, Ui.at(148f, 280f, 728f, 180f));
        words = Ui.text(a, "", 17f, 300, 104, Ui.TEXT);
        addView(words, Ui.at(148f, 470f, 728f, 28f));
        List<View> none = new ArrayList<View>();
        send = a.pillIn(this, none, "Send", 148f, 508f, 190f, 48f, new Runnable() {
            @Override
            public void run() {
                go();
            }
        });
        send.set("Send", true);
        send.setVisibility(INVISIBLE);
        cancel = a.pillIn(this, none, "Cancel", 354f, 508f, 150f, 48f, new Runnable() {
            @Override
            public void run() {
                close();
            }
        });
        new Thread("report text") {
            @Override
            public void run() {
                String t;
                try {
                    t = Report.about(a);
                } catch (RuntimeException e) {
                    Journal.warn("report: " + e);
                    t = "Launcher " + Journal.version(a) + "\nThe rest could not be read: " + e.getClass().getSimpleName();
                }
                final String done = t;
                post(new Runnable() {
                    @Override
                    public void run() {
                        about = done;
                        what.setText(done);
                        send.setVisibility(VISIBLE);
                    }
                });
            }
        }.start();
    }

    private void keyboardAway() {
        InputMethodManager imm = (InputMethodManager) a.getSystemService(android.content.Context.INPUT_METHOD_SERVICE);
        if (imm != null) imm.hideSoftInputFromWindow(getWindowToken(), 0);
        name.done();
    }

    private void go() {
        if (busy || about == null) return;
        keyboardAway();
        final String problem = said.getText().toString();
        if (problem.trim().length() < 4) {
            words.setTextColor(0xffffa800);
            words.setText("Write down what doesn't work first.");
            return;
        }
        busy = true;
        name.keep();
        words.setTextColor(Ui.TEXT);
        words.setText("Sending...");
        send.setVisibility(INVISIBLE);
        cancel.setVisibility(INVISIBLE);
        Report.send(code, Feedback.problem(name.said(), problem, about), new Report.Done() {
            @Override
            public void on(String wrong) {
                busy = false;
                cancel.setVisibility(VISIBLE);
                if (wrong != null) {
                    send.setVisibility(VISIBLE);
                    words.setTextColor(0xffffa800);
                    words.setText(wrong);
                    return;
                }
                removeAllViews();
                // the card was opaque and is gone: the rows of the page below would be seen through the code. Not fully opaque, see Setup
                setBackgroundColor(0xfe000000);
                TextView big = Ui.text(a, code, 74f, 300, 118, Color.WHITE);
                big.setGravity(Gravity.CENTER_HORIZONTAL);
                big.setLetterSpacing(0.12f);
                TextView top = Ui.text(a, "Sent. Your code is", 22f, 300, 106, Ui.DIM), under = Ui.text(a, "Take a picture of it. Give me this code when you ask for help.", 18f, 300, 104, Ui.TEXT);
                top.setGravity(Gravity.CENTER_HORIZONTAL);
                under.setGravity(Gravity.CENTER_HORIZONTAL);
                addView(top, Ui.at(112f, 170f, 800f, 34f));
                addView(big, Ui.at(112f, 210f, 800f, 110f));
                addView(under, Ui.at(112f, 330f, 800f, 30f));
                a.pillIn(ReportCard.this, new ArrayList<View>(), "Done", 417f, 400f, 190f, 48f, new Runnable() {
                    @Override
                    public void run() {
                        close();
                    }
                }).set("Done", true);
            }
        });
    }

    void close() {
        if (busy) return;
        keyboardAway();
        closed.run();
    }
}
