package android.widget;

public class EditText extends TextView {
    private final java.util.ArrayList<android.text.TextWatcher> l = new java.util.ArrayList<>();
    private android.text.InputFilter[] f = {};
    private OnEditorActionListener done;

    public EditText(android.content.Context c) {
        super(c);
    }

    public boolean onKeyPreIme(int key, android.view.KeyEvent e) {
        return false;
    }

    public void setImeOptions(int n) {
    }

    public void setInputType(int n) {
    }

    public void setFilters(android.text.InputFilter[] f) {
        this.f = f;
    }

    public void setHint(CharSequence s) {
    }

    public void setHintTextColor(int c) {
    }

    public void setSelection(int i) {
    }

    public void setOnEditorActionListener(OnEditorActionListener l) {
        done = l;
    }

    public void addTextChangedListener(android.text.TextWatcher w) {
        l.add(w);
    }

    public void setText(CharSequence s) {
        int n = s.length();
        for (android.text.InputFilter x : f) n = Math.min(n, ((android.text.InputFilter.LengthFilter) x).n);
        super.setText(s.subSequence(0, n));
        if (l != null) for (android.text.TextWatcher w : l) w.afterTextChanged(new android.text.Editable() {
            public String toString() {
                return t;
            }
        });
    }

    public void enter() {
        done.onEditorAction(this, 6, null);
    }
}
