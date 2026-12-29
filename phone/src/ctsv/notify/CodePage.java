package ctsv.notify;

import android.graphics.Canvas;
import android.graphics.Paint;
import android.text.Editable;
import android.text.InputFilter;
import android.text.InputType;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.View;
import android.view.WindowInsets;
import android.view.inputmethod.EditorInfo;
import android.view.inputmethod.InputMethodManager;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.LinearLayout;

import java.util.Locale;

/** The code from the radio, typed into twelve places. */
final class CodePage extends MainActivity.Page {
    private EditText typed;
    private Places places;
    private Look.Pill save;

    CodePage(MainActivity a) {
        super(a);
    }

    /** Twelve lines in three groups, with what was typed on them. The text field lies over it and is not seen itself. */
    private final class Places extends View {
        private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG), t = new Paint(Paint.ANTI_ALIAS_FLAG);
        String s = "";

        Places() {
            super(k.c);
            t.setTypeface(k.font(300));
            t.setTextSize(k.px(26));
            t.setColor(k.strong);
            t.setTextAlign(Paint.Align.CENTER);
        }

        @Override
        protected void onDraw(Canvas c) {
            // four of 20 with 5 between them, a dash of 10, and what is left of the width around the dashes
            float one = k.px(1), group = 95 * one, gap = (getWidth() - 3 * group - 20 * one) / 4, x = 0;
            Paint.FontMetrics m = t.getFontMetrics();
            float base = 21.25f * one - (m.ascent + m.descent) / 2;
            for (int i = 0; i < Wire.CODE_LETTERS; i++) {
                float left = x + (i % 4) * 25 * one;
                p.setColor(i == s.length() ? k.accent : k.edge);
                c.drawRect(left, 42.5f * one, left + 20 * one, 44 * one, p);
                if (i < s.length()) c.drawText(s, i, i + 1, left + 10 * one, base, t);
                if (i % 4 != 3 || i == 11) continue;
                x += group + gap;
                p.setColor(k.dim);
                c.drawRect(x, 21.25f * one, x + 10 * one, 22.75f * one, p);
                x += 10 * one + gap;
            }
        }
    }

    @Override
    View make() {
        LinearLayout l = k.column();
        LinearLayout bar = k.bar("Code from the radio", R.drawable.i_back, "Back", a::back);
        bar.setPadding(k.dp(12), 0, k.dp(12), 0);
        l.addView(bar, k.at(Look.FULL, 56, 0));
        LinearLayout in = k.column();
        in.setPadding(k.dp(24), 0, k.dp(24), k.dp(24));
        in.addView(k.text("On the radio, open Settings, then System, then Options in the Phone row. Type the code you see there.", 16, 24, 400, k.soft),
                k.at(Look.FULL, Look.WRAP, 8));

        FrameLayout f = new FrameLayout(a);
        places = new Places();
        f.addView(places, new FrameLayout.LayoutParams(Look.FULL, Look.FULL));
        typed = new EditText(a);
        typed.setBackground(null);
        typed.setTextColor(0);
        typed.setCursorVisible(false);
        typed.setSingleLine();
        typed.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_CHARACTERS | InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);
        typed.setImeOptions(EditorInfo.IME_ACTION_DONE | EditorInfo.IME_FLAG_NO_EXTRACT_UI);
        typed.setImportantForAutofill(View.IMPORTANT_FOR_AUTOFILL_NO);
        typed.setContentDescription("The code from the radio, 12 letters and numbers");
        // capitals, and only what can be in a code: also when it is pasted with its dashes
        typed.setFilters(new InputFilter[]{(s, from, to, d, a1, b1) -> {
            StringBuilder b = new StringBuilder();
            for (char c : s.subSequence(from, to).toString().toUpperCase(Locale.US).toCharArray()) if (Wire.letter(c)) b.append(c);
            // null: as it is. A keyboard may still be working on what it wrote
            return b.toString().contentEquals(s.subSequence(from, to)) ? null : b;
        }, new InputFilter.LengthFilter(Wire.CODE_LETTERS)});
        typed.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int from, int was, int is) {
            }

            @Override
            public void onTextChanged(CharSequence s, int from, int was, int is) {
            }

            @Override
            public void afterTextChanged(Editable e) {
                places.s = e.toString();
                places.invalidate();
                save.can(e.length() == Wire.CODE_LETTERS);
            }
        });
        typed.setOnEditorActionListener((v, what, e) -> {
            save();
            return true;
        });
        f.addView(typed, new FrameLayout.LayoutParams(Look.FULL, Look.FULL, Gravity.BOTTOM));
        in.addView(f, k.at(Look.FULL, 44, 30));
        in.addView(k.text("12 letters and numbers. There is no O, I, 0 or 1 in it.", 13, 18, 400, k.dim), k.at(Look.FULL, Look.WRAP, 14));
        save = new Look.Pill(k, "Save", 0, 56, 17, 22).main(true).tap(this::save).can(false);
        in.addView(save, k.at(Look.FULL, 56, 28));
        l.addView(in);
        return MainActivity.scroll(l);
    }

    private void save() {
        String code = Wire.clean(typed.getText().toString());
        if (code == null) return;
        Pairing.save(a, code);
        a.say("Saved. The radio connects within a few seconds.");
        a.go(MainActivity.SETUP);
    }

    @Override
    void shown() {
        typed.setText("");
        typed.requestFocus();
        // the keyboard only comes to a window that has the focus already
        typed.postDelayed(() -> {
            if (!typed.isShown()) return;
            a.getSystemService(InputMethodManager.class).showSoftInput(typed, 0);
        }, 200);
    }

    @Override
    void left() {
        // it is not left behind in a page that nobody sees
        typed.setText("");
        typed.clearFocus();
        if (typed.getWindowInsetsController() != null) typed.getWindowInsetsController().hide(WindowInsets.Type.ime());
    }

    @Override
    void fill() {
    }
}
