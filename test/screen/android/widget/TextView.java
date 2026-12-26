package android.widget;

import android.graphics.*;

public class TextView extends android.view.View {
    public interface OnEditorActionListener {
        boolean onEditorAction(TextView v, int a, android.view.KeyEvent e);
    }
    protected String t = "";
    private final Paint p = new Paint();
    private int g;
    private boolean cut;

    public TextView(android.content.Context c) {
        super(c);
    }

    public void setText(CharSequence s) {
        t = s.toString();
        invalidate();
    }

    public int length() {
        return t.length();
    }

    public CharSequence getText() {
        return t;
    }

    public void setTextSize(int u, float s) {
        p.setTextSize(s);
    }

    public void setTypeface(Typeface f) {
        p.setTypeface(f);
    }

    public void setTextColor(int c) {
        p.setColor(c);
    }

    public void setIncludeFontPadding(boolean b) {
    }

    public void setSingleLine() {
    }

    public void setSingleLine(boolean b) {
    }

    public Paint getPaint() {
        return p;
    }

    public void setLetterSpacing(float f) {
        p.setLetterSpacing(f);
    }

    public void setGravity(int x) {
        g = x;
    }

    public void setEllipsize(android.text.TextUtils.TruncateAt a) {
        cut = true;
    }

    @Override protected void onDraw(Canvas c) {
        float s = p.getTextSize(), w = p.measureText(t);
        String x = t;
        if (w > getWidth()) {
            Canvas.cut.add("text wider than its place by " + Math.round(w - getWidth()) + ": \"" + t + "\"");
            if (cut) {
                x = t.substring(0, p.breakText(t, true, getWidth() - p.measureText("…"), null)) + "…";
                w = p.measureText(x);
            }
        }
        c.drawText(x, g == android.view.Gravity.END ? getWidth() - w : g == android.view.Gravity.CENTER_HORIZONTAL ? (getWidth() - w) / 2f : 0f, g == android.view.Gravity.CENTER_VERTICAL ? getHeight() / 2f + s * 0.347f : 1.135f * s, p);
    }
}
