package ctsv.dash;

import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.drawable.GradientDrawable;
import android.text.InputType;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.inputmethod.EditorInfo;
import android.view.inputmethod.InputMethodManager;
import android.widget.EditText;
import android.widget.FrameLayout;

/** "How's it going?": one of three answers, a few words if he likes, and out it goes. */
final class FeedbackPage {
    private final LauncherActivity a;
    final LauncherActivity.Page page;
    private final Parts.Head head;
    private final Widgets.Pill send;
    private final Widgets.Pill[] pick = new Widgets.Pill[Feedback.ANSWER.length];
    private final EditText said;
    private final Parts.Name name;
    private final FrameLayout asks, thanks;
    private final View done;
    private final Parts.Code scan;
    private int answer = -1;
    private boolean busy, waits;

    FeedbackPage(LauncherActivity act) {
        a = act;
        page = a.page("Feedback");
        asks = Parts.sheet(a, page);
        thanks = new FrameLayout(a);
        asks.setFocusableInTouchMode(true);
        page.v.addView(thanks, Ui.full());
        page.pieces.add(thanks);
        asks.addView(a.textAt("Is everything working?", 24f, 300, 106, 0xffc9d0d8, 40f, 100f, 600f));
        for (int i = 0; i < pick.length; i++) {
            final int k = i;
            pick[i] = new Widgets.Pill(a, Feedback.ANSWER[i]);
            pick[i].big(24f);
            pick[i].heavy(400);
            pick[i].setClickable(true);
            pick[i].setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    answer = answer == k ? -1 : k;
                    if (!busy) head.say("", 852f);
                    fill();
                }
            });
            pick[i].at(40f + 208f * i, 116f, 196f, 64f);
            asks.addView(pick[i]);
        }
        said = new EditText(a) {
            @Override
            protected void onFocusChanged(boolean on, int direction, android.graphics.Rect from) {
                super.onFocusChanged(on, direction, from);
                box(this, on);
            }

            @Override
            public boolean onKeyPreIme(int key, android.view.KeyEvent e) {
                if (key == android.view.KeyEvent.KEYCODE_BACK && e.getAction() == android.view.KeyEvent.ACTION_UP && isFocused()) {
                    keyboardAway();
                    return true;
                }
                return super.onKeyPreIme(key, e);
            }
        };
        said.setHint("Something wrong? What did you tap, and what happened? Or what would you like?");
        said.setHintTextColor(0xff9da0a4);
        said.setTextColor(Ui.WHITE);
        said.setTextSize(TypedValue.COMPLEX_UNIT_PX, 24f * Ui.s);
        said.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_MULTI_LINE | InputType.TYPE_TEXT_FLAG_CAP_SENTENCES);
        said.setTypeface(Ui.face(300, 104));
        said.setIncludeFontPadding(false);
        said.setLineSpacing(0f, 32f / (24f * 1.574f));
        said.setGravity(Gravity.TOP | Gravity.START);
        said.setPadding(Ui.px(22f), Ui.px(7f), Ui.px(22f), Ui.px(6f));
        said.setImeOptions(EditorInfo.IME_FLAG_NO_EXTRACT_UI | EditorInfo.IME_FLAG_NO_FULLSCREEN);
        said.setFilters(new android.text.InputFilter[]{new android.text.InputFilter.LengthFilter(Feedback.WORDS)});
        box(said, false);
        said.addTextChangedListener(new android.text.TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int x, int y, int z) {
            }

            @Override
            public void onTextChanged(CharSequence s, int x, int y, int z) {
            }

            @Override
            public void afterTextChanged(android.text.Editable e) {
                fill();
            }
        });
        asks.addView(said, Ui.at(40f, 196f, 612f, 112f));
        // on the phone it is easier to type, and the version and the year stand there already
        scan = new Parts.Code(a, "", "QR code for this page on your phone");
        asks.addView(scan, Ui.at(724f, 88f, 212f, 212f));
        android.widget.TextView easier = a.textAt("Easier: scan it with your phone", 18f, 300, 104, 0xffc9d0d8, 664f, 330f, 332f);
        easier.setGravity(Gravity.CENTER_HORIZONTAL);
        asks.addView(easier);
        name = new Parts.Name(a, asks, asks, 40f, 362f, 944f, 56f, 440f, 21f);
        asks.addView(a.textAt("I also get your car, your radio and your version.", 20f, 300, 104, 0xff9da0a4, 40f, 448f, 944f));
        done = new View(a) {
            private final Paint mark = Ui.stroke(5f, Ui.WHITE), big = Ui.paint(46f, 300, 108, Ui.WHITE, Paint.Align.CENTER), small = Ui.paint(24f, 300, 106, 0xffc9d0d8, Paint.Align.CENTER);

            {
                mark.setStrokeCap(Paint.Cap.ROUND);
                mark.setStrokeJoin(Paint.Join.ROUND);
            }

            @Override
            protected void onDraw(Canvas c) {
                c.scale(Ui.s, Ui.s);
                c.drawLine(452f, 214f, 496f, 258f, mark);
                c.drawLine(496f, 258f, 578f, 168f, mark);
                c.drawText("Got it. Thank you!", 512f, 330f, big);
                c.drawText(waits ? "Saved. It goes out when the radio is online." : "I read every one of them.", 512f, 376f, small);
            }
        };
        thanks.addView(done, Ui.at(0f, 0f, 1024f, 600f));
        Widgets.Pill more = new Widgets.Pill(a, "Send another one");
        more.big(18f);
        more.setClickable(true);
        more.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                fresh();
            }
        });
        more.at(402f, 414f, 220f, 56f);
        thanks.addView(more);
        head = new Parts.Head(a, "How's it going?", new Runnable() {
            @Override
            public void run() {
                back();
            }
        });
        page.v.addView(head, Ui.at(0f, 0f, 1024f, 76f));
        page.pieces.add(head);
        send = a.pillIn(page.v, page.pieces, "Send", 868f, 21f, 116f, 46f, new Runnable() {
            @Override
            public void run() {
                go();
            }
        });
        send.big(18f);
        send.heavy(500);
        fresh();
    }

    private static void box(View v, boolean used) {
        GradientDrawable d = new GradientDrawable();
        d.setColor(0x12ffffff);
        d.setStroke(Math.max(1, Ui.px(1.6f)), used ? Theme.cur.acc : 0x59ffffff);
        v.setBackground(d);
    }

    private void fresh() {
        answer = -1;
        said.setText("");
        name.fill();
        head.say("", 852f);
        asks.setVisibility(View.VISIBLE);
        thanks.setVisibility(View.INVISIBLE);
        send.setVisibility(View.VISIBLE);
        fill();
    }

    private boolean any() {
        return answer >= 0 || !said.getText().toString().trim().isEmpty();
    }

    private void fill() {
        for (int i = 0; i < pick.length; i++) pick[i].set(Feedback.ANSWER[i], i == answer);
        if (send != null) send.set(busy ? "..." : "Send", any() && !busy);
    }

    private LauncherActivity.Page from;

    void open() {
        from = a.cur;
        if (thanks.getVisibility() == View.VISIBLE) fresh();
        scan.link(Feedback.link(Config.REPORTS, Journal.version(a), ThisCar.known() ? ThisCar.year() : 0, android.os.Build.MODEL + ", API " + android.os.Build.VERSION.SDK_INT
                + ", " + (RadioKind.same(a) ? "same radio" : "different radio") + ", " + (CarLink.open() ? "cable on" : "cable off")));
        a.go(page);
    }

    void back() {
        a.go(from == null || from == page ? a.support : from);
    }

    void left(LauncherActivity.Page old) {
        if (old == page) keyboardAway();
    }

    private void keyboardAway() {
        InputMethodManager m = (InputMethodManager) a.getSystemService(android.content.Context.INPUT_METHOD_SERVICE);
        if (m != null) m.hideSoftInputFromWindow(said.getWindowToken(), 0);
        name.done();
        said.clearFocus();
        asks.requestFocus();
    }

    private void go() {
        if (busy) return;
        if (!any()) {
            head.say("Pick an answer or write a few words first.", 852f);
            return;
        }
        keyboardAway();
        busy = true;
        head.say("Sending...", 852f);
        fill();
        final int picked = answer;
        final String words = said.getText().toString(), who = name.said();
        name.keep();
        new Thread("feedback") {
            @Override
            public void run() {
                String b;
                try {
                    b = Report.brief(a);
                } catch (RuntimeException e) {
                    b = "Launcher " + Journal.version(a);
                }
                final String text = Feedback.text(who, picked, words, b);
                a.h.post(new Runnable() {
                    @Override
                    public void run() {
                        out(text);
                    }
                });
            }
        }.start();
    }

    private void out(final String text) {
        final String code = Report.code();
        // first of all it is kept: sending may take half a minute, and the key can go off
        final boolean kept = Feedback.later(Prefs.of(a), code, text);
        Report.send(code, text, new Report.Done() {
            @Override
            public void on(String wrong) {
                busy = false;
                waits = wrong != null;
                if (!waits || !kept) Feedback.out(Prefs.of(a), code);
                if (waits && !kept) {
                    // it is nowhere but on this page: so it stays here
                    head.say("Not sent, and the radio could not save it. Try again later.", 852f);
                    fill();
                    return;
                }
                head.say("", 852f);
                asks.setVisibility(View.INVISIBLE);
                thanks.setVisibility(View.VISIBLE);
                send.setVisibility(View.INVISIBLE);
                done.invalidate();
                fill();
                if (waits) a.h.postDelayed(owed, OWED_MS);
            }
        });
    }

    private static final long OWED_MS = 10 * 60000L;

    /** What could not go out goes out later, one after the other. */
    final Runnable owed = new Runnable() {
        @Override
        public void run() {
            a.h.removeCallbacks(this);
            // the one that is on its way right now is in there too
            if (busy) {
                a.h.postDelayed(this, OWED_MS);
                return;
            }
            final String[] n = Report.on() ? Feedback.next(Prefs.of(a)) : null;
            if (n == null || LauncherActivity.now != a) return;
            Report.send(n[0], n[1], new Report.Done() {
                @Override
                public void on(String wrong) {
                    if (wrong == null) Feedback.out(Prefs.of(a), n[0]);
                    else if (wrong.startsWith(Report.REFUSED)) Feedback.last(Prefs.of(a), n[0]);
                    a.h.postDelayed(owed, wrong == null ? 5000L : OWED_MS);
                }
            });
        }
    };
}
