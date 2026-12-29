package android.text;

public class TextUtils {
    public static String join(CharSequence by, Iterable<?> all) {
        StringBuilder b = new StringBuilder();
        for (Object o : all) b.append(b.length() == 0 ? "" : by).append(o);
        return b.toString();
    }

    public static CharSequence ellipsize(CharSequence s, android.graphics.Paint p, float wide, TruncateAt a) {
        String t = s.toString();
        return p.measureText(t) <= wide ? t : t.substring(0, p.breakText(t, true, Math.max(0f, wide - p.measureText("…")), null)) + "…";
    }

    public enum TruncateAt {
        END
    }
}
