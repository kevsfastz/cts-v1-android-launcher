package android.util;

public final class Base64 {
    public static final int DEFAULT = 0, NO_WRAP = 2;

    public static String encodeToString(byte[] b, int how) {
        return java.util.Base64.getEncoder().encodeToString(b);
    }

    public static byte[] decode(String s, int how) {
        return java.util.Base64.getMimeDecoder().decode(s);
    }
}
