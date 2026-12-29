package ctsv.dash;

import android.app.Activity;
import android.content.Intent;
import android.content.pm.ResolveInfo;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.text.InputType;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.WindowManager;
import android.view.inputmethod.EditorInfo;
import android.view.inputmethod.InputMethodManager;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.ScrollView;
import android.widget.TextView;

/**
 * The launcher has crashed three times right after its start, so the next start opens this instead: ways out, and a report. Nothing of
 * the launcher itself is touched before the driver asks for it, no settings, no car, no pictures, no fonts: whatever it is that crashes,
 * it must not crash here too.
 */
public class SafeActivity extends Activity {
    private FrameLayout root, choices, report;
    private TextView words, update, send, what;
    private EditText said, name;
    private float s;
    private String found = "", before = "";
    private TextView back;
    /** the settings could be read: only then his name is kept in them */
    private volatile boolean readable;
    private boolean busy;
    /** what is shown is what is sent */
    private String about;
    /** one for the whole page: sent again, because the answer got lost, it is still the same report */
    private final String code = Report.code();

    @Override
    protected void onCreate(Bundle saved) {
        super.onCreate(saved);
        getWindow().setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_NOTHING | WindowManager.LayoutParams.SOFT_INPUT_STATE_ALWAYS_HIDDEN);
        s = Math.min(getResources().getDisplayMetrics().widthPixels / 1024f, getResources().getDisplayMetrics().heightPixels / 600f);
        root = new FrameLayout(this);
        root.setBackgroundColor(Color.BLACK);
        root.setFocusableInTouchMode(true);
        setContentView(root);
        choices = new FrameLayout(this);
        report = new FrameLayout(this);
        root.addView(choices);
        root.addView(report);

        text(choices, "The launcher stopped working right after its start, three times in a row.", 28f, Color.WHITE, 60f, 70f, 900f, 44f);
        text(choices, "So this time it only opened this page. Your settings are still there.", 21f, 0xffc9d0d8, 60f, 120f, 900f, 34f);
        button(choices, "Start the launcher again", true, 60f, 196f, 440f, new Runnable() {
            @Override
            public void run() {
                LastRun.again();
                startActivity(new Intent(SafeActivity.this, LauncherActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
                finish();
            }
        });
        button(choices, "Send a report", false, 524f, 196f, 440f, new Runnable() {
            @Override
            public void run() {
                words.setText("");
                show(true);
                look();
            }
        });
        update = button(choices, "Look for an update", false, 60f, 284f, 440f, new Runnable() {
            @Override
            public void run() {
                update();
            }
        });
        back = button(choices, "Go back a version", false, 524f, 284f, 440f, new Runnable() {
            @Override
            public void run() {
                goBack();
            }
        });
        button(choices, "The radio's own screen", false, 60f, 372f, 440f, new Runnable() {
            @Override
            public void run() {
                radio();
            }
        });
        button(choices, "Android settings", false, 524f, 372f, 440f, new Runnable() {
            @Override
            public void run() {
                open(new Intent(android.provider.Settings.ACTION_SETTINGS));
            }
        });

        text(report, "Send a report", 28f, Color.WHITE, 60f, 22f, 600f, 44f);
        said = field("If you like: what did you do last?", 60f, 76f, 904f, 90f);
        said.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_MULTI_LINE | InputType.TYPE_TEXT_FLAG_CAP_SENTENCES);
        said.setGravity(Gravity.TOP);
        said.setFilters(new android.text.InputFilter[]{new android.text.InputFilter.LengthFilter(Feedback.WORDS)});
        text(report, Feedback.ASK_NAME, 19f, 0xffc9d0d8, 60f, 180f, 480f, 50f);
        name = field("Optional", 540f, 180f, 424f, 50f);
        name.setSingleLine(true);
        name.setFilters(new android.text.InputFilter[]{new android.text.InputFilter.LengthFilter(Feedback.NAME_MOST)});
        text(report, "This is sent too. No names, places or messages:", 17f, 0xff9da0a4, 60f, 236f, 904f, 30f);
        what = text(report, "One moment...", 14f, 0xffa9adb3, 0f, 0f, 904f, 90f);
        report.removeView(what);
        ScrollView all = new ScrollView(this);
        all.setScrollbarFadingEnabled(false);
        all.addView(what, new ScrollView.LayoutParams(ScrollView.LayoutParams.MATCH_PARENT, ScrollView.LayoutParams.WRAP_CONTENT));
        report.addView(all, at(60f, 268f, 904f, 90f));
        send = button(report, "Send", true, 60f, 372f, 440f, new Runnable() {
            @Override
            public void run() {
                send();
            }
        });
        button(report, "Back", false, 524f, 372f, 440f, new Runnable() {
            @Override
            public void run() {
                if (!busy) show(false);
            }
        });
        words = text(root, "", 21f, 0xffffa800, 60f, 470f, 904f, 70f);
        words.setSingleLine(false);
        show(false);
    }

