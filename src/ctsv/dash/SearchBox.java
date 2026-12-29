package ctsv.dash;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.text.Editable;
import android.text.InputType;
import android.text.TextWatcher;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.View;
import android.view.inputmethod.EditorInfo;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.TextView;

/** A search box: a pill with a magnifier, a cross that empties it, and the radio's own keyboard. 46 high. */
final class SearchBox extends FrameLayout {
    interface Host {
        /** other words are in it, or it is in use now, or not any more */
        void typed(String words, boolean inUse);
    }

    /** as high as it is drawn, and so much over and under it takes the finger too */
    private static final float HIGH = 46f;
    static final float ROUND = (Spots.FINGER - HIGH) / 2f;
    private final Deck deck;
    private final Host host;
    private final float wide;
    private final EditText text;
    private final Sheet back;

    SearchBox(final Deck deck, float wide, final String hint, Host host) {
        super(deck.a);
        this.deck = deck;
        this.host = host;
        this.wide = wide;
        Context c = deck.a;
        back = new Sheet(c) {
            @Override
            void draw(Canvas c, float top, float bottom) {
                pill(c, hint);
            }

            @Override
            void tapped(int id) {
                if (id == 1) clear();
                else open();
            }
        };
        addView(back, new LayoutParams(Ui.px(wide), Ui.px(Spots.FINGER)));
        text = new EditText(c) {
            /** Back takes the keyboard away. With nothing typed the search is over with it, or its empty page would stay. */
            @Override
            public boolean onKeyPreIme(int key, KeyEvent e) {
                if (key == KeyEvent.KEYCODE_BACK && e.getAction() == KeyEvent.ACTION_UP && hasFocus() && words().isEmpty()) {
                    deck.keyboard(null);
                    return true;
                }
                return super.onKeyPreIme(key, e);
            }
        };
        text.setSingleLine(true);
        text.setTextSize(TypedValue.COMPLEX_UNIT_PX, 20f * Ui.s);
        text.setTextColor(Ui.WHITE);
        text.setBackgroundColor(Color.TRANSPARENT);
        text.setPadding(0, 0, 0, 0);
        text.setIncludeFontPadding(false);
        text.setGravity(Gravity.CENTER_VERTICAL);
        text.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD | InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);
        // after the kind of input: that one brings a typeface of its own
        text.setTypeface(Ui.face(400, 100));
        text.setImeOptions(EditorInfo.IME_ACTION_DONE | EditorInfo.IME_FLAG_NO_EXTRACT_UI | EditorInfo.IME_FLAG_NO_FULLSCREEN);
        LayoutParams at = new LayoutParams(Ui.px(wide - 54f - 56f), Ui.px(HIGH));
        at.leftMargin = Ui.px(54f);
        at.topMargin = Ui.px(ROUND);
        addView(text, at);
        text.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int a, int b, int n) {
            }

            @Override
            public void onTextChanged(CharSequence s, int a, int b, int n) {
            }

            @Override
            public void afterTextChanged(Editable s) {
                say();
            }
        });
        text.setOnFocusChangeListener(new OnFocusChangeListener() {
            @Override
            public void onFocusChange(View v, boolean on) {
                if (on) deck.keyboard(text);
                say();
            }
        });
        text.setOnEditorActionListener(new TextView.OnEditorActionListener() {
            @Override
            public boolean onEditorAction(TextView v, int action, KeyEvent e) {
                deck.keyboard(null);
                return true;
            }
        });
    }

    private void pill(Canvas c, String hint) {
        boolean use = text.hasFocus();
        spot(0);
        c.translate(0f, ROUND);
        Ink.round(c, 0.5f, 0.5f, wide - 1f, HIGH - 1f, 22.5f, use ? 0x17ffffff : 0x0dffffff);
        Ink.outline(c, 0f, 0f, wide, HIGH, 23f, use ? 1.6f : 1f, use ? Theme.cur.acc : 0x33ffffff);
        Ink.ring(c, 27f, 21f, 7.5f, 2f, Ink.VALUE);
        Ink.line(c, 2f, Ink.VALUE, 32.5f, 26.5f, 38.5f, 32.5f);
        if (words().isEmpty()) Ink.left(c, hint, use ? 62f : 54f, 30f, 20f, 300, 100, Ink.QUIET);
        else {
            back.spot(wide - Spots.FINGER, 0f, Spots.FINGER, Spots.FINGER, 1);
            float x = wide - 28f, y = 23f;
            Ink.line(c, 2f, Ink.VALUE, x - 6f, y - 6f, x + 6f, y + 6f);
            Ink.line(c, 2f, Ink.VALUE, x - 6f, y + 6f, x + 6f, y - 6f);
        }
    }

    private void spot(int id) {
        back.spot(0f, 0f, words().isEmpty() ? wide : wide - Spots.FINGER, Spots.FINGER, id);
    }

    String words() {
        return text.getText().toString().trim();
    }

    boolean inUse() {
        return text.hasFocus();
    }

    void set(String words) {
        text.setText(words);
        text.setSelection(text.length());
    }

    private void open() {
        text.requestFocus();
        deck.keyboard(text);
    }

    /** Empties it, and puts the keyboard away. */
    void clear() {
        text.setText("");
        deck.keyboard(null);
    }

    private void say() {
        back.show(words() + '\n' + text.hasFocus());
        host.typed(words(), text.hasFocus());
    }
}
