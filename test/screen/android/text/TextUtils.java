package android.text;

public class TextUtils {
    public static String join(CharSequence by, Iterable<?> all) {
        StringBuilder b = new StringBuilder();
        for (Object o : all) b.append(b.length() == 0 ? "" : by).append(o);
        return b.toString();
    }

    public enum TruncateAt {
        END
    }
}