    private void show(boolean r) {
        keyboardAway();
        choices.setVisibility(r ? View.INVISIBLE : View.VISIBLE);
        report.setVisibility(r ? View.VISIBLE : View.INVISIBLE);
    }

    private void keyboardAway() {
        InputMethodManager m = (InputMethodManager) getSystemService(INPUT_METHOD_SERVICE);
        if (m != null) m.hideSoftInputFromWindow(root.getWindowToken(), 0);
        root.requestFocus();
    }

    @Override
    public void onBackPressed() {
        if (report.getVisibility() == View.VISIBLE && !busy) show(false);
    }

    @Override
    protected void onResume() {
        super.onResume();
        LastRun.page("the page after three crashes");
        LastRun.front(true);
    }

    @Override
    protected void onPause() {
        LastRun.front(false);
        super.onPause();
    }

    // ---------- the ways out ----------

    private final Update.Host host = new Update.Host() {
        @Override
        public void at(final String w, final int percent) {
            runOnUiThread(new Runnable() {
                @Override
                public void run() {
                    words.setText(percent < 0 ? w : w + ", " + percent + "%");
                }
            });
        }

        @Override
        public void failed(final String w) {
            at(w, -1);
        }
    };

    // it may be anything that crashes the launcher, also what is no exception: no memory, a class that can't be loaded, no end
    private void failed(Throwable e) {
        Journal.warn("launcher: safe page: " + e.getClass().getSimpleName());
        words.setText("That didn't work.");
    }

    /** The first tap looks which one there is, the second one goes back to it. It looks on a thread of its own: this page stays, whatever hangs there. */
    private void goBack() {
        if (!before.isEmpty()) {
            try {
                Update.goBack(this, host);
            } catch (Throwable e) {
                failed(e);
            }
            return;
        }
        words.setText("Looking...");
        new Thread("go back") {
            @Override
            public void run() {
                final String has;
                try {
                    CarLook.load(SafeActivity.this);
                    has = Update.previous(SafeActivity.this);
                } catch (final Throwable e) {
                    runOnUiThread(new Runnable() {
                        @Override
                        public void run() {
                            failed(e);
                        }
                    });
                    return;
                }
                runOnUiThread(new Runnable() {
                    @Override
                    public void run() {
                        before = has;
                        words.setText(has.isEmpty() ? "There is no version from before on this radio." : "");
                        if (!has.isEmpty()) back.setText("Go back to version " + has);
                    }
                });
            }
        }.start();
    }

    private void update() {
        try {
            // that is where the new version is put
            if (CarLook.home == null) CarLook.load(this);
            if (!found.isEmpty()) {
                Update.install(this, found, host);
                return;
            }
            words.setText("Looking...");
            Update.check(this, true, new Runnable() {
                @Override
                public void run() {
                    words.setText(Update.said + ".");
                    if (Update.news.isEmpty()) return;
                    found = Update.news.get(0).version;
                    update.setText("Get version " + found);
                }
            });
        } catch (Throwable e) {
            failed(e);
        }
    }

    /** Whoever else is a home screen here. */
    private void radio() {
        Intent home = new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME);
        for (ResolveInfo r : getPackageManager().queryIntentActivities(home, 0)) {
            if (r.activityInfo.packageName.equals(getPackageName()) || r.activityInfo.packageName.equals("com.android.settings")) continue;
            open(new Intent(home).setClassName(r.activityInfo.packageName, r.activityInfo.name));
            return;
        }
        words.setText("It is switched off. Android settings, Apps, shows all apps.");
    }

    private void open(Intent i) {
        try {
            startActivity(i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
        } catch (RuntimeException e) {
            failed(e);
        }
    }

    private void look() {
        if (about != null) return;
        new Thread("report text") {
            @Override
            public void run() {
                String t, who = "";
                try {
                    who = Feedback.name(Prefs.of(SafeActivity.this));
                    readable = true;
                    t = Report.about(SafeActivity.this);
                } catch (Throwable e) {
                    t = little(e.getClass().getSimpleName());
                }
                final String all = t, his = who;
                runOnUiThread(new Runnable() {
                    @Override
                    public void run() {
                        if (name.getText().length() == 0) name.setText(his);
                        about(all);
                    }
                });
            }
        }.start();
        // whatever hangs there: how it crashed is known without it
        root.postDelayed(new Runnable() {
            @Override
            public void run() {
                about(little("it takes too long"));
            }
        }, 15000L);
    }

    private String little(String why) {
        return "Launcher " + Journal.version(this) + "\n" + LastRun.report() + "The rest could not be read: " + why;
    }

    private void about(String all) {
        if (about != null) return;
        about = all;
        what.setText(all);
    }

    private void send() {
        if (busy || about == null) return;
        if (!Report.on()) {
            words.setText("This build has no address to send it to.");
            return;
        }
        keyboardAway();
        busy = true;
        words.setText("Sending...");
        final String typed = said.getText().toString().trim(), who = name.getText().toString();
        if (readable) try {
            Feedback.name(Prefs.of(this), who);
        } catch (Throwable e) {
            Journal.debug("safe page: " + e.getClass().getSimpleName());
        }
        Report.send(code, Feedback.problem(who, "It crashes right after the start. " + typed, about), new Report.Done() {
            @Override
            public void on(String wrong) {
                busy = false;
                words.setTextColor(wrong == null ? Color.WHITE : 0xffffa800);
                words.setText(wrong != null ? wrong : "Sent. Your code is " + code + ". Give me this code when you ask for help.");
                if (wrong == null) send.setVisibility(View.INVISIBLE);
            }
        });
    }

    // ---------- only what Android has itself ----------

    private FrameLayout.LayoutParams at(float x, float y, float w, float h) {
        FrameLayout.LayoutParams p = new FrameLayout.LayoutParams(Math.round(w * s), Math.round(h * s));
        p.leftMargin = Math.round(x * s);
        p.topMargin = Math.round(y * s);
        return p;
    }

    private TextView text(FrameLayout on, String t, float size, int color, float x, float y, float w, float h) {
        TextView v = new TextView(this);
        v.setText(t);
        v.setTextColor(color);
        v.setTextSize(TypedValue.COMPLEX_UNIT_PX, size * s);
        v.setGravity(Gravity.CENTER_VERTICAL);
        on.addView(v, at(x, y, w, h));
        return v;
    }

    private GradientDrawable box(int fill, int edge, float round) {
        GradientDrawable d = new GradientDrawable();
        d.setColor(fill);
        d.setStroke(Math.max(1, Math.round(s)), edge);
        d.setCornerRadius(round * s);
        return d;
    }

    private TextView button(FrameLayout on, String t, boolean first, float x, float y, float w, final Runnable action) {
        TextView v = text(on, t, 22f, Color.WHITE, x, y - 2f, w, 72f);
        v.setGravity(Gravity.CENTER);
        v.setBackground(box(first ? 0xff3a3e42 : 0xff121416, first ? 0xffffffff : 0xff4a4e52, 36f));
        v.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View b) {
                action.run();
            }
        });
        return v;
    }

    private EditText field(String hint, float x, float y, float w, float h) {
        EditText v = new EditText(this);
        v.setHint(hint);
        v.setHintTextColor(0xff9da0a4);
        v.setTextColor(Color.WHITE);
        v.setTextSize(TypedValue.COMPLEX_UNIT_PX, 20f * s);
        v.setBackground(box(0xff101214, 0xff5a5e62, 4f));
        v.setPadding(Math.round(14f * s), Math.round(8f * s), Math.round(14f * s), Math.round(8f * s));
        v.setImeOptions(EditorInfo.IME_FLAG_NO_EXTRACT_UI | EditorInfo.IME_FLAG_NO_FULLSCREEN | EditorInfo.IME_ACTION_DONE);
        report.addView(v, at(x, y, w, h));
        return v;
    }
}
